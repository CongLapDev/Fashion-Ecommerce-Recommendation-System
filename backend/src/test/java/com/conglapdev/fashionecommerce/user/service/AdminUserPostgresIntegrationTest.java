package com.conglapdev.fashionecommerce.user.service;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.auth.dto.LoginRequest;
import com.conglapdev.fashionecommerce.auth.service.AuthService;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.user.dto.ChangeUserStatusRequest;
import com.conglapdev.fashionecommerce.user.dto.ChangeUserStatusRequest.Action;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.*;

// Do not cache a context whose class-owned database/Redis container is stopped after this class.
@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestMessagingConfig.class)
@Testcontainers
class AdminUserPostgresIntegrationTest {
    @Container static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");
    @DynamicPropertySource static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", POSTGRES::getDriverClassName);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.jpa.properties.hibernate.dialect", () -> "org.hibernate.dialect.PostgreSQLDialect");
        registry.add("spring.flyway.enabled", () -> "true");
    }
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder passwords;
    @Autowired AdminUserService users;
    @Autowired AuthService auth;
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    UUID admin, customer;
    String password;
    @BeforeEach void fixture() {
        jdbc.execute("TRUNCATE users CASCADE");
        password = UUID.randomUUID().toString();
        admin = user("admin", "ROLE_ADMIN", "ACTIVE");
        customer = user("customer", "ROLE_CUSTOMER", "ACTIVE");
    }
    UUID user(String name, String role, String status) {
        UUID id = UUID.randomUUID();
        jdbc.update("INSERT INTO users(id,email,username,password_hash,full_name,status,email_verified_at) VALUES (?,?,?,?,?,?,now())", id, name + "@example.com", name, passwords.encode(password), name, status);
        jdbc.update("INSERT INTO user_roles(user_id,role_id) SELECT ?,id FROM roles WHERE name=?", id, role);
        return id;
    }
    ChangeUserStatusRequest command(Action action, long version) { return new ChangeUserStatusRequest(action, "Checked by admin", version); }

    @Test void realJwtAndRefreshRemainInvalidAfterBanAndUnbanButFreshLoginWorks() throws Exception {
        var old = auth.login(new LoginRequest("customer@example.com", password), "test", "127.0.0.1");
        mvc.perform(get("/v1/users/me").header("Authorization", "Bearer " + old.accessToken())).andExpect(status().isOk());
        users.changeStatus(admin, customer, command(Action.BANNED, 0));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens WHERE user_id=?", Integer.class, customer)).isZero();
        mvc.perform(get("/v1/users/me").header("Authorization", "Bearer " + old.accessToken())).andExpect(status().isUnauthorized());
        assertThatThrownBy(() -> auth.refresh(old.refreshToken(), "test")).isInstanceOf(AppException.class).extracting("code").isEqualTo("INVALID_REFRESH_TOKEN");
        users.changeStatus(admin, customer, command(Action.RESTORE, 1));
        mvc.perform(get("/v1/users/me").header("Authorization", "Bearer " + old.accessToken())).andExpect(status().isUnauthorized());
        assertThatThrownBy(() -> auth.refresh(old.refreshToken(), "test")).isInstanceOf(AppException.class);
        var fresh = auth.login(new LoginRequest("customer@example.com", password), "test", "127.0.0.1");
        mvc.perform(get("/v1/users/me").header("Authorization", "Bearer " + fresh.accessToken())).andExpect(status().isOk());
        assertThat(users.detail(customer).statusHistory()).hasSize(2);
    }

    @Test void inactiveAndLegacyBannedAccountsNeverAccidentallyActivate() {
        jdbc.update("UPDATE users SET status='INACTIVE',email_verified_at=null WHERE id=?", customer);
        users.changeStatus(admin, customer, command(Action.BANNED, 0));
        assertThat(users.changeStatus(admin, customer, command(Action.RESTORE, 1)).status()).isEqualTo("INACTIVE");
        assertThat(jdbc.queryForObject("SELECT email_verified_at FROM users WHERE id=?", Object.class, customer)).isNull();
        jdbc.update("UPDATE users SET status='BANNED',status_before_ban=null WHERE id=?", customer);
        assertThat(users.changeStatus(admin, customer, command(Action.RESTORE, 1)).status()).isEqualTo("INACTIVE");
        assertThatThrownBy(() -> users.changeStatus(admin, customer, command(Action.RESTORE, 1))).isInstanceOf(AppException.class).extracting("code").isEqualTo("USER_STATUS_CONFLICT");
    }

    @Test void selfBanAndLastAdminAreExplicitlyGuarded() {
        assertThatThrownBy(() -> users.changeStatus(admin, admin, command(Action.BANNED, 0)))
                .isInstanceOf(AppException.class).extracting("code").isEqualTo("ADMIN_SELF_BAN");
        UUID inactiveAdmin = user("inactive-admin", "ROLE_ADMIN", "INACTIVE");
        assertThatThrownBy(() -> users.changeStatus(inactiveAdmin, admin, command(Action.BANNED, 0)))
                .isInstanceOf(AppException.class).extracting("code").isEqualTo("LAST_ACTIVE_ADMIN");
        assertThat(activeAdmins()).isEqualTo(1);
    }

    @Test void simultaneousCrossBanCannotRemoveBothAdmins() throws Exception {
        UUID other = user("other-admin", "ROLE_ADMIN", "ACTIVE");
        var results = concurrent(() -> ban(admin, other), () -> ban(other, admin));
        assertThat(results).contains("BANNED", "LAST_ACTIVE_ADMIN");
        assertThat(activeAdmins()).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM user_status_history", Integer.class)).isEqualTo(1);
    }

    @Test void simultaneousDuplicateBanIncrementsSecurityVersionOnlyOnce() throws Exception {
        var results = concurrent(() -> ban(admin, customer), () -> ban(admin, customer));
        assertThat(results).contains("BANNED", "USER_STATUS_CONFLICT");
        assertThat(jdbc.queryForObject("SELECT security_version FROM users WHERE id=?", Long.class, customer)).isEqualTo(1);
    }

    @Test void refreshRacingWithBanNeverLeavesUsableSession() throws Exception {
        var token = auth.login(new LoginRequest("customer@example.com", password), "test", "127.0.0.1");
        concurrent(() -> ban(admin, customer), () -> {
            try { auth.refresh(token.refreshToken(), "test"); return "REFRESHED"; }
            catch (AppException conflict) { return conflict.code(); }
        });
        assertThat(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens WHERE user_id=?", Integer.class, customer)).isZero();
        assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id=?", String.class, customer)).isEqualTo("BANNED");
    }

    @Test void refreshDeletionFailureRollsBackBanVersionAndAudit() {
        auth.login(new LoginRequest("customer@example.com", password), "test", "127.0.0.1");
        jdbc.execute("CREATE FUNCTION fail_session_delete() RETURNS trigger LANGUAGE plpgsql AS $$ BEGIN RAISE EXCEPTION 'forced session failure'; END $$");
        jdbc.execute("CREATE TRIGGER fail_session_delete BEFORE DELETE ON refresh_tokens FOR EACH ROW EXECUTE FUNCTION fail_session_delete()");
        try {
            assertThatThrownBy(() -> users.changeStatus(admin, customer, command(Action.BANNED, 0))).isInstanceOf(RuntimeException.class);
            assertThat(jdbc.queryForObject("SELECT status FROM users WHERE id=?", String.class, customer)).isEqualTo("ACTIVE");
            assertThat(jdbc.queryForObject("SELECT security_version FROM users WHERE id=?", Long.class, customer)).isZero();
            assertThat(jdbc.queryForObject("SELECT count(*) FROM user_status_history", Integer.class)).isZero();
        } finally { jdbc.execute("DROP TRIGGER fail_session_delete ON refresh_tokens"); jdbc.execute("DROP FUNCTION fail_session_delete()"); }
    }

    @Test void adminEndpointsValidateReasonFiltersPaginationAndProtectCustomerAccess() throws Exception {
        var adminToken = auth.login(new LoginRequest("admin@example.com", password), "test", "127.0.0.1").accessToken();
        var customerToken = auth.login(new LoginRequest("customer@example.com", password), "test", "127.0.0.1").accessToken();
        mvc.perform(get("/v1/admin/users").header("Authorization", "Bearer " + customerToken)).andExpect(status().isForbidden());
        mvc.perform(get("/v1/admin/users").param("search", "customer@").param("role", "ROLE_CUSTOMER").param("verified", "true").param("size", "1").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(1)).andExpect(jsonPath("$.data.content[0].securityVersion").value(0)).andExpect(jsonPath("$.data.content[0].passwordHash").doesNotExist());
        assertThat(users.list("%", null, null, null, null, null, 0, 20).totalElements()).isZero();
        mvc.perform(patch("/v1/admin/users/" + customer + "/status").header("Authorization", "Bearer " + adminToken).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new ChangeUserStatusRequest(Action.BANNED, " ", 0L)))).andExpect(status().isBadRequest());
        mvc.perform(get("/v1/admin/users/" + customer).header("Authorization", "Bearer " + adminToken)).andExpect(status().isOk()).andExpect(jsonPath("$.data.orders.totalOrders").value(0));
    }

    @Test void orderStatisticsExcludeReturnedAndUnpaidAmountsAndDateFiltersAreBounded() {
        for (var row : List.of(new String[]{"DELIVERED", "PAID", "100"}, new String[]{"RETURNED", "PAID", "200"}, new String[]{"DELIVERED", "PENDING", "300"})) {
            jdbc.update("""
                INSERT INTO orders(order_number,user_id,shipping_name,shipping_phone,shipping_province,shipping_district,shipping_street,subtotal,total_amount,status,payment_status)
                VALUES (?,?, 'Receiver','0900000000','HCM','Q1','Street',?,?,?,?)
                """, UUID.randomUUID().toString().substring(0, 19), customer, new java.math.BigDecimal(row[2]), new java.math.BigDecimal(row[2]), row[0], row[1]);
        }
        var stats = users.detail(customer).orders();
        assertThat(stats.totalOrders()).isEqualTo(3);
        assertThat(stats.deliveredOrders()).isEqualTo(2);
        assertThat(stats.returnedOrders()).isEqualTo(1);
        assertThat(stats.deliveredPaidAmount()).isEqualByComparingTo("100");
        assertThat(stats.recentOrders()).hasSize(3);
        var today = java.time.LocalDate.now(java.time.ZoneOffset.UTC);
        assertThat(users.list(null, "ROLE_CUSTOMER", null, true, today, today, 0, 20).totalElements()).isEqualTo(1);
        assertThat(users.list(null, null, null, null, null, today.minusDays(1), 0, 20).totalElements()).isZero();
    }
    private String ban(UUID actor, UUID target) { try { return users.changeStatus(actor, target, command(Action.BANNED, 0)).status(); } catch (AppException conflict) { return conflict.code(); } }
    private int activeAdmins() { return jdbc.queryForObject("SELECT count(*) FROM users u JOIN user_roles ur ON ur.user_id=u.id JOIN roles r ON r.id=ur.role_id WHERE r.name='ROLE_ADMIN' AND u.status='ACTIVE'", Integer.class); }
    private <T> List<T> concurrent(Callable<T> a, Callable<T> b) throws Exception {
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var left = pool.submit(() -> { start.await(); return a.call(); });
            var right = pool.submit(() -> { start.await(); return b.call(); }); start.countDown();
            return List.of(left.get(15, TimeUnit.SECONDS), right.get(15, TimeUnit.SECONDS));
        }
    }
}

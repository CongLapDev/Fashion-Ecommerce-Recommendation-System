package com.conglapdev.fashionecommerce.catalog.service;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.auth.service.JwtService;
import com.conglapdev.fashionecommerce.user.repository.UserRepository;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestMessagingConfig.class)
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AdminSearchPostgresIntegrationTest {
    @Container static final PostgreSQLContainer<?> PG = new PostgreSQLContainer<>("postgres:16-alpine");
    @DynamicPropertySource static void database(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", PG::getJdbcUrl); r.add("spring.datasource.username", PG::getUsername);
        r.add("spring.datasource.password", PG::getPassword); r.add("spring.datasource.driver-class-name", PG::getDriverClassName);
        r.add("spring.flyway.enabled", () -> "true"); r.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        r.add("spring.jpa.properties.hibernate.dialect", () -> "org.hibernate.dialect.PostgreSQLDialect");
        r.add("app.security.allowed-origins", () -> "http://localhost:45223");
    }
    @Autowired JdbcTemplate jdbc;
    @Autowired MockMvc mvc;
    @Autowired JwtService jwt;
    @Autowired UserRepository users;
    @LocalServerPort int port;
    UUID admin, customer, draft, category, brand, order;

    @BeforeEach void fixture() {
        jdbc.execute("TRUNCATE users,products,brands,categories CASCADE");
        admin = user("search-admin", "admin.search@example.test", "Quản trị tìm kiếm", "ROLE_ADMIN");
        customer = user("search-customer", "search.customer@example.test", "Khách tìm kiếm", "ROLE_CUSTOMER");
        category = UUID.randomUUID(); brand = UUID.randomUUID();
        jdbc.update("INSERT INTO categories(id,name,slug,is_active) VALUES (?,'Áo','ao',false)", category);
        jdbc.update("INSERT INTO brands(id,name,slug,is_active) VALUES (?,'HCL','hcl',false)", brand);
        product("Áo linen", "ao-linen", "ACTIVE");
        draft = product("Áo sơ mi Demo Search", "ao-demo-search", "DRAFT");
        product("Áo khoác 100%_!", "ao-khoac", "INACTIVE");
        product("Đầm cũ", "dam-cu", "DISCONTINUED");
        jdbc.update("INSERT INTO product_variants(id,product_id,sku,price,is_active) VALUES (?,?,?,100000,false)", UUID.randomUUID(), draft, "DEMO-SEARCH-M");
        jdbc.update("INSERT INTO product_variants(id,product_id,sku,price) VALUES (?,?,?,100000)", UUID.randomUUID(), draft, "DEMO-SEARCH-L");
        order = UUID.randomUUID();
        jdbc.update("""
            INSERT INTO orders(id,order_number,user_id,shipping_name,shipping_phone,shipping_province,shipping_district,shipping_street,
            subtotal,discount_amount,shipping_fee,total_amount,status,payment_status,payment_method,ordered_at)
            VALUES (?,'FS-SEARCH-00001',?,'Khách tìm kiếm','0901234567','HCM','Q1','Địa chỉ kiểm thử',100000,0,30000,130000,'PENDING','PENDING','COD',NOW())
            """, order, customer);
    }
    UUID user(String username, String email, String name, String role) {
        UUID id = UUID.randomUUID(); jdbc.update("INSERT INTO users(id,email,username,password_hash,full_name) VALUES (?,?,?,?,?)", id, email, username, "fixture-only", name);
        jdbc.update("INSERT INTO user_roles SELECT ?,id FROM roles WHERE name=?", id, role); return id;
    }
    UUID product(String name, String slug, String status) {
        UUID id = UUID.randomUUID(); jdbc.update("INSERT INTO products(id,category_id,brand_id,name,slug,base_price,status) VALUES (?,?,?,?,?,100000,?)", id, category, brand, name, slug, status); return id;
    }
    String bearer(UUID id) { return "Bearer " + jwt.issue(users.findById(id).orElseThrow()); }

    @Test void searchesNameCaseInsensitivelyWithAndWithoutVietnameseAccentsAcrossAdminStates() throws Exception {
        for (String term : new String[]{"ÁO", "ao"}) mvc.perform(get("/v1/admin/products").param("search", term).param("size", "5").header("Authorization", bearer(admin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(3))
                .andExpect(jsonPath("$.data.content[*].status").value(org.hamcrest.Matchers.containsInAnyOrder("ACTIVE", "DRAFT", "INACTIVE")));
        mvc.perform(get("/v1/admin/products").param("search", "dam").header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.data.content[0].status").value("DISCONTINUED"));
    }

    @Test void findsSlugsAndInactiveSkusAndDoesNotDuplicateAProductWithMultipleMatchingVariants() throws Exception {
        for (String term : new String[]{"ao-demo-search", "demo-search", "demo-search-m"}) mvc.perform(get("/v1/admin/products").param("search", term).header("Authorization", bearer(admin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(draft.toString()))
                .andExpect(jsonPath("$.data.content[0].variants.length()").value(2));
    }

    @Test void escapesWildcardsAndPreservesStatusFiltersAndPagination() throws Exception {
        mvc.perform(get("/v1/admin/products").param("search", "ao").header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.data.size").value(5));
        mvc.perform(get("/v1/admin/products").header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.data.size").value(20));
        mvc.perform(get("/v1/admin/products").param("search", "%_!").header("Authorization", bearer(admin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(1));
        mvc.perform(get("/v1/admin/products").param("search", "ao").param("status", "DRAFT").header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.data.totalElements").value(1));
        mvc.perform(get("/v1/admin/products").param("search", " ").param("size", "2").param("page", "1").header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.data.totalElements").value(4)).andExpect(jsonPath("$.data.content.length()").value(2));
        mvc.perform(get("/v1/admin/products").param("search", "not-present").header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.data.totalElements").value(0));
    }

    @Test void remainsRoleProtectedAndRejectsOverlongSearch() throws Exception {
        mvc.perform(get("/v1/admin/products").param("search", "ao")).andExpect(status().isUnauthorized());
        mvc.perform(get("/v1/admin/products").param("search", "ao").header("Authorization", bearer(customer))).andExpect(status().isForbidden());
        mvc.perform(get("/v1/admin/products").param("search", "x".repeat(101)).header("Authorization", bearer(admin))).andExpect(status().isBadRequest());
    }

    @Test void orderSearchSupportsNumberRecipientNameAndPhoneWithoutChangingOrderState() throws Exception {
        for (String term : new String[]{"FS-SEARCH", "0901234567", "khach tim kiem"}) {
            mvc.perform(get("/v1/admin/orders").param("search", term).param("size", "5").header("Authorization", bearer(admin)))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(1))
                    .andExpect(jsonPath("$.data.content[0].id").value(order.toString()))
                    .andExpect(jsonPath("$.data.content[0].status").value("PENDING"));
        }
        mvc.perform(get("/v1/admin/orders").param("search", "%").header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.data.totalElements").value(0));
    }

    @Test
    @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named = "adminSearch.browserSmoke", matches = "true")
    void realChromeFindsProductsOrdersAndUsersViaRealBackend() throws Exception {
        var root = java.nio.file.Path.of("..").toAbsolutePath().normalize();
        var output = root.resolve("backups/admin-search-phase-4"); java.nio.file.Files.createDirectories(output);
        var builder = new ProcessBuilder("node", root.resolve("scripts/admin-search-browser-smoke.cjs").toString());
        builder.directory(root.toFile()); builder.redirectErrorStream(true); builder.redirectOutput(output.resolve("browser.log").toFile());
        builder.environment().put("ADMIN_SEARCH_SMOKE_API", "http://localhost:" + port + "/api");
        builder.environment().put("ADMIN_SEARCH_SMOKE_TOKEN", jwt.issue(users.findById(admin).orElseThrow()));
        builder.environment().put("ADMIN_SEARCH_SMOKE_PRODUCT", draft.toString());
        builder.environment().put("ADMIN_SEARCH_SMOKE_ORDER", order.toString());
        var process = builder.start();
        try {
            assertThat(process.waitFor(120, TimeUnit.SECONDS)).as("Inspect backups/admin-search-phase-4/browser.log").isTrue();
            assertThat(process.exitValue()).as("Chrome search; inspect browser.log").isZero();
        } finally { if (process.isAlive()) process.destroyForcibly(); }
    }
}

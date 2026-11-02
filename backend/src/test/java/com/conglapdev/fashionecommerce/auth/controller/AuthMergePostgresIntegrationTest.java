package com.conglapdev.fashionecommerce.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.user.entity.Role;
import com.conglapdev.fashionecommerce.user.entity.User;
import com.conglapdev.fashionecommerce.user.repository.RoleRepository;
import com.conglapdev.fashionecommerce.user.repository.UserRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

// Do not cache a context whose class-owned database/Redis container is stopped after this class.
@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestMessagingConfig.class)
@Testcontainers
class AuthMergePostgresIntegrationTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", POSTGRES::getDriverClassName);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.jpa.properties.hibernate.dialect", () -> "org.hibernate.dialect.PostgreSQLDialect");
        registry.add("spring.flyway.enabled", () -> "true");
    }

    @Autowired MockMvc mockMvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired RoleRepository roles;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder passwords;

    @Test
    void realDatabaseMergeFailureDoesNotRollBackPasswordLogin() throws Exception {
        Role customer = roles.findByName("ROLE_CUSTOMER").orElseGet(() -> roles.save(new Role("ROLE_CUSTOMER")));
        User user = new User("merge-db-error@example.com", "merge_db_error",
                passwords.encode("Secret123"), "Merge DB Error", customer);
        user.verifyEmail();
        user = users.saveAndFlush(user);
        UUID sessionId = UUID.randomUUID();
        jdbc.update("INSERT INTO user_events(session_id,event_type,metadata) VALUES (?, 'VIEW_PRODUCT', '{}'::jsonb)",
                sessionId.toString());
        jdbc.execute("""
                CREATE FUNCTION phase10b_fail_merge() RETURNS trigger AS $$
                BEGIN
                    RAISE EXCEPTION 'forced merge failure';
                END;
                $$ LANGUAGE plpgsql
                """);
        jdbc.execute("""
                CREATE TRIGGER phase10b_fail_merge_trigger
                BEFORE UPDATE OF user_id ON user_events
                FOR EACH ROW EXECUTE FUNCTION phase10b_fail_merge()
                """);

        try {
            mockMvc.perform(post("/v1/auth/login")
                            .header("X-Session-Id", sessionId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"email":"merge-db-error@example.com","password":"Secret123"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                    .andExpect(jsonPath("$.data.refreshToken").isNotEmpty());

            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refresh_tokens WHERE user_id=?",
                    Long.class, user.getId())).isEqualTo(1L);
            assertThat(jdbc.queryForObject("SELECT user_id IS NULL FROM user_events WHERE session_id=?",
                    Boolean.class, sessionId.toString())).isTrue();
        } finally {
            jdbc.execute("DROP TRIGGER IF EXISTS phase10b_fail_merge_trigger ON user_events");
            jdbc.execute("DROP FUNCTION IF EXISTS phase10b_fail_merge()");
        }
    }
}

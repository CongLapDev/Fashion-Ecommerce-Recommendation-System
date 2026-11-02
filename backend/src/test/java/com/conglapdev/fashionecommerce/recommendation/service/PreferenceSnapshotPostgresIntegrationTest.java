package com.conglapdev.fashionecommerce.recommendation.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.recommendation.model.PreferenceSnapshot;
import com.conglapdev.fashionecommerce.recommendation.model.PricePreference;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

// Do not cache a context whose class-owned database/Redis container is stopped after this class.
@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest
@ActiveProfiles("test")
@Import(TestMessagingConfig.class)
@Testcontainers
class PreferenceSnapshotPostgresIntegrationTest {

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

    @Autowired JdbcTemplate jdbc;
    @Autowired PreferenceSnapshotStore store;

    @BeforeEach
    void clean() {
        jdbc.update("DELETE FROM user_preference_snapshots");
    }

    @Test
    void v18MigrationAndUpsertPersistTypedJsonAndOverwriteOneUserRow() {
        UUID userId = UUID.randomUUID();
        UUID categoryId = UUID.randomUUID();
        UUID brandId = UUID.randomUUID();
        jdbc.update("INSERT INTO users(id,email,username,password_hash,full_name) VALUES (?,?,?,?,?)",
                userId, userId + "@test.local", "u" + userId.toString().replace("-", "").substring(0, 20), "hash", "Test");
        Instant firstTime = Instant.parse("2026-10-12T10:00:00Z");
        Instant secondTime = Instant.parse("2026-10-12T12:00:00Z");

        store.upsert(new PreferenceSnapshot(userId, Map.of(categoryId, 3.0), Map.of(brandId, 4.0),
                new PricePreference(3, bd(80), bd(120), bd(100)), 3, firstTime));
        store.upsert(new PreferenceSnapshot(userId, Map.of(categoryId, 6.0), Map.of(brandId, 8.0),
                new PricePreference(4, bd(90), bd(150), bd(110)), 4, secondTime));

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM user_preference_snapshots WHERE user_id=?", Long.class, userId)).isEqualTo(1L);
        PreferenceSnapshot saved = store.findByUserId(userId).orElseThrow();
        assertThat(saved.categoryScores()).containsEntry(categoryId, 6.0);
        assertThat(saved.brandScores()).containsEntry(brandId, 8.0);
        assertThat(saved.pricePreference().observationCount()).isEqualTo(4);
        assertThat(saved.pricePreference().p75()).isEqualByComparingTo("150");
        assertThat(saved.interactionCount()).isEqualTo(4);
        assertThat(saved.lastComputedAt()).isEqualTo(secondTime);
    }

    private static BigDecimal bd(int value) {
        return BigDecimal.valueOf(value);
    }
}

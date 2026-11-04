package com.conglapdev.fashionecommerce.recommendation;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.DriverManager;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
class CartTelemetryMigrationTest {
    @Container static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Test void upgradesV23WithExistingHomeAndPdpTelemetryWithoutDeletingOrReclassifyingIt() throws Exception {
        Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("filesystem:src/main/resources/db/migration").target("23").load().migrate();
        UUID user = UUID.randomUUID();
        try (var connection = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())) {
            try (var insert = connection.prepareStatement("INSERT INTO users(id,email,username,password_hash,full_name) VALUES (?,?,?,'hash','Migration Test')")) {
                insert.setObject(1, user); insert.setString(2, user + "@example.com"); insert.setString(3, user.toString()); insert.executeUpdate();
            }
            for (String placement : java.util.List.of("HOME", "PDP")) {
                try (var insert = connection.prepareStatement("""
                        INSERT INTO recommendation_telemetry(response_id,render_id,user_id,product_id,placement,pool_source,item_origin,position,event_type,provenance,occurred_at)
                        VALUES (?,?,?,? ,?,'TRENDING','POOL',1,'IMPRESSION','LIVE',now())
                        """)) {
                    insert.setObject(1, UUID.randomUUID()); insert.setObject(2, UUID.randomUUID()); insert.setObject(3, user);
                    insert.setObject(4, UUID.randomUUID()); insert.setString(5, placement); insert.executeUpdate();
                }
            }
        }
        Flyway.configure().dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .locations("filesystem:src/main/resources/db/migration").load().migrate();
        try (var connection = DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
                var statement = connection.createStatement(); var rows = statement.executeQuery("SELECT placement,pool_source,item_origin FROM recommendation_telemetry ORDER BY placement")) {
            assertThat(rows.next()).isTrue(); assertThat(rows.getString(1)).isEqualTo("HOME"); assertThat(rows.getString(2)).isEqualTo("TRENDING"); assertThat(rows.getString(3)).isEqualTo("POOL");
            assertThat(rows.next()).isTrue(); assertThat(rows.getString(1)).isEqualTo("PDP");
            assertThat(rows.next()).isFalse();
        }
    }
}

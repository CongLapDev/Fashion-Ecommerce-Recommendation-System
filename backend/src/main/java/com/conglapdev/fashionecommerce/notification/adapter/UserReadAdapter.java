package com.conglapdev.fashionecommerce.notification.adapter;

import com.conglapdev.fashionecommerce.shared.read.UserReadPort;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/**
 * Read-only adapter over the users table.
 * Temporary implementation until the User module (Phase 2) provides its own
 * UserReadPort implementation. Notification module never writes to users.
 */
@Component
public class UserReadAdapter implements UserReadPort {

    private final JdbcTemplate jdbcTemplate;

    public UserReadAdapter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<UserSnapshot> findById(UUID userId) {
        var results = jdbcTemplate.queryForList(
                "SELECT email, (email_verified_at IS NOT NULL) AS verified FROM users WHERE id = ?",
                userId);
        if (results.isEmpty()) {
            return Optional.empty();
        }
        var row = results.get(0);
        return Optional.of(new UserSnapshot(
                (String) row.get("email"),
                (Boolean) row.get("verified")));
    }
}
package com.conglapdev.fashionecommerce.notification.adapter;

import com.conglapdev.fashionecommerce.shared.read.UserReadPort;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Read-only adapter over the users table.
 * Notification and Review modules query users through this port.
 */
@Component
public class UserReadAdapter implements UserReadPort {

    private final JdbcTemplate jdbcTemplate;

    public UserReadAdapter(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<UserSnapshot> findById(UUID userId) {
        if (userId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(findByIds(List.of(userId)).get(userId));
    }

    @Override
    public Map<UUID, UserSnapshot> findByIds(Collection<UUID> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Map.of();
        }
        List<UUID> ids = new LinkedHashSet<>(userIds).stream()
                .filter(java.util.Objects::nonNull)
                .toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        String placeholders = String.join(",", Collections.nCopies(ids.size(), "?"));
        return jdbcTemplate.query(
                "SELECT id, email, (email_verified_at IS NOT NULL) AS verified, full_name, avatar_url "
                        + "FROM users WHERE id IN (" + placeholders + ")",
                resultSet -> {
                    Map<UUID, UserSnapshot> result = new LinkedHashMap<>();
                    while (resultSet.next()) {
                        result.put(resultSet.getObject("id", UUID.class), new UserSnapshot(
                                resultSet.getString("email"),
                                resultSet.getBoolean("verified"),
                                resultSet.getString("full_name"),
                                resultSet.getString("avatar_url")));
                    }
                    return Map.copyOf(result);
                },
                ids.toArray());
    }

    @Override
    public Optional<SecuritySnapshot> findSecurityById(UUID userId) {
        return jdbcTemplate.query("SELECT status,security_version FROM users WHERE id=?",
                (rs, row) -> new SecuritySnapshot(rs.getString("status"), rs.getLong("security_version")), userId)
                .stream().findFirst();
    }

    @Override
    public List<UUID> findAdminUserIds() {
        return jdbcTemplate.queryForList(
                "SELECT u.id FROM users u JOIN user_roles ur ON u.id = ur.user_id "
                        + "JOIN roles r ON ur.role_id = r.id "
                        + "WHERE r.name = 'ROLE_ADMIN' AND u.status = 'ACTIVE'",
                UUID.class);
    }
}

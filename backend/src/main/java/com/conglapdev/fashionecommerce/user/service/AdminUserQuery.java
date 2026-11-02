package com.conglapdev.fashionecommerce.user.service;

import com.conglapdev.fashionecommerce.shared.api.PageResponse;
import com.conglapdev.fashionecommerce.user.dto.AdminUserSummary;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;

@Repository
public class AdminUserQuery {
    private final NamedParameterJdbcTemplate jdbc;
    public AdminUserQuery(NamedParameterJdbcTemplate jdbc) { this.jdbc = jdbc; }
    public PageResponse<AdminUserSummary> list(String search, String role, String status, Boolean verified,
            LocalDate from, LocalDate to, int page, int size) {
        var params = new MapSqlParameterSource();
        String where = " WHERE 1=1";
        if (search != null && !search.isBlank()) {
            where += " AND (lower(u.full_name) LIKE :search ESCAPE '!' OR lower(u.email) LIKE :search ESCAPE '!')";
            params.addValue("search", "%" + search.trim().toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%");
        }
        if (role != null) { where += " AND EXISTS (SELECT 1 FROM user_roles ur JOIN roles r ON r.id=ur.role_id WHERE ur.user_id=u.id AND r.name=:role)"; params.addValue("role", role); }
        if (status != null) { where += " AND u.status=:status"; params.addValue("status", status); }
        if (verified != null) where += verified ? " AND u.email_verified_at IS NOT NULL" : " AND u.email_verified_at IS NULL";
        if (from != null) { where += " AND u.created_at>=:from"; params.addValue("from", java.sql.Timestamp.from(from.atStartOfDay(ZoneOffset.UTC).toInstant())); }
        if (to != null) { where += " AND u.created_at<:until"; params.addValue("until", java.sql.Timestamp.from(to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant())); }
        long total = Objects.requireNonNull(jdbc.queryForObject("SELECT count(*) FROM users u" + where, params, Long.class));
        params.addValue("limit", size).addValue("offset", (long) page * size);
        var rows = jdbc.query("SELECT u.id,u.email,u.full_name,u.avatar_url,u.status,u.email_verified_at,u.created_at,u.security_version FROM users u" + where + " ORDER BY u.created_at DESC,u.id LIMIT :limit OFFSET :offset", params,
                (rs, row) -> new AdminUserSummary(rs.getObject("id", UUID.class), rs.getString("email"), rs.getString("full_name"), rs.getString("avatar_url"), rs.getString("status"), rs.getTimestamp("email_verified_at") != null, rs.getTimestamp("created_at").toInstant(), rs.getLong("security_version"), List.of()));
        Map<UUID, List<String>> roles = new HashMap<>();
        if (!rows.isEmpty()) jdbc.query("SELECT ur.user_id,r.name FROM user_roles ur JOIN roles r ON r.id=ur.role_id WHERE ur.user_id IN (:ids) ORDER BY r.name",
                Map.of("ids", rows.stream().map(AdminUserSummary::id).toList()), rs -> { roles.computeIfAbsent(rs.getObject("user_id", UUID.class), ignored -> new ArrayList<>()).add(rs.getString("name")); });
        var content = rows.stream().map(u -> new AdminUserSummary(u.id(), u.email(), u.fullName(), u.avatarUrl(), u.status(), u.emailVerified(), u.createdAt(), u.securityVersion(), roles.getOrDefault(u.id(), List.of()))).toList();
        return new PageResponse<>(content, page, size, total, (int) ((total + size - 1) / size), ((long) page + 1) * size >= total);
    }
}

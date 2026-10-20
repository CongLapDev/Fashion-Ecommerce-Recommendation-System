package com.conglapdev.fashionecommerce.user.service;

import com.conglapdev.fashionecommerce.shared.api.PageResponse;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.read.*;
import com.conglapdev.fashionecommerce.shared.security.UserSessionRevoker;
import com.conglapdev.fashionecommerce.user.dto.*;
import com.conglapdev.fashionecommerce.user.entity.User;
import com.conglapdev.fashionecommerce.user.repository.UserRepository;
import java.time.LocalDate;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AdminUserService {
    private final UserRepository users;
    private final JdbcTemplate jdbc;
    private final AdminUserQuery query;
    private final UserSessionRevoker sessions;
    private final AdminUserOrderReader orders;
    private final AdminRecommendationReader recommendations;
    public AdminUserService(UserRepository users, JdbcTemplate jdbc, AdminUserQuery query, UserSessionRevoker sessions,
            AdminUserOrderReader orders, AdminRecommendationReader recommendations) {
        this.users = users; this.jdbc = jdbc; this.query = query; this.sessions = sessions;
        this.orders = orders; this.recommendations = recommendations;
    }
    public PageResponse<AdminUserSummary> list(String search, String role, String status, Boolean verified, LocalDate from, LocalDate to, int page, int size) {
        if (page < 0 || size < 1 || size > 100 || (search != null && search.length() > 150)
                || (role != null && !Set.of("ROLE_CUSTOMER", "ROLE_ADMIN").contains(role))
                || (status != null && !Set.of("ACTIVE", "INACTIVE", "BANNED").contains(status))
                || (from != null && to != null && from.isAfter(to))) throw failure(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR");
        return query.list(search, role, status, verified, from, to, page, size);
    }
    public AdminUserDetail detail(UUID id) {
        var user = users.findById(id).orElseThrow(() -> failure(HttpStatus.NOT_FOUND, "USER_NOT_FOUND"));
        var history = jdbc.query("SELECT * FROM user_status_history WHERE user_id=? ORDER BY created_at DESC,id LIMIT 20",
                (rs, row) -> new AdminUserDetail.StatusDecision(rs.getObject("admin_id", UUID.class), rs.getString("previous_status"), rs.getString("status"), rs.getString("reason"), rs.getLong("security_version"), rs.getTimestamp("created_at").toInstant()), id);
        return new AdminUserDetail(summary(user), user.getPhone(), orders.read(id), recommendations.read(id), history);
    }
    @Transactional
    public AdminUserSummary changeStatus(UUID adminId, UUID id, ChangeUserStatusRequest command) {
        if (command.status() == null || command.reason() == null || command.reason().isBlank() || command.reason().trim().length() > 1000
                || command.expectedSecurityVersion() == null || command.expectedSecurityVersion() < 0) throw failure(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR");
        boolean ban = command.status() == ChangeUserStatusRequest.Action.BANNED;
        if (ban && adminId.equals(id)) throw failure(HttpStatus.BAD_REQUEST, "ADMIN_SELF_BAN");
        // Stable row shared by all status decisions. Check the administrator set AFTER this lock.
        jdbc.queryForObject("SELECT id FROM roles WHERE name='ROLE_ADMIN' FOR UPDATE", UUID.class);
        var target = users.findByIdForUpdate(id).orElseThrow(() -> failure(HttpStatus.NOT_FOUND, "USER_NOT_FOUND"));
        if (ban && target.getStatus() == User.Status.ACTIVE && isAdmin(target)
                && jdbc.queryForObject("SELECT count(*) FROM users u JOIN user_roles ur ON ur.user_id=u.id JOIN roles r ON r.id=ur.role_id WHERE r.name='ROLE_ADMIN' AND u.status='ACTIVE'", Long.class) <= 1) {
            throw failure(HttpStatus.BAD_REQUEST, "LAST_ACTIVE_ADMIN");
        }
        var actor = users.findByIdForUpdate(adminId).orElseThrow(() -> failure(HttpStatus.UNAUTHORIZED, "ACCOUNT_UNAVAILABLE"));
        if (actor.getStatus() != User.Status.ACTIVE || !isAdmin(actor)) throw failure(HttpStatus.UNAUTHORIZED, "ACCOUNT_UNAVAILABLE");
        if (target.getSecurityVersion() != command.expectedSecurityVersion()
                || ban == (target.getStatus() == User.Status.BANNED)) throw failure(HttpStatus.CONFLICT, "USER_STATUS_CONFLICT");
        var previous = target.getStatus();
        if (ban) { target.ban(); sessions.revokeSessions(id); } else target.restoreAfterBan();
        users.flush();
        jdbc.update("INSERT INTO user_status_history(user_id,admin_id,previous_status,status,reason,security_version) VALUES (?,?,?,?,?,?)",
                id, adminId, previous.name(), target.getStatus().name(), command.reason().trim(), target.getSecurityVersion());
        return summary(target);
    }
    private static boolean isAdmin(User user) { return user.getRoles().stream().anyMatch(r -> r.getName().equals("ROLE_ADMIN")); }
    private static AdminUserSummary summary(User user) {
        return new AdminUserSummary(user.getId(), user.getEmail(), user.getFullName(), user.getAvatarUrl(), user.getStatus().name(), user.isEmailVerified(), user.getCreatedAt(), user.getSecurityVersion(), user.getRoles().stream().map(r -> r.getName()).sorted().toList());
    }
    private static AppException failure(HttpStatus status, String code) { return new AppException(status, code, code); }
}

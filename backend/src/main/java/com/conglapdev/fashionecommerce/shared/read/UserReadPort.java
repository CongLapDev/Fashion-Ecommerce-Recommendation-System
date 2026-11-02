package com.conglapdev.fashionecommerce.shared.read;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Read-only port for the User module.
 * Enables other modules (e.g. Notification, Review) to check user status
 * without depending on the User module's JPA entities or repositories.
 */
public interface UserReadPort {

    Optional<UserSnapshot> findById(UUID userId);

    Map<UUID, UserSnapshot> findByIds(Collection<UUID> userIds);

    List<UUID> findAdminUserIds();
    Optional<SecuritySnapshot> findSecurityById(UUID userId);

    record SecuritySnapshot(String status, long securityVersion) {}

    record UserSnapshot(String email, boolean emailVerified, String fullName, String avatarUrl) {
        public UserSnapshot(String email, boolean emailVerified) {
            this(email, emailVerified, null, null);
        }
    }
}

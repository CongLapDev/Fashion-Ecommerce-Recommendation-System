package com.conglapdev.fashionecommerce.shared.read;

import java.util.Optional;
import java.util.UUID;

/**
 * Read-only port for the User module.
 * Enables other modules (e.g. Notification) to check user status
 * without depending on the User module's JPA entities or repositories.
 */
public interface UserReadPort {

    Optional<UserSnapshot> findById(UUID userId);

    record UserSnapshot(String email, boolean emailVerified) {
    }
}

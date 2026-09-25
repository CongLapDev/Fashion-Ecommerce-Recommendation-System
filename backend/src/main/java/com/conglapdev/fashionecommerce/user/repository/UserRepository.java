package com.conglapdev.fashionecommerce.user.repository;

import com.conglapdev.fashionecommerce.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;
import java.time.Instant;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByUsernameIgnoreCase(String username);
    long deleteByEmailVerifiedAtIsNullAndCreatedAtBefore(Instant cutoff);
}

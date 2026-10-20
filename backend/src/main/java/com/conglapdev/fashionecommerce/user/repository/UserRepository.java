package com.conglapdev.fashionecommerce.user.repository;

import com.conglapdev.fashionecommerce.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
import java.util.UUID;
import java.time.Instant;

public interface UserRepository extends JpaRepository<User, UUID> {
    @org.springframework.data.jpa.repository.Query(value = "SELECT u.* FROM users u WHERE u.id=:id FOR UPDATE", nativeQuery = true)
    Optional<User> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") UUID id);
    @org.springframework.data.jpa.repository.Query(value = "SELECT u.* FROM users u WHERE lower(u.email)=lower(:email) FOR UPDATE", nativeQuery = true)
    Optional<User> findByEmailForUpdate(@org.springframework.data.repository.query.Param("email") String email);
    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByUsernameIgnoreCase(String username);
    long deleteByEmailVerifiedAtIsNullAndCreatedAtBefore(Instant cutoff);
}

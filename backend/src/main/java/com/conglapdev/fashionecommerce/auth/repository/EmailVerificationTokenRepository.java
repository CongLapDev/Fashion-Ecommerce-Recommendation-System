package com.conglapdev.fashionecommerce.auth.repository;

import com.conglapdev.fashionecommerce.auth.entity.EmailVerificationToken;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
import java.util.UUID;

public interface EmailVerificationTokenRepository extends JpaRepository<EmailVerificationToken, UUID> {
    Optional<EmailVerificationToken> findByTokenHash(String hash);
    @Modifying @Query("update EmailVerificationToken t set t.used=true where t.user.id=:userId and t.used=false")
    void invalidateForUser(@Param("userId") UUID userId);
}

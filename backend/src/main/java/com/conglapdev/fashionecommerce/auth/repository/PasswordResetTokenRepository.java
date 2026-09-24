package com.conglapdev.fashionecommerce.auth.repository;
import com.conglapdev.fashionecommerce.auth.entity.PasswordResetToken;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken,UUID>{
 Optional<PasswordResetToken> findByTokenHash(String hash);
 @Modifying @Query("update PasswordResetToken t set t.used=true where t.user.id=:userId and t.used=false") void invalidateForUser(@Param("userId") UUID userId);
}

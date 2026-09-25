package com.conglapdev.fashionecommerce.auth.repository;
import com.conglapdev.fashionecommerce.auth.entity.RefreshToken;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;
public interface RefreshTokenRepository extends JpaRepository<RefreshToken,UUID>{
 Optional<RefreshToken> findByTokenHash(String hash);
 @Modifying @Query("update RefreshToken t set t.revoked=true where t.user.id=:userId and t.revoked=false") void revokeAll(@Param("userId") UUID userId);
}

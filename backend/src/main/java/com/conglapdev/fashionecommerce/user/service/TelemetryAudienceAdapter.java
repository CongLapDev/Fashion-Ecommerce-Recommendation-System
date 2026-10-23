package com.conglapdev.fashionecommerce.user.service;
import com.conglapdev.fashionecommerce.shared.read.TelemetryAudienceReader;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
@Repository
public class TelemetryAudienceAdapter implements TelemetryAudienceReader {
    private final JdbcTemplate jdbc;
    public TelemetryAudienceAdapter(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public boolean isCustomerOnly(UUID userId){
        return Boolean.TRUE.equals(jdbc.queryForObject("""
            SELECT EXISTS (SELECT 1 FROM users u WHERE u.id=? AND u.status='ACTIVE'
              AND EXISTS (SELECT 1 FROM user_roles ur JOIN roles r ON r.id=ur.role_id WHERE ur.user_id=u.id AND r.name='ROLE_CUSTOMER')
              AND NOT EXISTS (SELECT 1 FROM user_roles ur JOIN roles r ON r.id=ur.role_id WHERE ur.user_id=u.id AND r.name='ROLE_ADMIN'))
            """,Boolean.class,userId));
    }
}

package com.conglapdev.fashionecommerce.auth.repository;
import com.conglapdev.fashionecommerce.auth.entity.SecurityAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;
public interface SecurityAuditLogRepository extends JpaRepository<SecurityAuditLog,UUID>{}

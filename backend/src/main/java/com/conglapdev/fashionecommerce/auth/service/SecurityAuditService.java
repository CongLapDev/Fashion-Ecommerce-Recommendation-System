package com.conglapdev.fashionecommerce.auth.service;
import com.conglapdev.fashionecommerce.auth.entity.SecurityAuditLog;
import com.conglapdev.fashionecommerce.auth.repository.SecurityAuditLogRepository;
import com.conglapdev.fashionecommerce.user.entity.User;
import org.springframework.stereotype.Service;
import java.util.Map;
@Service
public class SecurityAuditService{
 private final SecurityAuditLogRepository logs; public SecurityAuditService(SecurityAuditLogRepository logs){this.logs=logs;}
 public void record(User user,String event,String ip,String agent){logs.save(new SecurityAuditLog(user,event,ip,agent,Map.of()));}
}

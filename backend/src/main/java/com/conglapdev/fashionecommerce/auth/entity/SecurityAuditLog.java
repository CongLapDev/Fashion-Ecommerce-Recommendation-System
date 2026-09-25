package com.conglapdev.fashionecommerce.auth.entity;
import com.conglapdev.fashionecommerce.user.entity.User;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.util.*;
@Entity @Table(name="security_audit_logs")
public class SecurityAuditLog{
 @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
 @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="user_id") private User user;
 @Column(name="event_type",nullable=false,length=50) private String eventType;
 @Column(name="ip_address",length=45) private String ipAddress;
 @Column(name="user_agent",columnDefinition="TEXT") private String userAgent;
 @JdbcTypeCode(SqlTypes.JSON) @Column(columnDefinition="jsonb") private Map<String,Object> metadata;
 @Column(name="created_at",nullable=false,updatable=false) private Instant createdAt;
 protected SecurityAuditLog(){}
 public SecurityAuditLog(User user,String type,String ip,String agent,Map<String,Object> metadata){this.user=user;eventType=type;ipAddress=ip;userAgent=agent;this.metadata=metadata;createdAt=Instant.now();}
}

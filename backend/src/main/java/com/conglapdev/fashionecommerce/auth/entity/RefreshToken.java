package com.conglapdev.fashionecommerce.auth.entity;

import com.conglapdev.fashionecommerce.user.entity.User;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name="refresh_tokens")
public class RefreshToken {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @ManyToOne(optional=false, fetch=FetchType.LAZY) @JoinColumn(name="user_id") private User user;
    @Column(name="token_hash",nullable=false,unique=true) private String tokenHash;
    @Column(name="device_info") private String deviceInfo;
    @Column(name="expires_at",nullable=false) private Instant expiresAt;
    @Column(name="is_revoked",nullable=false) private boolean revoked;
    @Column(name="created_at",nullable=false,updatable=false) private Instant createdAt;
    protected RefreshToken() {}
    public RefreshToken(User user,String hash,String device,Instant expires){this.user=user;tokenHash=hash;deviceInfo=device;expiresAt=expires;createdAt=Instant.now();}
    public User getUser(){return user;}
    public boolean isUsable(){return !revoked&&expiresAt.isAfter(Instant.now());}
    public void revoke(){revoked=true;}
}

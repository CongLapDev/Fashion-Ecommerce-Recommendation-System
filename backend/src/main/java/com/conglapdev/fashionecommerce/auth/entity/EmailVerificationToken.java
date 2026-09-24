package com.conglapdev.fashionecommerce.auth.entity;

import com.conglapdev.fashionecommerce.user.entity.User;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity @Table(name = "email_verification_tokens")
public class EmailVerificationToken {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(optional = false, fetch = FetchType.LAZY) @JoinColumn(name = "user_id") private User user;
    @Column(name = "token_hash", nullable = false, unique = true, length = 64) private String tokenHash;
    @Column(name = "is_used", nullable = false) private boolean used;
    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    protected EmailVerificationToken() {}
    public EmailVerificationToken(User user, String hash, Instant expiresAt) { this.user=user; this.tokenHash=hash; this.expiresAt=expiresAt; this.createdAt=Instant.now(); }
    public User getUser() { return user; }
    public boolean isUsable() { return !used && expiresAt.isAfter(Instant.now()); }
    public void use() { used = true; }
}

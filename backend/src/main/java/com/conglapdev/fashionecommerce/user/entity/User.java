package com.conglapdev.fashionecommerce.user.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@org.hibernate.annotations.DynamicUpdate
@Table(name = "users")
public class User {
    public enum Status { ACTIVE, INACTIVE, BANNED }

    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(nullable = false, unique = true)
    private String email;
    @Column(nullable = false, unique = true, length = 50)
    private String username;
    @Column(name = "password_hash", nullable = false)
    private String passwordHash;
    @Column(name = "full_name", nullable = false, length = 150)
    private String fullName;
    @Column(length = 20)
    private String phone;
    @Column(name = "avatar_url", columnDefinition = "TEXT")
    private String avatarUrl;
    @Column(name = "avatar_public_id", length = 255)
    private String avatarPublicId;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private Status status = Status.ACTIVE;
    @Column(name = "security_version", nullable = false)
    private long securityVersion;
    @Enumerated(EnumType.STRING) @Column(name = "status_before_ban", length = 20)
    private Status statusBeforeBan;
    @Column(name = "email_verified_at")
    private Instant emailVerifiedAt;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(name = "user_roles", joinColumns = @JoinColumn(name = "user_id"), inverseJoinColumns = @JoinColumn(name = "role_id"))
    private Set<Role> roles = new HashSet<>();

    protected User() {}
    public User(String email, String username, String passwordHash, String fullName, Role role) {
        this.email = email.toLowerCase(); this.username = username.toLowerCase();
        this.passwordHash = passwordHash; this.fullName = fullName; this.roles.add(role);
    }
    @PrePersist void created() { createdAt = updatedAt = Instant.now(); }
    @PreUpdate void updated() { updatedAt = Instant.now(); }
    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public String getFullName() { return fullName; }
    public String getPhone() { return phone; }
    public String getAvatarUrl() { return avatarUrl; }
    public String getAvatarPublicId() { return avatarPublicId; }
    public Status getStatus() { return status; }
    public long getSecurityVersion() { return securityVersion; }
    public void ban() {
        if (status == Status.BANNED) throw new IllegalStateException("Already banned");
        statusBeforeBan = status;
        securityVersion = Math.incrementExact(securityVersion);
        status = Status.BANNED;
    }
    public void restoreAfterBan() {
        if (status != Status.BANNED) throw new IllegalStateException("Not banned");
        // Legacy bans without a known previous state require activation separately.
        status = statusBeforeBan == null ? Status.INACTIVE : statusBeforeBan;
        statusBeforeBan = null;
    }
    public Instant getEmailVerifiedAt() { return emailVerifiedAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Set<Role> getRoles() { return roles; }
    public boolean isEmailVerified() { return emailVerifiedAt != null; }
    public void verifyEmail() { emailVerifiedAt = Instant.now(); }
    public void changePassword(String hash) { passwordHash = hash; }
    public void updateProfile(String name, String phone) { this.fullName = name; this.phone = phone; }
    public void setAvatar(String url, String publicId) { this.avatarUrl = url; this.avatarPublicId = publicId; }
    public void clearAvatar() { this.avatarUrl = null; this.avatarPublicId = null; }
    public void useAvatarIfMissing(String candidateUrl) {
        if ((avatarUrl == null || avatarUrl.isBlank()) && candidateUrl != null && !candidateUrl.isBlank()) {
            avatarUrl = candidateUrl.trim();
        }
    }
    public void addRole(Role role) { roles.add(role); }
}

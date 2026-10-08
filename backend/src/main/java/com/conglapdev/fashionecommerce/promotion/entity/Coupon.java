package com.conglapdev.fashionecommerce.promotion.entity;

import com.conglapdev.fashionecommerce.catalog.entity.Category;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "coupons")
public class Coupon {
    public enum Type { PERCENTAGE, FIXED_AMOUNT }

    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @Column(nullable = false, unique = true, length = 50) private String code;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private Type type;
    @Column(name = "\"value\"", nullable = false, precision = 12, scale = 2) private BigDecimal value;
    @Column(name = "min_order_amount", nullable = false, precision = 12, scale = 2) private BigDecimal minOrderAmount;
    @Column(name = "max_discount_amount", precision = 12, scale = 2) private BigDecimal maxDiscountAmount;
    @Column(name = "max_uses") private Integer maxUses;
    @Column(name = "used_count", nullable = false) private int usedCount;
    @Column(name = "starts_at", nullable = false) private Instant startsAt;
    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Column(name = "is_active", nullable = false) private boolean active;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;
    @Version @Column(nullable = false) private long version;
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "coupon_categories", joinColumns = @JoinColumn(name = "coupon_id"),
            inverseJoinColumns = @JoinColumn(name = "category_id"))
    private Set<Category> categories = new LinkedHashSet<>();

    protected Coupon() {}

    public Coupon(String code, Type type, BigDecimal value, BigDecimal minOrderAmount,
            BigDecimal maxDiscountAmount, Integer maxUses, Instant startsAt, Instant expiresAt,
            boolean active, Set<Category> categories) {
        update(code, type, value, minOrderAmount, maxDiscountAmount, maxUses,
                startsAt, expiresAt, active, categories);
    }

    public void update(String code, Type type, BigDecimal value, BigDecimal minOrderAmount,
            BigDecimal maxDiscountAmount, Integer maxUses, Instant startsAt, Instant expiresAt,
            boolean active, Set<Category> categories) {
        this.code = code;
        this.type = type;
        this.value = value;
        this.minOrderAmount = minOrderAmount;
        this.maxDiscountAmount = maxDiscountAmount;
        this.maxUses = maxUses;
        this.startsAt = startsAt;
        this.expiresAt = expiresAt;
        this.active = active;
        this.categories.clear();
        this.categories.addAll(categories);
    }

    public void incrementUsage() { usedCount++; }
    public void decrementUsage() {
        if (usedCount <= 0) throw new IllegalStateException("Coupon usage cannot be negative");
        usedCount--;
    }
    @PrePersist void create() { createdAt = updatedAt = Instant.now(); }
    @PreUpdate void touch() { updatedAt = Instant.now(); }

    public UUID getId() { return id; }
    public String getCode() { return code; }
    public Type getType() { return type; }
    public BigDecimal getValue() { return value; }
    public BigDecimal getMinOrderAmount() { return minOrderAmount; }
    public BigDecimal getMaxDiscountAmount() { return maxDiscountAmount; }
    public Integer getMaxUses() { return maxUses; }
    public int getUsedCount() { return usedCount; }
    public Instant getStartsAt() { return startsAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
    public Set<Category> getCategories() { return categories; }
}

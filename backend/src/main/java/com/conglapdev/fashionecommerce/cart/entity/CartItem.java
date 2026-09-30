package com.conglapdev.fashionecommerce.cart.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "cart_items", uniqueConstraints =
        @UniqueConstraint(name = "uk_cart_items_cart_variant", columnNames = {"cart_id", "variant_id"}))
public class CartItem {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cart_id", nullable = false)
    private Cart cart;
    @Column(name = "variant_id", nullable = false)
    private UUID variantId;
    @Column(nullable = false)
    private int quantity;
    @Column(name = "added_at", nullable = false, updatable = false)
    private Instant addedAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CartItem() { }

    CartItem(Cart cart, UUID variantId, int quantity, Instant addedAt) {
        this.cart = cart;
        this.variantId = variantId;
        this.quantity = quantity;
        this.addedAt = addedAt == null ? Instant.now() : addedAt;
    }

    @PrePersist
    void create() {
        if (addedAt == null) addedAt = Instant.now();
        updatedAt = Instant.now();
    }

    @PreUpdate
    void touch() { updatedAt = Instant.now(); }

    public void setQuantity(int quantity) { this.quantity = quantity; }
    public UUID getId() { return id; }
    public UUID getVariantId() { return variantId; }
    public int getQuantity() { return quantity; }
    public Instant getAddedAt() { return addedAt; }
}

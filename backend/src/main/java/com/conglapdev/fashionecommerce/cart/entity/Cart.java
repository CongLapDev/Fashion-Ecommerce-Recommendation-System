package com.conglapdev.fashionecommerce.cart.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Entity
@Table(name = "carts")
public class Cart {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    @OneToMany(mappedBy = "cart", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CartItem> items = new ArrayList<>();

    protected Cart() { }

    public Cart(UUID userId) {
        this.userId = userId;
    }

    @PrePersist
    void create() {
        createdAt = updatedAt = Instant.now();
    }

    @PreUpdate
    void touch() {
        updatedAt = Instant.now();
    }

    public CartItem addItem(UUID variantId, int quantity, Instant addedAt) {
        CartItem item = new CartItem(this, variantId, quantity, addedAt);
        items.add(item);
        return item;
    }

    public Optional<CartItem> findByVariantId(UUID variantId) {
        return items.stream().filter(item -> item.getVariantId().equals(variantId)).findFirst();
    }

    public Optional<CartItem> findByItemId(UUID itemId) {
        return items.stream().filter(item -> itemId.equals(item.getId())).findFirst();
    }

    public boolean removeItem(UUID itemId) {
        return items.removeIf(item -> itemId.equals(item.getId()));
    }

    public void clearItems() { items.clear(); }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public List<CartItem> getItems() { return items; }
}

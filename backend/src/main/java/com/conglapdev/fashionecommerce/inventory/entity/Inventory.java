package com.conglapdev.fashionecommerce.inventory.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inventory")
public class Inventory {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "variant_id", nullable = false, unique = true)
    private UUID variantId;
    @Column(nullable = false)
    private int quantity;
    @Column(name = "reserved_quantity", nullable = false)
    private int reservedQuantity;
    @Column(name = "reorder_threshold", nullable = false)
    private int reorderThreshold = 5;
    @Version
    @Column(nullable = false)
    private long version;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Inventory() {
    }

    public Inventory(UUID variantId, int quantity, int reservedQuantity, int reorderThreshold) {
        if (variantId == null || quantity < 0 || reservedQuantity < 0
                || reservedQuantity > quantity || reorderThreshold < 0) {
            throw new IllegalArgumentException("Invalid inventory state");
        }
        this.variantId = variantId;
        this.quantity = quantity;
        this.reservedQuantity = reservedQuantity;
        this.reorderThreshold = reorderThreshold;
    }

    public void reserve(int amount) {
        requirePositive(amount);
        if (amount > getAvailableQuantity()) throw new IllegalStateException("Insufficient stock");
        reservedQuantity += amount;
    }

    public void release(int amount) {
        requireReserved(amount);
        reservedQuantity -= amount;
    }

    public void consumeReserved(int amount) {
        requireReserved(amount);
        reservedQuantity -= amount;
        quantity -= amount;
    }

    public void updateByAdmin(int newQuantity, int newReorderThreshold) {
        if (newQuantity < reservedQuantity) throw new IllegalStateException("Quantity below reserved stock");
        if (newQuantity < 0 || newReorderThreshold < 0) throw new IllegalArgumentException("Invalid inventory state");
        quantity = newQuantity;
        reorderThreshold = newReorderThreshold;
    }

    public void restockReturn(int amount) {
        requirePositive(amount);
        quantity = Math.addExact(quantity, amount);
    }

    private void requireReserved(int amount) {
        requirePositive(amount);
        if (amount > reservedQuantity) throw new IllegalStateException("Reservation conflict");
    }

    private static void requirePositive(int amount) {
        if (amount <= 0) throw new IllegalArgumentException("Stock amount must be positive");
    }

    @PrePersist
    @PreUpdate
    void touch() {
        updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getVariantId() { return variantId; }
    public int getQuantity() { return quantity; }
    public int getReservedQuantity() { return reservedQuantity; }
    public int getAvailableQuantity() { return quantity - reservedQuantity; }
    public int getReorderThreshold() { return reorderThreshold; }
    public boolean isLowStock() { return getAvailableQuantity() <= reorderThreshold; }
    public long getVersion() { return version; }
    public Instant getUpdatedAt() { return updatedAt; }
}

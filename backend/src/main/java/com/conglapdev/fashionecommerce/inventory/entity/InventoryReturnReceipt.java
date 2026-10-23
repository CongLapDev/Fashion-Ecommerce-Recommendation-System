package com.conglapdev.fashionecommerce.inventory.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "inventory_return_receipts")
public class InventoryReturnReceipt {
    @Id @Column(name = "return_id") private UUID returnId;
    @Column(name = "items_fingerprint", nullable = false, length = 64) private String itemsFingerprint;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    protected InventoryReturnReceipt() {}
    public InventoryReturnReceipt(UUID returnId, String itemsFingerprint) {
        this.returnId = returnId;
        this.itemsFingerprint = itemsFingerprint;
        this.createdAt = Instant.now();
    }
    public String getItemsFingerprint() { return itemsFingerprint; }
}

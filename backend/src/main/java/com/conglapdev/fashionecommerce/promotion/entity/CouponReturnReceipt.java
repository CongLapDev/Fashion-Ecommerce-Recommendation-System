package com.conglapdev.fashionecommerce.promotion.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "coupon_return_receipts")
public class CouponReturnReceipt {
    @Id @Column(name = "return_id") private UUID returnId;
    @Column(name = "order_id", nullable = false, unique = true) private UUID orderId;
    @Column(name = "coupon_id", nullable = false) private UUID couponId;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    protected CouponReturnReceipt() {}
    public CouponReturnReceipt(UUID returnId, UUID orderId, UUID couponId) {
        this.returnId = returnId; this.orderId = orderId; this.couponId = couponId; this.createdAt = Instant.now();
    }
    public UUID getOrderId() { return orderId; }
    public UUID getCouponId() { return couponId; }
}

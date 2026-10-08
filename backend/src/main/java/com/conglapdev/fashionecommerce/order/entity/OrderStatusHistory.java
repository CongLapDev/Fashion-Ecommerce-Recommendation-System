package com.conglapdev.fashionecommerce.order.entity;

import com.conglapdev.fashionecommerce.order.domain.OrderStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "order_status_history")
public class OrderStatusHistory {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "order_id") private Order order;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 30) private OrderStatus status;
    @Column(columnDefinition = "TEXT") private String note;
    @Column(name = "changed_by") private UUID changedBy;
    @Column(name = "created_at", nullable = false, updatable = false) private Instant createdAt;

    protected OrderStatusHistory() {}
    OrderStatusHistory(Order order, OrderStatus status, String note, UUID changedBy, Instant createdAt) {
        this.order = order;
        this.status = status;
        this.note = note;
        this.changedBy = changedBy;
        this.createdAt = createdAt;
    }
    public UUID getId() { return id; }
    public OrderStatus getStatus() { return status; }
    public String getNote() { return note; }
    public UUID getChangedBy() { return changedBy; }
    public Instant getCreatedAt() { return createdAt; }
}

package com.conglapdev.fashionecommerce.order.entity;

import com.conglapdev.fashionecommerce.order.domain.OrderStatus;
import com.conglapdev.fashionecommerce.order.domain.PaymentStatus;
import com.conglapdev.fashionecommerce.order.domain.ReturnStatus;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpStatus;

@Entity
@Table(name = "order_returns")
public class OrderReturn {
    @Id @GeneratedValue(strategy = GenerationType.UUID) private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, unique = true) private Order order;
    @Column(name = "user_id", nullable = false) private UUID userId;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    private ReturnStatus status = ReturnStatus.REQUESTED;
    @Column(nullable = false, length = 1000) private String reason;
    @Column(name = "admin_note", length = 1000) private String adminNote;
    @Column(name = "requested_at", nullable = false) private Instant requestedAt;
    @Column(name = "decided_at") private Instant decidedAt;
    @Column(name = "decided_by") private UUID decidedBy;
    @Version @Column(nullable = false) private long version;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "updated_at", nullable = false) private Instant updatedAt;

    protected OrderReturn() {}

    public OrderReturn(Order order, String reason, Instant now) {
        this.order = order;
        this.userId = order.getUserId();
        this.reason = reason;
        this.requestedAt = now;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void approve(UUID adminId, String note, Instant now) {
        requireRequested();
        if ((order.getStatus() != OrderStatus.DELIVERED && order.getStatus() != OrderStatus.COMPLETED)
                || order.getPaymentStatus() != PaymentStatus.PAID) {
            throw new AppException(HttpStatus.CONFLICT, "RETURN_NOT_ELIGIBLE", "Order cannot be returned");
        }
        order.markReturnedByApprovedReturn();
        order.addHistory(OrderStatus.RETURNED, "Return approved; manual refund not confirmed", adminId, now);
        decide(ReturnStatus.APPROVED, adminId, note, now);
    }

    public void reject(UUID adminId, String note, Instant now) {
        requireRequested();
        if (note == null || note.isBlank()) {
            throw new AppException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Rejection reason is required");
        }
        decide(ReturnStatus.REJECTED, adminId, note, now);
    }

    private void requireRequested() {
        if (status != ReturnStatus.REQUESTED) {
            throw new AppException(HttpStatus.CONFLICT, "RETURN_ALREADY_DECIDED", "Return has already been decided");
        }
    }

    private void decide(ReturnStatus next, UUID adminId, String note, Instant now) {
        status = next;
        decidedBy = adminId;
        adminNote = note;
        decidedAt = now;
        updatedAt = now;
    }

    public UUID getId() { return id; }
    public Order getOrder() { return order; }
    public UUID getUserId() { return userId; }
    public ReturnStatus getStatus() { return status; }
    public String getReason() { return reason; }
    public String getAdminNote() { return adminNote; }
    public Instant getRequestedAt() { return requestedAt; }
    public Instant getDecidedAt() { return decidedAt; }
    public UUID getDecidedBy() { return decidedBy; }
    public long getVersion() { return version; }
}

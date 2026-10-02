package com.conglapdev.fashionecommerce.payment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "payment_transactions")
public class PaymentTransaction {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "order_id", nullable = false)
    private UUID orderId;

    @Column(name = "app_trans_id", nullable = false, unique = true, length = 100)
    private String appTransId;

    @Column(nullable = false, length = 30)
    private String method = "ZALOPAY";

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status = PaymentStatus.PENDING;

    @Column(name = "zp_trans_id", length = 100)
    private String zpTransId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "raw_response", columnDefinition = "jsonb")
    private Map<String, Object> rawResponse;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected PaymentTransaction() {}

    public PaymentTransaction(UUID orderId, String appTransId, BigDecimal amount, Instant now) {
        this.orderId = orderId;
        this.appTransId = appTransId;
        this.amount = amount;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void recordProviderResponse(Map<String, Object> response, Instant now) {
        rawResponse = copy(response);
        updatedAt = now;
    }

    public boolean succeed(String transactionId, Map<String, Object> response, Instant now) {
        if (status == PaymentStatus.SUCCESS) return false;
        status = PaymentStatus.SUCCESS;
        zpTransId = transactionId;
        rawResponse = copy(response);
        updatedAt = now;
        return true;
    }

    public boolean fail(Map<String, Object> response, Instant now) {
        if (status != PaymentStatus.PENDING) return false;
        status = PaymentStatus.FAILED;
        rawResponse = copy(response);
        updatedAt = now;
        return true;
    }

    public String paymentUrl() {
        if (rawResponse == null) return null;
        Object value = rawResponse.get("order_url");
        return value instanceof String url && !url.isBlank() ? url : null;
    }

    private static Map<String, Object> copy(Map<String, Object> response) {
        return response == null ? null : new LinkedHashMap<>(response);
    }

    public UUID getId() { return id; }
    public UUID getOrderId() { return orderId; }
    public String getAppTransId() { return appTransId; }
    public String getMethod() { return method; }
    public BigDecimal getAmount() { return amount; }
    public PaymentStatus getStatus() { return status; }
    public String getZpTransId() { return zpTransId; }
    public Map<String, Object> getRawResponse() { return rawResponse; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}

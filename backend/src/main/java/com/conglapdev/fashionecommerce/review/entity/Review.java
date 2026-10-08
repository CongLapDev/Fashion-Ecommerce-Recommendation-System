package com.conglapdev.fashionecommerce.review.entity;

import com.conglapdev.fashionecommerce.shared.exception.AppException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpStatus;

@Entity
@Table(name = "reviews")
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "product_id", nullable = false)
    private UUID productId;

    @Column(name = "order_item_id")
    private UUID orderItemId;

    @Column(nullable = false)
    private short rating;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReviewStatus status = ReviewStatus.PENDING;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Review() {}

    public Review(UUID userId, UUID productId, UUID orderItemId, int rating, String content) {
        if (rating < 1 || rating > 5) {
            throw new AppException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Rating must be between 1 and 5");
        }
        this.userId = userId;
        this.productId = productId;
        this.orderItemId = orderItemId;
        this.rating = (short) rating;
        this.content = content != null ? content.trim() : null;
        this.status = ReviewStatus.PENDING;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    /**
     * Approves the review.
     * Returns true if status changed from PENDING to APPROVED.
     * Returns false if already APPROVED (idempotent no-op).
     * Throws 400 INVALID_STATUS_TRANSITION if review is already in terminal REJECTED state.
     */
    public boolean approve() {
        if (this.status == ReviewStatus.APPROVED) {
            return false;
        }
        if (this.status == ReviewStatus.REJECTED) {
            throw new AppException(HttpStatus.BAD_REQUEST, "INVALID_STATUS_TRANSITION",
                    "Cannot approve a rejected review");
        }
        this.status = ReviewStatus.APPROVED;
        this.updatedAt = Instant.now();
        return true;
    }

    /**
     * Rejects the review.
     * Returns true if status changed from PENDING to REJECTED.
     * Returns false if already REJECTED (idempotent no-op).
     * Throws 400 INVALID_STATUS_TRANSITION if review is already in terminal APPROVED state.
     */
    public boolean reject() {
        if (this.status == ReviewStatus.REJECTED) {
            return false;
        }
        if (this.status == ReviewStatus.APPROVED) {
            throw new AppException(HttpStatus.BAD_REQUEST, "INVALID_STATUS_TRANSITION",
                    "Cannot reject an approved review");
        }
        this.status = ReviewStatus.REJECTED;
        this.updatedAt = Instant.now();
        return true;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getProductId() { return productId; }
    public UUID getOrderItemId() { return orderItemId; }
    public int getRating() { return rating; }
    public String getContent() { return content; }
    public ReviewStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}

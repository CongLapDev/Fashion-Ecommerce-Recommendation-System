package com.conglapdev.fashionecommerce.review.repository;

import com.conglapdev.fashionecommerce.review.entity.Review;
import com.conglapdev.fashionecommerce.review.entity.ReviewStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReviewRepository extends JpaRepository<Review, UUID> {

    boolean existsByUserIdAndProductId(UUID userId, UUID productId);

    boolean existsByOrderItemId(UUID orderItemId);

    Page<Review> findByProductIdAndStatus(UUID productId, ReviewStatus status, Pageable pageable);

    Page<Review> findByStatus(ReviewStatus status, Pageable pageable);

    @Query("SELECT r.productId FROM Review r WHERE r.id = :id")
    Optional<UUID> findProductIdById(@Param("id") UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Review r WHERE r.id = :id")
    Optional<Review> findByIdForUpdate(@Param("id") UUID id);

    @Query("""
        SELECT COALESCE(ROUND(AVG(r.rating) * 1.0, 2), 0.0) AS avgRating,
               COUNT(r) AS reviewCount
        FROM Review r
        WHERE r.productId = :productId AND r.status = com.conglapdev.fashionecommerce.review.entity.ReviewStatus.APPROVED
    """)
    RatingAggregateProjection getApprovedAggregate(@Param("productId") UUID productId);

    @Query("""
        SELECT r.rating AS rating, COUNT(r) AS count
        FROM Review r
        WHERE r.productId = :productId AND r.status = com.conglapdev.fashionecommerce.review.entity.ReviewStatus.APPROVED
        GROUP BY r.rating
    """)
    List<StarCountProjection> getApprovedStarBreakdown(@Param("productId") UUID productId);

    interface RatingAggregateProjection {
        Double getAvgRating();
        Long getReviewCount();
    }

    interface StarCountProjection {
        Integer getRating();
        Long getCount();
    }
}

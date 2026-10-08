package com.conglapdev.fashionecommerce.review.controller;

import com.conglapdev.fashionecommerce.review.dto.CreateReviewRequest;
import com.conglapdev.fashionecommerce.review.dto.ProductReviewSummaryResponse;
import com.conglapdev.fashionecommerce.review.dto.ReviewEligibilityResponse;
import com.conglapdev.fashionecommerce.review.dto.ReviewResponse;
import com.conglapdev.fashionecommerce.review.service.ReviewService;
import com.conglapdev.fashionecommerce.shared.api.ApiResponse;
import com.conglapdev.fashionecommerce.shared.api.PageResponse;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/v1")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping("/products/{productId}/reviews")
    public ApiResponse<PageResponse<ReviewResponse>> getProductReviews(
            @PathVariable UUID productId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "newest") String sort) {
        Page<ReviewResponse> result = reviewService.getProductReviews(productId, page, size, sort);
        return ApiResponse.success(PageResponse.from(result));
    }

    @GetMapping("/products/{productId}/reviews/summary")
    public ApiResponse<ProductReviewSummaryResponse> getProductReviewSummary(
            @PathVariable UUID productId) {
        return ApiResponse.success(reviewService.getProductReviewSummary(productId));
    }

    @GetMapping("/products/{productId}/reviews/eligibility")
    public ApiResponse<ReviewEligibilityResponse> getReviewEligibility(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID productId,
            @RequestParam(required = false) UUID orderItemId) {
        if (jwt == null) {
            throw new AppException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required");
        }
        return ApiResponse.success(reviewService.getEligibility(userId(jwt), productId, orderItemId));
    }

    @PostMapping("/reviews")
    public ResponseEntity<ApiResponse<ReviewResponse>> createReview(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateReviewRequest request) {
        if (jwt == null) {
            throw new AppException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentication required");
        }
        ReviewResponse created = reviewService.createReview(userId(jwt), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(created, "Review submitted and awaiting moderation"));
    }

    private static UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}

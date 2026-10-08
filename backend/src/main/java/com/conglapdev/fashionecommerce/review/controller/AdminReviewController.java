package com.conglapdev.fashionecommerce.review.controller;

import com.conglapdev.fashionecommerce.review.dto.AdminReviewResponse;
import com.conglapdev.fashionecommerce.review.dto.UpdateReviewStatusRequest;
import com.conglapdev.fashionecommerce.review.entity.ReviewStatus;
import com.conglapdev.fashionecommerce.review.service.AdminReviewService;
import com.conglapdev.fashionecommerce.shared.api.ApiResponse;
import com.conglapdev.fashionecommerce.shared.api.PageResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/v1/admin/reviews")
@PreAuthorize("hasAuthority('ROLE_ADMIN')")
public class AdminReviewController {

    private final AdminReviewService adminReviewService;

    public AdminReviewController(AdminReviewService adminReviewService) {
        this.adminReviewService = adminReviewService;
    }

    @GetMapping
    public ApiResponse<PageResponse<AdminReviewResponse>> getReviews(
            @RequestParam(required = false) ReviewStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<AdminReviewResponse> result = adminReviewService.getReviews(status, page, size);
        return ApiResponse.success(PageResponse.from(result));
    }

    @PutMapping("/{id}/status")
    public ApiResponse<AdminReviewResponse> updateStatus(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateReviewStatusRequest request) {
        AdminReviewResponse updated = adminReviewService.updateReviewStatus(id, request.status());
        return ApiResponse.success(updated, "Review status updated successfully");
    }
}

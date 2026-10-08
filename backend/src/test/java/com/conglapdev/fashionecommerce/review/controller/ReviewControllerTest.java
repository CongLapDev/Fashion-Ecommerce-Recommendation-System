package com.conglapdev.fashionecommerce.review.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.review.dto.ProductReviewSummaryResponse;
import com.conglapdev.fashionecommerce.review.dto.ReviewEligibilityResponse;
import com.conglapdev.fashionecommerce.review.dto.ReviewResponse;
import com.conglapdev.fashionecommerce.review.entity.ReviewStatus;
import com.conglapdev.fashionecommerce.review.service.ReviewService;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestMessagingConfig.class)
class ReviewControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean ReviewService reviewService;

    @Test
    void publicGetProductReviews_allowedWithoutAuth() throws Exception {
        UUID productId = UUID.randomUUID();
        when(reviewService.getProductReviews(eq(productId), eq(0), eq(10), eq("newest")))
                .thenReturn(new PageImpl<>(List.of(
                        new ReviewResponse(UUID.randomUUID(), productId, "Alice", null, 5, "Nice", ReviewStatus.APPROVED, Instant.now())
                )));

        mvc.perform(get("/v1/products/{id}/reviews", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].rating").value(5))
                .andExpect(jsonPath("$.data.content[0].authorName").value("Alice"));
    }

    @Test
    void publicGetProductReviewSummary_allowedWithoutAuth() throws Exception {
        UUID productId = UUID.randomUUID();
        when(reviewService.getProductReviewSummary(productId))
                .thenReturn(new ProductReviewSummaryResponse(productId, new BigDecimal("4.50"), 10L, Map.of(5, 7L, 4, 3L)));

        mvc.perform(get("/v1/products/{id}/reviews/summary", productId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.avgRating").value(4.50))
                .andExpect(jsonPath("$.data.reviewCount").value(10));
    }

    @Test
    void getEligibility_unauthenticated_returns401() throws Exception {
        UUID productId = UUID.randomUUID();
        mvc.perform(get("/v1/products/{id}/reviews/eligibility", productId))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getEligibility_authenticated_returnsEligibility() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID orderItemId = UUID.randomUUID();
        when(reviewService.getEligibility(userId, productId, orderItemId))
                .thenReturn(ReviewEligibilityResponse.eligible(orderItemId));

        mvc.perform(get("/v1/products/{id}/reviews/eligibility", productId)
                        .queryParam("orderItemId", orderItemId.toString())
                        .with(jwt().jwt(j -> j.subject(userId.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.eligible").value(true))
                .andExpect(jsonPath("$.data.orderItemId").value(orderItemId.toString()));
    }

    @Test
    void createReview_unauthenticated_returns401() throws Exception {
        mvc.perform(post("/v1/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":\"" + UUID.randomUUID() + "\",\"rating\":5}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createReview_invalidRating_returns400() throws Exception {
        UUID userId = UUID.randomUUID();
        mvc.perform(post("/v1/reviews")
                        .with(jwt().jwt(j -> j.subject(userId.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":\"" + UUID.randomUUID() + "\",\"rating\":7}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void createReview_contentOver1000Characters_returns400() throws Exception {
        UUID userId = UUID.randomUUID();
        mvc.perform(post("/v1/reviews")
                        .with(jwt().jwt(j -> j.subject(userId.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":\"" + UUID.randomUUID() + "\",\"rating\":5,\"content\":\""
                                + "a".repeat(1001) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @Test
    void createReview_valid_returns201WithPending() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID reviewId = UUID.randomUUID();
        when(reviewService.createReview(eq(userId), any()))
                .thenReturn(new ReviewResponse(reviewId, productId, "Bob", null, 5, "Awesome", ReviewStatus.PENDING, Instant.now()));

        mvc.perform(post("/v1/reviews")
                        .with(jwt().jwt(j -> j.subject(userId.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":\"" + productId + "\",\"rating\":5,\"content\":\"Awesome\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.rating").value(5));
    }
}

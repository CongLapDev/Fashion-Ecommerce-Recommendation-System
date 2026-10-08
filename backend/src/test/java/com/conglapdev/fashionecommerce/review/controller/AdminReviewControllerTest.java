package com.conglapdev.fashionecommerce.review.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.review.dto.AdminReviewResponse;
import com.conglapdev.fashionecommerce.review.entity.ReviewStatus;
import com.conglapdev.fashionecommerce.review.service.AdminReviewService;
import java.time.Instant;
import java.util.List;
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
class AdminReviewControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean AdminReviewService adminReviewService;

    @Test
    void getReviews_unauthenticated_returns401() throws Exception {
        mvc.perform(get("/v1/admin/reviews"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getReviews_customerRole_returns403() throws Exception {
        mvc.perform(get("/v1/admin/reviews")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void getReviews_adminRole_returns200() throws Exception {
        when(adminReviewService.getReviews(eq(ReviewStatus.PENDING), eq(0), eq(20)))
                .thenReturn(new PageImpl<>(List.of(
                        new AdminReviewResponse(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                                "cust@test.com", "Cust", 5, "Good", ReviewStatus.PENDING, Instant.now(), Instant.now())
                )));

        mvc.perform(get("/v1/admin/reviews?status=PENDING")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].userEmail").value("cust@test.com"));
    }

    @Test
    void updateStatus_adminRole_updatesStatus() throws Exception {
        UUID reviewId = UUID.randomUUID();
        when(adminReviewService.updateReviewStatus(eq(reviewId), eq(ReviewStatus.APPROVED)))
                .thenReturn(new AdminReviewResponse(reviewId, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                        "cust@test.com", "Cust", 5, "Good", ReviewStatus.APPROVED, Instant.now(), Instant.now()));

        mvc.perform(put("/v1/admin/reviews/{id}/status", reviewId)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"APPROVED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));
    }
}

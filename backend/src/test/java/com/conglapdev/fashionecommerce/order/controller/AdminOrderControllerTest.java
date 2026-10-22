package com.conglapdev.fashionecommerce.order.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.order.domain.OrderStatus;
import com.conglapdev.fashionecommerce.order.domain.PaymentMethod;
import com.conglapdev.fashionecommerce.order.domain.PaymentStatus;
import com.conglapdev.fashionecommerce.order.dto.AdminOrderSummaryResponse;
import com.conglapdev.fashionecommerce.order.dto.OrderWorkQueueResponse;
import com.conglapdev.fashionecommerce.order.service.OrderService;
import com.conglapdev.fashionecommerce.shared.api.PageResponse;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestMessagingConfig.class)
class AdminOrderControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean OrderService orders;

    @Test
    void adminCanListAndFilterAllOrders() throws Exception {
        var summary = new AdminOrderSummaryResponse(UUID.randomUUID(), "FS-20261005-00002",
                OrderStatus.CONFIRMED, PaymentStatus.PAID, PaymentMethod.ZALOPAY,
                new BigDecimal("326100"), Instant.parse("2026-10-05T01:00:00Z"), "Test Recipient", "0900000000", 3);
        when(orders.listForWorkbench(OrderStatus.CONFIRMED, PaymentStatus.PAID, PaymentMethod.ZALOPAY, "00002", 0, 20, false))
                .thenReturn(new PageResponse<>(List.of(summary), 0, 20, 1, 1, true));

        mvc.perform(get("/v1/admin/orders")
                        .param("status", "CONFIRMED")
                        .param("paymentStatus", "PAID")
                        .param("paymentMethod", "ZALOPAY")
                        .param("search", "00002")
                        .with(adminJwt(UUID.randomUUID())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].orderNumber").value("FS-20261005-00002"))
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].recipientName").value("Test Recipient"))
                .andExpect(jsonPath("$.data.content[0].itemQuantity").value(3));
    }

    @Test
    void workQueueIsAdminOnlyAndNotAnOrderIdRoute() throws Exception {
        when(orders.workQueue()).thenReturn(new OrderWorkQueueResponse(2, 3, 4, 5, 20, UUID.randomUUID()));
        mvc.perform(get("/v1/admin/orders/work-queue").with(adminJwt(UUID.randomUUID())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.codPending").value(2));
        mvc.perform(get("/v1/admin/orders/work-queue").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void customerCannotAccessAdminOrders() throws Exception {
        mvc.perform(get("/v1/admin/orders")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanMoveConfirmedOrderToProcessing() throws Exception {
        UUID adminId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        when(orders.updateStatus(eq(adminId), eq(orderId), any())).thenReturn(null);

        mvc.perform(patch("/v1/admin/orders/{orderId}/status", orderId)
                        .with(adminJwt(adminId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"PROCESSING\",\"note\":\"Preparing order\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void invalidAdminTransitionReturnsBadRequest() throws Exception {
        UUID adminId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        when(orders.updateStatus(eq(adminId), eq(orderId), any()))
                .thenThrow(new AppException(HttpStatus.BAD_REQUEST, "INVALID_STATUS_TRANSITION",
                        "Order status transition is not allowed"));

        mvc.perform(patch("/v1/admin/orders/{orderId}/status", orderId)
                        .with(adminJwt(adminId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"SHIPPED\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_STATUS_TRANSITION"));
    }

    private static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor adminJwt(UUID adminId) {
        return jwt().jwt(value -> value.subject(adminId.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }
}

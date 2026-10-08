package com.conglapdev.fashionecommerce.order.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.order.domain.OrderStatus;
import com.conglapdev.fashionecommerce.order.domain.PaymentMethod;
import com.conglapdev.fashionecommerce.order.domain.PaymentStatus;
import com.conglapdev.fashionecommerce.order.dto.CheckoutResponse;
import com.conglapdev.fashionecommerce.order.service.OrderCheckoutService;
import com.conglapdev.fashionecommerce.order.service.OrderService;
import com.conglapdev.fashionecommerce.shared.api.PageResponse;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import java.math.BigDecimal;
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
class OrderControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean OrderCheckoutService checkout;
    @MockitoBean OrderService orders;

    @Test
    void codAndZaloPayCheckoutReturnCreated() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID addressId = UUID.randomUUID();
        when(checkout.checkout(eq(userId), any())).thenReturn(new CheckoutResponse(
                UUID.randomUUID(), "FS-20261005-00001", OrderStatus.CONFIRMED,
                PaymentStatus.PENDING, PaymentMethod.COD, new BigDecimal("130000.00"), null));

        mvc.perform(post("/v1/orders/checkout").with(customer(userId)).contentType(MediaType.APPLICATION_JSON)
                        .content(body(addressId, "COD")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.orderNumber").value("FS-20261005-00001"));

        when(checkout.checkout(eq(userId), any())).thenReturn(new CheckoutResponse(
                UUID.randomUUID(), "FS-20261005-00002", OrderStatus.PENDING,
                PaymentStatus.PENDING, PaymentMethod.ZALOPAY, new BigDecimal("130000.00"),
                "https://sandbox.example/pay"));
        mvc.perform(post("/v1/orders/checkout").with(customer(userId)).contentType(MediaType.APPLICATION_JSON)
                        .content(body(addressId, "ZALOPAY")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.paymentUrl").value("https://sandbox.example/pay"));
    }

    @Test
    void validationAuthenticationOwnershipAndTransitionErrorsUseExpectedStatuses() throws Exception {
        mvc.perform(post("/v1/orders/checkout").with(customer(UUID.randomUUID()))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
        mvc.perform(get("/v1/orders")).andExpect(status().isUnauthorized());

        UUID userId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        when(orders.get(userId, orderId)).thenThrow(
                new AppException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order was not found"));
        mvc.perform(get("/v1/orders/{id}", orderId).with(customer(userId)))
                .andExpect(status().isNotFound());

        when(orders.cancel(eq(userId), eq(orderId), any())).thenThrow(
                new AppException(HttpStatus.BAD_REQUEST, "INVALID_STATUS_TRANSITION", "Invalid"));
        mvc.perform(post("/v1/orders/{id}/cancel", orderId).with(customer(userId))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_STATUS_TRANSITION"));
    }

    @Test
    void listSupportsPagingAndStatusFilter() throws Exception {
        UUID userId = UUID.randomUUID();
        when(orders.list(userId, OrderStatus.PENDING, 0, 10))
                .thenReturn(new PageResponse<>(List.of(), 0, 10, 0, 0, true));
        mvc.perform(get("/v1/orders?status=PENDING&page=0&size=10").with(customer(userId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isArray());
    }

    private static String body(UUID addressId, String paymentMethod) {
        return "{\"addressId\":\"" + addressId + "\",\"paymentMethod\":\"" + paymentMethod
                + "\",\"shippingMethod\":\"STANDARD\"}";
    }

    private static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor customer(UUID id) {
        return jwt().jwt(token -> token.subject(id.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
    }
}

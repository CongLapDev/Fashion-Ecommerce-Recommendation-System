package com.conglapdev.fashionecommerce.order.controller;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.conglapdev.fashionecommerce.order.domain.ReturnStatus;
import com.conglapdev.fashionecommerce.order.dto.*;
import com.conglapdev.fashionecommerce.order.service.OrderReturnService;
import com.conglapdev.fashionecommerce.shared.api.PageResponse;
import com.conglapdev.fashionecommerce.shared.config.SecurityConfig;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({OrderReturnController.class, AdminReturnController.class})
@Import(SecurityConfig.class)
@ActiveProfiles("test")
class OrderReturnControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean OrderReturnService returns;
    @MockitoBean com.conglapdev.fashionecommerce.shared.read.UserReadPort users;
    final UUID user = UUID.randomUUID(), order = UUID.randomUUID(), id = UUID.randomUUID();

    @Test void customerCanCheckRequestAndReadOwnReturn() throws Exception {
        when(returns.eligibility(user, order)).thenReturn(new ReturnEligibilityResponse(true, null, Instant.now(), Instant.now()));
        when(returns.request(eq(user), eq(order), any())).thenReturn(summary());
        when(returns.getOwned(user, order)).thenReturn(summary());
        mvc.perform(get("/v1/orders/{id}/return-eligibility", order).with(customer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.eligible").value(true));
        mvc.perform(post("/v1/orders/{id}/return-request", order).with(customer()).contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"Does not fit\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("REQUESTED"));
        mvc.perform(get("/v1/orders/{id}/return-request", order).with(customer()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.orderId").value(order.toString()));
    }

    @Test void customerCannotAccessAnyAdminEndpointAndGuestCannotRequest() throws Exception {
        for (String path : List.of("/v1/admin/returns", "/v1/admin/returns/pending-count", "/v1/admin/returns/" + id)) {
            mvc.perform(get(path).with(customer())).andExpect(status().isForbidden());
        }
        for (String action : List.of("approve", "reject")) {
            mvc.perform(post("/v1/admin/returns/{id}/{action}", id, action).with(customer())
                    .contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":0,\"reason\":\"Rejected\"}"))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(post("/v1/orders/{id}/return-request", order).contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\"reason\"}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(returns);
    }

    @Test void adminCanListCountReadAndDecide() throws Exception {
        when(returns.list(ReturnStatus.REQUESTED, "00001", 0, 20)).thenReturn(new PageResponse<>(List.of(summary()), 0, 20, 1, 1, true));
        when(returns.pendingCount()).thenReturn(1L);
        when(returns.detail(id)).thenReturn(null);
        when(returns.approve(eq(user), eq(id), any())).thenReturn(summary());
        when(returns.reject(eq(user), eq(id), any())).thenReturn(summary());
        mvc.perform(get("/v1/admin/returns").param("status", "REQUESTED").param("search", "00001").with(admin()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(1));
        mvc.perform(get("/v1/admin/returns/pending-count").with(admin()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.count").value(1));
        mvc.perform(get("/v1/admin/returns/{id}", id).with(admin())).andExpect(status().isOk());
        mvc.perform(post("/v1/admin/returns/{id}/approve", id).with(admin()).contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":0}"))
                .andExpect(status().isOk());
        mvc.perform(post("/v1/admin/returns/{id}/reject", id).with(admin()).contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":0,\"reason\":\"Not accepted\"}"))
                .andExpect(status().isOk());
        verify(returns).approve(eq(user), eq(id), any());
        verify(returns).reject(eq(user), eq(id), any());
    }

    @Test void blankReasonMissingVersionBadIdAndStatusAreValidationErrors() throws Exception {
        mvc.perform(post("/v1/orders/{id}/return-request", order).with(customer()).contentType(MediaType.APPLICATION_JSON).content("{\"reason\":\" \"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/v1/admin/returns/{id}/approve", id).with(admin()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/v1/admin/returns/{id}/reject", id).with(admin()).contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":0,\"reason\":\" \"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/v1/admin/returns/not-an-id").with(admin())).andExpect(status().isBadRequest());
        mvc.perform(get("/v1/admin/returns").param("status", "RECEIVED").with(admin())).andExpect(status().isBadRequest());
        verifyNoInteractions(returns);
    }

    @Test void ownershipAndVersionConflictHaveStableErrorCodes() throws Exception {
        when(returns.getOwned(user, order)).thenThrow(new AppException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order not found"));
        when(returns.approve(eq(user), eq(id), any())).thenThrow(new AppException(HttpStatus.CONFLICT, "RETURN_VERSION_CONFLICT", "Reload"));
        mvc.perform(get("/v1/orders/{id}/return-request", order).with(customer())).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("ORDER_NOT_FOUND"));
        mvc.perform(post("/v1/admin/returns/{id}/approve", id).with(admin()).contentType(MediaType.APPLICATION_JSON).content("{\"expectedVersion\":0}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("RETURN_VERSION_CONFLICT"));
    }

    private ReturnSummaryResponse summary() { return new ReturnSummaryResponse(id, order, "FS-20261021-00001", user, ReturnStatus.REQUESTED, "reason", null, Instant.now(), null, null, 0, "Customer", java.math.BigDecimal.TEN); }
    private org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor customer() {
        return jwt().jwt(value -> value.subject(user.toString())).authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
    }
    private org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor admin() {
        return jwt().jwt(value -> value.subject(user.toString())).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }
}

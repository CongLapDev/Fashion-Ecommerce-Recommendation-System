package com.conglapdev.fashionecommerce.inventory.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.inventory.dto.InventoryResponse;
import com.conglapdev.fashionecommerce.inventory.service.InventoryService;
import com.conglapdev.fashionecommerce.inventory.domain.StockStatus;
import com.conglapdev.fashionecommerce.shared.api.PageResponse;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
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
class AdminInventoryControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean InventoryService inventory;

    @Test
    void customerCannotAccessAdminInventory() throws Exception {
        mvc.perform(get("/v1/admin/inventory")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanFilterAndPageInventory() throws Exception {
        UUID variantId = UUID.randomUUID();
        var response = item(variantId, "M", "Black");
        when(inventory.list(eq(0), eq(20), any(), eq(variantId), eq(true), eq("shirt")))
                .thenReturn(new PageResponse<>(List.of(response), 0, 20, 1, 1, true));

        mvc.perform(get("/v1/admin/inventory")
                        .param("variantId", variantId.toString()).param("lowStock", "true").param("q", "shirt")
                        .with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].size").value("M"))
                .andExpect(jsonPath("$.data.content[0].color").value("Black"))
                .andExpect(jsonPath("$.data.content[0].availableQuantity").value(8))
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    void adminInventoryResponseKeepsNullableVariantAttributes() throws Exception {
        UUID variantId = UUID.randomUUID();
        when(inventory.list(eq(0), eq(20), any(), eq(variantId), any(), any()))
                .thenReturn(new PageResponse<>(List.of(item(variantId, null, null)), 0, 20, 1, 1, true));

        mvc.perform(get("/v1/admin/inventory")
                        .param("variantId", variantId.toString())
                        .with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].size").value(nullValue()))
                .andExpect(jsonPath("$.data.content[0].color").value(nullValue()));
    }

    @Test
    void dashboardFiltersReachServerAndInvalidStockStateIsRejected() throws Exception {
        when(inventory.list(eq(0), eq(20), any(), any(), any(), any(), eq(StockStatus.OUT_OF_STOCK), eq(true)))
                .thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0, true));
        mvc.perform(get("/v1/admin/inventory").param("stockStatus", "OUT_OF_STOCK").param("activeOnly", "true").with(adminJwt()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.totalElements").value(0));
        mvc.perform(get("/v1/admin/inventory").param("stockStatus", "UNKNOWN").with(adminJwt()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void adminCanSetAbsoluteInventory() throws Exception {
        UUID variantId = UUID.randomUUID();
        when(inventory.update(eq(variantId), any())).thenReturn(item(variantId, "M", "Black"));

        mvc.perform(put("/v1/admin/inventory/{variantId}", variantId).with(adminJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":10,\"reorderThreshold\":5,\"expectedVersion\":0}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.quantity").value(10));
    }

    @Test
    void invalidBodyAndUuidReturnValidationError() throws Exception {
        mvc.perform(put("/v1/admin/inventory/not-a-uuid").with(adminJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        mvc.perform(put("/v1/admin/inventory/{variantId}", UUID.randomUUID()).with(adminJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));
    }

    @ParameterizedTest
    @MethodSource("publicErrors")
    void publicInventoryErrorsUseStandardEnvelope(String code, HttpStatus httpStatus) throws Exception {
        UUID variantId = UUID.randomUUID();
        when(inventory.update(eq(variantId), any()))
                .thenThrow(new AppException(httpStatus, code, "Inventory error"));

        mvc.perform(put("/v1/admin/inventory/{variantId}", variantId).with(adminJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":10,\"reorderThreshold\":5,\"expectedVersion\":0}"))
                .andExpect(status().is(httpStatus.value()))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value(code));
    }

    static Stream<Arguments> publicErrors() {
        return Stream.of(
                Arguments.of("INVENTORY_NOT_FOUND", HttpStatus.NOT_FOUND),
                Arguments.of("INSUFFICIENT_STOCK", HttpStatus.CONFLICT),
                Arguments.of("QUANTITY_BELOW_RESERVED", HttpStatus.CONFLICT),
                Arguments.of("INVENTORY_VERSION_CONFLICT", HttpStatus.CONFLICT),
                Arguments.of("INVENTORY_LOCK_TIMEOUT", HttpStatus.CONFLICT),
                Arguments.of("RESERVATION_CONFLICT", HttpStatus.CONFLICT));
    }

    private static InventoryResponse item(UUID variantId, String size, String color) {
        return new InventoryResponse(UUID.randomUUID(), variantId, "SKU-1", size, color, true,
                UUID.randomUUID(), "Shirt", 10, 2, 8, 5, false, 0, Instant.now());
    }

    private static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor adminJwt() {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }
}

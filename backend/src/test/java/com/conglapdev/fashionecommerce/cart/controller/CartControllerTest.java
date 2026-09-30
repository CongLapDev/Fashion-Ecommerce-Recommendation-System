package com.conglapdev.fashionecommerce.cart.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.cart.dto.CartMergeResponse;
import com.conglapdev.fashionecommerce.cart.dto.CartResponse;
import com.conglapdev.fashionecommerce.cart.service.CartService;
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
class CartControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean CartService carts;

    @Test
    void authenticatedCustomerCanUseCrudAndMerge() throws Exception {
        var empty = new CartResponse(List.of(), BigDecimal.ZERO);
        when(carts.get(any())).thenReturn(empty);
        when(carts.add(any(), any())).thenReturn(empty);
        when(carts.update(any(), any(), any())).thenReturn(empty);
        when(carts.merge(any(), any())).thenReturn(new CartMergeResponse(empty, List.of()));

        mvc.perform(get("/v1/cart").with(customer())).andExpect(status().isOk());
        mvc.perform(post("/v1/cart/items").with(customer()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"variantId\":\"" + UUID.randomUUID() + "\",\"quantity\":1}"))
                .andExpect(status().isCreated());
        mvc.perform(put("/v1/cart/items/{id}", UUID.randomUUID()).with(customer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":2}"))
                .andExpect(status().isOk());
        mvc.perform(delete("/v1/cart/items/{id}", UUID.randomUUID()).with(customer()))
                .andExpect(status().isNoContent());
        mvc.perform(post("/v1/cart/merge").with(customer()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":1,\"items\":[]}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.skippedItems").isArray());
    }

    @Test
    void invalidQuantityAndServiceErrorUseStandardEnvelope() throws Exception {
        mvc.perform(post("/v1/cart/items").with(customer()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"variantId\":\"" + UUID.randomUUID() + "\",\"quantity\":11}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_ERROR"));

        UUID itemId = UUID.randomUUID();
        when(carts.update(any(), eq(itemId), any())).thenThrow(
                new AppException(HttpStatus.NOT_FOUND, "CART_ITEM_NOT_FOUND", "Cart item not found"));
        mvc.perform(put("/v1/cart/items/{id}", itemId).with(customer())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":2}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("CART_ITEM_NOT_FOUND"));
    }

    private static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor customer() {
        return jwt().jwt(token -> token.subject(UUID.randomUUID().toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
    }
}

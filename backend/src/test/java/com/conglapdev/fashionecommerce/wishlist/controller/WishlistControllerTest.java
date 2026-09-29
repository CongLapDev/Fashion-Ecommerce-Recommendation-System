package com.conglapdev.fashionecommerce.wishlist.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.wishlist.dto.WishlistResponse;
import com.conglapdev.fashionecommerce.wishlist.service.WishlistService;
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
class WishlistControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean WishlistService wishlist;

    @Test
    void guestIsRejectedAndCustomerCanUseCrud() throws Exception {
        when(wishlist.get(any())).thenReturn(new WishlistResponse(List.of()));
        mvc.perform(get("/v1/wishlist")).andExpect(status().isUnauthorized());
        mvc.perform(get("/v1/wishlist").with(customer())).andExpect(status().isOk());
        mvc.perform(post("/v1/wishlist/items").with(customer()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isCreated());
        mvc.perform(delete("/v1/wishlist/items/{id}", UUID.randomUUID()).with(customer()))
                .andExpect(status().isNoContent());
    }

    @Test
    void duplicateWishlistItemUsesPublicErrorCode() throws Exception {
        when(wishlist.add(any(), any())).thenThrow(
                new AppException(HttpStatus.CONFLICT, "WISHLIST_ITEM_EXISTS", "Already in wishlist"));
        mvc.perform(post("/v1/wishlist/items").with(customer()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productId\":\"" + UUID.randomUUID() + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("WISHLIST_ITEM_EXISTS"));
    }

    private static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor customer() {
        return jwt().jwt(token -> token.subject(UUID.randomUUID().toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
    }
}

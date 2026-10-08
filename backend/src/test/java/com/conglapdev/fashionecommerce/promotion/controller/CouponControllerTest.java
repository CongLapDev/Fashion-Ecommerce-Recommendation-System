package com.conglapdev.fashionecommerce.promotion.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.promotion.dto.CouponValidationResponse;
import com.conglapdev.fashionecommerce.promotion.entity.Coupon;
import com.conglapdev.fashionecommerce.promotion.service.PromotionService;
import com.conglapdev.fashionecommerce.shared.api.PageResponse;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import java.math.BigDecimal;
import java.util.List;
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
class CouponControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean PromotionService promotion;

    @Test
    void customerCanValidateCouponButAnonymousCannot() throws Exception {
        when(promotion.validate(any())).thenReturn(new CouponValidationResponse("SAVE10",
                Coupon.Type.PERCENTAGE, new BigDecimal("100.00"), new BigDecimal("100.00"),
                new BigDecimal("10.00"), new BigDecimal("90.00")));
        String body = "{\"code\":\"SAVE10\",\"items\":[{\"variantId\":\"11111111-1111-1111-1111-111111111111\",\"quantity\":1}]}";

        mvc.perform(post("/v1/coupons/validate").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/v1/coupons/validate").with(jwt()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.discountAmount").value(10.00));
    }

    @Test
    void validationErrorsUseStableCode() throws Exception {
        when(promotion.validate(any())).thenThrow(new AppException(
                HttpStatus.BAD_REQUEST, "COUPON_EXPIRED", "Coupon has expired"));

        mvc.perform(post("/v1/coupons/validate").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"OLD\",\"items\":[{\"variantId\":\"11111111-1111-1111-1111-111111111111\",\"quantity\":1}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("COUPON_EXPIRED"));
    }

    @Test
    void onlyAdminCanListCoupons() throws Exception {
        when(promotion.list(any(Integer.class), any(Integer.class), any(), any()))
                .thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0, true));

        mvc.perform(get("/v1/admin/coupons").with(jwt()
                        .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isForbidden());
        mvc.perform(get("/v1/admin/coupons").with(jwt()
                        .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());
    }
}

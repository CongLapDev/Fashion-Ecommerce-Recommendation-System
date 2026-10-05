package com.conglapdev.fashionecommerce.payment.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.payment.service.ZaloPayReturnResponse;
import com.conglapdev.fashionecommerce.payment.service.ZaloPayReturnService;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestMessagingConfig.class)
class ZaloPayReturnControllerTest {
    private static final String BODY = """
            {
              "appId":"2554",
              "appTransId":"261005_example",
              "pmcid":"0",
              "bankCode":"",
              "amount":"611100",
              "discountAmount":"0",
              "status":"-49",
              "checksum":"valid-checksum"
            }
            """;

    @Autowired MockMvc mvc;
    @MockitoBean ZaloPayReturnService returns;

    @Test
    void publicReturnVerificationRespondsWithReconciledOrder() throws Exception {
        UUID orderId = UUID.randomUUID();
        when(returns.verify(any())).thenReturn(new ZaloPayReturnResponse(
                orderId, "FS-20261005-00012", "CONFIRMED", "PAID",
                new BigDecimal("611100.00"), "261005_example"));

        mvc.perform(post("/v1/payments/zalopay/verify-return")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.orderId").value(orderId.toString()))
                .andExpect(jsonPath("$.data.orderNumber").value("FS-20261005-00012"))
                .andExpect(jsonPath("$.data.paymentStatus").value("PAID"));
    }

    @Test
    void invalidChecksumReturnsMappedBadRequest() throws Exception {
        when(returns.verify(any())).thenThrow(new AppException(
                HttpStatus.BAD_REQUEST, "INVALID_CHECKSUM", "Checksum is invalid"));

        mvc.perform(post("/v1/payments/zalopay/verify-return")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("INVALID_CHECKSUM"));
    }

    @Test
    void unknownTransactionReturnsNotFound() throws Exception {
        when(returns.verify(any())).thenThrow(new AppException(
                HttpStatus.NOT_FOUND, "TRANSACTION_NOT_FOUND", "Transaction was not found"));

        mvc.perform(post("/v1/payments/zalopay/verify-return")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("TRANSACTION_NOT_FOUND"));
    }
}

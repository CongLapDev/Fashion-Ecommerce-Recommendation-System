package com.conglapdev.fashionecommerce.payment.controller;

import com.conglapdev.fashionecommerce.payment.service.PaymentService;
import com.conglapdev.fashionecommerce.payment.service.ZaloPayCallbackResult;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/payments/zalopay")
public class ZaloPayCallbackController {
    private final PaymentService payments;

    public ZaloPayCallbackController(PaymentService payments) {
        this.payments = payments;
    }

    @PostMapping("/callback")
    public ZaloPayCallbackResult callback(@Valid @RequestBody ZaloPayCallbackRequest request) {
        return payments.handleCallback(request.data(), request.mac());
    }
}

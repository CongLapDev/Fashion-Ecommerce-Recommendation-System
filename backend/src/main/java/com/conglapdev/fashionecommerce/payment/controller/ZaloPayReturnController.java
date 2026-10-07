package com.conglapdev.fashionecommerce.payment.controller;

import com.conglapdev.fashionecommerce.payment.service.ZaloPayReturnResponse;
import com.conglapdev.fashionecommerce.payment.service.ZaloPayReturnService;
import com.conglapdev.fashionecommerce.shared.api.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/payments/zalopay")
public class ZaloPayReturnController {
    private final ZaloPayReturnService returns;

    public ZaloPayReturnController(ZaloPayReturnService returns) {
        this.returns = returns;
    }

    @PostMapping("/verify-return")
    public ApiResponse<ZaloPayReturnResponse> verifyReturn(@Valid @RequestBody ZaloPayReturnRequest request) {
        return ApiResponse.success(returns.verify(request));
    }
}

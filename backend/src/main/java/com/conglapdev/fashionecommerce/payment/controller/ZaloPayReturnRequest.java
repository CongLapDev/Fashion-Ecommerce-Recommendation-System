package com.conglapdev.fashionecommerce.payment.controller;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ZaloPayReturnRequest(
        @NotBlank String appId,
        @NotBlank String appTransId,
        @NotBlank String pmcid,
        @NotNull String bankCode,
        @NotBlank String amount,
        @NotBlank String discountAmount,
        @NotBlank String status,
        @NotBlank String checksum) {}

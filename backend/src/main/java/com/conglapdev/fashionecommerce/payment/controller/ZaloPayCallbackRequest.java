package com.conglapdev.fashionecommerce.payment.controller;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ZaloPayCallbackRequest(
        @NotBlank @Size(max = 65536) String data,
        @NotBlank @Size(max = 256) String mac,
        Integer type) {
    @Override
    public String toString() {
        return "ZaloPayCallbackRequest[data=***, mac=***, type=" + type + "]";
    }
}

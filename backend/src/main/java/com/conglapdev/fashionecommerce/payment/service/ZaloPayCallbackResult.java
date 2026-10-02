package com.conglapdev.fashionecommerce.payment.service;

import com.fasterxml.jackson.annotation.JsonProperty;

public record ZaloPayCallbackResult(
        @JsonProperty("return_code") int returnCode,
        @JsonProperty("return_message") String returnMessage) {
    public static ZaloPayCallbackResult success() { return new ZaloPayCallbackResult(1, "success"); }
    public static ZaloPayCallbackResult invalidMac() { return new ZaloPayCallbackResult(-1, "invalid mac"); }
    public static ZaloPayCallbackResult retry() { return new ZaloPayCallbackResult(0, "retry"); }
}

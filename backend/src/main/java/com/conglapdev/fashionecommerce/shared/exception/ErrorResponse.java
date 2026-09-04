package com.conglapdev.fashionecommerce.shared.exception;

import java.time.Instant;

public record ErrorResponse(boolean success, ErrorDetail error) {

    public static ErrorResponse of(String code, String message, String path) {
        return new ErrorResponse(false, new ErrorDetail(code, message, Instant.now(), path));
    }

    public record ErrorDetail(String code, String message, Instant timestamp, String path) {
    }
}

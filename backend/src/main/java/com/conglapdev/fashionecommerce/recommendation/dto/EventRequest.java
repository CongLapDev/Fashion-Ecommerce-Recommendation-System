package com.conglapdev.fashionecommerce.recommendation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import java.util.UUID;

public record EventRequest(
        @NotBlank String eventType,
        @NotNull UUID productId,
        Map<String, Object> metadata) {}

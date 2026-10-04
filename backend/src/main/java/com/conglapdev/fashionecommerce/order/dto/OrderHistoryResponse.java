package com.conglapdev.fashionecommerce.order.dto;

import com.conglapdev.fashionecommerce.order.domain.OrderStatus;
import java.time.Instant;
import java.util.UUID;

public record OrderHistoryResponse(
        UUID id, OrderStatus status, String note, UUID changedBy, Instant createdAt) {}

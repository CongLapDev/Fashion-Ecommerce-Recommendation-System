package com.conglapdev.fashionecommerce.order.dto;

import com.conglapdev.fashionecommerce.order.domain.ReturnStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ReturnSummaryResponse(UUID id, UUID orderId, String orderNumber, UUID userId, ReturnStatus status,
        String reason, String adminNote, Instant requestedAt, Instant decidedAt, UUID decidedBy, long version,
        String customerName, BigDecimal totalAmount) {}

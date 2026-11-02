package com.conglapdev.fashionecommerce.order.dto;

import java.time.Instant;

public record ReturnDetailResponse(ReturnSummaryResponse request, OrderDetailResponse order,
        String customerName, String customerEmail, String contactPhone, Instant deliveredAt, Instant deadline) {}

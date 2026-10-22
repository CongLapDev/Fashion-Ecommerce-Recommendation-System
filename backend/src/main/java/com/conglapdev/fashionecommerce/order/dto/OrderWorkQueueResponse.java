package com.conglapdev.fashionecommerce.order.dto;

import java.util.UUID;

public record OrderWorkQueueResponse(long codPending, long confirmed, long processing,
        long shipped, long total, UUID latestOrderId) {}

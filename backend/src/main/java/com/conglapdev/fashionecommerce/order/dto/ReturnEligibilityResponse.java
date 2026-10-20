package com.conglapdev.fashionecommerce.order.dto;

import java.time.Instant;

public record ReturnEligibilityResponse(boolean eligible, String reason, Instant deliveredAt, Instant deadline) {}

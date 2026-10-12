package com.conglapdev.fashionecommerce.recommendation.dto;

import java.util.UUID;

public record EventResponse(UUID eventId, String status, boolean sessionContextUpdated) {}

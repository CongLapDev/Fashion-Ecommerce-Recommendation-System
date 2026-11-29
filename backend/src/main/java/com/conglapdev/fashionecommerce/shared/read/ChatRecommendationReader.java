package com.conglapdev.fashionecommerce.shared.read;

import java.util.List;
import java.util.UUID;

public interface ChatRecommendationReader {
    List<UUID> discover(UUID userId, UUID sessionId);
}

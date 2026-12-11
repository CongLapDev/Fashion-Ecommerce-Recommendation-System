package com.conglapdev.fashionecommerce.recommendation.service;

import com.conglapdev.fashionecommerce.shared.read.ChatRecommendationReader;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ChatRecommendationAdapter implements ChatRecommendationReader {
    private final RecommendationServingService serving;
    public ChatRecommendationAdapter(RecommendationServingService serving) { this.serving = serving; }
    public List<UUID> discover(UUID userId, UUID sessionId) {
        return serving.recommend(userId, sessionId, null, 12).recommendations().stream().map(item -> item.productId()).toList();
    }
}

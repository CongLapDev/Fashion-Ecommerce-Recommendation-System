package com.conglapdev.fashionecommerce.recommendation.service;

import com.conglapdev.fashionecommerce.recommendation.model.PreferenceSnapshot;
import com.conglapdev.fashionecommerce.recommendation.model.PricePreference;
import com.conglapdev.fashionecommerce.user.entity.UserEventType;
import com.conglapdev.fashionecommerce.user.service.UserBehaviorReader;
import com.conglapdev.fashionecommerce.user.service.UserBehaviorReader.BehaviorEvent;
import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class PreferenceComputationService {
    private final UserBehaviorReader behavior;
    private final PreferenceSnapshotStore store;

    public PreferenceComputationService(UserBehaviorReader behavior, PreferenceSnapshotStore store) {
        this.behavior = behavior;
        this.store = store;
    }

    public PreferenceSnapshot computeSnapshot(UUID userId, java.time.Instant evaluationTime) {
        return computeSnapshot(userId, evaluationTime, behavior.findByUserUpTo(userId, evaluationTime));
    }

    PreferenceSnapshot computeSnapshot(UUID userId, java.time.Instant evaluationTime, List<BehaviorEvent> history) {
        List<BehaviorEvent> events = history.stream()
                .filter(event -> !event.createdAt().isAfter(evaluationTime)).toList();
        Map<UUID, Double> categoryScores = new HashMap<>();
        Map<UUID, Double> brandScores = new HashMap<>();
        List<BigDecimal> prices = new ArrayList<>();
        for (BehaviorEvent event : events) {
            double contribution = HybridScoring.contribution(event, evaluationTime);
            if (event.categoryId() != null) categoryScores.merge(event.categoryId(), contribution, Double::sum);
            UUID brandId = uuid(event.metadata().get("brandId"));
            if (brandId != null) brandScores.merge(brandId, contribution, Double::sum);
            if (isPriceObservation(event.eventType())) {
                BigDecimal price = decimal(event.metadata().get("price"));
                if (price != null && price.signum() > 0) prices.add(price);
            }
        }
        PreferenceSnapshot snapshot = new PreferenceSnapshot(userId, categoryScores, brandScores,
                pricePreference(prices), events.size(), evaluationTime);
        store.upsert(snapshot);
        return snapshot;
    }

    static BigDecimal percentile(List<BigDecimal> values, double percentile) {
        if (values.isEmpty()) return BigDecimal.ZERO;
        List<BigDecimal> sorted = values.stream().sorted(Comparator.naturalOrder()).toList();
        double position = percentile * (sorted.size() - 1);
        int lower = (int) Math.floor(position);
        int upper = (int) Math.ceil(position);
        if (lower == upper) return sorted.get(lower);
        BigDecimal fraction = BigDecimal.valueOf(position - lower);
        return sorted.get(lower).add(sorted.get(upper).subtract(sorted.get(lower)).multiply(fraction));
    }

    private static PricePreference pricePreference(List<BigDecimal> prices) {
        if (prices.isEmpty()) return PricePreference.empty();
        BigDecimal center = prices.stream().reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(prices.size()), MathContext.DECIMAL64);
        return new PricePreference(prices.size(), percentile(prices, 0.25), percentile(prices, 0.75), center);
    }

    private static boolean isPriceObservation(UserEventType type) {
        return type == UserEventType.ADD_TO_CART || type == UserEventType.ADD_TO_WISHLIST
                || type == UserEventType.PURCHASE;
    }

    private static BigDecimal decimal(Object value) {
        if (value instanceof BigDecimal decimal) return decimal;
        try { return value == null ? null : new BigDecimal(value.toString()); }
        catch (NumberFormatException ignored) { return null; }
    }

    private static UUID uuid(Object value) {
        try { return value == null ? null : UUID.fromString(value.toString()); }
        catch (IllegalArgumentException ignored) { return null; }
    }
}

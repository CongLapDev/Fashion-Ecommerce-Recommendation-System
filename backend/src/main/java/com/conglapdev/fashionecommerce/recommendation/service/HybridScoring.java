package com.conglapdev.fashionecommerce.recommendation.service;

import com.conglapdev.fashionecommerce.catalog.service.EventCatalogReader.ScoringProductSnapshot;
import com.conglapdev.fashionecommerce.recommendation.model.PricePreference;
import com.conglapdev.fashionecommerce.user.entity.UserEventType;
import com.conglapdev.fashionecommerce.user.service.UserBehaviorReader.BehaviorEvent;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class HybridScoring {
    private static final double DECAY_PER_DAY = 0.01;
    private static final double RATING_PRIOR_WEIGHT = 5.0;

    private HybridScoring() {}

    public static double normalized(double value, double maximum) {
        return maximum <= 0 ? 0 : clamp(value / maximum);
    }

    public static double popularitySignal(double value, double maximum) {
        return maximum <= 0 ? 0 : clamp(Math.log1p(Math.max(0, value)) / Math.log1p(maximum));
    }

    public static double catalogRatingMean(List<ScoringProductSnapshot> products) {
        double weighted = 0;
        long reviews = 0;
        for (ScoringProductSnapshot product : products) {
            if (product.reviewCount() <= 0) continue;
            weighted += product.reviewCount() * product.averageRating().doubleValue();
            reviews += product.reviewCount();
        }
        return reviews == 0 ? 0 : weighted / reviews;
    }

    public static double ratingSignal(ScoringProductSnapshot product, double catalogMean) {
        double count = Math.max(0, product.reviewCount());
        double rating = product.averageRating() == null ? 0 : product.averageRating().doubleValue();
        double weighted = count == 0 ? catalogMean
                : count / (count + RATING_PRIOR_WEIGHT) * rating
                + RATING_PRIOR_WEIGHT / (count + RATING_PRIOR_WEIGHT) * catalogMean;
        return clamp(weighted / 5.0);
    }

    public static double priceMultiplier(PricePreference preference, BigDecimal price) {
        if (preference == null || preference.observationCount() < 3 || preference.center() == null
                || preference.center().signum() <= 0 || price == null || price.signum() <= 0) return 1.0;
        if (price.compareTo(preference.p25()) >= 0 && price.compareTo(preference.p75()) <= 0) return 1.2;
        double deviation = price.subtract(preference.center()).abs()
                .divide(preference.center(), java.math.MathContext.DECIMAL64).doubleValue();
        return deviation <= 0.50 ? 1.0 : 0.8;
    }

    public static InteractionProfile interactions(List<BehaviorEvent> events, java.time.Instant evaluationTime) {
        Map<UUID, Double> totals = new HashMap<>();
        Set<UUID> purchased = new HashSet<>();
        for (BehaviorEvent event : events) {
            if (event.productId() == null || event.createdAt().isAfter(evaluationTime)) continue;
            totals.merge(event.productId(), contribution(event, evaluationTime), Double::sum);
            if (event.eventType() == UserEventType.PURCHASE) purchased.add(event.productId());
        }
        double maximum = totals.entrySet().stream().filter(entry -> !purchased.contains(entry.getKey()))
                .mapToDouble(Map.Entry::getValue).max().orElse(0);
        return new InteractionProfile(Map.copyOf(totals), Set.copyOf(purchased), maximum);
    }

    public static Map<UUID, Double> popularity(List<BehaviorEvent> events, java.time.Instant evaluationTime) {
        List<BehaviorEvent> eligible = events.stream().filter(event -> !event.createdAt().isAfter(evaluationTime)).toList();
        List<BehaviorEvent> accepted = new ArrayList<>(dailyCappedViews(eligible));
        eligible.stream().filter(event -> event.eventType() != UserEventType.VIEW_PRODUCT).forEach(accepted::add);
        Map<UUID, Double> totals = new HashMap<>();
        for (BehaviorEvent event : accepted) {
            if (event.productId() == null || event.createdAt().isAfter(evaluationTime)) continue;
            totals.merge(event.productId(), contribution(event, evaluationTime), Double::sum);
        }
        return Map.copyOf(totals);
    }

    public static List<BehaviorEvent> dailyCappedViews(List<BehaviorEvent> events) {
        Map<ViewDayKey, BehaviorEvent> latest = new HashMap<>();
        for (BehaviorEvent event : events) {
            if (event.eventType() != UserEventType.VIEW_PRODUCT || event.productId() == null) continue;
            String identity = event.userId() != null ? "u:" + event.userId()
                    : event.sessionId() != null ? "s:" + event.sessionId() : null;
            if (identity == null) continue;
            ViewDayKey key = new ViewDayKey(identity, event.productId(),
                    event.createdAt().atZone(ZoneOffset.UTC).toLocalDate());
            latest.merge(key, event, HybridScoring::newer);
        }
        return latest.values().stream().sorted(Comparator.comparing(BehaviorEvent::createdAt)
                .thenComparing(event -> event.eventId().toString())).toList();
    }

    public static double contribution(BehaviorEvent event, java.time.Instant evaluationTime) {
        double weight = switch (event.eventType()) {
            case VIEW_PRODUCT -> 1;
            case ADD_TO_CART -> 3;
            case ADD_TO_WISHLIST -> 4;
            case REVIEW -> 5;
            case PURCHASE -> 6 * Math.min(quantity(event), 3);
        };
        double ageDays = Math.max(0, Duration.between(event.createdAt(), evaluationTime).toMillis() / 86_400_000.0);
        return weight * Math.exp(-DECAY_PER_DAY * ageDays);
    }

    private static int quantity(BehaviorEvent event) {
        Object value = event.metadata().get("quantity");
        if (value instanceof Number number) return Math.max(1, number.intValue());
        try { return value == null ? 1 : Math.max(1, Integer.parseInt(value.toString())); }
        catch (NumberFormatException ignored) { return 1; }
    }

    private static BehaviorEvent newer(BehaviorEvent left, BehaviorEvent right) {
        int time = left.createdAt().compareTo(right.createdAt());
        if (time != 0) return time > 0 ? left : right;
        return left.eventId().toString().compareTo(right.eventId().toString()) > 0 ? left : right;
    }

    private static double clamp(double value) { return Math.max(0, Math.min(1, value)); }

    public record InteractionProfile(Map<UUID, Double> totals, Set<UUID> purchasedProducts, double maximumEligible) {
        public double signal(UUID productId) {
            if (purchasedProducts.contains(productId) || maximumEligible <= 0) return 0;
            return normalized(totals.getOrDefault(productId, 0.0), maximumEligible);
        }
    }

    private record ViewDayKey(String identity, UUID productId, java.time.LocalDate day) {}
}

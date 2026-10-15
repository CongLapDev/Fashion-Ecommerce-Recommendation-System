package com.conglapdev.fashionecommerce.recommendation.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.conglapdev.fashionecommerce.catalog.service.EventCatalogReader.ScoringProductSnapshot;
import com.conglapdev.fashionecommerce.recommendation.model.PricePreference;
import com.conglapdev.fashionecommerce.user.entity.UserEventType;
import com.conglapdev.fashionecommerce.user.service.UserBehaviorReader.BehaviorEvent;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class HybridScoringTest {
    @Test void futureViewCannotReplaceAValidViewBeforeDailyCap() {
        UUID user=UUID.randomUUID(), product=UUID.randomUUID();
        Instant evaluation=Instant.parse("2026-10-12T10:00:00Z");
        var valid=event(user,UserEventType.VIEW_PRODUCT,product,"2026-10-12T09:00:00Z");
        var future=event(user,UserEventType.VIEW_PRODUCT,product,"2026-10-12T11:00:00Z");

        assertThat(HybridScoring.popularity(List.of(valid,future),evaluation))
                .isEqualTo(HybridScoring.popularity(List.of(valid),evaluation));
    }

    @Test
    void tv01ZeroDenominatorsReturnZero() {
        assertThat(HybridScoring.normalized(5, 0)).isZero();
        assertThat(HybridScoring.popularitySignal(10, 0)).isZero();
        assertThat(HybridScoring.ratingSignal(product(0, "0"), 0)).isZero();
    }

    @Test
    void tv02PurchasedProductIsExcludedFromInteractionDenominator() {
        UUID purchased = UUID.randomUUID();
        UUID viewed = UUID.randomUUID();
        UUID carted = UUID.randomUUID();
        Instant time = Instant.parse("2026-10-12T10:00:00Z");
        List<BehaviorEvent> events = List.of(
                event(UserEventType.PURCHASE, purchased, time, Map.of("quantity", 1)),
                event(UserEventType.VIEW_PRODUCT, viewed, time, Map.of()),
                event(UserEventType.ADD_TO_CART, carted, time, Map.of()));

        HybridScoring.InteractionProfile profile = HybridScoring.interactions(events, time);

        assertThat(profile.signal(purchased)).isZero();
        assertThat(profile.signal(viewed)).isCloseTo(1.0 / 3.0, within(0.000001));
        assertThat(profile.signal(carted)).isEqualTo(1.0);
    }

    @Test
    void tv03BayesianRatingUsesWeightedCatalogMeanAndFixedM() {
        List<ScoringProductSnapshot> catalog = List.of(product(10, "4.5"), product(5, "3.0"));
        double catalogMean = HybridScoring.catalogRatingMean(catalog);

        assertThat(catalogMean).isEqualTo(4.0);
        assertThat(HybridScoring.ratingSignal(catalog.getFirst(), catalogMean))
                .isCloseTo(0.8666667, within(0.000001));
        assertThat(HybridScoring.ratingSignal(product(0, "0"), catalogMean)).isEqualTo(0.8);
    }

    @Test
    void tv04PercentileContinuousAndPriceBoundariesMatchSpec() {
        assertThat(PreferenceComputationService.percentile(
                List.of(bd(100), bd(200), bd(300), bd(400)), 0.25)).isEqualByComparingTo("175");
        assertThat(PreferenceComputationService.percentile(
                List.of(bd(100), bd(200), bd(300), bd(400)), 0.75)).isEqualByComparingTo("325");
        assertThat(PreferenceComputationService.percentile(
                List.of(bd(100), bd(200), bd(300), bd(400), bd(500)), 0.25)).isEqualByComparingTo("200");
        assertThat(PreferenceComputationService.percentile(
                List.of(bd(100), bd(200), bd(300), bd(400), bd(500)), 0.75)).isEqualByComparingTo("400");

        PricePreference preference = new PricePreference(3, bd(80), bd(120), bd(100));
        assertThat(HybridScoring.priceMultiplier(preference, bd(80))).isEqualTo(1.2);
        assertThat(HybridScoring.priceMultiplier(preference, bd(120))).isEqualTo(1.2);
        assertThat(HybridScoring.priceMultiplier(preference, bd(150))).isEqualTo(1.0);
        assertThat(HybridScoring.priceMultiplier(preference, bd(151))).isEqualTo(0.8);
        assertThat(HybridScoring.priceMultiplier(new PricePreference(2, bd(80), bd(120), bd(100)), bd(80)))
                .isEqualTo(1.0);
        assertThat(HybridScoring.priceMultiplier(new PricePreference(3, bd(0), bd(0), bd(0)), bd(80)))
                .isEqualTo(1.0);
    }

    @Test
    void tv11DailyViewCapKeepsLatestPerCanonicalIdentityProductUtcDay() {
        UUID product = UUID.randomUUID();
        UUID userOne = UUID.randomUUID();
        UUID userTwo = UUID.randomUUID();
        List<BehaviorEvent> events = List.of(
                event(userOne, UserEventType.VIEW_PRODUCT, product, "2026-10-12T08:00:00Z"),
                event(userOne, UserEventType.VIEW_PRODUCT, product, "2026-10-12T20:00:00Z"),
                event(userTwo, UserEventType.VIEW_PRODUCT, product, "2026-10-12T09:00:00Z"),
                event(userOne, UserEventType.VIEW_PRODUCT, product, "2026-10-13T07:00:00Z"));

        List<BehaviorEvent> capped = HybridScoring.dailyCappedViews(events);

        assertThat(capped).hasSize(3);
        assertThat(capped).extracting(BehaviorEvent::createdAt)
                .contains(Instant.parse("2026-10-12T20:00:00Z"))
                .doesNotContain(Instant.parse("2026-10-12T08:00:00Z"));
    }

    private static ScoringProductSnapshot product(int reviewCount, String rating) {
        return new ScoringProductSnapshot(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), bd(100),
                bd(rating), reviewCount, 0, true);
    }

    private static BehaviorEvent event(UserEventType type, UUID product, Instant time, Map<String, Object> metadata) {
        return new BehaviorEvent(UUID.randomUUID(), UUID.randomUUID(), null, type, product, UUID.randomUUID(), metadata, time);
    }

    private static BehaviorEvent event(UUID user, UserEventType type, UUID product, String time) {
        return new BehaviorEvent(UUID.randomUUID(), user, null, type, product, UUID.randomUUID(), Map.of(), Instant.parse(time));
    }

    private static BigDecimal bd(double value) { return BigDecimal.valueOf(value); }
    private static BigDecimal bd(String value) { return new BigDecimal(value); }
    private static org.assertj.core.data.Offset<Double> within(double value) {
        return org.assertj.core.data.Offset.offset(value);
    }
}

package com.conglapdev.fashionecommerce.recommendation.service;

import com.conglapdev.fashionecommerce.catalog.service.EventCatalogReader;
import com.conglapdev.fashionecommerce.catalog.service.EventCatalogReader.EventProductSnapshot;
import com.conglapdev.fashionecommerce.catalog.service.EventCatalogReader.ScoringProductSnapshot;
import com.conglapdev.fashionecommerce.recommendation.model.CandidateRecord;
import com.conglapdev.fashionecommerce.user.entity.UserEventType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

final class CartRecommendationPolicy {
    private CartRecommendationPolicy() {}

    static List<CandidateRecord> augment(List<EventProductSnapshot> contexts, EventCatalogReader catalog, Instant now) {
        var groups = new LinkedHashMap<String, EventProductSnapshot>();
        contexts.forEach(context -> groups.putIfAbsent(context.categoryId() + ":" + context.brandId(), context));
        var selectedGroups = groups.values().stream().limit(40).toList();
        var products = new LinkedHashMap<UUID, ScoringProductSnapshot>();
        for (int i = 0; i < selectedGroups.size(); i++) {
            int budget = 40 / selectedGroups.size() + (i < 40 % selectedGroups.size() ? 1 : 0);
            var context = selectedGroups.get(i);
            catalog.findContextCandidates(context.categoryId(), context.brandId(), budget).stream().limit(budget)
                    .forEach(product -> products.putIfAbsent(product.productId(), product));
        }
        int maxSold = products.values().stream().mapToInt(ScoringProductSnapshot::totalSold).max().orElse(0);
        double mean = HybridScoring.catalogRatingMean(List.copyOf(products.values()));
        return products.values().stream().map(product -> new CandidateRecord(product.productId(),
                BigDecimal.valueOf(HybridScoring.normalized(product.totalSold(), maxSold)), product.categoryId(),
                product.brandId(), product.price(), now, 2, BigDecimal.valueOf(HybridScoring.ratingSignal(product, mean))))
                .toList();
    }

    static List<SessionEventStore.SessionEvent> withContexts(List<SessionEventStore.SessionEvent> recent,
            List<EventProductSnapshot> contexts, Instant now) {
        var ids = new HashSet<UUID>();
        contexts.forEach(context -> ids.add(context.productId()));
        var effective = new ArrayList<>(recent.stream().filter(event ->
                event.eventType() != UserEventType.ADD_TO_CART || !ids.contains(event.productId())).toList());
        contexts.forEach(context -> effective.add(new SessionEventStore.SessionEvent(context.productId(), context.categoryId(),
                context.brandId(), context.price(), UserEventType.ADD_TO_CART, now)));
        return List.copyOf(effective);
    }

    static boolean related(CandidateRecord item, EventProductSnapshot context) {
        return Objects.equals(item.categoryId(), context.categoryId()) || Objects.equals(item.brandId(), context.brandId());
    }

    static List<OnlineRanking.ScoredCandidate> select(List<OnlineRanking.ScoredCandidate> eligible,
            Set<UUID> originalIds, List<EventProductSnapshot> contexts, EventProductSnapshot anchor, int limit) {
        if (contexts.isEmpty()) return OnlineRanking.diversify(eligible, limit);
        var contextPool = new ArrayList<>(eligible.stream().filter(item -> contexts.stream().anyMatch(context -> related(item.record(), context))).toList());
        var basePool = new ArrayList<>(eligible.stream().filter(item -> originalIds.contains(item.record().productId())).toList());
        var selected = new ArrayList<OnlineRanking.ScoredCandidate>();
        while (selected.size() < limit && (!contextPool.isEmpty() || !basePool.isEmpty())) {
            boolean contextSlot = selected.size() % 3 == 0;
            var preferred = contextSlot ? contextPool : basePool;
            var fallback = contextSlot ? basePool : contextPool;
            List<OnlineRanking.ScoredCandidate> pool = preferred.isEmpty() ? fallback : preferred;
            if (contextSlot && anchor != null) {
                var anchorPool = pool.stream().filter(item -> related(item.record(), anchor)).toList();
                if (!anchorPool.isEmpty()) pool = anchorPool;
            }
            var next = OnlineRanking.chooseNext(pool, selected);
            selected.add(next);
            contextPool.removeIf(item -> item.record().productId().equals(next.record().productId()));
            basePool.removeIf(item -> item.record().productId().equals(next.record().productId()));
        }
        return List.copyOf(selected);
    }
}

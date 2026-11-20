package com.conglapdev.fashionecommerce.recommendation.service;

import com.conglapdev.fashionecommerce.catalog.service.EventCatalogReader;
import com.conglapdev.fashionecommerce.recommendation.model.CandidateRecord;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.read.InventoryAvailabilityReader;
import com.conglapdev.fashionecommerce.user.service.UserBehaviorReader;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class RecommendationServingService {
    private static final Logger log = LoggerFactory.getLogger(RecommendationServingService.class);
    private final CandidateCache cache;
    private final PreferenceSnapshotStore snapshots;
    private final RecommendationPrecomputeCoordinator coordinator;
    private final InventoryAvailabilityReader inventory;
    private final EventCatalogReader catalog;
    private final UserBehaviorReader behavior;
    private final SessionEventStore sessions;

    public RecommendationServingService(CandidateCache cache, PreferenceSnapshotStore snapshots,
            RecommendationPrecomputeCoordinator coordinator, InventoryAvailabilityReader inventory,
            EventCatalogReader catalog, UserBehaviorReader behavior, SessionEventStore sessions) {
        this.cache = cache; this.snapshots = snapshots; this.coordinator = coordinator; this.inventory = inventory;
        this.catalog = catalog; this.behavior = behavior; this.sessions = sessions;
    }

    public RecommendationResult recommend(UUID userId, UUID sessionId, UUID excludeProductId,
            UUID contextProductId, int k) {
        if (k < 12 || k > 20) throw new AppException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "k must be 12..20");
        Instant evaluationTime = Instant.now();
        List<CandidateRecord> candidates = List.of();
        String source = "trending";
        if (userId != null) {
            try { candidates = valid(cache.readUser(userId)); }
            catch (RuntimeException failure) { log.warn("Personalized cache unavailable userId={}", userId); }
            if (!candidates.isEmpty()) source = "personalized";
            else if (snapshots.findByUserId(userId).isPresent()
                    || !behavior.findRecentByUser(userId, 1).isEmpty()) coordinator.enqueue(userId);
        }
        if (candidates.isEmpty()) candidates = trending(evaluationTime);
        List<SessionEventStore.SessionEvent> recent = List.of();
        if (sessionId != null) {
            try { recent = sessions.readRecent(sessionId); }
            catch (RuntimeException failure) { log.warn("Session cache unavailable sessionId={}", sessionId); }
        }
        var context = resolveContext(contextProductId);
        Set<UUID> originalIds = context == null ? Set.of() : candidates.stream().map(CandidateRecord::productId)
                .collect(java.util.stream.Collectors.toSet());
        candidates = augment(candidates, context, evaluationTime);
        List<UUID> ids = candidates.stream().map(CandidateRecord::productId).toList();
        Set<UUID> active = catalog.findActiveProductIds(ids);
        Set<UUID> available = inventory.findAvailableProductIds(ids);
        Set<UUID> purchased = userId == null ? Set.of() : behavior.findPurchasedProductIds(userId);
        final List<SessionEventStore.SessionEvent> sessionEvents = withContext(recent, context, evaluationTime);
        var eligible = candidates.stream()
                .filter(candidate -> active.contains(candidate.productId()) && available.contains(candidate.productId()))
                .filter(candidate -> !purchased.contains(candidate.productId()))
                .filter(candidate -> !candidate.productId().equals(excludeProductId))
                .map(candidate -> OnlineRanking.score(candidate, sessionEvents, evaluationTime)).toList();
        final String resultSource = source;
        var selected = context == null ? OnlineRanking.diversify(eligible, k)
                : interleave(eligible, originalIds, context, k);
        var recommendations = selected.stream().map(candidate -> {
            boolean augmented=context!=null&&!originalIds.contains(candidate.record().productId());
            String pool=augmented?"CATALOG_FALLBACK":resultSource.equals("personalized")?"PERSONALIZED":
                    "TRENDING".equals(candidate.record().poolOrigin())?"TRENDING":"CATALOG_FALLBACK";
            String fallback=augmented?"CONTEXT_AUGMENTATION":pool.equals("CATALOG_FALLBACK")?
                    candidate.record().poolOrigin()==null?"LEGACY_POOL_ORIGIN_UNKNOWN":"NO_TRENDING_POOL":
                    pool.equals("TRENDING")?(userId==null?"GUEST":"NO_PERSONALIZED_POOL"):null;
            return new RecommendationItem(candidate.record().productId(),candidate.record().baseScore(),candidate.finalScore(),resultSource,
                    pool,fallback,augmented?"CONTEXT_AUGMENTATION":"POOL");
        }).toList();
        return new RecommendationResult(recommendations, source, k);
    }

    public RecommendationResult recommend(UUID userId, UUID sessionId, UUID excludeProductId, int k) {
        return recommend(userId, sessionId, excludeProductId, null, k);
    }

    record CandidatePool(List<CandidateRecord> candidates, String source) {}

    CandidatePool readCartPool(UUID userId, Instant evaluationTime) {
        if (userId != null) {
            try {
                var personalized = valid(cache.readUser(userId));
                if (!personalized.isEmpty()) return new CandidatePool(personalized, "personalized");
            } catch (RuntimeException failure) { log.warn("Cart personalized cache unavailable userId={}", userId); }
            if (snapshots.findByUserId(userId).isPresent() || !behavior.findRecentByUser(userId, 1).isEmpty()) coordinator.enqueue(userId);
        }
        return new CandidatePool(trending(evaluationTime), "trending");
    }

    private List<OnlineRanking.ScoredCandidate> interleave(List<OnlineRanking.ScoredCandidate> eligible,
            Set<UUID> originalIds, EventCatalogReader.EventProductSnapshot context, int k) {
        var contextRemaining = new ArrayList<>(eligible.stream().filter(candidate ->
                Objects.equals(candidate.record().categoryId(), context.categoryId())
                        || Objects.equals(candidate.record().brandId(), context.brandId())).toList());
        var personalizedRemaining = new ArrayList<>(eligible.stream()
                .filter(candidate -> originalIds.contains(candidate.record().productId())).toList());
        var selected = new ArrayList<OnlineRanking.ScoredCandidate>();
        while (selected.size() < k && (!contextRemaining.isEmpty() || !personalizedRemaining.isEmpty())) {
            boolean contextSlot = selected.size() % 3 == 0;
            var preferred = contextSlot ? contextRemaining : personalizedRemaining;
            var fallback = contextSlot ? personalizedRemaining : contextRemaining;
            var next = OnlineRanking.chooseNext(preferred.isEmpty() ? fallback : preferred, selected);
            selected.add(next);
            UUID productId = next.record().productId();
            contextRemaining.removeIf(candidate -> candidate.record().productId().equals(productId));
            personalizedRemaining.removeIf(candidate -> candidate.record().productId().equals(productId));
        }
        return List.copyOf(selected);
    }

    private EventCatalogReader.EventProductSnapshot resolveContext(UUID productId) {
        if (productId == null) return null;
        try {
            var product = catalog.findEventProduct(productId, null);
            if (product.isEmpty()) {
                log.warn("Recommendation context product unavailable productId={}", productId);
            }
            return product.orElse(null);
        } catch (RuntimeException failure) {
            log.warn("Recommendation context lookup failed productId={}", productId, failure);
            return null;
        }
    }

    private List<CandidateRecord> augment(List<CandidateRecord> candidates,
            EventCatalogReader.EventProductSnapshot context, Instant evaluationTime) {
        if (context == null) return candidates;
        try {
            var products = catalog.findContextCandidates(context.categoryId(), context.brandId(), 40);
            if (products.isEmpty()) return candidates;
            int maxSold = products.stream().mapToInt(EventCatalogReader.ScoringProductSnapshot::totalSold).max().orElse(0);
            double mean = HybridScoring.catalogRatingMean(products);
            var merged = new LinkedHashMap<UUID, CandidateRecord>();
            candidates.forEach(candidate -> merged.putIfAbsent(candidate.productId(), candidate));
            products.stream().limit(40).forEach(product -> merged.putIfAbsent(product.productId(), new CandidateRecord(
                    product.productId(), BigDecimal.valueOf(HybridScoring.normalized(product.totalSold(), maxSold)),
                    product.categoryId(), product.brandId(), product.price(), evaluationTime, 2,
                    BigDecimal.valueOf(HybridScoring.ratingSignal(product, mean)))));
            return List.copyOf(merged.values());
        } catch (RuntimeException failure) {
            log.warn("Recommendation context candidates unavailable productId={}", context.productId(), failure);
            return candidates;
        }
    }

    private List<SessionEventStore.SessionEvent> withContext(List<SessionEventStore.SessionEvent> recent,
            EventCatalogReader.EventProductSnapshot context, Instant evaluationTime) {
        if (context == null || recent.stream().anyMatch(event -> context.productId().equals(event.productId())
                && event.eventType() == com.conglapdev.fashionecommerce.user.entity.UserEventType.VIEW_PRODUCT)) return recent;
        var merged = new java.util.ArrayList<SessionEventStore.SessionEvent>();
        merged.add(new SessionEventStore.SessionEvent(context.productId(), context.categoryId(), context.brandId(),
                context.price(), com.conglapdev.fashionecommerce.user.entity.UserEventType.VIEW_PRODUCT, evaluationTime));
        merged.addAll(recent);
        return merged;
    }

    private List<CandidateRecord> trending(Instant evaluationTime) {
        try {
            var records = valid(cache.readTrending());
            if (!records.isEmpty()) return records;
        } catch (RuntimeException failure) { log.warn("Trending cache unavailable"); }
        boolean behaviorExists = behavior.hasBehaviorEvents(evaluationTime);
        if (behaviorExists) {
            coordinator.enqueueTrending();
            log.info("Recommendation fallback source=catalog-fallback");
        }
        // Bounded Catalog bootstrap avoids running personalized/batch scoring in a request.
        var products = catalog.findBootstrapTrendingProducts();
        double catalogMean = HybridScoring.catalogRatingMean(catalog.findScoringProducts());
        List<CandidateRecord> result = products.stream().map(product -> new CandidateRecord(
                product.productId(), BigDecimal.valueOf(product.totalSold()), product.categoryId(), product.brandId(),
                product.price(), evaluationTime, 2, BigDecimal.valueOf(HybridScoring.ratingSignal(product, catalogMean)))).toList();
        // Preserve the same [0,1] bootstrap score scale as the batch builder.
        int maxSold = result.stream().mapToInt(record -> record.baseScore().intValue()).max().orElse(0);
        result = result.stream().map(record -> new CandidateRecord(record.productId(),
                BigDecimal.valueOf(HybridScoring.normalized(record.baseScore().doubleValue(), maxSold)),
                record.categoryId(), record.brandId(), record.price(), record.computedAt(), record.schemaVersion(), record.ratingScore()))
                .map(record->record.withPoolOrigin("CATALOG_FALLBACK"))
                .sorted(java.util.Comparator.comparing(CandidateRecord::baseScore).reversed()
                        .thenComparing(CandidateRecord::ratingScore, java.util.Comparator.reverseOrder())
                        .thenComparing(record -> record.productId().toString())).toList();
        if (!behaviorExists) {
            try { cache.replaceTrending(result); }
            catch (RuntimeException failure) { log.warn("Trending bootstrap cache write failed"); }
        }
        return result;
    }

    private List<CandidateRecord> valid(List<CandidateRecord> records) {
        return records.stream().filter(record -> record.schemaVersion() == 2 && record.ratingScore() != null).limit(150).toList();
    }

    public record RecommendationItem(UUID productId,BigDecimal baseScore,BigDecimal finalScore,String source,
            String poolSource,String fallbackReason,String itemOrigin) {
        public RecommendationItem(UUID productId,BigDecimal baseScore,BigDecimal finalScore,String source){
            this(productId,baseScore,finalScore,source,source.equals("personalized")?"PERSONALIZED":"CATALOG_FALLBACK","LEGACY_POOL_ORIGIN_UNKNOWN","POOL");
        }
    }
    public record RecommendationResult(List<RecommendationItem> recommendations, String source, int k) {}
}

package com.conglapdev.fashionecommerce.recommendation.service;

import com.conglapdev.fashionecommerce.catalog.service.EventCatalogReader;
import com.conglapdev.fashionecommerce.catalog.service.EventCatalogReader.ScoringProductSnapshot;
import com.conglapdev.fashionecommerce.recommendation.model.CandidateRecord;
import com.conglapdev.fashionecommerce.recommendation.model.PreferenceSnapshot;
import com.conglapdev.fashionecommerce.user.service.UserBehaviorReader;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class CandidateScoringService {
    private static final int LIMIT = 150;
    private static final int SCHEMA_VERSION = 2;
    private final PreferenceComputationService preferences;
    private final UserBehaviorReader behavior;
    private final EventCatalogReader catalog;
    private final CandidateCache cache;
    private final double recentContextBoost;

    public CandidateScoringService(PreferenceComputationService preferences, UserBehaviorReader behavior,
            EventCatalogReader catalog, CandidateCache cache,
            @Value("${app.recommendation.scoring.recent-context-boost:1.0}") double recentContextBoost) {
        this.preferences = preferences;
        this.behavior = behavior;
        this.catalog = catalog;
        this.cache = cache;
        this.recentContextBoost = recentContextBoost;
    }

    public List<CandidateRecord> recomputeUser(UUID userId, Instant evaluationTime) {
        return recomputeUser(userId, evaluationTime, buildBatchContext(evaluationTime));
    }

    public BatchScoringContext buildBatchContext(Instant evaluationTime) {
        var products = catalog.findScoringProducts();
        var popularity = HybridScoring.popularity(behavior.findAllUpTo(evaluationTime), evaluationTime);
        double maximum = popularity.values().stream().mapToDouble(Double::doubleValue).max().orElse(0);
        return new BatchScoringContext(products, popularity, maximum, HybridScoring.catalogRatingMean(products));
    }

    public record BatchScoringContext(List<ScoringProductSnapshot> products, Map<UUID, Double> popularity,
            double popularityMax, double catalogMean) {
        public BatchScoringContext {
            products = List.copyOf(products);
            popularity = Map.copyOf(popularity);
        }
    }

    public List<CandidateRecord> recomputeUser(UUID userId, Instant evaluationTime, BatchScoringContext context) {
        var userEvents = behavior.findByUserUpTo(userId, evaluationTime);
        PreferenceSnapshot snapshot = preferences.computeSnapshot(userId, evaluationTime, userEvents);
        List<ScoringProductSnapshot> products = context.products();
        HybridScoring.InteractionProfile interactions = HybridScoring.interactions(
                userEvents, evaluationTime);
        Map<UUID, Double> popularity = context.popularity();
        double popularityMax = context.popularityMax();
        double categoryMax = snapshot.categoryScores().values().stream().mapToDouble(Double::doubleValue).max().orElse(0);
        double brandMax = snapshot.brandScores().values().stream().mapToDouble(Double::doubleValue).max().orElse(0);
        double catalogMean = context.catalogMean();

        List<CandidateRecord> result = products.stream().filter(ScoringProductSnapshot::active)
                .map(product -> candidate(product, snapshot, interactions, popularity, popularityMax,
                        categoryMax, brandMax, catalogMean, evaluationTime))
                .sorted(candidateOrder()).limit(LIMIT).toList();
        cache.replaceUser(userId, result);
        return result;
    }

    public List<CandidateRecord> rebuildTrending(Instant evaluationTime) {
        return rebuildTrending(evaluationTime, buildBatchContext(evaluationTime));
    }

    public List<CandidateRecord> rebuildTrending(Instant evaluationTime, BatchScoringContext context) {
        List<ScoringProductSnapshot> products = context.products();
        Map<UUID, Double> popularity = context.popularity();
        double popularityMax = context.popularityMax();
        int soldMax = products.stream().mapToInt(ScoringProductSnapshot::totalSold).max().orElse(0);
        double catalogMean = context.catalogMean();
        List<CandidateRecord> result = products.stream().filter(ScoringProductSnapshot::active).map(product -> {
            double score = popularityMax > 0
                    ? HybridScoring.popularitySignal(popularity.getOrDefault(product.productId(), 0.0), popularityMax)
                    : HybridScoring.normalized(product.totalSold(), soldMax);
            return record(product, score, HybridScoring.ratingSignal(product, catalogMean), evaluationTime);
        }).sorted(candidateOrder()).limit(LIMIT).toList();
        cache.replaceTrending(result);
        return result;
    }

    private CandidateRecord candidate(ScoringProductSnapshot product, PreferenceSnapshot snapshot,
            HybridScoring.InteractionProfile interactions, Map<UUID, Double> popularity, double popularityMax,
            double categoryMax, double brandMax, double catalogMean, Instant evaluationTime) {
        double category = HybridScoring.normalized(snapshot.categoryScores().getOrDefault(product.categoryId(), 0.0), categoryMax);
        double brand = HybridScoring.normalized(snapshot.brandScores().getOrDefault(product.brandId(), 0.0), brandMax);
        double interaction = interactions.signal(product.productId());
        double popular = HybridScoring.popularitySignal(popularity.getOrDefault(product.productId(), 0.0), popularityMax);
        double rating = HybridScoring.ratingSignal(product, catalogMean);
        double score = 0.30 * category + 0.20 * brand + 0.20 * interaction + 0.15 * popular + 0.15 * rating;
        double baseScore = score * HybridScoring.priceMultiplier(snapshot.pricePreference(), product.price())
                * recentContextBoost;
        return record(product, baseScore, rating, evaluationTime);
    }

    private CandidateRecord record(ScoringProductSnapshot product, double score, double rating, Instant evaluationTime) {
        return new CandidateRecord(product.productId(), BigDecimal.valueOf(score).setScale(8, RoundingMode.HALF_UP),
                product.categoryId(), product.brandId(), product.price(), evaluationTime, SCHEMA_VERSION,
                BigDecimal.valueOf(rating).setScale(8, RoundingMode.HALF_UP));
    }

    private Comparator<CandidateRecord> candidateOrder() {
        return Comparator.comparing(CandidateRecord::baseScore).reversed()
                .thenComparing(CandidateRecord::ratingScore, Comparator.reverseOrder())
                .thenComparing(candidate -> candidate.productId().toString());
    }
}

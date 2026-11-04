package com.conglapdev.fashionecommerce.recommendation.service;

import com.conglapdev.fashionecommerce.catalog.service.EventCatalogReader;
import com.conglapdev.fashionecommerce.catalog.service.EventCatalogReader.EventProductSnapshot;
import com.conglapdev.fashionecommerce.recommendation.dto.CartRecommendationRequest;
import com.conglapdev.fashionecommerce.recommendation.model.CandidateRecord;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.read.CartContextReader;
import com.conglapdev.fashionecommerce.shared.read.InventoryAvailabilityReader;
import com.conglapdev.fashionecommerce.user.service.UserBehaviorReader;
import java.time.Clock;
import java.time.Instant;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class CartRecommendationService {
    private static final Logger log = LoggerFactory.getLogger(CartRecommendationService.class);
    public record Result(RecommendationServingService.RecommendationResult recommendations,
            boolean contextLimited, int totalVariantCount, int contextVariantCount) {}
    private final CartContextReader carts;
    private final EventCatalogReader catalog;
    private final InventoryAvailabilityReader inventory;
    private final UserBehaviorReader behavior;
    private final RecommendationServingService serving;
    private final SessionEventStore sessions;
    private final Clock clock;

    public CartRecommendationService(CartContextReader carts, EventCatalogReader catalog, InventoryAvailabilityReader inventory,
            UserBehaviorReader behavior, RecommendationServingService serving, SessionEventStore sessions, Clock clock) {
        this.carts=carts; this.catalog=catalog; this.inventory=inventory; this.behavior=behavior;
        this.serving=serving; this.sessions=sessions; this.clock=clock;
    }

    public Result recommend(UUID userId, UUID sessionId, CartRecommendationRequest request) {
        Instant now = clock.instant();
        List<UUID> allVariants = userId == null ? guestVariants(request) : carts.findCartVariants(userId).stream().map(CartContextReader.Line::variantId).distinct().toList();
        UUID anchorId = request.anchorVariantId();
        if ((request.placement().equals("ADD_TO_CART") && (anchorId == null || !allVariants.contains(anchorId)))
                || (request.placement().equals("CART") && anchorId != null)) throw invalid();
        var contextVariants = new ArrayList<UUID>();
        if (anchorId != null) contextVariants.add(anchorId);
        List<UUID> requestedContext = userId == null && !request.guestVariantIds().isEmpty() ? request.guestVariantIds() : allVariants;
        requestedContext.stream().distinct().filter(id -> !id.equals(anchorId)).limit(100 - contextVariants.size()).forEach(contextVariants::add);
        Map<UUID, EventProductSnapshot> resolved = catalog.findVariantProducts(allVariants);
        if (anchorId != null && !resolved.containsKey(anchorId)) throw invalid();
        Set<UUID> excluded = resolved.values().stream().map(EventProductSnapshot::productId).collect(java.util.stream.Collectors.toSet());
        var publicIds = catalog.findActiveProductIds(contextVariants.stream().map(resolved::get).filter(Objects::nonNull).map(EventProductSnapshot::productId).toList());
        var uniqueContexts = new LinkedHashMap<UUID, EventProductSnapshot>();
        contextVariants.stream().map(resolved::get).filter(Objects::nonNull).filter(context -> publicIds.contains(context.productId()))
                .forEach(context -> uniqueContexts.putIfAbsent(context.productId(), context));
        List<EventProductSnapshot> contexts = List.copyOf(uniqueContexts.values());
        EventProductSnapshot anchor = anchorId == null ? null : resolved.get(anchorId);
        var pool = serving.readCartPool(userId, now);
        Set<UUID> originalIds = pool.candidates().stream().map(CandidateRecord::productId).collect(java.util.stream.Collectors.toSet());
        var merged = new LinkedHashMap<UUID, CandidateRecord>();
        pool.candidates().forEach(candidate -> merged.putIfAbsent(candidate.productId(), candidate));
        try { CartRecommendationPolicy.augment(contexts, catalog, now).forEach(candidate -> merged.putIfAbsent(candidate.productId(), candidate)); }
        catch (RuntimeException failure) { log.warn("Cart context augmentation unavailable", failure); }
        var ids = List.copyOf(merged.keySet());
        var active = catalog.findActiveProductIds(ids);
        var available = inventory.findAvailableProductIds(ids);
        var purchased = userId == null ? Set.<UUID>of() : behavior.findPurchasedProductIds(userId);
        List<SessionEventStore.SessionEvent> recent = List.of();
        if (sessionId != null) {
            try { recent = sessions.readRecent(sessionId); }
            catch (RuntimeException failure) { log.warn("Cart session context unavailable"); }
        }
        var events = CartRecommendationPolicy.withContexts(recent, contexts, now);
        var eligible = merged.values().stream().filter(candidate -> !excluded.contains(candidate.productId()) && !purchased.contains(candidate.productId())
                && active.contains(candidate.productId()) && available.contains(candidate.productId()))
                .map(candidate -> OnlineRanking.score(candidate, events, now)).toList();
        var selected = CartRecommendationPolicy.select(eligible, originalIds, contexts, anchor, request.limit());
        var items = selected.stream().map(candidate -> item(candidate, originalIds, pool.source(), userId)).toList();
        return new Result(new RecommendationServingService.RecommendationResult(items, pool.source(), request.limit()),
                allVariants.size() > contextVariants.size(), allVariants.size(), contextVariants.size());
    }

    private List<UUID> guestVariants(CartRecommendationRequest request) {
        var full = request.guestExclusionVariantIds().isEmpty() ? request.guestVariantIds() : request.guestExclusionVariantIds();
        if (!new HashSet<>(full).containsAll(request.guestVariantIds())) throw invalid();
        return full.stream().distinct().toList();
    }

    private RecommendationServingService.RecommendationItem item(OnlineRanking.ScoredCandidate candidate, Set<UUID> originals, String source, UUID user) {
        boolean augmented = !originals.contains(candidate.record().productId());
        String pool = augmented ? "CATALOG_FALLBACK" : source.equals("personalized") ? "PERSONALIZED"
                : "TRENDING".equals(candidate.record().poolOrigin()) ? "TRENDING" : "CATALOG_FALLBACK";
        String reason = augmented ? "CONTEXT_AUGMENTATION" : pool.equals("TRENDING") ? user == null ? "GUEST" : "NO_PERSONALIZED_POOL"
                : pool.equals("CATALOG_FALLBACK") ? "NO_TRENDING_POOL" : null;
        return new RecommendationServingService.RecommendationItem(candidate.record().productId(), candidate.record().baseScore(),
                candidate.finalScore(), source, pool, reason, augmented ? "CONTEXT_AUGMENTATION" : "POOL");
    }

    private static AppException invalid() { return new AppException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Invalid cart context or anchor"); }
}

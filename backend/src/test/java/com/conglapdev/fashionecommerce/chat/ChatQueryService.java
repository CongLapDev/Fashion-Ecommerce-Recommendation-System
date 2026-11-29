package com.conglapdev.fashionecommerce.chat;

import com.conglapdev.fashionecommerce.shared.read.*;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;
import java.util.*;
import org.springframework.stereotype.Service;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;

@Service
public class ChatQueryService {
    private final ChatCatalogReader catalog;
    private final ChatInventoryReader inventory;
    private final ChatRecommendationReader recommendation;
    public record Candidates(List<Variant> variants, boolean unavailable, Variant unavailableVariant) {
        public Candidates(List<Variant> variants, boolean unavailable) { this(variants, unavailable, null); }
    }
    public ChatQueryService(ChatCatalogReader catalog, ChatInventoryReader inventory, ChatRecommendationReader recommendation) {
        this.catalog = catalog; this.inventory = inventory; this.recommendation = recommendation;
    }
    public Facets facets() {
        var facets = catalog.facets();
        var stocked = new ArrayList<Variant>();
        for (int offset = 0; offset < 20000; offset += 200) {
            if (Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException();
            var page = catalog.search(Criteria.empty(), null, null, 200, offset);
            stocked.addAll(available(page));
            if (page.size() < 200) break;
        }
        var groups = new LinkedHashMap<String,List<Variant>>();
        stocked.forEach(v -> groups.computeIfAbsent(v.categorySlug() + ":" + v.gender(), ignored -> new ArrayList<>()).add(v));
        var options = groups.values().stream().map(rows -> new StockOption(rows.getFirst().categorySlug(), rows.getFirst().gender(),
                rows.stream().map(Variant::size).filter(Objects::nonNull).distinct().sorted().toList(),
                rows.stream().map(Variant::color).filter(Objects::nonNull).distinct().sorted().toList())).toList();
        return new Facets(facets.categories(), stocked.stream().map(Variant::style).filter(Objects::nonNull).filter(s -> !s.isBlank()).distinct().sorted().toList(), options);
    }
    public List<UUID> discoveryScope(UUID userId, UUID sessionId) {
        try {
            var ids = recommendation.discover(userId, sessionId);
            return ids == null || ids.isEmpty() ? null : ids;
        } catch (RuntimeException failure) { return null; }
    }
    public record SearchResult(List<Variant> variants, boolean complete, Outcome emptyOutcome) {
        public SearchResult(List<Variant> variants, boolean complete) { this(variants, complete, Outcome.NO_EXACT_MATCH); }
    }

    public Criteria constrained(UserNeed need, SearchPlan plan, Facets facets) {
        if (plan == null || plan.categorySlugs().size() > 100 || plan.styles().size() > 30
                || plan.keywords() != null && plan.keywords().length() > 120) throw new IllegalStateException("Invalid search plan");
        var categories = new LinkedHashSet<>(plan.categorySlugs().stream()
                .filter(facets.categories().stream().map(CategoryOption::slug).toList()::contains).toList());
        boolean changed;
        do {
            changed = false;
            for (var c : facets.categories()) if (categories.contains(c.parentSlug()) && categories.add(c.slug())) changed = true;
        } while (changed);
        var hard = need.criteria();
        String type = ChatConversationState.fold(hard.query());
        String productKeywords = ChatProductRelevance.semanticType(type) ? null : hard.query();
        String softWords = plan.keywords();
        if (softWords != null && (ChatConversationState.fold(softWords).matches(".*\\b(khong|tranh)\\b.*")
                || need.preferences().seasonOrWeather() != null && ChatConversationState.fold(softWords).matches("(mua dong|troi lanh|giu am|mua he|mac mat)"))) softWords = null;
        String keywords = java.util.stream.Stream.of(productKeywords, softWords).filter(Objects::nonNull)
                .filter(s -> !s.isBlank()).distinct().collect(java.util.stream.Collectors.joining(" "));
        // Occasion relevance is judged by the model; sparse catalog style fields must not hide whole branches.
        return new Criteria(keywords.isBlank() ? null : keywords, hard.size(), hard.color(), hard.brand(),
                need.preferences().budgetScope() == BudgetScope.OUTFIT_TOTAL ? null : hard.minPrice(), hard.maxPrice(),
                hard.gender(), List.copyOf(categories), plan.styles().stream().filter(facets.styles()::contains).toList(), hard.excludedProductIds(), null);
    }

    public SearchResult searchNeed(UserNeed need, SearchPlan plan, Facets facets, List<UUID> productScope) {
        Criteria criteria = constrained(need, plan, facets);
        var found = new ArrayList<Variant>();
        boolean complete = false;
        int typeMatches = 0, stockedTypeMatches = 0;
        for (int offset = 0; offset < 20000; offset += 200) {
            if (Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException();
            var page = catalog.search(criteria, null, productScope, 200, offset);
            typeMatches += page.stream().filter(v -> ChatProductRelevance.matchesType(need, v)).count();
            var stocked = available(page);
            stockedTypeMatches += stocked.stream().filter(v -> ChatProductRelevance.matchesType(need, v)).count();
            found.addAll(stocked.stream().filter(v -> eligible(need, v)).toList());
            if (page.size() < 200) { complete = true; break; }
        }
        found.sort(Comparator.comparingInt((Variant v) -> ChatProductRelevance.score(need, v)).reversed());
        var all = diverse(found, 20000, criteria);
        // All-gender discovery must not be dominated by the first high-sales male category.
        var balanced = new ArrayList<Variant>();
        var groups = new LinkedHashMap<String, Deque<Variant>>();
        all.forEach(v -> groups.computeIfAbsent(need.productType() == null ? ChatProductRelevance.family(v)
                : Objects.toString(v.gender()), ignored -> new ArrayDeque<>()).add(v));
        while (balanced.size() < 12 && groups.values().stream().anyMatch(q -> !q.isEmpty()))
            for (var queue : groups.values()) if (!queue.isEmpty() && balanced.size() < 12) balanced.add(queue.removeFirst());
        boolean hard = criteria.size() != null || criteria.color() != null || criteria.brand() != null || criteria.minPrice() != null || criteria.maxPrice() != null;
        Outcome miss = typeMatches > 0 && stockedTypeMatches == 0 ? Outcome.VARIANT_UNAVAILABLE
                : need.preferences().seasonOrWeather() != null && stockedTypeMatches > 0 ? Outcome.ATTRIBUTE_UNKNOWN
                : typeMatches == 0 && !hard && need.productType() != null ? Outcome.NOT_CARRIED : Outcome.NO_EXACT_MATCH;
        return new SearchResult(List.copyOf(balanced), complete && all.size() <= 12, miss);
    }

    public SearchResult discoverySearchNeed(UserNeed need, SearchPlan plan, Facets facets, List<UUID> ranking) {
        var global = searchNeed(need, plan, facets, null);
        if (ranking == null || ranking.isEmpty()) return global;
        var preferred = searchNeed(need, plan, facets, ranking).variants();
        var order = new HashMap<UUID,Integer>();
        for (int i = 0; i < ranking.size(); i++) order.put(ranking.get(i), i);
        var combined = new LinkedHashMap<UUID,Variant>();
        preferred.stream().sorted(Comparator.comparingInt(v -> order.getOrDefault(v.productId(), Integer.MAX_VALUE)))
                .forEach(v -> combined.put(v.productId(), v));
        global.variants().forEach(v -> combined.putIfAbsent(v.productId(), v));
        var groups = new LinkedHashMap<Gender,Deque<Variant>>();
        combined.values().forEach(v -> groups.computeIfAbsent(v.gender(), ignored -> new ArrayDeque<>()).add(v));
        var balanced = new ArrayList<Variant>();
        while (balanced.size() < 12 && groups.values().stream().anyMatch(q -> !q.isEmpty()))
            for (var rows : groups.values()) if (!rows.isEmpty() && balanced.size() < 12) balanced.add(rows.removeFirst());
        return new SearchResult(List.copyOf(balanced), global.complete(), global.emptyOutcome());
    }

    public List<Variant> verifyNeed(UserNeed need, List<UUID> ids) {
        var c = constrained(need, SearchPlan.broad(), Facets.empty());
        return verify(c, ids, need);
    }

    private boolean eligible(UserNeed need, Variant v) {
        return ChatProductRelevance.eligible(need, v);
    }
    private boolean legacyEligible(UserNeed need, Variant v) {
        String name = ChatConversationState.fold(v.name());
        String category = ChatConversationState.fold(v.categoryName());
        String type = ChatConversationState.fold(need.productType());
        // A dress mentioning a shirt collar must not satisfy a request for tops.
        if (type.startsWith("ao") && !family(category, name, "ao")) return false;
        if (type.startsWith("quan") && !family(category, name, "quan")) return false;
        if ((type.equals("vay") || type.equals("dam")) && !family(category, name, "(?:chan vay|vay|dam)")) return false;
        return need.purpose() != Purpose.WORK || !name.matches(".*\\b(ba lo|3 lo|sat nach|tank|ao lot|quan lot|do ngu|pajama)\\b.*");
    }
    private boolean family(String category, String name, String family) {
        if (category.matches("^(?:ao|quan|chan vay|vay|dam|giay|dep|tui|that lung)\\b.*"))
            return category.matches("^" + family + "\\b.*");
        return name.matches("^(?:combo \\d+ )?" + family + "\\b.*");
    }
    public Candidates search(Criteria criteria, boolean discovery, UUID userId, UUID sessionId, List<UUID> productScope) {
        List<Variant> matches;
        if (discovery && !criteria.specific() && productScope == null) {
            List<UUID> ranked;
            try { ranked = recommendation.discover(userId, sessionId); }
            catch (RuntimeException failure) { ranked = List.of(); }
            matches = collectAvailable(criteria, ranked).variants();
            var order = new HashMap<UUID, Integer>();
            for (int i = 0; i < ranked.size(); i++) order.put(ranked.get(i), i);
            matches = matches.stream().sorted(Comparator.comparingInt(v -> order.getOrDefault(v.productId(), 999))).toList();
            List<Variant> available = available(matches);
            if (!available.isEmpty()) return new Candidates(available.stream().limit(12).toList(), false);
        }
        return collectAvailable(criteria, productScope);
    }

    private Candidates collectAvailable(Criteria criteria, List<UUID> productScope) {
        var found = new ArrayList<Variant>();
        boolean anyMatch = false;
        Variant sample = null;
        // Scan subsequent pages rather than interpreting one sold-out page as the whole catalog.
        for (int offset = 0; ; offset += 200) {
            if (Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException();
            var page = catalog.search(criteria, null, productScope, 200, offset);
            anyMatch |= !page.isEmpty();
            if (sample == null && !page.isEmpty()) sample = page.getFirst();
            found.addAll(available(page));
            var selected = diverse(found, 12, criteria);
            if (selected.size() >= 12 || page.size() < 200) return new Candidates(selected, anyMatch && selected.isEmpty(), sample);
        }
    }
    public List<Variant> verify(Criteria criteria, List<UUID> ids) {
        return verify(criteria, ids, null);
    }
    private List<Variant> verify(Criteria criteria, List<UUID> ids, UserNeed need) {
        if (ids.isEmpty()) return List.of();
        var verified = available(catalog.search(criteria, ids, null, 12)).stream().filter(v -> need == null || eligible(need, v)).toList();
        if (verified.isEmpty()) return List.of();
        var productIds = verified.stream().map(Variant::productId).distinct().toList();
        var allVariants = new ArrayList<Variant>();
        for (int offset = 0; ; offset += 200) {
            if (Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException();
            var page = catalog.search(criteria, null, productIds, 200, offset);
            allVariants.addAll(available(page).stream().filter(v -> need == null || eligible(need, v)).toList());
            if (page.size() < 200) break;
        }
        var byId = new HashMap<UUID, Variant>();
        allVariants.forEach(v -> byId.put(v.variantId(), v));
        var seenProducts = new HashSet<UUID>();
        return ids.stream().distinct().filter(byId::containsKey).map(byId::get)
                .filter(v -> seenProducts.add(v.productId()))
                .map(v -> display(v, allVariants.stream().filter(other -> other.productId().equals(v.productId())).toList(), criteria)).toList();
    }
    private List<Variant> available(List<Variant> variants) {
        var ids = inventory.availableVariants(variants.stream().map(Variant::variantId).toList());
        return variants.stream().filter(v -> ids.contains(v.variantId())).toList();
    }
    private List<Variant> diverse(List<Variant> variants, int limit, Criteria criteria) {
        var products = new LinkedHashMap<UUID, List<Variant>>();
        variants.forEach(v -> products.computeIfAbsent(v.productId(), ignored -> new ArrayList<>()).add(v));
        return products.values().stream().limit(limit).map(group -> {
            var representative = group.stream().min(Comparator.comparing(Variant::price).thenComparing(Variant::variantId)).orElseThrow();
            return display(representative, group, criteria);
        }).toList();
    }
    private Variant display(Variant v, List<Variant> variants, Criteria criteria) {
        var sizes = variants.stream().map(Variant::size).filter(Objects::nonNull).map(String::trim).filter(s -> !s.isBlank())
                .distinct().sorted(Comparator.comparingInt(this::sizeOrder).thenComparing(Comparator.naturalOrder())).toList();
        return new Variant(v.variantId(), v.productId(), v.name(), v.slug(), v.imageUrl(), criteria.size() == null ? null : v.size(),
                criteria.color() == null ? null : v.color(), v.price(), v.material(), v.avgRating(),
                v.categorySlug(), v.categoryName(), v.style(), v.gender(), sizes, v.tags(), v.referenceDescription(), v.totalSold(),
                variants.stream().map(Variant::color).filter(Objects::nonNull).distinct().sorted().toList(), v.searchSignals());
    }
    private int sizeOrder(String size) {
        int index = List.of("XXS", "XS", "S", "M", "L", "XL", "XXL", "XXXL", "4XL", "5XL").indexOf(size.toUpperCase(Locale.ROOT));
        return index < 0 ? 100 : index;
    }
}

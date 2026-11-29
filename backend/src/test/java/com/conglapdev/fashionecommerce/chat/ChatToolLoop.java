package com.conglapdev.fashionecommerce.chat;

import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;

/** Runs only whitelisted read tools. Neither a tool nor the model can change UserNeed. */
final class ChatToolLoop {
    private final LegacyChatModel model;
    private final ChatQueryService query;
    private final List<UUID> discoveryRanking;
    private final boolean anchoredOutfit;
    ChatToolLoop(LegacyChatModel model, ChatQueryService query) { this(model, query, List.of()); }
    ChatToolLoop(LegacyChatModel model, ChatQueryService query, List<UUID> discoveryRanking) {
        this(model, query, discoveryRanking, false);
    }
    ChatToolLoop(LegacyChatModel model, ChatQueryService query, List<UUID> discoveryRanking, boolean anchoredOutfit) {
        this.model = model; this.query = query;
        this.anchoredOutfit = anchoredOutfit;
        this.discoveryRanking = discoveryRanking == null ? List.of() : List.copyOf(discoveryRanking);
    }
    record Answer(ResponsePlan response, List<Variant> products, List<String> searchedCategories, List<UUID> inspectedProductIds) {
        Answer(ResponsePlan response, List<Variant> products, List<String> categories) { this(response, products, categories, List.of()); }
    }

    Answer run(UserNeed need, Plan turn, String message, Facets facets, List<UUID> scope,
               Consumer<String> status, BooleanSupplier cancelled, long deadline) {
        var results = new ArrayList<ToolResult>();
        var candidates = new LinkedHashMap<UUID, Variant>();
        var searched = new LinkedHashSet<String>();
        boolean mustBroaden = false, broadEmptyComplete = false;
        int steps = 0;
        boolean unseenRemain = false;
        Outcome emptyOutcome = Outcome.NO_EXACT_MATCH;
        while (true) {
            check(cancelled, deadline);
            var step = model.next(new Consultation(need, message, turn, facets, List.copyOf(results),
                    List.copyOf(candidates.values()), mustBroaden, steps >= 3));
            check(cancelled, deadline);
            if (step == null || step.name() == null) throw new IllegalStateException("Invalid consultation step");
            boolean noSearch = results.stream().noneMatch(r -> r.name() == ToolName.search_shop_variants);
            if (step.name() == ToolName.finish_consultation && noSearch && steps < 3)
                step = new ToolStep(ToolName.search_shop_variants, SearchPlan.broad(), List.of(), null);
            if (steps == 2 && (mustBroaden || noSearch))
                step = new ToolStep(ToolName.search_shop_variants, SearchPlan.broad(), List.of(), null);
            if (step.name() == ToolName.finish_consultation && mustBroaden && steps < 3)
                step = new ToolStep(ToolName.search_shop_variants, SearchPlan.broad(), List.of(), null);
            if (step.name() == ToolName.finish_consultation && step.responsePlan() != null
                    && step.responsePlan().selectedChoices() != null && step.responsePlan().selectedChoices().isEmpty() && unseenRemain && steps < 3)
                step = new ToolStep(ToolName.search_shop_variants, SearchPlan.broad(), List.of(), null);
            if (step.name() == ToolName.finish_consultation) {
                if (results.stream().noneMatch(r -> r.name() == ToolName.search_shop_variants))
                    throw new IllegalStateException("Cannot finish shopping without searching");
                status.accept("Đang kiểm tra lại giá và tình trạng còn hàng...");
                var response = step.responsePlan();
                validateResponse(response, candidates);
                if (response.selectedChoices().isEmpty() && response.outcome() == Outcome.NEED_CLARIFICATION
                        && List.of(QuestionCode.ASK_BUDGET, QuestionCode.ASK_COLOR, QuestionCode.ASK_SIZE).contains(response.nextQuestionCode())
                        && !candidates.isEmpty() && turn.responseType() != ResponseType.OUTFIT) {
                    var choices = candidates.values().stream().limit(3).map(v -> new Choice(v.variantId(), List.of(),
                            List.of(new MatchedFact(FactField.PRICE, v.price().toPlainString())))).toList();
                    response = new ResponsePlan(choices, response.unknowns(), Outcome.FOUND, QuestionCode.NONE, List.of());
                }
                var products = query.verifyNeed(need, response.selectedChoices().stream().map(Choice::variantId).toList());
                if (turn.responseType() == ResponseType.OUTFIT && !anchoredOutfit && !ChatOutfit.valid(need, products)) products = List.of();
                var safeChoices = new ArrayList<Choice>();
                for (var choice : response.selectedChoices()) {
                    var v = products.stream().filter(p -> p.variantId().equals(choice.variantId())).findFirst();
                    if (v.isPresent()) safeChoices.add(verifiedChoice(need, choice, v.get()));
                }
                Outcome outcome = products.isEmpty() ? turn.turnIntent() == TurnIntent.EXPAND_MORE && broadEmptyComplete
                        ? Outcome.EXHAUSTED : emptyOutcome : Outcome.FOUND;
                if (products.isEmpty() && response.outcome() == Outcome.NEED_CLARIFICATION && response.nextQuestionCode() != QuestionCode.NONE
                        && !List.of(Outcome.NOT_CARRIED, Outcome.VARIANT_UNAVAILABLE, Outcome.ATTRIBUTE_UNKNOWN).contains(emptyOutcome))
                    outcome = Outcome.NEED_CLARIFICATION;
                var unknowns = new ArrayList<Unknown>();
                if (need.bodyProfile().known()) unknowns.add(Unknown.SIZE_CHART_MISSING);
                if (need.minPrice() == null && need.maxPrice() == null) unknowns.add(Unknown.BUDGET_UNSPECIFIED);
                if (need.color() == null) unknowns.add(Unknown.COLOR_UNSPECIFIED);
                return new Answer(new ResponsePlan(safeChoices, unknowns, outcome, response.nextQuestionCode(),
                        response.suggestedActions()), products, List.copyOf(searched), candidates.values().stream().map(Variant::productId).distinct().toList());
            }
            if (steps >= 3) throw new IllegalStateException("Tool budget exceeded");
            steps++;
            switch (step.name()) {
                case inspect_catalog_facets -> {
                    status.accept("Đang xem danh mục đang kinh doanh...");
                    facets = query.facets();
                    results.add(new ToolResult(step.name(), null, facets, List.of(), false));
                }
                case search_shop_variants -> {
                    status.accept(results.stream().anyMatch(r -> r.name() == ToolName.search_shop_variants)
                            ? "Đang tìm thêm mẫu phù hợp với yêu cầu của bạn..."
                            : "Đang tìm sản phẩm theo yêu cầu của bạn...");
                    var plan = Objects.requireNonNull(step.searchPlan(), "Missing search plan");
                    var excluded = new LinkedHashSet<>(need.excludedProductIds());
                    candidates.values().forEach(v -> excluded.add(v.productId()));
                    var pageNeed = new UserNeed(need.productType(), need.purpose(), need.gender(), need.size(), need.color(), need.brand(),
                            need.minPrice(), need.maxPrice(), need.bodyProfile(), List.copyOf(excluded), need.preferences());
                    var found = discoveryRanking.isEmpty() ? query.searchNeed(pageNeed, plan, facets, scope)
                            : query.discoverySearchNeed(pageNeed, plan, facets, discoveryRanking);
                    unseenRemain = !found.complete(); emptyOutcome = found.emptyOutcome();
                    found.variants().forEach(v -> candidates.put(v.variantId(), v));
                    if (candidates.size() > 36) throw new IllegalStateException("Too many candidates");
                    if (plan.isBroad()) searched.addAll(facets.categories().stream().map(CategoryOption::slug).toList());
                    else searched.addAll(plan.categorySlugs());
                    broadEmptyComplete |= scope == null && plan.isBroad() && found.complete() && found.variants().isEmpty();
                    mustBroaden = !plan.isBroad() && (need.gender() == Audience.ALL
                            || candidates.values().stream().map(Variant::productId).distinct().count() < 4);
                    results.add(new ToolResult(step.name(), plan, null, found.variants(), found.complete()));
                }
                case get_candidate_details -> {
                    status.accept("Đang đối chiếu chi tiết các mẫu đã tìm...");
                    var ids = step.productIds();
                    if (ids == null || ids.size() > 12 || !candidates.values().stream().map(Variant::productId).toList().containsAll(ids))
                        throw new IllegalStateException("Non-candidate detail request");
                    var details = query.verifyNeed(need, candidates.values().stream().filter(v -> ids.contains(v.productId())).map(Variant::variantId).toList());
                    results.add(new ToolResult(step.name(), null, null, details, true));
                }
                default -> throw new IllegalStateException("Unknown tool");
            }
        }
    }

    private void validateResponse(ResponsePlan response, Map<UUID, Variant> candidates) {
        if (response == null || response.outcome() == null || response.selectedChoices() == null || response.selectedChoices().size() > 5
                || response.unknowns() == null || response.nextQuestionCode() == null || response.suggestedActions() == null
                || response.suggestedActions().size() > 5) throw new IllegalStateException("Invalid response plan");
        var seen = new HashSet<UUID>();
        for (var choice : response.selectedChoices()) {
            if (choice == null || !candidates.containsKey(choice.variantId()) || !seen.add(choice.variantId())
                    || choice.reasonCodes() == null || choice.reasonCodes().size() > 20 || choice.matchedFacts() == null
                    || choice.matchedFacts().size() > 8)
                throw new IllegalStateException("Invalid selected choice");
        }
        if (!List.of("EXPAND_MORE", "ASK_SIZE", "ASK_COLOR", "ASK_BUDGET", "ASK_NEED").containsAll(response.suggestedActions()))
            throw new IllegalStateException("Invalid suggested action");
    }

    private Choice verifiedChoice(UserNeed need, Choice choice, Variant v) {
        var facts = new ArrayList<MatchedFact>();
        for (var fact : choice.matchedFacts()) {
            if (fact == null || fact.field() == null || fact.value() == null || fact.value().length() > 190)
                continue;
            boolean valid = switch (fact.field()) {
                case CATEGORY -> fact.value().equals(v.categoryName()) || fact.value().equals(v.categorySlug());
                case MATERIAL -> fact.value().equals(v.material());
                case STYLE -> fact.value().equals(v.style());
                case GENDER -> v.gender() != null && fact.value().equals(v.gender().name());
                case PRICE -> priceMatches(fact.value(), v.price());
                case TAG -> v.tags().contains(fact.value());
            };
            if (valid) facts.add(fact);
        }
        if (facts.isEmpty()) facts.add(new MatchedFact(FactField.PRICE, v.price().toPlainString()));
        var reasons = choice.reasonCodes().stream().filter(Objects::nonNull).distinct()
                .filter(code -> code != ReasonCode.WITHIN_BUDGET || need.minPrice() != null || need.maxPrice() != null).toList();
        return new Choice(v.variantId(), reasons, List.copyOf(facts));
    }
    private boolean priceMatches(String value, java.math.BigDecimal price) {
        try { return new java.math.BigDecimal(value).compareTo(price) == 0; }
        catch (NumberFormatException invalid) { return false; }
    }
    private void check(BooleanSupplier cancelled, long deadline) {
        if (cancelled.getAsBoolean() || Thread.currentThread().isInterrupted() || System.nanoTime() >= deadline)
            throw new java.util.concurrent.CancellationException();
    }
}

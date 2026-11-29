package com.conglapdev.fashionecommerce.chat;

import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;
import java.math.BigDecimal;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;

@Service
public class LegacyChatService {
    private final LegacyChatModel model;
    private final ChatQueryService query;
    private final ControlledChatRenderer renderer;
    public LegacyChatService(LegacyChatModel model, ChatQueryService query, ControlledChatRenderer renderer) {
        this.model = model; this.query = query; this.renderer = renderer;
    }
    public record Answer(Result result, Session session) {
        public Answer(Result result, Criteria criteria) { this(result, new Session(criteria, List.of(), result.products(), result.suggestedActions())); }
        public Criteria criteria() { return session.criteria(); }
    }

    public Answer answer(UUID userId, Request request, Session session, Consumer<String> status, BooleanSupplier cancelled) {
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(50);
        check(cancelled);
        status.accept("Mình đang chọn mẫu phù hợp...");
        Consumer<String> internalStatus = ignored -> check(cancelled);
        ResponseType routed = ChatTurnRouter.route(request.message());
        Plan proposal = request.actionId() == null ? null : action(request, session);
        Facets facets = Objects.requireNonNullElse(query.facets(), Facets.empty());
        if (proposal == null && routed != null && List.of(ResponseType.STORE_OVERVIEW, ResponseType.OUTSIDE_CATALOG,
                ResponseType.EXTERNAL_REQUEST, ResponseType.COMPARE, ResponseType.RESTORE).contains(routed)) proposal = ChatTurnRouter.direct(routed);
        if (proposal == null) {
            proposal = model.plan(session, request.message(), facets);
            if (proposal != null && routed != null) proposal = type(proposal, routed);
        }
        if (proposal == null || proposal.responseType() == null || proposal.criteria() == null) throw new IllegalStateException("Invalid plan");
        if (proposal.responseType() == ResponseType.OUTSIDE_CATALOG || proposal.responseType() == ResponseType.EXTERNAL_REQUEST) {
            var direct = new Plan(proposal.responseType(), Criteria.empty(), List.of(), QuestionCode.NONE, TurnIntent.REFINE,
                    List.of(), BodyProfile.empty(), ChatTurnRouter.outsideLabel(request.message()));
            return new Answer(renderer.render(request.sessionId(), request.turnId(), direct, List.of(), false), session);
        }
        if (proposal.responseType() == ResponseType.RESTORE) return restore(request, session, facets);
        if (proposal.responseType() == ResponseType.COMPARE) return compare(request, session, facets);
        if (proposal.responseType() == ResponseType.STORE_OVERVIEW) proposal = new Plan(ResponseType.STORE_OVERVIEW, Criteria.empty(), List.of(), QuestionCode.ASK_GENDER,
                TurnIntent.NEW_SEARCH, List.of(), BodyProfile.empty());
        var resolved = ChatConversationState.resolveNeed(session, proposal, request.message(), facets);
        Plan plan = resolved.plan();
        Criteria criteria = validate(plan.criteria());
        check(cancelled);
        List<Variant> products = List.of();
        UserNeed need = UserNeed.from(criteria, plan.bodyProfile(), resolved.genderConfirmed()).withPreferences(plan.preferences());
        if (plan.responseType() == ResponseType.OUTFIT || need.preferences().budgetScope() == BudgetScope.OUTFIT_TOTAL) {
            criteria = new Criteria(null, criteria.size(), criteria.color(), criteria.brand(), criteria.minPrice(), criteria.maxPrice(), criteria.gender(),
                    List.of(), List.of(), criteria.excludedProductIds(), criteria.purpose());
            plan = new Plan(ResponseType.OUTFIT, criteria, plan.adviceCodes(), plan.questionCode(), plan.turnIntent(), plan.clearFields(),
                    plan.bodyProfile(), null, plan.preferences());
            need = UserNeed.from(criteria, plan.bodyProfile(), resolved.genderConfirmed()).withPreferences(plan.preferences());
        }
        ChatToolLoop.Answer consultation = null;
        if (conflicting(need)) consultation = new ChatToolLoop.Answer(new ResponsePlan(List.of(), List.of(), Outcome.CONFLICT, QuestionCode.ASK_NEED, List.of()), List.of(), List.of());
        else if (plan.responseType() == ResponseType.SEARCH || plan.responseType() == ResponseType.DISCOVER
                || plan.responseType() == ResponseType.AVAILABILITY_CHECK || plan.responseType() == ResponseType.OUTFIT) {
            List<UUID> scope;
            try { scope = referencedProducts(request.message(), session.products()); }
            catch (com.conglapdev.fashionecommerce.shared.exception.AppException ambiguity) {
                var ask = new Plan(ResponseType.ASK, criteria, List.of(), QuestionCode.ASK_REFERENCE);
                return new Answer(renderer.render(request.sessionId(), request.turnId(), ask, List.of(), false), session);
            }
            List<UUID> anchors = plan.responseType() == ResponseType.OUTFIT && scope != null ? scope : List.of();
            if (plan.responseType() == ResponseType.OUTFIT) scope = null;
            String originalNeed = resolved.searchMessage().equals(request.message()) ? request.message()
                    : resolved.searchMessage() + "\nCập nhật của khách: " + request.message();
            List<UUID> ranking = List.of();
            if (plan.responseType() == ResponseType.DISCOVER && need.openDiscovery() && scope == null)
                ranking = query.discoveryScope(userId, request.sessionId());
            var retrieval = need;
            consultation = new ChatToolLoop(model, query, ranking, !anchors.isEmpty()).run(retrieval, plan, originalNeed, facets, scope, internalStatus, cancelled, deadline);
            if (!anchors.isEmpty()) consultation = anchorOutfit(need, facets, anchors, consultation);
            products = consultation.products();
        }
        check(cancelled);
        var result = consultation == null ? renderer.render(request.sessionId(), request.turnId(), products,
                new ControlledChatRenderer.Context(plan, facets, false, null, false))
                : renderer.renderResponse(request.sessionId(), request.turnId(), plan, facets, consultation);
        var shown = new LinkedHashSet<UUID>();
        if (plan.turnIntent() != TurnIntent.NEW_SEARCH) shown.addAll(session.shownProductIds());
        products.forEach(v -> shown.add(v.productId()));
        var pending = plan.responseType() == ResponseType.STORE_OVERVIEW ? QuestionCode.ASK_GENDER : plan.responseType() == ResponseType.ASK ? plan.questionCode() : consultation != null
                && consultation.response().outcome() == Outcome.NEED_CLARIFICATION ? consultation.response().nextQuestionCode() : QuestionCode.NONE;
        var references = products.isEmpty() && plan.turnIntent() != TurnIntent.NEW_SEARCH ? session.products() : products;
        var views = new ArrayList<>(session.memory().views());
        if (views.isEmpty() && !session.products().isEmpty()) views.add(new SavedView(session.userNeed(), session.products().stream().map(Variant::productId).toList(), session.searchMessage()));
        if (!products.isEmpty()) {
            var view = new SavedView(need, products.stream().map(Variant::productId).toList(), resolved.searchMessage());
            if (views.isEmpty() || !views.getLast().equals(view)) views.add(view);
        }
        var inspected = new LinkedHashSet<UUID>();
        if (plan.turnIntent() == TurnIntent.EXPAND_MORE) inspected.addAll(session.memory().inspectedProductIds());
        if (consultation != null) inspected.addAll(consultation.inspectedProductIds());
        var memory = new ConversationMemory(views.stream().skip(Math.max(0, views.size()-6)).toList(), List.copyOf(inspected), plan.preferences().fittingQuestion());
        var state = new Session(criteria, session.messages(), references, result.suggestedActions(), plan.bodyProfile(),
                resolved.genderConfirmed(), List.copyOf(shown), pending, resolved.searchMessage(), need, memory);
        return new Answer(result, state);
    }

    private Plan action(Request request, Session session) {
        Action action = session.actions().stream().filter(a -> a.id().equals(request.actionId())).findFirst()
                .orElseThrow(() -> RedisChatSessionStore.error(HttpStatus.BAD_REQUEST, "CHAT_INVALID_RESPONSE"));
        if (!action.label().equals(request.message())) throw RedisChatSessionStore.error(HttpStatus.BAD_REQUEST, "CHAT_INVALID_RESPONSE");
        return switch (action.id()) {
            case "GENDER_MALE", "GENDER_FEMALE", "GENDER_ALL" -> new Plan(ResponseType.SEARCH, Criteria.empty(), List.of(), QuestionCode.NONE);
            case "EXPAND_MORE" -> new Plan(ResponseType.SEARCH, Criteria.empty(), List.of(), QuestionCode.NONE, TurnIntent.EXPAND_MORE, List.of(), BodyProfile.empty());
            case "ASK_NEED" -> new Plan(ResponseType.ASK, Criteria.empty(), List.of(), QuestionCode.ASK_NEED, TurnIntent.NEW_SEARCH, List.of(), BodyProfile.empty());
            case "COMPARE" -> ChatTurnRouter.direct(ResponseType.COMPARE);
            default -> new Plan(ResponseType.ASK, Criteria.empty(), List.of(), QuestionCode.valueOf(action.id()));
        };
    }

    private Plan type(Plan p, ResponseType type) {
        return new Plan(type, p.criteria(), p.adviceCodes(), p.questionCode(), p.turnIntent(), p.clearFields(), p.bodyProfile(), p.productType(), p.preferences());
    }
    private ChatToolLoop.Answer anchorOutfit(UserNeed need, Facets facets, List<UUID> anchors, ChatToolLoop.Answer answer) {
        var found = query.searchNeed(need, SearchPlan.broad(), facets, anchors);
        var verified = query.verifyNeed(need, found.variants().stream().map(Variant::variantId).toList());
        var products = new ArrayList<>(verified);
        for (var v : answer.products()) if (products.stream().noneMatch(p -> p.productId().equals(v.productId())
                || ChatProductRelevance.family(p).equals(ChatProductRelevance.family(v)))) products.add(v);
        boolean valid = verified.size() == anchors.size() && products.size() <= 5 && ChatOutfit.valid(need, products);
        var choices = valid ? products.stream().map(v -> new Choice(v.variantId(), List.of(),
                List.of(new MatchedFact(FactField.PRICE, v.price().toPlainString())))).toList() : List.<Choice>of();
        return new ChatToolLoop.Answer(new ResponsePlan(choices, answer.response().unknowns(), valid ? Outcome.FOUND : Outcome.NO_EXACT_MATCH,
                QuestionCode.NONE, List.of()), valid ? List.copyOf(products) : List.of(), answer.searchedCategories(), answer.inspectedProductIds());
    }
    private boolean conflicting(UserNeed n) {
        if (n.minPrice() != null && n.maxPrice() != null && n.minPrice().compareTo(n.maxPrice()) > 0) return true;
        String color = ChatConversationState.fold(n.color());
        if (!color.isBlank() && n.preferences().negativeConstraints().stream().anyMatch(x -> ChatConversationState.fold(x).equals("color:" + color))) return true;
        return ChatConversationState.fold(n.preferences().fitOrStylePreference()).equals("slim")
                && n.preferences().negativeConstraints().stream().anyMatch(x -> x.equalsIgnoreCase("SLIM"));
    }
    private Answer restore(Request request, Session session, Facets facets) {
        var views = session.memory().views();
        if (views.isEmpty()) {
            var ask = new Plan(ResponseType.ASK, session.criteria(), List.of(), QuestionCode.ASK_REFERENCE);
            return new Answer(renderer.render(request.sessionId(), request.turnId(), ask, List.of(), false), session);
        }
        var current = session.products().stream().map(Variant::productId).toList();
        SavedView chosen = views.getLast();
        for (int i = views.size()-1; i >= 0; i--) if (!views.get(i).productIds().equals(current)) { chosen = views.get(i); break; }
        return savedAnswer(request, session, facets, chosen, ResponseType.RESTORE, chosen.productIds());
    }
    private Answer compare(Request request, Session session, Facets facets) {
        SavedView view = new SavedView(session.userNeed(), session.products().stream().map(Variant::productId).toList(), session.searchMessage());
        if (view.productIds().size() < 2) {
            for (int i = session.memory().views().size()-1; i >= 0; i--) {
                if (session.memory().views().get(i).productIds().size() >= 2) { view = session.memory().views().get(i); break; }
            }
        }
        var indexes = new LinkedHashSet<Integer>();
        var matcher = java.util.regex.Pattern.compile("\\b(?:mau|thu|so|va)\\s*(nhat|hai|ba|bon|nam|\\d+)\\b")
                .matcher(ChatConversationState.fold(request.message()));
        while (matcher.find()) {
            String value = matcher.group(1);
            int index = switch(value) { case "nhat" -> 1; case "hai" -> 2; case "ba" -> 3; case "bon" -> 4; case "nam" -> 5; default -> Integer.parseInt(value); };
            indexes.add(index-1);
        }
        var ids = new ArrayList<UUID>();
        if (indexes.isEmpty()) ids.addAll(view.productIds().stream().limit(2).toList());
        else for (int index : indexes) if (index >= 0 && index < view.productIds().size()) ids.add(view.productIds().get(index));
        return savedAnswer(request, session, facets, view, ResponseType.COMPARE, ids);
    }
    private Answer savedAnswer(Request request, Session session, Facets facets, SavedView view, ResponseType responseType, List<UUID> productIds) {
        var n = view.need();
        var found = query.searchNeed(n, SearchPlan.broad(), facets, productIds);
        var verified = query.verifyNeed(n, found.variants().stream().map(Variant::variantId).toList());
        if (n.preferences().budgetScope() == BudgetScope.OUTFIT_TOTAL && !ChatOutfit.valid(n, verified)) verified = List.of();
        var order = new HashMap<UUID,Integer>();
        for (int i = 0; i < productIds.size(); i++) order.put(productIds.get(i), i);
        verified = verified.stream().sorted(Comparator.comparingInt(v -> order.getOrDefault(v.productId(), 999))).toList();
        var prefs = new Preferences(n.preferences().seasonOrWeather(), n.preferences().fitOrStylePreference(), n.preferences().negativeConstraints(),
                n.preferences().person(), false, n.preferences().budgetScope(), n.preferences().outfitPieces());
        n = n.withPreferences(prefs);
        var plan = new Plan(responseType, n.criteria(), List.of(), QuestionCode.NONE, TurnIntent.REFINE, List.of(), n.bodyProfile(), n.productType(), prefs);
        var result = renderer.render(request.sessionId(), request.turnId(), verified, new ControlledChatRenderer.Context(plan, facets, false, null, false));
        var state = new Session(n.criteria(), session.messages(), verified, result.suggestedActions(), n.bodyProfile(), n.gender() != null,
                session.shownProductIds(), verified.size() < 2 && responseType == ResponseType.COMPARE ? QuestionCode.ASK_REFERENCE : QuestionCode.NONE,
                view.searchMessage(), n, session.memory());
        return new Answer(result, state);
    }

    public Result replay(Request request, RedisChatSessionStore.StoredTurn stored) {
        if (!"DONE".equals(stored.state()) || stored.result() == null) throw RedisChatSessionStore.error(HttpStatus.CONFLICT, "CHAT_CANCELLED");
        if (stored.result().products().isEmpty()) return stored.result();
        var products = query.verifyNeed(stored.userNeed(),
                stored.result().products().stream().map(Variant::variantId).toList());
        var latest = products.isEmpty() ? query.search(stored.criteria(), false, null, request.sessionId(),
                stored.result().products().stream().map(Variant::productId).distinct().toList()) : null;
        var plan = new Plan(stored.userNeed().preferences().budgetScope() == BudgetScope.OUTFIT_TOTAL
                || !stored.userNeed().preferences().outfitPieces().isEmpty() ? ResponseType.OUTFIT : ResponseType.SEARCH,
                stored.criteria(), List.of(), QuestionCode.NONE, TurnIntent.REFINE, List.of(), stored.bodyProfile(), stored.userNeed().productType(), stored.userNeed().preferences());
        if (plan.responseType() == ResponseType.OUTFIT && !ChatOutfit.valid(stored.userNeed(), products)) products = List.of();
        return renderer.render(request.sessionId(), request.turnId(), products,
                new ControlledChatRenderer.Context(plan, Objects.requireNonNullElse(query.facets(), Facets.empty()),
                        latest != null && latest.unavailable(), latest == null ? null : latest.unavailableVariant(), false));
    }
    private void validateSelection(Selection selection, Plan plan, List<Variant> candidates) {
        if (selection == null || selection.matchedVariantIds() == null || selection.matchedVariantIds().size() > 5
                || selection.responseType() != plan.responseType() || selection.reasonCodes() == null
                || selection.adviceCodes() == null || selection.questionCode() == null) throw new IllegalStateException("Invalid selection");
        var allowed = new HashSet<>(candidates.stream().map(Variant::variantId).toList());
        if (!allowed.containsAll(selection.matchedVariantIds())) throw new IllegalStateException("Non-candidate selection");
    }
    private Criteria validate(Criteria c) {
        for (String value : new String[]{c.query(), c.size(), c.color(), c.brand()})
            if (value != null && value.length() > 120) throw new IllegalStateException("Criteria too long");
        for (BigDecimal value : new BigDecimal[]{c.minPrice(), c.maxPrice()})
            if (value != null && (value.signum() < 0 || value.compareTo(new BigDecimal("1000000000")) > 0)) throw new IllegalStateException("Invalid budget");
        if (c.categorySlugs().size() > 500 || c.styles().size() > 50 || c.excludedProductIds().size() > 250) throw new IllegalStateException("Too many filters");
        return c;
    }
    private List<UUID> referencedProducts(String message, List<Variant> previous) {
        String text = ChatConversationState.fold(message);
        var ordinal = java.util.regex.Pattern.compile("\\b(?:(?:mau|ao|san pham|cai)\\s+(?:thu|so)|thu)\\s*(nhat|hai|ba|bon|nam|\\d+)\\b")
                .matcher(ChatConversationState.fold(message.replaceAll("\\bsố\\s*", "thứ ")));
        int index = -1;
        if (ordinal.find()) index = switch (ordinal.group(1)) {
            case "nhat" -> 0; case "hai" -> 1; case "ba" -> 2; case "bon" -> 3; case "nam" -> 4;
            default -> { try { int value = Integer.parseInt(ordinal.group(1)); yield value > 0 ? value-1 : -2; } catch (NumberFormatException invalid) { yield -2; } }
        };
        if (index < 0 && text.contains("dau tien")) index = 0;
        if (index < 0 && text.matches(".*\\b(mau nay|ao nay|san pham nay|mau do|cai do|giong mau truoc)\\b.*")) index = previous.size() == 1 ? 0 : -2;
        if (index == -2 || index >= previous.size()) throw RedisChatSessionStore.error(HttpStatus.BAD_REQUEST, "CHAT_REFERENCE_AMBIGUOUS");
        return index < 0 ? null : List.of(previous.get(index).productId());
    }
    private void check(BooleanSupplier cancelled) {
        if (cancelled.getAsBoolean() || Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException();
    }
}

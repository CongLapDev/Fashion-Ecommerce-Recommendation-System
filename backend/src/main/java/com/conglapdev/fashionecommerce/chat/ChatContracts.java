package com.conglapdev.fashionecommerce.chat;

import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Criteria;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Variant;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import java.math.BigDecimal;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;

public final class ChatContracts {
    private ChatContracts() {}
    public enum ResponseType { GREETING, SEARCH, DISCOVER, ADVICE, ASK, UNSUPPORTED,
        STORE_OVERVIEW, AVAILABILITY_CHECK, OUTSIDE_CATALOG, EXTERNAL_REQUEST, COMPARE, OUTFIT, RESTORE }
    public enum ReasonCode { MATCHES_REQUEST, WITHIN_BUDGET }
    public enum AdviceCode { SIZE_GUIDE, COLOR_PAIRING, FABRIC_CARE }
    public enum QuestionCode { NONE, ASK_NEED, ASK_SIZE, ASK_BUDGET, ASK_COLOR, ASK_GENDER, ASK_REFERENCE, ASK_RECIPIENT, ASK_STYLE }
    public enum TurnIntent { NEW_SEARCH, REFINE, EXPAND_MORE, CLEAR_FILTER }
    public enum ClearField { SIZE, COLOR, BRAND, BUDGET, CATEGORY, QUERY, STYLES, PURPOSE, WEATHER, STYLE_PREFERENCE, NEGATIVES, BODY_PROFILE }
    public enum Weather { COLD, HOT, RAIN, ANY }
    public enum Recipient { SELF, BOYFRIEND, GIRLFRIEND, FATHER, MOTHER, OTHER }
    public enum BudgetScope { PER_ITEM, OUTFIT_TOTAL }
    public enum Piece { TOP, PANTS, DRESS, SKIRT, SHOES, JACKET, SWEATER, ACCESSORY }
    public record Preferences(Weather seasonOrWeather, String fitOrStylePreference, List<String> negativeConstraints,
                              Recipient recipient, boolean fittingQuestion, BudgetScope budgetScope, List<Piece> outfitPieces) {
        public Preferences {
            negativeConstraints = negativeConstraints == null ? List.of() : List.copyOf(negativeConstraints);
            outfitPieces = outfitPieces == null ? List.of() : List.copyOf(outfitPieces);
            if (negativeConstraints.size() > 20 || negativeConstraints.stream().anyMatch(n -> n.length() > 80)
                    || outfitPieces.size() > 8 || fitOrStylePreference != null && fitOrStylePreference.length() > 120)
                throw new IllegalArgumentException("Invalid preference limits");
        }
        public Preferences(Weather weather, String style, List<String> negatives, Recipient recipient, boolean fitting, BudgetScope scope) {
            this(weather, style, negatives, recipient, fitting, scope, List.of());
        }
        public static Preferences empty() { return new Preferences(null, null, List.of(), null, false, null); }
        public Recipient person() { return recipient == null ? Recipient.SELF : recipient; }
    }
    public enum Audience { MALE, FEMALE, ALL, UNISEX }
    public enum Outcome { FOUND, NEED_CLARIFICATION, NO_EXACT_MATCH, EXHAUSTED, UNSUPPORTED, NOT_CARRIED, ATTRIBUTE_UNKNOWN, VARIANT_UNAVAILABLE, CONFLICT, INSUFFICIENT_EVIDENCE }
    public enum FactField { CATEGORY, STYLE, MATERIAL, PRICE, GENDER, TAG }
    public enum Unknown { SIZE_CHART_MISSING, BUDGET_UNSPECIFIED, COLOR_UNSPECIFIED }
    public enum ToolName { inspect_catalog_facets, search_shop_variants, get_candidate_details, finish_consultation }
    public record UserNeed(String productType, Purpose purpose, Audience gender, String size, String color,
                           String brand, BigDecimal minPrice, BigDecimal maxPrice, BodyProfile bodyProfile,
                           List<UUID> excludedProductIds, Preferences preferences) {
        public UserNeed {
            bodyProfile = bodyProfile == null ? BodyProfile.empty() : bodyProfile;
            excludedProductIds = excludedProductIds == null ? List.of() : List.copyOf(excludedProductIds);
            preferences = preferences == null ? Preferences.empty() : preferences;
        }
        public UserNeed(String productType, Purpose purpose, Audience gender, String size, String color,
                        String brand, BigDecimal minPrice, BigDecimal maxPrice, BodyProfile body, List<UUID> excluded) {
            this(productType, purpose, gender, size, color, brand, minPrice, maxPrice, body, excluded, Preferences.empty());
        }
        public Criteria criteria() {
            return new Criteria(productType, size, color, brand, minPrice, maxPrice,
                    gender == null || gender == Audience.ALL ? null : Gender.valueOf(gender.name()),
                    List.of(), List.of(), excludedProductIds, purpose);
        }
        public boolean openDiscovery() {
            return productType == null && purpose == null && size == null && color == null && brand == null
                    && minPrice == null && maxPrice == null && preferences.seasonOrWeather() == null
                    && preferences.fitOrStylePreference() == null && preferences.negativeConstraints().isEmpty();
        }
        public UserNeed withPreferences(Preferences prefs) {
            return new UserNeed(productType, purpose, gender, size, color, brand, minPrice, maxPrice, bodyProfile, excludedProductIds, prefs);
        }
        public static UserNeed from(Criteria c, BodyProfile body, boolean confirmed) {
            return new UserNeed(c.query(), c.purpose(), c.gender() == null ? confirmed ? Audience.ALL : null
                    : Audience.valueOf(c.gender().name()), c.size(), c.color(), c.brand(), c.minPrice(), c.maxPrice(), body, c.excludedProductIds());
        }
    }
    /** Inferred catalog filters exist only during a single turn. */
    public record SearchPlan(List<String> categorySlugs, List<String> styles, String keywords) {
        public SearchPlan {
            categorySlugs = categorySlugs == null ? List.of() : List.copyOf(categorySlugs);
            styles = styles == null ? List.of() : List.copyOf(styles);
        }
        public static SearchPlan broad() { return new SearchPlan(List.of(), List.of(), null); }
        @com.fasterxml.jackson.annotation.JsonIgnore
        public boolean isBroad() { return categorySlugs.isEmpty() && styles.isEmpty() && (keywords == null || keywords.isBlank()); }
    }
    public record MatchedFact(FactField field, String value) {}
    public record Choice(UUID variantId, List<ReasonCode> reasonCodes, List<MatchedFact> matchedFacts) {}
    public record ResponsePlan(List<Choice> selectedChoices, List<Unknown> unknowns, Outcome outcome,
                               QuestionCode nextQuestionCode, List<String> suggestedActions) {}
    public record ToolStep(ToolName name, SearchPlan searchPlan, List<UUID> productIds, ResponsePlan responsePlan) {}
    public record ToolResult(ToolName name, SearchPlan searchPlan, Facets facets, List<Variant> candidates, boolean complete) {}
    public record Consultation(UserNeed userNeed, String userMessage, Plan turn, Facets facets,
                               List<ToolResult> toolResults, List<Variant> candidates, boolean mustBroaden, boolean toolsExhausted) {}
    public record BodyProfile(Double heightCm, Double weightKg) {
        public static BodyProfile empty() { return new BodyProfile(null, null); }
        public boolean known() { return heightCm != null || weightKg != null; }
    }
    public record Request(@NotNull UUID sessionId, @NotNull UUID turnId,
                          @NotBlank @Size(max = 2000) String message, @Size(max = 100) String actionId) {
        @Override public String toString() { return "ChatRequest[sessionId=" + sessionId + ",turnId=" + turnId + "]"; }
    }
    public record Action(String id, String label) {}
    public record Result(UUID sessionId, UUID turnId, String reply, List<Variant> products, List<Action> suggestedActions,
                         Outcome outcome, List<Unknown> unknowns) {
        public Result(UUID sessionId, UUID turnId, String reply, List<Variant> products, List<Action> actions) {
            this(sessionId, turnId, reply, products, actions, null, List.of());
        }
    }
    public record Message(String role, String text) {}
    public record SavedView(UserNeed need, List<UUID> productIds, String searchMessage) {}
    public record ConversationMemory(List<SavedView> views, List<UUID> inspectedProductIds, boolean fittingRequested) {
        public ConversationMemory {
            views = views == null ? List.of() : List.copyOf(views);
            inspectedProductIds = inspectedProductIds == null ? List.of() : List.copyOf(inspectedProductIds);
        }
        public static ConversationMemory empty() { return new ConversationMemory(List.of(), List.of(), false); }
    }
    public record Session(Criteria criteria, List<Message> messages, List<Variant> products, List<Action> actions,
                          BodyProfile bodyProfile, boolean genderConfirmed, List<UUID> shownProductIds,
                          QuestionCode pendingQuestion, String searchMessage, UserNeed userNeed, ConversationMemory memory, AiChatTypes.State aiState) {
        public Session {
            criteria = criteria == null ? Criteria.empty() : criteria;
            messages = messages == null ? List.of() : List.copyOf(messages);
            products = products == null ? List.of() : List.copyOf(products);
            actions = actions == null ? List.of() : List.copyOf(actions);
            bodyProfile = bodyProfile == null ? BodyProfile.empty() : bodyProfile;
            genderConfirmed = genderConfirmed || criteria.gender() != null;
            shownProductIds = shownProductIds == null ? products.stream().map(Variant::productId).distinct().toList() : List.copyOf(shownProductIds);
            pendingQuestion = pendingQuestion == null ? QuestionCode.NONE : pendingQuestion;
            searchMessage = searchMessage == null ? "" : searchMessage;
            userNeed = userNeed == null ? UserNeed.from(criteria, bodyProfile, genderConfirmed) : userNeed;
            memory = memory == null ? ConversationMemory.empty() : memory;
        }
        public Session(Criteria criteria, List<Message> messages, List<Variant> products, List<Action> actions,
                       BodyProfile body, boolean genderConfirmed, List<UUID> shown, QuestionCode pending, String searchMessage, UserNeed userNeed, ConversationMemory memory) {
            this(criteria,messages,products,actions,body,genderConfirmed,shown,pending,searchMessage,userNeed,memory,null);
        }
        public Session(Criteria criteria, List<Message> messages, List<Variant> products, List<Action> actions,
                       BodyProfile body, boolean genderConfirmed, List<UUID> shown, QuestionCode pending, String searchMessage, UserNeed userNeed) {
            this(criteria, messages, products, actions, body, genderConfirmed, shown, pending, searchMessage, userNeed, null);
        }
        public Session(Criteria criteria, List<Message> messages, List<Variant> products, List<Action> actions,
                       BodyProfile bodyProfile, boolean genderConfirmed, List<UUID> shownProductIds,
                       QuestionCode pendingQuestion, String searchMessage) {
            this(criteria, messages, products, actions, bodyProfile, genderConfirmed, shownProductIds, pendingQuestion, searchMessage, null);
        }
        public Session(Criteria criteria, List<Message> messages, List<Variant> products, List<Action> actions) {
            this(criteria, messages, products, actions, BodyProfile.empty(), criteria != null && criteria.gender() != null,
                    null, QuestionCode.NONE, "");
        }
        public Session recordExchange(List<Message> previousMessages,Request request,Result result) {
            var history=new java.util.ArrayList<>(previousMessages);
            history.add(new Message("user",request.message()));
            history.add(new Message("assistant",result.reply()));
            return new Session(criteria,history,products,result.suggestedActions(),bodyProfile,genderConfirmed,
                    shownProductIds,pendingQuestion,searchMessage,userNeed,memory,aiState);
        }
        public static Session empty() { return new Session(Criteria.empty(), List.of(), List.of(), List.of()); }
    }
    public record Plan(ResponseType responseType, Criteria criteria, List<AdviceCode> adviceCodes, QuestionCode questionCode,
                       TurnIntent turnIntent, List<ClearField> clearFields, BodyProfile bodyProfile, String productType, Preferences preferences) {
        public Plan {
            adviceCodes = adviceCodes == null ? List.of() : List.copyOf(adviceCodes);
            turnIntent = turnIntent == null ? TurnIntent.REFINE : turnIntent;
            clearFields = clearFields == null ? List.of() : List.copyOf(clearFields);
            bodyProfile = bodyProfile == null ? BodyProfile.empty() : bodyProfile;
            preferences = preferences == null ? Preferences.empty() : preferences;
        }
        public Plan(ResponseType type, Criteria criteria, List<AdviceCode> advice, QuestionCode question, TurnIntent intent,
                    List<ClearField> clear, BodyProfile body, String productType) {
            this(type, criteria, advice, question, intent, clear, body, productType, Preferences.empty());
        }
        public Plan(ResponseType type, Criteria criteria, List<AdviceCode> adviceCodes, QuestionCode question,
                    TurnIntent intent, List<ClearField> clearFields, BodyProfile body) {
            this(type, criteria, adviceCodes, question, intent, clearFields, body, criteria == null ? null : criteria.query());
        }
        public Plan(ResponseType type, Criteria criteria, List<AdviceCode> adviceCodes, QuestionCode question) {
            this(type, criteria, adviceCodes, question, TurnIntent.REFINE, List.of(), BodyProfile.empty());
        }
    }
    public record Selection(ResponseType responseType, List<UUID> matchedVariantIds, List<ReasonCode> reasonCodes,
                            List<AdviceCode> adviceCodes, QuestionCode questionCode) {}
}

package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;

class ChatConversationStateTest {
    private final Facets facets = new Facets(List.of(new CategoryOption("shirts", "Áo sơ mi", null),
            new CategoryOption("underwear", "Quần lót", null)), List.of("Office", "Casual"));
    @Test void freshRequestCannotReuseUnstatedColorSizeBudgetOrPurposeFromModel() {
        var old = new Criteria(null, "XL", "Xanh", "HCL", null, BigDecimal.valueOf(500000), Gender.MALE,
                List.of("shirts"), List.of("Office"), List.of(), Purpose.WORK);
        var previous = new Session(old, List.of(), List.of(), List.of(), new BodyProfile(175.0, 70.0), true,
                List.of(UUID.randomUUID()), QuestionCode.NONE, "Áo đi làm");
        var staleDelta = new Criteria("quần lót", "XL", "Xanh", "HCL", null, BigDecimal.valueOf(500000), null,
                List.of("underwear"), List.of("Office"), List.of(), Purpose.WORK);
        var resolved = ChatConversationState.resolve(previous, new Plan(ResponseType.SEARCH, staleDelta, List.of(), QuestionCode.NONE), "Tìm quần lót", facets);
        var c = resolved.plan().criteria();
        assertThat(resolved.plan().turnIntent()).isEqualTo(TurnIntent.NEW_SEARCH);
        assertThat(c.color()).isNull(); assertThat(c.size()).isNull(); assertThat(c.maxPrice()).isNull();
        assertThat(c.brand()).isNull(); assertThat(c.purpose()).isNull(); assertThat(c.styles()).isEmpty();
        assertThat(c.gender()).isEqualTo(Gender.MALE); assertThat(c.categorySlugs()).containsExactly("underwear");
        assertThat(resolved.plan().bodyProfile()).isEqualTo(previous.bodyProfile());
    }
    @Test void colorActionIsNotConfusedWithMoreProductModelsAndBodyUpdateKeepsWorkNeed() {
        var c = new Criteria(null, null, "Xanh", null, null, null, null, List.of("shirts"), List.of(), List.of(), Purpose.WORK);
        var session = new Session(c, List.of(), List.of(), List.of());
        var color = ChatConversationState.resolve(session, new Plan(ResponseType.ASK, Criteria.empty(), List.of(), QuestionCode.ASK_COLOR), "Chọn màu khác", facets);
        assertThat(color.plan().turnIntent()).isEqualTo(TurnIntent.REFINE);
        var moreColors = ChatConversationState.resolve(session, new Plan(ResponseType.SEARCH, Criteria.empty(), List.of(), QuestionCode.NONE), "Xem nhiều màu hơn", facets);
        assertThat(moreColors.plan().turnIntent()).isEqualTo(TurnIntent.REFINE);
        var body = ChatConversationState.resolve(session, new Plan(ResponseType.SEARCH, Criteria.empty(), List.of(), QuestionCode.NONE), "cho nam 1m75 70kg", facets);
        assertThat(body.plan().criteria().purpose()).isEqualTo(Purpose.WORK);
        assertThat(body.plan().criteria().categorySlugs()).containsExactly("shirts");
        assertThat(body.plan().bodyProfile()).isEqualTo(new BodyProfile(175.0, 70.0));
        assertThat(body.plan().criteria().gender()).isEqualTo(Gender.MALE);
    }
    @Test void modelCannotGuessGenderOrPrioritizeSizeQuestionBeforeGender() {
        var c = new Criteria("áo", null, null, null, null, null, Gender.FEMALE, List.of("shirts"), List.of(), List.of(), Purpose.WORK);
        var resolved = ChatConversationState.resolve(Session.empty(), new Plan(ResponseType.ASK, c, List.of(), QuestionCode.ASK_SIZE), "Áo đi làm", facets);
        assertThat(resolved.plan().questionCode()).isEqualTo(QuestionCode.ASK_GENDER);
        assertThat(resolved.plan().criteria().gender()).isNull();
    }
    @Test void allMaleProductsDoesNotMeanAllGenders() {
        var resolved = ChatConversationState.resolve(Session.empty(), new Plan(ResponseType.SEARCH, Criteria.empty(), List.of(), QuestionCode.NONE),
                "Tìm tất cả áo nam", facets);
        assertThat(resolved.plan().criteria().gender()).isEqualTo(Gender.MALE);
    }
    @Test void oldRedisSessionJsonLoadsWithSafeDefaults() throws Exception {
        var session = new ObjectMapper().readValue("{\"criteria\":{\"query\":\"ao\"},\"messages\":[],\"products\":[],\"actions\":[]}", Session.class);
        assertThat(session.bodyProfile()).isEqualTo(BodyProfile.empty());
        assertThat(session.genderConfirmed()).isFalse(); assertThat(session.shownProductIds()).isEmpty();
        assertThat(session.criteria().categorySlugs()).isEmpty();
    }
    @Test void moreOrClearWordsNeverTurnAnUnsupportedRequestIntoShopping() {
        var plan = new Plan(ResponseType.UNSUPPORTED, Criteria.empty(), List.of(), QuestionCode.NONE);
        assertThat(ChatConversationState.resolve(Session.empty(), plan, "Tìm nhiều mẫu hơn laptop Dell", facets).plan().responseType())
                .isEqualTo(ResponseType.UNSUPPORTED);
        assertThat(ChatConversationState.resolve(Session.empty(), plan, "Không giới hạn giá điện thoại", facets).plan().responseType())
                .isEqualTo(ResponseType.UNSUPPORTED);
    }

    @Test void explicitRicherProductTypeSurvivesTheGenericFamilyFallback() {
        for (String type : List.of("áo khoác gió", "áo chống nắng")) {
            var proposal = new Plan(ResponseType.SEARCH, Criteria.empty(), List.of(), QuestionCode.NONE,
                    TurnIntent.NEW_SEARCH, List.of(), BodyProfile.empty(), type);
            var resolved = ChatConversationState.resolveNeed(Session.empty(), proposal, "Tìm " + type + " nam", facets);
            assertThat(ChatConversationState.fold(resolved.plan().productType())).isEqualTo(ChatConversationState.fold(type));
            assertThat(ChatConversationState.fold(resolved.plan().criteria().query())).isEqualTo(ChatConversationState.fold(type));
            assertThat(resolved.plan().criteria().gender()).isEqualTo(Gender.MALE);
        }
        var generic = new Plan(ResponseType.SEARCH, Criteria.empty(), List.of(), QuestionCode.NONE,
                TurnIntent.NEW_SEARCH, List.of(), BodyProfile.empty(), "áo");
        var jacket = ChatConversationState.resolveNeed(Session.empty(), generic, "Tìm áo khoác nam", facets);
        assertThat(jacket.plan().productType()).isEqualTo("áo khoác");
    }

    @Test void guessedShirtSubtypeAndCategoryDoNotBecomeHardRequirementsForGenericWorkTops() {
        var guess = new Criteria(null, null, null, null, null, null, null,
                List.of("shirts"), List.of("Office"), List.of(), Purpose.WORK);
        var proposal = new Plan(ResponseType.SEARCH, guess, List.of(), QuestionCode.NONE,
                TurnIntent.NEW_SEARCH, List.of(), BodyProfile.empty(), "áo sơ mi");
        var resolved = ChatConversationState.resolveNeed(Session.empty(), proposal, "Tôi muốn tìm áo đi làm", facets);
        assertThat(resolved.plan().productType()).isEqualTo("áo");
        assertThat(resolved.plan().criteria().query()).isEqualTo("áo");
        assertThat(resolved.plan().criteria().purpose()).isEqualTo(Purpose.WORK);
        assertThat(resolved.plan().criteria().categorySlugs()).isEmpty();
        assertThat(resolved.plan().criteria().styles()).isEmpty();
    }
    @Test void generalQuanAoRequestMustNotTurnIntoPantsOnly() {
        var proposal = new Plan(ResponseType.SEARCH, Criteria.empty(), List.of(), QuestionCode.NONE,
                TurnIntent.NEW_SEARCH, List.of(), BodyProfile.empty(), null);
        var resolved = ChatConversationState.resolveNeed(Session.empty(), proposal, "Tìm quần áo nữ đi làm", facets);
        assertThat(resolved.plan().criteria().query()).isNull();
        assertThat(resolved.plan().productType()).isNull();
        assertThat(resolved.plan().criteria().purpose()).isEqualTo(Purpose.WORK);
        assertThat(resolved.plan().criteria().gender()).isEqualTo(Gender.FEMALE);
    }
    @Test void explicitWorkTopRequestCannotBeLostWhenModelCallsItAGreeting() {
        var greeting = new Plan(ResponseType.GREETING, Criteria.empty(), List.of(), QuestionCode.NONE);
        var first = ChatConversationState.resolveNeed(Session.empty(), greeting, "tìm áo đi làm", facets);
        assertThat(first.plan().responseType()).isEqualTo(ResponseType.ASK);
        assertThat(first.plan().questionCode()).isEqualTo(QuestionCode.ASK_GENDER);
        var session = new Session(first.plan().criteria(), List.of(), List.of(), List.of(), BodyProfile.empty(),
                false, List.of(), QuestionCode.ASK_GENDER, "tìm áo đi làm");
        var next = ChatConversationState.resolveNeed(session,
                new Plan(ResponseType.SEARCH, Criteria.empty(), List.of(), QuestionCode.NONE), "cho nam 70kg", facets);
        assertThat(next.plan().criteria().purpose()).isEqualTo(Purpose.WORK);
        assertThat(next.plan().criteria().gender()).isEqualTo(Gender.MALE);
        assertThat(next.plan().bodyProfile().weightKg()).isEqualTo(70.0);
        assertThat(next.plan().criteria().size()).isNull();
        var ambiguous = ChatConversationState.resolveNeed(Session.empty(),
                new Plan(ResponseType.ASK, Criteria.empty(), List.of(), QuestionCode.NONE), "tìm áo đi làm", facets);
        assertThat(ambiguous.plan().questionCode()).isEqualTo(QuestionCode.ASK_GENDER);
    }
    @Test void aboveMillionReplacesTheOldCeilingAndPreservesTheActualNeed() {
        var old = new Criteria("áo", null, null, null, null, new java.math.BigDecimal("500000"), Gender.MALE,
                List.of(), List.of(), List.of(), Purpose.WORK);
        var session = new Session(old, List.of(), List.of(), List.of(), new BodyProfile(null, 70.0), true,
                List.of(), QuestionCode.ASK_BUDGET, "tìm áo nam đi làm");
        for (String text : List.of("trên 1 triệu", "trên 1  triệu")) {
            var wrongModelBudget = new Criteria(null, null, null, null, null, new java.math.BigDecimal("1000000"));
            var proposal = new Plan(ResponseType.SEARCH, wrongModelBudget, List.of(), QuestionCode.NONE,
                    TurnIntent.NEW_SEARCH, List.of(), BodyProfile.empty());
            var resolved = ChatConversationState.resolveNeed(session, proposal, text, facets);
            assertThat(resolved.plan().criteria().minPrice()).isEqualByComparingTo("1000000.01");
            assertThat(resolved.plan().criteria().maxPrice()).isNull();
            assertThat(resolved.plan().criteria().purpose()).isEqualTo(Purpose.WORK);
            assertThat(resolved.plan().criteria().gender()).isEqualTo(Gender.MALE);
            assertThat(resolved.plan().productType()).isEqualTo("áo");
        }
        var below = ChatConversationState.resolveNeed(session, new Plan(ResponseType.SEARCH, Criteria.empty(), List.of(), QuestionCode.NONE),
                "dưới 1,5 triệu", facets);
        assertThat(below.plan().criteria().maxPrice()).isEqualByComparingTo("1499999.99");
        assertThat(below.plan().criteria().minPrice()).isNull();
    }
}

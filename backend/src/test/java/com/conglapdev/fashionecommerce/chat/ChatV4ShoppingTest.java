package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;
import static com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;

class ChatV4ShoppingTest {
    @Test void prematureModelConclusionStillRequiresAnActualCatalogRead() {
        var fixture = new ChatV4ConversationEvaluationTest();
        var query = spy(new ChatQueryService(fixture.catalog(), ids -> new HashSet<>(ids), (u,s) -> List.of()));
        var model = mock(LegacyChatModel.class);
        var need = new UserNeed("giày", null, Audience.MALE, null, null, null, null, null, BodyProfile.empty(), List.of());
        when(model.next(any())).thenReturn(new ToolStep(ToolName.finish_consultation, null, List.of(),
                new ResponsePlan(List.of(), List.of(), Outcome.NO_EXACT_MATCH, QuestionCode.NONE, List.of())));
        var facets = query.facets();
        var answer = new ChatToolLoop(model, query).run(need, new Plan(ResponseType.AVAILABILITY_CHECK, need.criteria(), List.of(), QuestionCode.NONE),
                "shop có giày nam không", facets, null, s -> {}, () -> false, System.nanoTime()+5_000_000_000L);
        assertThat(answer.response().outcome()).isEqualTo(Outcome.NOT_CARRIED);
        verify(query).searchNeed(need, SearchPlan.broad(), facets, null);
        verify(model, times(2)).next(any());
    }
    @Test void specificSkirtAndDressRequestsCannotSubstituteForOneAnother() {
        var dress = new Variant(UUID.randomUUID(), UUID.randomUUID(), "Đầm nữ cổ sơ mi", "dress", null, "M", "Đen",
                java.math.BigDecimal.TEN, null, java.math.BigDecimal.ZERO, "dresses", "Đầm nữ", null, Gender.FEMALE, List.of("M"));
        var skirt = new Variant(UUID.randomUUID(), UUID.randomUUID(), "Chân váy nữ công sở", "skirt", null, "M", "Đen",
                java.math.BigDecimal.TEN, null, java.math.BigDecimal.ZERO, "skirts", "Chân váy nữ", null, Gender.FEMALE, List.of("M"));
        var need = new UserNeed("chân váy", Purpose.WORK, Audience.FEMALE, null, null, null, null, null, BodyProfile.empty(), List.of());
        assertThat(ChatProductRelevance.eligible(need, skirt)).isTrue();
        assertThat(ChatProductRelevance.eligible(need, dress)).isFalse();
        var dressNeed = new UserNeed("đầm", Purpose.WORK, Audience.FEMALE, null, null, null, null, null, BodyProfile.empty(), List.of());
        assertThat(ChatProductRelevance.eligible(dressNeed, skirt)).isFalse();
        assertThat(ChatProductRelevance.eligible(dressNeed, dress)).isTrue();
    }
    @Test void officewearPhraseIsNotMisreadAsAReferenceToTheFifthProduct() throws Exception {
        var fixture = new ChatV4ConversationEvaluationTest();
        var model = fixture.new Oracle(new ObjectMapper().readTree("{\"group\":\"reference\"}"));
        var query = new ChatQueryService(fixture.catalog(), ids -> new HashSet<>(ids), (u,s) -> List.of());
        var answer = new LegacyChatService(model, query, new ControlledChatRenderer()).answer(null,
                new Request(UUID.randomUUID(), UUID.randomUUID(), "xem áo công sở nam", null), Session.empty(), s -> {}, () -> false);
        assertThat(answer.result().products()).isNotEmpty();
    }
    @Test void anOutfitKeepsTheExplicitlyReferencedSecondProductAndChecksTotalBudget() throws Exception {
        var fixture = new ChatV4ConversationEvaluationTest();
        var model = fixture.new Oracle(new ObjectMapper().readTree("{\"group\":\"outfit\"}"));
        var query = new ChatQueryService(fixture.catalog(), ids -> new HashSet<>(ids), (u,s) -> List.of());
        var service = new LegacyChatService(model, query, new ControlledChatRenderer());
        UUID session = UUID.randomUUID();
        var first = service.answer(null, new Request(session, UUID.randomUUID(), "tìm áo nữ đi làm", null), Session.empty(), s -> {}, () -> false);
        var anchor = first.result().products().get(1).productId();
        model.stage = 1;
        var outfit = service.answer(null, new Request(session, UUID.randomUUID(), "phối với mẫu thứ hai và quần nữ", null), first.session(), s -> {}, () -> false);
        assertThat(outfit.result().products()).hasSize(2).extracting(Variant::productId).contains(anchor);
        assertThat(outfit.result().products()).anyMatch(v -> v.categorySlug().equals("pants"));
        assertThat(outfit.result().reply()).contains("Tổng giá");
        model.stage = 2;
        var budget = service.answer(null, new Request(session, UUID.randomUUID(), "cả bộ dưới 100 nghìn", null), outfit.session(), s -> {}, () -> false);
        assertThat(budget.result().products()).isEmpty();
    }
    @Test void optionalBudgetQuestionCannotHideAlreadyVerifiedRelevantChoices() {
        var fixture = new ChatV4ConversationEvaluationTest();
        var query = new ChatQueryService(fixture.catalog(), ids -> new HashSet<>(ids), (u,s) -> List.of());
        var model = mock(LegacyChatModel.class);
        var need = new UserNeed("áo", Purpose.WORK, Audience.FEMALE, null, null, null, null, null, BodyProfile.empty(), List.of());
        when(model.next(any())).thenReturn(new ToolStep(ToolName.search_shop_variants, SearchPlan.broad(), List.of(), null),
                new ToolStep(ToolName.finish_consultation, null, List.of(), new ResponsePlan(List.of(), List.of(), Outcome.NEED_CLARIFICATION, QuestionCode.ASK_BUDGET, List.of())));
        var result = new ChatToolLoop(model, query).run(need, new Plan(ResponseType.SEARCH, need.criteria(), List.of(), QuestionCode.NONE),
                "áo nữ văn phòng", query.facets(), null, s -> {}, () -> false, System.nanoTime()+5_000_000_000L);
        assertThat(result.response().outcome()).isEqualTo(Outcome.FOUND);
        assertThat(result.products()).isNotEmpty();
    }
    @Test void extendedSessionAndReplayNeedRoundTripWithoutLosingConstraints() throws Exception {
        var json = new ObjectMapper();
        var prefs = new Preferences(Weather.COLD, "LOOSE", List.of("SLIM", "COLOR:trang"), Recipient.FATHER, false, BudgetScope.PER_ITEM);
        var need = new UserNeed("áo", Purpose.WORK, Audience.MALE, null, null, null, null, null,
                new BodyProfile(170.0, 65.0), List.of(), prefs);
        var memory = new ConversationMemory(List.of(new SavedView(need, List.of(UUID.randomUUID()), "áo cho bố")), List.of(), false);
        var state = new Session(need.criteria(), List.of(), List.of(), List.of(), need.bodyProfile(), true, List.of(), QuestionCode.NONE, "áo cho bố", need, memory);
        assertThat(json.readValue(json.writeValueAsString(state), Session.class)).isEqualTo(state);
        var turn = new RedisChatSessionStore.StoredTurn("test", "DONE", null, need.criteria(), need.bodyProfile(), need);
        assertThat(json.readValue(json.writeValueAsString(turn), RedisChatSessionStore.StoredTurn.class).userNeed()).isEqualTo(need);
    }
}

package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;
import static com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;
import java.util.List;
import java.util.UUID;
import java.math.BigDecimal;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.CancellationException;
import org.junit.jupiter.api.Test;

class ChatV3LoopTest {
    @Test void expiredTurnDeadlinePreventsAnyFurtherModelOrDatabaseToolCall() {
        var model = mock(LegacyChatModel.class);
        var query = mock(ChatQueryService.class);
        var need = new UserNeed("áo", Purpose.WORK, Audience.ALL, null, null, null, null, null, BodyProfile.empty(), List.of());
        var turn = new Plan(ResponseType.SEARCH, need.criteria(), List.of(), QuestionCode.NONE);
        assertThatThrownBy(() -> new ChatToolLoop(model, query).run(need, turn, "Tìm áo đi làm", Facets.empty(), null,
                ignored -> {}, () -> false, System.nanoTime() - 1))
                .isInstanceOf(CancellationException.class);
        verifyNoInteractions(model, query);
    }

    @Test void userCancellationPreventsAnyFurtherModelOrDatabaseToolCall() {
        var model = mock(LegacyChatModel.class);
        var query = mock(ChatQueryService.class);
        var need = new UserNeed("áo", Purpose.WORK, Audience.ALL, null, null, null, null, null, BodyProfile.empty(), List.of());
        var turn = new Plan(ResponseType.SEARCH, need.criteria(), List.of(), QuestionCode.NONE);
        assertThatThrownBy(() -> new ChatToolLoop(model, query).run(need, turn, "Tìm áo đi làm", Facets.empty(), null,
                ignored -> {}, () -> true, System.nanoTime() + 1_000_000_000L))
                .isInstanceOf(CancellationException.class);
        verifyNoInteractions(model, query);
    }

    @Test void scarceNarrowResultsReserveTheLastToolSlotForBroadeningInsteadOfInspection() {
        var model = mock(LegacyChatModel.class);
        var query = mock(ChatQueryService.class);
        var need = new UserNeed("áo", Purpose.WORK, Audience.ALL, null, null, null, null, null, BodyProfile.empty(), List.of());
        var turn = new Plan(ResponseType.SEARCH, need.criteria(), List.of(), QuestionCode.NONE);
        var male = new Variant(UUID.randomUUID(), UUID.randomUUID(), "Áo nam", "ao-nam", null, null, null, BigDecimal.TEN, null, BigDecimal.ZERO);
        var female = new Variant(UUID.randomUUID(), UUID.randomUUID(), "Áo nữ", "ao-nu", null, null, null, BigDecimal.TEN, null, BigDecimal.ZERO);
        var narrow = new SearchPlan(List.of("male-shirts"), List.of(), null);
        when(query.searchNeed(need, narrow, Facets.empty(), null)).thenReturn(new ChatQueryService.SearchResult(List.of(male), false));
        when(query.searchNeed(any(), eq(SearchPlan.broad()), eq(Facets.empty()), isNull())).thenReturn(new ChatQueryService.SearchResult(List.of(female), true));
        when(query.facets()).thenReturn(Facets.empty());
        when(query.verifyNeed(eq(need), anyList())).thenAnswer(invocation -> {
            List<UUID> ids = invocation.getArgument(1);
            return List.of(male, female).stream().filter(v -> ids.contains(v.variantId())).toList();
        });
        var calls = new AtomicInteger();
        when(model.next(any())).thenAnswer(invocation -> switch (calls.getAndIncrement()) {
            case 0 -> new ToolStep(ToolName.search_shop_variants, narrow, List.of(), null);
            case 1 -> new ToolStep(ToolName.get_candidate_details, null, List.of(male.productId()), null);
            case 2 -> new ToolStep(ToolName.inspect_catalog_facets, null, List.of(), null);
            default -> {
                Consultation context = invocation.getArgument(0);
                var choices = context.candidates().stream().map(v -> new Choice(v.variantId(), List.of(),
                        List.of(new MatchedFact(FactField.PRICE, v.price().toPlainString())))).toList();
                yield new ToolStep(ToolName.finish_consultation, null, List.of(),
                        new ResponsePlan(choices, List.of(), Outcome.FOUND, QuestionCode.NONE, List.of()));
            }
        });
        var statuses = new java.util.ArrayList<String>();
        var answer = new ChatToolLoop(model, query).run(need, turn, "Tìm áo đi làm cho tất cả", Facets.empty(), null,
                statuses::add, () -> false, System.nanoTime() + 5_000_000_000L);
        assertThat(answer.products()).extracting(Variant::productId).containsExactlyInAnyOrder(male.productId(), female.productId());
        verify(query).searchNeed(argThat(n -> n.excludedProductIds().contains(male.productId())), eq(SearchPlan.broad()), eq(Facets.empty()), isNull());
        verify(model, times(4)).next(any());
        assertThat(statuses).noneMatch(s -> s.contains("/3") || s.contains("bước"));
    }

    @Test void exhaustingAnExplicitProductScopeCannotClaimThatTheWholeCatalogIsExhausted() {
        var model = mock(LegacyChatModel.class);
        var query = mock(ChatQueryService.class);
        var need = new UserNeed("áo", Purpose.WORK, Audience.ALL, null, null, null, null, null, BodyProfile.empty(), List.of());
        var turn = new Plan(ResponseType.SEARCH, need.criteria(), List.of(), QuestionCode.NONE,
                TurnIntent.EXPAND_MORE, List.of(), BodyProfile.empty());
        var scope = List.of(UUID.randomUUID());
        when(query.searchNeed(need, SearchPlan.broad(), Facets.empty(), scope)).thenReturn(new ChatQueryService.SearchResult(List.of(), true));
        when(query.verifyNeed(need, List.of())).thenReturn(List.of());
        when(model.next(any())).thenReturn(new ToolStep(ToolName.search_shop_variants, SearchPlan.broad(), List.of(), null),
                new ToolStep(ToolName.finish_consultation, null, List.of(),
                        new ResponsePlan(List.of(), List.of(), Outcome.EXHAUSTED, QuestionCode.NONE, List.of())));
        var answer = new ChatToolLoop(model, query).run(need, turn, "Xem thêm mẫu khác", Facets.empty(), scope,
                ignored -> {}, () -> false, System.nanoTime() + 5_000_000_000L);
        assertThat(answer.response().outcome()).isEqualTo(Outcome.NO_EXACT_MATCH);
    }
    @Test void aVerifiedShopProductSurvivesInvalidEvidenceWithoutRenderingTheClaim() {
        var model = mock(LegacyChatModel.class);
        var query = mock(ChatQueryService.class);
        var need = new UserNeed("áo", Purpose.WORK, Audience.MALE, null, null, null, null, null, BodyProfile.empty(), List.of());
        var product = new Variant(UUID.randomUUID(), UUID.randomUUID(), "Áo sơ mi", "shirt", null, null, null,
                BigDecimal.TEN, null, BigDecimal.ZERO);
        when(query.searchNeed(need, SearchPlan.broad(), Facets.empty(), null))
                .thenReturn(new ChatQueryService.SearchResult(List.of(product), true));
        when(query.verifyNeed(need, List.of(product.variantId()))).thenReturn(List.of(product));
        var untrusted = new Choice(product.variantId(), List.of(ReasonCode.WITHIN_BUDGET),
                List.of(new MatchedFact(FactField.MATERIAL, "chống nhăn và co giãn")));
        when(model.next(any())).thenReturn(new ToolStep(ToolName.search_shop_variants, SearchPlan.broad(), List.of(), null),
                new ToolStep(ToolName.finish_consultation, null, List.of(),
                        new ResponsePlan(List.of(untrusted), List.of(), Outcome.FOUND, QuestionCode.NONE, List.of())));
        var answer = new ChatToolLoop(model, query).run(need,
                new Plan(ResponseType.SEARCH, need.criteria(), List.of(), QuestionCode.NONE), "Tìm áo nam đi làm",
                Facets.empty(), null, ignored -> {}, () -> false, System.nanoTime() + 5_000_000_000L);
        assertThat(answer.products()).containsExactly(product);
        assertThat(answer.response().selectedChoices().getFirst().matchedFacts())
                .containsExactly(new MatchedFact(FactField.PRICE, "10"));
        assertThat(answer.response().selectedChoices().getFirst().reasonCodes()).doesNotContain(ReasonCode.WITHIN_BUDGET);
    }
}

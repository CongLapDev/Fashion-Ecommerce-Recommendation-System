package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;
import com.conglapdev.fashionecommerce.shared.read.*;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;

class ChatServiceTest {
    private final LegacyChatModel model = mock(LegacyChatModel.class);
    private final ChatQueryService query = mock(ChatQueryService.class);
    private final LegacyChatService service = new LegacyChatService(model, query, new ControlledChatRenderer());
    private final Request request = new Request(UUID.randomUUID(), UUID.randomUUID(), "áo trắng size L dưới 500k", null);
    private final Criteria criteria = new Criteria("ao", "L", "Trắng", null, null, new BigDecimal("500000"));
    private final Variant candidate = new Variant(UUID.randomUUID(), UUID.randomUUID(), "Áo cửa hàng", "ao-cua-hang",
            null, "L", "Trắng", new BigDecimal("450000"), null, BigDecimal.ZERO);

    private Session ready() { return new Session(Criteria.empty(), List.of(), List.of(), List.of(), BodyProfile.empty(), true, List.of(), QuestionCode.NONE, ""); }
    private Plan plan(ResponseType type) { return new Plan(type, criteria, List.of(), QuestionCode.NONE); }
    private Selection selection(List<UUID> ids) { return new Selection(ResponseType.SEARCH, ids, List.of(), List.of(), QuestionCode.NONE); }
    @BeforeEach void typedLegacyMockAdapter() {
        when(model.next(any())).thenAnswer(invocation -> {
            Consultation context = invocation.getArgument(0);
            if (!context.toolResults().isEmpty() && context.candidates().isEmpty() && !context.mustBroaden())
                return new ToolStep(ToolName.finish_consultation, null, List.of(),
                        new ResponsePlan(List.of(), List.of(), Outcome.NO_EXACT_MATCH, QuestionCode.NONE, List.of()));
            return invocation.callRealMethod();
        });
        when(query.searchNeed(any(), any(), any(), any())).thenAnswer(invocation -> {
            UserNeed need = invocation.getArgument(0);
            var found = query.search(need.criteria(), false, null, request.sessionId(), invocation.getArgument(3));
            return new ChatQueryService.SearchResult(found.variants(), true);
        });
        when(query.verifyNeed(any(), anyList())).thenAnswer(invocation ->
                query.verify(((UserNeed) invocation.getArgument(0)).criteria(), invocation.getArgument(1)));
    }
    private void prepare() {
        when(model.plan(any(), anyString(), any())).thenReturn(plan(ResponseType.SEARCH));
        when(query.search(any(), anyBoolean(), any(), any(), any())).thenReturn(new ChatQueryService.Candidates(List.of(candidate), false));
        when(model.select(any(), anyString(), anyList())).thenReturn(selection(List.of(candidate.variantId())));
    }

    @Test void rejectsModelIdsOutsideCandidateSet() {
        prepare();
        when(model.select(any(), anyString(), anyList())).thenReturn(selection(List.of(UUID.randomUUID())));
        assertThatThrownBy(() -> service.answer(null, request, ready(), s -> {}, () -> false)).isInstanceOf(IllegalStateException.class);
        verify(query, never()).verify(any(), anyList());
    }
    @Test void rechecksStockAfterModelAndNeverRendersStaleCards() {
        prepare();
        when(query.verify(criteria, List.of(candidate.variantId()))).thenReturn(List.of());
        when(query.search(eq(criteria), eq(false), any(), any(), eq(List.of(candidate.productId()))))
                .thenReturn(new ChatQueryService.Candidates(List.of(), true, candidate));
        var answer = service.answer(null, request, ready(), s -> {}, () -> false);
        assertThat(answer.result().products()).isEmpty();
        assertThat(answer.result().outcome()).isEqualTo(Outcome.NO_EXACT_MATCH);
        verify(query).verifyNeed(any(), eq(List.of(candidate.variantId())));
    }
    @Test void dbErrorsAreNotConvertedToNoMatch() {
        prepare();
        when(query.search(any(), anyBoolean(), any(), any(), any())).thenThrow(new IllegalStateException("db offline"));
        assertThatThrownBy(() -> service.answer(null, request, ready(), s -> {}, () -> false)).hasMessage("db offline");
    }
    @Test void unsupportedRequestDoesNotInvokeCatalogOrSelection() {
        when(model.plan(any(), anyString(), any())).thenReturn(plan(ResponseType.UNSUPPORTED));
        var answer = service.answer(null, new Request(request.sessionId(), request.turnId(), "laptop Dell gửi link Shopee", null),
                ready(), s -> {}, () -> false);
        assertThat(answer.result().products()).isEmpty();
        assertThat(answer.result().reply()).doesNotContain("Dell", "Shopee");
        verify(query, never()).search(any(), anyBoolean(), any(), any(), any());
        verify(model, never()).select(any(), anyString(), anyList());
    }
    @Test void absentBrandGetsNoSilentSubstitution() {
        var gucci = new Criteria("tui", null, null, "Gucci", null, null);
        when(model.plan(any(), anyString(), any())).thenReturn(new Plan(ResponseType.SEARCH, gucci, List.of(), QuestionCode.NONE));
        when(query.search(any(), anyBoolean(), any(), any(), any())).thenReturn(new ChatQueryService.Candidates(List.of(), false));
        var answer = service.answer(null, new Request(request.sessionId(), request.turnId(), "Tìm túi Gucci", null), ready(), s -> {}, () -> false);
        assertThat(answer.result().products()).isEmpty();
        assertThat(answer.result().reply()).contains("chưa tìm thấy");
        verify(model, never()).select(any(), anyString(), anyList());
    }
    @Test void followUpPreservesEarlierHardConstraints() {
        when(model.plan(any(), anyString(), any())).thenReturn(new Plan(ResponseType.SEARCH,
                new Criteria(null, null, "Đen", null, null, null), List.of(), QuestionCode.NONE));
        when(query.search(any(), anyBoolean(), any(), any(), any())).thenReturn(new ChatQueryService.Candidates(List.of(), false));
        var previous = new Session(criteria, List.of(), List.of(), List.of());
        var answer = service.answer(null, request, previous, s -> {}, () -> false);
        assertThat(answer.criteria().size()).isEqualTo("L");
        assertThat(answer.criteria().maxPrice()).isEqualByComparingTo("499999.99");
        assertThat(answer.criteria().color()).isEqualTo("Đen");
    }
    @Test void cancelledTurnDoesNotCallModel() {
        assertThatThrownBy(() -> service.answer(null, request, ready(), s -> {}, () -> true))
                .isInstanceOf(java.util.concurrent.CancellationException.class);
        verifyNoInteractions(model);
    }
    @Test void rejectsForgedAction() {
        assertThatThrownBy(() -> service.answer(null,
                new Request(request.sessionId(), request.turnId(), "drop brand", "ASK_SIZE"), ready(), s -> {}, () -> false))
                .isInstanceOf(com.conglapdev.fashionecommerce.shared.exception.AppException.class);
        verifyNoInteractions(model, query);
    }
    @Test void generalKnowledgeOnlyUsesCuratedTemplates() {
        when(model.plan(any(), anyString(), any())).thenReturn(new Plan(ResponseType.ADVICE, Criteria.empty(), List.of(AdviceCode.SIZE_GUIDE), QuestionCode.NONE));
        assertThat(service.answer(null, request, ready(), s -> {}, () -> false).result().reply()).contains("bảng số đo");
        verify(query, never()).search(any(), anyBoolean(), any(), any(), any());
    }
    @Test void concreteQueriesBypassRecommendationAndDiscoveryFallsBackWhenFilteredEmpty() {
        ChatCatalogReader catalog = mock(ChatCatalogReader.class);
        ChatInventoryReader inventory = mock(ChatInventoryReader.class);
        ChatRecommendationReader recommendation = mock(ChatRecommendationReader.class);
        var queries = new ChatQueryService(catalog, inventory, recommendation);
        when(catalog.search(any(), any(), any(), anyInt(), anyInt())).thenReturn(List.of(candidate));
        when(catalog.search(any(), any(), any(), anyInt())).thenCallRealMethod();
        when(inventory.availableVariants(any())).thenReturn(Set.of(candidate.variantId()));
        assertThat(queries.search(criteria, false, null, request.sessionId(), null).variants()).extracting(Variant::variantId).containsExactly(candidate.variantId());
        verifyNoInteractions(recommendation);
        when(recommendation.discover(null, request.sessionId())).thenReturn(List.of());
        when(catalog.search(Criteria.empty(), null, List.of(), 200, 0)).thenReturn(List.of());
        assertThat(queries.search(Criteria.empty(), true, null, request.sessionId(), null).variants()).extracting(Variant::variantId).containsExactly(candidate.variantId());
    }
    @Test void scansPastSoldOutFirstPage() {
        var catalog = mock(ChatCatalogReader.class);
        var inventory = mock(ChatInventoryReader.class);
        var queries = new ChatQueryService(catalog, inventory, mock(ChatRecommendationReader.class));
        var firstPage = java.util.stream.IntStream.range(0, 200).mapToObj(i -> new Variant(UUID.randomUUID(), UUID.randomUUID(),
                "Sold out", "sold-out", null, "L", "Trắng", BigDecimal.ONE, null, BigDecimal.ZERO)).toList();
        when(catalog.search(criteria, null, null, 200, 0)).thenReturn(firstPage);
        when(catalog.search(criteria, null, null, 200, 200)).thenReturn(List.of(candidate));
        when(inventory.availableVariants(any())).thenAnswer(i -> ((List<?>) i.getArgument(0)).contains(candidate.variantId())
                ? Set.of(candidate.variantId()) : Set.of());
        assertThat(queries.search(criteria, false, null, request.sessionId(), null).variants()).extracting(Variant::variantId).containsExactly(candidate.variantId());
    }
    @Test void explicitResetActionClearsCriteriaWithoutCallingModel() {
        var session = new Session(criteria, List.of(), List.of(candidate), List.of(new Action("ASK_NEED", "Nhập lại nhu cầu")));
        var answer = service.answer(null, new Request(request.sessionId(), request.turnId(), "Nhập lại nhu cầu", "ASK_NEED"),
                session, s -> {}, () -> false);
        assertThat(answer.criteria()).isEqualTo(Criteria.empty());
        verifyNoInteractions(model);
    }
    @Test void referencedDiscoveryCannotReplaceTheReferencedProductWithRecommendations() {
        var catalog = mock(ChatCatalogReader.class);
        var inventory = mock(ChatInventoryReader.class);
        var recommendation = mock(ChatRecommendationReader.class);
        var queries = new ChatQueryService(catalog, inventory, recommendation);
        var scope = List.of(candidate.productId());
        when(catalog.search(Criteria.empty(), null, scope, 200, 0)).thenReturn(List.of(candidate));
        when(inventory.availableVariants(any())).thenReturn(Set.of(candidate.variantId()));
        assertThat(queries.search(Criteria.empty(), true, null, request.sessionId(), scope).variants()).extracting(Variant::variantId).containsExactly(candidate.variantId());
        verifyNoInteractions(recommendation);
    }
}

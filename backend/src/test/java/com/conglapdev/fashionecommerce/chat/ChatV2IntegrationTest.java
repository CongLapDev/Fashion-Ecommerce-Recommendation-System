package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;
import com.conglapdev.fashionecommerce.catalog.entity.*;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;
import com.conglapdev.fashionecommerce.shared.read.ChatRecommendationReader;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ChatV2IntegrationTest extends ChatCatalogIntegrationTest {
    private final LegacyChatModel model = mock(LegacyChatModel.class);
    private LegacyChatService service;
    private Category shirts, tanks, underwear;
    private Brand localBrand;
    private Product shirt, unisex, women, tank, briefs;
    private final UUID sessionId = UUID.randomUUID();

    @BeforeEach void catalogV2() {
        when(model.next(any())).thenAnswer(invocation -> {
            Consultation context = invocation.getArgument(0);
            if (!context.toolResults().isEmpty() && context.candidates().isEmpty() && !context.mustBroaden())
                return new ToolStep(ToolName.finish_consultation, null, List.of(),
                        new ResponsePlan(List.of(), List.of(), Outcome.NO_EXACT_MATCH, QuestionCode.NONE, List.of()));
            return invocation.callRealMethod();
        });
        shirts = em.persist(new Category("Áo sơ mi", "v2-shirts-" + UUID.randomUUID()));
        tanks = em.persist(new Category("Áo ba lỗ", "v2-tanks-" + UUID.randomUUID()));
        underwear = em.persist(new Category("Quần lót", "v2-underwear-" + UUID.randomUUID()));
        localBrand = em.persist(new Brand("V2 Shop", "v2-brand-" + UUID.randomUUID()));
        shirt = product(shirts, "Áo sơ mi nam công sở", Product.Gender.MALE, "Office");
        unisex = product(shirts, "Áo sơ mi Unisex", Product.Gender.UNISEX, "Office");
        women = product(shirts, "Áo sơ mi nữ", Product.Gender.FEMALE, "Office");
        tank = product(tanks, "Áo ba lỗ công sở", Product.Gender.MALE, "Office");
        briefs = product(underwear, "Quần lót nam", Product.Gender.MALE, "Casual");
        for (var p : List.of(shirt, unisex, women, tank, briefs)) stockVariant(p, "M", "Trắng", 300000, 3, 0);
        stockVariant(shirt, "L", "Trắng", 320000, 3, 0);
        stockVariant(shirt, "XL", "Trắng", 350000, 3, 0);
        stockVariant(shirt, "S", "Trắng", 290000, 1, 1);
        stockVariant(shirt, "XXL", "Trắng", 600000, 3, 0);
        em.flush();
        service = new LegacyChatService(model, new ChatQueryService(catalog, inventory, mock(ChatRecommendationReader.class)), new ControlledChatRenderer());
        when(model.select(any(), anyString(), anyList())).thenAnswer(invocation -> {
            List<Variant> candidates = invocation.getArgument(2);
            Plan plan = invocation.getArgument(0);
            return new Selection(plan.responseType(), candidates.stream().limit(5).map(Variant::variantId).toList(), List.of(), List.of(), QuestionCode.NONE);
        });
    }
    private Product product(Category category, String name, Product.Gender gender, String style) {
        var p = new Product(category, localBrand, name, "fixture-" + UUID.randomUUID(), BigDecimal.valueOf(100000));
        p.update(category, localBrand, name, p.getSlug(), null, Product.Status.ACTIVE, gender, style, "Cotton", BigDecimal.valueOf(100000), Set.of());
        return em.persist(p);
    }
    private void stockVariant(Product p, String size, String color, int price, int quantity, int reserved) {
        var v = new ProductVariant(p, UUID.randomUUID().toString(), BigDecimal.valueOf(price));
        v.update(v.getSku(), size, color, null, BigDecimal.valueOf(price), null, null, true);
        em.persist(v); em.flush();
        jdbc.update("INSERT INTO inventory(id,variant_id,quantity,reserved_quantity,reorder_threshold,updated_at,version) VALUES (?,?,?,?,5,CURRENT_TIMESTAMP,0)",
                UUID.randomUUID(), v.getId(), quantity, reserved);
    }
    private Criteria filters(String query, List<String> categories, Purpose purpose) {
        return new Criteria(query, null, null, null, null, null, null, categories, List.of(), List.of(), purpose);
    }
    private Plan proposal(Criteria criteria, TurnIntent intent) {
        return new Plan(ResponseType.SEARCH, criteria, List.of(), QuestionCode.NONE, intent, List.of(), BodyProfile.empty());
    }
    private LegacyChatService.Answer ask(String text, Session session) {
        return service.answer(null, new Request(sessionId, UUID.randomUUID(), text, null), session, ignored -> {}, () -> false);
    }

    @Test void asksGenderBeforeProductsThenRetainsWorkwearPurposeForMaleAnswer() {
        when(model.plan(any(), anyString(), any())).thenReturn(proposal(filters("áo đi làm", List.of(shirts.getSlug(), tanks.getSlug()), Purpose.WORK), TurnIntent.NEW_SEARCH));
        var first = ask("Tôi muốn tìm áo đi làm", Session.empty());
        assertThat(first.result().products()).isEmpty();
        assertThat(first.result().reply()).contains("nam, nữ hay xem tất cả");
        assertThat(first.result().suggestedActions()).extracting(Action::label).containsExactly("Nam", "Nữ", "Tất cả");
        verify(model, never()).select(any(), anyString(), anyList());
        var second = service.answer(null, new Request(sessionId, UUID.randomUUID(), "Nam", "GENDER_MALE"), first.session(), ignored -> {}, () -> false);
        assertThat(second.result().products()).extracting(Variant::productId).containsExactlyInAnyOrder(shirt.getId(), unisex.getId());
        assertThat(second.result().products()).noneMatch(v -> v.productId().equals(tank.getId()) || v.productId().equals(women.getId()));
        assertThat(second.result().reply()).contains("đi làm", "nam");
        verify(model).select(any(), contains("Tôi muốn tìm áo đi làm"), anyList());
    }
    @Test void wordAoNeverMatchesOnlyDaoAndTagsAreSearchableAsWords() {
        var dresses = em.persist(new Category("Váy", "v2-dress-" + UUID.randomUUID()));
        var dress = product(dresses, "Váy đi dạo", Product.Gender.FEMALE, "Casual");
        stockVariant(dress, "M", "Trắng", 200000, 2, 0);
        assertThat(catalog.search(new Criteria("áo", null, null, null, null, null), null, List.of(dress.getId()), 12)).isEmpty();
        var tag = em.persist(new Tag("Thoáng mát", "v2-tag-" + UUID.randomUUID()));
        em.flush(); jdbc.update("INSERT INTO product_tags(product_id,tag_id) VALUES (?,?)", shirt.getId(), tag.getId());
        assertThat(catalog.search(new Criteria("thoang", null, null, null, null, null), null, List.of(shirt.getId()), 12)).isNotEmpty();
        assertThat(catalog.search(new Criteria("ang", null, null, null, null, null), null, List.of(shirt.getId()), 12)).isEmpty();
        assertThat(catalog.search(new Criteria("ao|dao", null, null, null, null, null), null, List.of(dress.getId()), 12)).isEmpty();
    }
    @Test void moreExcludesEarlierProductsAndReportsExhaustionWithoutRepeating() {
        when(model.plan(any(), anyString(), any())).thenReturn(proposal(filters("áo sơ mi", List.of(shirts.getSlug()), null), TurnIntent.NEW_SEARCH));
        doAnswer(i -> new Selection(ResponseType.SEARCH,
                List.of(((List<Variant>) i.getArgument(2)).getFirst().variantId()), List.of(), List.of(), QuestionCode.NONE))
                .when(model).select(any(), anyString(), anyList());
        var first = ask("Tìm áo sơ mi nam", Session.empty());
        when(model.plan(any(), anyString(), any())).thenReturn(proposal(Criteria.empty(), TurnIntent.EXPAND_MORE));
        var second = ask("Tìm nhiều mẫu hơn", first.session());
        assertThat(second.result().products()).hasSize(1);
        assertThat(second.result().products().getFirst().productId()).isNotEqualTo(first.result().products().getFirst().productId());
        var finalPage = ask("Xem mẫu khác", second.session());
        assertThat(finalPage.result().products()).isEmpty();
        assertThat(finalPage.result().outcome()).isEqualTo(Outcome.EXHAUSTED);
        assertThat(finalPage.result().reply()).contains("chưa còn mẫu khác").doesNotContain("đã kiểm tra hết");
        verify(model, times(2)).select(any(), anyString(), anyList());
    }
    @Test void recordsBodyWithoutInferringSizeAndListsOnlyActuallyAvailableBudgetSizes() {
        var c = new Criteria("áo sơ mi", "XL", null, null, null, BigDecimal.valueOf(500000), null,
                List.of(shirts.getSlug()), List.of(), List.of(), null);
        when(model.plan(any(), anyString(), any())).thenReturn(new Plan(ResponseType.SEARCH, c, List.of(), QuestionCode.NONE,
                TurnIntent.NEW_SEARCH, List.of(), new BodyProfile(175.0, 70.0)));
        var answer = ask("Tìm áo cho nam 1m75, 70kg dưới 500k", Session.empty());
        assertThat(answer.criteria().size()).isNull();
        assertThat(answer.session().bodyProfile()).isEqualTo(new BodyProfile(175.0, 70.0));
        assertThat(answer.result().reply()).doesNotContain("chiều cao/cân nặng", "chưa xác nhận size vừa người");
        var card = answer.result().products().stream().filter(v -> v.productId().equals(shirt.getId())).findFirst().orElseThrow();
        assertThat(card.size()).isNull();
        assertThat(card.availableSizes()).containsExactly("M", "L", "XL").doesNotContain("S", "XXL");
        assertThat(card.price()).isEqualByComparingTo("300000");
    }
    @Test void newUnderwearSearchResetsOldProductFiltersButKeepsKnownGenderAndBody() {
        var old = new Criteria("áo", "XL", "Xanh", "V2 Shop", null, BigDecimal.valueOf(500000), Gender.MALE,
                List.of(shirts.getSlug()), List.of("Office"), List.of(shirt.getId()), Purpose.WORK);
        var session = new Session(old, List.of(), List.of(), List.of(), new BodyProfile(175.0, 70.0), true,
                List.of(shirt.getId()), QuestionCode.NONE, "áo đi làm");
        when(model.plan(any(), anyString(), any())).thenReturn(proposal(filters("quần lót", List.of(underwear.getSlug()), null), TurnIntent.REFINE));
        var answer = ask("Tìm quần lót", session);
        assertThat(answer.criteria().color()).isNull(); assertThat(answer.criteria().size()).isNull();
        assertThat(answer.criteria().brand()).isNull(); assertThat(answer.criteria().maxPrice()).isNull();
        assertThat(answer.criteria().styles()).isEmpty(); assertThat(answer.criteria().purpose()).isNull();
        assertThat(answer.criteria().excludedProductIds()).isEmpty();
        assertThat(answer.criteria().gender()).isEqualTo(Gender.MALE);
        assertThat(answer.session().bodyProfile()).isEqualTo(session.bodyProfile());
        assertThat(answer.result().products()).extracting(Variant::productId).containsExactly(briefs.getId());
    }
    @Test void clearColorPreservesCategoryGenderAndBudgetAndSelectorMayRejectEveryCandidate() {
        var old = new Criteria("áo sơ mi", null, "Xanh", null, null, BigDecimal.valueOf(500000), Gender.MALE,
                List.of(shirts.getSlug()), List.of(), List.of(), null);
        var session = new Session(old, List.of(), List.of(), List.of());
        when(model.plan(any(), anyString(), any())).thenReturn(new Plan(ResponseType.SEARCH, Criteria.empty(), List.of(), QuestionCode.NONE,
                TurnIntent.CLEAR_FILTER, List.of(ClearField.COLOR), BodyProfile.empty()));
        doReturn(new Selection(ResponseType.SEARCH, List.of(), List.of(), List.of(), QuestionCode.NONE)).when(model).select(any(), anyString(), anyList());
        var answer = ask("Không giới hạn màu nữa", session);
        assertThat(answer.criteria().color()).isNull();
        assertThat(answer.criteria().categorySlugs()).isEmpty();
        assertThat(ChatConversationState.fold(answer.session().userNeed().productType())).isEqualTo("ao so mi");
        assertThat(answer.criteria().maxPrice()).isEqualByComparingTo("500000");
        assertThat(answer.result().products()).isEmpty();
        assertThat(answer.result().reply()).contains("chưa tìm thấy");
    }
    @Test void genderAllActionIsConfirmedWithoutFilteringToUnisexOnly() {
        // The inherited base fixture also has a valid shirt. An explicit brand isolates this gender assertion.
        var c = new Criteria("áo sơ mi", null, null, localBrand.getName(), null, null, null,
                List.of(shirts.getSlug()), List.of(), List.of(), null);
        when(model.plan(any(), anyString(), any())).thenReturn(proposal(c, TurnIntent.NEW_SEARCH));
        var first = ask("Tìm áo sơ mi V2 Shop", Session.empty());
        var all = service.answer(null, new Request(sessionId, UUID.randomUUID(), "Tất cả", "GENDER_ALL"), first.session(), ignored -> {}, () -> false);
        assertThat(all.session().genderConfirmed()).isTrue(); assertThat(all.criteria().gender()).isNull();
        assertThat(all.result().products()).extracting(Variant::productId).containsExactlyInAnyOrder(shirt.getId(), women.getId(), unisex.getId());
    }
}

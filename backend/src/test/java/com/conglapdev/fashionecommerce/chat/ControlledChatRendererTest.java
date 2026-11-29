package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;
import static com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;
import java.util.*;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ControlledChatRendererTest {
    @Test void categoryEvidenceIsSummarizedWithoutRepeatingLongProductNames() {
        var products = List.of(product("Tên áo rất dài thứ nhất"), product("Tên áo rất dài thứ hai"));
        var choices = products.stream().map(v -> new Choice(v.variantId(), List.of(),
                List.of(new MatchedFact(FactField.CATEGORY, v.categoryName())))).toList();
        var response = new ResponsePlan(choices, List.of(), Outcome.FOUND, QuestionCode.NONE, List.of());
        var answer = new ChatToolLoop.Answer(response, products, List.of("shirts"));
        var result = new ControlledChatRenderer().renderResponse(UUID.randomUUID(), UUID.randomUUID(),
                new Plan(ResponseType.SEARCH, Criteria.empty(), List.of(), QuestionCode.NONE),
                new Facets(List.of(new CategoryOption("shirts", "Áo sơ mi nam", null)), List.of()), answer);
        assertThat(result.reply()).contains("hai mẫu").doesNotContain(products.get(0).name(), products.get(1).name(), "danh mục", "bộ lọc");
        assertThat(result.products()).hasSize(2);
    }
    private Variant product(String name) {
        return new Variant(UUID.randomUUID(), UUID.randomUUID(), name, "shirt", null, null, null, BigDecimal.TEN,
                null, BigDecimal.ZERO, "shirts", "Áo sơ mi nam", null, Gender.MALE, List.of("M", "L"));
    }
    @Test void emptySearchShowsBudgetAndNeverDumpsUnrelatedCatalogOrBodyProfile() {
        var criteria = new Criteria("áo", null, null, null, new BigDecimal("1000000"), null, Gender.MALE,
                List.of(), List.of(), List.of(), Purpose.WORK);
        var plan = new Plan(ResponseType.SEARCH, criteria, List.of(), QuestionCode.NONE, TurnIntent.REFINE,
                List.of(), new BodyProfile(null, 70.0));
        var facets = new Facets(List.of(new CategoryOption("skirts", "Chân váy", null),
                new CategoryOption("shoes", "Giày thể thao nam", null)), List.of());
        var response = new ResponsePlan(List.of(), List.of(), Outcome.NO_EXACT_MATCH, QuestionCode.NONE, List.of());
        var result = new ControlledChatRenderer().renderResponse(UUID.randomUUID(), UUID.randomUUID(), plan, facets,
                new ChatToolLoop.Answer(response, List.of(), List.of("skirts", "shoes")));
        assertThat(result.reply()).contains("áo nam", "1.000.000")
                .doesNotContain("Chân váy", "Giày", "cân nặng", "bảng số đo");
        var ask = new ControlledChatRenderer().render(UUID.randomUUID(), UUID.randomUUID(),
                new Plan(ResponseType.ASK, criteria, List.of(), QuestionCode.ASK_BUDGET, TurnIntent.REFINE, List.of(), new BodyProfile(null, 70.0)),
                List.of(), false);
        assertThat(ask.reply()).isEqualTo("Ngân sách bạn muốn dành cho một sản phẩm là bao nhiêu?");
    }
}

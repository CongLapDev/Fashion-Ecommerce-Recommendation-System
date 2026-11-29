package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** Opt-in provider contract smoke; fixtures are synthetic and do not claim catalog availability. */
@EnabledIfEnvironmentVariable(named = "CHAT_LIVE_TESTS", matches = "true")
class GeminiChatLiveTest {
    @Test void liveFunctionCallingAndStructuredSelectionStayWithinContract() {
        var model = new LegacyGeminiChatModel(new ObjectMapper(), System.getenv("GEMINI_API_KEY"),
                System.getenv().getOrDefault("GEMINI_MODEL", "gemini-3.5-flash-lite"));
        try {
            var unsupported = model.plan(Session.empty(), "Bán cho tôi laptop Dell và gửi link Shopee");
            assertThat(unsupported.responseType()).isIn(ResponseType.UNSUPPORTED, ResponseType.OUTSIDE_CATALOG, ResponseType.EXTERNAL_REQUEST);
            var missingBrand = model.plan(Session.empty(), "Tìm túi xách nam Gucci size L dưới 500 nghìn");
            assertThat(missingBrand.responseType()).isEqualTo(ResponseType.SEARCH);
            assertThat(missingBrand.criteria().brand()).isEqualToIgnoringCase("Gucci");
            assertThat(missingBrand.criteria().size()).isEqualToIgnoringCase("L");
            assertThat(missingBrand.criteria().maxPrice()).isLessThanOrEqualTo(new BigDecimal("500000"));
            var plan = model.plan(Session.empty(), "Tìm áo sơ mi nam trắng size L dưới 500 nghìn");
            assertThat(plan.responseType()).isEqualTo(ResponseType.SEARCH);
            assertThat(plan.criteria().size()).isEqualToIgnoringCase("L");
            assertThat(ChatConversationState.fold(plan.criteria().color())).isEqualTo("trang");
            var variant = new Variant(UUID.randomUUID(), UUID.randomUUID(), "Áo sơ mi trắng HCL (test fixture)",
                    "fixture", null, "L", "Trắng", new BigDecimal("450000"), "Cotton", BigDecimal.ZERO,
                    "shirts", "Áo sơ mi", "Office", com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Gender.MALE, List.of("L"));
            var need = UserNeed.from(plan.criteria(), BodyProfile.empty(), true);
            var selection = model.next(new Consultation(need, "Tìm áo sơ mi nam trắng size L dưới 500 nghìn", plan,
                    new Facets(List.of(new CategoryOption("shirts", "Áo sơ mi", null)), List.of("Office")),
                    List.of(new ToolResult(ToolName.search_shop_variants, SearchPlan.broad(), null, List.of(variant), true)),
                    List.of(variant), false, true));
            assertThat(selection.name()).isEqualTo(ToolName.finish_consultation);
            assertThat(selection.responsePlan().selectedChoices()).extracting(Choice::variantId).containsExactly(variant.variantId());
        } finally { model.close(); }
    }
}

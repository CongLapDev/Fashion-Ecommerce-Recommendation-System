package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;
import com.conglapdev.fashionecommerce.catalog.service.ChatCatalogAdapter;
import com.conglapdev.fashionecommerce.inventory.service.ChatInventoryAdapter;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.math.BigDecimal;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;

/** Explicit opt-in: SELECT-only adapters against local catalog, no app startup/migrations/jobs or Redis writes. */
@EnabledIfEnvironmentVariable(named = "CHAT_REAL_CATALOG_TESTS", matches = "true")
class ChatRealCatalogLiveTest {
    @Test void aboveMillionDoesNotKeepAnOldFiveHundredThousandCeiling() {
        var env = System.getenv();
        var url = "jdbc:postgresql://" + env.getOrDefault("DB_HOST", "localhost") + ":" + env.getOrDefault("DB_PORT", "5432")
                + "/" + env.getOrDefault("DB_NAME", "fashion_ecommerce_db") + "?options=-c%20default_transaction_read_only%3Don";
        var source = new DriverManagerDataSource(url, env.getOrDefault("DB_USERNAME", "fashion_user"), env.getOrDefault("DB_PASSWORD", "changeme"));
        var jdbc = new NamedParameterJdbcTemplate(source);
        var query = new ChatQueryService(new ChatCatalogAdapter(jdbc), new ChatInventoryAdapter(jdbc), (user, session) -> List.of());
        var model = new LegacyGeminiChatModel(new ObjectMapper(), env.get("GEMINI_API_KEY"), env.getOrDefault("GEMINI_MODEL", "gemini-3.5-flash-lite"));
        try {
            var old = new Criteria("áo", null, null, null, null, new BigDecimal("500000"), Gender.MALE, List.of(), List.of(), List.of(), Purpose.WORK);
            var session = new Session(old, List.of(), List.of(), List.of(), new BodyProfile(null, 70.0), true,
                    List.of(), QuestionCode.ASK_BUDGET, "tìm áo nam đi làm");
            var statuses = new ArrayList<String>();
            var answer = new LegacyChatService(model, query, new ControlledChatRenderer()).answer(null,
                    new Request(UUID.randomUUID(), UUID.randomUUID(), "trên 1  triệu", null), session, statuses::add, () -> false);
            assertThat(answer.session().userNeed().minPrice()).isEqualByComparingTo("1000000.01");
            assertThat(answer.session().userNeed().maxPrice()).isNull();
            assertThat(answer.session().userNeed().purpose()).isEqualTo(Purpose.WORK);
            assertThat(answer.result().products()).allSatisfy(v -> assertThat(v.price()).isGreaterThan(new BigDecimal("1000000")));
            assertThat(answer.result().reply()).doesNotContain("Chân váy", "Giày", "Phụ kiện");
            assertThat(statuses).noneMatch(s -> s.contains("/3"));
        } finally { model.close(); }
    }
    @Test void exactReportedConversationWorksWithRealCatalogAndProvider() {
        var env = System.getenv();
        var url = "jdbc:postgresql://" + env.getOrDefault("DB_HOST", "localhost") + ":" + env.getOrDefault("DB_PORT", "5432")
                + "/" + env.getOrDefault("DB_NAME", "fashion_ecommerce_db") + "?options=-c%20default_transaction_read_only%3Don";
        var source = new DriverManagerDataSource(url, env.getOrDefault("DB_USERNAME", "fashion_user"), env.getOrDefault("DB_PASSWORD", "changeme"));
        var jdbc = new NamedParameterJdbcTemplate(source);
        var query = new ChatQueryService(new ChatCatalogAdapter(jdbc), new ChatInventoryAdapter(jdbc), (user, session) -> List.of());
        var model = new LegacyGeminiChatModel(new ObjectMapper(), env.get("GEMINI_API_KEY"), env.getOrDefault("GEMINI_MODEL", "gemini-3.5-flash-lite"));
        try {
            var service = new LegacyChatService(model, query, new ControlledChatRenderer());
            UUID sessionId = UUID.randomUUID();
            var first = service.answer(null, new Request(sessionId, UUID.randomUUID(), "tìm áo đi làm", null), Session.empty(), ignored -> {}, () -> false);
            assertThat(first.result().suggestedActions()).extracting(Action::id).contains("GENDER_MALE", "GENDER_FEMALE", "GENDER_ALL");
            var state = first.session();
            var history = new Session(state.criteria(), List.of(new Message("user", "tìm áo đi làm"), new Message("assistant", first.result().reply())),
                    state.products(), state.actions(), state.bodyProfile(), state.genderConfirmed(), state.shownProductIds(),
                    state.pendingQuestion(), state.searchMessage(), state.userNeed());
            var second = service.answer(null, new Request(sessionId, UUID.randomUUID(), "cho nam 70kg", null), history, ignored -> {}, () -> false);
            assertThat(second.result().products()).isNotEmpty().allSatisfy(v -> {
                assertThat(v.size()).isNull();
                assertThat(second.result().reply()).doesNotContain(v.name());
            });
            assertThat(second.session().bodyProfile().weightKg()).isEqualTo(70.0);
            assertThat(second.result().reply()).doesNotContain("chưa xác nhận size vừa người", "cân nặng");
        } finally { model.close(); }
    }
}

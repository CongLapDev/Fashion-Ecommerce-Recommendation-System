package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;
import static com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;
import com.conglapdev.fashionecommerce.catalog.service.ChatCatalogAdapter;
import com.conglapdev.fashionecommerce.inventory.service.ChatInventoryAdapter;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** Explicit opt-in: real provider and SELECT-only local catalog, without application startup or data changes. */
@EnabledIfEnvironmentVariable(named = "CHAT_V4_LIVE_TESTS", matches = "true")
class ChatV4RealCatalogLiveTest {
    @Test void independentMultiTurnNeedsKeepVerifiedShopConstraints() throws Exception {
        var env = System.getenv();
        var url = "jdbc:postgresql://" + env.getOrDefault("DB_HOST", "localhost") + ":" + env.getOrDefault("DB_PORT", "5432")
                + "/" + env.getOrDefault("DB_NAME", "fashion_ecommerce_db") + "?options=-c%20default_transaction_read_only%3Don";
        var jdbc = new NamedParameterJdbcTemplate(new DriverManagerDataSource(url,
                env.getOrDefault("DB_USERNAME", "fashion_user"), env.getOrDefault("DB_PASSWORD", "changeme")));
        var catalog = new ChatCatalogAdapter(jdbc);
        var inventory = new ChatInventoryAdapter(jdbc);
        var query = new ChatQueryService(catalog, inventory, (u,s) -> List.of());
        var json = new ObjectMapper();
        var provider = new LegacyGeminiChatModel(json, env.get("GEMINI_API_KEY"), env.getOrDefault("GEMINI_MODEL", "gemini-3.5-flash-lite"));
        var traces = new ArrayList<Map<String,Object>>();
        var paced = new LegacyChatModel() {
            long last;
            void pace() {
                long remaining = 4600 - (System.nanoTime() - last)/1_000_000;
                if (remaining > 0) try { Thread.sleep(remaining); } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new java.util.concurrent.CancellationException(); }
                last = System.nanoTime();
            }
            public Plan plan(Session s, String m, Facets f) { pace(); var p = provider.plan(s,m,f); traces.add(Map.of("plan",p)); return p; }
            public Plan plan(Session s, String m) { return plan(s,m,Facets.empty()); }
            public ToolStep next(Consultation c) { pace(); var step=provider.next(c); traces.add(Map.of("need",c.userNeed(),"candidateCount",c.candidates().size(),"step",step)); return step; }
            public Selection select(Plan p,String m,List<Variant> c) { throw new UnsupportedOperationException(); }
        };
        var service = new LegacyChatService(paced, query, new ControlledChatRenderer());
        var transcripts = new ArrayList<Map<String,Object>>();
        var dialogues = List.of(
                List.of("Mình cần áo nữ mặc ở văn phòng", "không bó, tránh màu trắng", "ngân sách dưới 700 nghìn"),
                List.of("Shop mình đang bán những gì?", "có bán quần boxer nam không?", "có bán vải để may áo không?"),
                List.of("tìm áo đi làm cho nam, 1m75 70kg", "trên 1 triệu", "tìm áo mùa đông cho nam"),
                List.of("tìm áo sơ mi nam đi làm", "so sánh hai mẫu đầu", "tìm váy cho bạn gái 1m60"));
        try {
            int number=0;
            int start = Integer.parseInt(env.getOrDefault("CHAT_V4_LIVE_START", "0"));
            for (var dialogue : dialogues) {
                if (number < start) { number++; continue; }
                var state = Session.empty(); UUID session = UUID.randomUUID();
                for (String message : dialogue) {
                    var statuses = new ArrayList<String>();
                    var answer = service.answer(null, new Request(session, UUID.randomUUID(), message, null), state, statuses::add, () -> false);
                    var result = answer.result(); state = answer.session();
                    transcripts.add(Map.of("dialogue",number,"message",message,"reply",result.reply(),"outcome",result.outcome(),
                            "products",result.products().stream().map(v->Map.of("id",v.productId(),"price",v.price(),"name",v.name())).toList()));
                    Files.createDirectories(Path.of("target"));
                    json.writerWithDefaultPrettyPrinter().writeValue(Path.of("target/chat-v4-live.json").toFile(),transcripts);
                    json.writerWithDefaultPrettyPrinter().writeValue(Path.of("target/chat-v4-live-trace.json").toFile(),traces);
                    json.writerWithDefaultPrettyPrinter().writeValue(Path.of("target/chat-v4-live-part-"+start+".json").toFile(),transcripts);
                    assertThat(statuses).hasSize(1);
                    assertThat(result.reply()).doesNotContain("theo bộ lọc", "Đã tìm trong danh mục", "chat không giữ hàng");
                    assertThat(query.verifyNeed(state.userNeed(), result.products().stream().map(Variant::variantId).toList()))
                            .extracting(Variant::variantId).containsExactlyElementsOf(result.products().stream().map(Variant::variantId).toList());
                    if (message.contains("văn phòng") || message.contains("sơ mi nam")) assertThat(result.products()).isNotEmpty();
                    if (message.contains("văn phòng")) assertThat(ChatConversationState.fold(state.userNeed().productType())).isEqualTo("ao");
                    if (message.contains("boxer") && result.products().isEmpty()) assertThat(result.outcome()).isIn(Outcome.NOT_CARRIED, Outcome.VARIANT_UNAVAILABLE);
                    if (message.contains("không bó")) assertThat(result.products()).noneMatch(v -> ChatConversationState.fold(v.name()).contains("slim"));
                    if (message.equals("trên 1 triệu")) {
                        assertThat(state.userNeed().minPrice()).isGreaterThan(new java.math.BigDecimal("1000000"));
                        assertThat(state.userNeed().purpose()).isEqualTo(Purpose.WORK);
                    }
                    if (message.contains("vải để may")) assertThat(result.outcome()).isEqualTo(Outcome.NOT_CARRIED);
                    if (message.contains("bạn gái")) { assertThat(state.bodyProfile().weightKg()).isNull(); assertThat(state.criteria().gender()).isEqualTo(Gender.FEMALE); }
                }
                number++;
            }
        } finally { provider.close(); }
    }
}

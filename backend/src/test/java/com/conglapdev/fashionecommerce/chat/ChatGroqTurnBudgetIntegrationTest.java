package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.HttpClient;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.*;

@Testcontainers(disabledWithoutDocker=true)
class ChatGroqTurnBudgetIntegrationTest {
    @Container static final GenericContainer<?> REDIS=new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);
    @Test void consecutivePlannedTurnFitsOneMinuteWithRealRedisAdmissionAndFactGuard() throws Exception {
        var json=new ObjectMapper();var f=new AiV5Fixture();
        f.add("dress-two","dam-nu","Đầm suông cổ bẻ công sở thanh lịch dáng dài phối thắt lưng nữ",com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Gender.FEMALE,"L","Xanh",560000,"Cotton");
        f.add("dress-three","dam-nu","Đầm nữ dáng xòe cổ sơ mi tay ngắn đi làm và dạo phố",com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Gender.FEMALE,"M","Đen",329000,"Cotton");
        var requests=new ArrayList<JsonNode>();var reserves=new ArrayList<Long>();var receipts=new ArrayList<ProviderQuotaGuard.Reservation>();
        var connection=new LettuceConnectionFactory(REDIS.getHost(),REDIS.getMappedPort(6379));connection.afterPropertiesSet();
        var redis=new StringRedisTemplate(connection);redis.afterPropertiesSet();
        var quota=spy(new ProviderQuotaGuard(redis));
        doAnswer(call->{
            reserves.add(call.getArgument(3));System.out.println("GROQ_RESERVE "+reserves);var receipt=(ProviderQuotaGuard.Reservation)call.callRealMethod();receipts.add(receipt);return receipt;
        }).when(quota).reserve(anyString(),anyString(),any(),anyLong());
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/chat/completions",exchange->{
            var wire=json.readTree(exchange.getRequestBody());requests.add(wire);int step=requests.size();
            String function=wire.path("tool_choice").path("function").path("name").asText();
            var source=Map.of("sourceId",ChatSources.forMessage("tìm váy cho nữ đi làm").getFirst().sourceId());
            Object args;
            if(step==1)args=Map.of("expectedRevision",0,"intent","SEARCH","operation","NEW_SEARCH","updates",List.of(
                    Map.of("field","PRODUCT_TYPE","op","SET","value","DRESS","source",source),
                    Map.of("field","GENDER","op","SET","value","FEMALE","source",source),
                    Map.of("field","PURPOSE","op","SET","value","WORK","source",source)),
                    "negativeConstraints",List.of(),"searchPlan",Map.of("keywords",List.of("công sở"),"categorySlugs",List.of("dam-nu")),
                    "catalogQuery",Map.of("text","tìm váy cho nữ đi làm","requiredGroups",List.of(List.of("đầm","váy")),"preferredPhrases",List.of("đi làm","công sở"),"sourceId",source.get("sourceId")));
            else {
                var tools=f.searched(f.need(Map.of("productType",ProductType.DRESS,"gender",com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Gender.FEMALE)));
                var plan=f.response(tools,"dress-two","dress-three");
                var choices=plan.selectedChoices();var facts=choices.stream().flatMap(c->c.matchedFactIds().stream()).toList();
                args=new Response(choices,List.of(),null,List.of(),List.of(),ChatContracts.Outcome.FOUND,"NONE",List.of(),List.of(),
                        new Narrative("Mình tìm được hai mẫu váy để bạn cân nhắc đi làm.",List.of(f.rows.get("dress-two").productId(),f.rows.get("dress-three").productId()),facts,List.of()));
            }
            long measured=step==1?2650:1800; // Step-one usage from live run 20261209-234545-154, not a tokenizer claim.
            var body=json.writeValueAsBytes(Map.of("model","openai/gpt-oss-120b","usage",Map.of("prompt_tokens",measured-300,"completion_tokens",300,"total_tokens",measured),
                    "choices",List.of(Map.of("finish_reason","tool_calls","message",Map.of("role","assistant","tool_calls",List.of(Map.of("id","call-"+step,"type","function","function",Map.of("name",function,"arguments",json.copy().setSerializationInclusion(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL).writeValueAsString(args)))))))));
            exchange.sendResponseHeaders(200,body.length);exchange.getResponseBody().write(body);exchange.close();
        });server.start();
        var settings=Map.of("CHAT_PROVIDER","groq","GROQ_API_KEY","fixture-key");var defaults=ChatProviderConfiguration.profile(settings::get);
        var profile=new ChatProviderProfile("groq",URI.create("http://127.0.0.1:"+server.getAddress().getPort()),"fixture-key",defaults.model(),defaults.maxOutputTokens(),defaults.timeout(),defaults.contextLimit(),"");
        var policy=new ChatFreeOnlyPolicy(json,defaults,true,true,LocalDate.now(ZoneOffset.UTC),Clock.systemUTC());
        var limits=ChatProviderConfiguration.limits(settings::get);
        try(var model=new GuardedChatModel(new OpenAiCompatibleChatModel(json,profile,HttpClient.newHttpClient()),profile,policy,quota,limits,"fixture-"+UUID.randomUUID(),new ChatUsageRecorder(json))) {
            var service=new ChatService(model,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(json),new AiFactGuard(),new AiVerifiedRenderer(),json);
            var answer=service.answer(null,new ChatContracts.Request(UUID.randomUUID(),UUID.randomUUID(),"tìm váy cho nữ đi làm",null),ChatContracts.Session.empty(),s->{},()->false);
            assertThat(answer.result().products()).hasSize(2);assertThat(requests).hasSize(2);
            assertThat(limits.tpm()).isEqualTo(8000);assertThat(limits.reservationTtl()).isEqualTo(Duration.ofMinutes(2));
            assertThat(defaults.maxOutputTokens()).isEqualTo(896);
            assertThat(2650+reserves.get(1)).as("prior real UNDERSTAND usage plus current FINISH reserve").isLessThanOrEqualTo(8000);
            assertThat(receipts.get(0).minuteTokenKey()).isEqualTo(receipts.get(1).minuteTokenKey());
            assertThat(redis.opsForValue().get(receipts.get(0).minuteTokenKey())).isEqualTo("4450");
            var first=json.readTree(requests.get(0).path("messages").get(1).path("content").asText());
            var second=json.readTree(requests.get(1).path("messages").get(1).path("content").asText());
            assertThat(first.has("catalogFacets")).isTrue();assertThat(first.has("currentMessageSources")).isTrue();
            assertThat(second.has("catalogFacets")).isFalse();assertThat(second.has("supportedTypes")).isFalse();assertThat(second.has("currentMessageSources")).isFalse();assertThat(second.has("state")).isFalse();
            assertThat(requests.get(1).path("messages").get(2).path("tool_calls").get(0).path("id").asText()).isEqualTo("call-1");
            System.out.println("GROQ_TWO_STEP_SAME_MINUTE actualStep1=2650 reserveStep2="+reserves.get(1)+" combined="+(2650+reserves.get(1)));
        } finally {server.stop(0);connection.destroy();}
    }
}

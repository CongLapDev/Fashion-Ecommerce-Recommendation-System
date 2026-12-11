package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.fasterxml.jackson.databind.*;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.test.context.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import({TestMessagingConfig.class,AiV5HttpIntegrationTest.RealRedis.class})
@Testcontainers(disabledWithoutDocker=true)
@org.springframework.test.annotation.DirtiesContext(classMode=org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
class AiV5HttpIntegrationTest {
    @TestConfiguration static class RealRedis {@Bean @Primary StringRedisTemplate v5Redis(RedisConnectionFactory connection){return new StringRedisTemplate(connection);}}
    @Container static final PostgreSQLContainer<?> PG=new PostgreSQLContainer<>("postgres:16-alpine");
    @Container static final GenericContainer<?> REDIS=new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);
    @DynamicPropertySource static void config(DynamicPropertyRegistry r){
        r.add("spring.datasource.url",PG::getJdbcUrl);r.add("spring.datasource.username",PG::getUsername);r.add("spring.datasource.password",PG::getPassword);
        r.add("spring.datasource.driver-class-name",()->"org.postgresql.Driver");r.add("spring.jpa.properties.hibernate.dialect",()->"org.hibernate.dialect.PostgreSQLDialect");r.add("spring.jpa.hibernate.ddl-auto",()->"validate");r.add("spring.flyway.enabled",()->"true");
        r.add("spring.data.redis.host",REDIS::getHost);r.add("spring.data.redis.port",()->REDIS.getMappedPort(6379));r.add("spring.data.redis.password",()->"");r.add("app.chat.api-key",()->"");
    }
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper json;
    @Autowired StringRedisTemplate redis;
    @Autowired RedisChatSessionStore sessions;
    @Autowired com.conglapdev.fashionecommerce.shared.read.ChatInventoryReader inventory;
    @MockitoBean ChatModel model;
    @Test void nativeEngineCommitsV5StateStreamsVerifiedShoesAndReplaysWithoutProvider()throws Exception {
        UUID category=UUID.randomUUID(),brand=UUID.randomUUID(),product=UUID.randomUUID(),variant=UUID.randomUUID();
        jdbc.update("INSERT INTO categories(id,name,slug) VALUES (?,'Giày thể thao nam','giay-the-thao-nam')",category);
        jdbc.update("INSERT INTO brands(id,name,slug) VALUES (?,'HCL','hcl-v5')",brand);
        jdbc.update("INSERT INTO products(id,category_id,brand_id,name,slug,status,base_price,gender) VALUES (?,?,?,'Giày nam test','giay-test','ACTIVE',100000,'MALE')",product,category,brand);
        jdbc.update("INSERT INTO product_variants(id,product_id,sku,size,color,price) VALUES (?,?,?,'40','Đen',450000)",variant,product,variant.toString());
        jdbc.update("UPDATE inventory SET quantity=2,reserved_quantity=0 WHERE variant_id=?",variant);
        assertThat(inventory.availableQuantities(List.of(variant))).containsEntry(variant,2L);
        jdbc.update("UPDATE inventory SET reserved_quantity=1 WHERE variant_id=?",variant);
        assertThat(inventory.availableQuantities(List.of(variant))).containsEntry(variant,1L);
        jdbc.update("UPDATE inventory SET reserved_quantity=0 WHERE variant_id=?",variant);
        var generation=new AtomicInteger();
        when(model.open(any(),any(),anyLong())).thenAnswer(inv->new ChatModel.NativeTurn(){
            AiCatalogTools.Page page;
            public List<ChatModel.Call> next(List<String> allowed){
                generation.incrementAndGet();Object args;String name;
                if(allowed.contains("understand_turn")) {
                    args=new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(new Update(Field.PRODUCT_TYPE,PatchOp.SET,"FOOTWEAR",new Source("tìm giày nam",null,null)),new Update(Field.GENDER,PatchOp.SET,"MALE",new Source("tìm giày nam",null,null))),List.of(),null,List.of(),"NONE");name="understand_turn";
                }else if(page==null){args=new Search(List.of(),List.of(),null);name="search_products";}
                else {var c=page.products().getFirst();var choice=new Choice(c.variant().variantId(),List.of(Reason.TYPE_MATCH),c.facts().stream().filter(f->f.field()==FactField.CATEGORY||f.field()==FactField.PRICE).map(Fact::id).toList());args=new Response(List.of(choice),List.of(),null,List.of(),List.of(),ChatContracts.Outcome.FOUND,"NONE",List.of(),List.of(),new Narrative("Mình có mẫu giày này để bạn cân nhắc.",List.of(c.variant().productId()),choice.matchedFactIds(),List.of()));name="finish_consultation";}
                return List.of(new ChatModel.Call("call-"+generation.get(),name,json.valueToTree(args)));
            }
            public void respond(ChatModel.Call call,Object response){if(response instanceof Map<?,?> m&&m.get("data") instanceof AiCatalogTools.Page p)page=p;}
        });
        UUID session=UUID.randomUUID(),token=UUID.randomUUID(),turn=UUID.randomUUID();
        var request=HttpRequest.newBuilder(URI.create("http://localhost:"+port+"/api/v1/chat/stream")).header("X-Chat-Token",token.toString()).header("Content-Type","application/json").timeout(Duration.ofSeconds(20))
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(new ChatContracts.Request(session,turn,"tìm giày nam",null)))).build();
        var http=HttpClient.newHttpClient();var first=http.send(request,HttpResponse.BodyHandlers.ofString());
        assertThat(first.body()).contains("Mình có mẫu giày này để bạn cân nhắc.");
        assertThat(first.statusCode()).isEqualTo(200);assertThat(first.body()).contains("event:result","event:done","450000").doesNotContain("event:error");
        assertThat(first.body()).contains("Mình đang xem yêu cầu của bạn…","Mình đang tìm sản phẩm phù hợp…","Mình đang chuẩn bị lời tư vấn cho bạn…","Mình đang kiểm tra giá và tình trạng hàng…");
        assertThat(first.body().indexOf("Mình đang kiểm tra giá và tình trạng hàng…")).isLessThan(first.body().indexOf("event:result"));
        int calls=generation.get();assertThat(calls).isEqualTo(3);
        String sessionKey="chat:session:guest:"+RedisChatSessionStore.fingerprint(token.toString())+":"+session;
        assertThat(redis.getExpire(sessionKey)).isBetween(7100L,7200L);
        assertThat(redis.getExpire(sessionKey+":turn:"+turn)).isBetween(7100L,7200L);
        assertThat(redis.opsForValue().get(sessionKey)).contains("\"schemaVersion\":5");
        var savedHistory=json.readTree(redis.opsForValue().get(sessionKey)).path("messages");
        assertThat(savedHistory.size()).isEqualTo(2);
        assertThat(savedHistory.get(0).path("text").asText()).isEqualTo("tìm giày nam");
        assertThat(savedHistory.get(1).path("role").asText()).isEqualTo("assistant");
        var sameRequest=new ChatContracts.Request(session,turn,"tìm giày nam",null);
        for(UUID owner:Arrays.asList(null,UUID.randomUUID())) {
            var isolated=sessions.begin(owner,UUID.randomUUID(),sameRequest,"127.0.0.1");
            assertThat(isolated.sessionKey()).isNotEqualTo(sessionKey);assertThat(isolated.existing()).isNull();assertThat(isolated.session().aiState()).isNull();
            sessions.fail(isolated,sameRequest);sessions.release(isolated);
        }
        jdbc.update("UPDATE inventory SET quantity=0 WHERE variant_id=?",variant);
        var replay=http.send(request,HttpResponse.BodyHandlers.ofString());
        assertThat(replay.body()).contains("event:result","event:done").doesNotContain("\"productId\":\""+product);
        assertThat(generation.get()).isEqualTo(calls);
    }
}

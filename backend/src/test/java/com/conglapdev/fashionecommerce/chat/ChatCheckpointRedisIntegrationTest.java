package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import static org.assertj.core.api.Assertions.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.*;

@Testcontainers(disabledWithoutDocker=true)
class ChatCheckpointRedisIntegrationTest {
    @Container static final GenericContainer<?> REDIS=new GenericContainer<>("redis:7-alpine").withExposedPorts(6379);
    @Test void expansionAfterRedisReloadPreservesSubtypeAndReturnsUnseenStockWhenBothProvidersFail() {
        var f=new AiV5Fixture();
        for(int i=0;i<4;i++)f.add("short-"+i,"quan-nu","Quần đùi nữ "+i,com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Gender.FEMALE,"M","Đen",100000+i*10000,null);
        f.add("long","quan-nu","Quần dài nữ",com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Gender.FEMALE,"M","Đen",200000,null);
        var requirement=new TextRequirement("length",List.of("quần đùi"),List.of(),RequirementStrength.REQUIRED,f.source("fixture"));
        var need=f.need(Map.of("productType",ProductType.PANTS,"gender",com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Gender.FEMALE,"textRequirements",List.of(requirement)));
        var firstPage=f.tools(need).search(new Search(List.of("quần đùi"),List.of(),null));
        String[] initialKeys=firstPage.products().stream().limit(2).map(candidate->f.rows.entrySet().stream()
                .filter(e->e.getValue().productId().equals(candidate.variant().productId())).findFirst().orElseThrow().getKey()).toArray(String[]::new);
        var connection=new LettuceConnectionFactory(REDIS.getHost(),REDIS.getMappedPort(6379));connection.afterPropertiesSet();
        var redis=new StringRedisTemplate(connection);redis.afterPropertiesSet();var store=new RedisChatSessionStore(redis,f.json);
        var understand=new AtomicInteger();
        ChatModel primary=(input,c,d)->{
            long revision=f.json.valueToTree(input).path("state").path("revision").asLong();
            var patch=revision==0?new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(f.set(Field.PRODUCT_TYPE,"PANTS","fixture"),f.set(Field.GENDER,"FEMALE","fixture")),List.of(),null,List.of(),"NONE",List.of(requirement),new Search(List.of("quần đùi"),List.of(),null))
                    :new Patch(revision,Intent.SEARCH,Operation.EXPAND_MORE,null,List.of(),List.of(),null,List.of(),"NONE",List.of(),new Search(List.of(),List.of(),null));
            return new ChatModel.NativeTurn(){int step;
                public List<ChatModel.Call> next(List<String> allowed){
                    if(++step==1){understand.incrementAndGet();return List.of(new ChatModel.Call("need","understand_turn",f.json.valueToTree(patch)));}
                    if(revision>0)throw new ChatProviderException(504,ChatProviderException.Category.TIMEOUT,null);
                    return List.of(new ChatModel.Call("finish","finish_consultation",f.json.valueToTree(f.response(f.searched(need),initialKeys))));
                }
                public void respond(ChatModel.Call call,Object result){}
            };
        };
        ChatModel backup=(input,c,d)->new ChatModel.NativeTurn(){
            public List<ChatModel.Call> next(List<String> allowed){assertThat(allowed).doesNotContain("understand_turn");throw ChatProviderException.fromHttp("groq",400,null,f.json.valueToTree(Map.of("error",Map.of("code","tool_use_failed"))));}
            public void respond(ChatModel.Call call,Object result){}
        };
        try(var models=new ChatProviderRegistry(List.of(new ChatProviderRegistry.Entry("gemini",primary,()->ProviderQuotaGuard.State.AVAILABLE),new ChatProviderRegistry.Entry("groq",backup,()->ProviderQuotaGuard.State.AVAILABLE)))) {
            var service=new ChatService(models,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(f.json),new AiFactGuard(),new AiVerifiedRenderer(),f.json);
            UUID session=UUID.randomUUID(),secret=UUID.randomUUID();var seen=new HashSet<UUID>();
            for(int turn=0;turn<2;turn++) {
                var request=new ChatContracts.Request(session,UUID.randomUUID(),"fixture",null);var lease=store.begin(null,secret,request,"expansion-test");
                try {
                    if(turn==1)assertThat(lease.session().aiState().views().getLast().searchPlan().keywords()).containsExactly("quần đùi");
                    var answer=service.answer(null,request,lease.session(),s->{},()->false);
                    assertThat(answer.result().products()).hasSize(2);assertThat(answer.degraded()).isEqualTo(turn==1);
                    for(var row:answer.result().products()){assertThat(seen.add(row.productId())).isTrue();assertThat(row.name()).contains("Quần đùi");}
                    assertThat(answer.session().aiState().need().textRequirements()).containsExactly(requirement);
                    store.finish(lease,request,answer.result(),answer.session());
                } finally {store.release(lease);}
            }
            assertThat(seen).hasSize(4);assertThat(understand).hasValue(2);
        } finally {connection.destroy();}
    }
    @Test void consecutiveMessagesCommitExactlyOnceAcrossCheckpointFallbackAndDegradation() {
        var f=new AiV5Fixture();f.add("skirt","chan-vay","Skirt",com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Gender.FEMALE,"M","Blue",220000,null);
        f.add("women-pants","quan-nu","Women pants",com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Gender.FEMALE,"M","Black",280000,null);
        var connection=new LettuceConnectionFactory(REDIS.getHost(),REDIS.getMappedPort(6379));connection.afterPropertiesSet();
        var redis=new StringRedisTemplate(connection);redis.afterPropertiesSet();var store=new RedisChatSessionStore(redis,f.json);
        var understood=new AtomicInteger();var backupUnderstand=new AtomicInteger();var closed=new AtomicBoolean();
        ChatModel primary=(input,c,d)-> {
            closed.set(false);var revision=f.json.valueToTree(input).path("state").path("revision").asLong();
            var type=List.of(ProductType.SKIRT,ProductType.PANTS,ProductType.TOP).get((int)revision);
            var gender=revision==2?"MALE":"FEMALE";
            var patch=new Patch(revision,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(f.set(Field.PRODUCT_TYPE,type.name(),"fixture"),f.set(Field.GENDER,gender,"fixture")),List.of(),null,List.of(),"NONE",List.of(),new Search(List.of(),List.of(),null));
            return new ChatModel.NativeTurn() {
                int step;
                public List<ChatModel.Call> next(List<String> allowed) {
                    if(++step==1) {understood.incrementAndGet();return List.of(new ChatModel.Call("need","understand_turn",f.json.valueToTree(patch)));}
                    throw new ChatProviderException(503,ChatProviderException.Category.UNAVAILABLE,null);
                }
                public void respond(ChatModel.Call call,Object result){}
                public void close(){closed.set(true);}
            };
        };
        ChatModel backup=(input,c,d)-> {
            assertThat(closed).isTrue();var body=f.json.valueToTree(input);assertThat(body.path("understoodByServer").asBoolean()).isTrue();
            long revision=body.path("state").path("revision").asLong();
            if(revision==2)throw new ProviderQuotaGuard.QuotaException(ProviderQuotaGuard.State.QUOTA_EXHAUSTED,Duration.ofHours(1),"PROVIDER_QUOTA_BLOCKED");
            return new ChatModel.NativeTurn() {
                public List<ChatModel.Call> next(List<String> allowed) {
                    if(allowed.contains("understand_turn"))backupUnderstand.incrementAndGet();
                    assertThat(allowed).containsExactly("finish_consultation");
                    if(revision==3)throw new ChatProviderException(503,ChatProviderException.Category.UNAVAILABLE,null);
                    return List.of(new ChatModel.Call("finish","finish_consultation",f.json.valueToTree(f.response(f.searched(f.need("productType",ProductType.SKIRT)),"skirt"))));
                }
                public void respond(ChatModel.Call call,Object result){throw new AssertionError("No old native calls");}
            };
        };
        try(var models=new ChatProviderRegistry(List.of(new ChatProviderRegistry.Entry("gemini",primary,()->ProviderQuotaGuard.State.AVAILABLE),
                new ChatProviderRegistry.Entry("groq",backup,()->ProviderQuotaGuard.State.AVAILABLE)))) {
            var service=new ChatService(models,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(f.json),new AiFactGuard(),new AiVerifiedRenderer(),f.json);
            UUID session=UUID.randomUUID(),secret=UUID.randomUUID();ChatContracts.Request last=null;
            for(int i=0;i<3;i++) {
                var request=new ChatContracts.Request(session,UUID.randomUUID(),"fixture",null);last=request;
                var lease=store.begin(null,secret,request,"checkpoint-test");
                try {
                    assertThat(lease.existing()).isNull();var answer=service.answer(null,request,lease.session(),s->{},()->false);
                    assertThat(answer.session().aiState().revision()).isEqualTo(i+1);assertThat(answer.result().products()).isNotEmpty();
                    assertThat(answer.session().aiState().need().productType()).isEqualTo(List.of(ProductType.SKIRT,ProductType.PANTS,ProductType.TOP).get(i));
                    assertThat(answer.degraded()).isEqualTo(i>0);store.finish(lease,request,answer.result(),answer.session());
                    var stored=f.json.readTree(redis.opsForValue().get(lease.sessionKey()));
                    assertThat(stored.path("messages")).hasSize((i+1)*2);assertThat(stored.path("aiState").path("revision").asInt()).isEqualTo(i+1);
                } catch(java.io.IOException invalid){throw new AssertionError(invalid);}
                finally {store.release(lease);}
            }
            var replay=store.begin(null,secret,last,"checkpoint-test");
            try {
                assertThat(replay.existing().state()).isEqualTo("DONE");
                assertThat(service.replay(last,replay.existing()).products()).isNotEmpty();
                assertThat(redis.getExpire(replay.sessionKey())).isBetween(7100L,7200L);
            } finally {store.release(replay);}
            assertThat(understood).hasValue(3);assertThat(backupUnderstand).hasValue(0);
        } finally {connection.destroy();}
    }
}

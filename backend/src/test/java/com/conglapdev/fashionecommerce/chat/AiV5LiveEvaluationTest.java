package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import com.conglapdev.fashionecommerce.catalog.service.ChatCatalogAdapter;
import com.conglapdev.fashionecommerce.inventory.service.ChatInventoryAdapter;
import com.fasterxml.jackson.databind.*;
import java.nio.file.*;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** Same external-file harness for development and sealed hold-out. No production code reads either corpus. */
@EnabledIfEnvironmentVariable(named="CHAT_AI_FIRST_LIVE",matches="true")
class AiV5LiveEvaluationTest {
    @Test void evaluateConfiguredCorpusWithRealGeminiAndReadOnlyCatalog()throws Exception {
        var env=System.getenv();var json=new ObjectMapper();
        String corpusPath=env.get("CHAT_AI_CORPUS");
        byte[] corpusBytes;
        if(corpusPath==null){try(var input=Objects.requireNonNull(getClass().getResourceAsStream("/chat-v5/development.json"))){corpusBytes=input.readAllBytes();}}
        else corpusBytes=Files.readAllBytes(Path.of(corpusPath));
        JsonNode corpus=json.readTree(corpusBytes);
        if(!corpus.isArray()||corpus.isEmpty())throw new IllegalArgumentException("Corpus must be a nonempty JSON array");
        var ids=new HashSet<String>();for(var c:corpus){if(!ids.add(c.path("id").asText())||c.path("turns").size()<3)throw new IllegalArgumentException("Invalid dialogue manifest");for(var t:c.path("turns"))validateTurn(t);}
        var selected=env.getOrDefault("CHAT_AI_CASE_IDS","");var selectedIds=selected.isBlank()?Set.<String>of():new HashSet<>(Arrays.asList(selected.split(",")));
        String split=env.getOrDefault("CHAT_AI_SPLIT",corpusPath==null?"development":"external");
        if(split.equals("holdout")&&(corpus.size()!=24||!selectedIds.isEmpty()))throw new IllegalArgumentException("Blind hold-out requires all 24 dialogues, without case filtering");
        if(split.equals("holdout"))for(int group=1;group<=12;group++){String code="L%02d".formatted(group);int count=0;for(var item:corpus)if(item.path("group").asText().equals(code))count++;if(count!=2)throw new IllegalArgumentException("Hold-out requires two dialogues in each L01-L12 group");}
        var url="jdbc:postgresql://"+env.getOrDefault("DB_HOST","localhost")+":"+env.getOrDefault("DB_PORT","5432")+"/"+env.getOrDefault("DB_NAME","fashion_ecommerce_db")+"?options=-c%20default_transaction_read_only%3Don";
        var jdbc=new NamedParameterJdbcTemplate(new DriverManagerDataSource(url,env.getOrDefault("DB_USERNAME","fashion_user"),env.getOrDefault("DB_PASSWORD","changeme")));
        assertThat(jdbc.queryForObject("SHOW transaction_read_only",Map.of(),String.class)).isEqualTo("on");
        var reader=new ChatCatalogAdapter(jdbc);var inventory=new ChatInventoryAdapter(jdbc);
        String catalogFingerprint=catalogFingerprint(reader,inventory,json);
        var provider=new GeminiChatModel(json,env.get("GEMINI_API_KEY"),env.getOrDefault("GEMINI_MODEL","gemini-3.5-flash-lite"));
        var requests=new AtomicInteger();var pacingNanos=new java.util.concurrent.atomic.AtomicLong();long[] previous={0};var trace=new ArrayList<Map<String,Object>>();
        ChatModel paced=(input,cancelled,deadline)->{
            var delegate=provider.open(input,cancelled,deadline);
            return new ChatModel.NativeTurn(){
                public List<ChatModel.Call> next(List<String> allowed){
                    long wait=6000-(System.nanoTime()-previous[0])/1_000_000;
                    if(wait>0){long sleepStarted=System.nanoTime();try{Thread.sleep(wait);}catch(InterruptedException e){Thread.currentThread().interrupt();throw new java.util.concurrent.CancellationException();}finally{pacingNanos.addAndGet(System.nanoTime()-sleepStarted);}}
                    if(requests.incrementAndGet()>Integer.parseInt(env.getOrDefault("CHAT_AI_MAX_REQUESTS","400")))throw new IllegalStateException("Evaluation generation budget exceeded");
                    previous[0]=System.nanoTime();var calls=delegate.next(allowed);trace.add(Map.of("allowed",allowed,"calls",calls,"usage",delegate.lastUsage()));return calls;
                }
                public void respond(ChatModel.Call call,Object result){trace.add(Map.of("respondingTo",call.name(),"data",result));delegate.respond(call,result);}
                public int remainingGenerations(){return delegate.remainingGenerations();}
                public void close(){delegate.close();}
            };
        };
        var engine=new ChatService(paced,reader,inventory,(u,s)->List.of(),new AiNeedReducer(json),new AiFactGuard(),new AiVerifiedRenderer(),json);
        var report=new ArrayList<Map<String,Object>>();var failed=new ArrayList<String>();
        var metadata=new LinkedHashMap<String,Object>();
        metadata.put("evaluationStartedAt",java.time.Instant.now().toString());
        metadata.put("split",split);metadata.put("catalogSha256",catalogFingerprint);metadata.put("corpusSha256",sha256(corpusBytes));metadata.put("model",env.getOrDefault("GEMINI_MODEL","gemini-3.5-flash-lite"));metadata.put("readOnlyCatalog",true);metadata.put("pacingMs",6000);
        metadata.put("sourceSha256",env.getOrDefault("CHAT_AI_SOURCE_SHA256","UNRECORDED"));metadata.put("policySha256",sha256(GeminiChatModel.POLICY.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        var schemas=new TreeMap<String,Object>();AiSchemas.TOOLS.forEach((name,type)->schemas.put(name,AiSchemas.schema(type)));
        metadata.put("schemaSha256",sha256(json.copy().enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS).writeValueAsBytes(schemas)));
        metadata.put("generationConfigSha256",sha256(json.copy().enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS).writeValueAsBytes(GeminiChatModel.generationProfile())));
        metadata.put("generationConfig",GeminiChatModel.generationProfile());
        Path output=Path.of(env.getOrDefault("CHAT_AI_RESULTS","target/ai-first-development.json"));Files.createDirectories(output.toAbsolutePath().getParent());
        int consecutiveRateLimits=0;
        try {
            for(var scenario:corpus) {
                String id=scenario.path("id").asText();if(!selectedIds.isEmpty()&&!selectedIds.contains(id))continue;
                trace.clear();
                var state=ChatContracts.Session.empty();UUID session=UUID.randomUUID();var turns=new ArrayList<Map<String,Object>>();
                String category="PASSED",failure="";long started=System.nanoTime();int startCalls=requests.get();
                for(var turn:scenario.path("turns")) {
                    String message=turn.path("message").asText();var prior=state;
                    long turnStarted=System.nanoTime(),waitBefore=pacingNanos.get();int turnCalls=requests.get();
                    try {
                        var request=new ChatContracts.Request(session,UUID.randomUUID(),message,null);
                        var answer=engine.answer(null,request,state,s->{},()->false);
                        state=answer.session().recordExchange(state.messages(),request,answer.result());
                        turns.add(Map.of("message",message,"result",answer.result(),"state",state.aiState(),"elapsedMs",(System.nanoTime()-turnStarted)/1_000_000,"pacingDelayMs",(pacingNanos.get()-waitBefore)/1_000_000,"generationRequests",requests.get()-turnCalls));
                        verifyExpected(turn.path("expect"),answer,prior);
                    }catch(Throwable error){
                        if(error instanceof ThreadDeath||error instanceof VirtualMachineError)throw error;
                        Integer status=ChatFailure.providerStatus(error);
                        category=status!=null||"CHAT_TIMEOUT".equals(ChatFailure.code(error))?"API_FAILURE":error instanceof AssertionError?"QUALITY_FAILURE":"APPLICATION_FAILURE";
                        failure=error.getClass().getSimpleName()+(status==null?"":":"+status);
                        if(!(error instanceof AssertionError))failure+=" "+Objects.toString(error.getMessage(),"").substring(0,Math.min(120,Objects.toString(error.getMessage(),"").length()));
                        if(error instanceof AssertionError)failure+=" "+Objects.toString(error.getMessage(),"").substring(0,Math.min(500,Objects.toString(error.getMessage(),"").length()));
                        if(!(error instanceof AssertionError))failure+=" at "+Arrays.stream(error.getStackTrace()).filter(frame->frame.getClassName().startsWith("com.conglapdev")).findFirst().map(Object::toString).orElse("provider");
                        if(status!=null&&status==429)for(Throwable cause=error;cause!=null;cause=cause.getCause())if(cause instanceof com.google.genai.errors.ApiException api) {
                            var lines=Arrays.stream(api.message().split("\\R")).filter(line->line.contains("Quota exceeded for metric:")).limit(3).map(line->line.replace(env.get("GEMINI_API_KEY"),"[REDACTED]")).toList();
                            failure+=" quota="+String.join(";",lines);
                        }
                        break;
                    }
                }
                if(!category.equals("PASSED"))failed.add(id+":"+category+":"+failure);
                var row=new LinkedHashMap<String,Object>();row.put("id",id);row.put("group",scenario.path("group").asText());row.put("status",category);row.put("failure",failure);row.put("turns",turns);row.put("generationRequests",requests.get()-startCalls);row.put("elapsedMs",(System.nanoTime()-started)/1_000_000);
                row.put("toolTrace",List.copyOf(trace));report.add(row);metadata.put("generationRequests",requests.get());metadata.put("cases",report);json.writerWithDefaultPrettyPrinter().writeValue(output.toFile(),metadata);
                System.out.println("AI_FIRST_CASE "+id+" "+category+" turns="+turns.size()+" calls="+(requests.get()-startCalls)+" "+failure);
                boolean rateLimited=category.equals("API_FAILURE")&&failure.contains(":429");
                consecutiveRateLimits=rateLimited?consecutiveRateLimits+1:0;
                if(consecutiveRateLimits>=2){metadata.put("stoppedReason","REPEATED_PROVIDER_RATE_LIMIT");break;}
                if(rateLimited)Thread.sleep(60000);
            }
        }finally{provider.close();}
        var completed=new HashSet<String>();report.forEach(row->completed.add(row.get("id").toString()));var pending=new ArrayList<String>();
        for(var scenario:corpus){String id=scenario.path("id").asText();if((selectedIds.isEmpty()||selectedIds.contains(id))&&!completed.contains(id))pending.add(id);}
        String catalogAfter=catalogFingerprint(reader,inventory,json);
        metadata.put("catalogSha256After",catalogAfter);metadata.put("catalogUnchanged",catalogAfter.equals(catalogFingerprint));
        metadata.put("pendingIds",pending);metadata.put("evaluationFinishedAt",java.time.Instant.now().toString());json.writerWithDefaultPrettyPrinter().writeValue(output.toFile(),metadata);
        assertThat(catalogAfter).as("Catalog changed during evaluation").isEqualTo(catalogFingerprint);
        assertThat(report).isNotEmpty();assertThat(failed).as("Real Gemini evaluation; see %s",output).isEmpty();assertThat(pending).isEmpty();
    }
    private static String catalogFingerprint(ChatCatalogAdapter reader,ChatInventoryAdapter inventory,ObjectMapper json)throws Exception {
        var rows=new ArrayList<com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Variant>();
        for(int offset=0;offset<20000;offset+=200){var page=reader.search(com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Criteria.empty(),null,null,200,offset);rows.addAll(page);if(page.size()<200)break;}
        rows.sort(Comparator.comparing(v->v.variantId().toString()));
        var stock=new TreeMap<String,Long>();inventory.availableQuantities(rows.stream().map(v->v.variantId()).toList()).forEach((id,count)->stock.put(id.toString(),count));
        var descriptions=new TreeMap<String,String>();rows.forEach(v->descriptions.put(v.productId().toString(),Objects.toString(v.referenceDescription(),"")));
        return sha256(json.copy().enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS).writeValueAsBytes(Map.of("variants",rows,"stock",stock,"taxonomy",reader.typeOptions(),"facets",reader.facets(),"referenceDescriptions",descriptions)));
    }
    private static String sha256(byte[] bytes)throws Exception{return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes));}
    static void verifyExpected(JsonNode expected,ChatService.Answer answer,ChatContracts.Session prior) {
        var n=answer.session().aiState().need();var state=answer.session().aiState();var result=answer.result();
        if(expected.has("intent"))assertThat(state.lastIntent().name()).isEqualTo(expected.get("intent").asText());
        if(expected.has("type"))assertThat(n.productType().name()).isEqualTo(expected.get("type").asText());
        if(expected.has("gender"))assertThat(n.gender().name()).isEqualTo(expected.get("gender").asText());
        if(expected.has("recipient"))assertThat(n.recipient()).isEqualTo(expected.get("recipient").asText());
        if(expected.has("purpose"))assertThat(n.purpose()).isEqualTo(expected.get("purpose").asText());
        if(expected.has("weather"))assertThat(n.weather()).isEqualTo(expected.get("weather").asText());
        if(expected.has("size"))assertThat(n.size()).isEqualTo(expected.get("size").asText());
        if(expected.has("color"))assertThat(AiCatalogTools.norm(n.color())).isEqualTo(AiCatalogTools.norm(expected.get("color").asText()));
        if(expected.has("brand"))assertThat(n.brand()).isEqualToIgnoringCase(expected.get("brand").asText());
        for(String field:List.of("min","max","outfitMax"))if(expected.has(field)) {
            var bound=field.equals("min")?n.minPrice():field.equals("max")?n.maxPrice():n.outfitMaxPrice();
            assertThat(bound).isNotNull();assertThat(bound.amount()).isEqualByComparingTo(expected.get(field).asText());
            if(expected.has(field+"Inclusive"))assertThat(bound.inclusive()).isEqualTo(expected.get(field+"Inclusive").asBoolean());
        }
        if(expected.path("noPrice").asBoolean()){assertThat(n.minPrice()).isNull();assertThat(n.maxPrice()).isNull();}
        if(expected.path("noMin").asBoolean())assertThat(n.minPrice()).isNull();
        if(expected.path("noMax").asBoolean())assertThat(n.maxPrice()).isNull();
        if(expected.path("noOutfitPrice").asBoolean()){assertThat(n.outfitMinPrice()).isNull();assertThat(n.outfitMaxPrice()).isNull();}
        if(expected.path("noSize").asBoolean())assertThat(n.size()).isNull();if(expected.path("noColor").asBoolean())assertThat(n.color()).isNull();if(expected.path("noBrand").asBoolean())assertThat(n.brand()).isNull();
        var profile=state.profiles().stream().filter(p->p.recipient().equals(n.recipient())).findFirst();
        if(expected.has("height"))assertThat(profile.orElseThrow().heightCm()).isEqualTo(expected.get("height").asDouble());
        if(expected.has("weight"))assertThat(profile.orElseThrow().weightKg()).isEqualTo(expected.get("weight").asDouble());
        if(expected.path("noHeight").asBoolean())assertThat(profile.orElseThrow().heightCm()).isNull();if(expected.path("noWeight").asBoolean())assertThat(profile.orElseThrow().weightKg()).isNull();
        if(expected.path("products").asBoolean())assertThat(result.products()).isNotEmpty();if(expected.path("noProducts").asBoolean())assertThat(result.products()).isEmpty();
        if(expected.path("fitting").asBoolean())assertThat(n.fittingQuestion()).isTrue();
        if(expected.has("negativeColor"))assertThat(n.negatives()).anyMatch(x->x.field()==Field.COLOR&&x.values().stream().anyMatch(v->AiCatalogTools.norm(v).equals(AiCatalogTools.norm(expected.get("negativeColor").asText()))));
        if(expected.path("negativeFit").asBoolean())assertThat(n.negatives()).anyMatch(x->x.field()==Field.FIT);
        if(expected.path("insufficient").asBoolean())assertThat(result.outcome()).isEqualTo(ChatContracts.Outcome.INSUFFICIENT_EVIDENCE);
        if(expected.path("conflict").asBoolean())assertThat(result.outcome()).isEqualTo(ChatContracts.Outcome.CONFLICT);
        if(expected.path("comparison").asBoolean())assertThat(state.lastResponse().comparisonPoints()).isNotEmpty();
        if(expected.path("outfit").asBoolean()) {assertThat(result.products()).hasSizeGreaterThanOrEqualTo(2);assertThat(state.lastResponse().outfitPlan()).isNotNull();}
        if(expected.has("anchorOrdinal")) {int ordinal=expected.get("anchorOrdinal").asInt()-1;assertThat(n.anchors()).contains(prior.aiState().views().getLast().products().get(ordinal));}
        if(expected.path("noRepeat").asBoolean())assertThat(result.products().stream().map(Variant->Variant.productId())).doesNotContainAnyElementsOf(prior.aiState()==null||prior.aiState().views().isEmpty()?List.of():prior.aiState().views().getLast().products());
        for(var entry:Map.of("noWarmthClaim",Attribute.WARMTH,"noWaterproofClaim",Attribute.WATERPROOF,"noStretchClaim",Attribute.STRETCH).entrySet())if(expected.path(entry.getKey()).asBoolean()) {
            assertThat(n.askedAttributes().contains(entry.getValue())||n.requiredAttributes().contains(entry.getValue())).isTrue();
            assertThat(result.reply()).contains("chưa có");
        }
        assertThat(result.reply()).doesNotContain("theo bộ lọc","Đã tìm trong danh mục","chat không giữ hàng","Shopee","Lazada","https://");
        assertThat(result.reply().chars().filter(c->c=='?').count()).isLessThanOrEqualTo(1);
    }
    static void validateTurn(JsonNode turn) {
        var expect=turn.path("expect");if(!turn.path("message").isTextual()||turn.path("message").asText().isBlank()||turn.path("message").asText().length()>2000||!expect.isObject()||expect.isEmpty())throw new IllegalArgumentException("Invalid turn/gold expectation");
        var allowed=Set.of("intent","type","gender","recipient","purpose","weather","size","color","brand","min","max","outfitMax","minInclusive","maxInclusive","height","weight","products","noProducts","noPrice","noMin","noMax","noOutfitPrice","noSize","noColor","noBrand","noHeight","noWeight","negativeColor","negativeFit","insufficient","conflict","fitting","comparison","outfit","anchorOrdinal","noRepeat","noWarmthClaim","noWaterproofClaim","noStretchClaim","noFabrication","atMostOneQuestion");
        expect.fieldNames().forEachRemaining(field->{if(!allowed.contains(field))throw new IllegalArgumentException("Unknown gold expectation: "+field);});
    }
}

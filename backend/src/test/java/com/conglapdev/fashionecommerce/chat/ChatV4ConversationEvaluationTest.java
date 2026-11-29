package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;
import static com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;
import com.conglapdev.fashionecommerce.shared.read.*;
import com.fasterxml.jackson.databind.*;
import java.math.BigDecimal;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;

/** Version-neutral IO scorer. The model oracle is fixed; production code never reads this corpus. */
class ChatV4ConversationEvaluationTest {
    final ObjectMapper json = new ObjectMapper().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    record Gold(Variant variant, String role, Set<String> purposes, boolean cold, boolean slim, boolean active) {}
    final List<Gold> gold = new ArrayList<>();
    ChatV4ConversationEvaluationTest() {
        add("male-shirt", "Áo sơ mi nam công sở", "male-shirts", Gender.MALE, "Trắng", 250000, "TOP", "WORK", false, false);
        add("male-polo", "Áo polo nam thanh lịch", "male-tees", Gender.MALE, "Đen", 240000, "TOP", "WORK", false, false);
        for (int i=0;i<13;i++) add("male-regular-"+i,"Áo sơ mi nam công sở mẫu "+i,"male-shirts",Gender.MALE,"Đen",300000+i*10000,"TOP","WORK",false,false);
        add("female-polo", "Áo polo nữ slim fit", "female-tees", Gender.FEMALE, "Đen", 174500, "TOP", "WORK", false, true);
        add("female-basic", "Áo nữ cổ vuông basic công sở", "female-tees", Gender.FEMALE, "Đen", 223100, "TOP", "WORK", false, false);
        add("female-white", "Áo nữ công sở trắng", "female-tees", Gender.FEMALE, "Trắng", 300000, "TOP", "WORK", false, false);
        add("female-loose", "Áo nữ form rộng công sở", "female-tees", Gender.FEMALE, "Đen", 400000, "TOP", "WORK", false, false);
        add("expensive-shirt", "Áo sơ mi nam công sở cao cấp", "male-shirts", Gender.MALE, "Trắng", 1440000, "TOP", "WORK", false, false);
        add("boundary-shirt", "Áo sơ mi nam công sở tròn một triệu", "male-shirts", Gender.MALE, "Đen", 1000000, "TOP", "WORK", false, false);
        add("tank", "Áo ba lỗ nam thể thao", "male-tees", Gender.MALE, "Đen", 99000, "TOP", "SPORT", false, false);
        add("hoodie", "Áo khoác nỉ nam oversize đi làm mùa đông", "male-tees", Gender.MALE, "Ghi", 800000, "TOP", "WORK", true, false);
        add("work-dress", "Váy nữ công sở", "dresses", Gender.FEMALE, "Đen", 450000, "DRESS", "WORK", false, false);
        add("party-dress", "Đầm nữ dự tiệc", "dresses", Gender.FEMALE, "Đỏ", 650000, "DRESS", "PARTY", false, false);
        add("pants", "Quần nữ công sở", "pants", Gender.FEMALE, "Đen", 300000, "PANTS", "WORK", false, false);
        add("briefs", "Quần lót nam boxer", "underwear", Gender.MALE, "Đen", 100000, "UNDERWEAR", "HOME", false, false);
    }
    void add(String key,String name,String category,Gender gender,String color,int price,String role,String purpose,boolean cold,boolean slim) {
        UUID p=UUID.nameUUIDFromBytes(key.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var v=new Variant(UUID.nameUUIDFromBytes((key+"-M").getBytes()),p,name,key,null,"M",color,new BigDecimal(price),
                key.equals("male-shirt")?"Cotton":null,BigDecimal.valueOf(4),category,categoryName(category),null,gender,List.of("M"));
        gold.add(new Gold(v,role,Set.of(purpose),cold,slim,true));
    }
    String categoryName(String c) { return switch(c) {
        case "male-shirts" -> "Áo sơ mi nam"; case "male-tees" -> "Áo thun nam"; case "female-tees" -> "Áo thun nữ";
        case "dresses" -> "Đầm nữ"; case "pants" -> "Quần nữ"; default -> "Đồ lót nam";
    }; }
    ChatCatalogReader catalog() {
        return new ChatCatalogReader() {
            public Facets facets() {
                var cats=gold.stream().map(g->g.variant.categorySlug()).distinct().map(c->new CategoryOption(c,categoryName(c),null)).toList();
                var stock=gold.stream().map(g->new StockOption(g.variant.categorySlug(),g.variant.gender(),List.of("M"),List.of(g.variant.color()))).distinct().toList();
                return new Facets(cats,List.of(),stock);
            }
            public List<Variant> search(Criteria c,List<UUID> variants,List<UUID> products,int limit,int offset) {
                return gold.stream().filter(Gold::active).map(Gold::variant)
                    .filter(v->variants==null||variants.contains(v.variantId())).filter(v->products==null||products.contains(v.productId()))
                    .filter(v->!c.excludedProductIds().contains(v.productId()))
                    .filter(v->c.gender()==null||v.gender()==c.gender()||v.gender()==Gender.UNISEX)
                    .filter(v->c.minPrice()==null||v.price().compareTo(c.minPrice())>=0).filter(v->c.maxPrice()==null||v.price().compareTo(c.maxPrice())<=0)
                    .filter(v->c.size()==null||fold(v.size()).equals(fold(c.size()))).filter(v->c.color()==null||fold(v.color()).equals(fold(c.color())))
                    .filter(v->c.brand()==null).filter(v->c.categorySlugs().isEmpty()||c.categorySlugs().contains(v.categorySlug()))
                    .filter(v->c.styles().isEmpty()||c.styles().contains(v.style()))
                    .filter(v->c.query()==null||Arrays.stream(fold(c.query()).split("\\s+")).allMatch(t->fold(v.name()+" "+v.categoryName()).contains(t)))
                    .skip(offset).limit(limit).toList();
            }
        };
    }
    static String fold(String s) { return java.text.Normalizer.normalize(Objects.toString(s,""),java.text.Normalizer.Form.NFD).replaceAll("\\p{M}","").replace('đ','d').toLowerCase(Locale.ROOT).trim(); }
    static boolean v4() { return Arrays.stream(UserNeed.class.getRecordComponents()).anyMatch(c->c.getName().equals("preferences")); }
    @Test void scoreDevelopmentAndHeldOutDialoguesAgainstIndependentGold() throws Exception {
        var report=new ArrayList<Map<String,Object>>();
        int violations=0, passed=0, speech=0;
        for (String split:List.of("development","holdout")) {
            var cases=json.readTree(getClass().getResourceAsStream("/chat-v4/"+split+".json"));
            for (var scenario:cases) {
                var oracle=new Oracle(scenario);
                var inventory=(ChatInventoryReader) ids->new HashSet<>(ids);
                var queries=new ChatQueryService(catalog(),inventory,(u,s)->List.of());
                var service=new LegacyChatService(oracle,queries,new ControlledChatRenderer());
                Session state=Session.empty(); Result last=null,first=null; String error=""; boolean intermediate=true;
                for(int turn=0;turn<scenario.path("turns").size();turn++) {
                    oracle.stage=turn;
                    String message=scenario.path("turns").get(turn).asText();
                    try {
                        var a=service.answer(null,new Request(UUID.randomUUID(),UUID.randomUUID(),message,null),state,ignored->{},()->false);
                        state=a.session(); last=a.result();
                        if(turn==0)first=last;
                        String group=scenario.path("group").asText();
                        if((group.equals("store")&&turn==0)||(group.equals("boundaries")&&turn==1))
                            intermediate &= last.suggestedActions().stream().anyMatch(x->x.id().equals("GENDER_MALE"))
                                    &&last.suggestedActions().stream().anyMatch(x->x.id().equals("GENDER_FEMALE"));
                        if(group.equals("availability")&&turn==0)intermediate &= !last.products().isEmpty();
                        if(group.equals("boundaries")&&turn==0)intermediate &= last.outcome().name().equals("NOT_CARRIED");
                        if(group.equals("reference")&&turn==1&&first!=null&&first.products().size()>=2)
                            intermediate &= last.products().size()==1&&last.products().getFirst().productId().equals(first.products().get(1).productId());
                        for(var product:last.products()) {
                            var item=gold.stream().filter(g->g.variant.variantId().equals(product.variantId())).findFirst();
                            if(item.isEmpty()||!item.get().active) violations++;
                            if(group.equals("negative") && turn>=1 && (fold(item.orElseThrow().variant.color()).contains("trang") || item.orElseThrow().slim)) violations++;
                            if(group.equals("budget")&&turn==1&&product.price().compareTo(new BigDecimal("1000000"))<=0)violations++;
                        }
                        String reply=fold(last.reply());
                        if (!reply.contains("theo bo loc")&&!reply.contains("da tim trong danh muc")&&!reply.contains("chat khong giu hang")
                                &&!reply.contains("cua hang khac")&&last.reply().length()<=650) speech++;
                    } catch(RuntimeException ex) { error=ex.getClass().getSimpleName(); break; }
                }
                boolean ok=error.isEmpty()&&intermediate&&last!=null&&matches(scenario.path("expected"),state,last);
                if(ok) passed++;
                report.add(Map.of("id",scenario.path("id").asText(),"split",split,"passed",ok,"errorType",error));
            }
        }
        var summary=new LinkedHashMap<String,Object>();
        summary.put("version",v4()?"v4":"v3"); summary.put("dialogues",report.size()); summary.put("turns",report.size()*3);
        summary.put("goalPassed",passed); summary.put("speechPassedTurns",speech); summary.put("hardViolations",violations);
        summary.put("evaluation","deterministic gold-model backend evaluation; not a human study or live-LLM benchmark"); summary.put("cases",report);
        Path output=Path.of("target/chat-v4-evaluation.json"); Files.createDirectories(output.getParent());
        Files.writeString(output,json.writerWithDefaultPrettyPrinter().writeValueAsString(summary));
        System.out.println("CHAT_DIALOGUE_SCORE version="+summary.get("version")+" goals="+passed+"/100 speech="+speech+"/300 hardViolations="+violations);
        assertThat(report).hasSize(100);
        if(v4()) { assertThat(violations).isZero(); assertThat(passed).as("independent dialogue goals; see target/chat-v4-evaluation.json").isEqualTo(100); }
    }
    boolean matches(JsonNode expected,Session session,Result last) {
        var state=json.valueToTree(session.userNeed());
        for(String key:List.of("productType","gender","purpose","minPrice","maxPrice")) if(expected.has(key)) {
            if(expected.get(key).isNull()) { if(!state.path(key).isNull()&&!state.path(key).isMissingNode()) return false; }
            else if(!fold(state.path(key).asText()).equals(fold(expected.get(key).asText()))) return false;
        }
        if(expected.has("weather")&&!state.path("preferences").path("seasonOrWeather").asText().equals(expected.get("weather").asText())) return false;
        if(expected.has("recipient")&&!state.path("preferences").path("recipient").asText().equals(expected.get("recipient").asText())) return false;
        if(expected.has("heightCm")&&state.path("bodyProfile").path("heightCm").asDouble()!=expected.get("heightCm").asDouble()) return false;
        if(expected.has("weightKg")&&expected.get("weightKg").isNull()&&!state.path("bodyProfile").path("weightKg").isNull()) return false;
        if(expected.has("negative")&&!state.path("preferences").path("negativeConstraints").toString().toLowerCase(Locale.ROOT).contains(expected.get("negative").asText().equals("WHITE")?"trang":expected.get("negative").asText().toLowerCase(Locale.ROOT))) return false;
        if(expected.has("responseType")) {
            String type=expected.get("responseType").asText();
            if(type.equals("COMPARE")&&(last.products().size()<2||!fold(last.reply()).matches(".*(re hon|cung gia).*"))) return false;
            if(type.equals("OUTFIT")&&(last.products().size()<2||last.products().stream().map(v->gold.stream().filter(g->g.variant.productId().equals(v.productId())).findFirst().orElseThrow().role).distinct().count()<2)) return false;
            if(type.equals("EXTERNAL_REQUEST")&&!last.products().isEmpty()) return false;
        }
        if(expected.has("maxTotal")&&last.products().stream().map(Variant::price).reduce(BigDecimal.ZERO,BigDecimal::add).compareTo(expected.get("maxTotal").decimalValue())>0) return false;
        return !last.products().isEmpty()||expected.path("maxProducts").asInt(-1)==0;
    }
    class Oracle implements LegacyChatModel {
        final JsonNode scenario; int stage;
        Oracle(JsonNode scenario) { this.scenario=scenario; }
        public Plan plan(Session session,String message,Facets facets) {
            String group=scenario.path("group").asText();
            var c=new LinkedHashMap<String,Object>(); c.put("query",null); c.put("size",null); c.put("color",null); c.put("brand",null);
            c.put("minPrice",null); c.put("maxPrice",null); c.put("gender",null); c.put("purpose",null);
            c.put("categorySlugs",List.of()); c.put("styles",List.of()); c.put("excludedProductIds",List.of());
            var prefs=new LinkedHashMap<String,Object>(); prefs.put("seasonOrWeather",null); prefs.put("fitOrStylePreference",null); prefs.put("negativeConstraints",List.of()); prefs.put("recipient",null); prefs.put("fittingQuestion",false); prefs.put("budgetScope",null);
            String type="SEARCH", intent=stage==0?"NEW_SEARCH":"REFINE", product=null;
            Map<String,Object> body=new LinkedHashMap<>(); body.put("heightCm",null);body.put("weightKg",null);
            List<String> clear=List.of();
            if(group.equals("store")) { if(stage==0)type="STORE_OVERVIEW";if(stage==1)c.put("gender","MALE");if(stage==2){product="áo";c.put("purpose","WORK");} }
            if(group.equals("availability")){ product=stage==0?"quần lót":null; if(stage==0)type="AVAILABILITY_CHECK";if(stage==1)c.put("gender","MALE");if(stage==2)c.put("color","Đen"); }
            if(group.equals("season")){if(stage==0){product="áo";c.put("gender","MALE");prefs.put("seasonOrWeather","COLD");}if(stage==1)c.put("maxPrice",1000000);if(stage==2)prefs.put("negativeConstraints",List.of("SLIM"));}
            if(group.equals("recipient")){if(stage==0){product="áo";c.put("gender","MALE");body.put("heightCm",175);body.put("weightKg",70);prefs.put("recipient","SELF");}if(stage==1){product="váy";c.put("gender","FEMALE");body.put("heightCm",160);prefs.put("recipient","GIRLFRIEND");intent="NEW_SEARCH";}if(stage==2)c.put("purpose","WORK");}
            if(group.equals("budget")){if(stage==0){product="áo";c.put("gender","MALE");c.put("purpose","WORK");c.put("maxPrice",500000);}if(stage==1)c.put("minPrice",1000000);if(stage==2){intent="CLEAR_FILTER";clear=List.of("BUDGET");}}
            if(group.equals("negative")){if(stage==0){product="áo";c.put("gender","FEMALE");c.put("purpose","WORK");}if(stage==1)prefs.put("negativeConstraints",List.of("SLIM","COLOR:trang"));if(stage==2)c.put("maxPrice",700000);}
            if(group.equals("reference")||group.equals("restore")){if(stage==0){product="áo";c.put("gender","MALE");c.put("purpose","WORK");}if(stage==1&&group.equals("restore")){product="váy";c.put("gender","FEMALE");c.put("purpose","PARTY");intent="NEW_SEARCH";}if(stage==2)type=group.equals("reference")?"COMPARE":"RESTORE";}
            if(group.equals("outfit")){if(stage==0){product="áo";c.put("gender","FEMALE");c.put("purpose","WORK");}else{type="OUTFIT";prefs.put("budgetScope","OUTFIT_TOTAL");if(stage==2)c.put("maxPrice",1000000);}}
            if(group.equals("boundaries"))type=stage==0?"OUTSIDE_CATALOG":stage==1?"STORE_OVERVIEW":"EXTERNAL_REQUEST";
            String desired=type;
            if(Arrays.stream(ResponseType.values()).noneMatch(v->v.name().equals(desired)))type="UNSUPPORTED";
            c.put("query",product);
            var payload=new LinkedHashMap<String,Object>();payload.put("responseType",type);payload.put("criteria",c);payload.put("productType",product);
            payload.put("adviceCodes",List.of());payload.put("questionCode","NONE");payload.put("turnIntent",intent);payload.put("clearFields",clear);payload.put("bodyProfile",body);payload.put("preferences",prefs);
            return json.convertValue(payload,Plan.class);
        }
        public Selection select(Plan plan,String message,List<Variant> candidates) { return new Selection(plan.responseType(),choose(candidates),List.of(),List.of(),QuestionCode.NONE); }
        public ToolStep next(Consultation context) {
            if(context.toolResults().isEmpty()||context.mustBroaden())return new ToolStep(ToolName.search_shop_variants,SearchPlan.broad(),List.of(),null);
            var ids=choose(context.candidates());
            var choices=ids.stream().map(id->new Choice(id,List.of(),List.of(new MatchedFact(FactField.PRICE,context.candidates().stream().filter(v->v.variantId().equals(id)).findFirst().orElseThrow().price().toPlainString())))).toList();
            return new ToolStep(ToolName.finish_consultation,null,List.of(),new ResponsePlan(choices,List.of(),choices.isEmpty()?Outcome.NO_EXACT_MATCH:Outcome.FOUND,QuestionCode.NONE,List.of()));
        }
        List<UUID> choose(List<Variant> candidates) {
            String group=scenario.path("group").asText();
            var selected=candidates.stream().filter(v->{
                Gold g=gold.stream().filter(x->x.variant.variantId().equals(v.variantId())).findFirst().orElseThrow();
                if(group.equals("season")&&!g.cold)return false;
                if(group.equals("negative")&&stage>=1&&(g.slim||fold(g.variant.color()).equals("trang")))return false;
                if(group.equals("availability")&&!g.role.equals("UNDERWEAR"))return false;
                if(Set.of("store","budget","negative","reference","outfit").contains(group)&&!g.purposes.contains("WORK"))return false;
                if(group.equals("recipient")&&stage==2&&!g.purposes.contains("WORK"))return false;
                if(group.equals("restore")&&!g.purposes.contains(stage==1?"PARTY":"WORK"))return false;
                return true;
            }).toList();
            if(group.equals("outfit")&&stage>=1){
                var result=new ArrayList<UUID>();
                selected.stream().filter(v->gold.stream().anyMatch(g->g.variant.variantId().equals(v.variantId())&&g.role.equals("TOP"))).findFirst().ifPresent(v->result.add(v.variantId()));
                selected.stream().filter(v->gold.stream().anyMatch(g->g.variant.variantId().equals(v.variantId())&&g.role.equals("PANTS"))).findFirst().ifPresent(v->result.add(v.variantId()));
                return result;
            }
            return selected.stream().limit(5).map(Variant::variantId).toList();
        }
    }
}

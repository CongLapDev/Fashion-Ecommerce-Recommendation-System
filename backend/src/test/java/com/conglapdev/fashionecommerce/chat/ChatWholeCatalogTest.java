package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import static org.assertj.core.api.Assertions.*;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class ChatWholeCatalogTest {
    private static CatalogQuery query(List<List<String>> required,List<String> excluded,List<String> preferred) {
        return new CatalogQuery("customer garment request",required,excluded,preferred,"m0");
    }
    private static State state(AiV5Fixture f,Need need,CatalogQuery query) {
        return new State(6,1,need,List.of(),List.of(),List.of(),List.of(),"NONE",Intent.SEARCH,null,false,query);
    }
    private static AiCatalogTools tools(AiV5Fixture f,State state) {return new AiCatalogTools(f.catalog,f.inventory,state,List.of());}
    private static Search search(){return new Search(List.of(),List.of(),null);}

    @Test void unregisteredGarmentAndNewCategoryAreSearchableWithoutAnyTypeMapping() {
        var f=new AiV5Fixture();var tank=f.add("tank","new-arrivals","Áo ba lỗ nam",Gender.MALE,"L","Đen",180000,null);
        var other=f.add("robe","sleepwear-2027","Áo choàng tắm nam",Gender.MALE,"L","Đen",180000,null);
        var t=tools(f,state(f,f.need(Map.of("productType",ProductType.TANK,"gender",Gender.MALE)),query(List.of(List.of("tank top","ba lo","sát nách")),List.of(),List.of())));
        var page=t.search(search());
        assertThat(page.products()).extracting(c->c.variant().productId()).containsExactly(tank.productId());
        assertThat(new AiFactGuard().verify(f.response(t,"tank"),t).products()).hasSize(1);
        var robe=tools(f,state(f,f.need(Map.of("productType",ProductType.OTHER,"gender",Gender.MALE)),query(List.of(List.of("áo choàng tắm","bathrobe")),List.of(),List.of())));
        assertThat(robe.search(search()).products()).extracting(c->c.variant().productId()).containsExactly(other.productId());
    }
    @Test void synonymsAreOrAndIndependentMandatoryFeaturesAreAndWithWordBoundaries() {
        var f=new AiV5Fixture();f.add("long","unmapped","Áo sát-nách linen",Gender.MALE,"M","Đen",150000,null);
        f.add("short","unmapped","Áo ba lỗ cotton",Gender.MALE,"M","Đen",150000,null);
        f.add("false","unmapped","Áo sát nácholine linen",Gender.MALE,"M","Đen",150000,null);
        var t=tools(f,state(f,Need.empty("SELF"),query(List.of(List.of("ba lỗ","sát nách"),List.of("linen")),List.of(),List.of())));
        assertThat(t.search(search()).products()).extracting(c->c.variant().slug()).containsExactly("long");
    }
    @Test void hardFiltersNegationAndStockStillApplyToUnknownGarments() {
        var f=new AiV5Fixture();
        f.add("ok","new","Áo ba lỗ nam trơn",Gender.MALE,"M","Đen",180000,null);
        f.add("female-tank","new","Áo ba lỗ nữ",Gender.FEMALE,"M","Đen",180000,null);
        f.add("wrong-size","new","Áo ba lỗ nam",Gender.MALE,"L","Đen",180000,null);
        f.add("wrong-color","new","Áo ba lỗ nam",Gender.MALE,"M","Đỏ",180000,null);
        f.add("too-expensive","new","Áo ba lỗ nam",Gender.MALE,"M","Đen",280000,null);
        f.add("printed","new","Áo ba lỗ nam in hình",Gender.MALE,"M","Đen",180000,null);
        var sold=f.add("sold","new","Áo ba lỗ nam",Gender.MALE,"M","Đen",180000,null);f.soldOut.add(sold.variantId());
        var inactive=f.add("inactive","new","Áo ba lỗ nam",Gender.MALE,"M","Đen",180000,null);f.inactive.add(inactive.productId());
        var n=f.need(Map.of("gender",Gender.MALE,"size","M","color","Đen","brand","HCL","maxPrice",new Bound(new java.math.BigDecimal(200000),true)));
        var t=tools(f,state(f,n,query(List.of(List.of("ba lỗ")),List.of("in hình"),List.of())));
        assertThat(t.search(search()).products()).extracting(c->c.variant().slug()).containsExactly("ok");
    }
    @Test void stylingPreferencesRankWithoutRemovingOtherwiseEligibleProducts() {
        var f=new AiV5Fixture();var office=f.add("office","new-women","Áo nữ đi làm lịch sự",Gender.FEMALE,"M","Đen",190000,null);
        var t=tools(f,state(f,f.need("gender",Gender.FEMALE),query(List.of(),List.of(),List.of("đi làm","lịch sự"))));
        var page=t.search(search());assertThat(page.eligibleProducts()).isEqualTo(3);
        assertThat(page.products().getFirst().variant().productId()).isEqualTo(office.productId());
    }
    @Test void absentShortsNeverBecomeLongPantsOrAnUnmappedTaxonomyError() {
        var f=new AiV5Fixture();var t=tools(f,state(f,f.need("gender",Gender.MALE),query(List.of(List.of("quần đùi","quần short","shorts")),List.of(),List.of())));
        var v=f.rows.get("pants");
        f.rows.put("pants",new Variant(v.variantId(),v.productId(),v.name(),v.slug(),v.imageUrl(),v.size(),v.color(),v.price(),v.material(),v.avgRating(),v.categorySlug(),v.categoryName(),v.style(),v.gender(),v.availableSizes(),List.of("shorts"),"Phối quần short với mẫu này",v.totalSold(),v.availableColors(),v.brandName()));
        var page=t.search(search());assertThat(page.products()).isEmpty();
        assertThat(page.emptyOutcome()).isEqualTo(ChatContracts.Outcome.NO_EXACT_MATCH);
        assertThat(page.continuation()).contains("do not repeat search");
    }
    @Test void freshGuardRejectsStockPriceAndTextChangesAfterSearch() {
        var f=new AiV5Fixture();var v=f.add("tank","new","Áo ba lỗ nam",Gender.MALE,"M","Đen",180000,null);
        var s=state(f,Need.empty("SELF"),query(List.of(List.of("ba lỗ")),List.of(),List.of()));
        var t=tools(f,s);t.search(search());f.soldOut.add(v.variantId());
        assertThatThrownBy(()->new AiFactGuard().verify(f.response(t,"tank"),t)).isInstanceOf(AiCatalogTools.StaleEvidenceException.class);
        f.soldOut.clear();var issued=tools(f,s);issued.search(search());var response=f.response(issued,"tank");f.reprice("tank","220000");
        assertThatThrownBy(()->new AiFactGuard().verify(response,issued)).isInstanceOf(AiCatalogTools.StaleEvidenceException.class);
        var before=tools(f,s);before.search(search());
        f.add("tank","new","Áo sơ mi nam",Gender.MALE,"M","Đen",220000,null);
        assertThatThrownBy(()->new AiFactGuard().verify(f.response(before,"tank"),before)).isInstanceOf(IllegalStateException.class);
    }
    @Test void moreSurvivesJsonSessionRoundTripAndExcludesShownProducts() throws Exception {
        var f=new AiV5Fixture();for(int i=0;i<5;i++)f.add("tank"+i,"unmapped","Áo ba lỗ nam "+i,Gender.MALE,"M","Đen",180000,null);
        var s=state(f,f.need("gender",Gender.MALE),query(List.of(List.of("ba lỗ","tank")),List.of(),List.of()));
        var first=tools(f,s).search(search());var shown=first.products().stream().map(c->c.variant().productId()).toList();
        var view=new View("v",s.need(),shown,List.of(),List.of(),search(),s.catalogQuery());
        var more=new State(6,2,s.need(),s.profiles(),List.of(view),s.provenance(),shown,"NONE",Intent.SEARCH,null,true,s.catalogQuery());
        var restored=f.json.readValue(f.json.writeValueAsBytes(more),State.class);
        var second=tools(f,restored).search(new Search(List.of("jeans"),List.of("wrong-category"),null));
        assertThat(second.products()).hasSize(2).allSatisfy(c->assertThat(c.variant().productId()).isNotIn(shown));
        assertThat(second.products()).allSatisfy(c->assertThat(c.variant().name()).contains("ba lỗ"));
    }
    @Test void querySourcesAreValidatedAndScalarRefinementsKeepAcceptedGarment() {
        var f=new AiV5Fixture();var reducer=new AiNeedReducer(f.json);String message="tìm áo ba lỗ nam";
        String source=ChatSources.forMessage(message).getFirst().sourceId();
        var q=new CatalogQuery(message,List.of(List.of("ba lỗ","tank top")),List.of(),List.of(),source);
        var p=new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(f.set(Field.GENDER,"MALE",message)),List.of(),null,List.of(),"NONE",List.of(),search(),q);
        var s=reducer.apply(State.empty(),p,message);assertThat(s.schemaVersion()).isEqualTo(6);
        var refined=reducer.apply(s,f.patch(s,Operation.REFINE,f.set(Field.MAX_PRICE,"300000","300000")),"300000");
        assertThat(refined.catalogQuery()).isEqualTo(q);assertThat(refined.need().gender()).isEqualTo(Gender.MALE);
        assertThatThrownBy(()->reducer.apply(s,f.patch(s,Operation.REFINE,f.set(Field.GENDER,"FEMALE","nữ")),"nữ"))
                .hasMessage("AUDIENCE_CHANGE_REQUIRES_COMPLETE_catalogQuery");
        var forged=new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(),List.of(),null,List.of(),"NONE",List.of(),search(),new CatalogQuery("x",List.of(),List.of(),List.of(),"fake-source"));
        assertThatThrownBy(()->reducer.apply(State.empty(),forged,message)).isInstanceOf(IllegalStateException.class);
    }
    @Test void legacySessionLoadsWithoutChangingItsHardConstraints() throws Exception {
        var f=new AiV5Fixture();var legacy=f.state(f.need(Map.of("productType",ProductType.SHIRT,"gender",Gender.MALE,"size","M")));
        var node=f.json.valueToTree(legacy);((com.fasterxml.jackson.databind.node.ObjectNode)node).remove("catalogQuery");
        var restored=f.json.treeToValue(node,State.class);assertThat(restored.catalogQuery()).isNull();
        assertThat(restored.need()).isEqualTo(legacy.need());
        assertThat(tools(f,restored).search(search()).products()).extracting(c->c.variant().slug()).containsExactly("shirt");
    }
    @Test void nativeBoundaryRequiresWholeCatalogPlanInsteadOfSilentlyFallingBackToEnumSearch() {
        var f=new AiV5Fixture();var patch=new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(),List.of(),null,List.of(),"NONE");
        var args=f.json.copy().setSerializationInclusion(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL).valueToTree(patch);
        assertThatThrownBy(()->ChatArgumentsValidator.validate("understand_turn",args))
                .hasMessageContaining("READY_NEW_SEARCH_REQUIRES_catalogQuery");
    }
    @Test void checkpointFallbackKeepsWholeCatalogQueryWithoutUnderstandingAgain() {
        var f=new AiV5Fixture();var tank=f.add("tank","new-collection","Áo sát nách nam",Gender.MALE,"M","Đen",180000,null);
        var q=new CatalogQuery("fixture",List.of(List.of("ba lỗ","sát nách")),List.of(),List.of(),ChatSources.forMessage("fixture").getFirst().sourceId());
        var patch=new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(f.set(Field.GENDER,"MALE","fixture")),List.of(),null,List.of(),"NONE",List.of(),new Search(List.of(),List.of("new-collection"),null),q);
        var closed=new java.util.concurrent.atomic.AtomicBoolean();var count=new java.util.concurrent.atomic.AtomicInteger();
        ChatModel primary=(input,c,d)->new ChatModel.NativeTurn(){
            public List<ChatModel.Call> next(List<String> allowed) {
                if(count.getAndIncrement()==0)return List.of(new ChatModel.Call("need","understand_turn",f.json.valueToTree(patch)));
                throw new ChatProviderException(503,ChatProviderException.Category.UNAVAILABLE,null);
            }
            public void respond(ChatModel.Call call,Object result){}
            public int remainingGenerations(){return 4;}
            public void close(){closed.set(true);}
        };
        ChatModel fallback=(input,c,d)->{
            assertThat(closed).isTrue();var data=f.json.valueToTree(input);
            assertThat(data.path("understoodByServer").asBoolean()).isTrue();
            assertThat(data.path("state").path("catalogQuery").path("requiredGroups").toString()).contains("sát nách");
            return new ChatModel.NativeTurn(){
                public List<ChatModel.Call> next(List<String> allowed) {
                    assertThat(allowed).doesNotContain("understand_turn");
                    var evidence=tools(f,state(f,f.need("gender",Gender.MALE),q));evidence.search(search());
                    return List.of(new ChatModel.Call("finish","finish_consultation",f.json.valueToTree(f.response(evidence,"tank"))));
                }
                public void respond(ChatModel.Call call,Object result){}
                public int remainingGenerations(){return 4;}
            };
        };
        try(var registry=new ChatProviderRegistry(List.of(new ChatProviderRegistry.Entry("gemini",primary,()->ProviderQuotaGuard.State.AVAILABLE),new ChatProviderRegistry.Entry("groq",fallback,()->ProviderQuotaGuard.State.AVAILABLE)))) {
            var service=new ChatService(registry,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(f.json),new AiFactGuard(),new AiVerifiedRenderer(),f.json);
            var answer=service.answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false);
            assertThat(answer.result().products()).extracting(Variant::productId).containsExactly(tank.productId());
            assertThat(answer.session().aiState().catalogQuery()).isEqualTo(q);assertThat(count).hasValue(2);
        }
    }
}

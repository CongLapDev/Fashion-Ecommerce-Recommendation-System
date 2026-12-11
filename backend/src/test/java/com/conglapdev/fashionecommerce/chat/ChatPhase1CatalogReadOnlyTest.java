package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import static org.assertj.core.api.Assertions.*;
import com.conglapdev.fashionecommerce.catalog.service.ChatCatalogAdapter;
import com.conglapdev.fashionecommerce.inventory.service.ChatInventoryAdapter;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/** Opt-in catalog comparison only: no AI client, Redis, write connection or application startup. */
@EnabledIfEnvironmentVariable(named="CHAT_PHASE1_CATALOG_READ",matches="true")
class ChatPhase1CatalogReadOnlyTest {
    record Case(String id,Gender gender,List<List<String>> groups,List<String> excluded,List<String> preferred) {}
    @Test void compareWholeCatalogQueryResultsWithIndependentReadOnlyCatalogEvidence() throws Exception {
        var env=System.getenv();var json=new ObjectMapper();
        var url="jdbc:postgresql://"+env.getOrDefault("DB_HOST","localhost")+":"+env.getOrDefault("DB_PORT","5432")+"/"+env.getOrDefault("DB_NAME","fashion_ecommerce_db")+"?options=-c%20default_transaction_read_only%3Don";
        var jdbc=new NamedParameterJdbcTemplate(new DriverManagerDataSource(url,env.getOrDefault("DB_USERNAME","fashion_user"),env.getOrDefault("DB_PASSWORD","changeme")));
        assertThat(jdbc.queryForObject("SHOW transaction_read_only",Map.of(),String.class)).isEqualTo("on");
        var reader=new ChatCatalogAdapter(jdbc);var inventory=new ChatInventoryAdapter(jdbc);
        var rows=scan(reader);var stock=inventory.availableVariants(rows.stream().map(Variant::variantId).toList());
        var before=json.writeValueAsBytes(rows);var cases=new ArrayList<Case>();
        cases.add(new Case("tank-male",Gender.MALE,List.of(List.of("áo ba lỗ","ba lỗ","tank top","sát nách")),List.of(),List.of()));
        cases.add(new Case("shorts-male",Gender.MALE,List.of(List.of("quần đùi","quần short","shorts")),List.of(),List.of()));
        cases.add(new Case("shorts-female",Gender.FEMALE,List.of(List.of("quần đùi","quần short","shorts")),List.of(),List.of()));
        cases.add(new Case("office-female",Gender.FEMALE,List.of(),List.of(),List.of("công sở","đi làm","lịch sự")));
        cases.add(new Case("jeans-female",Gender.FEMALE,List.of(List.of("quần jean","quần jeans","quần denim","quần bò")),List.of(),List.of()));
        cases.add(new Case("jeans-male",Gender.MALE,List.of(List.of("quần jean","quần jeans","quần denim","quần bò")),List.of(),List.of()));
        cases.add(new Case("tops-not-tank",Gender.MALE,List.of(List.of("áo")),List.of("ba lỗ","sát nách"),List.of("đi làm")));
        cases.add(new Case("long-sleeve-female",Gender.FEMALE,List.of(List.of("áo"),List.of("dài tay","tay dài","long sleeve")),List.of(),List.of()));
        for(String name:rows.stream().map(Variant::categoryName).distinct().toList())cases.add(new Case("category-"+cases.size(),null,List.of(List.of(name)),List.of(),List.of()));
        var reports=new ArrayList<Map<String,Object>>();
        for(var c:cases) {
            var text=new TextQuery(c.groups(),c.excluded());
            var expected=rows.stream().filter(v->stock.contains(v.variantId())&&(c.gender()==null||v.gender()==c.gender()||v.gender()==Gender.UNISEX)&&text.matches(v)).map(Variant::productId).collect(java.util.stream.Collectors.toSet());
            var values=json.convertValue(Need.empty("SELF"),Map.class);values.put("gender",c.gender());
            var need=json.convertValue(values,Need.class);
            var query=new CatalogQuery(c.id(),c.groups(),c.excluded(),c.preferred(),"read-only-fixture");
            var state=new State(6,1,need,List.of(),List.of(),List.of(),List.of(),"NONE",Intent.SEARCH,null,false,query);
            var tools=new AiCatalogTools(reader,inventory,state,List.of());var page=tools.search(new Search(List.of(),List.of(),null));
            assertThat(page.eligibleProducts()).as(c.id()).isEqualTo(expected.size());
            var actual=new HashSet<UUID>();int pages=0;
            while(true) {
                actual.addAll(page.products().stream().map(p->p.variant().productId()).toList());pages++;
                if(page.nextCursor()==null||pages>=20)break;
                page=tools.search(new Search(List.of(),List.of(),page.nextCursor()));
            }
            assertThat(actual).as(c.id()).isSubsetOf(expected);
            if(page.nextCursor()==null)assertThat(actual).as(c.id()).isEqualTo(expected);
            reports.add(Map.of("id",c.id(),"eligibleProducts",expected.size(),"checkedPages",pages,"checkedProducts",actual.size(),"passed",true));
        }
        assertThat(json.writeValueAsBytes(scan(reader))).isEqualTo(before);
        var afterStock=inventory.availableVariants(rows.stream().map(Variant::variantId).toList());assertThat(afterStock).isEqualTo(stock);
        var receipt=Map.of("readOnly",true,"aiRequests",0,"catalogProducts",rows.stream().map(Variant::productId).distinct().count(),"catalogVariants",rows.size(),"catalogUnchanged",true,"checks",reports);
        Files.writeString(Path.of("target/phase1-catalog-comparison.json"),json.writerWithDefaultPrettyPrinter().writeValueAsString(receipt));
    }
    private static List<Variant> scan(ChatCatalogAdapter reader) {
        var rows=new ArrayList<Variant>();
        for(int offset=0;offset<20000;offset+=200) {var page=reader.search(Criteria.empty(),null,null,200,offset);rows.addAll(page);if(page.size()<200)return rows;}
        throw new IllegalStateException("Catalog scan limit");
    }
}

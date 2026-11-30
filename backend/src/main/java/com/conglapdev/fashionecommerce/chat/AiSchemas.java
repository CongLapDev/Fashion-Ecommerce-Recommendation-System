package com.conglapdev.fashionecommerce.chat;

import java.lang.reflect.*;
import java.math.BigDecimal;
import java.util.*;
import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;

final class AiSchemas {
    private static final Map<Class<?>,Set<String>> REQUIRED=Map.ofEntries(
            Map.entry(Update.class,Set.of("field","op","value","source")),
            Map.entry(Negative.class,Set.of("field","operator","values","source")),
            Map.entry(Patch.class,Set.of("intent","operation","updates","negativeConstraints")),
            Map.entry(Choice.class,Set.of("variantId","reasonCodes","matchedFactIds")),
            Map.entry(Comparison.class,Set.of("leftVariantId","rightVariantId","operator","factIds")),
            Map.entry(OutfitItem.class,Set.of("variantId","role")),
            Map.entry(Outfit.class,Set.of("items","anchorProductIds")),
            Map.entry(Usage.class,Set.of("variantId","decision","rationaleCode","evidenceIds")),
            Map.entry(Response.class,Set.of("selectedChoices","outcome","nextQuestionCode")),
            Map.entry(Narrative.class,Set.of("text","productIds","factIds","referenceQuotes")),
            Map.entry(ReferenceQuote.class,Set.of("productId","quote")),
            Map.entry(TextRequirement.class,Set.of("key","anyOf","noneOf","strength","source")),
            Map.entry(Details.class,Set.of("productIds")));
    static final Map<String,Class<?>> TOOLS=Map.of("understand_turn",Patch.class,"browse_catalog_overview",Void.class,
            "search_products",Search.class,"get_product_details",Details.class,"finish_consultation",Response.class);
    static Map<String,Object> schema(Type type) {
        if(type instanceof ParameterizedType p)return Map.of("type","array","items",schema(p.getActualTypeArguments()[0]));
        Class<?> c=(Class<?>)type;
        if(c==Source.class)return Map.of("type","object","properties",Map.of("quotedText",Map.of("type","string")),"required",List.of("quotedText"),"additionalProperties",false);
        if(c==String.class||c==UUID.class||c==BigDecimal.class)return Map.of("type","string");
        if(c==boolean.class||c==Boolean.class)return Map.of("type","boolean");
        if(c==int.class||c==Integer.class||c==long.class||c==Long.class)return Map.of("type","integer");
        if(c.isEnum())return Map.of("type","string","enum",Arrays.stream(c.getEnumConstants()).map(Object::toString).toList());
        var fields=new LinkedHashMap<String,Object>();var required=new ArrayList<String>();
        if(c!=Void.class)for(var component:c.getRecordComponents()) {
            Object property=schema(component.getGenericType());
            if(c==Choice.class&&component.getName().equals("reasonCodes"))property=Map.of("type","array","items",schema(Reason.class),"maxItems",3);
            if(c==Response.class&&component.getName().equals("selectedChoices"))property=Map.of("type","array","items",schema(Choice.class),"maxItems",5);
            if(c==Update.class&&component.getName().equals("value"))property=Map.of("type","string","description","Canonical value for SET, required. Use an empty string for REMOVE.");
            if(c==Response.class&&component.getName().equals("narrative")) {
                var described=new LinkedHashMap<>((Map<String,Object>)property);
                described.put("description","Your natural Vietnamese reply grounded in current selected products and exact shop evidence. No external products or links. Required for normal successful consultation; omitted for controlled failure outcomes.");property=described;
            }
            if(c==Search.class&&component.getName().equals("keywords"))property=Map.of("type","array","items",Map.of("type","string"),"maxItems",12,"description","Discriminative garment features or complete phrases supporting the occasion: collar, polo, formal, basic, layering, etc. Use Vietnamese synonyms supported by shop text. Do not split a phrase into generic words or repeat already enforced type/gender.");
            if(c==Patch.class&&component.getName().equals("negativeConstraints")) {
                var described=new LinkedHashMap<>((Map<String,Object>)property);
                described.put("description","ADD exclusions here, not in updates. Each entry uses field COLOR/PRODUCT_TYPE/FIT, operator NOT_IN, canonical values and exact source quote.");property=described;
            }
            if(c==Choice.class&&component.getName().equals("matchedFactIds"))property=Map.of("type","array","items",Map.of("type","string"),"description","Copy this selected variant's CATEGORY and PRICE fact IDs. WORK_CATEGORY always requires its CATEGORY fact. Do not copy facts belonging to another variant.");
            if(c==Comparison.class&&component.getName().equals("factIds"))property=Map.of("type","array","items",Map.of("type","string"),"description","Cite the operator field for BOTH leftVariantId and rightVariantId. A PRICE comparison needs two PRICE fact IDs, not category facts.");
            if(component.getName().equals("comparator"))property=Map.of("type","string","enum",List.of("GT","GTE","LT","LTE"),"description","For SET price updates: duoi/less than = LT; tren/more than = GT; toi da/khong qua/at most = LTE; tu/it nhat/at least = GTE. Omit for non-price fields.");
            if(component.getName().equals("contentOrder"))property=Map.of("type","array","items",Map.of("type","string","enum",List.of("INTRO","REASONS","COMPARISON","OUTFIT","UNKNOWN","QUESTION")));
            if(component.getName().equals("questionCode")||component.getName().equals("nextQuestionCode"))property=Map.of("type","string","enum",Arrays.stream(ChatContracts.QuestionCode.values()).map(Enum::name).toList());
            if(component.getName().equals("suggestedActions"))property=Map.of("type","array","items",Map.of("type","string","enum",List.of("EXPAND_MORE","COMPARE","ASK_NEED","ASK_GENDER","ASK_SIZE","ASK_COLOR","ASK_BUDGET")));
            fields.put(component.getName(),property);
            if(component.getType().isPrimitive()||REQUIRED.getOrDefault(c,Set.of()).contains(component.getName()))required.add(component.getName());
        }
        var result=new LinkedHashMap<String,Object>();result.put("type","object");result.put("properties",fields);result.put("additionalProperties",false);
        if(!required.isEmpty())result.put("required",required);
        return result;
    }
    private AiSchemas() {}
}

package com.conglapdev.fashionecommerce.chat;

import java.lang.reflect.*;
import java.math.BigDecimal;
import java.util.*;
import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;

final class AiSchemas {
    private static final Map<String,Integer> ARRAY_LIMITS=Map.ofEntries(
            Map.entry("Patch.updates",24), Map.entry("Patch.negativeConstraints",12), Map.entry("Patch.outfitPieces",5),
            Map.entry("Patch.textRequirements",12), Map.entry("Negative.values",12), Map.entry("Reference.ordinals",5),
            Map.entry("TextRequirement.anyOf",8), Map.entry("TextRequirement.noneOf",8),
            Map.entry("Choice.reasonCodes",3), Map.entry("Choice.matchedFactIds",12), Map.entry("Comparison.factIds",6),
            Map.entry("Outfit.items",5), Map.entry("Outfit.anchorProductIds",5), Map.entry("Usage.evidenceIds",8),
            Map.entry("Narrative.productIds",5), Map.entry("Narrative.factIds",40), Map.entry("Narrative.referenceQuotes",12),
            Map.entry("Response.selectedChoices",5), Map.entry("Response.comparisonPoints",3), Map.entry("Response.usageAssessments",5),
            Map.entry("Response.unknowns",8), Map.entry("Response.suggestedActions",4), Map.entry("Response.contentOrder",6),
            Map.entry("Search.keywords",12), Map.entry("Search.categorySlugs",24), Map.entry("Details.productIds",6),
            Map.entry("CatalogQuery.requiredGroups",8),Map.entry("CatalogQuery.excludedPhrases",8),Map.entry("CatalogQuery.preferredPhrases",12));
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
            Map.entry(TextRequirement.class,Set.of("strength","source")),
            Map.entry(CatalogQuery.class,Set.of("text","requiredGroups","sourceId")),
            Map.entry(Details.class,Set.of("productIds")));
    static final Map<String,Class<?>> TOOLS=Map.of("understand_turn",Patch.class,"browse_catalog_overview",Void.class,
            "search_products",Search.class,"get_product_details",Details.class,"finish_consultation",Response.class);
    static Map<String,Object> schema(Type type) {
        if(type instanceof ParameterizedType p)return Map.of("type","array","items",schema(p.getActualTypeArguments()[0]));
        Class<?> c=(Class<?>)type;
        if(c==Source.class)return Map.of("type","object","properties",Map.of(
                "quotedText",Map.of("type","string","description","Exact substring of the CURRENT customer message, maximum 500 UTF-16 units. Omit when using sourceId."),
                "sourceId",Map.of("type","string","description","Copy one sourceId from currentMessageSources instead of rewriting its text. Omit quotedText.")),
                "anyOf",List.of(Map.of("required",List.of("sourceId")),Map.of("required",List.of("quotedText"))),"additionalProperties",false);
        if(c==String.class||c==UUID.class||c==BigDecimal.class)return Map.of("type","string");
        if(c==boolean.class||c==Boolean.class)return Map.of("type","boolean");
        if(c==int.class||c==Integer.class||c==long.class||c==Long.class)return Map.of("type","integer");
        if(c.isEnum())return Map.of("type","string","enum",Arrays.stream(c.getEnumConstants()).map(Object::toString).toList());
        var fields=new LinkedHashMap<String,Object>();var required=new ArrayList<String>();
        if(c!=Void.class)for(var component:c.getRecordComponents()) {
            Object property=schema(component.getGenericType());
            if(c==Patch.class&&component.getName().equals("catalogQuery")) {
                var described=new LinkedHashMap<>((Map<String,Object>)property);
                described.put("description","Whole-catalog query for a new shopping need, independent of product type codes. REQUIRED for a ready NEW_SEARCH. Omit on unchanged refinement/EXPAND_MORE. requiredGroups: AND groups, OR synonymous phrases within each. FIRST group identifies the garment in title/category; later groups constrain features in title/category/style/material/tags. Description mentions never prove garment identity. Use requiredGroups:[] for open-ended browsing, NEVER [[]]; each included inner group must contain at least one phrase. sourceId from the CURRENT message. excludedPhrases are explicit exclusions; preferredPhrases rank style/occasion without filtering.");property=described;
            }
            if(c==CatalogQuery.class&&component.getName().equals("requiredGroups"))property=Map.of("type","array","maxItems",8,"items",Map.of("type","array","minItems",1,"maxItems",8,"items",Map.of("type","string","minLength",1,"maxLength",120)));
            if(c==TextRequirement.class&&component.getName().equals("key"))property=Map.of("type","string","maxLength",120,"description","Optional. Copy an existing requirement key only when replacing that criterion. Omit for a new criterion: the server assigns its internal key.");
            if(c==TextRequirement.class&&Set.of("anyOf","noneOf").contains(component.getName()))property=Map.of("type","array","maxItems",8,"items",Map.of("type","string","minLength",1,"maxLength",120),"description","Optional whole phrases from shop text. REQUIRED needs at least one nonblank phrase across anyOf/noneOf. PREFERRED may omit phrases: the advisor assesses the sourced preference using actual candidate evidence.");
            if(c==Patch.class&&component.getName().equals("recipient"))property=Map.of("type","string","enum",List.of("SELF","GIRLFRIEND","BOYFRIEND","FATHER","MOTHER","OTHER"));
            if(c==Patch.class&&component.getName().equals("reference")) {
                var described=new LinkedHashMap<>((Map<String,Object>)property);described.put("description","Only for an explicit reference to displayed items. Omit for a new category search; never send an empty object.");property=described;
            }
            if(c==Patch.class&&component.getName().equals("searchPlan")) {
                var plan=new LinkedHashMap<>((Map<String,Object>)property);
                var props=new LinkedHashMap<>((Map<String,Object>)plan.get("properties"));props.remove("cursor");plan.put("properties",props);
                plan.put("description","For SEARCH/DISCOVER/AVAILABILITY_CHECK ready to shop: include keywords/categorySlugs for the first read. Backend enforces all hard constraints and returns the first page in this tool response, saving a generation. No cursor on an initial plan.");property=plan;
            }
            if(c==Search.class&&component.getName().equals("cursor"))property=Map.of("type","string","description","Copy the exact UUID nextCursor from this turn's prior page. Omit for the first search. Never send an empty string or the string null.");
            if(c==Patch.class&&component.getName().equals("expectedRevision"))property=Map.of("type","integer","description","Copy state.revision exactly as a JSON integer, not a string. Do not increment it.");
            if(c==Patch.class&&component.getName().equals("operation")) {
                var described=new LinkedHashMap<>((Map<String,Object>)property);
                described.put("description","NEW_SEARCH for a new product need; REFINE only with an explicit delta/reference/clarification. A first search must not be an empty REFINE.");property=described;
            }
            if(c==Choice.class&&component.getName().equals("reasonCodes"))property=Map.of("type","array","items",schema(Reason.class),"maxItems",3);
            if(c==Response.class&&component.getName().equals("selectedChoices"))property=Map.of("type","array","items",schema(Choice.class),"maxItems",5);
            if(c==Update.class&&component.getName().equals("value"))property=Map.of("type","string","description",ChatCanonicalValues.description());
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
            if(component.getName().equals("suggestedActions"))property=Map.of("type","array","items",Map.of("type","string","enum",List.of("EXPAND_MORE","COMPARE","ASK_NEED","ASK_GENDER","ASK_SIZE","ASK_COLOR","ASK_BUDGET","CONTACT_ADMIN")));
            if(property instanceof Map<?,?> array&&"array".equals(array.get("type"))) {
                var bounded=new LinkedHashMap<String,Object>();array.forEach((key,value)->bounded.put(key.toString(),value));
                bounded.put("maxItems",ARRAY_LIMITS.getOrDefault(c.getSimpleName()+"."+component.getName(),40));property=bounded;
            }
            fields.put(component.getName(),property);
            if(component.getType().isPrimitive()||REQUIRED.getOrDefault(c,Set.of()).contains(component.getName()))required.add(component.getName());
        }
        var result=new LinkedHashMap<String,Object>();result.put("type","object");result.put("properties",fields);result.put("additionalProperties",false);
        if(c==Update.class)result.put("anyOf",ChatCanonicalValues.alternatives());
        if(c==Reference.class)result.put("anyOf",java.util.stream.Stream.of("viewId","ordinal","ordinals","productId","variantId").map(key->Map.of("required",List.of(key))).toList());
        if(!required.isEmpty())result.put("required",required);
        return result;
    }
    private AiSchemas() {}
}

package com.conglapdev.fashionecommerce.chat;

final class ChatToolDefinitions {
    static boolean reasoningForPhase(Boolean enabled,java.util.List<String> allowed,AiChatTypes.Intent intent) {
        if(!Boolean.TRUE.equals(enabled))return false;
        if(allowed.equals(java.util.List.of("understand_turn")))return true;
        if(allowed.equals(java.util.List.of("search_products")))return false;
        return intent==null||java.util.Set.of(AiChatTypes.Intent.COMPARE,AiChatTypes.Intent.OUTFIT,AiChatTypes.Intent.RESTORE).contains(intent);
    }
    static AiChatTypes.Intent inputIntent(com.fasterxml.jackson.databind.JsonNode input) {
        try{return AiChatTypes.Intent.valueOf(input.path("state").path("lastIntent").asText());}
        catch(IllegalArgumentException unknown){return null;}
    }
    static java.util.Map<String,Object> parameters(String name,AiChatTypes.Intent intent) {
        var schema=AiSchemas.schema(AiSchemas.TOOLS.get(name));
        if(!name.equals("finish_consultation")||intent==null)return schema;
        var result=new java.util.LinkedHashMap<>(schema);
        @SuppressWarnings("unchecked") var properties=new java.util.LinkedHashMap<>((java.util.Map<String,Object>)schema.get("properties"));
        if(intent!=AiChatTypes.Intent.OUTFIT)properties.remove("outfitPlan");
        if(intent!=AiChatTypes.Intent.COMPARE)properties.remove("comparisonPoints");
        result.put("properties",properties);return result;
    }
    static java.util.Map<String,Object> parameters(String name,AiChatTypes.Intent intent,String provider) {
        var schema=parameters(name,intent);
        if(provider.equals("gemini"))return geminiSchema(schema,name);
        if(!provider.equals("groq"))return schema;
        schema=compactDescriptions(schema);
        if(name.equals("finish_consultation")) {
            var result=new java.util.LinkedHashMap<>(schema);
            @SuppressWarnings("unchecked") var fields=new java.util.LinkedHashMap<>((java.util.Map<String,Object>)schema.get("properties"));
            java.util.List.of("usageAssessments","unknowns","suggestedActions","contentOrder").forEach(fields::remove);
            result.put("properties",fields);return result;
        }
        if(!name.equals("understand_turn"))return schema;
        // Groq's tool decoder does not reliably merge parent requirements with conditional update branches.
        // Keep the full flat properties/required list and canonical vocabulary; runtime validation is unchanged.
        @SuppressWarnings("unchecked") var properties=(java.util.Map<String,Object>)schema.get("properties");
        @SuppressWarnings("unchecked") var updates=(java.util.Map<String,Object>)properties.get("updates");
        @SuppressWarnings("unchecked") var item=(java.util.Map<String,Object>)updates.get("items");
        var flat=new java.util.LinkedHashMap<>(item);flat.remove("anyOf");
        var list=new java.util.LinkedHashMap<>(updates);list.put("items",flat);
        var fields=new java.util.LinkedHashMap<>(properties);fields.put("updates",list);
        var result=new java.util.LinkedHashMap<>(schema);result.put("properties",fields);return result;
    }
    @SuppressWarnings("unchecked")
    private static java.util.Map<String,Object> geminiSchema(java.util.Map<String,Object> schema,String name) {
        var result=(java.util.Map<String,Object>)geminiNode(schema);
        if(name.equals("finish_consultation")) {
            var fields=new java.util.LinkedHashMap<>((java.util.Map<String,Object>)result.get("properties"));
            // Optional presentation metadata is derived by the server; it is not needed in the constrained grammar.
            for(var field:java.util.List.of("usageAssessments","unknowns","suggestedActions","contentOrder"))fields.remove(field);
            result=new java.util.LinkedHashMap<>(result);result.put("properties",fields);
        }
        return result;
    }
    private static Object geminiNode(Object node) {
        if(node instanceof java.util.Map<?,?> map) {
            var result=new java.util.LinkedHashMap<String,Object>();
            map.forEach((key,value)->{
                String field=key.toString();
                if(!java.util.Set.of("anyOf","oneOf","allOf","minItems","maxItems","minLength","maxLength","pattern","additionalProperties").contains(field))
                    result.put(field,geminiNode(value));
            });return result;
        }
        if(node instanceof java.util.List<?> list)return list.stream().map(ChatToolDefinitions::geminiNode).toList();
        return node;
    }
    @SuppressWarnings("unchecked")
    private static java.util.Map<String,Object> compactDescriptions(java.util.Map<String,Object> schema) {
        return (java.util.Map<String,Object>)compactSchema(schema,false);
    }
    private static Object compactSchema(Object value,boolean keepDescription) {
        if(value instanceof java.util.Map<?,?> map) {
            var result=new java.util.LinkedHashMap<String,Object>();
            map.forEach((key,child)->{
                String field=key.toString();
                if(field.equals("source")&&child instanceof java.util.Map<?,?> source&&source.get("properties") instanceof java.util.Map<?,?> properties&&properties.containsKey("sourceId"))
                    result.put(field,java.util.Map.of("type","object","properties",java.util.Map.of("sourceId",java.util.Map.of("type","string")),"required",java.util.List.of("sourceId"),"additionalProperties",false));
                else if(!field.equals("description")||keepDescription)
                    result.put(field,compactSchema(child,field.equals("value")));
            });return result;
        }
        if(value instanceof java.util.List<?> list)return list.stream().map(child->compactSchema(child,false)).toList();
        return value;
    }
    static AiChatTypes.Intent acceptedIntent(com.fasterxml.jackson.databind.JsonNode result) {
        if(!result.path("accepted").asBoolean(false))return null;
        try{return AiChatTypes.Intent.valueOf(result.path("state").path("intent").asText());}
        catch(IllegalArgumentException unknown){return null;}
    }
    static final String UNDERSTAND_GUIDANCE="\nFor this generation, emit exactly ONE understand_turn call containing all changes. "
            +"Copy expectedRevision from state.revision without incrementing. intent is the task, operation is the change. "
            +"Use NEW_SEARCH for a first product search, and REFINE only with an explicit delta, reference or clarification. "
            +"Ready NEW_SEARCH requires catalogQuery with garment synonym groups and a current sourceId; include searchPlan:{} for immediate evidence. "
            +"Prefer source.sourceId from the supplied currentMessageSources. Never use history IDs. "
            +"Copy only source:{sourceId:<ID>}, not the table entry's quotedText/start/end fields. "
            +"If using source.quotedText instead, copy exactly from the CURRENT message. "
            +"Use JSON integers for revision, canonical enum values and empty arrays for absent changes; omit unknown optional fields.";
    static String description(String name){return switch(name){case "understand_turn"->"Understand the current customer turn and propose an evidence-sourced typed need update.";case "browse_catalog_overview"->"Read this shop's real categories and supported types.";case "search_products"->"Read available shop products under server-owned immutable hard constraints; keywords rank, not exclude.";case "get_product_details"->"Read verified details by productId from search or displayed views. NEVER pass a variantId here.";default->"Finish with real product choices and natural Vietnamese narrative grounded in the issued evidence.";};}
    private ChatToolDefinitions() {}
}

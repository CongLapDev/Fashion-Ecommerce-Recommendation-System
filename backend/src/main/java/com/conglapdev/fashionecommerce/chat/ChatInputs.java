package com.conglapdev.fashionecommerce.chat;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

final class ChatInputs {
    static com.fasterxml.jackson.databind.JsonNode boundedContext(com.fasterxml.jackson.databind.JsonNode input) {
        var result=input.deepCopy();
        if(result.path("catalogFacets").path("categories").isArray())for(var category:result.path("catalogFacets").path("categories"))
            if(category instanceof com.fasterxml.jackson.databind.node.ObjectNode row)row.remove("parentSlug");
        if(result instanceof com.fasterxml.jackson.databind.node.ObjectNode root&&root.path("conversation").isArray()) {
            var original=root.path("conversation");var recent=root.putArray("conversation");
            for(int i=Math.max(0,original.size()-2);i<original.size();i++) {
                var message=original.get(i).deepCopy();
                if(message instanceof com.fasterxml.jackson.databind.node.ObjectNode row&&row.path("text").isTextual()) {
                    String text=row.path("text").asText();
                    if(text.length()>240) {
                        int end=Character.isHighSurrogate(text.charAt(239))?239:240;
                        row.put("text",text.substring(0,end));row.put("truncated",true);
                    }
                }
                recent.add(message);
            }
            root.put("conversationSemantics","RECENT_CONTEXT_ONLY_STATE_IS_AUTHORITATIVE");
        }
        if(result instanceof com.fasterxml.jackson.databind.node.ObjectNode root&&root.path("state").isObject()) {
            var state=(com.fasterxml.jackson.databind.node.ObjectNode)root.get("state");
            // Historical criteria remain server-owned for RESTORE. Only references are needed by the interpreter.
            int ordinal=0;
            if(state.path("views").isArray())for(var view:state.path("views"))if(view instanceof com.fasterxml.jackson.databind.node.ObjectNode row) {
                int nameLimit=++ordinal==state.path("views").size()?96:32;
                row.remove(java.util.List.of("need","catalogQuery","searchPlan","variants"));
                if(row.path("productRefs").isArray())for(var ref:row.path("productRefs"))if(ref instanceof com.fasterxml.jackson.databind.node.ObjectNode product) {
                    product.remove(java.util.List.of("productId","categoryName"));
                    if(product.path("name").isTextual()) {String text=product.path("name").asText();if(text.length()>nameLimit)product.put("name",text.substring(0,Character.isHighSurrogate(text.charAt(nameLimit-1))?nameLimit-1:nameLimit));}
                }
            }
            root.put("referenceSemantics","views.products and productRefs share ordinal order. Names may be truncated; clarify ambiguous references. Server retains complete views for RESTORE and variant verification");
        }
        return result;
    }
    static com.fasterxml.jackson.databind.JsonNode compactSnapshot(com.fasterxml.jackson.databind.JsonNode input) {
        var result=input.deepCopy();compact(result);return result;
    }
    private static void compact(com.fasterxml.jackson.databind.JsonNode node) {
        if(node.isObject()) {
            var fields=node.fields();
            while(fields.hasNext()) {
                var value=fields.next().getValue();compact(value);
                if(value.isNull()||((value.isArray()||value.isObject())&&value.isEmpty()))fields.remove();
            }
        } else if(node.isArray())node.forEach(ChatInputs::compact);
    }
    static Object payload(Object input) {
        if (!(input instanceof Map<?,?> values)) return input;
        var payload = new LinkedHashMap<Object,Object>(values);
        payload.remove("_turnId");
        payload.remove(ChatRetryWait.BUDGET_KEY);
        payload.remove("currentMessageSources");
        if(!Boolean.TRUE.equals(values.get("understoodByServer"))&&values.get("message") instanceof String message)
            payload.put("currentMessageSources",message.length()<=2000?ChatSources.forMessage(message):java.util.List.of());
        return payload;
    }
    static UUID turnId(Object input) {
        if (input instanceof Map<?,?> values && values.get("_turnId") instanceof UUID id) return id;
        return UUID.randomUUID();
    }
    private ChatInputs() {}
}

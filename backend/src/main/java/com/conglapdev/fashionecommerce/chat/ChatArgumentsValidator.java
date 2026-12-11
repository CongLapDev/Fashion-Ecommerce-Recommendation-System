package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import com.fasterxml.jackson.databind.JsonNode;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Pattern;

/** Checks raw provider arguments before Jackson can coerce values or fill missing primitives. */
final class ChatArgumentsValidator {
    private static final Pattern UUID_TEXT = Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
    private ChatArgumentsValidator() {}

    static void validate(String tool, JsonNode arguments) {
        Class<?> type = tool == null ? null : AiSchemas.TOOLS.get(tool);
        if (type == null) throw invalid("ARGUMENTS_UNKNOWN_TOOL");
        visit(arguments, AiSchemas.schema(type), type, "", 0, new Budget());
        if(type==Patch.class&&"NEW_SEARCH".equals(arguments.path("operation").asText())
                &&Set.of("SEARCH","AVAILABILITY_CHECK").contains(arguments.path("intent").asText())
                &&"NONE".equals(arguments.path("questionCode").asText("NONE"))&&!arguments.has("catalogQuery"))
            throw invalid("READY_NEW_SEARCH_REQUIRES_catalogQuery_WITH_GARMENT_PHRASE_GROUPS");
    }

    static JsonNode normalizeOptionalFinishNulls(String tool,JsonNode arguments) {
        if(!"finish_consultation".equals(tool)||!arguments.isObject())return arguments;
        var result=arguments.deepCopy();
        @SuppressWarnings("unchecked") var required=(Collection<String>)AiSchemas.schema(Response.class).get("required");
        var fields=result.fields();
        while(fields.hasNext()) {var field=fields.next();if(field.getValue().isNull()&&!required.contains(field.getKey())
                &&Arrays.stream(Response.class.getRecordComponents()).anyMatch(c->c.getName().equals(field.getKey())))fields.remove();}
        return result;
    }
    private static final class Budget { int nodes; int characters; }

    @SuppressWarnings("unchecked")
    private static void visit(JsonNode node, Map<String,Object> schema, Type javaType, String field, int depth, Budget budget) {
        if (depth > 12 || ++budget.nodes > 4096) throw invalid("ARGUMENTS_STRUCTURE_LIMIT");
        if (node == null || node.isNull()) throw invalid("ARGUMENTS_NULL_NOT_ALLOWED"+(field.isEmpty()?"":"_"+field.replaceAll("[^A-Za-z0-9]","_").toUpperCase(java.util.Locale.ROOT)));
        switch ((String) schema.get("type")) {
            case "object" -> {
                if (!node.isObject()) throw invalid("ARGUMENTS_EXPECTED_OBJECT");
                if (node.size() > 32) throw invalid("ARGUMENTS_OBJECT_LIMIT");
                var properties = (Map<String,Object>) schema.get("properties");
                for (String required : (Collection<String>) schema.getOrDefault("required", List.of()))
                    if (!node.has(required)) throw invalid(javaType==TextRequirement.class?"TEXT_REQUIREMENT_"+required.toUpperCase(Locale.ROOT)+"_REQUIRED":"ARGUMENTS_REQUIRED_PROPERTY_MISSING_"+(((Class<?>)javaType).getSimpleName()+"_"+required).toUpperCase(Locale.ROOT));
                Class<?> record = (Class<?>) javaType;
                var components = new HashMap<String,Type>();
                if (record.isRecord()) for (var component : record.getRecordComponents()) components.put(component.getName(), component.getGenericType());
                var fields = node.fields();
                while (fields.hasNext()) {
                    var entry = fields.next();
                    if (!properties.containsKey(entry.getKey())) throw invalid("ARGUMENTS_UNKNOWN_PROPERTY");
                    budget.characters += entry.getKey().length();
                    visit(entry.getValue(), (Map<String,Object>) properties.get(entry.getKey()), components.get(entry.getKey()),
                            record.getSimpleName()+"."+entry.getKey(), depth+1, budget);
                }
                if (record == Update.class) update(node);
                if(record==TextRequirement.class) {
                    if("REQUIRED".equals(node.path("strength").asText())&&node.path("anyOf").size()==0&&node.path("noneOf").size()==0)
                        throw invalid("REQUIRED_TEXT_REQUIREMENT_NEEDS_PHRASES");
                }
                if(record==Reference.class&&!java.util.stream.Stream.of("viewId","ordinal","productId","variantId").anyMatch(node::has)
                        &&(!node.has("ordinals")||node.get("ordinals").isEmpty()))throw invalid("ARGUMENTS_EMPTY_REFERENCE");
                if (record == Source.class) {
                    if(node.has("sourceId")==node.has("quotedText"))throw invalid("ARGUMENTS_SOURCE_REQUIRES_ID_OR_QUOTE");
                    if(node.has("sourceId")&&!ChatSources.validId(node.get("sourceId").textValue()))throw invalid("ARGUMENTS_INVALID_SOURCE_ID");
                }
            }
            case "array" -> {
                if (!node.isArray()) throw invalid("ARGUMENTS_EXPECTED_ARRAY_"+field.replaceAll("[^A-Za-z0-9]","_").toUpperCase(java.util.Locale.ROOT));
                int limit = Math.min(40, ((Number) schema.getOrDefault("maxItems",40)).intValue());
                if (node.size() > limit) throw invalid("ARGUMENTS_ARRAY_LIMIT_"+field.replaceAll("[^A-Za-z0-9]","_").toUpperCase(Locale.ROOT)+"_MAX_"+limit);
                if(node.size()<((Number)schema.getOrDefault("minItems",0)).intValue())throw invalid("ARGUMENTS_ARRAY_TOO_SHORT_"+field.replaceAll("[^A-Za-z0-9]","_").toUpperCase(Locale.ROOT));
                Type itemType = ((ParameterizedType) javaType).getActualTypeArguments()[0];
                for (var item : node) visit(item, (Map<String,Object>) schema.get("items"), itemType, field+"[]", depth+1, budget);
            }
            case "string" -> {
                if (!node.isTextual()) throw invalid("ARGUMENTS_EXPECTED_STRING");
                String value = node.textValue();
                int limit = field.equals("Narrative.text") ? 1800 : field.equals("CatalogQuery.text")?240:field.equals("Source.quotedText") ? 500
                        : field.equals("ReferenceQuote.quote") ? 2000 : 120;
                budget.characters += value.length();
                if (value.length() > limit || budget.characters > 65536) throw invalid("ARGUMENTS_TEXT_LIMIT");
                if(value.length()<((Number)schema.getOrDefault("minLength",0)).intValue()
                        ||schema.containsKey("minLength")&&value.isBlank())throw invalid("TEXT_REQUIREMENT_PHRASE_MUST_BE_NONBLANK_MAX_120");
                if (schema.containsKey("enum") && !((Collection<?>) schema.get("enum")).contains(value)) throw invalid("ARGUMENTS_INVALID_ENUM");
                if (javaType == UUID.class && !UUID_TEXT.matcher(value).matches()) throw invalid("ARGUMENTS_INVALID_UUID");
                if(field.equals("Search.cursor")&&!UUID_TEXT.matcher(value).matches())throw invalid("ARGUMENTS_INVALID_CURSOR");
                if (field.equals("Source.quotedText") && value.isBlank()) throw invalid("ARGUMENTS_SOURCE_QUOTE_REQUIRED");
            }
            case "integer" -> {
                if (!node.isIntegralNumber() || !node.canConvertToLong()) throw invalid("ARGUMENTS_EXPECTED_INTEGER");
                long value = node.longValue();
                if (field.equals("Patch.expectedRevision") && value < 0) throw invalid("ARGUMENTS_INVALID_REVISION");
                if ((field.equals("Reference.ordinal") || field.equals("Reference.ordinals[]") || field.equals("OutfitItem.quantity")) && (value < 1 || value > 5))
                    throw invalid("ARGUMENTS_INTEGER_RANGE");
                if (javaType == Integer.class || javaType == int.class)
                    if (!node.canConvertToInt()) throw invalid("ARGUMENTS_INTEGER_RANGE");
            }
            case "boolean" -> { if (!node.isBoolean()) throw invalid("ARGUMENTS_EXPECTED_BOOLEAN"); }
            default -> throw invalid("ARGUMENTS_UNSUPPORTED_SCHEMA");
        }
    }

    private static void update(JsonNode node) {
        String value = node.get("value").textValue();
        if (node.get("op").textValue().equals("REMOVE")) {
            if (!value.isEmpty()) throw invalid("ARGUMENTS_REMOVE_REQUIRES_EMPTY_VALUE");
            return;
        }
        if (value.isBlank()) throw invalid("ARGUMENTS_SET_REQUIRES_VALUE");
        String field = node.get("field").textValue();
        var canonical=ChatCanonicalValues.forField(field);
        if(canonical!=null&&!canonical.contains(value))throw invalid("ARGUMENTS_INVALID_CANONICAL_"+field);
        if (Set.of("MIN_PRICE","MAX_PRICE","OUTFIT_MIN_PRICE","OUTFIT_MAX_PRICE").contains(field)) {
            BigDecimal amount;
            try { amount = new BigDecimal(value); } catch (NumberFormatException bad) { throw invalid("ARGUMENTS_INVALID_BUDGET"); }
            if (amount.signum()<0 || amount.compareTo(new BigDecimal("1000000000"))>0 || amount.scale()>2) throw invalid("ARGUMENTS_INVALID_BUDGET");
            String comparator = node.path("comparator").asText();
            boolean lower = field.equals("MIN_PRICE") || field.equals("OUTFIT_MIN_PRICE");
            if (!(lower ? Set.of("GT","GTE") : Set.of("LT","LTE")).contains(comparator)) throw invalid("ARGUMENTS_INVALID_BUDGET_COMPARATOR");
        }
        if (field.equals("HEIGHT_CM") || field.equals("WEIGHT_KG")) {
            double number;
            try { number = Double.parseDouble(value); } catch (NumberFormatException bad) { throw invalid("ARGUMENTS_INVALID_MEASUREMENT"); }
            double min = field.equals("HEIGHT_CM") ? 50 : 10, max = field.equals("HEIGHT_CM") ? 250 : 400;
            if (!Double.isFinite(number) || number<min || number>max) throw invalid("ARGUMENTS_INVALID_MEASUREMENT");
        }
    }
}

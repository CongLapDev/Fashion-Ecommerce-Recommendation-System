package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import java.util.*;

/** The model sees the same finite field vocabulary that the backend validates. */
final class ChatCanonicalValues {
    private static final Map<Field,List<String>> VALUES=Map.ofEntries(
            Map.entry(Field.PRODUCT_TYPE,names(ProductType.values())),
            Map.entry(Field.GENDER,List.of("MALE","FEMALE","UNISEX","ALL")),
            Map.entry(Field.PURPOSE,List.of("WORK","HOME","SPORT","BEACH","PARTY","CASUAL")),
            Map.entry(Field.WEATHER,List.of("COLD","HOT","RAIN","ANY")),
            Map.entry(Field.FIT,List.of("LOOSE","SLIM","REGULAR")),
            Map.entry(Field.SORT,names(Sort.values())),Map.entry(Field.RESULT_SCOPE,names(ResultScope.values())),
            Map.entry(Field.REQUIRED_ATTRIBUTE,names(Attribute.values())),Map.entry(Field.ASKED_ATTRIBUTE,names(Attribute.values())));
    static List<String> forField(String field){return VALUES.get(Field.valueOf(field));}
    static String productTypeMeanings() {
        return "Garment meanings, not availability: TOP=áo/upper-body garments (broad); SHIRT=áo sơ mi/button-up; "
                +"TEE=áo thun; POLO=áo polo; TANK=áo ba lỗ; JACKET=áo khoác; SWEATER=áo len; "
                +"PANTS=quần (broad); JEANS=quần jean; CHINO=quần kaki; SHORTS=quần đùi/quần short; SKIRT=chân váy; DRESS=váy/đầm liền; "
                +"FOOTWEAR=giày dép (broad); ATHLETIC=giày thể thao; SANDAL=sandal; BELT=thắt lưng; UNDERWEAR=đồ lót. "
                +"Choose a subtype only when explicitly requested, never from an occasion alone. WORK does not imply SHIRT. ";
    }
    static List<Map<String,Object>> alternatives() {
        var alternatives=new ArrayList<Map<String,Object>>();var free=new ArrayList<String>();
        for(var field:Field.values()) {
            if(!VALUES.containsKey(field)){free.add(field.name());continue;}
            var values=new ArrayList<>(VALUES.get(field));values.add(""); // REMOVE, checked against op at runtime.
            alternatives.add(Map.of("type","object","required",List.of("field","op","value","source"),"properties",Map.of("field",Map.of("enum",List.of(field.name())),"op",Map.of("type","string","enum",List.of("SET","REMOVE")),"value",Map.of("enum",values))));
        }
        alternatives.add(Map.of("type","object","required",List.of("field","op","value","source"),"properties",Map.of("field",Map.of("enum",free),"op",Map.of("type","string","enum",List.of("SET","REMOVE")))));
        return List.copyOf(alternatives);
    }
    static String description() {
        var parts=new ArrayList<String>();
        for(var field:Field.values())if(VALUES.containsKey(field))parts.add(field+"="+String.join("/",VALUES.get(field)));
        return "SET canonical values by field: "+String.join("; ",parts)+". Prices are VND decimal strings. REMOVE uses an empty string. Do not invent synonyms for enum values.";
    }
    private static List<String> names(Enum<?>[] entries){return Arrays.stream(entries).map(Enum::name).toList();}
    private ChatCanonicalValues() {}
}

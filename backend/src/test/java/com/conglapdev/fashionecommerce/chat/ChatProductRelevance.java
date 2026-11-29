package com.conglapdev.fashionecommerce.chat;

import java.util.*;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;

/** Uses catalog text as retrieval evidence only. Customer claims still use verified DB fields. */
final class ChatProductRelevance {
    static String fold(String s) { return ChatConversationState.fold(s); }
    static String text(Variant v) {
        return fold(String.join(" ", Objects.toString(v.name(), ""), Objects.toString(v.categoryName(), ""),
                Objects.toString(v.style(), ""), Objects.toString(v.material(), ""), String.join(" ", v.tags()),
                Objects.toString(v.referenceDescription(), "")));
    }
    static String kind(Variant v) {
        String s = fold(v.name() + " " + Objects.toString(v.categoryName(), ""));
        if (fold(v.categoryName()).matches("^chan vay\\b.*")) return "SKIRT";
        if (fold(v.categoryName()).matches("^(?:dam|vay)\\b.*")) return "DRESS";
        if (s.matches(".*\\b(quan lot|ao lot|boxer|underwear|quan sip)\\b.*")) return "UNDERWEAR";
        if (s.matches(".*\\b(ao khoac|jacket|blazer|hoodie)\\b.*")) return "JACKET";
        if (s.matches(".*\\b(ao len|sweater|sweatshirt|ao ni)\\b.*")) return "SWEATER";
        if (s.matches(".*\\b(ba lo|3 lo|sat nach|tank)\\b.*")) return "TANK";
        if (s.matches(".*\\bpolo\\b.*")) return "POLO";
        if (s.matches(".*\\b(t-shirt|tee)\\b.*")) return "TOP";
        if (s.matches(".*\\b(so mi|shirt|blouse|ao kieu)\\b.*")) return "SHIRT";
        if (s.matches(".*\\b(chan vay|skirt)\\b.*")) return "SKIRT";
        if (s.matches(".*\\b(vay|dam|dress)\\b.*")) return "DRESS";
        if (s.matches(".*\\b(quan|pants|trousers|jeans)\\b.*")) return "PANTS";
        if (s.matches(".*\\b(giay|dep|shoes|sandal)\\b.*")) return "SHOES";
        if (s.matches(".*\\b(ao|tee|t-shirt)\\b.*")) return "TOP";
        return "ACCESSORY";
    }
    static String family(Variant v) {
        return switch (kind(v)) {
            case "JACKET", "SWEATER", "TANK", "POLO", "SHIRT", "TOP" -> "TOP";
            default -> kind(v);
        };
    }
    static boolean semanticType(String type) {
        return fold(type).matches("(ao|ao so mi|so mi|ao polo|polo|ao thun|ao phong|ao len|ao ni|ao khoac|ao am|ao lanh|quan|quan lot|do lot|ao lot|boxer|underwear|quan sip|quan jeans|quan kaki|vay|dam|chan vay|giay|dep)");
    }
    static boolean matchesType(UserNeed need, Variant v) {
        String t = fold(need.productType()), kind = kind(v), txt = text(v);
        if (t.isBlank()) return true;
        return switch (t) {
            case "ao", "ao am", "ao lanh" -> family(v).equals("TOP");
            case "ao so mi", "so mi" -> kind.equals("SHIRT");
            case "ao polo", "polo" -> kind.equals("POLO");
            case "ao thun", "ao phong" -> Set.of("TOP", "POLO").contains(kind);
            case "ao len", "ao ni" -> kind.equals("SWEATER");
            case "ao khoac" -> kind.equals("JACKET");
            case "do lot", "quan lot", "ao lot", "boxer", "underwear", "quan sip" -> kind.equals("UNDERWEAR");
            case "quan" -> kind.equals("PANTS");
            case "quan jeans" -> kind.equals("PANTS") && txt.contains("jean");
            case "quan kaki" -> kind.equals("PANTS") && txt.contains("kaki");
            case "vay" -> Set.of("DRESS", "SKIRT").contains(kind);
            case "dam" -> kind.equals("DRESS");
            case "chan vay" -> kind.equals("SKIRT");
            case "giay", "dep" -> kind.equals("SHOES");
            default -> !(t.startsWith("ao") && !family(v).equals("TOP")) && !(t.startsWith("quan") && !kind.equals("PANTS"));
        };
    }
    static boolean eligible(UserNeed need, Variant v) {
        if (!matchesType(need, v)) return false;
        var g = need.criteria().gender();
        if (g != null && v.gender() != g && v.gender() != Gender.UNISEX && !fold(v.name()).matches(".*\\bunisex\\b.*")) return false;
        String s = text(v), k = kind(v), title = fold(v.name());
        if (need.purpose() == Purpose.WORK && (Set.of("TANK", "UNDERWEAR").contains(k)
                || s.matches(".*\\b(crop top|croptop|hai day|2 day|do ngu|pajama|ao bong da)\\b.*"))) return false;
        if (need.purpose() == Purpose.WORK && k.equals("TOP") && !s.matches(".*\\b(cong so|di lam|van phong|office|formal|lich su|thanh lich|basic|thun tron|co vuong)\\b.*")
                && !fold(need.preferences().fitOrStylePreference()).equals("casual")) return false;
        if (need.preferences().seasonOrWeather() == Weather.COLD && (need.productType() != null || family(v).equals("TOP")) && (!Set.of("JACKET", "SWEATER").contains(k)
                && !s.matches(".*\\b(giu nhiet|giu am|long cuu|mua dong)\\b.*")
                || title.matches(".*\\b(hai day|2 day|sat nach|crop top|croptop|mong nhe)\\b.*"))) return false;
        if (need.preferences().seasonOrWeather() == Weather.HOT && (Set.of("SWEATER", "JACKET").contains(k)
                || title.matches(".*\\b(giu nhiet|long cuu|ao ni)\\b.*"))) return false;
        if (need.preferences().seasonOrWeather() == Weather.RAIN) return false; // no verified waterproof attribute in this catalog contract
        String style = fold(need.preferences().fitOrStylePreference());
        if (style.equals("loose") && !s.matches(".*\\b(oversize|form rong|dang rong|loose|rong rai)\\b.*")) return false;
        if (Set.of("slim", "slim fit", "dang om", "om").contains(style) && !s.matches(".*\\b(slim|body|dang om|form om|bo sat|om body)\\b.*")) return false;
        for (String negative : need.preferences().negativeConstraints()) {
            String n = fold(negative);
            if ((n.contains("slim") || n.contains("bo") || n.contains("om")) && s.matches(".*\\b(slim|body|dang om|form om|bo sat|om body)\\b.*")) return false;
            if ((n.contains("tank") || n.contains("ba lo") || n.contains("sat nach")) && k.equals("TANK")) return false;
            String color = n.startsWith("color:") ? n.substring(6) : n.equals("white") ? "trang" : "";
            if (!color.isBlank() && fold(v.color()).matches(".*\\b" + java.util.regex.Pattern.quote(color) + "\\b.*")) return false;
        }
        return true;
    }
    static int score(UserNeed need, Variant v) {
        String s = text(v), k = kind(v);
        int score = 0;
        if (need.purpose() == Purpose.WORK) {
            if (s.matches(".*\\b(cong so|di lam|van phong|office|formal|lich su|thanh lich)\\b.*")) score += 12;
            if (Set.of("SHIRT", "POLO", "JACKET").contains(k)) score += 10;
            if (k.equals("TOP")) score += 1;
        }
        if (need.purpose() == Purpose.HOME && s.matches(".*\\b(mac nha|do ngu|pajama|thoai mai)\\b.*")) score += 12;
        if (need.purpose() == Purpose.SPORT && s.matches(".*\\b(the thao|sport|gym|chay bo|coolmax)\\b.*")) score += 12;
        if (need.purpose() == Purpose.PARTY && s.matches(".*\\b(du tiec|tiec|party|dam|blazer|vest)\\b.*")) score += 12;
        if (need.purpose() == Purpose.BEACH && s.matches(".*\\b(di bien|beach|linen|ngan tay)\\b.*")) score += 12;
        if (need.preferences().seasonOrWeather() == Weather.COLD && Set.of("SWEATER", "JACKET").contains(k)) score += 15;
        if (need.preferences().seasonOrWeather() == Weather.HOT && s.matches(".*\\b(cotton|coolmax|ao thun|polo|linen)\\b.*")) score += 8;
        return score;
    }
}

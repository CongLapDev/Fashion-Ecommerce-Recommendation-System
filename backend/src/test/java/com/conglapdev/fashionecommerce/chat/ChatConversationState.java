package com.conglapdev.fashionecommerce.chat;

import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;
import java.util.*;
import java.util.regex.Pattern;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;

/** Applies typed model deltas to server-owned conversation state. */
final class ChatConversationState {
    record Resolved(Plan plan, boolean genderConfirmed, String searchMessage) {}

    static Resolved resolveNeed(Session previous, Plan proposed, String message, Facets facets) {
        var semantic = ChatV4State.prepare(previous, proposed, message);
        previous = semantic.previous(); proposed = semantic.proposal();
        var old = previous.userNeed().criteria();
        var cleanPrevious = new Session(old, previous.messages(), previous.products(), previous.actions(),
                previous.bodyProfile(), previous.genderConfirmed(), previous.shownProductIds(), previous.pendingQuestion(), previous.searchMessage());
        String text = fold(message);
        String type = proposed.productType();
        // Keep product semantics even when an earlier planner encoded them only in category slugs.
        var match = Pattern.compile("\\b(ao khoac|ao so mi|ao thun|ao phong|ao polo|ao lot|quan lot|do lot|do mac trong|boxer|underwear|quan sip|quan jeans|quan kaki|chan vay|ao|quan|vay|dam|giay|dep|tui|that lung)\\b").matcher(text);
        if (match.find() && (type == null || !text.contains(fold(type)) || fold(type).length() < match.group().length()))
            type = match.group().replace("ao phong", "ao thun");
        String positiveTypeText = text.replaceAll("\\b(?:khong|tranh|tru)(?: lay)? (?:do lot|boxer|underwear|quan lot|ao lot)\\b", "");
        if (positiveTypeText.matches(".*\\b(do lot|do mac trong|boxer|underwear|quan sip|quan lot|ao lot)\\b.*")) type = "quan lot";
        if (List.of("do lot", "do mac trong", "boxer", "underwear", "quan sip").contains(fold(type))) type = "quan lot";
        boolean broadClothing = text.matches(".*\\bquan ao\\b.*")
                || text.matches(".*\\b(do|trang phuc)\\b.*") && !match.reset().find();
        var c = proposed.criteria();
        boolean budgetOnly = budgetOnly(text);
        if (budgetOnly) { type = null; c = Criteria.empty(); }
        var delta = new Criteria(type, c.size(), c.color(), c.brand(), c.minPrice(), c.maxPrice(), c.gender(),
                List.of(), List.of(), List.of(), c.purpose());
        var responseType = budgetOnly && previous.criteria().specific() ? ResponseType.SEARCH : proposed.responseType();
        var clean = new Plan(responseType, delta, proposed.adviceCodes(), proposed.questionCode(),
                budgetOnly ? TurnIntent.REFINE : proposed.turnIntent(), budgetOnly ? List.of() : proposed.clearFields(), proposed.bodyProfile(), type, proposed.preferences());
        var resolved = resolve(cleanPrevious, clean, message, facets);
        var p = resolved.plan();
        var merged = p.criteria();
        if (broadClothing) merged = new Criteria(null, merged.size(), merged.color(), merged.brand(), merged.minPrice(), merged.maxPrice(),
                merged.gender(), List.of(), List.of(), merged.excludedProductIds(), merged.purpose());
        else merged = new Criteria(displayType(merged.query()), merged.size(), merged.color(), merged.brand(), merged.minPrice(), merged.maxPrice(),
                merged.gender(), List.of(), List.of(), merged.excludedProductIds(), merged.purpose());
        return new Resolved(new Plan(p.responseType(), merged, p.adviceCodes(), p.questionCode(), p.turnIntent(),
                p.clearFields(), p.bodyProfile(), merged.query(), proposed.preferences()), resolved.genderConfirmed(), resolved.searchMessage());
    }

    private static String displayType(String type) {
        if (type == null) return null;
        return switch (fold(type)) {
            case "ao" -> "áo"; case "ao khoac" -> "áo khoác"; case "ao so mi" -> "áo sơ mi";
            case "ao thun", "ao phong" -> "áo thun"; case "ao polo" -> "áo polo"; case "ao lot" -> "áo lót";
            case "quan" -> "quần"; case "quan lot" -> "quần lót"; case "quan jeans" -> "quần jeans"; case "quan kaki" -> "quần kaki";
            case "vay" -> "váy"; case "chan vay" -> "chân váy"; case "dam" -> "đầm"; case "giay" -> "giày";
            case "dep" -> "dép"; case "tui" -> "túi"; case "that lung" -> "thắt lưng"; default -> type;
        };
    }

    static Resolved resolve(Session previous, Plan proposed, String message, Facets facets) {
        String text = fold(message);
        TurnIntent intent = intent(proposed.turnIntent(), text, message, previous.pendingQuestion());
        Criteria old = previous.criteria(), delta = proposed.criteria();
        boolean fresh = intent == TurnIntent.NEW_SEARCH;
        boolean all = text.equals("tat ca") && previous.pendingQuestion() == QuestionCode.ASK_GENDER
                || text.matches(".*\\b(tat ca gioi tinh|tat ca doi tuong|ca nam va nu|nam va nu|nam lan nu|nam nu deu duoc)\\b.*");
        Gender explicitGender = gender(text);
        Gender gender = all ? null : explicitGender != null ? explicitGender : old.gender();
        boolean confirmed = previous.genderConfirmed() || gender != null || all;
        String query = choose(fresh ? null : old.query(), delta.query());
        String size = explicitSize(delta.size(), text) ? delta.size() : fresh ? null : old.size();
        String color = choose(fresh ? null : old.color(), fresh && !mentionsColor(message, delta.color()) ? null : delta.color());
        String brand = choose(fresh ? null : old.brand(), fresh && !contains(text, delta.brand()) ? null : delta.brand());
        boolean money = text.matches(".*(?:\\d[\\d.,]*\\s*(?:k|nghin|ngan|trieu|tr|vnd|dong)\\b|ngan sach|gia|duoi|tren|toi da|tu \\d).*" )
                || previous.pendingQuestion() == QuestionCode.ASK_BUDGET && text.matches(".*\\d.*");
        var explicitBudget = budget(text);
        boolean replaceBudget = money && (delta.minPrice() != null || delta.maxPrice() != null);
        var min = explicitBudget != null ? explicitBudget.min() : replaceBudget ? delta.minPrice() : fresh ? null : old.minPrice();
        var max = explicitBudget != null ? explicitBudget.max() : replaceBudget ? delta.maxPrice() : fresh ? null : old.maxPrice();
        List<String> categories = !delta.categorySlugs().isEmpty() ? delta.categorySlugs() : fresh ? List.of() : old.categorySlugs();
        List<String> styles = !delta.styles().isEmpty() ? delta.styles() : fresh ? List.of() : old.styles();
        Purpose purpose = delta.purpose() != null ? delta.purpose() : fresh ? null : old.purpose();
        boolean occasionMentioned = text.matches(".*\\b(di lam|cong so|van phong|lich su|trang trong|thanh lich|mac nha|o nha|the thao|di bien|du tiec)\\b.*");
        if (fresh && !occasionMentioned && facets.styles().stream().noneMatch(s -> contains(text, s))) { styles = List.of(); purpose = null; }
        if (text.matches(".*\\b(di lam|cong so|van phong)\\b.*")) purpose = Purpose.WORK;
        for (ClearField field : proposed.clearFields()) {
            switch (field) {
                case SIZE -> { if (!explicitSize(delta.size(), text)) size = null; }
                case COLOR -> { if (delta.color() == null) color = null; }
                case BRAND -> { if (delta.brand() == null) brand = null; }
                case BUDGET -> { if (explicitBudget == null && !replaceBudget) { min = null; max = null; } }
                case CATEGORY -> categories = List.of();
                case QUERY -> { if (delta.query() == null && intent == TurnIntent.CLEAR_FILTER) query = null; }
                case STYLES -> styles = List.of();
                case PURPOSE -> { if (delta.purpose() == null) purpose = null; }
            }
        }
        if (intent == TurnIntent.CLEAR_FILTER) {
            if (text.contains("mau")) color = null;
            if (text.contains("ngan sach") || text.contains("gia")) { min = null; max = null; }
            if (text.contains("size")) size = null;
            if (text.contains("thuong hieu")) brand = null;
        }
        categories = checkedCategories(categories, facets);
        for (String style : styles) if (facets.styles().stream().noneMatch(s -> fold(s).equals(fold(style))))
            throw new IllegalStateException("Unrecognized catalog style");
        query = cleanQuery(query, categories, facets, purpose);
        List<UUID> excluded = intent == TurnIntent.EXPAND_MORE ? previous.shownProductIds() : List.of();
        var criteria = new Criteria(query, size, color, brand, min, max, gender, categories, styles, excluded, purpose);
        BodyProfile body = body(proposed.clearFields().contains(ClearField.BODY_PROFILE) ? BodyProfile.empty() : previous.bodyProfile(), proposed.bodyProfile(), text);
        var type = proposed.responseType();
        // A misclassified greeting must not discard an explicit product request already understood by the server.
        boolean explicitShopping = text.matches(".*\\b(tim|muon mua|can mua|muon tim)\\b.*") && (query != null || purpose != null);
        if (explicitShopping && (type == ResponseType.GREETING || type == ResponseType.ASK
                && (proposed.questionCode() == QuestionCode.ASK_NEED || proposed.questionCode() == QuestionCode.NONE)))
            type = ResponseType.SEARCH;
        if (type != ResponseType.UNSUPPORTED && (intent == TurnIntent.EXPAND_MORE || intent == TurnIntent.CLEAR_FILTER)) type = ResponseType.SEARCH;
        QuestionCode question = proposed.questionCode();
        if (type != ResponseType.UNSUPPORTED && previous.pendingQuestion() == QuestionCode.ASK_GENDER && (explicitGender != null || all)) {
            type = ResponseType.SEARCH; question = QuestionCode.NONE;
        }
        boolean shopping = type == ResponseType.SEARCH || type == ResponseType.DISCOVER || type == ResponseType.OUTFIT
                || type == ResponseType.ASK && (query != null || !categories.isEmpty() || purpose != null);
        if (shopping && confirmed && type == ResponseType.ASK && (query != null || purpose != null)
                && List.of(QuestionCode.ASK_BUDGET, QuestionCode.ASK_COLOR, QuestionCode.ASK_SIZE).contains(question)) {
            type = ResponseType.SEARCH; question = QuestionCode.NONE;
        }
        if (shopping && !confirmed) {
            type = ResponseType.ASK; question = QuestionCode.ASK_GENDER;
        } else if ((type == ResponseType.SEARCH || type == ResponseType.DISCOVER || type == ResponseType.ASK) && confirmed && question == QuestionCode.ASK_GENDER) {
            type = ResponseType.SEARCH; question = QuestionCode.NONE;
        }
        String searchMessage = fresh || previous.searchMessage().isBlank() ? message : previous.searchMessage();
        return new Resolved(new Plan(type, criteria, proposed.adviceCodes(), question, intent, proposed.clearFields(), body), confirmed, searchMessage);
    }

    private record Budget(java.math.BigDecimal min, java.math.BigDecimal max) {}
    private static final Pattern BUDGET = Pattern.compile("\\b(tren|hon|tu|toi thieu|it nhat|duoi|toi da|khong qua)\\s+(\\d+(?:[.,]\\d+)*)\\s*(trieu|tr|nghin|ngan|k|dong|vnd)(?:\\s+(ruoi))?\\b");
    private static Budget budget(String text) {
        if (text.matches(".*\\b(?:den|toi)\\s+\\d.*")) return null;
        var match = BUDGET.matcher(text);
        java.math.BigDecimal min = null, max = null;
        while (match.find()) {
            var multiplier = switch (match.group(3)) {
                case "trieu", "tr" -> new java.math.BigDecimal("1000000");
                case "nghin", "ngan", "k" -> new java.math.BigDecimal("1000");
                default -> java.math.BigDecimal.ONE;
            };
            String digits = match.group(2);
            digits = digits.matches("\\d{1,3}(?:[.,]\\d{3})+") ? digits.replaceAll("[.,]", "") : digits.replace(',', '.');
            java.math.BigDecimal amount;
            try { amount = new java.math.BigDecimal(digits).multiply(multiplier); }
            catch (NumberFormatException invalid) { return null; }
            if (match.group(4) != null) amount = amount.add(multiplier.multiply(new java.math.BigDecimal("0.5")));
            if (List.of("duoi", "toi da", "khong qua").contains(match.group(1)))
                max = match.group(1).equals("duoi") ? amount.subtract(new java.math.BigDecimal("0.01")) : amount;
            else min = List.of("tren", "hon").contains(match.group(1)) ? amount.add(new java.math.BigDecimal("0.01")) : amount;
        }
        return min == null && max == null ? null : new Budget(min, max);
    }
    private static boolean budgetOnly(String text) {
        if (budget(text) == null) return false;
        return Set.of("", "ngan sach", "gia", "toi muon", "minh muon").contains(BUDGET.matcher(text).replaceFirst("").trim());
    }

    private static TurnIntent intent(TurnIntent model, String text, String raw, QuestionCode pending) {
        boolean colorsOnly = raw.toLowerCase(Locale.ROOT).contains("màu") && !raw.toLowerCase(Locale.ROOT).contains("mẫu");
        if (!colorsOnly && text.matches(".*\\b(nhieu mau hon|them mau|xem them|nhieu san pham hon)\\b.*")
                || raw.toLowerCase(Locale.ROOT).contains("mẫu khác")
                || text.contains("xem mau khac") && !raw.toLowerCase(Locale.ROOT).contains("màu")) return TurnIntent.EXPAND_MORE;
        if (text.matches(".*\\b(khong gioi han|bo loc|bo dieu kien|bat ky mau|mau nao cung duoc)\\b.*")) return TurnIntent.CLEAR_FILTER;
        if (pending == QuestionCode.ASK_GENDER && (gender(text) != null || text.equals("tat ca"))) return TurnIntent.REFINE;
        if (text.matches("^(?:toi muon |minh muon |hay |giup toi )?tim (?!.*\\b(?:re hon|mac hon|giu nguyen)\\b).*")) return TurnIntent.NEW_SEARCH;
        return model;
    }
    private static Gender gender(String text) {
        String value = text.replace("viet nam", "");
        if (value.matches(".*\\bunisex\\b.*")) return Gender.UNISEX;
        if (value.matches(".*\\b(nu|women|female)\\b.*")) return Gender.FEMALE;
        if (value.matches(".*\\b(nam|men|male)\\b.*")) return Gender.MALE;
        return null;
    }
    private static BodyProfile body(BodyProfile old, BodyProfile delta, String text) {
        boolean heightMentioned = text.matches(".*(?:\\d+m\\d+|\\d[\\d.,]*\\s*(?:cm|m)\\b|chieu cao|cao).*" );
        boolean weightMentioned = text.matches(".*(?:\\d[\\d.,]*\\s*(?:kg|ky)\\b|can nang|nang).*" );
        Double height = !heightMentioned || delta.heightCm() == null ? old.heightCm() : delta.heightCm();
        Double weight = !weightMentioned || delta.weightKg() == null ? old.weightKg() : delta.weightKg();
        var meter = Pattern.compile("\\b([12])m(\\d{1,2})\\b").matcher(text);
        var cm = Pattern.compile("\\b(\\d{2,3}(?:[.,]\\d+)?)\\s*cm\\b").matcher(text);
        var kg = Pattern.compile("\\b(\\d{2,3}(?:[.,]\\d+)?)\\s*(?:kg|ky)\\b").matcher(text);
        if (meter.find()) height = Double.parseDouble(meter.group(1)) * 100 + Double.parseDouble(meter.group(2)) * (meter.group(2).length() == 1 ? 10 : 1);
        if (cm.find()) height = Double.parseDouble(cm.group(1).replace(',', '.'));
        if (kg.find()) weight = Double.parseDouble(kg.group(1).replace(',', '.'));
        if (height != null && (!Double.isFinite(height) || height < 50 || height > 250)
                || weight != null && (!Double.isFinite(weight) || weight < 10 || weight > 400)) throw new IllegalStateException("Invalid body profile");
        return new BodyProfile(height, weight);
    }
    private static boolean explicitSize(String size, String text) {
        return size != null && !size.isBlank() && Pattern.compile("\\b" + Pattern.quote(fold(size)) + "\\b").matcher(text).find();
    }
    private static boolean mentionsColor(String message, String color) {
        String raw = message.toLowerCase(Locale.ROOT);
        return color != null && raw.contains(color.toLowerCase(Locale.ROOT))
                || raw.matches(".*\\b(trắng|đen|đỏ|xanh|vàng|hồng|tím|nâu|ghi|xám|be|cam|trang|den|vang|hong|nau|xam|white|black|red|blue|green)\\b.*");
    }
    private static boolean contains(String text, String value) { return value != null && !value.isBlank() && text.contains(fold(value)); }
    private static String choose(String old, String delta) { return delta == null || delta.isBlank() ? old : delta.trim(); }
    private static List<String> checkedCategories(List<String> requested, Facets facets) {
        var result = new LinkedHashSet<String>();
        var known = facets.categories().stream().map(CategoryOption::slug).toList();
        for (String slug : requested) {
            if (!known.contains(slug)) throw new IllegalStateException("Unrecognized category");
            result.add(slug);
        }
        boolean changed;
        do {
            changed = false;
            for (var category : facets.categories()) if (result.contains(category.parentSlug()) && result.add(category.slug())) changed = true;
        } while (changed);
        return List.copyOf(result);
    }
    private static String cleanQuery(String query, List<String> categories, Facets facets, Purpose purpose) {
        if (query == null) return null;
        String value = fold(query);
        if (purpose == Purpose.WORK) value = value.replaceAll("\\b(di lam|cong so|van phong)\\b", " ");
        value = value.replaceAll("\\b(nam|nu|unisex|tim|muon|cho|de|mac|toi)\\b", " ");
        Set<String> categoryWords = null;
        for (var category : facets.categories()) if (categories.contains(category.slug())) {
            var words = new HashSet<>(List.of(fold(category.name()).split("\\s+")));
            if (categoryWords == null) categoryWords = words; else categoryWords.retainAll(words);
        }
        Set<String> redundant = categoryWords == null ? Set.of() : categoryWords;
        value = Arrays.stream(value.trim().split("\\s+")).filter(t -> !redundant.contains(t)).collect(java.util.stream.Collectors.joining(" ")).trim();
        return value.isBlank() ? null : value;
    }
    static String fold(String value) {
        return java.text.Normalizer.normalize(value == null ? "" : value, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replace('đ','d').replace('Đ','d').toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }
}

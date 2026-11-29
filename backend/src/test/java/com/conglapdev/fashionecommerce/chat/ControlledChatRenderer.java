package com.conglapdev.fashionecommerce.chat;

import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.stereotype.Component;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;

/** Customer language composed only from approved meanings and verified shop records. */
@Component
public class ControlledChatRenderer {
    public record Context(Plan plan, Facets facets, boolean unavailable, Variant unavailableVariant, boolean exhausted) {}
    public Result render(UUID session, UUID turn, Plan plan, List<Variant> products, boolean unavailable) {
        return render(session, turn, products, new Context(plan, Facets.empty(), unavailable, null, false));
    }
    public Result render(UUID session, UUID turn, Plan plan, List<Variant> products, boolean unavailable, Variant sample) {
        return render(session, turn, products, new Context(plan, Facets.empty(), unavailable, sample, false));
    }
    public Result renderResponse(UUID session, UUID turn, Plan plan, Facets facets, ChatToolLoop.Answer answer) {
        var r = answer.response();
        if (r.outcome() == Outcome.NEED_CLARIFICATION) {
            var ask = new Plan(ResponseType.ASK, plan.criteria(), List.of(), r.nextQuestionCode(), plan.turnIntent(), List.of(),
                    plan.bodyProfile(), plan.productType(), plan.preferences());
            return render(session, turn, List.of(), new Context(ask, facets, false, null, false));
        }
        if (answer.products().isEmpty()) {
            String reply = missing(plan, r.outcome());
            return new Result(session, turn, reply, List.of(), recoveryActions(plan), r.outcome(), r.unknowns());
        }
        return render(session, turn, answer.products(), new Context(plan, facets, false, null, false));
    }
    public Result render(UUID session, UUID turn, List<Variant> products, Context context) {
        var plan = context.plan();
        String reply;
        List<Action> actions = List.of();
        Outcome outcome = Outcome.NEED_CLARIFICATION;
        switch (plan.responseType()) {
            case STORE_OVERVIEW -> {
                var names = context.facets().categories().stream()
                        .filter(c -> context.facets().stockOptions().stream().anyMatch(s -> c.slug().equals(s.categorySlug())))
                        .map(this::storeGroup).distinct().toList();
                reply = names.isEmpty() ? "Mình chưa lấy được thông tin mặt hàng đang có sẵn. Bạn muốn tìm loại trang phục nào?"
                        : "Shop hiện có " + String.join(", ", names) + ". Bạn muốn xem đồ nam hay nữ?";
                actions = genders();
            }
            case OUTSIDE_CATALOG -> { reply = "Shop chuyên về trang phục và phụ kiện thời trang hoàn chỉnh, không kinh doanh "
                    + (Set.of("vải may mặc", "máy tính/laptop", "điện thoại", "đồ điện tử").contains(Objects.toString(plan.productType(), "")) ? plan.productType() : "mặt hàng này") + "."; outcome = Outcome.NOT_CARRIED; }
            case EXTERNAL_REQUEST, UNSUPPORTED -> { reply = "Mình có thể giúp bạn chọn sản phẩm đang bán tại shop. Bạn muốn tìm loại trang phục nào?"; outcome = Outcome.UNSUPPORTED; }
            case COMPARE -> {
                outcome = products.size() >= 2 ? Outcome.FOUND : Outcome.NEED_CLARIFICATION;
                reply = compare(products);
                actions = List.of(new Action("ASK_NEED", "Tìm mẫu khác"));
            }
            case ADVICE -> reply = advice(plan);
            default -> {
                if (plan.responseType() == ResponseType.ASK || plan.responseType() == ResponseType.GREETING) {
                    reply = question(plan.questionCode());
                    actions = plan.questionCode() == QuestionCode.ASK_GENDER ? genders() : List.of();
                } else if (!products.isEmpty()) {
                    outcome = Outcome.FOUND;
                    reply = plan.responseType() == ResponseType.OUTFIT ? "Mình gợi ý phối những mẫu này với nhau. Tổng giá các mẫu là "
                            + money(products.stream().map(Variant::price).reduce(BigDecimal.ZERO, BigDecimal::add)) + "."
                            : "Mình tìm được " + count(products.size()) + " mẫu " + noun(plan.productType()) + gender(plan, products) + purpose(plan) + ".";
                    if (plan.preferences().fittingQuestion()) reply += " " + fitNotice();
                    actions = new ArrayList<>();
                    actions.add(new Action("EXPAND_MORE", "Xem thêm mẫu khác"));
                    if (products.size() >= 2) actions.add(new Action("COMPARE", "So sánh hai mẫu"));
                    actions.add(new Action("ASK_NEED", "Đổi nhu cầu"));
                } else {
                    outcome = context.exhausted() ? Outcome.EXHAUSTED : context.unavailable() ? Outcome.VARIANT_UNAVAILABLE : Outcome.NO_EXACT_MATCH;
                    reply = missing(plan, outcome);
                    actions = recoveryActions(plan);
                }
            }
        }
        var unknown = plan.preferences().fittingQuestion() ? List.of(Unknown.SIZE_CHART_MISSING) : List.<Unknown>of();
        return new Result(session, turn, reply, List.copyOf(products), List.copyOf(actions), outcome, unknown);
    }
    private String missing(Plan p, Outcome outcome) {
        String item = noun(p.productType());
        String gender = p.criteria().gender() == Gender.MALE ? " nam" : p.criteria().gender() == Gender.FEMALE ? " nữ" : "";
        if (outcome == Outcome.CONFLICT) return "Các điều kiện bạn vừa chọn đang mâu thuẫn với nhau. Bạn muốn điều chỉnh yêu cầu nào?";
        if (outcome == Outcome.ATTRIBUTE_UNKNOWN || p.preferences().seasonOrWeather() != null && p.preferences().seasonOrWeather() != Weather.ANY)
            return "Mình chưa tìm được " + item + gender + " có đủ thông tin để tư vấn cho "
                    + (p.preferences().seasonOrWeather() == Weather.COLD ? "mùa lạnh" : p.preferences().seasonOrWeather() == Weather.HOT ? "ngày nóng" : "nhu cầu này") + ".";
        if (outcome == Outcome.NOT_CARRIED)
            return "Hiện shop chưa có " + item + gender + " đúng loại bạn đang tìm.";
        if (outcome == Outcome.VARIANT_UNAVAILABLE)
            return "Mẫu bạn tìm hiện chưa còn lựa chọn đúng" + (p.criteria().size() == null ? " yêu cầu" : " size " + p.criteria().size()) + ". Bạn muốn xem lựa chọn khác không?";
        if (outcome == Outcome.EXHAUSTED) return "Mình chưa còn mẫu khác phù hợp để giới thiệu thêm. Bạn muốn đổi kiểu hay điều chỉnh ngân sách?";
        String price = p.criteria().minPrice() == null && p.criteria().maxPrice() == null ? ""
                : p.criteria().minPrice() != null && p.criteria().maxPrice() != null ? " có giá " + lower(p.criteria().minPrice()) + " và " + upper(p.criteria().maxPrice())
                : p.criteria().minPrice() != null ? " " + lower(p.criteria().minPrice()) : " " + upper(p.criteria().maxPrice());
        return "Mình chưa tìm thấy " + item + gender + price + " phù hợp với yêu cầu này. Bạn muốn điều chỉnh yêu cầu nào?";
    }
    private String compare(List<Variant> p) {
        if (p.size() < 2) return "Mình chưa có đủ hai mẫu để so sánh. Bạn muốn so sánh những mẫu nào?";
        Variant a = p.get(0), b = p.get(1);
        String price = a.price().compareTo(b.price()) == 0 ? "Hai mẫu có cùng giá " + money(a.price()) + "."
                : "Mẫu " + (a.price().compareTo(b.price()) < 0 ? "thứ nhất" : "thứ hai") + " rẻ hơn " + money(a.price().subtract(b.price()).abs()) + ".";
        return price + " Mẫu 1 còn size " + String.join(", ", a.availableSizes()) + "; mẫu 2 còn size " + String.join(", ", b.availableSizes()) + "."
                + (a.material() != null ? " Mẫu 1 có chất liệu " + a.material() + "." : "")
                + (b.material() != null ? " Mẫu 2 có chất liệu " + b.material() + "." : "");
    }
    private String question(QuestionCode q) {
        if (q == null) q = QuestionCode.ASK_NEED;
        return switch (q) {
            case ASK_GENDER -> "Bạn muốn tìm đồ nam, nữ hay xem tất cả?";
            case ASK_SIZE -> "Bạn muốn xem size nào? " + fitNotice();
            case ASK_BUDGET -> "Ngân sách bạn muốn dành cho một sản phẩm là bao nhiêu?";
            case ASK_COLOR -> "Bạn thích màu nào?";
            case ASK_REFERENCE -> "Bạn muốn nói đến mẫu nào trong các lựa chọn vừa xem?";
            case ASK_RECIPIENT -> "Bạn đang chọn đồ cho mình hay cho người khác?";
            case ASK_STYLE -> "Bạn thích kiểu dáng như thế nào?";
            default -> "Bạn đang tìm loại trang phục nào?";
        };
    }
    private List<Action> genders() { return List.of(new Action("GENDER_MALE", "Nam"), new Action("GENDER_FEMALE", "Nữ"), new Action("GENDER_ALL", "Tất cả")); }
    private List<Action> recoveryActions(Plan p) {
        var actions = new ArrayList<Action>();
        if (p.criteria().minPrice() != null || p.criteria().maxPrice() != null) actions.add(new Action("ASK_BUDGET", "Đổi ngân sách"));
        if (p.criteria().size() != null) actions.add(new Action("ASK_SIZE", "Đổi size"));
        if (p.criteria().color() != null) actions.add(new Action("ASK_COLOR", "Đổi màu"));
        actions.add(new Action("ASK_NEED", "Nhập lại nhu cầu"));
        return actions;
    }
    static String noun(String type) {
        return switch (ChatConversationState.fold(type)) {
            case "ao" -> "áo"; case "ao so mi", "so mi" -> "áo sơ mi"; case "ao thun", "ao phong" -> "áo thun";
            case "ao khoac", "ao am", "ao lanh" -> "áo khoác"; case "ao len", "ao ni" -> "áo len/nỉ";
            case "ao polo", "polo" -> "polo"; case "quan" -> "quần"; case "quan jeans" -> "quần jeans"; case "quan kaki" -> "quần kaki";
            case "vay", "dam" -> "váy/đầm"; case "chan vay" -> "chân váy"; case "giay", "dep" -> "giày/dép";
            case "do lot", "quan lot", "ao lot", "boxer", "underwear", "quan sip" -> "đồ lót";
            default -> "trang phục";
        };
    }
    private String count(int n) { return switch(n) { case 1 -> "một"; case 2 -> "hai"; case 3 -> "ba"; default -> Integer.toString(n); }; }
    private String storeGroup(CategoryOption c) {
        String s = ChatConversationState.fold(c.name());
        if (s.contains("so mi")) return "áo sơ mi";
        if (s.contains("ao thun")) return "áo thun";
        if (s.startsWith("ao")) return "các kiểu áo";
        if (s.startsWith("quan")) return "quần";
        if (s.contains("vay") || s.contains("dam")) return "váy/đầm";
        if (s.contains("giay") || s.contains("dep")) return "giày/dép";
        if (s.contains("phu kien") || s.contains("that lung")) return "phụ kiện";
        return c.name();
    }
    private String gender(Plan p, List<Variant> products) {
        if (products.stream().anyMatch(v -> v.gender() != null && p.criteria().gender() != null && v.gender() != p.criteria().gender() && v.gender() != Gender.UNISEX)) return "";
        return p.criteria().gender() == Gender.MALE ? " nam" : p.criteria().gender() == Gender.FEMALE ? " nữ" : "";
    }
    private String purpose(Plan p) {
        if (p.criteria().purpose() == null) return " để bạn tham khảo";
        return switch(p.criteria().purpose()) {
            case WORK -> " phù hợp để đi làm"; case HOME -> " để mặc nhà"; case SPORT -> " cho nhu cầu vận động";
            case BEACH -> " để đi biển"; case PARTY -> " để bạn cân nhắc khi đi tiệc";
        };
    }
    private String money(BigDecimal v) { return java.text.NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(v) + " ₫"; }
    private String lower(BigDecimal v) {
        return v.remainder(BigDecimal.ONE).compareTo(new BigDecimal("0.01")) == 0
                ? "trên " + money(v.subtract(new BigDecimal("0.01"))) : "từ " + money(v);
    }
    private String upper(BigDecimal v) {
        return v.remainder(BigDecimal.ONE).compareTo(new BigDecimal("0.99")) == 0
                ? "dưới " + money(v.add(new BigDecimal("0.01"))) : "không quá " + money(v);
    }
    private String fitNotice() { return "Shop chưa có bảng số đo chi tiết cho từng mẫu nên mình chưa xác nhận size vừa người."; }
    private String advice(Plan p) {
        if (p.adviceCodes().contains(AdviceCode.SIZE_GUIDE) || p.preferences().fittingQuestion()) return fitNotice();
        if (p.adviceCodes().contains(AdviceCode.COLOR_PAIRING)) return "Bạn có thể chọn một màu chủ đạo rồi phối với màu trung tính. Bạn muốn phối cùng mẫu nào trong shop?";
        return "Bạn muốn tư vấn chọn mẫu, phối đồ hay chọn size?";
    }
}

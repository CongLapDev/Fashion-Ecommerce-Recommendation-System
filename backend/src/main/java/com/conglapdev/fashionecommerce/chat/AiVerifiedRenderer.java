package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Variant;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class AiVerifiedRenderer {
    public ChatContracts.Result catalogChanged(ChatContracts.Request request) {
        return new ChatContracts.Result(request.sessionId(),request.turnId(),"Mẫu vừa xem đã thay đổi giá hoặc tình trạng hàng. Bạn muốn mình tìm lại không?",List.of(),List.of(new ChatContracts.Action("ASK_NEED","Đổi nhu cầu")),ChatContracts.Outcome.VARIANT_UNAVAILABLE,List.of());
    }
    public ChatContracts.Result render(ChatContracts.Request request,AiFactGuard.Verified verified) {
        var plan=verified.plan();var state=verified.state();var need=state.need();var products=verified.products();
        var parts=new ArrayList<String>();var actions=new ArrayList<ChatContracts.Action>();
        var sections=new LinkedHashMap<String,List<String>>();
        for(var section:List.of("INTRO","REASONS","COMPARISON","OUTFIT","UNKNOWN","QUESTION"))sections.put(section,new ArrayList<>());
        if(state.lastIntent()==Intent.STORE_OVERVIEW) {
            parts.add(verified.storeGroups().isEmpty()?"Mình chưa lấy được các nhóm hàng đang có sẵn. Bạn muốn tìm loại trang phục nào?":"Shop hiện có "+String.join(", ",verified.storeGroups().stream().map(AiVerifiedRenderer::noun).toList())+". Bạn muốn xem nhóm nào?");
        } else if(state.lastIntent()==Intent.OUTSIDE_CATALOG)parts.add("Shop chuyên về trang phục và phụ kiện thời trang, hiện không kinh doanh mặt hàng bạn vừa hỏi.");
        else if(state.lastIntent()==Intent.EXTERNAL_REQUEST)parts.add("Mình có thể giúp bạn chọn sản phẩm đang bán tại shop. Bạn muốn tìm loại trang phục nào?");
        else if(state.lastIntent()==Intent.GREETING)parts.add("Chào bạn! Bạn đang muốn tìm trang phục cho dịp nào?");
        else if(state.lastIntent()==Intent.ADVICE) {
            if(!need.askedAttributes().isEmpty()) {
                parts.add(attributeAnswer(products,need.askedAttributes().getFirst()));
            }else parts.add(need.fittingQuestion()?fitNotice():"Bạn có thể chọn một màu chủ đạo rồi phối cùng màu trung tính. Bạn muốn phối cùng mẫu nào trong shop?");
        }
        else if(!products.isEmpty()) {
            if(verified.outfitTotal()!=null) {
                sections.get("OUTFIT").add("Bạn có thể phối các món này thành một bộ. Tổng giá là "+money(verified.outfitTotal())+".");
                for(var item:plan.outfitPlan().items())if(item.quantity()>1)sections.get("OUTFIT").add("Mẫu "+(index(products,item.variantId())+1)+" trong bộ được lấy "+item.quantity()+" sản phẩm.");
            }
            else if(state.lastIntent()!=Intent.COMPARE)parts.add("Mình chọn được "+products.size()+" mẫu "+noun(need.productType())+("WORK".equals(need.purpose())?" để bạn cân nhắc mặc đi làm":" để bạn tham khảo")+".");
            sections.get("INTRO").addAll(parts);parts.clear();
            reasons(verified,sections.get("REASONS"));
            for(var comparison:plan.comparisonPoints()) {
                int left=index(products,comparison.leftVariantId()),right=index(products,comparison.rightVariantId());
                Variant a=products.get(left),b=products.get(right);
                sections.get("COMPARISON").add(switch(comparison.operator()) {
                    case PRICE -> a.price().compareTo(b.price())==0?"Mẫu "+(left+1)+" và mẫu "+(right+1)+" cùng có giá "+money(a.price())+".":"Mẫu "+(a.price().compareTo(b.price())<0?left+1:right+1)+" rẻ hơn mẫu "+(a.price().compareTo(b.price())<0?right+1:left+1)+" "+money(a.price().subtract(b.price()).abs())+".";
                    case SIZES -> "Mẫu "+(left+1)+" còn size "+sizes(a)+"; mẫu "+(right+1)+" còn size "+sizes(b)+".";
                    case COLORS -> "Mẫu "+(left+1)+" có màu "+String.join(", ",a.availableColors())+"; mẫu "+(right+1)+" có màu "+String.join(", ",b.availableColors())+".";
                    case MATERIAL -> "Chất liệu ghi nhận của mẫu "+(left+1)+" là "+a.material()+", mẫu "+(right+1)+" là "+b.material()+".";
                });
            }
            if(state.lastIntent()==Intent.COMPARE&&plan.comparisonPoints().isEmpty())sections.get("COMPARISON").add("Hai mẫu còn các lựa chọn size trên thẻ. Shop chưa có đủ dữ liệu chất liệu để đối chiếu thêm.");
            if(need.fittingQuestion())sections.get("UNKNOWN").add(fitNotice());
            if(!need.askedAttributes().isEmpty()&&!(need.fittingQuestion()&&Set.of(Attribute.FIT,Attribute.SIZE_CHART).contains(need.askedAttributes().getFirst())))sections.get("UNKNOWN").add(attributeAnswer(products,need.askedAttributes().getFirst()));
            if("COLD".equals(need.weather()))sections.get("UNKNOWN").add("Shop chưa có thông tin xác nhận khả năng giữ ấm của các mẫu này.");
            if(!"NONE".equals(Objects.toString(plan.nextQuestionCode(),"NONE")))sections.get("QUESTION").add(question(plan.nextQuestionCode()));
            // The model chooses presentation order; missing sections cannot hide verified caveats or totals.
            var order=new LinkedHashSet<>(plan.contentOrder());order.addAll(sections.keySet());
            order.forEach(section->parts.addAll(sections.get(section)));
            var proposed=plan.suggestedActions().isEmpty()?List.of("EXPAND_MORE","COMPARE"):plan.suggestedActions();
            for(var action:proposed) {
                if(action.equals("EXPAND_MORE")&&verified.moreAvailable())actions.add(new ChatContracts.Action(action,"Xem thêm mẫu khác"));
                else if(action.equals("COMPARE")&&products.size()>=2)actions.add(new ChatContracts.Action(action,"So sánh hai mẫu"));
                else if(Set.of("ASK_SIZE","ASK_COLOR","ASK_BUDGET").contains(action))actions.add(new ChatContracts.Action(action,switch(action){case "ASK_SIZE"->"Đổi size";case "ASK_COLOR"->"Đổi màu";default->"Đổi ngân sách";}));
            }
        } else {
            if(plan.outcome()==ChatContracts.Outcome.INSUFFICIENT_EVIDENCE&&!need.requiredAttributes().isEmpty())parts.add(attributeNotice(need.requiredAttributes().getFirst())+" Bạn muốn xem lựa chọn tham khảo không?");
            else parts.add(empty(plan));
        }
        if(products.isEmpty()&&plan.outcome()==ChatContracts.Outcome.NEED_CLARIFICATION&&!Set.of(Intent.GREETING,Intent.STORE_OVERVIEW,Intent.ADVICE).contains(state.lastIntent())) {
            parts.clear();parts.add(question(plan.nextQuestionCode()));
        }
        if("ASK_GENDER".equals(plan.nextQuestionCode()))actions.addAll(List.of(new ChatContracts.Action("GENDER_MALE","Nam"),new ChatContracts.Action("GENDER_FEMALE","Nữ"),new ChatContracts.Action("GENDER_ALL","Tất cả")));
        actions.add(new ChatContracts.Action("ASK_NEED","Đổi nhu cầu"));
        String reply=plan.narrative()==null?String.join(" ",parts.stream().distinct().toList()):plan.narrative().text();
        if(plan.narrative()!=null&&!sections.get("UNKNOWN").isEmpty())reply+=" "+String.join(" ",sections.get("UNKNOWN"));
        if(plan.narrative()!=null&&verified.outfitTotal()!=null)reply+=" Tổng giá cả bộ là "+money(verified.outfitTotal())+".";
        return new ChatContracts.Result(request.sessionId(),request.turnId(),reply,products,actions.stream().limit(4).toList(),plan.outcome(),List.of());
    }
    private void reasons(AiFactGuard.Verified v,List<String> parts) {
        if(!v.plan().comparisonPoints().isEmpty())return;
        if(v.products().size()>1&&v.products().stream().map(Variant::categorySlug).distinct().count()==1) {
            var prices=v.products().stream().map(Variant::price).sorted().toList();
            parts.add(prices.getFirst().compareTo(prices.getLast())==0?"Các mẫu này cùng có giá "+money(prices.getFirst())+".":"Các lựa chọn này có giá từ "+money(prices.getFirst())+" đến "+money(prices.getLast())+".");
            return;
        }
        int count=0;
        for(int i=0;i<v.plan().selectedChoices().size()&&count<2;i++) {
            var choice=v.plan().selectedChoices().get(i);var product=v.products().get(i);
            if(choice.reasonCodes().contains(Reason.WITHIN_BUDGET)&&!v.state().need().outfit())parts.add("Mẫu "+(i+1)+" có giá "+money(product.price())+", nằm trong ngân sách bạn chọn.");
            else if(choice.reasonCodes().contains(Reason.AVAILABLE_SIZE)&&v.state().need().size()!=null&&product.size()!=null)parts.add("Mẫu "+(i+1)+" còn size "+product.size()+" bạn chọn.");
            else parts.add("Mẫu "+(i+1)+" có giá "+money(product.price())+".");
            count++;
        }
    }
    private String empty(Response p){return switch(p.outcome()) {
        case NOT_CARRIED -> "Hiện shop chưa có đúng loại sản phẩm bạn đang tìm.";
        case VARIANT_UNAVAILABLE -> "Mẫu bạn tìm hiện không còn lựa chọn đúng size/màu yêu cầu. Bạn muốn xem lựa chọn khác không?";
        case INSUFFICIENT_EVIDENCE -> "Shop chưa có đủ thông tin xác nhận để chọn mẫu đáp ứng đầy đủ yêu cầu này. Bạn muốn xem lựa chọn tham khảo không?";
        case CONFLICT -> "Các điều kiện bạn chọn đang mâu thuẫn. Bạn muốn điều chỉnh điều kiện nào?";
        case EXHAUSTED -> "Mình chưa còn mẫu khác phù hợp để giới thiệu thêm. Bạn muốn đổi nhu cầu không?";
        default -> "Mình chưa tìm được mẫu đáp ứng đầy đủ yêu cầu của bạn. Bạn muốn điều chỉnh điều kiện nào?";
    };}
    public static String question(String code){return switch(Objects.toString(code,"ASK_NEED")) {
        case "ASK_GENDER"->"Bạn muốn xem đồ nam, nữ hay tất cả?";case "ASK_SIZE"->"Bạn muốn xem size nào?";
        case "ASK_BUDGET"->"Bạn muốn dành ngân sách bao nhiêu?";case "ASK_COLOR"->"Bạn thích màu nào?";
        case "ASK_REFERENCE"->"Bạn đang nhắc đến mẫu nào trong các lựa chọn vừa xem?";
        case "ASK_STYLE"->"Bạn thích kiểu dáng như thế nào?";case "ASK_RECIPIENT"->"Bạn đang chọn đồ cho mình hay cho ai?";
        default->"Bạn đang muốn tìm loại trang phục nào?";
    };}
    static String noun(ProductType type){return switch(type){case TOP->"áo";case SHIRT->"áo sơ mi";case TEE->"áo thun";case POLO->"áo polo";case TANK->"áo ba lỗ";case JACKET->"áo khoác";case SWEATER->"áo len/nỉ";case PANTS->"quần";case JEANS->"quần jeans";case CHINO->"quần kaki";case SKIRT->"chân váy";case DRESS->"đầm";case FOOTWEAR,ATHLETIC,SANDAL->"giày/dép";case BELT->"thắt lưng";case UNDERWEAR->"đồ lót";default->"trang phục";};}
    private static int index(List<Variant> products,UUID id){for(int i=0;i<products.size();i++)if(products.get(i).variantId().equals(id))return i;throw invalid();}
    private static String sizes(Variant p){return p.availableSizes().isEmpty()?"chưa có thông tin":String.join(", ",p.availableSizes());}
    private static String money(BigDecimal value){return NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(value)+" ₫";}
    private static String fitNotice(){return "Shop chưa có bảng số đo của mẫu này nên mình chưa xác nhận được size vừa bạn.";}
    private static String attributeAnswer(List<Variant> products,Attribute attribute){
        if(attribute!=Attribute.MATERIAL&&attribute!=Attribute.STYLE)return attributeNotice(attribute);
        var values=products.stream().map(p->attribute==Attribute.MATERIAL?p.material():p.style()).filter(Objects::nonNull).filter(s->!s.isBlank()).distinct().toList();
        return values.isEmpty()?attributeNotice(attribute):"Thông tin shop ghi nhận là "+String.join(", ",values)+".";
    }
    private static String attributeNotice(Attribute attribute){return "Shop chưa có thông tin xác nhận "+switch(attribute){case WATERPROOF->"khả năng chống nước";case STRETCH->"độ co giãn";case WARMTH->"khả năng giữ ấm";case MATERIAL->"chất liệu";case STYLE,FIT->"kiểu dáng và độ vừa";case SIZE_CHART->"bảng số đo";}+" của mẫu bạn hỏi.";}
}

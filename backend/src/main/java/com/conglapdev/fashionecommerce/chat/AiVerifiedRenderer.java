package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Variant;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class AiVerifiedRenderer {
    private static final String NEUTRAL_REPLY="Bạn có thể xem các mẫu đang còn hàng tại shop dưới đây.";
    public boolean isNeutral(ChatContracts.Result result){return NEUTRAL_REPLY.equals(result.reply());}
    public ChatContracts.Result renderNeutral(ChatContracts.Request request,AiFactGuard.Verified verified) {
        var actions=new ArrayList<ChatContracts.Action>();
        if(verified.moreAvailable())actions.add(new ChatContracts.Action("EXPAND_MORE","Xem thêm mẫu khác"));
        if(verified.products().size()>1)actions.add(new ChatContracts.Action("COMPARE","So sánh hai mẫu"));
        return new ChatContracts.Result(request.sessionId(),request.turnId(),NEUTRAL_REPLY,verified.products(),actions,verified.plan().outcome(),List.of());
    }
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
        else if(state.lastIntent()==Intent.SIZE_GUIDANCE)parts.add(sizeGuidance());
        else if(state.lastIntent()==Intent.ADVICE) {
            if(!need.askedAttributes().isEmpty()) {
                parts.add(need.askedAttributes().getFirst()==Attribute.SIZE_CHART&&need.anchors().isEmpty()
                        ?sizeGuidance():attributeAnswer(products,need.askedAttributes().getFirst()));
            }else parts.add(need.fittingQuestion()?fitNotice():"Bạn muốn mình tư vấn về cách chọn size, phối đồ hay thông tin của mẫu nào?");
        }
        else if(!products.isEmpty()) {
            if(verified.outfitTotal()!=null) {
                sections.get("OUTFIT").add("Bạn có thể phối các món này thành một bộ. Tổng giá là "+money(verified.outfitTotal())+".");
                for(var item:plan.outfitPlan().items())if(item.quantity()>1)sections.get("OUTFIT").add("Mẫu "+(index(products,item.variantId())+1)+" trong bộ được lấy "+item.quantity()+" sản phẩm.");
            }
            else if(state.lastIntent()!=Intent.COMPARE)parts.add("Mình chọn được "+products.size()+" mẫu "+(state.catalogQuery()==null?noun(need.productType()):"sản phẩm")+" để bạn tham khảo.");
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
        } else if(state.catalogQuery()!=null&&!verified.rejections().isEmpty()&&Set.of(ChatContracts.Outcome.NO_EXACT_MATCH,ChatContracts.Outcome.VARIANT_UNAVAILABLE,ChatContracts.Outcome.EXHAUSTED).contains(plan.outcome())) {
            parts.add(contextualEmpty(verified));
        } else {
            if(plan.outcome()==ChatContracts.Outcome.INSUFFICIENT_EVIDENCE&&!need.requiredAttributes().isEmpty())parts.add(attributeNotice(need.requiredAttributes().getFirst())+" Mình có thể tiếp tục giúp bạn chọn theo các thông tin khác đã có.");
            else parts.add(empty(plan));
            if(!Set.of(Intent.GREETING,Intent.STORE_OVERVIEW,Intent.ADVICE,Intent.OUTSIDE_CATALOG,Intent.EXTERNAL_REQUEST).contains(state.lastIntent())
                    &&plan.outcome()!=ChatContracts.Outcome.NEED_CLARIFICATION) {
                String followUp=Objects.toString(plan.nextQuestionCode(),"NONE");
                if(followUp.equals("NONE"))followUp=need.size()!=null?"ASK_SIZE":need.color()!=null?"ASK_COLOR":need.minPrice()!=null||need.maxPrice()!=null?"ASK_BUDGET":"ASK_STYLE";
                parts.add(question(followUp));
            }
        }
        if(products.isEmpty()&&plan.outcome()==ChatContracts.Outcome.NEED_CLARIFICATION&&!Set.of(Intent.GREETING,Intent.STORE_OVERVIEW,Intent.ADVICE,Intent.SIZE_GUIDANCE).contains(state.lastIntent())) {
            parts.clear();parts.add(question(plan.nextQuestionCode()));
        }
        if("ASK_GENDER".equals(plan.nextQuestionCode()))actions.addAll(List.of(new ChatContracts.Action("GENDER_MALE","Nam"),new ChatContracts.Action("GENDER_FEMALE","Nữ"),new ChatContracts.Action("GENDER_ALL","Tất cả")));
        if(plan.suggestedActions().contains("CONTACT_ADMIN")||products.isEmpty()&&Set.of(ChatContracts.Outcome.NO_EXACT_MATCH,ChatContracts.Outcome.INSUFFICIENT_EVIDENCE,ChatContracts.Outcome.EXHAUSTED,ChatContracts.Outcome.VARIANT_UNAVAILABLE,ChatContracts.Outcome.NOT_CARRIED).contains(plan.outcome()))
            actions.add(new ChatContracts.Action("CONTACT_ADMIN","Nhờ quản trị viên tư vấn"));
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
    private String contextualEmpty(AiFactGuard.Verified verified) {
        var counts=verified.rejections();var need=verified.state().need();
        if(counts.getOrDefault("ELIGIBLE",0L)>0)return "Mình chưa chọn được mẫu có thông tin đủ rõ cho nhu cầu vừa nêu. "+(need.minPrice()==null&&need.maxPrice()==null?"Bạn muốn mình ưu tiên trong khoảng giá nào?":"Bạn có muốn tham khảo thêm lựa chọn trong shop hoặc nhờ quản trị viên tư vấn không?");
        for(String stage:List.of("UNVERIFIED","OTHER_HARD_CONSTRAINT","CONTEXT","TEXT_REQUIREMENTS","STOCK","COLOR","SIZE","PRICE","BRAND","GENDER","EXCLUDED","GROUP_2_PLUS","GROUP_1"))if(counts.getOrDefault(stage,0L)>0)return switch(stage) {
            case "COLOR" -> "Mình chưa tìm được mẫu vừa còn hàng vừa đáp ứng các yêu cầu cùng màu bạn chọn. Bạn có muốn đổi màu để mình tìm tiếp không?";
            case "SIZE" -> "Mình chưa tìm được lựa chọn còn hàng đáp ứng size và các yêu cầu vừa nêu. Bạn có muốn xem mẫu khác cùng loại hoặc nhờ quản trị viên kiểm tra thêm không?";
            case "PRICE" -> "Mình chưa tìm được mẫu còn hàng đáp ứng đồng thời nhu cầu và khoảng giá bạn chọn. Bạn có muốn điều chỉnh ngân sách để mình tìm tiếp không?";
            case "STOCK" -> "Các lựa chọn đáp ứng yêu cầu mình vừa tìm hiện chưa còn hàng. Bạn có muốn tham khảo lựa chọn khác trong shop không?";
            case "CONTEXT" -> "Mình chưa tìm thêm được mẫu mới đáp ứng yêu cầu vừa nêu. Bạn muốn cân nhắc lại các mẫu đã xem hay nhờ quản trị viên tư vấn thêm?";
            case "GROUP_1" -> "Mình chưa tìm thấy mẫu thuộc loại bạn đang hỏi trong shop. Bạn muốn tham khảo nhóm hàng khác hay nhờ quản trị viên tư vấn?";
            default -> "Mình chưa tìm được mẫu đáp ứng đầy đủ các đặc điểm bạn vừa nêu. Bạn có muốn giữ loại trang phục này và điều chỉnh một điều kiện để tìm tiếp không?";
        };
        return "Mình chưa tìm được lựa chọn phù hợp đang còn hàng. Bạn có muốn nhờ quản trị viên kiểm tra thêm không?";
    }
    private String empty(Response p){return switch(p.outcome()) {
        case NOT_CARRIED -> "Hiện shop chưa có đúng loại sản phẩm bạn đang tìm.";
        case VARIANT_UNAVAILABLE -> "Mình chưa tìm được lựa chọn đang còn hàng đáp ứng đúng yêu cầu này.";
        case INSUFFICIENT_EVIDENCE -> "Mình chưa xác nhận được đặc điểm bạn cần từ thông tin sản phẩm hiện có. Mình có thể giúp bạn cân nhắc theo kiểu dáng hoặc nhu cầu mặc.";
        case CONFLICT -> "Các điều kiện bạn chọn đang mâu thuẫn. Bạn muốn điều chỉnh điều kiện nào?";
        case EXHAUSTED -> "Mình đã giới thiệu hết các mẫu đang tìm được theo yêu cầu này. Mình vẫn có thể giúp bạn so sánh các mẫu vừa xem.";
        default -> "Mình chưa tìm được mẫu khớp đầy đủ yêu cầu này. Mình sẽ cùng bạn tìm lựa chọn khác trong shop.";
    };}
    public static String question(String code){return switch(Objects.toString(code,"ASK_NEED")) {
        case "ASK_GENDER"->"Bạn muốn xem đồ nam, nữ hay tất cả?";case "ASK_SIZE"->"Bạn muốn xem size nào?";
        case "ASK_BUDGET"->"Bạn muốn dành ngân sách bao nhiêu?";case "ASK_COLOR"->"Bạn thích màu nào?";
        case "ASK_REFERENCE"->"Bạn đang nhắc đến mẫu nào trong các lựa chọn vừa xem?";
        case "ASK_STYLE"->"Bạn thích kiểu dáng như thế nào?";case "ASK_RECIPIENT"->"Bạn đang chọn đồ cho mình hay cho ai?";
        default->"Bạn đang muốn tìm loại trang phục nào?";
    };}
    static String noun(ProductType type){return switch(type){case TOP->"áo";case SHIRT->"áo sơ mi";case TEE->"áo thun";case POLO->"áo polo";case TANK->"áo ba lỗ";case JACKET->"áo khoác";case SWEATER->"áo len/nỉ";case PANTS->"quần";case JEANS->"quần jeans";case CHINO->"quần kaki";case SHORTS->"quần đùi";case SKIRT->"chân váy";case DRESS->"đầm";case FOOTWEAR,ATHLETIC,SANDAL->"giày/dép";case BELT->"thắt lưng";case UNDERWEAR->"đồ lót";default->"trang phục";};}
    private static int index(List<Variant> products,UUID id){for(int i=0;i<products.size();i++)if(products.get(i).variantId().equals(id))return i;throw invalid();}
    private static String sizes(Variant p){return p.availableSizes().isEmpty()?"chưa có thông tin":String.join(", ",p.availableSizes());}
    private static String money(BigDecimal value){return NumberFormat.getNumberInstance(Locale.forLanguageTag("vi-VN")).format(value)+" ₫";}
    private static String fitNotice(){return "Shop chưa có bảng số đo của mẫu này nên mình chưa xác nhận được size vừa bạn.";}
    private static String sizeGuidance(){return "Bạn nên đo vòng ngực, eo và mông rồi đối chiếu với bảng size của từng mẫu; với quần, đo thêm chiều dài mong muốn. Chiều cao và cân nặng chỉ để tham khảo, chưa đủ xác nhận size vừa. Bạn đang chọn size cho loại trang phục hoặc mẫu nào?";}
    private static String attributeAnswer(List<Variant> products,Attribute attribute){
        if(attribute!=Attribute.MATERIAL&&attribute!=Attribute.STYLE)return attributeNotice(attribute);
        var values=products.stream().map(p->attribute==Attribute.MATERIAL?p.material():p.style()).filter(Objects::nonNull).filter(s->!s.isBlank()).distinct().toList();
        return values.isEmpty()?attributeNotice(attribute):"Thông tin shop ghi nhận là "+String.join(", ",values)+".";
    }
    private static String attributeNotice(Attribute attribute){return "Shop chưa có thông tin xác nhận "+switch(attribute){case WATERPROOF->"khả năng chống nước";case STRETCH->"độ co giãn";case WARMTH->"khả năng giữ ấm";case MATERIAL->"chất liệu";case STYLE,FIT->"kiểu dáng và độ vừa";case SIZE_CHART->"bảng số đo";}+" của mẫu bạn hỏi.";}
}

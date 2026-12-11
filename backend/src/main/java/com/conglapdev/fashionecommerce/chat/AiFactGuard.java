package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Variant;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class AiFactGuard {
    public record Verified(Response plan,State state,List<Variant> products,BigDecimal outfitTotal,List<ProductType> storeGroups,boolean moreAvailable,Map<String,Long> rejections) {
        public Verified(Response plan,State state,List<Variant> products,BigDecimal total,List<ProductType> groups,boolean more){this(plan,state,products,total,groups,more,Map.of());}
    }
    public Verified verify(Response response,AiCatalogTools tools) {
        if(response==null||response.outcome()==null)throw invalid();
        String question=Objects.toString(response.nextQuestionCode(),"NONE");
        if(Arrays.stream(ChatContracts.QuestionCode.values()).noneMatch(q->q.name().equals(question)))throw invalid();
        if(!Set.of("EXPAND_MORE","COMPARE","ASK_NEED","ASK_GENDER","ASK_SIZE","ASK_COLOR","ASK_BUDGET","CONTACT_ADMIN").containsAll(response.suggestedActions()))throw invalid();
        if(!Set.of("INTRO","REASONS","COMPARISON","OUTFIT","UNKNOWN","QUESTION").containsAll(response.contentOrder()))throw invalid();
        var state=tools.state();var need=state.need();
        var selected=response.selectedChoices().stream().map(Choice::variantId).toList();
        if(selected.contains(null)||new HashSet<>(selected).size()!=selected.size())throw invalid();
        boolean clarification=response.outcome()==ChatContracts.Outcome.NEED_CLARIFICATION&&!question.equals("NONE");
        boolean referenceRead=tools.detailsRead();
        if(!tools.searched()&&!referenceRead&&!clarification&&response.outcome()!=ChatContracts.Outcome.CONFLICT&&Set.of(Intent.SEARCH,Intent.DISCOVER,Intent.AVAILABILITY_CHECK,Intent.OUTFIT).contains(state.lastIntent()))throw invalid("SEARCH_REQUIRED");
        var facts=new HashMap<String,Fact>();tools.ledger().values().forEach(c->c.facts().forEach(f->facts.put(f.id(),f)));
        var products=tools.fresh(selected);
        if(state.expanding()&&products.stream().anyMatch(p->state.shown().contains(p.productId())&&!need.anchors().contains(p.productId()))
                &&state.lastIntent()!=Intent.COMPARE&&state.lastIntent()!=Intent.RESTORE)throw invalid("EXPAND_MORE_MUST_EXCLUDE_SHOWN_PRODUCTS");
        if(!products.isEmpty()&&need.sort()!=Sort.RELEVANCE&&Set.of(Intent.SEARCH,Intent.DISCOVER,Intent.AVAILABILITY_CHECK).contains(state.lastIntent())) {
            if(!tools.searched())throw invalid("RANKING_REQUIRES_SCOPED_SEARCH");
            if(!selected.contains(tools.extremeVariantId()))throw invalid("RANKING_MUST_INCLUDE_SCOPED_EXTREMUM");
        }
        var currentFacts=new HashSet<String>();selected.forEach(id->tools.facts(tools.issued().get(id)).forEach(f->currentFacts.add(f.id())));
        var checkedChoices=new ArrayList<Choice>();
        for(var choice:response.selectedChoices()) {
            for(String id:choice.matchedFactIds()) {
                var f=facts.get(id);if(f==null||!f.variantId().equals(choice.variantId()))throw invalid("INVALID_CHOICE_FACT");
                if(!currentFacts.contains(id))throw new AiCatalogTools.StaleEvidenceException();
            }
            if(choice.matchedFactIds().isEmpty())throw invalid();
            var reasons=choice.reasonCodes().stream().filter(reason->switch(reason){
                case WITHIN_BUDGET -> need.minPrice()!=null||need.maxPrice()!=null||need.outfitMinPrice()!=null||need.outfitMaxPrice()!=null;
                case WORK_CATEGORY -> "WORK".equals(need.purpose())&&choice.matchedFactIds().stream().anyMatch(id->facts.get(id).field()==FactField.CATEGORY);
                default -> true;
            }).toList();
            checkedChoices.add(new Choice(choice.variantId(),reasons,choice.matchedFactIds()));
        }
        for(var usage:response.usageAssessments()) {
            if(!selected.contains(usage.variantId())||usage.decision()==null||usage.evidenceIds().isEmpty()||usage.decision()==UsageDecision.UNSUITABLE)throw invalid();
            for(String id:usage.evidenceIds()) {var f=facts.get(id);if(f==null||!f.variantId().equals(usage.variantId())||!currentFacts.contains(id))throw invalid();}
        }
        var checkedComparisons=new ArrayList<Comparison>();
        for(var point:response.comparisonPoints()) {
            String error=comparisonError(point,selected,facts,currentFacts);
            if(error==null)checkedComparisons.add(point);
            else if(state.lastIntent()==Intent.COMPARE)throw invalid(error);
            // An unverified optional explanation never reaches the customer; verified shopping choices remain usable.
        }
        BigDecimal total=null;
        if(state.lastIntent()==Intent.OUTFIT||need.outfit()&&!Set.of(Intent.COMPARE,Intent.ADVICE).contains(state.lastIntent()))total=outfit(response,tools,products);
        var outcome=response.outcome();
        if(!products.isEmpty())outcome=ChatContracts.Outcome.FOUND;
        else if(outcome==ChatContracts.Outcome.FOUND)outcome=Set.of(Intent.STORE_OVERVIEW,Intent.GREETING,Intent.ADVICE).contains(state.lastIntent())?ChatContracts.Outcome.NEED_CLARIFICATION:tools.emptyOutcome();
        if(products.isEmpty()&&state.lastIntent()!=Intent.OUTSIDE_CATALOG&&Set.of(ChatContracts.Outcome.NOT_CARRIED,ChatContracts.Outcome.EXHAUSTED,ChatContracts.Outcome.VARIANT_UNAVAILABLE).contains(outcome)) {
            if(outcome==ChatContracts.Outcome.EXHAUSTED&&(!tools.exhaustive()||!state.shown().isEmpty()&&tools.emptyOutcome()==ChatContracts.Outcome.INSUFFICIENT_EVIDENCE))throw invalid();
            if(outcome!=ChatContracts.Outcome.EXHAUSTED&&outcome!=tools.emptyOutcome())outcome=tools.emptyOutcome();
        }
        Narrative narrative=null;
        if(response.narrative()!=null&&state.lastIntent()==Intent.STORE_OVERVIEW&&!tools.overviewRead())throw invalid("STORE_OVERVIEW_REQUIRES_SHOP_READ");
        if(Set.of(ChatContracts.Outcome.FOUND,ChatContracts.Outcome.NEED_CLARIFICATION).contains(outcome))
            narrative=AiNarrativeGuard.verify(response.narrative(),products,facts,currentFacts,tools,total);
        String nextQuestion=response.nextQuestionCode();
        if(products.isEmpty()&&"ASK_NEED".equals(nextQuestion)&&(state.catalogQuery()!=null||need.productType()!=ProductType.ANY||!need.anchors().isEmpty()))
            nextQuestion=need.minPrice()==null&&need.maxPrice()==null?"ASK_BUDGET":need.color()==null?"ASK_COLOR":"ASK_STYLE";
        if(products.isEmpty()&&question.equals("NONE")&&Set.of(Intent.SEARCH,Intent.DISCOVER,Intent.AVAILABILITY_CHECK).contains(state.lastIntent())
                &&Set.of(ChatContracts.Outcome.NO_EXACT_MATCH,ChatContracts.Outcome.INSUFFICIENT_EVIDENCE,ChatContracts.Outcome.VARIANT_UNAVAILABLE,ChatContracts.Outcome.EXHAUSTED,ChatContracts.Outcome.NOT_CARRIED).contains(outcome))
            nextQuestion=need.size()!=null?"ASK_SIZE":need.color()!=null?"ASK_COLOR":need.minPrice()!=null||need.maxPrice()!=null?"ASK_BUDGET":outcome==ChatContracts.Outcome.NOT_CARRIED?"ASK_NEED":"ASK_STYLE";
        var checked=new Response(checkedChoices,checkedComparisons,response.outfitPlan(),response.usageAssessments(),response.unknowns(),outcome,nextQuestion,response.suggestedActions(),response.contentOrder(),narrative);
        return new Verified(checked,state,List.copyOf(products),total,state.lastIntent()==Intent.STORE_OVERVIEW?tools.overviewGroups():List.of(),tools.hasMoreThan(products.size()),tools.rejections());
    }
    private String comparisonError(Comparison point,List<UUID> selected,Map<String,Fact> facts,Set<String> currentFacts) {
        if(point.operator()==null||point.leftVariantId()==null||point.rightVariantId()==null)return "COMPARISON_REQUIRES_OPERATOR_AND_TWO_SUBJECTS";
        if(point.leftVariantId().equals(point.rightVariantId()))return "COMPARISON_SUBJECTS_MUST_DIFFER";
        if(!selected.containsAll(List.of(point.leftVariantId(),point.rightVariantId())))return "COMPARISON_SUBJECTS_MUST_BOTH_BE_IN_selectedChoices";
        var expected=switch(point.operator()){case PRICE->FactField.PRICE;case SIZES->FactField.SIZE;case COLORS->FactField.COLOR;case MATERIAL->FactField.MATERIAL;};
        for(UUID id:List.of(point.leftVariantId(),point.rightVariantId()))if(point.factIds().stream().noneMatch(key->{var fact=facts.get(key);return fact!=null&&fact.variantId().equals(id)&&fact.field()==expected&&currentFacts.contains(key);}))return "COMPARISON_REQUIRES_BOTH_SUBJECT_FACTS";
        return null;
    }
    private BigDecimal outfit(Response response,AiCatalogTools tools,List<Variant> products) {
        if(products.isEmpty())return null;
        var plan=response.outfitPlan();var need=tools.state().need();
        if(plan==null||plan.items().size()<2)throw invalid("OUTFIT_REQUIRES_AT_LEAST_TWO_COMPLEMENTARY_ITEMS");
        var ids=new HashSet<UUID>();var roles=new HashSet<ProductType>();BigDecimal total=BigDecimal.ZERO;
        for(var item:plan.items()) {
            if(item.quantity()<1||item.quantity()>5||!ids.add(item.variantId())||item.role()==null||item.role()==ProductType.ANY)throw invalid();
            if(!tools.hasQuantity(item.variantId(),item.quantity()))throw new AiCatalogTools.StaleEvidenceException();
            var v=products.stream().filter(p->p.variantId().equals(item.variantId())).findFirst().orElseThrow(()->invalid("EVERY_OUTFIT_ITEM_INCLUDING_ANCHORS_MUST_BE_IN_selectedChoices"));
            if(tools.typeMatches(item.role(),v)!=AiCatalogTools.Verdict.TRUE)throw invalid();
            roles.add(family(item.role()));total=total.add(v.price().multiply(BigDecimal.valueOf(item.quantity())));
        }
        if(ids.size()!=products.size())throw invalid("selectedChoices_MUST_MATCH_THE_SINGLE_OUTFIT_NOT_EXTRA_ALTERNATIVES");
        if(roles.size()<2||!roles.containsAll(need.outfitPieces().stream().map(AiFactGuard::family).toList()))throw invalid("OUTFIT_MISSING_COMPLEMENTARY_ROLES");
        var productIds=products.stream().map(Variant::productId).toList();
        if(!productIds.containsAll(need.anchors())||!plan.anchorProductIds().containsAll(need.anchors())||!productIds.containsAll(plan.anchorProductIds()))throw invalid();
        if(!AiCatalogTools.within(total,need.outfitMinPrice(),need.outfitMaxPrice()))throw invalid();
        return total;
    }
    static ProductType family(ProductType type){return switch(type){case SHIRT,TEE,POLO,TANK,JACKET,SWEATER->ProductType.TOP;case JEANS,CHINO,SHORTS->ProductType.PANTS;case ATHLETIC,SANDAL->ProductType.FOOTWEAR;default->type;};}
}

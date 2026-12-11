package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class AiNeedReducer {
    private final ObjectMapper json;
    public AiNeedReducer(ObjectMapper json) { this.json=json; }
    public State apply(State previous, Patch patch, String message) {
        if(patch==null||patch.intent()==null||patch.operation()==null||patch.expectedRevision()!=previous.revision())throw invalid();
        if(patch.intent()==Intent.COMPARE&&previous.views().isEmpty())throw new ReferenceException();
        if(patch.intent()==Intent.RESTORE&&(patch.reference()==null||patch.reference().viewId()==null))throw invalid("RESTORE_REQUIRES_VIEW_ID");
        if(patch.intent()==Intent.COMPARE&&(patch.reference()==null||references(previous,patch.reference()).size()<2))throw invalid("COMPARE_REQUIRES_A_VIEW_REFERENCE_WITH_MULTIPLE_ordinals_OR_THE_WHOLE_VIEW");
        String recipient=patch.recipient()==null?previous.need().recipient():patch.recipient();
        if(!Set.of("SELF","GIRLFRIEND","BOYFRIEND","FATHER","MOTHER","OTHER").contains(recipient))throw invalid();
        boolean changed=!recipient.equals(previous.need().recipient());
        boolean fresh=changed||patch.operation()==Operation.NEW_SEARCH;
        var catalogQuery=fresh?null:previous.catalogQuery();
        if(patch.catalogQuery()!=null) {
            ChatSources.resolve(patch.catalogQuery().sourceId(),message);
            catalogQuery=patch.catalogQuery();
        }
        var data=map(fresh?Need.empty(recipient):previous.need());
        if(patch.operation()==Operation.EXPAND_MORE)data.put("resultScope",ResultScope.CATALOG);
        data.put("askedAttributes",List.of());
        var profiles=new ArrayList<>(previous.profiles());
        Profile profile=profiles.stream().filter(p->p.recipient().equals(recipient)).findFirst().orElse(new Profile(recipient,null,null,null));
        if(fresh) {
            var gender=changed?profile.gender():previous.need().gender();
            data.put("gender",gender); data.put("audienceKnown",gender!=null||!changed&&previous.need().audienceKnown());
        }
        Double height=profile.heightCm(),weight=profile.weightKg();
        var provenance=new ArrayList<>(fresh?List.<Provenance>of():previous.provenance());
        var anchorFields=new LinkedHashSet<Field>(fresh?List.of():previous.need().anchorScopedFields());
        if(patch.intent()==Intent.OUTFIT&&patch.reference()!=null) {
            // Resetting a search cannot silently discard conditions on the garment being kept as an anchor.
            var previousValues=map(previous.need());
            for(var key:List.of("size","color","brand","minPrice","maxPrice"))if(previousValues.get(key)!=null)data.put(key,previousValues.get(key));
            if(previous.need().size()!=null)anchorFields.add(Field.SIZE);
            if(previous.need().color()!=null)anchorFields.add(Field.COLOR);
            if(previous.need().brand()!=null)anchorFields.add(Field.BRAND);
            if(previous.need().minPrice()!=null)anchorFields.add(Field.MIN_PRICE);
            if(previous.need().maxPrice()!=null)anchorFields.add(Field.MAX_PRICE);
        }
        var fields=new HashSet<Field>();
        for(var update:patch.updates()) {
            if(update==null||update.field()==null||update.op()==null)throw invalid();
            if(!fields.add(update.field())&&update.field()!=Field.REQUIRED_ATTRIBUTE&&update.field()!=Field.ASKED_ATTRIBUTE)throw invalid();
            Source source;
            try {source=source(update.source(),message);}catch(InvalidResponseException bad){throw invalid(update.field()+"_"+bad.getMessage());}
            String value=update.value();
            if(value!=null&&value.length()>120)throw invalid();
            boolean remove=update.op()==PatchOp.REMOVE;
            if(update.scope()==Scope.ANCHOR&&!remove)anchorFields.add(update.field());
            else if(update.scope()==Scope.OUTFIT||remove)anchorFields.remove(update.field());
            if(!remove)required(value);
            switch(update.field()) {
                case PRODUCT_TYPE -> data.put("productType",remove?ProductType.ANY:ProductType.valueOf(value));
                case GENDER -> { data.put("gender",remove||"ALL".equals(value)?null:com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Gender.valueOf(value)); data.put("audienceKnown",!remove); }
                case SIZE -> {
                    if(!remove&&!Arrays.asList(AiCatalogTools.norm(source.quotedText()).replaceAll("[^a-z0-9]+"," ").trim().split(" +")).contains(AiCatalogTools.norm(value)))throw invalid();
                    data.put("size",remove?null:required(value));
                }
                case COLOR -> data.put("color",remove?null:required(value));
                case BRAND -> data.put("brand",remove?null:required(value));
                case MIN_PRICE,MAX_PRICE,OUTFIT_MIN_PRICE,OUTFIT_MAX_PRICE -> data.put(switch(update.field()) {
                    case MIN_PRICE->"minPrice";case MAX_PRICE->"maxPrice";case OUTFIT_MIN_PRICE->"outfitMinPrice";default->"outfitMaxPrice";
                },remove?null:bound(update));
                case PURPOSE -> data.put("purpose",remove?null:allowed(value,Set.copyOf(ChatCanonicalValues.forField("PURPOSE"))));
                case WEATHER -> data.put("weather",remove?null:allowed(value,Set.copyOf(ChatCanonicalValues.forField("WEATHER"))));
                case SORT -> data.put("sort",remove?Sort.RELEVANCE:Sort.valueOf(value));
                case RESULT_SCOPE -> data.put("resultScope",remove?ResultScope.CATALOG:ResultScope.valueOf(value));
                case TEXT_REQUIREMENTS -> { if(!remove)throw invalid("USE_textRequirements_TO_ADD");data.put("textRequirements",List.of()); }
                case FIT -> data.put("fit",remove?null:allowed(value,Set.copyOf(ChatCanonicalValues.forField("FIT"))));
                case HEIGHT_CM -> height=remove?null:measurement(value,50,250);
                case WEIGHT_KG -> weight=remove?null:measurement(value,10,400);
                case BODY_PROFILE -> { if(!remove)throw invalid("BODY_PROFILE_IS_REMOVE_ONLY_USE_HEIGHT_CM_AND_WEIGHT_KG_TO_SET");height=null;weight=null; }
                case NEGATIVES -> { if(!remove)throw invalid("NEGATIVES_IS_REMOVE_ONLY_ADD_PREDICATES_IN_negativeConstraints_ARRAY");data.put("negatives",List.of()); }
                case REQUIRED_ATTRIBUTE,ASKED_ATTRIBUTE -> {
                    String key=update.field()==Field.REQUIRED_ATTRIBUTE?"requiredAttributes":"askedAttributes";
                    if(remove)data.put(key,List.of());else {
                        var values=new ArrayList<Attribute>();
                        for(Object old:(List<?>)data.get(key))values.add(Attribute.valueOf(old.toString()));
                        var attribute=Attribute.valueOf(value);if(!values.contains(attribute))values.add(attribute);data.put(key,values);
                    }
                }
            }
            provenance.add(new Provenance(update.field(),update.op(),value,source));
        }
        @SuppressWarnings("unchecked") var existing=json.convertValue(data.get("negatives"),json.getTypeFactory().constructCollectionType(List.class,Negative.class));
        var negatives=new ArrayList<Negative>((List<Negative>)existing);
        for(var n:patch.negativeConstraints()) {
            if(n==null||!Set.of(Field.PRODUCT_TYPE,Field.COLOR,Field.FIT).contains(n.field())||n.operator()!=PredicateOp.NOT_IN||n.values().isEmpty())throw invalid();
            var src=source(n.source(),message);
            for(String value:n.values()) {
                required(value);
                if(n.field()==Field.PRODUCT_TYPE)ProductType.valueOf(value);
                if(n.field()==Field.COLOR&&AiCatalogTools.colors(value).isEmpty())throw invalid("NEGATIVE_COLOR_REQUIRES_A_KNOWN_COLOR_OR_ASK_COLOR");
                if(n.field()==Field.FIT&&!Set.of("LOOSE","SLIM","REGULAR").contains(value))throw invalid("NEGATIVE_FIT_REQUIRES_A_CANONICAL_FIT");
            }
            negatives.add(new Negative(n.field(),n.operator(),n.values(),src));
        }
        var requirements=new ArrayList<TextRequirement>(Arrays.asList(json.convertValue(data.get("textRequirements"),TextRequirement[].class)));
        for(var requirement:patch.textRequirements()) {
            if(requirement==null||requirement.strength()==null)throw invalid("TEXT_REQUIREMENT_STRENGTH_REQUIRED");
            if(requirement.strength()==RequirementStrength.REQUIRED&&requirement.anyOf().isEmpty()&&requirement.noneOf().isEmpty())throw invalid("REQUIRED_TEXT_REQUIREMENT_NEEDS_PHRASES");
            var src=source(requirement.source(),message);
            for(var term:java.util.stream.Stream.concat(requirement.anyOf().stream(),requirement.noneOf().stream()).toList())
                if(term==null||term.isBlank()||term.length()>120)throw invalid("TEXT_REQUIREMENT_PHRASE_MUST_BE_NONBLANK_MAX_120");
            String requested=requirement.key();
            if(requested!=null&&requested.length()>120)throw invalid("TEXT_REQUIREMENT_KEY_MAX_120");
            // Internal naming is a server concern, not a language-understanding requirement.
            String key=requested!=null&&requested.matches("[a-z_]{1,40}")?requested:requirements.stream()
                    .filter(r->requested!=null&&requested.equals(r.key())).map(TextRequirement::key).findFirst()
                    .orElseGet(()->"req_"+UUID.nameUUIDFromBytes((requirement.appliesTo()+":"+AiCatalogTools.norm(src.quotedText())
                            +":"+requirement.anyOf()+":"+requirement.noneOf()).getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            requirements.removeIf(r->r.key().equals(key));
            requirements.add(new TextRequirement(key,requirement.anyOf(),requirement.noneOf(),requirement.strength(),src,requirement.appliesTo()));
        }
        data.put("textRequirements",requirements);
        data.put("negatives",negatives); data.put("recipient",recipient);
        var asked=(List<?>)data.get("askedAttributes");
        data.put("fittingQuestion",asked.stream().anyMatch(a->Set.of("FIT","SIZE_CHART").contains(a.toString())));
        data.put("anchorScopedFields",List.copyOf(anchorFields));
        if(patch.intent()==Intent.OUTFIT) {
            data.put("outfitMode",true);
            if(!patch.outfitPieces().isEmpty())data.put("outfitPieces",patch.outfitPieces());
        }
        if(patch.reference()!=null) {
            var ids=references(previous,patch.reference()); data.put("anchors",ids);
            if(patch.intent()==Intent.OUTFIT&&!anchorFields.isEmpty())data.put("anchorConstraintProductIds",ids);
            if(patch.reference().variantId()!=null) {
                var view=chooseView(previous,patch.reference());
                if(ids.size()!=1||view.variants().stream().noneMatch(v->v.productId().equals(ids.getFirst())&&v.variantId().equals(patch.reference().variantId())))throw invalid("VARIANT_REFERENCE_MUST_MATCH_ONE_DISPLAYED_PRODUCT_AND_VARIANT");
            }
            data.put("anchoredVariantId",patch.reference().variantId());
            data.put("anchoredVariantProductId",patch.reference().variantId()==null?null:ids.getFirst());
        }
        Need need=json.convertValue(data,Need.class);
        if(!fresh&&previous.catalogQuery()!=null&&patch.catalogQuery()==null&&need.productType()!=previous.need().productType()
                &&patch.intent()!=Intent.RESTORE)
            throw invalid("GARMENT_CHANGE_REQUIRES_COMPLETE_catalogQuery");
        if(!fresh&&previous.catalogQuery()!=null&&patch.catalogQuery()==null&&need.gender()!=previous.need().gender()
                &&patch.intent()!=Intent.RESTORE)
            throw invalid("AUDIENCE_CHANGE_REQUIRES_COMPLETE_catalogQuery");
        if(patch.intent()==Intent.RESTORE) {
            var view=chooseView(previous,patch.reference());var restored=map(view.need());
            restored.put("anchors",references(previous,patch.reference()));
            need=json.convertValue(restored,Need.class);
            catalogQuery=view.catalogQuery();
        }
        var finalGender=need.gender();
        profiles.removeIf(p->p.recipient().equals(recipient));profiles.add(new Profile(recipient,finalGender,height,weight));
        boolean same=need.equals(previous.need())&&Objects.equals(catalogQuery,previous.catalogQuery());
        return new State(catalogQuery==null?5:6,previous.revision()+1,need,profiles,previous.views(),provenance.stream().skip(Math.max(0,provenance.size()-100)).toList(),
                patch.operation()==Operation.EXPAND_MORE||same?previous.shown():List.of(),patch.questionCode(),patch.intent(),null,false,catalogQuery);
    }
    public List<UUID> references(State state,Reference reference) {
        var view=chooseView(state,reference);
        if(!reference.ordinals().isEmpty()) {
            if(reference.ordinal()!=null||reference.productId()!=null||new HashSet<>(reference.ordinals()).size()!=reference.ordinals().size())throw invalid("REFERENCE_USE_EITHER_ordinals_OR_A_SINGLE_PRODUCT");
            var result=new ArrayList<UUID>();
            for(int ordinal:reference.ordinals()){if(ordinal<1||ordinal>view.products().size())throw new ReferenceException();result.add(view.products().get(ordinal-1));}
            return List.copyOf(result);
        }
        if(reference.ordinal()!=null) {
            int index=reference.ordinal()-1;
            if(index<0||index>=view.products().size())throw new ReferenceException();
            var id=view.products().get(index);
            if(reference.productId()!=null&&!reference.productId().equals(id))throw invalid("REFERENCE_PRODUCT_AND_ORDINAL_DISAGREE");
            return List.of(id);
        }
        if(reference.productId()!=null) {
            if(!view.products().contains(reference.productId()))throw new ReferenceException();
            return List.of(reference.productId());
        }
        return view.products();
    }
    private View chooseView(State state,Reference ref) {
        if(state.views().isEmpty())throw new ReferenceException();
        if(ref!=null&&ref.viewId()!=null)return state.views().stream().filter(v->v.id().equals(ref.viewId())).findFirst().orElseThrow(ReferenceException::new);
        return state.views().getLast();
    }
    public static Source source(Source src,String message) {
        if(src!=null&&src.sourceId()!=null) {
            if(src.quotedText()!=null||src.startUtf16()!=null||src.endUtf16()!=null)throw invalid("SOURCE_ID_CANNOT_INCLUDE_QUOTE_OR_OFFSETS");
            var trusted=ChatSources.resolve(src.sourceId(),message);
            return new Source(trusted.quotedText(),trusted.startUtf16(),trusted.endUtf16());
        }
        if(src==null||src.quotedText()==null||src.quotedText().isBlank()||src.quotedText().length()>500)throw invalid("SOURCE_QUOTE_REQUIRED_MAX_500");
        int start=src.startUtf16()==null?message.indexOf(src.quotedText()):src.startUtf16();
        int end=src.endUtf16()==null?start+src.quotedText().length():src.endUtf16();
        if(start<0||end>message.length()||end<start||!message.substring(start,end).equals(src.quotedText()))throw invalid("SOURCE_QUOTE_NOT_EXACT_MATCH");
        return new Source(src.quotedText(),start,end);
    }
    @SuppressWarnings("unchecked") private Map<String,Object> map(Need n) {return json.convertValue(n,Map.class);}
    private static String required(String value) {if(value==null||value.isBlank()||value.length()>120)throw invalid();return value.trim();}
    private static Bound bound(Update update) {
        var op=update.comparator();boolean lower=update.field()==Field.MIN_PRICE||update.field()==Field.OUTFIT_MIN_PRICE;
        if(op==null||lower&&!Set.of(BoundOperator.GT,BoundOperator.GTE).contains(op)||!lower&&!Set.of(BoundOperator.LT,BoundOperator.LTE).contains(op))throw invalid("INVALID_BUDGET_COMPARATOR");
        return new Bound(new BigDecimal(required(update.value())),op==BoundOperator.GTE||op==BoundOperator.LTE);
    }
    private static String allowed(String value,Set<String> values) {if(!values.contains(value))throw invalid();return value;}
    private static Double measurement(String value,int min,int max) {double n=Double.parseDouble(value);if(!Double.isFinite(n)||n<min||n>max)throw invalid();return n;}
    public static class ReferenceException extends IllegalStateException { public ReferenceException(){super("Invalid product reference");} }
}

package com.conglapdev.fashionecommerce.chat;

import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Gender;
import java.math.BigDecimal;
import java.util.*;

/** Model decisions, sourced search requirements and grounded customer-facing language. */
public final class AiChatTypes {
    private AiChatTypes() {}
    public enum Intent { GREETING, SEARCH, DISCOVER, STORE_OVERVIEW, AVAILABILITY_CHECK, OUTSIDE_CATALOG, EXTERNAL_REQUEST, ADVICE, SIZE_GUIDANCE, COMPARE, OUTFIT, RESTORE }
    public enum Operation { NEW_SEARCH, REFINE, CLEAR_FILTER, EXPAND_MORE, CHANGE_RECIPIENT }
    public enum ProductType { ANY, TOP, SHIRT, TEE, POLO, TANK, JACKET, SWEATER, PANTS, JEANS, CHINO, SHORTS, SKIRT, DRESS, FOOTWEAR, ATHLETIC, SANDAL, BELT, UNDERWEAR, OTHER }
    public enum Field { PRODUCT_TYPE, GENDER, SIZE, COLOR, BRAND, MIN_PRICE, MAX_PRICE, OUTFIT_MIN_PRICE, OUTFIT_MAX_PRICE, PURPOSE, WEATHER, FIT, HEIGHT_CM, WEIGHT_KG, NEGATIVES, BODY_PROFILE, REQUIRED_ATTRIBUTE, ASKED_ATTRIBUTE, SORT, RESULT_SCOPE, TEXT_REQUIREMENTS }
    public enum Attribute { WATERPROOF, STRETCH, WARMTH, MATERIAL, STYLE, SIZE_CHART, FIT }
    public enum Sort { RELEVANCE, PRICE_ASC, PRICE_DESC }
    public enum ResultScope { CATALOG, LAST_RESULTS }
    public enum RequirementStrength { REQUIRED, PREFERRED }
    public record TextRequirement(String key, List<String> anyOf, List<String> noneOf,
                                  RequirementStrength strength, Source source, ProductType appliesTo) {
        public TextRequirement(String key,List<String> anyOf,List<String> noneOf,RequirementStrength strength,Source source){this(key,anyOf,noneOf,strength,source,ProductType.ANY);}
        public TextRequirement { anyOf=copy(anyOf,8); noneOf=copy(noneOf,8); appliesTo=appliesTo==null?ProductType.ANY:appliesTo; }
    }
    public enum PatchOp { SET, REMOVE }
    public enum Scope { NEED, ANCHOR, OUTFIT }
    public enum BoundOperator { GT, GTE, LT, LTE }
    public enum PredicateOp { NOT_IN }
    public enum FactField { CATEGORY, TYPE, GENDER, PRICE, SIZE, COLOR, BRAND, MATERIAL, STYLE, TAG }
    public enum Reason { TYPE_MATCH, WITHIN_BUDGET, AVAILABLE_SIZE, AVAILABLE_COLOR, WORK_CATEGORY, COMPLEMENT }
    public enum ComparisonOperator { PRICE, SIZES, COLORS, MATERIAL }
    public enum Unknown { FIT_UNVERIFIED, MATERIAL_MISSING, SIZE_CHART_MISSING, TYPE_UNVERIFIED, AUDIENCE_CONFLICT, COLOR_UNKNOWN, OUTFIT_INCOMPLETE, SEARCH_LIMITED, ATTRIBUTE_UNVERIFIED }
    public enum SourceKind { VERIFIED_FIELD, DERIVED_PROOF }
    public enum UsageDecision { SUITABLE, UNCERTAIN, UNSUITABLE }
    public record Bound(BigDecimal amount, boolean inclusive) {
        public Bound { if (amount == null || amount.signum()<0 || amount.compareTo(new BigDecimal("1000000000"))>0 || amount.scale()>2) throw invalid(); }
    }
    public record Source(String quotedText, Integer startUtf16, Integer endUtf16,
                         @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL) String sourceId) {
        public Source(String quote,Integer start,Integer end){this(quote,start,end,null);}
    }
    public record Update(Field field, PatchOp op, String value, Source source,Scope scope,BoundOperator comparator) {
        public Update(Field field,PatchOp op,String value,Source source){this(field,op,value,source,Scope.NEED,null);}
    }
    public record Negative(Field field, PredicateOp operator, List<String> values, Source source) {
        public Negative { values=copy(values,12); }
    }
    public record Reference(String viewId, Integer ordinal, UUID productId, UUID variantId,List<Integer> ordinals) {
        public Reference {ordinals=copy(ordinals,5);}
        public Reference(String viewId,Integer ordinal,UUID productId,UUID variantId){this(viewId,ordinal,productId,variantId,List.of());}
    }
    public record Patch(long expectedRevision, Intent intent, Operation operation, String recipient,
                        List<Update> updates, List<Negative> negativeConstraints, Reference reference,
                        List<ProductType> outfitPieces, String questionCode, List<TextRequirement> textRequirements, Search searchPlan, CatalogQuery catalogQuery) {
        public Patch(long revision,Intent intent,Operation operation,String recipient,List<Update> updates,List<Negative> negatives,Reference reference,List<ProductType> pieces,String question,List<TextRequirement> requirements,Search searchPlan){this(revision,intent,operation,recipient,updates,negatives,reference,pieces,question,requirements,searchPlan,null);}
        public Patch(long revision,Intent intent,Operation operation,String recipient,List<Update> updates,List<Negative> negatives,Reference reference,List<ProductType> pieces,String question,List<TextRequirement> requirements) {this(revision,intent,operation,recipient,updates,negatives,reference,pieces,question,requirements,null);}
        public Patch(long revision,Intent intent,Operation operation,String recipient,List<Update> updates,List<Negative> negatives,Reference reference,List<ProductType> pieces,String question) { this(revision,intent,operation,recipient,updates,negatives,reference,pieces,question,List.of()); }
        public Patch { questionCode=questionCode==null?"NONE":questionCode;textRequirements=copy(textRequirements,12); updates=copy(updates,24); negativeConstraints=copy(negativeConstraints,12); outfitPieces=copy(outfitPieces,5); }
    }
    public record Profile(String recipient, Gender gender, Double heightCm, Double weightKg) {}
    public record Need(String recipient, ProductType productType, Gender gender, boolean audienceKnown,
                       String size, String color, String brand, Bound minPrice, Bound maxPrice,
                       Bound outfitMinPrice, Bound outfitMaxPrice, String purpose, String weather, String fit,
                       List<Negative> negatives, List<UUID> anchors, UUID anchoredVariantId,
                       List<ProductType> outfitPieces, boolean fittingQuestion,List<Attribute> requiredAttributes,List<Attribute> askedAttributes,List<Field> anchorScopedFields,boolean outfitMode,UUID anchoredVariantProductId,List<UUID> anchorConstraintProductIds,
                       Sort sort, ResultScope resultScope, List<TextRequirement> textRequirements) {
        public Need(String recipient,ProductType type,Gender gender,boolean known,String size,String color,String brand,Bound min,Bound max,Bound outfitMin,Bound outfitMax,String purpose,String weather,String fit,List<Negative> negatives,List<UUID> anchors,UUID variant,List<ProductType> pieces,boolean fitting,List<Attribute> required,List<Attribute> asked,List<Field> scoped,boolean outfit,UUID variantProduct,List<UUID> constraintProducts) {
            this(recipient,type,gender,known,size,color,brand,min,max,outfitMin,outfitMax,purpose,weather,fit,negatives,anchors,variant,pieces,fitting,required,asked,scoped,outfit,variantProduct,constraintProducts,Sort.RELEVANCE,ResultScope.CATALOG,List.of());
        }
        public Need { sort=sort==null?Sort.RELEVANCE:sort; resultScope=resultScope==null?ResultScope.CATALOG:resultScope; textRequirements=copy(textRequirements,12); negatives=copy(negatives,12); anchors=copy(anchors,5); outfitPieces=copy(outfitPieces,5);requiredAttributes=copy(requiredAttributes,8);askedAttributes=copy(askedAttributes,8);anchorScopedFields=copy(anchorScopedFields,8);anchorConstraintProductIds=copy(anchorConstraintProductIds,5); }
        public Need(String recipient,ProductType type,Gender gender,boolean known,String size,String color,String brand,Bound min,Bound max,Bound outfitMin,Bound outfitMax,String purpose,String weather,String fit,List<Negative> negatives,List<UUID> anchors,UUID variant,List<ProductType> pieces,boolean fitting) {
            this(recipient,type,gender,known,size,color,brand,min,max,outfitMin,outfitMax,purpose,weather,fit,negatives,anchors,variant,pieces,fitting,List.of(),List.of(),List.of(),false,null,List.of());
        }
        public static Need empty(String recipient) { return new Need(recipient,ProductType.ANY,null,false,null,null,null,null,null,null,null,null,null,null,List.of(),List.of(),null,List.of(),false); }
        public boolean outfit() { return outfitMode || outfitMinPrice!=null || outfitMaxPrice!=null; }
    }
    public record Provenance(Field field, PatchOp op, String value, Source source) {}
    public record DisplayedVariant(UUID productId,UUID variantId) {}
    public record ProductReference(UUID productId,String name,String categoryName) {}
    public record CatalogQuery(String text,List<List<String>> requiredGroups,List<String> excludedPhrases,List<String> preferredPhrases,String sourceId) {
        public CatalogQuery {
            if(text==null||text.isBlank()||text.length()>240)throw invalid("CATALOG_QUERY_TEXT_REQUIRED_MAX_240");
            requiredGroups=copy(requiredGroups,8).stream().map(group->{var terms=copy(group,8);if(terms.isEmpty())throw invalid("CATALOG_QUERY_EMPTY_GROUP");return terms;}).toList();
            excludedPhrases=copy(excludedPhrases,8);preferredPhrases=copy(preferredPhrases,12);
            for(String phrase:java.util.stream.Stream.concat(requiredGroups.stream().flatMap(List::stream),java.util.stream.Stream.concat(excludedPhrases.stream(),preferredPhrases.stream())).toList())
                if(phrase==null||phrase.isBlank()||phrase.length()>120||com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.TextQuery.words(phrase).isBlank())throw invalid("CATALOG_QUERY_PHRASE_MAX_120");
        }
    }
    public record View(String id, Need need, List<UUID> products,List<DisplayedVariant> variants,List<ProductReference> productRefs,Search searchPlan,CatalogQuery catalogQuery) {
        public View(String id,Need need,List<UUID> products,List<DisplayedVariant> variants,List<ProductReference> productRefs,Search searchPlan){this(id,need,products,variants,productRefs,searchPlan,null);}
        public View(String id,Need need,List<UUID> products,List<DisplayedVariant> variants,List<ProductReference> productRefs){this(id,need,products,variants,productRefs,null);}
        public View {products=copy(products,5);variants=copy(variants,5);productRefs=copy(productRefs,5);}
        public View(String id,Need need,List<UUID> products,List<DisplayedVariant> variants){this(id,need,products,variants,List.of());}
        public View(String id,Need need,List<UUID> products){this(id,need,products,List.of());}
    }
    public record State(int schemaVersion, long revision, Need need, List<Profile> profiles,
                        List<View> views, List<Provenance> provenance, List<UUID> shown,
                        String pendingQuestion, Intent lastIntent, Response lastResponse, boolean expanding,CatalogQuery catalogQuery) {
        public State(int version,long revision,Need need,List<Profile> profiles,List<View> views,List<Provenance> provenance,List<UUID> shown,String pending,Intent intent,Response response,boolean expanding){this(version,revision,need,profiles,views,provenance,shown,pending,intent,response,expanding,null);}
        public State { need=need==null?Need.empty("SELF"):need; profiles=copy(profiles,8); views=copy(views,6); provenance=copy(provenance,100); shown=copy(shown,250); }
        public State(int version,long revision,Need need,List<Profile> profiles,List<View> views,List<Provenance> provenance,List<UUID> shown,String pending,Intent intent,Response response) {
            this(version,revision,need,profiles,views,provenance,shown,pending,intent,response,false);
        }
        public State(int version,long revision,Need need,List<Profile> profiles,List<View> views,List<Provenance> provenance,List<UUID> shown,String pending,Intent intent) {
            this(version,revision,need,profiles,views,provenance,shown,pending,intent,null);
        }
        public static State empty() { return new State(5,0,Need.empty("SELF"),List.of(),List.of(),List.of(),List.of(),"NONE",Intent.GREETING,null); }
    }
    public record Fact(String id, UUID productId, UUID variantId, FactField field, String value, SourceKind sourceKind) {}
    public record Choice(UUID variantId, List<Reason> reasonCodes, List<String> matchedFactIds) {
        public Choice { reasonCodes=copy(reasonCodes,3,"reasonCodes"); matchedFactIds=copy(matchedFactIds,12,"matchedFactIds"); }
    }
    public record Comparison(UUID leftVariantId, UUID rightVariantId, ComparisonOperator operator, List<String> factIds) {
        public Comparison { factIds=copy(factIds,6); }
    }
    public record OutfitItem(UUID variantId, int quantity, ProductType role) {}
    public record Outfit(List<OutfitItem> items, List<UUID> anchorProductIds) {
        public Outfit { items=copy(items,5); anchorProductIds=copy(anchorProductIds,5); }
    }
    public record Usage(UUID variantId, UsageDecision decision, Reason rationaleCode, List<String> evidenceIds) {
        public Usage { evidenceIds=copy(evidenceIds,8); }
    }
    public record ReferenceQuote(UUID productId, String quote) {}
    public record Narrative(String text, List<UUID> productIds, List<String> factIds, List<ReferenceQuote> referenceQuotes) {
        public Narrative { productIds=copy(productIds,5); factIds=copy(factIds,40); referenceQuotes=copy(referenceQuotes,12); }
    }
    public record Response(List<Choice> selectedChoices, List<Comparison> comparisonPoints, Outfit outfitPlan,
                           List<Usage> usageAssessments, List<Unknown> unknowns, ChatContracts.Outcome outcome,
                           String nextQuestionCode, List<String> suggestedActions, List<String> contentOrder, Narrative narrative) {
        public Response(List<Choice> choices,List<Comparison> comparisons,Outfit outfit,List<Usage> usage,List<Unknown> unknowns,ChatContracts.Outcome outcome,String question,List<String> actions,List<String> order) { this(choices,comparisons,outfit,usage,unknowns,outcome,question,actions,order,null); }
        public Response { selectedChoices=copy(selectedChoices,5); comparisonPoints=copy(comparisonPoints,3); usageAssessments=copy(usageAssessments,5); unknowns=copy(unknowns,8); suggestedActions=copy(suggestedActions,4); contentOrder=copy(contentOrder,6); }
    }
    public record Search(List<String> keywords, List<String> categorySlugs, String cursor) {
        public Search { keywords=copy(keywords,12); categorySlugs=copy(categorySlugs,24); }
    }
    public record Details(List<UUID> productIds) { public Details { productIds=copy(productIds,6); } }
    static <T> List<T> copy(List<T> values,int max) { return copy(values,max,"list"); }
    static <T> List<T> copy(List<T> values,int max,String field) { var result=values==null?List.<T>of():List.copyOf(values); if(result.size()>max)throw invalid(field+" exceeds maximum "+max); return result; }
    static IllegalStateException invalid() { return invalid("Invalid model response"); }
    static IllegalStateException invalid(String code) { return new InvalidResponseException(code); }
    static final class InvalidResponseException extends IllegalStateException {
        InvalidResponseException(String code){super(code);}
    }
}

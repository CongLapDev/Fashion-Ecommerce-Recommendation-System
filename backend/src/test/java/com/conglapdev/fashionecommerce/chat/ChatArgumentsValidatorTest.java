package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ChatArgumentsValidatorTest {
    @Test void stringifiedNullCursorAndInitialPlanCursorsAreRejected() {
        rejected("search_products",object("cursor","null"),"ARGUMENTS_INVALID_CURSOR");
        var args=patch();args.set("searchPlan",object("cursor",UUID.randomUUID().toString()));
        rejected("understand_turn",args,"ARGUMENTS_UNKNOWN_PROPERTY");
    }
    @Test void optionalReferenceCannotBeAnEmptyObject() {
        var args=patch();args.set("reference",json.createObjectNode());
        rejected("understand_turn",args,"ARGUMENTS_EMPTY_REFERENCE");
    }
    @Test void canonicalEnumVocabularyIsExposedAndRejectedRatherThanSilentlyRewritten() {
        var args=patch();args.withArray("updates").add(update("PURPOSE","SET","OFFICE"));
        rejected("understand_turn",args,"ARGUMENTS_INVALID_CANONICAL_PURPOSE");
        assertThat(AiSchemas.schema(AiChatTypes.Update.class).get("properties").toString()).contains("WORK/HOME/SPORT/BEACH/PARTY/CASUAL");
        ((ObjectNode)args.withArray("updates").get(0)).put("value","WORK");
        assertThatCode(()->ChatArgumentsValidator.validate("understand_turn",args)).doesNotThrowAnyException();
    }
    private final ObjectMapper json = new ObjectMapper();
    private ObjectNode patch() { return object("expectedRevision",0,"intent","SEARCH","operation","REFINE","updates",json.createArrayNode(),"negativeConstraints",json.createArrayNode()); }
    private ObjectNode object(Object... pairs) {
        var node=json.createObjectNode();
        for(int i=0;i<pairs.length;i+=2)node.set((String)pairs[i],json.valueToTree(pairs[i+1]));
        return node;
    }
    private ObjectNode update(String field,String op,String value) {
        return json.createObjectNode().put("field",field).put("op",op).put("value",value).set("source",json.createObjectNode().put("quotedText","current quote"));
    }
    private void rejected(String tool,ObjectNode args,String code) {
        assertThatThrownBy(() -> ChatArgumentsValidator.validate(tool,args)).isInstanceOf(AiChatTypes.InvalidResponseException.class).hasMessage(code);
    }
    @Test void missingPrimitiveRevisionIsRejectedBeforeJacksonCanDefaultItToZero() {
        var args=patch();args.remove("expectedRevision");rejected("understand_turn",args,"ARGUMENTS_REQUIRED_PROPERTY_MISSING_PATCH_EXPECTEDREVISION");
    }
    @Test void nullRequiredAndOptionalFieldsAreBothRejected() {
        var args=patch().putNull("intent");rejected("understand_turn",args,"ARGUMENTS_NULL_NOT_ALLOWED_PATCH_INTENT");
        args=patch().putNull("reference");rejected("understand_turn",args,"ARGUMENTS_NULL_NOT_ALLOWED_PATCH_REFERENCE");
    }
    @Test void rejectsWrongTypesEnumsAndUnknownKeysWithoutLeakingValues() {
        rejected("understand_turn",patch().put("expectedRevision","0"),"ARGUMENTS_EXPECTED_INTEGER");
        rejected("understand_turn",patch().put("intent","untrusted secret"),"ARGUMENTS_INVALID_ENUM");
        rejected("understand_turn",patch().put("untrusted secret","hidden"),"ARGUMENTS_UNKNOWN_PROPERTY");
        rejected("unknown-tool",json.createObjectNode(),"ARGUMENTS_UNKNOWN_TOOL");
    }
    @Test void rejectsNegativeOverflowAndFractionalRevisions() {
        rejected("understand_turn",patch().put("expectedRevision",-1),"ARGUMENTS_INVALID_REVISION");
        rejected("understand_turn",patch().put("expectedRevision",.5),"ARGUMENTS_EXPECTED_INTEGER");
        var args=patch();args.set("expectedRevision",json.getNodeFactory().numberNode(new java.math.BigInteger("999999999999999999999999")));
        rejected("understand_turn",args,"ARGUMENTS_EXPECTED_INTEGER");
    }
    @Test void uuidStringsMustUseFullCanonicalShape() {
        var args=json.createObjectNode().set("productIds",json.createArrayNode().add("1-1-1-1-1"));
        rejected("get_product_details",(ObjectNode)args,"ARGUMENTS_INVALID_UUID");
        assertThatCode(() -> ChatArgumentsValidator.validate("get_product_details",json.createObjectNode().set("productIds",json.createArrayNode().add(UUID.randomUUID().toString())))).doesNotThrowAnyException();
    }
    @Test void publishedArrayLimitsAndValidationReportTheSameFieldAndMaximum() {
        var ids=json.createArrayNode();for(int i=0;i<7;i++)ids.add(UUID.randomUUID().toString());
        rejected("get_product_details",json.createObjectNode().set("productIds",ids),"ARGUMENTS_ARRAY_LIMIT_DETAILS_PRODUCTIDS_MAX_6");
        var args=patch();var updates=args.withArray("updates");for(int i=0;i<25;i++)updates.add(update("COLOR","SET","red"));
        rejected("understand_turn",args,"ARGUMENTS_ARRAY_LIMIT_PATCH_UPDATES_MAX_24");
    }
    @Test void rejectsOversizedObjectsAndStrings() {
        var args=json.createObjectNode();for(int i=0;i<33;i++)args.put("key"+i,"value");
        rejected("browse_catalog_overview",args,"ARGUMENTS_OBJECT_LIMIT");
        args=patch();var item=update("COLOR","SET","x".repeat(121));args.withArray("updates").add(item);
        rejected("understand_turn",args,"ARGUMENTS_TEXT_LIMIT");
    }
    @Test void removeRequiresExactlyEmptyStringAndSetRequiresValue() {
        var args=patch();args.withArray("updates").add(update("COLOR","REMOVE","red"));
        rejected("understand_turn",args,"ARGUMENTS_REMOVE_REQUIRES_EMPTY_VALUE");
        args=patch();args.withArray("updates").add(update("COLOR","SET"," "));
        rejected("understand_turn",args,"ARGUMENTS_SET_REQUIRES_VALUE");
    }
    @Test void sourceCannotExposeBackendOnlyOffsets() {
        var args=patch();var item=update("COLOR","SET","red");((ObjectNode)item.get("source")).put("startUtf16",0);args.withArray("updates").add(item);
        rejected("understand_turn",args,"ARGUMENTS_UNKNOWN_PROPERTY");
    }
    @Test void referenceOrdinalsAndNestedUuidFieldsAreValidated() {
        var args=patch();args.set("reference",object("ordinal",0));
        rejected("understand_turn",args,"ARGUMENTS_INTEGER_RANGE");
        args=patch();args.set("reference",object("ordinals",json.createArrayNode().add(6)));
        rejected("understand_turn",args,"ARGUMENTS_INTEGER_RANGE");
        args=patch();args.set("reference",object("productId","not-a-uuid"));
        rejected("understand_turn",args,"ARGUMENTS_INVALID_UUID");
    }
    @Test void sourceAndNarrativeTextCapsAreCheckedBeforeAcceptingTheCall() {
        var args=patch();var item=update("COLOR","SET","red");item.set("source",object("quotedText","x".repeat(501)));args.withArray("updates").add(item);
        rejected("understand_turn",args,"ARGUMENTS_TEXT_LIMIT");
        var finish=finish();finish.set("narrative",object("text","x".repeat(1801),"productIds",json.createArrayNode(),"factIds",json.createArrayNode(),"referenceQuotes",json.createArrayNode()));
        rejected("finish_consultation",finish,"ARGUMENTS_TEXT_LIMIT");
    }
    @Test void budgetsMeasurementsAndOutfitQuantityHaveRuntimeRanges() {
        for(String amount:new String[]{"-1","1000000001","1.001","NaN"}) {
            var args=patch();args.withArray("updates").add(update("MAX_PRICE","SET",amount).put("comparator","LTE"));
            rejected("understand_turn",args,"ARGUMENTS_INVALID_BUDGET");
        }
        var args=patch();args.withArray("updates").add(update("MIN_PRICE","SET","100").put("comparator","LTE"));
        rejected("understand_turn",args,"ARGUMENTS_INVALID_BUDGET_COMPARATOR");
        args=patch();args.withArray("updates").add(update("HEIGHT_CM","SET","NaN"));
        rejected("understand_turn",args,"ARGUMENTS_INVALID_MEASUREMENT");
        var finish=finish();finish.set("outfitPlan",object("items",json.createArrayNode().add(object("variantId",UUID.randomUUID().toString(),"quantity",0,"role","TOP")),"anchorProductIds",json.createArrayNode()));
        rejected("finish_consultation",finish,"ARGUMENTS_INTEGER_RANGE");
    }
    @Test void acceptsComplexPatchWithOmittedOptionalFieldsAndExplicitRemove() {
        var args=patch().put("expectedRevision",7).put("recipient","SELF").put("questionCode","NONE");
        args.withArray("updates").add(update("MAX_PRICE","SET","500000").put("comparator","LT").put("scope","NEED"));
        args.withArray("updates").add(update("SIZE","REMOVE",""));
        args.set("reference",json.createObjectNode().put("viewId",UUID.randomUUID().toString()).set("ordinals",json.createArrayNode().add(1).add(2)));
        args.set("textRequirements",json.createArrayNode().add(object("key","collar","anyOf",json.createArrayNode().add("cổ áo"),"noneOf",json.createArrayNode(),"strength","PREFERRED","source",object("quotedText","cổ áo"))));
        assertThatCode(() -> ChatArgumentsValidator.validate("understand_turn",args)).doesNotThrowAnyException();
    }
    @Test void acceptsGroundedFinishAndEmptyOverview() {
        var args=finish();String product=UUID.randomUUID().toString(),variant=UUID.randomUUID().toString();
        args.withArray("selectedChoices").add(object("variantId",variant,"reasonCodes",json.createArrayNode().add("TYPE_MATCH"),"matchedFactIds",json.createArrayNode().add("fact-price")));
        args.set("narrative",object("text","Mẫu này phù hợp để tham khảo.","productIds",json.createArrayNode().add(product),"factIds",json.createArrayNode().add("fact-price"),"referenceQuotes",json.createArrayNode().add(object("productId",product,"quote","Áo cổ tròn"))));
        assertThatCode(() -> ChatArgumentsValidator.validate("finish_consultation",args)).doesNotThrowAnyException();
        assertThatCode(() -> ChatArgumentsValidator.validate("browse_catalog_overview",json.createObjectNode())).doesNotThrowAnyException();
        assertThatCode(() -> ChatArgumentsValidator.validate("search_products",json.createObjectNode())).doesNotThrowAnyException();
    }
    private ObjectNode finish() { return json.createObjectNode().put("outcome","FOUND").put("nextQuestionCode","NONE").set("selectedChoices",json.createArrayNode()); }
}

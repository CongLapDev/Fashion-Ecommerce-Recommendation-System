package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import static org.assertj.core.api.Assertions.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.*;
import org.junit.jupiter.api.Test;

class ChatSourcesTest {
    private final ObjectMapper json=new ObjectMapper();

    @Test void resolvesTheExactCurrentTextAndCanonicalOffsetsWithoutNormalizing() {
        String message="  tìm váy cho nữ 1m60, 55kg\r\n";
        var quote=ChatSources.forMessage(message).getFirst();
        var stored=AiNeedReducer.source(new Source(null,null,null,quote.sourceId()),message);
        assertThat(stored).isEqualTo(new Source(message,0,message.length()));
        assertThat(stored.sourceId()).isNull();
        assertThat(json.valueToTree(stored).has("sourceId")).isFalse();
        assertThat(stored.quotedText()).startsWith("  ").endsWith("\r\n");
    }
    @Test void idsCannotResolveAgainstAnotherMessageOrHistory() {
        String id=ChatSources.forMessage("tìm áo cho nam").getFirst().sourceId();
        assertThatThrownBy(()->AiNeedReducer.source(new Source(null,null,null,id),"tìm váy cho nữ"))
                .isInstanceOf(InvalidResponseException.class).hasMessage("SOURCE_ID_NOT_IN_CURRENT_MESSAGE");
        assertThatThrownBy(()->ChatSources.resolve(id,"TÌM ÁO CHO NAM"))
                .isInstanceOf(InvalidResponseException.class);
    }
    @Test void chunksRemainExactAndNeverSplitASurrogatePair() {
        String message="x".repeat(499)+"😀"+"y".repeat(1000);
        var quotes=ChatSources.forMessage(message);
        var reconstructed=new StringBuilder();
        for(var quote:quotes) {
            assertThat(quote.quotedText().length()).isBetween(1,500);
            assertThat(quote.quotedText()).isEqualTo(message.substring(quote.startUtf16(),quote.endUtf16()));
            assertThat(Character.isHighSurrogate(quote.quotedText().charAt(quote.quotedText().length()-1))).isFalse();
            reconstructed.append(quote.quotedText());
            assertThat(AiNeedReducer.source(new Source(null,null,null,quote.sourceId()),message).quotedText()).isEqualTo(quote.quotedText());
        }
        assertThat(reconstructed.toString()).isEqualTo(message);
        assertThat(ChatSources.forMessage("x".repeat(2000))).hasSize(4);
        assertThatThrownBy(()->ChatSources.forMessage("x".repeat(2001))).isInstanceOf(InvalidResponseException.class);
    }
    @Test void malformedMissingAndConflictingSourcesFailClosed() {
        String message="tìm áo";String id=ChatSources.forMessage(message).getFirst().sourceId();
        for(var source:List.of(new Source(null,null,null,"unknown"),new Source(null,null,null,id+"1"),
                new Source(message,null,null,id),new Source(null,0,message.length(),id)))
            assertThatThrownBy(()->AiNeedReducer.source(source,message)).isInstanceOf(InvalidResponseException.class);
        assertThat(ChatSources.forMessage(" ".repeat(500))).isEmpty();
        assertThat(ChatSources.forMessage(null)).isEmpty();
    }
    @Test void legacyQuotesStayExactAndOffsetsCannotCorrectAnIncorrectQuote() {
        String message="tìm áo đỏ";
        assertThat(AiNeedReducer.source(new Source("áo đỏ",null,null),message)).isEqualTo(new Source("áo đỏ",4,9));
        assertThatThrownBy(()->AiNeedReducer.source(new Source("ao do",4,9),message))
                .isInstanceOf(InvalidResponseException.class).hasMessage("SOURCE_QUOTE_NOT_EXACT_MATCH");
    }
    @Test void payloadSourcesAreServerOwnedAndTurnMetadataNeverReachesTheModel() {
        var input=new HashMap<String,Object>();input.put("_turnId",UUID.randomUUID());input.put("message","tìm áo nữ");
        input.put("currentMessageSources",List.of(Map.of("sourceId","forged","quotedText","old message")));
        var payload=json.valueToTree(ChatInputs.payload(input));
        assertThat(payload.has("_turnId")).isFalse();
        assertThat(payload.path("currentMessageSources").get(0).path("quotedText").asText()).isEqualTo("tìm áo nữ");
        assertThat(payload.toString()).doesNotContain("forged","old message");
        assertThat(input).containsKey("_turnId");
    }
    @Test void wireValidationAllowsIdOrLegacyQuoteButRejectsBothMissingAndBackendOffsets() {
        String id=ChatSources.forMessage("tìm áo đỏ").getFirst().sourceId();
        for(var source:List.of(json.createObjectNode().put("sourceId",id),json.createObjectNode().put("quotedText","áo đỏ")))
            assertThatCode(()->ChatArgumentsValidator.validate("understand_turn",patch(source))).doesNotThrowAnyException();
        for(var source:List.of(json.createObjectNode(),json.createObjectNode().put("sourceId",id).put("quotedText","áo đỏ"),
                json.createObjectNode().put("sourceId","bad"),json.createObjectNode().put("sourceId",id).put("startUtf16",0)))
            assertThatThrownBy(()->ChatArgumentsValidator.validate("understand_turn",patch(source))).isInstanceOf(InvalidResponseException.class);
    }
    @Test void reducerUsesTheResolvedQuoteForTypedUpdatesAndProvenance() {
        String message="tìm áo màu đỏ";String id=ChatSources.forMessage(message).getFirst().sourceId();
        var update=new Update(Field.COLOR,PatchOp.SET,"Đỏ",new Source(null,null,null,id));
        var patch=new Patch(0,Intent.SEARCH,Operation.NEW_SEARCH,null,List.of(update),List.of(),null,List.of(),"NONE");
        var state=new AiNeedReducer(json).apply(State.empty(),patch,message);
        assertThat(state.need().color()).isEqualTo("Đỏ");
        assertThat(state.provenance().getFirst().source()).isEqualTo(new Source(message,0,message.length()));
    }
    private ObjectNode patch(ObjectNode source) {
        var patch=json.createObjectNode().put("expectedRevision",0).put("intent","SEARCH").put("operation","NEW_SEARCH");
        patch.putArray("negativeConstraints");
        patch.set("catalogQuery",json.valueToTree(java.util.Map.of("text","shirt","requiredGroups",java.util.List.of(java.util.List.of("shirt")),"sourceId",ChatSources.forMessage("fixture").getFirst().sourceId())));
        patch.putArray("updates").addObject().put("field","COLOR").put("op","SET").put("value","Đỏ").set("source",source);
        return patch;
    }
}

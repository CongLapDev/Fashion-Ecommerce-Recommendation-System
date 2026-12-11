package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import static org.assertj.core.api.Assertions.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ChatArgumentRepairTest {
    @Test void rejectedUnderstandingIsCorrectedOnceWithoutApplyingInvalidDelta() { exercise(true); }
    @Test void rejectedFinishIsCorrectedOnceBeforeFactVerification() { exercise(false); }
    private void exercise(boolean understand) {
        var f=new AiV5Fixture();var count=new AtomicInteger();var feedback=new ArrayList<String>();
        var evidence=f.searched(f.need("productType",ProductType.TOP));
        ChatModel model=(i,c,d)->new ChatModel.NativeTurn() {
            public List<ChatModel.Call> next(List<String> allowed) {
                int step=count.incrementAndGet();
                if(step==(understand?1:3)) {
                    var call=new ChatModel.Call("bad",understand?"understand_turn":"finish_consultation",f.json.createObjectNode());
                    throw new ChatRejectedToolCalls(List.of(call),invalid("ARGUMENTS_SET_REQUIRES_VALUE"));
                }
                int logical=step-(understand?1:step>3?1:0);
                String name=logical==1?"understand_turn":logical==2?"search_products":"finish_consultation";
                Object args=logical==1?f.patch(State.empty(),Operation.NEW_SEARCH,f.set(Field.PRODUCT_TYPE,"TOP","fixture")):
                        logical==2?new Search(List.of(),List.of(),null):f.response(evidence,"shirt");
                return List.of(new ChatModel.Call("valid-"+step,name,f.json.valueToTree(args)));
            }
            public void respond(ChatModel.Call call,Object result){if(call.id().equals("bad"))feedback.add(f.json.valueToTree(result).path("error").asText());}
            public int remainingGenerations(){return 5-count.get();}
        };
        var service=new ChatService(model,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(f.json),new AiFactGuard(),new AiVerifiedRenderer(),f.json);
        var answer=service.answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false);
        assertThat(answer.session().aiState().revision()).isEqualTo(1);assertThat(answer.result().products()).hasSize(1);
        assertThat(feedback).containsExactly("INVALID_TOOL_ARGUMENTS");assertThat(count).hasValue(4);
    }
    @Test void repeatedInvalidArgumentsStopWithoutExecutingOrSwitchingProvider() {
        var f=new AiV5Fixture();var count=new AtomicInteger();var backup=new AtomicInteger();
        ChatModel broken=(i,c,d)->new ChatModel.NativeTurn() {
            public List<ChatModel.Call> next(List<String> allowed){count.incrementAndGet();throw new ChatRejectedToolCalls(List.of(new ChatModel.Call("bad-"+count.get(),"understand_turn",f.json.createObjectNode())),invalid("ARGUMENTS_SET_REQUIRES_VALUE"));}
            public void respond(ChatModel.Call call,Object result){}
        };
        ChatModel forbidden=(i,c,d)->{backup.incrementAndGet();throw new AssertionError();};
        try(var registry=new ChatProviderRegistry(List.of(new ChatProviderRegistry.Entry("gemini",broken,()->ProviderQuotaGuard.State.AVAILABLE),new ChatProviderRegistry.Entry("groq",forbidden,()->ProviderQuotaGuard.State.AVAILABLE)))) {
            var service=new ChatService(registry,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(f.json),new AiFactGuard(),new AiVerifiedRenderer(),f.json);
            assertThatThrownBy(()->service.answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false)).isInstanceOf(ChatRejectedToolCalls.class);
            assertThat(count).hasValue(2);assertThat(backup).hasValue(0);
        }
    }
}

package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import static org.assertj.core.api.Assertions.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ChatDuplicateNeedTest {
    @Test void equivalentNeedCallsWithDifferentIdsApplyOnceAndBothReceiveResponses() {
        var f=new AiV5Fixture();var steps=new AtomicInteger();var answered=new ArrayList<String>();
        var patch=new Patch(0,Intent.GREETING,Operation.NEW_SEARCH,null,List.of(),List.of(),null,List.of(),"NONE");
        ChatModel model=(input,cancelled,deadline)->new ChatModel.NativeTurn(){
            public List<ChatModel.Call> next(List<String> allowed){
                if(steps.incrementAndGet()==1)return List.of(new ChatModel.Call("a","understand_turn",f.json.valueToTree(patch)),new ChatModel.Call("b","understand_turn",f.json.valueToTree(patch)));
                return List.of(new ChatModel.Call("finish","finish_consultation",f.json.valueToTree(ChatService.emptyResponse(ChatContracts.Outcome.NEED_CLARIFICATION,"NONE"))));
            }
            public void respond(ChatModel.Call call,Object result){answered.add(call.id());}
            public int remainingGenerations(){return 5-steps.get();}
        };
        var service=new ChatService(model,f.catalog,f.inventory,(u,s)->List.of(),new AiNeedReducer(f.json),new AiFactGuard(),new AiVerifiedRenderer(),f.json);
        var result=service.answer(null,f.request(),ChatContracts.Session.empty(),s->{},()->false);
        assertThat(result.session().aiState().revision()).isEqualTo(1);
        assertThat(answered).containsExactly("a","b");assertThat(steps.get()).isEqualTo(2);
    }
}

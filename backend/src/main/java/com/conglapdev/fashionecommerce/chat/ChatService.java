package com.conglapdev.fashionecommerce.chat;

import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Criteria;
import java.util.*;
import java.util.function.*;
import org.springframework.stereotype.Service;

@Service
public class ChatService {
    private final AiChatEngine engine;
    public ChatService(AiChatEngine engine){this.engine=engine;}
    public record Answer(ChatContracts.Result result,ChatContracts.Session session) {
        public Answer(ChatContracts.Result result,Criteria criteria){this(result,new ChatContracts.Session(criteria,List.of(),result.products(),result.suggestedActions()));}
        public Criteria criteria(){return session.criteria();}
    }
    public Answer answer(UUID userId,ChatContracts.Request request,ChatContracts.Session state,Consumer<String> status,BooleanSupplier cancelled) {
        return engine.answer(userId,request,state,status,cancelled);
    }
    public ChatContracts.Result replay(ChatContracts.Request request,RedisChatSessionStore.StoredTurn stored){return engine.replay(request,stored);}
}

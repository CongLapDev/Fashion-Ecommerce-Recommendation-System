package com.conglapdev.fashionecommerce.chat;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.*;

/** Executes frozen v1-v4 HTTP contracts against their historical engine, never production wiring. */
@TestConfiguration
public class LegacyHttpConfig {
    @Bean @Primary ChatService legacyHttpService(LegacyChatService legacy) {
        return new ChatService(null) {
            @Override public Answer answer(java.util.UUID user,ChatContracts.Request request,ChatContracts.Session session,
                    java.util.function.Consumer<String> status,java.util.function.BooleanSupplier cancelled) {
                var answer=legacy.answer(user,request,session,status,cancelled);return new Answer(answer.result(),answer.session());
            }
            @Override public ChatContracts.Result replay(ChatContracts.Request request,RedisChatSessionStore.StoredTurn stored){return legacy.replay(request,stored);}
        };
    }
}

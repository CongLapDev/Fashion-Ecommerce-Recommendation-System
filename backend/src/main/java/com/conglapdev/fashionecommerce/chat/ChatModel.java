package com.conglapdev.fashionecommerce.chat;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import java.util.function.BooleanSupplier;

public interface ChatModel {
    NativeTurn open(Object input, BooleanSupplier cancelled, long deadlineNanos);
    interface NativeTurn extends AutoCloseable {
        List<Call> next(List<String> allowedFunctions);
        void respond(Call call, Object result);
        default int remainingGenerations(){return 5;}
        default java.util.Map<String,Integer> lastUsage(){return java.util.Map.of();}
        @Override default void close() {}
    }
    record Call(String id, String name, JsonNode arguments) {}
}

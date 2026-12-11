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
        default ChatGeneration lastGeneration(){return ChatGeneration.unknown();}
        /** Reservation estimate, not measured usage. Negative means unavailable. */
        default long inputTokenEstimate(List<String> allowedFunctions){return -1;}
        default void completed(boolean success) {}
        @Override default void close() {}
    }
    record Call(String id, String name, JsonNode arguments) {}
}

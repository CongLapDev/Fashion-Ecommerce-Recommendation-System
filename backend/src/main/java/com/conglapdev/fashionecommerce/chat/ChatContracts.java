package com.conglapdev.fashionecommerce.chat;

import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Variant;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public final class ChatContracts {
    private ChatContracts() {}

    public enum QuestionCode { NONE, ASK_NEED, ASK_SIZE, ASK_BUDGET, ASK_COLOR, ASK_GENDER, ASK_REFERENCE, ASK_RECIPIENT, ASK_STYLE }

    public enum Outcome { FOUND, NEED_CLARIFICATION, NO_EXACT_MATCH, EXHAUSTED, UNSUPPORTED, NOT_CARRIED, ATTRIBUTE_UNKNOWN, VARIANT_UNAVAILABLE, CONFLICT, INSUFFICIENT_EVIDENCE }
    public enum Unknown { SIZE_CHART_MISSING, BUDGET_UNSPECIFIED, COLOR_UNSPECIFIED }

    public record Request(@NotNull UUID sessionId, @NotNull UUID turnId,
                          @NotBlank @Size(max = 2000) String message, @Size(max = 100) String actionId) {
        @Override public String toString() { return "ChatRequest[sessionId=" + sessionId + ",turnId=" + turnId + "]"; }
    }
    public record Action(String id, String label) {}
    public record Result(UUID sessionId, UUID turnId, String reply, List<Variant> products, List<Action> suggestedActions,
                         Outcome outcome, List<Unknown> unknowns) {
        public Result(UUID sessionId, UUID turnId, String reply, List<Variant> products, List<Action> actions) {
            this(sessionId, turnId, reply, products, actions, null, List.of());
        }
    }
    public record Message(String role, String text) {}
    // Redis may still contain fields written by older chatbot versions.
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Session(List<Message> messages, List<Action> actions, AiChatTypes.State aiState) {
        public Session {
            messages = messages == null ? List.of() : List.copyOf(messages);
            actions = actions == null ? List.of() : List.copyOf(actions);
        }
        public Session recordExchange(List<Message> previousMessages, Request request, Result result) {
            var history = new java.util.ArrayList<>(previousMessages);
            history.add(new Message("user", request.message()));
            history.add(new Message("assistant", result.reply()));
            return new Session(history, result.suggestedActions(), aiState);
        }
        public static Session empty() { return new Session(List.of(), List.of(), null); }
    }
}

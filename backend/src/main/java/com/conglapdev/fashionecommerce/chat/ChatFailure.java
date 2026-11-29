package com.conglapdev.fashionecommerce.chat;

import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.google.genai.errors.ApiException;
import java.io.InterruptedIOException;
import java.net.http.HttpTimeoutException;

/** Public error categories, without provider messages, request text or credentials. */
final class ChatFailure {
    private ChatFailure() {}
    static String code(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof AppException app) return app.code();
            if (cause instanceof ApiException api) return switch(api.code()) {
                case 429 -> "CHAT_PROVIDER_RATE_LIMIT";
                case 400 -> "CHAT_PROVIDER_BAD_REQUEST";
                case 401,403 -> "CHAT_PROVIDER_AUTH";
                default -> "CHAT_PROVIDER_UNAVAILABLE";
            };
            if (cause instanceof InterruptedIOException || cause instanceof HttpTimeoutException) return "CHAT_TIMEOUT";
            if (cause instanceof AiChatTypes.InvalidResponseException) return "CHAT_INVALID_RESPONSE";
        }
        if (failure instanceof IllegalStateException && java.util.Set.of("Invalid plan", "Invalid model response",
                "Invalid response plan", "Invalid selected choice", "Invalid suggested action", "Unexpected tool",
                "Invalid consultation step", "Unknown catalog filters", "Non-candidate detail request",
                "Tool budget exceeded", "Expected one controlled tool call").contains(java.util.Objects.toString(failure.getMessage(), "")))
            return "CHAT_INVALID_RESPONSE";
        return "CHAT_UNAVAILABLE";
    }
    static Integer providerStatus(Throwable failure) {
        for(Throwable cause=failure;cause!=null;cause=cause.getCause())if(cause instanceof ApiException api)return api.code();
        return null;
    }
}

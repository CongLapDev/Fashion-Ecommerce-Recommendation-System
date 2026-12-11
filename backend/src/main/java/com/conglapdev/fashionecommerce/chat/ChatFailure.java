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
            if (cause instanceof ChatProviderException provider) return switch(provider.category()) {
                case RATE_LIMIT,QUOTA -> "CHAT_PROVIDER_RATE_LIMIT";
                case AUTH -> "CHAT_PROVIDER_AUTH";
                case BAD_REQUEST -> provider.toolGenerationFailed()||provider.providerRequestRejected()?"CHAT_PROVIDER_UNAVAILABLE":"CHAT_PROVIDER_BAD_REQUEST";
                case PAYMENT,CONFIGURATION -> "CHAT_PROVIDER_BAD_REQUEST";
                case TIMEOUT -> "CHAT_TIMEOUT";
                case UNAVAILABLE -> "CHAT_PROVIDER_UNAVAILABLE";
            };
            if (cause instanceof ProviderQuotaGuard.QuotaException quota) return switch(quota.state()) {
                case RATE_LIMITED,QUOTA_EXHAUSTED -> "CHAT_PROVIDER_RATE_LIMIT";
                case AUTH_FAILED -> "CHAT_PROVIDER_AUTH";
                case DISABLED -> "CHAT_PROVIDER_BAD_REQUEST";
                default -> "CHAT_PROVIDER_UNAVAILABLE";
            };
            if (cause instanceof ApiException api) return switch(api.code()) {
                case 429 -> "CHAT_PROVIDER_RATE_LIMIT";
                case 400 -> "CHAT_PROVIDER_BAD_REQUEST";
                case 401,403 -> "CHAT_PROVIDER_AUTH";
                case 408,504 -> "CHAT_TIMEOUT";
                default -> "CHAT_PROVIDER_UNAVAILABLE";
            };
            if (cause instanceof InterruptedIOException || cause instanceof HttpTimeoutException) return "CHAT_TIMEOUT";
            if (cause instanceof AiChatTypes.InvalidResponseException) return "CHAT_INVALID_RESPONSE";
        }
        return "CHAT_UNAVAILABLE";
    }
    static Integer providerStatus(Throwable failure) {
        for(Throwable cause=failure;cause!=null;cause=cause.getCause()) {
            if(cause instanceof ChatProviderException provider)return provider.status();
            if(cause instanceof ApiException api)return api.code();
        }
        return null;
    }
    static String diagnostic(Throwable failure) {
        for(Throwable cause=failure;cause!=null;cause=cause.getCause()) {
            if(cause instanceof ChatProviderException provider)return provider.diagnosticCode();
            if(cause instanceof ProviderQuotaGuard.QuotaException quota)return "PROVIDER_"+quota.state().name();
            if(cause instanceof ApiException api)return "PROVIDER_HTTP_"+api.code();
            if(cause instanceof AiChatTypes.InvalidResponseException) {
                String code=java.util.Objects.toString(cause.getMessage(),"");
                return code.matches("[A-Z][A-Z0-9_]{0,119}")?code:"INVALID_RESPONSE";
            }
        }
        return "NONE";
    }
}

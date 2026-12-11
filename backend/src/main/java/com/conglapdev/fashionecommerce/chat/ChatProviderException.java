package com.conglapdev.fashionecommerce.chat;

import com.fasterxml.jackson.databind.JsonNode;
import java.net.http.HttpHeaders;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Contains no provider response text, credentials, or customer data. */
public final class ChatProviderException extends RuntimeException {
    public enum Category { BAD_REQUEST, AUTH, PAYMENT, RATE_LIMIT, QUOTA, TIMEOUT, UNAVAILABLE, CONFIGURATION }
    private final int status;
    private final Category category;
    private final Duration retryAfter;
    private final String providerCode;
    private String diagnosticDetail;

    public ChatProviderException(int status, Category category, Duration retryAfter) {
        this(status,category,retryAfter,null);
    }
    private ChatProviderException(int status, Category category, Duration retryAfter,String providerCode) {
        super("Chat provider failure: " + category.name());
        this.status = status;
        this.category = category;
        this.retryAfter = retryAfter;
        this.providerCode=providerCode;
    }
    public int status() { return status; }
    public Category category() { return category; }
    /** Exact provider code only; a generic HTTP 400 is still a terminal request error. */
    public boolean toolGenerationFailed() { return status==400&&"TOOL_USE_FAILED".equals(providerCode); }
    public boolean providerRequestRejected() { return status==400&&category==Category.BAD_REQUEST
            &&java.util.Set.of("GEMINI_SCHEMA_REJECTED","GEMINI_REQUEST_REJECTED").contains(providerCode==null?"":providerCode); }
    /** Classify only Gemini's HTTP request rejection; never retain or log arbitrary response text. */
    static ChatProviderException geminiBadRequest(String message) {
        String detail=message==null?"":message.toLowerCase(Locale.ROOT);
        if(detail.contains("api_key")||detail.contains("api key")
                ||detail.contains("unauthenticated")||detail.contains("permission_denied"))
            return new ChatProviderException(400,Category.AUTH,null,"GEMINI_CREDENTIAL_REJECTED");
        if(detail.contains("billing")||detail.contains("payment"))return new ChatProviderException(400,Category.PAYMENT,null,"GEMINI_BILLING_REJECTED");
        boolean schema=java.util.stream.Stream.of("schema","function_declarations","invalid json payload","tool_config","thinking_config").anyMatch(detail::contains);
        return new ChatProviderException(400,Category.BAD_REQUEST,null,schema?"GEMINI_SCHEMA_REJECTED":"GEMINI_REQUEST_REJECTED");
    }
    public Duration retryAfter() { return retryAfter; }
    public String diagnosticCode() { return providerCode==null?"PROVIDER_"+category.name():"PROVIDER_"+providerCode; }
    /** Sanitized provider explanation for explicitly opted-in synthetic evaluation only. */
    public String diagnosticDetail() { return diagnosticDetail; }

    public static ChatProviderException fromHttp(String provider,int status,HttpHeaders headers,JsonNode body,String credential) {
        var failure=fromHttp(provider,status,headers,body);
        String detail=body==null?"":body.path("error").path("message").asText("");
        if(credential!=null&&!credential.isBlank())detail=detail.replace(credential,"[REDACTED]");
        detail=detail.replaceAll("(?:sk-or-v1-|gsk_|AIza|AQ\\.)[A-Za-z0-9_.-]+","[REDACTED]").replaceAll("[\\p{Cntrl}]"," ");
        failure.diagnosticDetail=detail.substring(0,Math.min(600,detail.length()));
        return failure;
    }

    public static ChatProviderException fromHttp(String provider, int status, HttpHeaders headers, JsonNode body) {
        String code = body == null ? "" : body.path("error").path("code").asText("").toLowerCase(Locale.ROOT);
        String detail = body == null ? "" : body.path("error").path("message").asText("").toLowerCase(Locale.ROOT);
        String limitSource = body == null ? "" : body.path("error").path("metadata").path("limit_source").asText("").toLowerCase(Locale.ROOT);
        Category category = switch (status) {
            case 400, 404, 413, 422 -> Category.BAD_REQUEST;
            case 401 -> Category.AUTH;
            case 403 -> limitSource.contains("credit") ? Category.PAYMENT
                    : limitSource.contains("budget") ? Category.QUOTA : Category.AUTH;
            case 402 -> Category.PAYMENT;
            case 408, 504 -> Category.TIMEOUT;
            case 429 -> code.contains("quota") || detail.contains("per day") || detail.contains("per_day") || detail.contains("per-day")
                    || detail.contains("daily") || detail.contains("tokens per day") || detail.contains("limit: 0")
                    ? Category.QUOTA : Category.RATE_LIMIT;
            default -> status >= 500 ? Category.UNAVAILABLE : Category.BAD_REQUEST;
        };
        String providerCode=body==null?null:body.path("error").path("code").asText(null);
        if(providerCode==null&&body!=null)providerCode=body.path("error").path("type").asText(null);
        if(providerCode!=null&&providerCode.matches("[A-Za-z][A-Za-z0-9_]{0,70}"))providerCode=providerCode.toUpperCase(Locale.ROOT);
        else providerCode=null;
        return new ChatProviderException(status, category, parseRetryAfter(headers),providerCode);
    }
    private static Duration parseRetryAfter(HttpHeaders headers) {
        if (headers == null) return null;
        String value = headers.firstValue("Retry-After").orElse("");
        try {
            long seconds = Long.parseLong(value);
            return seconds < 0 ? null : Duration.ofSeconds(seconds);
        } catch (RuntimeException ignored) {
            try {
                Duration wait = Duration.between(Instant.now(), ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant());
                return wait.isNegative() ? Duration.ZERO : wait;
            } catch (RuntimeException invalid) { return null; }
        }
    }
}

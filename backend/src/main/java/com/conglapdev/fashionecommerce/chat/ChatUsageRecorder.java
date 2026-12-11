package com.conglapdev.fashionecommerce.chat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Receives metadata only; no prompt, tool arguments, customer text or credentials. */
public final class ChatUsageRecorder {
    private static final Logger log=LoggerFactory.getLogger(ChatUsageRecorder.class);
    private final Consumer<Map<String,Object>> sink;

    public ChatUsageRecorder(ObjectMapper json) {
        Objects.requireNonNull(json);
        var mapper=json.copy();
        sink=event->{try{log.info("Chat AI usage {}",mapper.writeValueAsString(event));}
            catch(Exception unavailable){log.warn("Chat AI usage event could not be recorded");}};
    }
    public ChatUsageRecorder(ObjectMapper json,Consumer<Map<String,Object>> sink) {
        Objects.requireNonNull(json);this.sink=Objects.requireNonNull(sink);
    }

    public void request(UUID turnId,int sequence,String phase,ChatProviderProfile profile,ChatGeneration generation,
                        long latencyMs,int toolCalls,String errorCategory) {
        request(turnId,sequence,phase,profile,generation,latencyMs,toolCalls,errorCategory,null);
    }
    public void request(UUID turnId,int sequence,String phase,ChatProviderProfile profile,ChatGeneration generation,
                        long latencyMs,int toolCalls,String errorCategory,Long reservationEstimate) {
        request(turnId,sequence,phase,profile,generation,latencyMs,toolCalls,errorCategory,reservationEstimate,null,null);
    }
    public void request(UUID turnId,int sequence,String phase,ChatProviderProfile profile,ChatGeneration generation,
                        long latencyMs,int toolCalls,String errorCategory,Long reservationEstimate,Integer providerStatus,String errorReason) {
        var event=base("request",turnId,profile);var usage=generation.usage();
        event.put("requestSequence",sequence);event.put("phase",safe(phase,40));
        event.put("servedModel",safe(generation.servedModel(),160));event.put("providerRequestId",safe(generation.requestId(),160));
        event.put("inputTokens",usage.inputTokens());event.put("outputTokens",usage.outputTokens());
        event.put("reasoningTokens",usage.reasoningTokens());event.put("cachedInputTokens",usage.cachedInputTokens());
        event.put("totalTokens",usage.totalTokens());event.put("usageAvailable",usage.available());
        event.put("reservationEstimate",reservationEstimate);event.put("latencyMs",latencyMs);event.put("toolCalls",toolCalls);
        event.put("finishReason",safe(generation.finishReason(),80));event.put("errorCategory",safe(errorCategory,80));
        event.put("providerStatus",providerStatus!=null&&providerStatus>=100&&providerStatus<=599?providerStatus:null);
        event.put("errorReason",safe(errorReason,120));
        emit(event);
    }

    public void turn(UUID turnId,ChatProviderProfile profile,long requests,long knownTokens,long missingUsage,
                     long latencyMs,long toolCalls,boolean success,String errorCategory) {
        var event=base("turn",turnId,profile);
        event.put("requests",requests);event.put("knownTokens",knownTokens);event.put("requestsMissingUsage",missingUsage);
        event.put("latencyMs",latencyMs);event.put("toolCalls",toolCalls);event.put("success",success);
        event.put("errorCategory",safe(errorCategory,80));emit(event);
    }

    static Long actualTotal(ChatGeneration.Usage usage) {
        if(usage.totalTokens()!=null)return usage.totalTokens();
        if(usage.inputTokens()==null||usage.outputTokens()==null)return null;
        return Math.addExact(usage.inputTokens(),usage.outputTokens());
    }
    static long knownTokens(ChatGeneration.Usage usage) {
        Long total=actualTotal(usage);
        return total==null?Math.addExact(Objects.requireNonNullElse(usage.inputTokens(),0L),Objects.requireNonNullElse(usage.outputTokens(),0L)):total;
    }
    private static Map<String,Object> base(String type,UUID turnId,ChatProviderProfile profile) {
        var event=new LinkedHashMap<String,Object>();event.put("event",type);event.put("turnId",turnId.toString());
        event.put("provider",safe(profile.provider(),40));event.put("requestedModel",safe(profile.model(),160));return event;
    }
    private static String safe(String value,int maximum) {
        if(value==null||value.length()>maximum||!value.matches("[A-Za-z0-9._:/-]+")
                ||value.startsWith("gsk_")||value.startsWith("sk-")||value.startsWith("AIza")||value.startsWith("AQ."))return null;
        return value;
    }
    private void emit(Map<String,Object> event) {
        try{sink.accept(java.util.Collections.unmodifiableMap(event));}
        catch(RuntimeException unavailable){log.warn("Chat AI usage event could not be recorded");}
    }
}

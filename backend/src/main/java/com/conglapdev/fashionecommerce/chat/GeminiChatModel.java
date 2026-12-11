package com.conglapdev.fashionecommerce.chat;

import com.fasterxml.jackson.databind.*;
import com.google.genai.Client;
import com.google.genai.types.*;
import jakarta.annotation.PreDestroy;
import java.util.*;
import java.util.function.BooleanSupplier;
import org.springframework.beans.factory.annotation.Value;

public class GeminiChatModel implements ChatModel, AutoCloseable {
    static final String UNDERSTAND_THINKING="LOW",CONSULTATION_THINKING="MEDIUM";
    static final int MAX_OUTPUT_TOKENS=8192;
    static Map<String,Object> generationProfile(){return Map.of("thinkingByPhase",Map.of("understand",UNDERSTAND_THINKING,"consultation",CONSULTATION_THINKING),"maxOutputTokens",MAX_OUTPUT_TOKENS,"temperature","PROVIDER_DEFAULT","providerAttempts",1);}
    static final String POLICY=ChatPolicy.SYSTEM;
    private final Client client;
    private final String model;
    private final ObjectMapper json;
    @org.springframework.beans.factory.annotation.Autowired
    public GeminiChatModel(ObjectMapper json,@Value("${app.chat.api-key:}") String key,@Value("${app.chat.model:gemini-3.5-flash-lite}") String model) {
        this(json,model,key.isBlank()?null:Client.builder().apiKey(key).httpOptions(HttpOptions.builder().apiVersion("v1beta").timeout(18000).retryOptions(HttpRetryOptions.builder().attempts(1).build()).build()).build());
    }
    GeminiChatModel(ObjectMapper json,String model,Client client) {this.json=json.copy().enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);this.model=model;this.client=client;}
    @Override public NativeTurn open(Object input,BooleanSupplier cancelled,long deadline) {
        if(client==null)throw new IllegalStateException("Chat is not configured");
        return new NativeTurn() {
            final List<Content> history=new ArrayList<>(List.of(Content.fromParts(Part.fromText(encode(ChatInputs.boundedContext(json.valueToTree(ChatInputs.payload(input))))))));
            int generations;
            boolean closed;
            AiChatTypes.Intent intent=ChatToolDefinitions.inputIntent(json.valueToTree(ChatInputs.payload(input)));
            Map<String,Integer> usage=Map.of();
            ChatGeneration metadata=ChatGeneration.unknown();
            public List<Call> next(List<String> allowed) {
                check();if(++generations>5)throw AiChatTypes.invalid("Tool budget exceeded");
                usage=Map.of();metadata=ChatGeneration.unknown();
                var declarations=allowed.stream().map(name->{if(!AiSchemas.TOOLS.containsKey(name))throw AiChatTypes.invalid();
                    return FunctionDeclaration.builder().name(name).description(ChatToolDefinitions.description(name)).parametersJsonSchema(ChatToolDefinitions.parameters(name,intent,"gemini")).build();}).toList();
                long remaining=Math.max(1,Math.min(18000,(deadline-System.nanoTime())/1_000_000));
                boolean understanding=allowed.size()==1&&allowed.contains("understand_turn");
                var thinking=model.startsWith("gemini-2.5-")?ThinkingConfig.builder().thinkingBudget(0).build():ThinkingConfig.builder().thinkingLevel(understanding?UNDERSTAND_THINKING:CONSULTATION_THINKING).build();
                var configBuilder=GenerateContentConfig.builder().systemInstruction(Content.fromParts(Part.fromText(ChatPolicy.forFunctions(allowed,intent)+(understanding?ChatToolDefinitions.UNDERSTAND_GUIDANCE:"")))).maxOutputTokens(MAX_OUTPUT_TOKENS)
                        .thinkingConfig(thinking).httpOptions(HttpOptions.builder().timeout((int)remaining).retryOptions(HttpRetryOptions.builder().attempts(1).build()).build())
                        .tools(List.of(Tool.builder().functionDeclarations(declarations).build())).toolConfig(ToolConfig.builder().functionCallingConfig(FunctionCallingConfig.builder().mode("ANY").build()).build());
                if(model.startsWith("gemini-2.5-"))configBuilder.temperature(0f);
                GenerateContentResponse response;
                try {response=client.models.generateContent(model,List.copyOf(history),configBuilder.build());}
                catch(com.google.genai.errors.ApiException rejected) {
                    if(rejected.code()==400)throw ChatProviderException.geminiBadRequest(rejected.getMessage());
                    throw rejected;
                }
                check();
                var counters=new LinkedHashMap<String,Integer>();
                response.usageMetadata().ifPresent(u->{u.promptTokenCount().ifPresent(n->counters.put("promptTokens",n));u.candidatesTokenCount().ifPresent(n->counters.put("outputTokens",n));u.totalTokenCount().ifPresent(n->counters.put("totalTokens",n));});
                usage=Map.copyOf(counters);
                var measured=response.usageMetadata().map(u->new ChatGeneration.Usage(u.promptTokenCount().map(Integer::longValue).orElse(null),u.candidatesTokenCount().map(Integer::longValue).orElse(null),u.thoughtsTokenCount().map(Integer::longValue).orElse(null),u.cachedContentTokenCount().map(Integer::longValue).orElse(null),u.totalTokenCount().map(Integer::longValue).orElse(null))).orElse(ChatGeneration.Usage.unknown());
                metadata=new ChatGeneration("gemini",model,response.modelVersion().orElse(model),measured,null,response.responseId().orElse(null));
                var candidate=response.candidates().filter(c->!c.isEmpty()).map(List::getFirst)
                        .orElseThrow(()->AiChatTypes.invalid("MODEL_NO_CANDIDATES"));
                String finishReason=candidate.finishReason().map(Object::toString).orElse("UNSPECIFIED");
                metadata=new ChatGeneration("gemini",model,metadata.servedModel(),measured,finishReason,metadata.requestId());
                var content=candidate.content().orElseThrow(()->AiChatTypes.invalid("MODEL_NO_CONTENT_"+finishReason));
                history.add(content); // Preserve the complete original model Content, including opaque thought signatures.
                var calls=new ArrayList<Call>();
                IllegalStateException rejected=null;
                for(var part:content.parts().orElse(List.of()))if(part.functionCall().isPresent()) {
                    var call=part.functionCall().get();String name=call.name().orElseThrow(()->AiChatTypes.invalid("MODEL_FUNCTION_NAME_MISSING"));
                    if(!allowed.contains(name))throw AiChatTypes.invalid("MODEL_UNEXPECTED_FUNCTION");
                    var arguments=ChatArgumentsValidator.normalizeOptionalFinishNulls(name,json.valueToTree(call.args().orElse(Map.of())));
                    try {ChatArgumentsValidator.validate(name,arguments);}
                    catch(AiChatTypes.InvalidResponseException invalid){rejected=invalid;}
                    calls.add(new Call(call.id().orElse(null),name,arguments));
                }
                if(calls.isEmpty())throw AiChatTypes.invalid("MODEL_NO_FUNCTION_CALL_"+finishReason);
                if(rejected!=null)throw new ChatRejectedToolCalls(calls,rejected);
                return calls;
            }
            public void respond(Call call,Object result) {
                check();
                if(call.name().equals("understand_turn"))intent=ChatToolDefinitions.acceptedIntent(json.valueToTree(result));
                var fields=json.<Map<String,Object>>convertValue(result,json.getTypeFactory().constructMapType(LinkedHashMap.class,String.class,Object.class));
                var function=FunctionResponse.builder().name(call.name()).response(fields);if(call.id()!=null)function.id(call.id());
                var parts=new ArrayList<Part>();var previous=history.getLast();
                if(previous.role().orElse("").equals("user")&&previous.parts().orElse(List.of()).stream().allMatch(p->p.functionResponse().isPresent())) {
                    parts.addAll(previous.parts().orElse(List.of()));history.removeLast();
                }
                parts.add(Part.builder().functionResponse(function.build()).build());
                history.add(Content.builder().role("user").parts(parts).build());
            }
            public int remainingGenerations(){return 5-generations;}
            public Map<String,Integer> lastUsage(){return usage;}
            public ChatGeneration lastGeneration(){return metadata;}
            public long inputTokenEstimate(List<String> allowed){
                var schemas=allowed.stream().map(name->ChatToolDefinitions.parameters(name,intent,"gemini")).toList();
                String policy=ChatPolicy.forFunctions(allowed,intent)+(allowed.equals(List.of("understand_turn"))?ChatToolDefinitions.UNDERSTAND_GUIDANCE:"");
                return (com.google.genai.JsonSerializable.toJsonString(history).getBytes(java.nio.charset.StandardCharsets.UTF_8).length+policy.getBytes(java.nio.charset.StandardCharsets.UTF_8).length+encode(schemas).getBytes(java.nio.charset.StandardCharsets.UTF_8).length+2L)/3+128;
            }
            public void close(){closed=true;history.clear();}
            void check(){
                if(closed)throw new java.util.concurrent.CancellationException();
                if(cancelled.getAsBoolean()||Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
                if(System.nanoTime()>=deadline)throw new IllegalStateException("Chat turn deadline exceeded",new java.net.http.HttpTimeoutException("Chat turn deadline exceeded"));
            }
        };
    }
    private String encode(Object value){try{return json.writeValueAsString(value);}catch(Exception error){throw AiChatTypes.invalid();}}
    @PreDestroy public void close(){if(client!=null)client.close();}
}

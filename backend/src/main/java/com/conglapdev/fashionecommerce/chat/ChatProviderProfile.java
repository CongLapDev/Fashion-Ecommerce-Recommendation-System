package com.conglapdev.fashionecommerce.chat;

import java.net.URI;
import java.time.Duration;
import java.util.Locale;

/** Wire settings only. Account eligibility and free-model checks belong to the provider policy. */
public record ChatProviderProfile(String provider, URI baseUrl, String apiKey, String model,
                                  int maxOutputTokens, Duration timeout, int contextLimit,
                                  String reasoningEffort, Boolean reasoningEnabled) {
    public ChatProviderProfile(String provider,URI baseUrl,String apiKey,String model,int maxOutputTokens,
                               Duration timeout,int contextLimit,String reasoningEffort) {
        this(provider,baseUrl,apiKey,model,maxOutputTokens,timeout,contextLimit,reasoningEffort,null);
    }
    public ChatProviderProfile {
        if (provider == null || baseUrl == null || model == null || model.isBlank()
                || apiKey == null || (apiKey.isBlank() && !"gemini".equalsIgnoreCase(provider)) || timeout == null || timeout.isNegative()
                || timeout.isZero() || maxOutputTokens < 1 || contextLimit <= maxOutputTokens
                || baseUrl.getHost() == null || baseUrl.getUserInfo() != null
                || baseUrl.getQuery() != null || baseUrl.getFragment() != null)
            throw new IllegalArgumentException("Invalid chat provider configuration");
        provider = provider.toLowerCase(Locale.ROOT);
        if (!provider.equals("groq") && !provider.equals("openrouter") && !provider.equals("gemini"))
            throw new IllegalArgumentException("Unsupported chat provider");
        if(reasoningEnabled!=null&&(!provider.equals("openrouter")||!java.util.Set.of(
                "nvidia/nemotron-3.5-super-vl:free","nvidia/nemotron-3.5-lightning:free","google/gemma-4-31b-it:free").contains(model)))
            throw new IllegalArgumentException("Unverified reasoning control");
        if (reasoningEffort != null && !reasoningEffort.isBlank()) {
            var supported=provider.equals("groq")&&model.equals("qwen/qwen3.8-27b")
                    ?java.util.Set.of("none","default","low","medium","high")
                    :provider.equals("groq")&&(model.equals("openai/gpt-oss-120b")||model.equals("openai/gpt-oss-20b"))
                    ?java.util.Set.of("low","medium","high"):java.util.Set.<String>of();
            if(!supported.contains(reasoningEffort))throw new IllegalArgumentException("Unsupported chat reasoning configuration");
        }
        boolean loopback = baseUrl.getHost().equals("localhost") || baseUrl.getHost().equals("127.0.0.1")
                || baseUrl.getHost().equals("[::1]") || baseUrl.getHost().equals("::1");
        if (!baseUrl.getScheme().equals("https") && !(loopback && baseUrl.getScheme().equals("http")))
            throw new IllegalArgumentException("Invalid chat provider transport");
        if (apiKey.indexOf('\r') >= 0 || apiKey.indexOf('\n') >= 0)
            throw new IllegalArgumentException("Invalid chat credential");
    }

    @Override public String toString() {
        return "ChatProviderProfile[provider=" + provider + ", model=" + model + ", credentials=REDACTED]";
    }
}

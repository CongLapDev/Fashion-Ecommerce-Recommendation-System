package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class ChatProviderConfigurationTest {
    @Test void verifiedLocalGeminiQuotaOverridesSafetyDefaultsWithoutChangingOtherProviders() {
        var settings=new HashMap<>(Map.of("CHAT_PROVIDER","gemini","GEMINI_RPM","15","GEMINI_TPM","250000",
                "GEMINI_RPD","500","GEMINI_TPD","5000000","CHAT_FALLBACK_PROVIDERS","groq,openrouter"));
        var limits=ChatProviderConfiguration.limits(settings::get);
        assertThat(limits).isEqualTo(new ProviderQuotaGuard.Limits(15,250000,500,5000000,Duration.ofMinutes(2)));
        settings.put("CHAT_PROVIDER","groq");assertThat(ChatProviderConfiguration.limits(settings::get).tpm()).isEqualTo(8000);
        settings.put("CHAT_PROVIDER","openrouter");assertThat(ChatProviderConfiguration.limits(settings::get).rpd()).isEqualTo(50);
        assertThat(ChatProviderConfiguration.limits(Map.<String,String>of()::get).rpd()).isEqualTo(20);
        settings.put("CHAT_PROVIDER","gemini");settings.put("GEMINI_RPM","0");
        assertThatThrownBy(()->ChatProviderConfiguration.limits(settings::get)).isInstanceOf(IllegalArgumentException.class);
    }
    @Test void incompleteOptionalProvidersAreSkippedAndUnknownNamesAreRejected() throws Exception {
        var json=new ObjectMapper();var redis=mock(StringRedisTemplate.class);
        ChatModel configured=ChatProviderConfiguration.registry(json,redis,Map.of("CHAT_FALLBACK_PROVIDERS","groq,openrouter,gemini")::get);
        try(var registry=(ChatProviderRegistry)configured) {
            assertThat(registry.providers()).containsExactly("gemini");
        }
        assertThatThrownBy(()->ChatProviderConfiguration.registry(json,redis,Map.of("CHAT_FALLBACK_PROVIDERS","paid-provider")::get))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(redis);
    }

    @Test void validFallbackOrderIsDeduplicatedAndBudgetsStayProviderSpecific() {
        var settings=new HashMap<String,String>();
        settings.put("CHAT_FALLBACK_PROVIDERS","groq,openrouter,groq,gemini");
        for(String provider:List.of("GROQ","OPENROUTER")) {
            settings.put(provider+"_API_KEY","fixture-key");settings.put(provider+"_FREE_PLAN_CONFIRMED","true");
            settings.put(provider+"_FREE_VERIFIED_ON",java.time.LocalDate.now(java.time.ZoneOffset.UTC).toString());
        }
        settings.put("OPENROUTER_NO_PAID_FEATURES_CONFIRMED","true");settings.put("GEMINI_RPM","12");settings.put("GROQ_RPM","22");
        try(var registry=(ChatProviderRegistry)ChatProviderConfiguration.registry(new ObjectMapper(),mock(StringRedisTemplate.class),settings::get)) {
            assertThat(registry.providers()).containsExactly("gemini","groq","openrouter");
        }
        assertThat(ChatProviderConfiguration.limits(settings::get).rpm()).isEqualTo(12);
        settings.put("CHAT_PROVIDER","groq");assertThat(ChatProviderConfiguration.limits(settings::get).rpm()).isEqualTo(22);
    }
    @Test void springCreatesExactlyOneSelectedChatModelWithoutExternalCalls() {
        for(String provider:List.of("gemini","groq","openrouter")) {
            new ApplicationContextRunner().withUserConfiguration(ChatProviderConfiguration.class)
                    .withBean(ObjectMapper.class,ObjectMapper::new)
                    .withBean(StringRedisTemplate.class,()->mock(StringRedisTemplate.class))
                    .withPropertyValues("app.chat.provider="+provider,"app.chat.api-key=fixture-key",
                            "app.chat.groq.api-key=fixture-key","app.chat.openrouter.api-key=fixture-key")
                    .run(context->{assertThat(context).hasNotFailed();assertThat(context).hasSingleBean(ChatModel.class);});
        }
    }
    @Test void defaultIsNativeGeminiAndOfflineMetadataNeedsNoCredentials() {
        assertThat(ChatProviderConfiguration.configuredIdentity(Map.<String,String>of()::get)).containsEntry("provider","gemini");
        assertThat(ChatProviderConfiguration.generationProfile(Map.<String,String>of()::get)).isEqualTo(GeminiChatModel.generationProfile());
        try(var model=ChatProviderConfiguration.create(new ObjectMapper(),mock(StringRedisTemplate.class),Map.<String,String>of()::get)) {
            assertThat(model).isNotNull();
        }
    }

    @Test void selectedProvidersAreExplicitAndNoKeysAppearInProfiles() {
        for(String provider:List.of("groq","openrouter")) {
            var settings=Map.of("CHAT_PROVIDER",provider,provider.toUpperCase(Locale.ROOT)+"_API_KEY","fixture-private-credential");
            var profile=ChatProviderConfiguration.profile(settings::get);
            assertThat(profile.provider()).isEqualTo(provider);
            assertThat(profile.toString()).doesNotContain("fixture-private-credential");
            assertThat(ChatProviderConfiguration.generationProfile(Map.of("CHAT_PROVIDER",provider)::get)).containsEntry("provider",provider);
            try(var model=ChatProviderConfiguration.create(new ObjectMapper(),mock(StringRedisTemplate.class),settings::get)) {
                assertThat(model).isNotNull();
            }
        }
    }

    @Test void freeOnlyCannotBeDisabledAndMissingNewProviderKeyFailsClosed() {
        assertThatThrownBy(()->ChatProviderConfiguration.create(new ObjectMapper(),mock(StringRedisTemplate.class),Map.of("FREE_ONLY","false")::get)).hasMessageContaining("FREE_ONLY");
        assertThatThrownBy(()->ChatProviderConfiguration.profile(Map.of("CHAT_PROVIDER","groq")::get)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(()->ChatProviderConfiguration.profile(Map.of("CHAT_PROVIDER","auto")::get)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test void nativeGeminiCannotReserveLessOutputThanItsUnchangedSdkConfiguration() {
        assertThatThrownBy(()->ChatProviderConfiguration.profile(Map.of("GEMINI_MAX_OUTPUT_TOKENS","128")::get)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(()->ChatProviderConfiguration.profile(Map.of("GEMINI_TIMEOUT_MS","500")::get)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test void providerGenerationFingerprintIncludesContextAndTimeout() {
        var baseline=ChatProviderConfiguration.generationProfile(Map.of("CHAT_PROVIDER","groq")::get);
        var adjusted=ChatProviderConfiguration.generationProfile(Map.of("CHAT_PROVIDER","groq","GROQ_CONTEXT_LIMIT","65536","GROQ_TIMEOUT_MS","12000")::get);
        assertThat(adjusted).isNotEqualTo(baseline).containsEntry("contextLimit",65536L).containsEntry("timeoutMs",12000L);
    }

    @Test void unknownReasoningParametersAreRejectedBeforeTransport() {
        var allowed=Map.of("CHAT_PROVIDER","groq","GROQ_API_KEY","fixture-key","GROQ_REASONING_EFFORT","low");
        assertThat(ChatProviderConfiguration.profile(allowed::get).reasoningEffort()).isEqualTo("low");
        assertThatThrownBy(()->ChatProviderConfiguration.profile(Map.of("CHAT_PROVIDER","groq","GROQ_API_KEY","fixture-key","GROQ_REASONING_EFFORT","unsupported")::get)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(()->ChatProviderConfiguration.profile(Map.of("CHAT_PROVIDER","openrouter","OPENROUTER_API_KEY","fixture-key","OPENROUTER_REASONING_EFFORT","low")::get)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test void unconfirmedAccountCannotReachRedisOrInference() {
        var redis=mock(StringRedisTemplate.class);
        var settings=Map.of("CHAT_PROVIDER","groq","GROQ_API_KEY","fixture-key");
        try(var model=ChatProviderConfiguration.create(new ObjectMapper(),redis,settings::get);
            var turn=model.open(Map.of(),()->false,System.nanoTime()+Duration.ofSeconds(5).toNanos())) {
            assertThatThrownBy(()->turn.next(List.of("browse_catalog_overview"))).isInstanceOf(ChatProviderException.class);
            verifyNoInteractions(redis);
        }
    }

    @Test void applicationPropertiesOverrideFallbackEnvironmentNames() {
        var settings=Map.of("app.chat.provider","groq","CHAT_PROVIDER","openrouter","GROQ_API_KEY","fixture-key","app.chat.groq.model","openai/gpt-oss-20b");
        assertThat(ChatProviderConfiguration.profile(settings::get).model()).isEqualTo("openai/gpt-oss-20b");
        assertThat(ChatProviderConfiguration.limits(settings::get).tpm()).isEqualTo(8000);
    }

    @Test void neutralProviderFailuresKeepSafePublicCategories() {
        for(var category:ChatProviderException.Category.values()) {
            var failure=new ChatProviderException(429,category,Duration.ofSeconds(1));
            assertThat(ChatFailure.code(failure)).startsWith("CHAT_");
            assertThat(ChatFailure.providerStatus(failure)).isEqualTo(429);
        }
        assertThat(ChatFailure.code(new ProviderQuotaGuard.QuotaException(ProviderQuotaGuard.State.QUOTA_EXHAUSTED,Duration.ofHours(1),"PROVIDER_QUOTA_BLOCKED"))).isEqualTo("CHAT_PROVIDER_RATE_LIMIT");
    }

    @Test void optedInProviderDiagnosticRedactsCredentialsAndNeverChangesPublicMessage() throws Exception {
        var body=new ObjectMapper().readTree("{\"error\":{\"code\":\"tool_use_failed\",\"message\":\"Tool validation failed fixture-private-key gsk_othercredential\"}}");
        var failure=ChatProviderException.fromHttp("groq",400,java.net.http.HttpHeaders.of(Map.of(),(a,b)->true),body,"fixture-private-key");
        assertThat(ChatFailure.diagnostic(failure)).isEqualTo("PROVIDER_TOOL_USE_FAILED");
        assertThat(failure.diagnosticDetail()).contains("Tool validation failed").doesNotContain("fixture-private-key","gsk_othercredential");
        assertThat(failure.getMessage()).doesNotContain("Tool validation failed","fixture-private-key");
    }
}

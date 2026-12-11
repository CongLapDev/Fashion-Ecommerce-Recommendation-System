package com.conglapdev.fashionecommerce.chat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.time.*;
import java.util.*;
import java.util.function.Function;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration(proxyBeanMethods=false)
public class ChatProviderConfiguration {
    @Bean(destroyMethod="close")
    @ConditionalOnMissingBean(ChatModel.class)
    ChatModel chatModel(ObjectMapper json, StringRedisTemplate redis, Environment environment) {
        return registry(json,redis,environment::getProperty);
    }

    static ChatModel registry(ObjectMapper json,StringRedisTemplate redis,Function<String,String> values) {
        var settings=new Settings(values);
        String primary=configuredIdentity(values).get("provider");
        String fallbacks=settings.value("app.chat.fallback-providers","CHAT_FALLBACK_PROVIDERS","");
        if(fallbacks.isBlank())return create(json,redis,values);
        var providers=new LinkedHashSet<String>();providers.add(primary);
        for(String name:fallbacks.split(",",-1)) {
            String provider=name.trim().toLowerCase(Locale.ROOT);
            if(!Set.of("gemini","groq","openrouter").contains(provider))throw new IllegalArgumentException("Invalid fallback provider list");
            providers.add(provider);
        }
        var entries=new ArrayList<ChatProviderRegistry.Entry>();
        try {
            for(String provider:providers) {
                GuardedChatModel candidate=null;
                try {
                    Function<String,String> scoped=key->Set.of("app.chat.provider","CHAT_PROVIDER").contains(key)?provider:values.apply(key);
                    candidate=create(json,redis,scoped);
                    if(!provider.equals(primary))candidate.verifyConfiguration();
                    var selected=candidate;
                    entries.add(new ChatProviderRegistry.Entry(provider,selected,selected::circuitState,selected::circuitAvailability));
                } catch(RuntimeException invalid) {
                    if(candidate!=null)candidate.close();
                    if(provider.equals(primary))throw invalid;
                    org.slf4j.LoggerFactory.getLogger(ChatProviderConfiguration.class)
                            .warn("Chat fallback provider skipped provider={} reason=INVALID_FREE_CONFIGURATION",provider);
                }
            }
            return new ChatProviderRegistry(entries);
        } catch(RuntimeException failure) {
            for(var entry:entries)try {((GuardedChatModel)entry.model()).close();}catch(RuntimeException cleanup){failure.addSuppressed(cleanup);}
            throw failure;
        }
    }

    public static GuardedChatModel create(ObjectMapper json, StringRedisTemplate redis, Function<String,String> values) {
        var settings=new Settings(values);
        if(!settings.bool("app.chat.free-only","FREE_ONLY",true))
            throw new IllegalArgumentException("FREE_ONLY must remain enabled");
        var profile=profile(values);
        String prefix=profile.provider().toUpperCase(Locale.ROOT);
        boolean confirmed=settings.bool("app.chat."+profile.provider()+".free-plan-confirmed",prefix+"_FREE_PLAN_CONFIRMED",false);
        if(profile.provider().equals("openrouter"))confirmed=confirmed&&settings.bool("app.chat.openrouter.no-paid-features-confirmed","OPENROUTER_NO_PAID_FEATURES_CONFIRMED",false);
        String verified=settings.value("app.chat."+profile.provider()+".verified-on",prefix+"_FREE_VERIFIED_ON","");
        LocalDate date;
        try {date=verified.isBlank()?null:LocalDate.parse(verified);}
        catch(DateTimeException invalid){throw new IllegalArgumentException("Invalid free-plan verification date");}
        var quotaLimits=limits(values);
        var eligibility=new ChatFreeOnlyPolicy(json,profile,true,confirmed,date,Clock.systemUTC());
        ChatModel delegate=null;
        try {
            delegate=profile.provider().equals("gemini")
                    ?new GeminiChatModel(json,profile.apiKey(),profile.model()):new OpenAiCompatibleChatModel(json,profile);
            return new GuardedChatModel(delegate,profile,eligibility,new ProviderQuotaGuard(redis),quotaLimits,
                    settings.value("app.chat."+profile.provider()+".account-group",prefix+"_QUOTA_ACCOUNT_GROUP","default"),new ChatUsageRecorder(json));
        } catch(RuntimeException failure) {
            try {eligibility.close();}catch(RuntimeException cleanup){failure.addSuppressed(cleanup);}
            if(delegate instanceof AutoCloseable resource)try {resource.close();}catch(Exception cleanup){failure.addSuppressed(cleanup);}
            throw failure;
        }
    }

    public static ChatProviderProfile profile(Function<String,String> values) {
        var settings=new Settings(values);
        String provider=settings.value("app.chat.provider","CHAT_PROVIDER","gemini").toLowerCase(Locale.ROOT);
        String prefix=provider.toUpperCase(Locale.ROOT), path="app.chat."+provider+".";
        String base=switch(provider){
            case "gemini"->"https://generativelanguage.googleapis.com/v1beta";
            case "groq"->"https://api.groq.com/openai/v1";
            case "openrouter"->"https://openrouter.ai/api/v1";
            default->throw new IllegalArgumentException("Unknown chat provider");
        };
        String modelDefault=switch(provider){case "gemini"->"gemini-3.5-flash-lite";case "groq"->"openai/gpt-oss-120b";default->"nvidia/nemotron-3.5-super-vl:free";};
        String model=settings.value(provider.equals("gemini")?"app.chat.model":path+"model",prefix+"_MODEL",modelDefault);
        String key=settings.value(provider.equals("gemini")?"app.chat.api-key":path+"api-key",prefix+"_API_KEY","");
        try {
            if(provider.equals("gemini")&&(settings.number(path+"max-output-tokens",prefix+"_MAX_OUTPUT_TOKENS",8192)!=8192
                    ||settings.number(path+"timeout-ms",prefix+"_TIMEOUT_MS",18000)!=18000
                    ||!settings.value(path+"reasoning-effort",prefix+"_REASONING_EFFORT","").isBlank()))
                throw new IllegalArgumentException("Native Gemini generation settings are preserved");
            return new ChatProviderProfile(provider,URI.create(settings.value(path+"base-url",prefix+"_BASE_URL",base)),key,model,
                    (int)settings.number(path+"max-output-tokens",prefix+"_MAX_OUTPUT_TOKENS",provider.equals("gemini")?8192:provider.equals("groq")?896:2048),
                    Duration.ofMillis(settings.number(path+"timeout-ms",prefix+"_TIMEOUT_MS",provider.equals("openrouter")?28000:18000)),
                    (int)settings.number(path+"context-limit",prefix+"_CONTEXT_LIMIT",provider.equals("openrouter")?1000000:131072),
                    settings.value(path+"reasoning-effort",prefix+"_REASONING_EFFORT",""),
                    provider.equals("openrouter")?settings.bool(path+"reasoning-enabled",prefix+"_REASONING_ENABLED",false):null);
        } catch(RuntimeException invalid){throw new IllegalArgumentException("Invalid chat provider settings");}
    }

    public static ProviderQuotaGuard.Limits limits(Function<String,String> values) {
        var settings=new Settings(values);
        String provider=settings.value("app.chat.provider","CHAT_PROVIDER","gemini").toLowerCase(Locale.ROOT);
        String path="app.chat."+provider+".", prefix=provider.toUpperCase(Locale.ROOT);
        // Local safety budgets, not account-verified upstream allowances. Override after checking the account.
        var defaults=switch(provider) {
            case "gemini"->new ProviderQuotaGuard.Limits(5,100000,20,1000000,Duration.ofMinutes(2));
            case "groq"->new ProviderQuotaGuard.Limits(30,8000,1000,200000,Duration.ofMinutes(2));
            case "openrouter"->new ProviderQuotaGuard.Limits(20,100000,50,1000000,Duration.ofMinutes(2));
            default->throw new IllegalArgumentException("Unknown chat provider");
        };
        return new ProviderQuotaGuard.Limits(settings.number(path+"rpm",prefix+"_RPM",defaults.rpm()),
                settings.number(path+"tpm",prefix+"_TPM",defaults.tpm()),settings.number(path+"rpd",prefix+"_RPD",defaults.rpd()),
                settings.number(path+"tpd",prefix+"_TPD",defaults.tpd()),defaults.reservationTtl());
    }

    public static Map<String,Object> generationProfile(Function<String,String> values) {
        var identity=configuredIdentity(values);
        if(identity.get("provider").equals("gemini"))return GeminiChatModel.generationProfile();
        var settings=new Settings(values);
        String provider=identity.get("provider"), prefix=provider.toUpperCase(Locale.ROOT),path="app.chat."+provider+".";
        return Map.of("provider",provider,"model",identity.get("model"),"maxOutputTokens",settings.number(path+"max-output-tokens",prefix+"_MAX_OUTPUT_TOKENS",provider.equals("groq")?896:2048),
                "reasoningEffort",settings.value(path+"reasoning-effort",prefix+"_REASONING_EFFORT",""),
                "timeoutMs",settings.number(path+"timeout-ms",prefix+"_TIMEOUT_MS",provider.equals("openrouter")?28000:18000),
                "reasoningEnabled",provider.equals("openrouter")?settings.bool(path+"reasoning-enabled",prefix+"_REASONING_ENABLED",false):"DEFAULT",
                "contextLimit",settings.number(path+"context-limit",prefix+"_CONTEXT_LIMIT",provider.equals("openrouter")?1000000:131072),
                "providerAttempts",1,"streaming",false,"freeOnly",true);
    }

    public static Map<String,String> configuredIdentity(Function<String,String> values) {
        var settings=new Settings(values);
        String provider=settings.value("app.chat.provider","CHAT_PROVIDER","gemini").toLowerCase(Locale.ROOT);
        String fallback=switch(provider){case "gemini"->"gemini-3.5-flash-lite";case "groq"->"openai/gpt-oss-120b";case "openrouter"->"nvidia/nemotron-3.5-super-vl:free";default->throw new IllegalArgumentException("Unknown chat provider");};
        return Map.of("provider",provider,"model",settings.value(provider.equals("gemini")?"app.chat.model":"app.chat."+provider+".model",provider.toUpperCase(Locale.ROOT)+"_MODEL",fallback));
    }

    private record Settings(Function<String,String> source) {
        String value(String property,String variable,String fallback) {
            String result=source.apply(property);
            if(result==null)result=source.apply(variable);
            return result==null?fallback:result.trim();
        }
        boolean bool(String property,String variable,boolean fallback) {
            String value=value(property,variable,Boolean.toString(fallback));
            if(!value.equalsIgnoreCase("true")&&!value.equalsIgnoreCase("false"))throw new IllegalArgumentException("Invalid chat boolean setting");
            return Boolean.parseBoolean(value);
        }
        long number(String property,String variable,long fallback) {
            try {long value=Long.parseLong(value(property,variable,Long.toString(fallback)));if(value<1||value>Integer.MAX_VALUE)throw new NumberFormatException();return value;}
            catch(NumberFormatException invalid){throw new IllegalArgumentException("Invalid chat numeric setting");}
        }
    }
}

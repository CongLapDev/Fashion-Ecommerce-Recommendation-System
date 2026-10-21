package com.conglapdev.fashionecommerce.recommendation.service;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import java.util.List;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
@Component
public class TelemetryRateLimiter {
    private final StringRedisTemplate redis;
    private final DefaultRedisScript<Long> script=new DefaultRedisScript<>();
    public TelemetryRateLimiter(StringRedisTemplate redis){this.redis=redis;script.setLocation(new ClassPathResource("redis/rate-limit-increment-v1.lua"));script.setResultType(Long.class);}
    public void check(java.util.UUID user){
        Long count;
        try{count=redis.execute(script,List.of("ratelimit:telemetry:"+user),"60");}
        catch(RuntimeException ex){throw new AppException(HttpStatus.SERVICE_UNAVAILABLE,"TELEMETRY_UNAVAILABLE","Telemetry unavailable");}
        if(count==null)throw new AppException(HttpStatus.SERVICE_UNAVAILABLE,"TELEMETRY_UNAVAILABLE","Telemetry unavailable");
        if(count>60)throw new AppException(HttpStatus.TOO_MANY_REQUESTS,"TELEMETRY_RATE_LIMITED","Telemetry rate limit exceeded");
    }
}

package com.conglapdev.fashionecommerce.shared.security;

import com.conglapdev.fashionecommerce.shared.exception.AppException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;

@Service
public class AuthProtectionService {
 private final StringRedisTemplate redis;
 private final Duration passwordResetCooldown;
 private final long passwordResetDailyLimit;
 public AuthProtectionService(StringRedisTemplate redis,
                              @Value("${app.security.password-reset-cooldown:PT5M}") Duration passwordResetCooldown,
                              @Value("${app.security.password-reset-daily-limit:5}") long passwordResetDailyLimit){
  this.redis=redis; this.passwordResetCooldown=passwordResetCooldown; this.passwordResetDailyLimit=passwordResetDailyLimit;
 }
 public void checkLogin(String email,String ip){if(count("auth:fail:"+email.toLowerCase()+":"+ip)>=5)throw new AppException(HttpStatus.TOO_MANY_REQUESTS,"LOGIN_TEMPORARILY_LOCKED","Too many failed login attempts. Try again later");}
 public void failedLogin(String email,String ip){increment("auth:fail:"+email.toLowerCase()+":"+ip,Duration.ofMinutes(15));}
 public void successfulLogin(String email,String ip){try{redis.delete("auth:fail:"+email.toLowerCase()+":"+ip);}catch(RuntimeException ignored){}}
 public boolean allowRequest(String ip){return increment("auth:rate:"+ip,Duration.ofMinutes(1))<=5;}
 public boolean allowPasswordReset(String email){
  String fingerprint=fingerprint(email);
  try{
   Boolean acquired=redis.opsForValue().setIfAbsent("auth:password-reset:cooldown:"+fingerprint,"1",passwordResetCooldown);
   if(Boolean.FALSE.equals(acquired))return false;
   if(acquired==null)return false;
   return increment("auth:password-reset:daily:"+fingerprint,Duration.ofDays(1))<=passwordResetDailyLimit;
  }catch(RuntimeException e){return false;}
 }
 private long count(String key){try{String v=redis.opsForValue().get(key);return v==null?0:Long.parseLong(v);}catch(RuntimeException e){return 0;}}
 private long increment(String key,Duration ttl){try{Long value=redis.opsForValue().increment(key);if(value!=null&&value==1)redis.expire(key,ttl);return value==null?0:value;}catch(RuntimeException e){return 0;}}
 private String fingerprint(String email){
  try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(email.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8)));}
  catch(NoSuchAlgorithmException e){throw new IllegalStateException("SHA-256 is not available",e);}
 }
}

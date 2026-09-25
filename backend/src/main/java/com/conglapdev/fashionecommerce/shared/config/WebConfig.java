package com.conglapdev.fashionecommerce.shared.config;
import com.conglapdev.fashionecommerce.shared.security.AuthRateLimitInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.*;
@Configuration
public class WebConfig implements WebMvcConfigurer{
 private final AuthRateLimitInterceptor limiter; public WebConfig(AuthRateLimitInterceptor l){limiter=l;}
 public void addInterceptors(InterceptorRegistry registry){registry.addInterceptor(limiter).addPathPatterns("/v1/auth/login","/v1/auth/register","/v1/auth/resend-verification","/v1/auth/forgot-password");}
}

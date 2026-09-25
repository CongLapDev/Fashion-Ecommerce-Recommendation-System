package com.conglapdev.fashionecommerce.shared.security;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.*;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.servlet.HandlerInterceptor;
import java.time.Instant;
import java.util.Map;
@Component
public class AuthRateLimitInterceptor implements HandlerInterceptor{
 private final AuthProtectionService protection; private final ObjectMapper json;
 public AuthRateLimitInterceptor(ObjectProvider<AuthProtectionService> p,ObjectMapper j){protection=p.getIfAvailable();json=j;}
 public boolean preHandle(HttpServletRequest req,HttpServletResponse res,Object handler)throws Exception{
  if(protection==null||!"POST".equals(req.getMethod())||protection.allowRequest(req.getRemoteAddr()))return true;
  res.setStatus(429);res.setContentType(MediaType.APPLICATION_JSON_VALUE);res.getWriter().write(json.writeValueAsString(Map.of("success",false,"error",Map.of("code","RATE_LIMITED","message","Too many requests","timestamp",Instant.now().toString(),"path",req.getRequestURI()))));return false;
 }
}

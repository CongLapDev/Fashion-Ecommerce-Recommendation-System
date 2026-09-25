package com.conglapdev.fashionecommerce.auth.service;

import com.conglapdev.fashionecommerce.shared.exception.AppException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Component;
import java.util.List;

@Component
public class NimbusGoogleIdentityVerifier implements GoogleIdentityVerifier {
 private final JwtDecoder decoder;
 public NimbusGoogleIdentityVerifier(@Value("${app.oauth.google.client-id}") String clientId){
  NimbusJwtDecoder d=NimbusJwtDecoder.withJwkSetUri("https://www.googleapis.com/oauth2/v3/certs").build();
  OAuth2TokenValidator<Jwt> issuer=jwt->List.of("accounts.google.com","https://accounts.google.com").contains(jwt.getIssuer().toString())?OAuth2TokenValidatorResult.success():OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token","Invalid Google issuer",null));
  OAuth2TokenValidator<Jwt> audience=jwt->jwt.getAudience().contains(clientId)?OAuth2TokenValidatorResult.success():OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token","Invalid Google audience",null));
  d.setJwtValidator(new DelegatingOAuth2TokenValidator<>(new JwtTimestampValidator(),issuer,audience)); decoder=d;
 }
 public GoogleIdentity verify(String credential){
  try{
   Jwt jwt=decoder.decode(credential);
   if(!Boolean.TRUE.equals(jwt.getClaimAsBoolean("email_verified")))throw invalid();
   return new GoogleIdentity(jwt.getSubject(),jwt.getClaimAsString("email"),jwt.getClaimAsString("name"),jwt.getClaimAsString("picture"));
  }catch(JwtException|NullPointerException e){throw invalid();}
 }
 private AppException invalid(){return new AppException(HttpStatus.UNAUTHORIZED,"INVALID_GOOGLE_TOKEN","Google credential is invalid");}
}

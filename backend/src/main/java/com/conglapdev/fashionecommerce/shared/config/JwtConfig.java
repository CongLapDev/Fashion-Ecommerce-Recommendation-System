package com.conglapdev.fashionecommerce.shared.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.*;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

@Configuration
public class JwtConfig {
 @Bean SecretKey jwtSecretKey(@Value("${app.security.jwt.secret}") String encoded){
  byte[] bytes;
  try{bytes=Base64.getDecoder().decode(encoded);}catch(IllegalArgumentException e){throw new IllegalStateException("JWT_SECRET must be Base64",e);}
  if(bytes.length<32)throw new IllegalStateException("JWT_SECRET must contain at least 256 bits");
  return new SecretKeySpec(bytes,"HmacSHA256");
 }
 @Bean JwtEncoder jwtEncoder(SecretKey key){return new NimbusJwtEncoder(new ImmutableSecret<>(key));}
 @Bean JwtDecoder jwtDecoder(SecretKey key,@Value("${app.security.jwt.issuer}") String issuer, com.conglapdev.fashionecommerce.shared.read.UserReadPort users){
  NimbusJwtDecoder decoder=NimbusJwtDecoder.withSecretKey(key).macAlgorithm(org.springframework.security.oauth2.jose.jws.MacAlgorithm.HS256).build();
  decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(issuer),
      new com.conglapdev.fashionecommerce.shared.security.UserSecurityTokenValidator(users))); return decoder;
 }
}

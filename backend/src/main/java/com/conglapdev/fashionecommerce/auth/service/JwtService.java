package com.conglapdev.fashionecommerce.auth.service;

import com.conglapdev.fashionecommerce.user.entity.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import java.time.*;
import java.util.List;

@Service
public class JwtService {
 private final JwtEncoder encoder; private final Duration expiration; private final String issuer;
 public JwtService(JwtEncoder encoder,@Value("${app.security.jwt.access-expiration}") Duration expiration,@Value("${app.security.jwt.issuer}") String issuer){this.encoder=encoder;this.expiration=expiration;this.issuer=issuer;}
 public String issue(User user){
  Instant now=Instant.now(); List<String> roles=user.getRoles().stream().map(r->r.getName()).sorted().toList();
  JwtClaimsSet claims=JwtClaimsSet.builder().issuer(issuer).subject(user.getId().toString()).issuedAt(now).expiresAt(now.plus(expiration)).claim("email",user.getEmail()).claim("roles",roles).claim("securityVersion",user.getSecurityVersion()).build();
  return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(() -> "HS256").build(),claims)).getTokenValue();
 }
 public long expiresIn(){return expiration.toSeconds();}
}

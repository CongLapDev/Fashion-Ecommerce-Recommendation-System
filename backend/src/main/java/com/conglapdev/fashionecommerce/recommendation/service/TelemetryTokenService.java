package com.conglapdev.fashionecommerce.recommendation.service;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Clock;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class TelemetryTokenService {
    public record Claims(int version,UUID userId,UUID responseId,UUID renderId,UUID productId,String poolSource,
            String fallbackReason,String placement,int position,String itemOrigin,String provenance,long expiresAt) {}
    private final byte[] key;
    private final ObjectMapper json;
    private final Clock clock;
    private final String provenance;
    public TelemetryTokenService(ObjectMapper json,Clock clock,
            @Value("${app.recommendation.telemetry.secret:${app.security.jwt.secret}}") String secret,
            @Value("${app.recommendation.telemetry.provenance:LIVE}") String provenance) {
        this.json=json;this.clock=clock;this.provenance=provenance;
        if(!Set.of("LIVE","TEST").contains(provenance))throw new IllegalArgumentException("Invalid telemetry provenance");
        try{key=MessageDigest.getInstance("SHA-256").digest(("recommendation-telemetry-v1:"+secret).getBytes(StandardCharsets.UTF_8));}
        catch(GeneralSecurityException ex){throw new IllegalStateException(ex);}
    }
    public String issue(UUID user,UUID response,UUID render,UUID product,String pool,String fallback,String placement,int position,String origin){
        if(!TelemetryMetadata.valid(placement,pool,origin,position))throw new IllegalArgumentException("Invalid telemetry metadata");
        try {
            var claims=new Claims(1,user,response,render,product,pool,fallback,placement,position,origin,provenance,clock.instant().plusSeconds(900).getEpochSecond());
            String body=Base64.getUrlEncoder().withoutPadding().encodeToString(json.writeValueAsBytes(claims));
            return body+"."+Base64.getUrlEncoder().withoutPadding().encodeToString(sign(body));
        }catch(Exception ex){throw new IllegalStateException("Cannot sign telemetry metadata",ex);}
    }
    public Claims verify(String token,UUID user,UUID render,UUID product){
        try {
            String[] parts=token.split("\\.",-1);
            if(parts.length!=2||!MessageDigest.isEqual(sign(parts[0]),Base64.getUrlDecoder().decode(parts[1])))throw new IllegalArgumentException();
            Claims c=json.readValue(Base64.getUrlDecoder().decode(parts[0]),Claims.class);
            if(c.version()!=1||c.expiresAt()<=clock.instant().getEpochSecond()||!user.equals(c.userId())||!render.equals(c.renderId())
                    ||!product.equals(c.productId())||!provenance.equals(c.provenance())
                    ||!TelemetryMetadata.valid(c.placement(),c.poolSource(),c.itemOrigin(),c.position()))throw new IllegalArgumentException();
            return c;
        }catch(Exception ex){throw new AppException(HttpStatus.BAD_REQUEST,"TELEMETRY_TOKEN_INVALID","Invalid or expired telemetry metadata");}
    }
    private byte[] sign(String body) throws GeneralSecurityException {
        Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(key,"HmacSHA256"));return mac.doFinal(body.getBytes(StandardCharsets.US_ASCII));
    }
}

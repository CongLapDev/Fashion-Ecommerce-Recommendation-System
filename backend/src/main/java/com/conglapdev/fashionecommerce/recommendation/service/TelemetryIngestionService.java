package com.conglapdev.fashionecommerce.recommendation.service;
import com.conglapdev.fashionecommerce.recommendation.dto.TelemetryBatch;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.read.TelemetryAudienceReader;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
public class TelemetryIngestionService {
    private final JdbcTemplate jdbc;private final TelemetryTokenService tokens;private final TelemetryAudienceReader audience;
    private final TelemetryRateLimiter limiter;private final Clock clock;
    public TelemetryIngestionService(JdbcTemplate jdbc,TelemetryTokenService tokens,TelemetryAudienceReader audience,TelemetryRateLimiter limiter,Clock clock){this.jdbc=jdbc;this.tokens=tokens;this.audience=audience;this.limiter=limiter;this.clock=clock;}
    @Transactional
    public int ingest(UUID user,TelemetryBatch batch){
        if(!audience.isCustomerOnly(user))throw new AppException(HttpStatus.FORBIDDEN,"TELEMETRY_CUSTOMER_ONLY","Customer-only telemetry");
        limiter.check(user);
        var sorted=batch.events().stream().sorted(Comparator.comparing((TelemetryBatch.Event e)->e.renderId().toString())
                .thenComparing(e->e.productId().toString()).thenComparing(e->e.eventType()==TelemetryBatch.EventType.IMPRESSION?0:1)).toList();
        for(var event:sorted){
            var c=tokens.verify(event.token(),user,event.renderId(),event.productId());var at=Timestamp.from(clock.instant());
            if(event.eventType()==TelemetryBatch.EventType.IMPRESSION||event.implicit())jdbc.update("""
                INSERT INTO recommendation_telemetry(response_id,render_id,user_id,product_id,placement,pool_source,fallback_reason,
                    position,item_origin,event_type,is_implicit,provenance,occurred_at)
                VALUES (?,?,?,?,?,?,?,?,?,'IMPRESSION',?,?,?) ON CONFLICT (user_id,render_id,product_id,event_type) DO NOTHING
                """,c.responseId(),c.renderId(),user,c.productId(),c.placement(),c.poolSource(),c.fallbackReason(),c.position(),c.itemOrigin(),event.implicit(),c.provenance(),at);
            if(event.eventType()==TelemetryBatch.EventType.CLICK){
                int changed=jdbc.update("""
                    INSERT INTO recommendation_telemetry(response_id,render_id,user_id,product_id,placement,pool_source,fallback_reason,
                        position,item_origin,event_type,is_implicit,provenance,occurred_at,impression_id)
                    SELECT response_id,render_id,user_id,product_id,placement,pool_source,fallback_reason,position,item_origin,
                        'CLICK',?,provenance,?,id FROM recommendation_telemetry
                    WHERE user_id=? AND render_id=? AND product_id=? AND event_type='IMPRESSION' AND response_id=?
                    ON CONFLICT (user_id,render_id,product_id,event_type) DO NOTHING
                    """,event.implicit(),at,user,c.renderId(),c.productId(),c.responseId());
                if(changed==0&&jdbc.queryForObject("SELECT count(*) FROM recommendation_telemetry WHERE user_id=? AND render_id=? AND product_id=? AND event_type='IMPRESSION' AND response_id=?",Long.class,user,c.renderId(),c.productId(),c.responseId())==0)
                    throw new AppException(HttpStatus.CONFLICT,"TELEMETRY_IMPRESSION_REQUIRED","Click requires an impression");
            }
        }
        return sorted.size();
    }
}

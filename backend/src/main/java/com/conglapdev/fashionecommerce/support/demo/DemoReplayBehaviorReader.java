package com.conglapdev.fashionecommerce.support.demo;

import com.conglapdev.fashionecommerce.user.service.UserBehaviorReader;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Fixture-only input adapter: reuse the real scoring engine without mixing benchmark runs. */
@Component
@Primary
@Profile("demo-replay")
public class DemoReplayBehaviorReader implements UserBehaviorReader {
    private final UserBehaviorReader delegate;
    private final String run;

    public DemoReplayBehaviorReader(@Qualifier("userEventPersistenceService") UserBehaviorReader delegate,
            @Value("${seed-run-id:}") String run, JdbcTemplate jdbc,
            @Value("${spring.data.redis.database:0}") int redisIndex) {
        RecommendationDemoSeedRunner.validateTarget(jdbc.queryForObject("SELECT current_database()",String.class),redisIndex);
        if(!run.matches("[a-z0-9-]{1,24}")||run.equals("phase10f-v1")) throw new IllegalArgumentException("Separate replay run required");
        this.delegate=delegate;this.run=run;
    }

    List<BehaviorEvent> scoped(List<BehaviorEvent> events,Instant boundary) {
        return events.stream().filter(e->Boolean.TRUE.equals(e.metadata().get("synthetic")))
                .filter(e->run.equals(e.metadata().get("seedRunId")))
                .filter(e->e.createdAt().isBefore(boundary)).toList();
    }
    @Override public List<BehaviorEvent> findByUserUpTo(UUID user,Instant b) {return scoped(delegate.findByUserUpTo(user,b),b);}
    @Override public List<BehaviorEvent> findAllUpTo(Instant b) {return scoped(delegate.findAllUpTo(b),b);}
    @Override public List<BehaviorEvent> findRecentByUser(UUID user,int limit) {return findByUserUpTo(user,Instant.now()).stream().sorted(java.util.Comparator.comparing(BehaviorEvent::createdAt).reversed()).limit(limit).toList();}
    @Override public List<BehaviorEvent> findRecentBySession(UUID session,int limit) {return scoped(delegate.findRecentBySession(session,limit),Instant.now());}
    @Override public Set<UUID> findPurchasedProductIds(UUID user) {return findByUserUpTo(user,Instant.now()).stream().filter(e->e.eventType()==com.conglapdev.fashionecommerce.user.entity.UserEventType.PURCHASE).map(BehaviorEvent::productId).collect(java.util.stream.Collectors.toSet());}
    @Override public List<UUID> findUsersWithBehavior(Instant b) {return findAllUpTo(b).stream().map(BehaviorEvent::userId).filter(java.util.Objects::nonNull).distinct().toList();}
    @Override public boolean hasBehaviorEvents(Instant b) {return !findAllUpTo(b).isEmpty();}
}

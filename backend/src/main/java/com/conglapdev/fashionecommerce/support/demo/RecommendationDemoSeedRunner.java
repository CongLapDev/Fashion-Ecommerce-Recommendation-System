package com.conglapdev.fashionecommerce.support.demo;

import com.conglapdev.fashionecommerce.recommendation.service.CandidateScoringService;
import com.conglapdev.fashionecommerce.recommendation.service.RecommendationPrecomputeCoordinator;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** Explicit fixture-only SQL, never enabled by a normal application profile. */
@Component
@Profile("demo-seed")
@ConditionalOnProperty(name="app.demo-seed.enabled", havingValue="true")
public class RecommendationDemoSeedRunner implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(RecommendationDemoSeedRunner.class);
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;
    private final PasswordEncoder passwords;
    private final ObjectMapper json;
    private final RecommendationPrecomputeCoordinator coordinator;
    private final CandidateScoringService scoring;
    private final StringRedisTemplate redis;
    private final String password;
    private final int redisIndex;
    private String run;
    private final Set<String> sessionKeys=new HashSet<>();

    public RecommendationDemoSeedRunner(JdbcTemplate jdbc, TransactionTemplate transactions, PasswordEncoder passwords,
            ObjectMapper json, RecommendationPrecomputeCoordinator coordinator, CandidateScoringService scoring,
            StringRedisTemplate redis, @Value("${DEMO_SEED_PASSWORD:}") String password,
            @Value("${spring.data.redis.database:0}") int redisIndex) {
        this.jdbc=jdbc; this.transactions=transactions; this.passwords=passwords; this.json=json;
        this.coordinator=coordinator; this.scoring=scoring; this.redis=redis; this.password=password; this.redisIndex=redisIndex;
    }

    public static void validateTarget(String database, int redisIndex) {
        if (!"fashion_ecommerce_demo_db".equals(database) || redisIndex != 14)
            throw new IllegalStateException("Demo seed requires exact demo DB and isolated Redis DB14");
    }

    public static UUID fixtureId(String run, String name) {
        return UUID.nameUUIDFromBytes(("fashion-demo:"+run+":"+name).getBytes(StandardCharsets.UTF_8));
    }

    @Override public void run(ApplicationArguments args) {
        validateTarget(jdbc.queryForObject("SELECT current_database()", String.class), redisIndex);
        run=args.containsOption("seed-run-id") ? args.getOptionValues("seed-run-id").getFirst() : "phase10f-v1";
        if (!run.matches("[a-z0-9-]{1,24}")) throw new IllegalArgumentException("Invalid seedRunId");
        if (args.containsOption("reset")) {
            transactions.executeWithoutResult(status -> reset());
            for (String persona : List.of("a","b","c0","admin")) redis.delete("rec:"+fixtureId(run,persona));
            redis.delete("rec:trending");
            sessionKeys.forEach(redis::delete);
            log.info("DEMO_RESET seedRunId={} completed; only owned synthetic accounts/events removed",run);
            return;
        }
        if (args.containsOption("replay")) { replay(); return; }
        if (password.length()<12 || password.length()>72) throw new IllegalArgumentException("DEMO_SEED_PASSWORD must have 12..72 characters");
        transactions.executeWithoutResult(status -> seed());
        coordinator.recompute(fixtureId(run,"a"));
        coordinator.recompute(fixtureId(run,"b"));
        scoring.rebuildTrending(Instant.now());
        log.info("DEMO_SEEDED seedRunId={} accounts=4; C0 remains cold; no catalog changes",run);
    }

    private void account(String persona, boolean admin) {
        UUID id=fixtureId(run,persona);
        String email="demo-"+persona+"-"+run+"@example.test";
        String username="demo-"+persona+"-"+run;
        String marker="[synthetic:"+run+"] Persona "+persona;
        jdbc.update("""
            INSERT INTO users(id,email,username,password_hash,full_name,email_verified_at,status)
            VALUES (?,?,?,?,?,now(),'ACTIVE') ON CONFLICT(id) DO NOTHING
            """,id,email,username,passwords.encode(password),marker);
        Integer owned=jdbc.queryForObject("SELECT count(*) FROM users WHERE id=? AND email=? AND username=? AND full_name=?",
                Integer.class,id,email,username,marker);
        if (owned==null || owned!=1) throw new IllegalStateException("Unowned account collision");
        jdbc.update("INSERT INTO user_roles(user_id,role_id) SELECT ?,id FROM roles WHERE name='ROLE_CUSTOMER' ON CONFLICT DO NOTHING",id);
        if(admin) jdbc.update("INSERT INTO user_roles(user_id,role_id) SELECT ?,id FROM roles WHERE name='ROLE_ADMIN' ON CONFLICT DO NOTHING",id);
    }

    private void seed() {
        for(String persona:List.of("a","b","c0","admin")) account(persona,persona.equals("admin"));
        Instant anchor=Instant.now().truncatedTo(ChronoUnit.DAYS);
        persona("a",List.of("Áo thun nam","Áo sơ mi nam"),List.of("MRM Manlywear","Novelty","ĐŨI VIỆT"),false,anchor);
        persona("b",List.of("Giày thể thao nam","Giày thể thao nữ"),List.of("Bee Gee","DINCOX"),true,anchor);
    }

    private record Pick(UUID id,UUID category,UUID brand,BigDecimal price) {}

    private void persona(String persona,List<String> categories,List<String> brands,boolean expensive,Instant anchor) {
        List<Pick> selected=new ArrayList<>();
        for(String category:categories) {
            List<Pick> choices=jdbc.query("""
                SELECT p.id,p.category_id,p.brand_id,p.base_price FROM products p
                JOIN categories c ON c.id=p.category_id JOIN brands b ON b.id=p.brand_id
                WHERE p.status='ACTIVE' AND c.is_active AND b.is_active AND c.name=?
                  AND b.name IN (%s)
                  AND (SELECT count(*) FROM products q WHERE q.brand_id=p.brand_id AND q.status='ACTIVE')>=3
                  AND EXISTS(SELECT 1 FROM product_variants v JOIN inventory i ON i.variant_id=v.id
                             WHERE v.product_id=p.id AND v.is_active AND i.quantity-i.reserved_quantity>0)
                ORDER BY p.base_price %s,p.id
                """.formatted(String.join(",",Collections.nCopies(brands.size(),"?")),expensive?"DESC":"ASC"),
                (row,index)->new Pick(row.getObject(1,UUID.class),row.getObject(2,UUID.class),row.getObject(3,UUID.class),row.getBigDecimal(4)),
                java.util.stream.Stream.concat(java.util.stream.Stream.of(category),brands.stream()).toArray());
            if(expensive) {
                for(String brand:brands) {
                    UUID brandId=jdbc.queryForObject("SELECT id FROM brands WHERE name=?",UUID.class,brand);
                    var picks=choices.stream().filter(p->p.brand().equals(brandId)).limit(3).toList();
                    if(picks.size()!=3) throw new IllegalStateException("Insufficient active stock for persona B");
                    selected.addAll(picks);
                }
            } else selected.addAll(choices.stream().limit(6).toList());
        }
        if(selected.size()!=12 || selected.stream().map(Pick::id).distinct().count()!=12
                || selected.stream().map(Pick::brand).distinct().count()<2) throw new IllegalStateException("Invalid persona coverage");
        List<String> categoryIds=selected.stream().map(p->p.category().toString()).distinct().toList();
        List<String> brandIds=selected.stream().map(p->p.brand().toString()).distinct().toList();
        for(int n=0;n<selected.size();n++) {
            Pick p=selected.get(n);
            Instant time=anchor.minus(6-n/2,ChronoUnit.DAYS).plus(10+n%2,ChronoUnit.HOURS);
            event(persona,p,"VIEW_PRODUCT",n*2,time,categoryIds,brandIds);
            event(persona,p,n%2==0?"ADD_TO_CART":"ADD_TO_WISHLIST",n*2+1,time.plus(10,ChronoUnit.MINUTES),categoryIds,brandIds);
        }
    }

    private void event(String persona,Pick p,String type,int n,Instant time,List<String> categories,List<String> brands) {
        int sequence=(persona.equals("a")?0:24)+n;
        Map<String,Object> metadata=Map.of("synthetic",true,"seedRunId",run,"idempotencyKey","SEED:"+run+":"+sequence,
                "brandId",p.brand().toString(),"price",p.price(),"persona",persona,"preferredCategoryIds",categories,"preferredBrandIds",brands);
        try {
            jdbc.update("""
                INSERT INTO user_events(id,user_id,event_type,product_id,category_id,metadata,created_at)
                VALUES (?,?,?,?,?,CAST(? AS jsonb),?) ON CONFLICT DO NOTHING
                """,fixtureId(run,persona+"-event-"+n),fixtureId(run,persona),type,p.id(),p.category(),json.writeValueAsString(metadata),Timestamp.from(time));
        } catch(com.fasterxml.jackson.core.JsonProcessingException failure) { throw new IllegalStateException(failure); }
    }

    private void reset() {
        for(String persona:List.of("a","b","c0","admin")) {
            UUID id=fixtureId(run,persona);
            Integer owned=jdbc.queryForObject("SELECT count(*) FROM users WHERE id=? AND email=? AND full_name=?",Integer.class,
                    id,"demo-"+persona+"-"+run+"@example.test","[synthetic:"+run+"] Persona "+persona);
            if(owned!=null&&owned==1) {
                jdbc.queryForList("SELECT DISTINCT session_id FROM user_events WHERE user_id=? AND session_id IS NOT NULL",String.class,id)
                        .forEach(session->sessionKeys.add("sess:"+UUID.fromString(session)+":recent"));
                jdbc.update("DELETE FROM user_events WHERE user_id=?",id); // Also removes real UI smoke on this owned fixture.
                jdbc.update("DELETE FROM security_audit_logs WHERE user_id=?",id);
                jdbc.update("DELETE FROM users WHERE id=?",id);
            }
        }
    }

    private void replay() {
        for(String persona:List.of("a","b")) {
            UUID user=fixtureId(run,persona);
            var held=jdbc.queryForMap("SELECT product_id,created_at FROM user_events WHERE user_id=? AND metadata->>'seedRunId'=? AND event_type IN ('ADD_TO_CART','ADD_TO_WISHLIST') ORDER BY created_at DESC,id DESC LIMIT 1",user,run);
            Instant t=((Timestamp)held.get("created_at")).toInstant();
            Instant b=t.truncatedTo(ChronoUnit.DAYS).plus((t.atZone(java.time.ZoneOffset.UTC).getHour()/6)*6,ChronoUnit.HOURS);
            scoring.recomputeUser(user,b);
            log.info("DEMO_REPLAY persona={} target={} batch={} heldOut={}",persona,held.get("product_id"),b,t);
        }
    }
}

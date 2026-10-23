package com.conglapdev.fashionecommerce.recommendation.service;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.auth.service.JwtService;
import com.conglapdev.fashionecommerce.recommendation.dto.*;
import com.conglapdev.fashionecommerce.recommendation.model.*;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.user.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.*;
import java.sql.Timestamp;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.*;

// Do not cache a context whose class-owned database/Redis container is stopped after this class.
@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest @AutoConfigureMockMvc @ActiveProfiles("test")
@Import({TestMessagingConfig.class,TelemetryPostgresIntegrationTest.TimeConfig.class}) @Testcontainers
class TelemetryPostgresIntegrationTest {
    static final Instant NOW=Instant.parse("2026-10-21T05:00:00Z");
    @Container static final PostgreSQLContainer<?> PG=new PostgreSQLContainer<>("postgres:16-alpine");
    @DynamicPropertySource static void database(DynamicPropertyRegistry r){r.add("spring.datasource.url",PG::getJdbcUrl);r.add("spring.datasource.username",PG::getUsername);r.add("spring.datasource.password",PG::getPassword);r.add("spring.datasource.driver-class-name",PG::getDriverClassName);r.add("spring.flyway.enabled",()->"true");r.add("spring.jpa.hibernate.ddl-auto",()->"validate");r.add("spring.jpa.properties.hibernate.dialect",()->"org.hibernate.dialect.PostgreSQLDialect");}
    @TestConfiguration static class TimeConfig { @Bean @Primary Clock telemetryClock(){return Clock.fixed(NOW,ZoneOffset.UTC);} }
    @Autowired JdbcTemplate jdbc;@Autowired TelemetryTokenService tokens;@Autowired TelemetryIngestionService ingest;
    @Autowired RecommendationMetricsService metrics;@Autowired PreferenceSnapshotStore snapshots;
    @Autowired MockMvc mvc;@Autowired ObjectMapper json;@Autowired JwtService jwt;@Autowired UserRepository users;
    @Autowired StringRedisTemplate redis;@Autowired RecommendationPresentationService presentation;
    UUID customer,admin,product,category,brand;
    @BeforeEach void setup(){
        jdbc.execute("TRUNCATE users,products,categories,brands CASCADE");
        customer=user("customer","ACTIVE",true,"ROLE_CUSTOMER");admin=user("admin","ACTIVE",true,"ROLE_ADMIN");
        category=UUID.randomUUID();brand=UUID.randomUUID();product=UUID.randomUUID();
        jdbc.update("INSERT INTO categories(id,name,slug) VALUES (?,'QA','qa')",category);jdbc.update("INSERT INTO brands(id,name,slug) VALUES (?,'QA','qa')",brand);
        jdbc.update("INSERT INTO products(id,category_id,brand_id,name,slug,base_price,status) VALUES (?,?,?,'QA Shirt','qa-shirt',100000,'ACTIVE')",product,category,brand);
        when(redis.execute(any(DefaultRedisScript.class),anyList(),anyString())).thenReturn(1L);
    }
    UUID user(String name,String status,boolean verified,String role){UUID id=UUID.randomUUID();jdbc.update("INSERT INTO users(id,email,username,password_hash,full_name,status,email_verified_at) VALUES (?,?,?,?,?,?,?)",id,name+"@example.test",name,"fixture",name,status,verified?Timestamp.from(NOW):null);jdbc.update("INSERT INTO user_roles SELECT ?,id FROM roles WHERE name=?",id,role);return id;}
    MetricsQuery today(){return new MetricsQuery("today",null,null,NOW,null,null,null);}
    TelemetryBatch.Event event(UUID render,UUID id,TelemetryBatch.EventType type,boolean implicit,String pool){return new TelemetryBatch.Event(render,id,tokens.issue(customer,render,render,id,pool,pool.equals("PERSONALIZED")?null:"NO_PERSONALIZED_POOL","HOME",1,"POOL"),type,implicit);}
    void send(TelemetryBatch.Event...events){ingest.ingest(customer,new TelemetryBatch(List.of(events)));}
    long count(String type){return jdbc.queryForObject("SELECT count(*) FROM recommendation_telemetry WHERE event_type=?",Long.class,type);}
    @Test void tokenCannotBeTamperedReplayedForDifferentUserProductRenderOrAfterExpiry(){
        UUID render=UUID.randomUUID();var e=event(render,product,TelemetryBatch.EventType.IMPRESSION,false,"PERSONALIZED");
        assertThat(tokens.verify(e.token(),customer,render,product).position()).isEqualTo(1);
        assertThatThrownBy(()->tokens.verify("x"+e.token(),customer,render,product)).isInstanceOf(AppException.class);
        assertThatThrownBy(()->tokens.verify(e.token(),admin,render,product)).isInstanceOf(AppException.class);
        assertThatThrownBy(()->tokens.verify(e.token(),customer,UUID.randomUUID(),product)).isInstanceOf(AppException.class);
        assertThatThrownBy(()->tokens.verify(e.token(),customer,render,UUID.randomUUID())).isInstanceOf(AppException.class);
        var expired=new TelemetryTokenService(json,Clock.fixed(NOW.minusSeconds(901),ZoneOffset.UTC),"expiry-test","LIVE");
        var verifier=new TelemetryTokenService(json,Clock.fixed(NOW,ZoneOffset.UTC),"expiry-test","LIVE");
        assertThatThrownBy(()->verifier.verify(expired.issue(customer,render,render,product,"PERSONALIZED",null,"HOME",1,"POOL"),customer,render,product)).isInstanceOf(AppException.class);
    }
    @Test void implicitClickIsAtomicIdempotentAndDoesNotTouchFiveFactorEvents(){
        var e=event(UUID.randomUUID(),product,TelemetryBatch.EventType.CLICK,true,"PERSONALIZED");send(e,e);send(e);
        assertThat(count("IMPRESSION")).isEqualTo(1);assertThat(count("CLICK")).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM user_events",Long.class)).isZero();
        var result=metrics.overview(today()).counts();assertThat(result.impressions()).isEqualTo(1);assertThat(result.clickedImpressions()).isEqualTo(1);assertThat(result.ctr()).isEqualByComparingTo("100");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM recommendation_telemetry c JOIN recommendation_telemetry i ON i.id=c.impression_id WHERE c.event_type='CLICK' AND i.event_type='IMPRESSION'",Long.class)).isEqualTo(1);
    }
    @Test void explicitClickRequiresImpressionAndInvalidBatchRollsBackEverything(){
        var e=event(UUID.randomUUID(),product,TelemetryBatch.EventType.CLICK,false,"PERSONALIZED");
        assertThatThrownBy(()->send(e)).isInstanceOf(AppException.class);assertThat(count("CLICK")).isZero();
        var good=event(UUID.randomUUID(),product,TelemetryBatch.EventType.IMPRESSION,false,"PERSONALIZED");
        var bad=new TelemetryBatch.Event(UUID.randomUUID(),product,good.token(),TelemetryBatch.EventType.CLICK,true);
        assertThatThrownBy(()->send(good,bad)).isInstanceOf(AppException.class);assertThat(count("IMPRESSION")).isZero();
        send(new TelemetryBatch.Event(e.renderId(),product,e.token(),TelemetryBatch.EventType.IMPRESSION,false),e);assertThat(count("CLICK")).isEqualTo(1);
    }
    @Test void parallelRetryCreatesExactlyOneImpressionAndClick() throws Exception {
        var e=event(UUID.randomUUID(),product,TelemetryBatch.EventType.CLICK,true,"PERSONALIZED");
        var start=new CountDownLatch(1);var pool=Executors.newFixedThreadPool(2);
        try {var a=pool.submit(()->{start.await();send(e);return true;});var b=pool.submit(()->{start.await();send(e);return true;});start.countDown();assertThat(a.get(15,TimeUnit.SECONDS)).isTrue();assertThat(b.get(15,TimeUnit.SECONDS)).isTrue();}
        finally{pool.shutdownNow();}
        assertThat(count("IMPRESSION")).isEqualTo(1);assertThat(count("CLICK")).isEqualTo(1);
    }
    @Test void ctrIsWeightedNotAveragesAndWidgetRatioUsesObservedRenders(){
        UUID shared=UUID.randomUUID();send(event(shared,product,TelemetryBatch.EventType.CLICK,true,"PERSONALIZED"));
        send(event(shared,UUID.randomUUID(),TelemetryBatch.EventType.IMPRESSION,false,"CATALOG_FALLBACK"));
        for(int i=0;i<8;i++)send(event(UUID.randomUUID(),product,TelemetryBatch.EventType.IMPRESSION,false,"TRENDING"));
        var result=metrics.overview(today()).counts();assertThat(result.impressions()).isEqualTo(10);assertThat(result.ctr()).isEqualByComparingTo("10");assertThat(result.visibleRenders()).isEqualTo(9);assertThat(result.personalizedRenders()).isEqualTo(1);assertThat(result.personalizedRate()).isEqualByComparingTo("11.11");
        assertThat(metrics.products(today())).isEmpty();assertThat(metrics.products(new MetricsQuery("today",null,null,NOW,null,null,1))).hasSize(2);
        assertThat(metrics.series(today()).pools()).hasSize(3);
    }
    @Test void impressionCohortKeepsLaterClicksAtAsOfAndVietnamDayBoundary(){
        var e=event(UUID.randomUUID(),product,TelemetryBatch.EventType.CLICK,true,"PERSONALIZED");send(e);
        jdbc.update("UPDATE recommendation_telemetry SET occurred_at=? WHERE event_type='IMPRESSION'",Timestamp.from(Instant.parse("2026-10-20T17:00:00Z")));
        jdbc.update("UPDATE recommendation_telemetry SET occurred_at=? WHERE event_type='CLICK'",Timestamp.from(NOW.plusSeconds(1)));
        assertThat(metrics.overview(today()).counts().ctr()).isZero();
        jdbc.update("UPDATE recommendation_telemetry SET occurred_at=? WHERE event_type='CLICK'",Timestamp.from(NOW));assertThat(metrics.overview(today()).counts().ctr()).isEqualByComparingTo("100");
        jdbc.update("UPDATE recommendation_telemetry SET occurred_at=? WHERE event_type='IMPRESSION'",Timestamp.from(Instant.parse("2026-10-20T16:59:59.999999Z")));
        assertThat(metrics.overview(today()).counts().impressions()).isZero();assertThat(metrics.overview(today()).counts().ctr()).isNull();
    }
    @Test void legacyAndTestRowsNeverEnterLiveMetrics(){
        send(event(UUID.randomUUID(),product,TelemetryBatch.EventType.CLICK,true,"PERSONALIZED"));jdbc.update("UPDATE recommendation_telemetry SET provenance='TEST'");
        jdbc.update("INSERT INTO recommendation_logs(user_id,type,source,product_ids) VALUES (?,'IMPRESSION','personalized','[]'::jsonb)",customer);
        assertThat(metrics.overview(today()).counts().impressions()).isZero();assertThat(metrics.overview(today()).counts().ctr()).isNull();assertThat(metrics.overview(today()).measurementStartedAt()).isNull();
    }
    @Test void coverageUsesSameVerifiedCustomerOnlyAudienceAndVersionedProfiles(){
        user("unverified","ACTIVE",false,"ROLE_CUSTOMER");user("banned","BANNED",true,"ROLE_CUSTOMER");
        var other=user("other","ACTIVE",true,"ROLE_CUSTOMER");
        var dual=user("dual","ACTIVE",true,"ROLE_CUSTOMER");jdbc.update("INSERT INTO user_roles SELECT ?,id FROM roles WHERE name='ROLE_ADMIN'",dual);
        jdbc.update("INSERT INTO user_preference_snapshots(user_id) VALUES (?)",other);
        assertThat(metrics.coverage().coveredCustomers()).isZero();
        snapshots.upsert(new PreferenceSnapshot(customer,Map.of(),Map.of(),PricePreference.empty(),0,NOW.minusSeconds(10)));
        var c=metrics.coverage();assertThat(c.eligibleCustomers()).isEqualTo(2);assertThat(c.coveredCustomers()).isEqualTo(1);assertThat(c.coverage()).isEqualByComparingTo("50");assertThat(c.freshWithin24h()).isEqualTo(1);
        jdbc.update("UPDATE user_preference_snapshots SET price_preference='{}'::jsonb WHERE user_id=?",customer);assertThat(metrics.coverage().coveredCustomers()).isZero();
    }
    @Test void httpGuardsBatchValidationAndRateLimits() throws Exception {
        var body=json.writeValueAsString(new TelemetryBatch(List.of(event(UUID.randomUUID(),product,TelemetryBatch.EventType.CLICK,true,"PERSONALIZED"))));
        mvc.perform(post("/v1/recommendations/telemetry").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isUnauthorized());
        mvc.perform(post("/v1/recommendations/telemetry").header("Authorization",token(admin)).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
        mvc.perform(post("/v1/recommendations/telemetry").header("Authorization",token(customer)).contentType(MediaType.APPLICATION_JSON).content("{\"events\":[]}")).andExpect(status().isBadRequest());
        when(redis.execute(any(DefaultRedisScript.class),anyList(),anyString())).thenReturn(61L);
        mvc.perform(post("/v1/recommendations/telemetry").header("Authorization",token(customer)).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isTooManyRequests());assertThat(count("IMPRESSION")).isZero();
        when(redis.execute(any(DefaultRedisScript.class),anyList(),anyString())).thenReturn(null);
        mvc.perform(post("/v1/recommendations/telemetry").header("Authorization",token(customer)).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isServiceUnavailable());
        for(String route:List.of("overview","series","products","coverage"))mvc.perform(get("/v1/admin/recommendation-metrics/"+route).header("Authorization",token(admin))).andExpect(status().isOk());
        mvc.perform(get("/v1/admin/recommendation-metrics/overview").header("Authorization",token(customer))).andExpect(status().isForbidden());
        mvc.perform(get("/v1/admin/recommendation-metrics/overview").param("range","custom").param("from","2020-01-01").param("to","2026-10-21").header("Authorization",token(admin))).andExpect(status().isBadRequest());
    }
    @Test void responseTokensAreCustomerOnlyAndLegacyFieldsRemain(){
        var item=new RecommendationServingService.RecommendationItem(product,BigDecimal.ONE,BigDecimal.ONE,"personalized","PERSONALIZED",null,"POOL");var result=new RecommendationServingService.RecommendationResult(List.of(item),"personalized",12);
        var customerJwt=org.springframework.security.oauth2.jwt.Jwt.withTokenValue("fixture").header("alg","HS256").subject(customer.toString()).claim("roles",List.of("ROLE_CUSTOMER")).build();
        var response=presentation.present(result,customerJwt,"PDP");assertThat(response.source()).isEqualTo("personalized");assertThat(response.recommendations().getFirst().telemetryToken()).isNotBlank();
        assertThat(tokens.verify(response.recommendations().getFirst().telemetryToken(),customer,response.renderId(),product).placement()).isEqualTo("PDP");
        assertThat(presentation.present(result,null,"HOME").recommendations().getFirst().telemetryToken()).isNull();
        var adminJwt=org.springframework.security.oauth2.jwt.Jwt.withTokenValue("fixture").header("alg","HS256").subject(admin.toString()).claim("roles",List.of("ROLE_CUSTOMER","ROLE_ADMIN")).build();
        assertThat(presentation.present(result,adminJwt,"HOME").recommendations().getFirst().telemetryToken()).isNull();
    }
    String token(UUID id){return "Bearer "+jwt.issue(users.findById(id).orElseThrow());}
}

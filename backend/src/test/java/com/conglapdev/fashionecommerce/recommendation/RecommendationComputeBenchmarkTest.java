package com.conglapdev.fashionecommerce.recommendation;

import static org.assertj.core.api.Assertions.*;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.recommendation.service.CandidateScoringService;
import com.conglapdev.fashionecommerce.recommendation.service.RecommendationPrecomputeCoordinator;
import com.conglapdev.fashionecommerce.user.service.UserBehaviorReader;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Instant;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/** Opt-in measurement against a backed-up local clone only; never generates personas. */
@EnabledIfSystemProperty(named = "rec.benchmark.enabled", matches = "true")
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:postgresql://localhost:5432/rec_improvement_20261016",
        "spring.datasource.username=${DB_USERNAME:fashion_user}", "spring.datasource.password=${DB_PASSWORD:changeme}",
        "spring.datasource.driver-class-name=org.postgresql.Driver", "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect",
        "spring.jpa.show-sql=true", "spring.flyway.enabled=false", "spring.rabbitmq.port=1",
        "spring.data.redis.database=14", "spring.data.redis.password=${REDIS_PASSWORD:}",
        "app.recommendation.scheduler.enabled=false", "app.recommendation.purchase-backfill-enabled=false",
        "app.recommendation.freshness.enabled=false", "app.order.expiration-enabled=false",
        "app.zalopay.enabled=false", "app.zalopay.reconciliation-enabled=false"})
@ActiveProfiles("test")
@Import({TestMessagingConfig.class, RecommendationComputeBenchmarkTest.RealRedis.class})
class RecommendationComputeBenchmarkTest {
    private static final AtomicInteger SQL_COUNT = new AtomicInteger();
    @TestConfiguration static class RealRedis {
        @Bean @Primary StringRedisTemplate benchmarkRedis(RedisConnectionFactory connection) {
            return new StringRedisTemplate(connection);
        }
        @Bean static org.springframework.beans.factory.config.BeanPostProcessor countAllSql() {
            return new org.springframework.beans.factory.config.BeanPostProcessor() {
                @Override public Object postProcessAfterInitialization(Object bean, String name) {
                    if (!(bean instanceof javax.sql.DataSource)) return bean;
                    return java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(),
                            new Class<?>[]{javax.sql.DataSource.class}, (proxy, method, args) -> {
                                Object result;
                                try { result = method.invoke(bean, args); }
                                catch (java.lang.reflect.InvocationTargetException e) { throw e.getCause(); }
                                if (!(result instanceof java.sql.Connection connection)) return result;
                                return java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(),
                                        new Class<?>[]{java.sql.Connection.class}, (p, m, a) -> {
                                            try {
                                                Object value = m.invoke(connection, a);
                                                if (!(value instanceof java.sql.Statement statement)) return value;
                                                Class<?> type = statement instanceof java.sql.CallableStatement
                                                        ? java.sql.CallableStatement.class : statement instanceof java.sql.PreparedStatement
                                                        ? java.sql.PreparedStatement.class : java.sql.Statement.class;
                                                return java.lang.reflect.Proxy.newProxyInstance(getClass().getClassLoader(),
                                                        new Class<?>[]{type}, (sp, sm, sa) -> {
                                                            if (sm.getName().startsWith("execute")) SQL_COUNT.incrementAndGet();
                                                            try { return sm.invoke(statement, sa); }
                                                            catch (java.lang.reflect.InvocationTargetException e) { throw e.getCause(); }
                                                        });
                                            }
                                            catch (java.lang.reflect.InvocationTargetException e) { throw e.getCause(); }
                                        });
                            });
                }
            };
        }
    }
    @Autowired CandidateScoringService scoring;
    @Autowired RecommendationPrecomputeCoordinator coordinator;
    @Autowired UserBehaviorReader behavior;
    @Autowired JdbcTemplate jdbc;
    @Autowired MeterRegistry metrics;
    @Autowired com.conglapdev.fashionecommerce.recommendation.service.RecommendationComputeLock lock;
    @Autowired com.conglapdev.fashionecommerce.shared.read.UserReadPort userReader;

    @Test void measureWarmComputeTrendingAndActualBatchCompletion() throws Exception {
        assertThat(jdbc.queryForObject("SELECT current_database()", String.class)).isEqualTo("rec_improvement_20261016");
        var now = Instant.now();
        var users = behavior.findUsersWithBehavior(now);
        assertThat(users).isNotEmpty();
        var statements = SQL_COUNT;
        var user = users.getFirst();
        for (int i = 0; i < 5; i++) scoring.recomputeUser(user, now);
        measure("recomputeUser", statements, () -> scoring.recomputeUser(user, now));
        measure("rebuildTrending", statements, () -> scoring.rebuildTrending(now));
        double before = metrics.counter("recommendation.precompute.success").count();
        long start = System.nanoTime();
        coordinator.enqueueBatch();
        long deadline = start + java.time.Duration.ofSeconds(30).toNanos();
        while (metrics.counter("recommendation.precompute.success").count() < before + users.size()
                && System.nanoTime() < deadline) Thread.sleep(5);
        assertThat(metrics.counter("recommendation.precompute.success").count()).isEqualTo(before + users.size());
        System.out.printf("REC_BENCH batchUsers=%d completionMs=%.3f catalog=%d events=%d%n", users.size(),
                (System.nanoTime() - start) / 1_000_000.0,
                jdbc.queryForObject("SELECT count(*) FROM products", Integer.class),
                jdbc.queryForObject("SELECT count(*) FROM user_events", Integer.class));
        compareCompleteBatches();
    }

    private void compareCompleteBatches() throws Exception {
        // Reference reproduces pre-C1 global reads; no alternative algorithm or fixture generation.
        var legacyScoring = new CandidateScoringService(null, null, null, null, 1.0) {
            @Override public BatchScoringContext buildBatchContext(Instant time) {
                return new BatchScoringContext(java.util.List.of(), java.util.Map.of(), 0, 0);
            }
            @Override public java.util.List<com.conglapdev.fashionecommerce.recommendation.model.CandidateRecord>
                    recomputeUser(java.util.UUID user, Instant time, BatchScoringContext context) {
                return scoring.recomputeUser(user, time);
            }
            @Override public java.util.List<com.conglapdev.fashionecommerce.recommendation.model.CandidateRecord>
                    rebuildTrending(Instant time, BatchScoringContext context) { return scoring.rebuildTrending(time); }
        };
        for (boolean shared : new boolean[]{false, true}) {
            try (var worker = java.util.concurrent.Executors.newSingleThreadExecutor()) {
                var subject = new RecommendationPrecomputeCoordinator(shared ? scoring : legacyScoring, lock,
                        behavior, userReader, worker, new io.micrometer.core.instrument.simple.SimpleMeterRegistry());
                double[] times = new double[10];
                int minimum = Integer.MAX_VALUE, maximum = 0;
                for (int i = -2; i < 10; i++) {
                    SQL_COUNT.set(0);
                    long started = System.nanoTime();
                    subject.enqueueBatch();
                    // Barrier runs after the entire batch, including final trending refresh.
                    worker.submit(() -> {}).get(30, java.util.concurrent.TimeUnit.SECONDS);
                    if (i >= 0) {
                        times[i] = (System.nanoTime() - started) / 1_000_000.0;
                        minimum = Math.min(minimum, SQL_COUNT.get()); maximum = Math.max(maximum, SQL_COUNT.get());
                    }
                }
                Arrays.sort(times);
                System.out.printf("REC_BENCH completeBatch shared=%s samples=10 p50Ms=%.3f p95Ms=%.3f sqlMin=%d sqlMax=%d%n",
                        shared, times[4], times[9], minimum, maximum);
            }
        }
    }

    private void measure(String operation, AtomicInteger statements, Runnable computation) {
        double[] millis = new double[30];
        int[] queries = new int[30];
        for (int i = 0; i < millis.length; i++) {
            statements.set(0);
            long start = System.nanoTime();
            computation.run();
            millis[i] = (System.nanoTime() - start) / 1_000_000.0;
            queries[i] = statements.get();
        }
        Arrays.sort(millis);
        System.out.printf("REC_BENCH operation=%s samples=30 minMs=%.3f p50Ms=%.3f p95Ms=%.3f maxMs=%.3f queriesMin=%d queriesMax=%d%n",
                operation, millis[0], millis[14], millis[28], millis[29],
                Arrays.stream(queries).min().orElseThrow(), Arrays.stream(queries).max().orElseThrow());
    }
}

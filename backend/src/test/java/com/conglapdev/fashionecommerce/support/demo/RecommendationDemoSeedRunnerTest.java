package com.conglapdev.fashionecommerce.support.demo;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.conglapdev.fashionecommerce.recommendation.service.CandidateScoringService;
import com.conglapdev.fashionecommerce.recommendation.service.RecommendationPrecomputeCoordinator;
import org.junit.jupiter.api.Test;

class RecommendationDemoSeedRunnerTest {
    @Test void cohortResetTargetsExactly24OwnedUsersAndNeverOriginalPersonas() {
        var jdbc=mock(JdbcTemplate.class);
        var tx=mock(TransactionTemplate.class);
        var redis=mock(StringRedisTemplate.class);
        when(jdbc.queryForObject("SELECT current_database()",String.class)).thenReturn("fashion_ecommerce_demo_db");
        when(jdbc.queryForObject(anyString(),eq(Integer.class),any(),any(),any())).thenReturn(1);
        doAnswer(invocation->{Consumer<TransactionStatus> action=invocation.getArgument(0);action.accept(null);return null;})
                .when(tx).executeWithoutResult(any());
        var runner=new RecommendationDemoSeedRunner(jdbc,tx,mock(PasswordEncoder.class),new ObjectMapper(),
                mock(RecommendationPrecomputeCoordinator.class),mock(CandidateScoringService.class),redis,"",14);
        runner.run(new DefaultApplicationArguments("--reset","--cohort","--seed-run-id=phase10f-replay-v2"));
        verify(jdbc,times(24)).update(eq("DELETE FROM users WHERE id=?"),any(UUID.class));
        for(String persona:List.of("a","b","c0","admin"))
            verify(jdbc,never()).update("DELETE FROM users WHERE id=?",RecommendationDemoSeedRunner.fixtureId("phase10f-v1",persona));
        verify(redis).delete("rec:"+RecommendationDemoSeedRunner.fixtureId("phase10f-replay-v2","g3u5"));
    }
    @Test void cohortSelectionIsDeterministicIndependentOfScoresAndHasThreeUnseenHeldOutProducts() {
        var choices=java.util.stream.IntStream.range(0,30).boxed().toList();
        var first=RecommendationDemoSeedRunner.cohortSelection(choices,0,0);
        assertThat(first).hasSize(14).doesNotHaveDuplicates();
        assertThat(first).isEqualTo(RecommendationDemoSeedRunner.cohortSelection(choices,0,0));
        assertThat(first).isNotEqualTo(RecommendationDemoSeedRunner.cohortSelection(choices,0,1));
        assertThat(first.subList(11,14)).doesNotContainAnyElementsOf(first.subList(0,11));
        assertThatThrownBy(()->RecommendationDemoSeedRunner.cohortSelection(List.of(1,2),0,0))
                .isInstanceOf(IllegalStateException.class);
    }
    @Test void refusesDevAndSharedRedisEvenWhenProfileIsExplicit() {
        assertThatThrownBy(()->RecommendationDemoSeedRunner.validateTarget("fashion_ecommerce_db",14)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(()->RecommendationDemoSeedRunner.validateTarget("fashion_ecommerce_demo_db",0)).isInstanceOf(IllegalStateException.class);
        assertThatCode(()->RecommendationDemoSeedRunner.validateTarget("fashion_ecommerce_demo_db",14)).doesNotThrowAnyException();
    }
    @Test void ownershipIdentifiersAreDeterministicAndIsolatedByRun() {
        assertThat(RecommendationDemoSeedRunner.fixtureId("run1","a")).isEqualTo(RecommendationDemoSeedRunner.fixtureId("run1","a"));
        assertThat(RecommendationDemoSeedRunner.fixtureId("run1","a")).isNotEqualTo(RecommendationDemoSeedRunner.fixtureId("run2","a"));
    }
    @Test void resetDeletesOwnedAuditBeforeUserAndRemovesOwnedSessionProjection() {
        var jdbc=mock(JdbcTemplate.class);
        var tx=mock(TransactionTemplate.class);
        var redis=mock(StringRedisTemplate.class);
        when(jdbc.queryForObject("SELECT current_database()",String.class)).thenReturn("fashion_ecommerce_demo_db");
        when(jdbc.queryForObject(anyString(),eq(Integer.class),any(),any(),any())).thenReturn(1);
        String session="00000000-0000-0000-0000-000000000123";
        when(jdbc.queryForList(anyString(),eq(String.class),any(UUID.class))).thenReturn(List.of(session));
        doAnswer(invocation->{Consumer<TransactionStatus> action=invocation.getArgument(0);action.accept(null);return null;})
                .when(tx).executeWithoutResult(any());
        var runner=new RecommendationDemoSeedRunner(jdbc,tx,mock(PasswordEncoder.class),new ObjectMapper(),
                mock(RecommendationPrecomputeCoordinator.class),mock(CandidateScoringService.class),redis,"",14);
        runner.run(new DefaultApplicationArguments("--reset"));
        var user=RecommendationDemoSeedRunner.fixtureId("phase10f-v1","a");
        var order=inOrder(jdbc);
        order.verify(jdbc).update("DELETE FROM user_events WHERE user_id=?",user);
        order.verify(jdbc).update("DELETE FROM security_audit_logs WHERE user_id=?",user);
        order.verify(jdbc).update("DELETE FROM users WHERE id=?",user);
        verify(redis).delete("sess:"+session+":recent");
    }
}

package com.conglapdev.fashionecommerce.recommendation.service;

import static org.assertj.core.api.Assertions.assertThat;
import com.conglapdev.fashionecommerce.recommendation.model.CandidateRecord;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OnlineRankingTest {
    private final UUID category = UUID.randomUUID();
    private final UUID brand = UUID.randomUUID();

    @Test void tv05Saturation() {
        assertThat(OnlineRanking.sessionMultiplier(0)).isEqualTo(1);
        assertThat(OnlineRanking.sessionMultiplier(1)).isEqualTo(1.25);
        assertThat(OnlineRanking.sessionMultiplier(3)).isEqualTo(1.375);
    }

    @Test void tv14BayesianRatingBreaksEqualScoresBeforeUuid() {
        var low = new CandidateRecord(new UUID(0, 1), BigDecimal.ZERO, category, brand,
                BigDecimal.TEN, Instant.EPOCH, 2, new BigDecimal("0.8"));
        var high = new CandidateRecord(new UUID(0, 2), BigDecimal.ZERO, category, brand,
                BigDecimal.TEN, Instant.EPOCH, 2, new BigDecimal("0.9"));
        var a = new OnlineRanking.ScoredCandidate(low, BigDecimal.ZERO);
        var b = new OnlineRanking.ScoredCandidate(high, BigDecimal.ZERO);
        assertThat(OnlineRanking.chooseNext(List.of(a, b), List.of())).isEqualTo(b);
        assertThat(OnlineRanking.chooseNext(List.of(a, b), List.of(b))).isEqualTo(b);
    }

    @Test void tv06BothPenaltiesAndFinalScoreTieBreak() {
        var previous = List.of(scored(10, "2", category, brand), scored(11, "2", category, brand));
        assertThat(OnlineRanking.adjusted(scored(3, "0.8", category, brand), previous))
                .isEqualByComparingTo("0.45");
        var a = scored(1, "0.9", UUID.randomUUID(), UUID.randomUUID());
        var b = scored(2, "1.2", UUID.randomUUID(), brand);
        assertThat(OnlineRanking.chooseNext(List.of(a, b), previous)).isEqualTo(b);
    }

    @Test void uuidTieBreakAndGreedyReevaluation() {
        var a = scored(1, "1", category, brand);
        var b = scored(2, "1", category, brand);
        var c = scored(3, "0.9", UUID.randomUUID(), UUID.randomUUID());
        assertThat(OnlineRanking.diversify(List.of(b, c, a), 3)).containsExactly(a, c, b);
    }

    @Test void sessionHalfLifeAndFutureEventsAndInvalidPrice() {
        var candidate = scored(1, "1", category, brand).record();
        var now = Instant.parse("2026-10-13T12:00:00Z");
        var view = new SessionEventStore.SessionEvent(candidate.productId(), category, brand,
                candidate.price(), com.conglapdev.fashionecommerce.user.entity.UserEventType.VIEW_PRODUCT,
                now.minusSeconds(1800));
        assertThat(OnlineRanking.score(candidate, List.of(view), now).finalScore())
                .isEqualByComparingTo("1.16666667");
        var future = new SessionEventStore.SessionEvent(candidate.productId(), category, brand,
                candidate.price(), com.conglapdev.fashionecommerce.user.entity.UserEventType.VIEW_PRODUCT,
                now.plusSeconds(1));
        assertThat(OnlineRanking.score(candidate, List.of(future), now).finalScore()).isEqualByComparingTo("1");
        assertThat(OnlineRanking.priceSimilarity(BigDecimal.ZERO, BigDecimal.TEN)).isZero();
        assertThat(OnlineRanking.priceSimilarity(BigDecimal.TEN, BigDecimal.TEN)).isEqualTo(1);
        assertThat(OnlineRanking.priceSimilarity(BigDecimal.TEN, BigDecimal.valueOf(40))).isZero();
    }

    private OnlineRanking.ScoredCandidate scored(int id, String score, UUID categoryId, UUID brandId) {
        BigDecimal value = new BigDecimal(score);
        return new OnlineRanking.ScoredCandidate(new CandidateRecord(new UUID(0, id), value,
                categoryId, brandId, BigDecimal.valueOf(100), Instant.EPOCH, 1), value);
    }
}

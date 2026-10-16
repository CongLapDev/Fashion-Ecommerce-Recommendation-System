package com.conglapdev.fashionecommerce.recommendation.service;

import com.conglapdev.fashionecommerce.recommendation.model.CandidateRecord;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public final class OnlineRanking {
    private static final BigDecimal PENALTY = new BigDecimal("0.75");
    private OnlineRanking() {}

    public static double sessionMultiplier(double sum) { return 1 + 0.5 * sum / (sum + 1); }

    public static double priceSimilarity(BigDecimal left, BigDecimal right) {
        if (left == null || right == null || left.signum() <= 0 || right.signum() <= 0) return 0;
        return Math.max(0, 1 - Math.abs(Math.log(left.doubleValue()) - Math.log(right.doubleValue())) / Math.log(3));
    }

    public static ScoredCandidate score(CandidateRecord candidate, List<SessionEventStore.SessionEvent> events,
            Instant evaluationTime) {
        double sum = 0;
        for (var event : events) {
            if (event.occurredAt().isAfter(evaluationTime)) continue;
            double weight = switch (event.eventType()) {
                case VIEW_PRODUCT -> 1;
                case ADD_TO_WISHLIST -> 2;
                case ADD_TO_CART -> 3;
                default -> 0;
            };
            double similarity = (Objects.equals(candidate.categoryId(), event.categoryId()) ? 0.5 : 0)
                    + (Objects.equals(candidate.brandId(), event.brandId()) ? 0.3 : 0)
                    + 0.2 * priceSimilarity(candidate.price(), event.price());
            double ageMinutes = Duration.between(event.occurredAt(), evaluationTime).toMillis() / 60_000.0;
            sum += weight * Math.pow(2, -ageMinutes / 30) * similarity;
        }
        return new ScoredCandidate(candidate, candidate.baseScore().multiply(BigDecimal.valueOf(sessionMultiplier(sum)))
                .setScale(8, RoundingMode.HALF_UP));
    }

    public static BigDecimal adjusted(ScoredCandidate candidate, List<ScoredCandidate> selected) {
        BigDecimal score = candidate.finalScore();
        int size = selected.size();
        if (size >= 2 && Objects.equals(candidate.record().categoryId(), selected.get(size - 1).record().categoryId())
                && Objects.equals(candidate.record().categoryId(), selected.get(size - 2).record().categoryId())) {
            score = score.multiply(PENALTY);
        }
        if (size >= 1 && Objects.equals(candidate.record().brandId(), selected.get(size - 1).record().brandId())) {
            score = score.multiply(PENALTY);
        }
        return score;
    }

    public static ScoredCandidate chooseNext(List<ScoredCandidate> remaining, List<ScoredCandidate> selected) {
        return remaining.stream().min(Comparator
                .<ScoredCandidate, BigDecimal>comparing(candidate -> adjusted(candidate, selected)).reversed()
                .thenComparing(ScoredCandidate::finalScore, Comparator.reverseOrder())
                .thenComparing(candidate -> candidate.record().baseScore(), Comparator.reverseOrder())
                .thenComparing(candidate -> candidate.record().ratingScore(), Comparator.reverseOrder())
                .thenComparing(candidate -> candidate.record().productId().toString())).orElseThrow();
    }

    public static List<ScoredCandidate> diversify(List<ScoredCandidate> candidates, int k) {
        var remaining = new ArrayList<>(candidates);
        var selected = new ArrayList<ScoredCandidate>();
        while (!remaining.isEmpty() && selected.size() < k) {
            var next = chooseNext(remaining, selected);
            selected.add(next);
            remaining.remove(next);
        }
        return List.copyOf(selected);
    }

    public record ScoredCandidate(CandidateRecord record, BigDecimal finalScore) {}
}

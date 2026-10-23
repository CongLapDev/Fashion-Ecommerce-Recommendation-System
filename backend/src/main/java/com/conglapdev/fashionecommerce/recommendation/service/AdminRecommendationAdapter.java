package com.conglapdev.fashionecommerce.recommendation.service;

import com.conglapdev.fashionecommerce.shared.read.AdminRecommendationReader;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class AdminRecommendationAdapter implements AdminRecommendationReader {
    private final PreferenceSnapshotStore snapshots;
    private final CandidateCache candidates;
    public AdminRecommendationAdapter(PreferenceSnapshotStore snapshots, CandidateCache candidates) {
        this.snapshots = snapshots; this.candidates = candidates;
    }
    public Snapshot read(UUID userId) {
        var at = snapshots.findByUserId(userId).map(s -> s.lastComputedAt()).orElse(null);
        try { return new Snapshot(at, candidates.readUser(userId).size(), true); }
        catch (RuntimeException unavailable) { return new Snapshot(at, null, false); }
    }
}

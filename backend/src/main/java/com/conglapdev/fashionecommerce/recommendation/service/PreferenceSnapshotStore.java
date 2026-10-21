package com.conglapdev.fashionecommerce.recommendation.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.conglapdev.fashionecommerce.recommendation.model.PreferenceSnapshot;
import com.conglapdev.fashionecommerce.recommendation.repository.UserPreferenceSnapshotRepository;
import java.sql.Timestamp;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PreferenceSnapshotStore {
    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final UserPreferenceSnapshotRepository snapshots;

    public PreferenceSnapshotStore(JdbcTemplate jdbc, ObjectMapper objectMapper,
            UserPreferenceSnapshotRepository snapshots) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.snapshots = snapshots;
    }

    @Transactional
    public void upsert(PreferenceSnapshot snapshot) {
        jdbc.update("""
                INSERT INTO user_preference_snapshots(
                    user_id, category_scores, brand_scores, price_preference,
                    interaction_count, last_computed_at,
                    avg_price_min, avg_price_max, preferred_price_center, computed_at, schema_version)
                VALUES (?, CAST(? AS jsonb), CAST(? AS jsonb), CAST(? AS jsonb), ?, ?, ?, ?, ?, ?, 2)
                ON CONFLICT (user_id) DO UPDATE SET
                    category_scores=EXCLUDED.category_scores,
                    brand_scores=EXCLUDED.brand_scores,
                    price_preference=EXCLUDED.price_preference,
                    interaction_count=EXCLUDED.interaction_count,
                    last_computed_at=EXCLUDED.last_computed_at,
                    avg_price_min=EXCLUDED.avg_price_min,
                    avg_price_max=EXCLUDED.avg_price_max,
                    preferred_price_center=EXCLUDED.preferred_price_center,
                    computed_at=EXCLUDED.computed_at, schema_version=2
                """, snapshot.userId(), json(snapshot.categoryScores()), json(snapshot.brandScores()),
                json(snapshot.pricePreference()), snapshot.interactionCount(), Timestamp.from(snapshot.lastComputedAt()),
                snapshot.pricePreference().p25(), snapshot.pricePreference().p75(), snapshot.pricePreference().center(),
                Timestamp.from(snapshot.lastComputedAt()));
    }

    @Transactional(readOnly = true)
    public Optional<PreferenceSnapshot> findByUserId(UUID userId) {
        return snapshots.findByUserId(userId).map(entity -> new PreferenceSnapshot(
                entity.getUserId(), entity.getCategoryScores(), entity.getBrandScores(),
                entity.getPricePreference(), entity.getInteractionCount(), entity.getLastComputedAt()));
    }

    private String json(Object value) {
        try { return objectMapper.writeValueAsString(value); }
        catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Preference snapshot is not serializable", exception);
        }
    }
}

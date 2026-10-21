package com.conglapdev.fashionecommerce.recommendation.entity;

import com.conglapdev.fashionecommerce.recommendation.model.PricePreference;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "user_preference_snapshots")
public class UserPreferenceSnapshot {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false, unique = true)
    private UUID userId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "category_scores", nullable = false, columnDefinition = "jsonb")
    private Map<UUID, Double> categoryScores;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "brand_scores", nullable = false, columnDefinition = "jsonb")
    private Map<UUID, Double> brandScores;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "price_preference", nullable = false, columnDefinition = "jsonb")
    private PricePreference pricePreference;

    @Column(name = "interaction_count", nullable = false)
    private long interactionCount;

    @Column(name = "last_computed_at", nullable = false)
    private Instant lastComputedAt;

    @Column(name = "schema_version", nullable = false, columnDefinition = "integer default 1")
    private int schemaVersion = 2;

    protected UserPreferenceSnapshot() {}

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public Map<UUID, Double> getCategoryScores() { return Map.copyOf(categoryScores); }
    public Map<UUID, Double> getBrandScores() { return Map.copyOf(brandScores); }
    public PricePreference getPricePreference() { return pricePreference; }
    public long getInteractionCount() { return interactionCount; }
    public Instant getLastComputedAt() { return lastComputedAt; }
}

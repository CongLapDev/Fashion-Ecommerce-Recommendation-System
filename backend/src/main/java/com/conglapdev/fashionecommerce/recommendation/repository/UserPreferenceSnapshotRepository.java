package com.conglapdev.fashionecommerce.recommendation.repository;

import com.conglapdev.fashionecommerce.recommendation.entity.UserPreferenceSnapshot;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserPreferenceSnapshotRepository extends JpaRepository<UserPreferenceSnapshot, UUID> {
    Optional<UserPreferenceSnapshot> findByUserId(UUID userId);
}

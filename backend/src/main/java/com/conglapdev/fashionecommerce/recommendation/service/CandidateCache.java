package com.conglapdev.fashionecommerce.recommendation.service;

import com.conglapdev.fashionecommerce.recommendation.model.CandidateRecord;
import java.util.List;
import java.util.UUID;

public interface CandidateCache {
    void replaceUser(UUID userId, List<CandidateRecord> candidates);
    void replaceTrending(List<CandidateRecord> candidates);
    List<CandidateRecord> readUser(UUID userId);
    List<CandidateRecord> readTrending();
}

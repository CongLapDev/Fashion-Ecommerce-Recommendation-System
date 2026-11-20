package com.conglapdev.fashionecommerce.catalog.service;

import java.util.List;
import java.util.Set;
import java.util.UUID;

public interface SalesRankingReader {
    List<UUID> findCandidates(Set<UUID> excluded, int offset, int size, boolean positiveSalesOnly);
}

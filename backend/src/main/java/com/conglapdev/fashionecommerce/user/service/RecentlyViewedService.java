package com.conglapdev.fashionecommerce.user.service;

import com.conglapdev.fashionecommerce.catalog.service.CatalogCardReader;
import com.conglapdev.fashionecommerce.catalog.dto.ProductResponse;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import java.time.Clock;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class RecentlyViewedService {
    private final UserBehaviorReader behavior;
    private final CatalogCardReader catalog;
    private final Clock clock;
    public RecentlyViewedService(UserBehaviorReader behavior, CatalogCardReader catalog, Clock clock) {
        this.behavior=behavior; this.catalog=catalog; this.clock=clock;
    }
    public List<UserBehaviorReader.ViewedProduct> read(UUID userId, int limit) {
        if (limit < 1 || limit > 20) throw new AppException(HttpStatus.BAD_REQUEST,"VALIDATION_ERROR","limit must be 1..20");
        var asOf = clock.instant();
        var selected = new ArrayList<UserBehaviorReader.ViewedProduct>();
        for (int offset = 0; ; offset += 100) {
            var page = behavior.findRecentlyViewed(userId, asOf, offset, 100);
            var publicIds = catalog.findCards(page.stream().map(UserBehaviorReader.ViewedProduct::productId).toList()).stream()
                    .map(ProductResponse::id).collect(java.util.stream.Collectors.toSet());
            for (var viewed : page) {
                if (publicIds.contains(viewed.productId())) selected.add(viewed);
                if (selected.size() == limit) return List.copyOf(selected);
            }
            if (page.size() < 100) return List.copyOf(selected);
        }
    }
}

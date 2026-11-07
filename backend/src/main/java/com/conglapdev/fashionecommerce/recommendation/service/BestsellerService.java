package com.conglapdev.fashionecommerce.recommendation.service;

import com.conglapdev.fashionecommerce.catalog.service.EventCatalogReader;
import com.conglapdev.fashionecommerce.catalog.service.SalesRankingReader;
import com.conglapdev.fashionecommerce.recommendation.dto.BestsellerRequest;
import com.conglapdev.fashionecommerce.shared.read.CartContextReader;
import com.conglapdev.fashionecommerce.shared.read.InventoryAvailabilityReader;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class BestsellerService {
    public record Result(List<UUID> productIds, boolean salesRanking) {}
    private final SalesRankingReader sales;
    private final CartContextReader carts;
    private final EventCatalogReader catalog;
    private final InventoryAvailabilityReader inventory;
    public BestsellerService(SalesRankingReader sales, CartContextReader carts, EventCatalogReader catalog, InventoryAvailabilityReader inventory) {
        this.sales=sales; this.carts=carts; this.catalog=catalog; this.inventory=inventory;
    }

    public Result read(UUID userId, BestsellerRequest request) {
        var variants = userId == null ? request.guestVariantIds() : carts.findCartVariants(userId).stream().map(CartContextReader.Line::variantId).toList();
        var excluded = new HashSet<>(request.excludeProductIds());
        catalog.findVariantProducts(variants).values().forEach(product -> excluded.add(product.productId()));
        var ranked = available(excluded, request.limit(), true);
        return ranked.isEmpty() ? new Result(available(excluded, request.limit(), false), false) : new Result(ranked, true);
    }

    private List<UUID> available(Set<UUID> excluded, int limit, boolean positiveSalesOnly) {
        var selected = new ArrayList<UUID>();
        for (int offset = 0; ; offset += 100) {
            var page = sales.findCandidates(excluded, offset, 100, positiveSalesOnly);
            var available = inventory.findAvailableProductIds(page);
            for (UUID id : page) {
                if (available.contains(id)) selected.add(id);
                if (selected.size() == limit) return List.copyOf(selected);
            }
            if (page.size() < 100) return List.copyOf(selected);
        }
    }
}

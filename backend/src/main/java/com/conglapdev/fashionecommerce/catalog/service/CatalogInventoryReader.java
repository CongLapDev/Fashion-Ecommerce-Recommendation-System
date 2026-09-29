package com.conglapdev.fashionecommerce.catalog.service;

import com.conglapdev.fashionecommerce.catalog.repository.ProductVariantRepository;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CatalogInventoryReader {
    private final ProductVariantRepository variants;

    public CatalogInventoryReader(ProductVariantRepository variants) {
        this.variants = variants;
    }

    public List<UUID> findVariantIds(UUID productId, String query) {
        String normalized = query == null || query.isBlank() ? null : query.trim().toLowerCase();
        return variants.findInventoryVariantIds(productId, normalized);
    }

    public List<InventoryCatalogItem> getVariantMetadata(Collection<UUID> variantIds) {
        return variantIds.isEmpty() ? List.of() : variants.findInventoryMetadata(variantIds);
    }
}

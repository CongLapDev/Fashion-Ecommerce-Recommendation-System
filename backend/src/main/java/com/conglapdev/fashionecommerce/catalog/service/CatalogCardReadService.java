package com.conglapdev.fashionecommerce.catalog.service;

import com.conglapdev.fashionecommerce.catalog.dto.ProductResponse;
import com.conglapdev.fashionecommerce.catalog.repository.ProductRepository;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogCardReadService implements CatalogCardReader {
    private final ProductRepository products;
    public CatalogCardReadService(ProductRepository products) { this.products = products; }

    @Override
    @Transactional(readOnly = true)
    public List<ProductResponse> findCards(Collection<UUID> productIds) {
        if (productIds.isEmpty()) return List.of();
        if (productIds.size() > 100) throw new IllegalArgumentException("Card batch cannot exceed 100 products");
        var cards = products.findPublicCards(productIds).stream().map(product -> ProductResponse.from(product, false))
                .collect(Collectors.toMap(ProductResponse::id, Function.identity()));
        return productIds.stream().distinct().map(cards::get).filter(java.util.Objects::nonNull).toList();
    }
}

package com.conglapdev.fashionecommerce.catalog.service;

import com.conglapdev.fashionecommerce.catalog.entity.Product;
import com.conglapdev.fashionecommerce.catalog.entity.ProductVariant;
import com.conglapdev.fashionecommerce.catalog.repository.ProductRepository;
import com.conglapdev.fashionecommerce.catalog.repository.ProductVariantRepository;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventCatalogReadService implements EventCatalogReader {
    private final ProductRepository products;
    private final ProductVariantRepository variants;

    public EventCatalogReadService(ProductRepository products, ProductVariantRepository variants) {
        this.products = products;
        this.variants = variants;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<EventProductSnapshot> findEventProduct(UUID productId, UUID variantId) {
        Product product = products.findById(productId).orElse(null);
        if (product == null) return Optional.empty();
        BigDecimal price = product.getBasePrice();
        if (variantId != null) {
            ProductVariant variant = variants.findByIdAndProductId(variantId, productId).orElse(null);
            if (variant == null) return Optional.empty();
            price = variant.getPrice();
        }
        return Optional.of(new EventProductSnapshot(
                product.getId(), product.getCategory().getId(), product.getBrand().getId(), price));
    }
}

package com.conglapdev.fashionecommerce.catalog.service;

import com.conglapdev.fashionecommerce.catalog.entity.Product;
import com.conglapdev.fashionecommerce.catalog.entity.ProductVariant;
import com.conglapdev.fashionecommerce.catalog.repository.ProductRepository;
import com.conglapdev.fashionecommerce.catalog.repository.ProductVariantRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventCatalogReadService implements EventCatalogReader {
    private final ProductRepository products;
    private final ProductVariantRepository variants;
    private final JdbcTemplate jdbc;

    public EventCatalogReadService(ProductRepository products, ProductVariantRepository variants, JdbcTemplate jdbc) {
        this.products = products;
        this.variants = variants;
        this.jdbc = jdbc;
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

    @Override
    @Transactional(readOnly = true)
    public List<ScoringProductSnapshot> findScoringProducts() {
        return jdbc.query("""
                SELECT p.id, p.category_id, p.brand_id, p.base_price, p.avg_rating,
                       p.review_count, p.total_sold,
                       (p.status='ACTIVE' AND c.is_active=true AND b.is_active=true) active
                FROM products p
                JOIN categories c ON c.id=p.category_id
                JOIN brands b ON b.id=p.brand_id
                ORDER BY p.id
                """, (row, index) -> new ScoringProductSnapshot(
                row.getObject("id", UUID.class), row.getObject("category_id", UUID.class),
                row.getObject("brand_id", UUID.class), row.getBigDecimal("base_price"),
                row.getBigDecimal("avg_rating"), row.getInt("review_count"), row.getInt("total_sold"),
                row.getBoolean("active")));
    }
}

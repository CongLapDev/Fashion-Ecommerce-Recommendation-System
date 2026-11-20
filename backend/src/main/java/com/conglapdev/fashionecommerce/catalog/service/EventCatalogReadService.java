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

    @Override
    @Transactional(readOnly = true)
    public java.util.Map<UUID, EventProductSnapshot> findEventProducts(java.util.Collection<UUID> productIds) {
        if (productIds.isEmpty()) return java.util.Map.of();
        var named = new org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate(jdbc);
        var result = new java.util.HashMap<UUID, EventProductSnapshot>();
        named.query("SELECT id,category_id,brand_id,base_price FROM products WHERE id IN (:ids)",
                java.util.Map.of("ids", productIds), (org.springframework.jdbc.core.RowCallbackHandler) row -> {
                    UUID id = row.getObject("id", UUID.class);
                    result.put(id, new EventProductSnapshot(id, row.getObject("category_id", UUID.class),
                            row.getObject("brand_id", UUID.class), row.getBigDecimal("base_price")));
                });
        return java.util.Map.copyOf(result);
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Set<UUID> findActiveProductIds(java.util.Collection<UUID> productIds) {
        if (productIds.isEmpty()) return java.util.Set.of();
        var named = new org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate(jdbc);
        return java.util.Set.copyOf(named.query("""
                SELECT p.id FROM products p
                JOIN categories c ON c.id=p.category_id JOIN brands b ON b.id=p.brand_id
                WHERE p.id IN (:ids) AND p.status='ACTIVE' AND c.is_active=true AND b.is_active=true
                """, java.util.Map.of("ids", productIds), (row, index) -> row.getObject(1, UUID.class)));
    }

    @Override
    @Transactional(readOnly = true)
    public java.util.Map<UUID, EventProductSnapshot> findVariantProducts(java.util.Collection<UUID> variantIds) {
        var result = new java.util.LinkedHashMap<UUID, EventProductSnapshot>();
        var ids = List.copyOf(new java.util.LinkedHashSet<>(variantIds));
        var named = new org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate(jdbc);
        for (int offset = 0; offset < ids.size(); offset += 500) {
            named.query("""
                    SELECT v.id variant_id,p.id,p.category_id,p.brand_id,p.base_price
                    FROM product_variants v JOIN products p ON p.id=v.product_id WHERE v.id IN (:ids)
                    """, java.util.Map.of("ids", ids.subList(offset, Math.min(ids.size(), offset + 500))),
                    (org.springframework.jdbc.core.RowCallbackHandler) row -> result.put(row.getObject("variant_id", UUID.class),
                            new EventProductSnapshot(row.getObject("id", UUID.class), row.getObject("category_id", UUID.class),
                                    row.getObject("brand_id", UUID.class), row.getBigDecimal("base_price"))));
        }
        return java.util.Map.copyOf(result);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ScoringProductSnapshot> findContextCandidates(UUID categoryId, UUID brandId, int limit) {
        if (limit <= 0 || (categoryId == null && brandId == null)) return List.of();
        return jdbc.query("""
                SELECT p.id, p.category_id, p.brand_id, p.base_price, p.avg_rating,
                       p.review_count, p.total_sold
                FROM products p
                JOIN categories c ON c.id=p.category_id JOIN brands b ON b.id=p.brand_id
                WHERE p.status='ACTIVE' AND c.is_active=true AND b.is_active=true
                  AND (p.category_id=? OR p.brand_id=?)
                ORDER BY CASE WHEN p.category_id=? THEN 0 ELSE 1 END,
                         p.total_sold DESC, p.avg_rating DESC, p.id ASC
                LIMIT ?
                """, (row, index) -> new ScoringProductSnapshot(row.getObject("id", UUID.class),
                row.getObject("category_id", UUID.class), row.getObject("brand_id", UUID.class),
                row.getBigDecimal("base_price"), row.getBigDecimal("avg_rating"), row.getInt("review_count"),
                row.getInt("total_sold"), true), categoryId, brandId, categoryId, Math.min(limit, 40));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ScoringProductSnapshot> findBootstrapTrendingProducts() {
        return jdbc.query("""
                SELECT p.* FROM products p
                JOIN categories c ON c.id=p.category_id JOIN brands b ON b.id=p.brand_id
                WHERE p.status='ACTIVE' AND c.is_active=true AND b.is_active=true
                ORDER BY p.total_sold DESC,
                  ((p.review_count*p.avg_rating+5*COALESCE((SELECT sum(q.review_count*q.avg_rating)/NULLIF(sum(q.review_count),0)
                    FROM products q JOIN categories qc ON qc.id=q.category_id JOIN brands qb ON qb.id=q.brand_id
                    WHERE q.review_count>0),0))/(p.review_count+5)) DESC,
                  p.id ASC LIMIT 150
                """, (row, index) -> new ScoringProductSnapshot(row.getObject("id", UUID.class),
                row.getObject("category_id", UUID.class), row.getObject("brand_id", UUID.class),
                row.getBigDecimal("base_price"), row.getBigDecimal("avg_rating"), row.getInt("review_count"),
                row.getInt("total_sold"), true));
    }
}

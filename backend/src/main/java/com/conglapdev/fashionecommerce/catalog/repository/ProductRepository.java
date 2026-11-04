package com.conglapdev.fashionecommerce.catalog.repository;

import com.conglapdev.fashionecommerce.catalog.entity.Product;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, UUID>, JpaSpecificationExecutor<Product> {
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"category", "brand", "images"})
    @Query("select distinct p from Product p where p.id in :ids and p.status = com.conglapdev.fashionecommerce.catalog.entity.Product.Status.ACTIVE and p.category.active = true and p.brand.active = true")
    java.util.List<Product> findPublicCards(@Param("ids") java.util.Collection<UUID> ids);
    Optional<Product> findBySlug(String slug);
    boolean existsBySlugIgnoreCase(String slug);
    boolean existsBySlugIgnoreCaseAndIdNot(String slug, UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Product p WHERE p.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") UUID id);

    @Query(value = """
        SELECT p.* FROM products p
        JOIN categories c ON p.category_id = c.id
        JOIN brands b ON p.brand_id = b.id
        WHERE p.status = 'ACTIVE' AND c.is_active = TRUE AND b.is_active = TRUE
          AND (CAST(:categoryId AS uuid) IS NULL OR p.category_id = :categoryId OR c.parent_id = :categoryId)
          AND (CAST(:brandId AS uuid) IS NULL OR p.brand_id = :brandId)
          AND (CAST(:gender AS varchar) IS NULL OR p.gender = :gender)
          AND (CAST(:style AS varchar) IS NULL OR lower(p.style) = lower(:style))
          AND (CAST(:minPrice AS numeric) IS NULL OR p.base_price >= :minPrice)
          AND (CAST(:maxPrice AS numeric) IS NULL OR p.base_price <= :maxPrice)
          AND (
            lower(unaccent(p.name)) LIKE :containsTerm
            OR lower(unaccent(COALESCE(p.description, ''))) LIKE :containsTerm
            OR lower(unaccent(COALESCE(p.material, ''))) LIKE :containsTerm
            OR lower(unaccent(COALESCE(p.style, ''))) LIKE :containsTerm
            OR lower(unaccent(c.name)) LIKE :containsTerm
            OR lower(unaccent(b.name)) LIKE :containsTerm
            OR EXISTS (SELECT 1 FROM product_tags pt JOIN tags t ON pt.tag_id = t.id WHERE pt.product_id = p.id AND lower(unaccent(t.name)) LIKE :containsTerm)
            OR EXISTS (SELECT 1 FROM product_variants pv WHERE pv.product_id = p.id AND lower(unaccent(pv.sku)) LIKE :containsTerm)
          )
        ORDER BY
          CASE WHEN :sort = 'relevance' THEN
            (CASE
              WHEN lower(unaccent(p.name)) = :exactTerm THEN 100
              WHEN lower(unaccent(p.name)) LIKE :startsTerm THEN 80
              WHEN lower(unaccent(p.name)) LIKE :containsTerm THEN 60
              WHEN lower(unaccent(c.name)) LIKE :containsTerm OR lower(unaccent(b.name)) LIKE :containsTerm THEN 40
              WHEN lower(unaccent(COALESCE(p.material, ''))) LIKE :containsTerm
                   OR lower(unaccent(COALESCE(p.style, ''))) LIKE :containsTerm
                   OR EXISTS (SELECT 1 FROM product_tags pt JOIN tags t ON pt.tag_id = t.id WHERE pt.product_id = p.id AND lower(unaccent(t.name)) LIKE :containsTerm)
                   OR EXISTS (SELECT 1 FROM product_variants pv WHERE pv.product_id = p.id AND lower(unaccent(pv.sku)) LIKE :containsTerm) THEN 20
              WHEN lower(unaccent(COALESCE(p.description, ''))) LIKE :containsTerm THEN 10
              ELSE 0
            END)
          ELSE 0 END DESC,
          CASE WHEN :sort = 'price_asc' THEN p.base_price END ASC,
          CASE WHEN :sort = 'price_desc' THEN p.base_price END DESC,
          CASE WHEN :sort = 'popular' THEN p.total_sold END DESC,
          CASE WHEN :sort = 'rating' THEN p.avg_rating END DESC,
          p.created_at DESC,
          p.id ASC
        """,
        countQuery = """
        SELECT count(p.id) FROM products p
        JOIN categories c ON p.category_id = c.id
        JOIN brands b ON p.brand_id = b.id
        WHERE p.status = 'ACTIVE' AND c.is_active = TRUE AND b.is_active = TRUE
          AND (CAST(:categoryId AS uuid) IS NULL OR p.category_id = :categoryId OR c.parent_id = :categoryId)
          AND (CAST(:brandId AS uuid) IS NULL OR p.brand_id = :brandId)
          AND (CAST(:gender AS varchar) IS NULL OR p.gender = :gender)
          AND (CAST(:style AS varchar) IS NULL OR lower(p.style) = lower(:style))
          AND (CAST(:minPrice AS numeric) IS NULL OR p.base_price >= :minPrice)
          AND (CAST(:maxPrice AS numeric) IS NULL OR p.base_price <= :maxPrice)
          AND (
            lower(unaccent(p.name)) LIKE :containsTerm
            OR lower(unaccent(COALESCE(p.description, ''))) LIKE :containsTerm
            OR lower(unaccent(COALESCE(p.material, ''))) LIKE :containsTerm
            OR lower(unaccent(COALESCE(p.style, ''))) LIKE :containsTerm
            OR lower(unaccent(c.name)) LIKE :containsTerm
            OR lower(unaccent(b.name)) LIKE :containsTerm
            OR EXISTS (SELECT 1 FROM product_tags pt JOIN tags t ON pt.tag_id = t.id WHERE pt.product_id = p.id AND lower(unaccent(t.name)) LIKE :containsTerm)
            OR EXISTS (SELECT 1 FROM product_variants pv WHERE pv.product_id = p.id AND lower(unaccent(pv.sku)) LIKE :containsTerm)
          )
        """,
        nativeQuery = true)
    Page<Product> searchProducts(
        @Param("exactTerm") String exactTerm,
        @Param("startsTerm") String startsTerm,
        @Param("containsTerm") String containsTerm,
        @Param("categoryId") UUID categoryId,
        @Param("brandId") UUID brandId,
        @Param("gender") String gender,
        @Param("style") String style,
        @Param("minPrice") BigDecimal minPrice,
        @Param("maxPrice") BigDecimal maxPrice,
        @Param("sort") String sort,
        Pageable pageable);
}

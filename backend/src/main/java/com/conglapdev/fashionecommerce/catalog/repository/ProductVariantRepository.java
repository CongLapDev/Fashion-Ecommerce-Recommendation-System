package com.conglapdev.fashionecommerce.catalog.repository;

import com.conglapdev.fashionecommerce.catalog.entity.ProductVariant;
import com.conglapdev.fashionecommerce.catalog.service.InventoryCatalogItem;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, UUID> {
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"product", "product.category", "product.brand", "product.images"})
    @Query("select distinct v from ProductVariant v where v.id in :ids and v.active=true and v.product.status='ACTIVE' and v.product.category.active=true and v.product.brand.active=true")
    List<ProductVariant> findPublicCartMetadata(@Param("ids") Collection<UUID> ids);
    boolean existsBySkuIgnoreCase(String sku);
    boolean existsBySkuIgnoreCaseAndIdNot(String sku, UUID id);
    Optional<ProductVariant> findByIdAndProductId(UUID id, UUID productId);

    @Query("""
            select v.id from ProductVariant v join v.product p
            where (:productId is null or p.id = :productId)
              and (:activeOnly = false or (v.active = true and p.status = 'ACTIVE'))
              and (lower(v.sku) like concat('%', :query, '%')
                   or lower(p.name) like concat('%', :query, '%'))
            """)
    List<UUID> findInventoryVariantIds(@Param("productId") UUID productId, @Param("query") String query,
            @Param("activeOnly") boolean activeOnly);

    @Query("""
            select new com.conglapdev.fashionecommerce.catalog.service.InventoryCatalogItem(
                v.id, v.sku, v.size, v.color, v.active, p.id, p.name)
            from ProductVariant v join v.product p where v.id in :variantIds
            """)
    List<InventoryCatalogItem> findInventoryMetadata(@Param("variantIds") Collection<UUID> variantIds);
}

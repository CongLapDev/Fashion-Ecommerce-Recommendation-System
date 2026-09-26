package com.conglapdev.fashionecommerce.catalog.repository;
import com.conglapdev.fashionecommerce.catalog.entity.ProductVariant; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface ProductVariantRepository extends JpaRepository<ProductVariant,UUID>{boolean existsBySkuIgnoreCase(String sku);boolean existsBySkuIgnoreCaseAndIdNot(String sku,UUID id);Optional<ProductVariant> findByIdAndProductId(UUID id,UUID productId);}

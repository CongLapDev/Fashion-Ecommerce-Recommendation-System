package com.conglapdev.fashionecommerce.catalog.repository;
import com.conglapdev.fashionecommerce.catalog.entity.ProductImage; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface ProductImageRepository extends JpaRepository<ProductImage,UUID>{Optional<ProductImage> findByIdAndProductId(UUID id,UUID productId);List<ProductImage> findByProductIdOrderBySortOrderAsc(UUID productId);}

package com.conglapdev.fashionecommerce.catalog.repository;
import com.conglapdev.fashionecommerce.catalog.entity.Product; import org.springframework.data.jpa.repository.*; import java.util.*;
public interface ProductRepository extends JpaRepository<Product,UUID>,JpaSpecificationExecutor<Product>{Optional<Product> findBySlug(String slug);boolean existsBySlugIgnoreCase(String slug);boolean existsBySlugIgnoreCaseAndIdNot(String slug,UUID id);}

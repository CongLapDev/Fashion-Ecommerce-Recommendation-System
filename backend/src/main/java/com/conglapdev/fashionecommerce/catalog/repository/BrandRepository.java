package com.conglapdev.fashionecommerce.catalog.repository;
import com.conglapdev.fashionecommerce.catalog.entity.Brand; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface BrandRepository extends JpaRepository<Brand,UUID>{List<Brand> findByActiveTrueOrderByNameAsc();boolean existsBySlugIgnoreCase(String slug);boolean existsByNameIgnoreCase(String name);}

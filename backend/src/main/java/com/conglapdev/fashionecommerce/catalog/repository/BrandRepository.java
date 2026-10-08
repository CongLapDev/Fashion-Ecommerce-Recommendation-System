package com.conglapdev.fashionecommerce.catalog.repository;
import com.conglapdev.fashionecommerce.catalog.entity.Brand; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface BrandRepository extends JpaRepository<Brand,UUID>{List<Brand> findByActiveTrueOrderByNameAsc();boolean existsBySlugIgnoreCase(String slug);boolean existsBySlugIgnoreCaseAndIdNot(String slug,UUID id);boolean existsByNameIgnoreCase(String name);boolean existsByNameIgnoreCaseAndIdNot(String name,UUID id);}

package com.conglapdev.fashionecommerce.catalog.repository;
import com.conglapdev.fashionecommerce.catalog.entity.Category; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface CategoryRepository extends JpaRepository<Category,UUID>{List<Category> findByActiveTrueOrderBySortOrderAscNameAsc();Optional<Category> findBySlugAndActiveTrue(String slug);boolean existsBySlugIgnoreCase(String slug);boolean existsBySlugIgnoreCaseAndIdNot(String slug,UUID id);}

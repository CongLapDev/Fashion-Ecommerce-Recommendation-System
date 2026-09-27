package com.conglapdev.fashionecommerce.catalog.repository;
import com.conglapdev.fashionecommerce.catalog.entity.Tag; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface TagRepository extends JpaRepository<Tag,UUID>{List<Tag> findAllByOrderByNameAsc();boolean existsBySlugIgnoreCase(String slug);boolean existsBySlugIgnoreCaseAndIdNot(String slug,UUID id);boolean existsByNameIgnoreCase(String name);boolean existsByNameIgnoreCaseAndIdNot(String name,UUID id);}

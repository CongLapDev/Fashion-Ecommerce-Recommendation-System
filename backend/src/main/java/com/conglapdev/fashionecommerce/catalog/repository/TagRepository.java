package com.conglapdev.fashionecommerce.catalog.repository;
import com.conglapdev.fashionecommerce.catalog.entity.Tag; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface TagRepository extends JpaRepository<Tag,UUID>{List<Tag> findAllByOrderByNameAsc();boolean existsBySlugIgnoreCase(String slug);boolean existsByNameIgnoreCase(String name);}

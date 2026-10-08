package com.conglapdev.fashionecommerce.catalog.dto;
import com.conglapdev.fashionecommerce.catalog.entity.Category; import java.util.UUID;
public record CategoryResponse(UUID id,String name,String slug,String description,String imageUrl,int sortOrder,boolean active,UUID parentId){public static CategoryResponse from(Category c){return new CategoryResponse(c.getId(),c.getName(),c.getSlug(),c.getDescription(),c.getImageUrl(),c.getSortOrder(),c.isActive(),c.getParent()==null?null:c.getParent().getId());}}

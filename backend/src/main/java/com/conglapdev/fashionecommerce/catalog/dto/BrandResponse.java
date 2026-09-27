package com.conglapdev.fashionecommerce.catalog.dto;
import com.conglapdev.fashionecommerce.catalog.entity.Brand; import java.util.UUID;
public record BrandResponse(UUID id,String name,String slug,String description,String logoUrl,boolean active){public static BrandResponse from(Brand b){return new BrandResponse(b.getId(),b.getName(),b.getSlug(),b.getDescription(),b.getLogoUrl(),b.isActive());}}

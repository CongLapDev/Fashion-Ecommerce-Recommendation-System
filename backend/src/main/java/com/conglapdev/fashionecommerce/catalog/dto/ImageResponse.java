package com.conglapdev.fashionecommerce.catalog.dto;
import com.conglapdev.fashionecommerce.catalog.entity.ProductImage; import java.util.UUID;
public record ImageResponse(UUID id,String imageUrl,int sortOrder,boolean primary){public static ImageResponse from(ProductImage i){return new ImageResponse(i.getId(),i.getImageUrl(),i.getSortOrder(),i.isPrimary());}}

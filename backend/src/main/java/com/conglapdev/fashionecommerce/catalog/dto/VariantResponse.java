package com.conglapdev.fashionecommerce.catalog.dto;
import com.conglapdev.fashionecommerce.catalog.entity.ProductVariant; import java.math.BigDecimal; import java.util.UUID;
public record VariantResponse(UUID id,String sku,String size,String color,String colorHex,BigDecimal price,BigDecimal originalPrice,String imageUrl,boolean active){public static VariantResponse from(ProductVariant v){return new VariantResponse(v.getId(),v.getSku(),v.getSize(),v.getColor(),v.getColorHex(),v.getPrice(),v.getOriginalPrice(),v.getImageUrl(),v.isActive());}}

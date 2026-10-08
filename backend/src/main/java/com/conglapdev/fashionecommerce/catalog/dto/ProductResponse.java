package com.conglapdev.fashionecommerce.catalog.dto;

import com.conglapdev.fashionecommerce.catalog.entity.Product;
import com.conglapdev.fashionecommerce.catalog.entity.ProductVariant;
import java.math.BigDecimal; import java.time.Instant; import java.util.*;

public record ProductResponse(UUID id,String name,String slug,String description,String status,String gender,String style,String material,
 BigDecimal basePrice,BigDecimal avgRating,int reviewCount,int totalSold,Instant createdAt,CategoryResponse category,BrandResponse brand,
 List<VariantResponse> variants,List<ImageResponse> images,List<TagResponse> tags){
 public static ProductResponse from(Product p,boolean detail){return new ProductResponse(p.getId(),p.getName(),p.getSlug(),detail?p.getDescription():null,p.getStatus().name(),p.getGender()==null?null:p.getGender().name(),p.getStyle(),p.getMaterial(),p.getBasePrice(),p.getAvgRating(),p.getReviewCount(),p.getTotalSold(),p.getCreatedAt(),CategoryResponse.from(p.getCategory()),BrandResponse.from(p.getBrand()),detail?p.getVariants().stream().filter(ProductVariant::isActive).map(VariantResponse::from).toList():List.of(),p.getImages().stream().map(ImageResponse::from).toList(),detail?p.getTags().stream().map(TagResponse::from).toList():List.of());}
 public static ProductResponse forAdmin(Product p){return new ProductResponse(p.getId(),p.getName(),p.getSlug(),p.getDescription(),p.getStatus().name(),p.getGender()==null?null:p.getGender().name(),p.getStyle(),p.getMaterial(),p.getBasePrice(),p.getAvgRating(),p.getReviewCount(),p.getTotalSold(),p.getCreatedAt(),CategoryResponse.from(p.getCategory()),BrandResponse.from(p.getBrand()),p.getVariants().stream().map(VariantResponse::from).toList(),p.getImages().stream().map(ImageResponse::from).toList(),p.getTags().stream().map(TagResponse::from).toList());}
 public static ProductResponse stub(String slug){return new ProductResponse(null,"",slug,null,"ACTIVE",null,null,null,BigDecimal.ZERO,BigDecimal.ZERO,0,0,null,null,null,List.of(),List.of(),List.of());}
}

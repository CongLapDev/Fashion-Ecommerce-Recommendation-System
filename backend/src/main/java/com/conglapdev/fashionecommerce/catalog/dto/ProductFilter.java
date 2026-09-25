package com.conglapdev.fashionecommerce.catalog.dto;
import com.conglapdev.fashionecommerce.catalog.entity.Product; import java.math.BigDecimal; import java.util.UUID;
public record ProductFilter(UUID categoryId,UUID brandId,Product.Gender gender,String style,BigDecimal minPrice,BigDecimal maxPrice,String query){}

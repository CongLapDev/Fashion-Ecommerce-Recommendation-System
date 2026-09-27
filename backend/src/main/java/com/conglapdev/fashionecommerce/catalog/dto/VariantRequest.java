package com.conglapdev.fashionecommerce.catalog.dto;
import jakarta.validation.constraints.*; import java.math.BigDecimal;
public record VariantRequest(@NotBlank @Size(max=100) String sku,@Size(max=20) String size,@Size(max=50) String color,@Pattern(regexp="^#[0-9A-Fa-f]{6}$") String colorHex,@NotNull @DecimalMin("0") BigDecimal price,@DecimalMin("0") BigDecimal originalPrice,String imageUrl,Boolean active){}

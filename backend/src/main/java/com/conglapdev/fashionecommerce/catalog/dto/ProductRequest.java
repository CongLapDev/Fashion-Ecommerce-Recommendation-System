package com.conglapdev.fashionecommerce.catalog.dto;
import com.conglapdev.fashionecommerce.catalog.entity.Product; import jakarta.validation.constraints.*; import java.math.BigDecimal; import java.util.*;
public record ProductRequest(@NotNull UUID categoryId,@NotNull UUID brandId,@NotBlank @Size(max=300) String name,@NotBlank @Size(max=350) @Pattern(regexp="[a-z0-9]+(?:-[a-z0-9]+)*") String slug,String description,@NotNull Product.Status status,Product.Gender gender,@Size(max=50) String style,@Size(max=100) String material,@NotNull @DecimalMin("0") BigDecimal basePrice,Set<UUID> tagIds){}

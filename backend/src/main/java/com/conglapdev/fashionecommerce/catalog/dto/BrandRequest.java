package com.conglapdev.fashionecommerce.catalog.dto;
import jakarta.validation.constraints.*;
public record BrandRequest(@NotBlank @Size(max=100) String name,@NotBlank @Size(max=120) @Pattern(regexp="[a-z0-9]+(?:-[a-z0-9]+)*") String slug,String description,String logoUrl,Boolean active){}

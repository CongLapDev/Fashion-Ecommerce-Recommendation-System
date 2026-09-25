package com.conglapdev.fashionecommerce.catalog.dto;
import jakarta.validation.constraints.*; import java.util.UUID;
public record CategoryRequest(@NotBlank @Size(max=100) String name,@NotBlank @Size(max=120) @Pattern(regexp="[a-z0-9]+(?:-[a-z0-9]+)*") String slug,String description,String imageUrl,@Min(0) int sortOrder,Boolean active,UUID parentId){}

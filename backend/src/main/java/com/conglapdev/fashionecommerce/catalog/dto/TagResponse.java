package com.conglapdev.fashionecommerce.catalog.dto;
import com.conglapdev.fashionecommerce.catalog.entity.Tag; import java.util.UUID;
public record TagResponse(UUID id,String name,String slug){public static TagResponse from(Tag t){return new TagResponse(t.getId(),t.getName(),t.getSlug());}}

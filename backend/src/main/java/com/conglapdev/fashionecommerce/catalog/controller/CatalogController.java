package com.conglapdev.fashionecommerce.catalog.controller;

import com.conglapdev.fashionecommerce.catalog.dto.*;
import com.conglapdev.fashionecommerce.catalog.entity.Product;
import com.conglapdev.fashionecommerce.catalog.service.CatalogQueryService;
import com.conglapdev.fashionecommerce.shared.api.*;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1")
public class CatalogController {
    private final CatalogQueryService service;

    public CatalogController(CatalogQueryService s) {
        service = s;
    }

    @GetMapping("/categories")
    public ApiResponse<List<CategoryResponse>> categories() {
        return ApiResponse.success(service.categories());
    }

    @GetMapping("/categories/{slug}")
    public ApiResponse<CategoryResponse> category(@PathVariable String slug) {
        return ApiResponse.success(service.category(slug));
    }

    @GetMapping("/brands")
    public ApiResponse<List<BrandResponse>> brands() {
        return ApiResponse.success(service.brands());
    }

    @GetMapping("/tags")
    public ApiResponse<List<TagResponse>> tags() {
        return ApiResponse.success(service.tags());
    }

    @GetMapping("/products")
    public ApiResponse<PageResponse<ProductResponse>> products(
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) UUID brandId,
            @RequestParam(required = false) Product.Gender gender,
            @RequestParam(required = false) String style,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        String effectiveSort = resolveSort(q, sort);
        return ApiResponse.success(service.listProducts(
                new ProductFilter(categoryId, brandId, gender, style, minPrice, maxPrice, q),
                page(page, size, effectiveSort),
                effectiveSort
        ));
    }

    private String resolveSort(String q, String sort) {
        boolean hasQuery = q != null && !q.trim().isBlank();
        if (sort == null || sort.trim().isBlank()) {
            return hasQuery ? "relevance" : "newest";
        }
        String normalized = sort.trim().toLowerCase(Locale.ROOT);
        return switch (normalized) {
            case "newest" -> "newest";
            case "relevance" -> "relevance";
            case "popular", "best-selling" -> "popular";
            case "rating" -> "rating";
            case "price_asc" -> "price_asc";
            case "price_desc" -> "price_desc";
            default -> hasQuery ? "relevance" : "newest";
        };
    }

    @GetMapping("/products/search")
    public ApiResponse<PageResponse<ProductResponse>> search(
            @RequestParam String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(service.listProducts(
                new ProductFilter(null, null, null, null, null, null, q),
                page(page, size, "relevance"),
                "relevance"
        ));
    }

    @GetMapping("/products/{slug}")
    public ApiResponse<ProductResponse> detail(@PathVariable String slug) {
        return ApiResponse.success(service.getProduct(slug));
    }

    private Pageable page(int page, int size, String sort) {
        int safe = Math.min(Math.max(size, 1), 100);
        Sort s = switch (sort) {
            case "price_asc" -> Sort.by("basePrice").ascending();
            case "price_desc" -> Sort.by("basePrice").descending();
            case "popular" -> Sort.by("totalSold").descending();
            case "rating" -> Sort.by("avgRating").descending();
            default -> Sort.by("createdAt").descending();
        };
        return PageRequest.of(Math.max(page, 0), safe, s);
    }
}

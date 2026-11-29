package com.conglapdev.fashionecommerce.shared.read;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public interface ChatCatalogReader {
    enum Gender { MALE, FEMALE, UNISEX }
    enum Purpose { WORK, HOME, SPORT, BEACH, PARTY }
    record Criteria(String query, String size, String color, String brand, BigDecimal minPrice, BigDecimal maxPrice,
                    Gender gender, List<String> categorySlugs, List<String> styles, List<UUID> excludedProductIds, Purpose purpose) {
        public Criteria {
            categorySlugs = categorySlugs == null ? List.of() : List.copyOf(categorySlugs);
            styles = styles == null ? List.of() : List.copyOf(styles);
            excludedProductIds = excludedProductIds == null ? List.of() : List.copyOf(excludedProductIds);
        }
        public Criteria(String query, String size, String color, String brand, BigDecimal minPrice, BigDecimal maxPrice) {
            this(query, size, color, brand, minPrice, maxPrice, null, List.of(), List.of(), List.of(), null);
        }
        public boolean specific() {
            return nonempty(query) || nonempty(size) || nonempty(color) || nonempty(brand) || minPrice != null || maxPrice != null
                    || gender != null || !categorySlugs.isEmpty() || !styles.isEmpty() || purpose != null;
        }
        private static boolean nonempty(String value) { return value != null && !value.isBlank(); }
        public static Criteria empty() { return new Criteria(null, null, null, null, null, null); }
    }
    record CategoryOption(String slug, String name, String parentSlug) {}
    record StockOption(String categorySlug, Gender gender, List<String> sizes, List<String> colors) {}
    record Facets(List<CategoryOption> categories, List<String> styles, List<StockOption> stockOptions) {
        public Facets {
            categories = categories == null ? List.of() : List.copyOf(categories);
            styles = styles == null ? List.of() : List.copyOf(styles);
            stockOptions = stockOptions == null ? List.of() : List.copyOf(stockOptions);
        }
        public Facets(List<CategoryOption> categories, List<String> styles) { this(categories, styles, List.of()); }
        public static Facets empty() { return new Facets(List.of(), List.of()); }
    }
    @com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
    record Variant(UUID variantId, UUID productId, String name, String slug, String imageUrl,
                   String size, String color, BigDecimal price, String material, BigDecimal avgRating,
                   String categorySlug, String categoryName, String style, Gender gender, List<String> availableSizes,
                   List<String> tags, @com.fasterxml.jackson.annotation.JsonIgnore String referenceDescription, Long totalSold,
                   List<String> availableColors, String brandName) {
        public Variant {
            availableSizes = availableSizes == null ? List.of() : List.copyOf(availableSizes);
            tags = tags == null ? List.of() : List.copyOf(tags);
            availableColors = availableColors == null ? List.of() : List.copyOf(availableColors);
        }
        public Variant(UUID variantId, UUID productId, String name, String slug, String imageUrl,
                       String size, String color, BigDecimal price, String material, BigDecimal avgRating,
                       String categorySlug, String categoryName, String style, Gender gender, List<String> availableSizes,
                       List<String> tags, String referenceDescription, Long totalSold) {
            this(variantId, productId, name, slug, imageUrl, size, color, price, material, avgRating,
                    categorySlug, categoryName, style, gender, availableSizes, tags, referenceDescription, totalSold, List.of(), null);
        }
        public Variant(UUID variantId, UUID productId, String name, String slug, String imageUrl,
                       String size, String color, BigDecimal price, String material, BigDecimal avgRating,
                       String categorySlug, String categoryName, String style, Gender gender, List<String> availableSizes) {
            this(variantId, productId, name, slug, imageUrl, size, color, price, material, avgRating,
                    categorySlug, categoryName, style, gender, availableSizes, List.of(), null, null);
        }
        public Variant(UUID variantId, UUID productId, String name, String slug, String imageUrl,
                       String size, String color, BigDecimal price, String material, BigDecimal avgRating) {
            this(variantId, productId, name, slug, imageUrl, size, color, price, material, avgRating,
                    null, null, null, null, size == null ? List.of() : List.of(size));
        }
    }
    Facets facets();
    record TypeOption(String code, List<String> categorySlugs) {}
    default List<TypeOption> typeOptions() { return List.of(); }
    default List<Variant> search(Criteria criteria, List<UUID> variantIds, List<UUID> productIds, int limit) {
        return search(criteria, variantIds, productIds, limit, 0);
    }
    List<Variant> search(Criteria criteria, List<UUID> variantIds, List<UUID> productIds, int limit, int offset);
}

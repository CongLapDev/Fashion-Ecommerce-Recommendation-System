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
    /** Mixed categories need product-title evidence before assigning a narrower garment type. */
    record TypeOption(String code, List<String> categorySlugs, java.util.Map<String,List<String>> titleEvidenceByCategory) {
        public TypeOption {
            categorySlugs=List.copyOf(categorySlugs);
            var evidence=new java.util.LinkedHashMap<String,List<String>>();
            if(titleEvidenceByCategory!=null)titleEvidenceByCategory.forEach((key,terms)->evidence.put(key,List.copyOf(terms)));
            titleEvidenceByCategory=java.util.Map.copyOf(evidence);
        }
        public TypeOption(String code,List<String> categories){this(code,categories,java.util.Map.of());}
    }
    default List<TypeOption> typeOptions() { return List.of(); }
    /** First group identifies the garment in its title/category; later groups constrain features. */
    record TextQuery(List<List<String>> requiredGroups, List<String> excludedPhrases) {
        public TextQuery {
            requiredGroups = requiredGroups == null ? List.of() : requiredGroups.stream().map(List::copyOf).toList();
            excludedPhrases = excludedPhrases == null ? List.of() : List.copyOf(excludedPhrases);
        }
        public boolean matches(Variant variant) {
            return matchesIdentity(variant)&&matchesFeatures(variant)&&!excluded(variant);
        }
        public boolean matchesIdentity(Variant variant) {
            var identity = java.util.stream.Stream.of(variant.name(),variant.categoryName()).filter(java.util.Objects::nonNull).map(TextQuery::words).toList();
            return requiredGroups.isEmpty()||requiredGroups.getFirst().stream().anyMatch(term->contains(identity,term));
        }
        private List<String> featureTexts(Variant variant) {
            var fields = new java.util.ArrayList<>(java.util.Arrays.asList(variant.name(), variant.categoryName(),
                    variant.style(), variant.material()));
            fields.addAll(variant.tags());
            return fields.stream().filter(java.util.Objects::nonNull).map(TextQuery::words).toList();
        }
        public boolean matchesFeatures(Variant variant) {var texts=featureTexts(variant);return requiredGroups.stream().skip(1).allMatch(group->group.stream().anyMatch(term->contains(texts,term)));}
        public boolean excluded(Variant variant) {var texts=featureTexts(variant);return excludedPhrases.stream().anyMatch(term->contains(texts,term));}
        private static boolean contains(List<String> texts, String term) {
            String phrase = words(term);
            return !phrase.isBlank() && texts.stream().anyMatch(text -> text.contains(phrase));
        }
        public static String words(String value) {
            return " " + java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFD)
                    .replaceAll("\\p{M}", "").replace('đ', 'd').replace('Đ', 'd').toLowerCase(java.util.Locale.ROOT)
                    .replaceAll("[^a-z0-9]+", " ").trim() + " ";
        }
    }
    default List<Variant> searchCatalogText(Criteria criteria, TextQuery text, List<UUID> productIds, int limit, int offset) {
        // Test/read-port implementations can retain their existing scan. Eligibility checks repeat this predicate.
        return search(criteria, null, productIds, limit, offset);
    }
    default List<Variant> search(Criteria criteria, List<UUID> variantIds, List<UUID> productIds, int limit) {
        return search(criteria, variantIds, productIds, limit, 0);
    }
    List<Variant> search(Criteria criteria, List<UUID> variantIds, List<UUID> productIds, int limit, int offset);
}

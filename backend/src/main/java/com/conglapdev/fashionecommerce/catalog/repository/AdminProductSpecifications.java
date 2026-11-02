package com.conglapdev.fashionecommerce.catalog.repository;

import com.conglapdev.fashionecommerce.catalog.entity.Product;
import com.conglapdev.fashionecommerce.catalog.entity.ProductVariant;
import java.text.Normalizer;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

public final class AdminProductSpecifications {
    private AdminProductSpecifications() { }

    public static Specification<Product> filter(Product.Status status, String search) {
        String term = search == null ? "" : Normalizer.normalize(search.trim().toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").replace('đ', 'd');
        String pattern = "%" + term.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        return (root, query, builder) -> {
            var state = status == null ? builder.conjunction() : builder.equal(root.get("status"), status);
            if (term.isBlank()) return state;
            var sku = query.subquery(Integer.class);
            var variant = sku.from(ProductVariant.class);
            sku.select(builder.literal(1)).where(builder.equal(variant.get("product"), root),
                    builder.like(builder.function("unaccent", String.class, builder.lower(variant.get("sku"))), pattern, '!'));
            return builder.and(state, builder.or(
                    builder.like(builder.function("unaccent", String.class, builder.lower(root.get("name"))), pattern, '!'),
                    builder.like(builder.function("unaccent", String.class, builder.lower(root.get("slug"))), pattern, '!'),
                    builder.exists(sku)));
        };
    }
}

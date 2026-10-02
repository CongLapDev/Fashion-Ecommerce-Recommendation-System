package com.conglapdev.fashionecommerce.catalog.service;

import com.conglapdev.fashionecommerce.catalog.entity.Category;
import com.conglapdev.fashionecommerce.catalog.entity.Product;
import com.conglapdev.fashionecommerce.catalog.entity.ProductVariant;
import com.conglapdev.fashionecommerce.catalog.repository.CategoryRepository;
import com.conglapdev.fashionecommerce.catalog.repository.ProductVariantRepository;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PromotionCatalogReader {
    private final ProductVariantRepository variants;
    private final CategoryRepository categories;

    public PromotionCatalogReader(ProductVariantRepository variants, CategoryRepository categories) {
        this.variants = variants;
        this.categories = categories;
    }

    public List<PromotionCatalogItem> findVariants(Collection<UUID> variantIds) {
        return variants.findAllById(variantIds).stream().map(this::toItem).toList();
    }

    public Set<Category> resolveCategories(Set<UUID> categoryIds) {
        return new LinkedHashSet<>(categories.findAllById(categoryIds));
    }

    private PromotionCatalogItem toItem(ProductVariant variant) {
        Product product = variant.getProduct();
        boolean available = variant.isActive()
                && product.getStatus() == Product.Status.ACTIVE
                && product.getCategory().isActive();
        return new PromotionCatalogItem(
                variant.getId(), product.getCategory().getId(), variant.getPrice(), available);
    }
}

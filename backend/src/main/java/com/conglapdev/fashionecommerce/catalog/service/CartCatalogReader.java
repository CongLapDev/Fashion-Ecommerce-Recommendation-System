package com.conglapdev.fashionecommerce.catalog.service;

import com.conglapdev.fashionecommerce.catalog.entity.Product;
import com.conglapdev.fashionecommerce.catalog.entity.ProductImage;
import com.conglapdev.fashionecommerce.catalog.entity.ProductVariant;
import com.conglapdev.fashionecommerce.catalog.repository.ProductRepository;
import com.conglapdev.fashionecommerce.catalog.repository.ProductVariantRepository;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CartCatalogReader {
    private final ProductVariantRepository variants;
    private final ProductRepository products;

    public CartCatalogReader(ProductVariantRepository variants, ProductRepository products) {
        this.variants = variants;
        this.products = products;
    }

    public Optional<CartVariantItem> findVariant(UUID variantId) {
        return variants.findById(variantId).map(this::variantItem);
    }

    public java.util.List<CartVariantItem> findPublicVariants(java.util.Collection<UUID> variantIds) {
        if (variantIds.isEmpty()) return java.util.List.of();
        return variants.findPublicCartMetadata(variantIds).stream().map(this::variantItem).toList();
    }

    public Optional<WishlistProductItem> findProduct(UUID productId) {
        return products.findById(productId).map(this::productItem);
    }

    private CartVariantItem variantItem(ProductVariant variant) {
        Product product = variant.getProduct();
        String image = variant.getImageUrl() == null ? primaryImage(product) : variant.getImageUrl();
        boolean active = variant.isActive() && product.getStatus() == Product.Status.ACTIVE;
        return new CartVariantItem(variant.getId(), product.getId(), product.getName(), product.getSlug(),
                variant.getSku(), variant.getSize(), variant.getColor(), image, variant.getPrice(), active,
                product.getCategory().getId(), product.getCategory().getName());
    }

    private WishlistProductItem productItem(Product product) {
        BigDecimal minPrice = product.getVariants().stream()
                .filter(ProductVariant::isActive)
                .map(ProductVariant::getPrice)
                .min(BigDecimal::compareTo)
                .orElse(product.getBasePrice());
        return new WishlistProductItem(product.getId(), product.getName(), product.getSlug(),
                primaryImage(product), minPrice, product.getStatus() == Product.Status.ACTIVE);
    }

    private String primaryImage(Product product) {
        return product.getImages().stream().filter(ProductImage::isPrimary).findFirst()
                .or(() -> product.getImages().stream().findFirst())
                .map(ProductImage::getImageUrl).orElse(null);
    }
}

package com.conglapdev.fashionecommerce.wishlist.service;

import com.conglapdev.fashionecommerce.catalog.service.CartCatalogReader;
import com.conglapdev.fashionecommerce.catalog.service.WishlistProductItem;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.wishlist.dto.WishlistItemRequest;
import com.conglapdev.fashionecommerce.wishlist.dto.WishlistItemResponse;
import com.conglapdev.fashionecommerce.wishlist.dto.WishlistResponse;
import com.conglapdev.fashionecommerce.wishlist.entity.WishlistItem;
import com.conglapdev.fashionecommerce.wishlist.repository.WishlistItemRepository;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WishlistService {
    private final WishlistItemRepository items;
    private final CartCatalogReader catalog;

    public WishlistService(WishlistItemRepository items, CartCatalogReader catalog) {
        this.items = items;
        this.catalog = catalog;
    }

    @Transactional(readOnly = true)
    public WishlistResponse get(UUID userId) {
        return new WishlistResponse(items.findAllByUserIdOrderByAddedAtDesc(userId).stream()
                .map(this::response).toList());
    }

    @Transactional
    public WishlistItemResponse add(UUID userId, WishlistItemRequest request) {
        WishlistProductItem product = activeProduct(request.productId());
        if (items.existsByUserIdAndProductId(userId, request.productId())) {
            throw new AppException(HttpStatus.CONFLICT, "WISHLIST_ITEM_EXISTS", "Product is already in wishlist");
        }
        WishlistItem saved = items.save(new WishlistItem(userId, product.productId()));
        return response(saved, product);
    }

    @Transactional
    public void delete(UUID userId, UUID productId) {
        WishlistItem item = items.findByUserIdAndProductId(userId, productId).orElseThrow(() ->
                new AppException(HttpStatus.NOT_FOUND, "WISHLIST_ITEM_NOT_FOUND", "Wishlist item not found"));
        items.delete(item);
    }

    private WishlistItemResponse response(WishlistItem item) {
        return response(item, catalog.findProduct(item.getProductId()).orElseGet(() ->
                new WishlistProductItem(item.getProductId(), "Sản phẩm không còn tồn tại", null,
                        null, null, false)));
    }

    private WishlistItemResponse response(WishlistItem item, WishlistProductItem product) {
        return new WishlistItemResponse(item.getId(), item.getProductId(), product.productName(), product.slug(),
                product.imageUrl(), product.minPrice(), item.getAddedAt());
    }

    private WishlistProductItem activeProduct(UUID productId) {
        WishlistProductItem product = catalog.findProduct(productId).orElseThrow(WishlistService::productNotFound);
        if (!product.active()) throw productNotFound();
        return product;
    }

    private static AppException productNotFound() {
        return new AppException(HttpStatus.NOT_FOUND, "CATALOG_PRODUCT_NOT_FOUND", "Product not found");
    }
}

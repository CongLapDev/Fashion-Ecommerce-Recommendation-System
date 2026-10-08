package com.conglapdev.fashionecommerce.catalog.service;

import com.conglapdev.fashionecommerce.catalog.entity.Product;
import com.conglapdev.fashionecommerce.catalog.repository.ProductRepository;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CatalogRatingService implements CatalogRatingUpdater {

    private final ProductRepository productRepository;

    public CatalogRatingService(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsById(UUID productId) {
        if (productId == null) {
            return false;
        }
        return productRepository.existsById(productId);
    }

    @Override
    public void lockProductForModeration(UUID productId) {
        if (productId == null) {
            return;
        }
        productRepository.findByIdForUpdate(productId).orElseThrow(() ->
                new AppException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", "Product not found"));
    }

    @Override
    public void updateRatingAggregate(UUID productId, BigDecimal avgRating, int reviewCount) {
        Product product = productRepository.findByIdForUpdate(productId).orElseThrow(() ->
                new AppException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", "Product not found"));
        product.updateRating(avgRating, reviewCount);
        productRepository.save(product);
    }
}

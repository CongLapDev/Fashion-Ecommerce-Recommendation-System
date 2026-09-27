package com.conglapdev.fashionecommerce.catalog.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import com.conglapdev.fashionecommerce.catalog.entity.Brand;
import com.conglapdev.fashionecommerce.catalog.entity.Category;
import com.conglapdev.fashionecommerce.catalog.entity.Product;
import com.conglapdev.fashionecommerce.catalog.repository.BrandRepository;
import com.conglapdev.fashionecommerce.catalog.repository.CategoryRepository;
import com.conglapdev.fashionecommerce.catalog.repository.ProductRepository;
import com.conglapdev.fashionecommerce.catalog.repository.TagRepository;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CatalogQueryServiceTest {
    @Mock ProductRepository products;
    @Mock CategoryRepository categories;
    @Mock BrandRepository brands;
    @Mock TagRepository tags;
    @InjectMocks CatalogQueryService service;

    @Test
    void publicDetailDoesNotExposeInactiveProduct() {
        var category = new Category("Ao nam", "ao-nam");
        var brand = new Brand("HCL", "hcl");
        var product = new Product(category, brand, "Ao khoac", "ao-khoac", BigDecimal.valueOf(599000));
        product.changeStatus(Product.Status.INACTIVE);
        when(products.findBySlug("ao-khoac")).thenReturn(Optional.of(product));

        assertThatThrownBy(() -> service.getProduct("ao-khoac"))
                .isInstanceOf(AppException.class)
                .extracting("code")
                .isEqualTo("CATALOG_PRODUCT_NOT_FOUND");
    }

    @Test
    void publicDetailDoesNotExposeProductFromInactiveCategory() {
        var category = new Category("Ao nam", "ao-nam");
        category.deactivate();
        var product = new Product(category, new Brand("HCL", "hcl"), "Ao polo", "ao-polo", BigDecimal.valueOf(399000));
        when(products.findBySlug("ao-polo")).thenReturn(Optional.of(product));

        assertThatThrownBy(() -> service.getProduct("ao-polo"))
                .isInstanceOf(AppException.class)
                .extracting("code")
                .isEqualTo("CATALOG_PRODUCT_NOT_FOUND");
    }
}

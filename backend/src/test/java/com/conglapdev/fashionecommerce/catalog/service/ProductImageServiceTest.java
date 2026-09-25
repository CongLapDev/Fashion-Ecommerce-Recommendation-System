package com.conglapdev.fashionecommerce.catalog.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import com.conglapdev.fashionecommerce.catalog.entity.Brand;
import com.conglapdev.fashionecommerce.catalog.entity.Category;
import com.conglapdev.fashionecommerce.catalog.entity.Product;
import com.conglapdev.fashionecommerce.catalog.repository.ProductImageRepository;
import com.conglapdev.fashionecommerce.catalog.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

@ExtendWith(MockitoExtension.class)
class ProductImageServiceTest {
    @Mock ProductRepository products;
    @Mock ProductImageRepository images;
    @Mock ImageStorage storage;

    @Test
    void deletesUploadedAssetWhenDatabaseWriteFails() {
        var productId = UUID.randomUUID();
        var product = new Product(new Category("Ao", "ao"), new Brand("HCL", "hcl"),
                "Ao polo", "ao-polo", BigDecimal.valueOf(399000));
        var file = new MockMultipartFile("file", "polo.jpg", "image/jpeg", new byte[] {1, 2, 3});
        when(products.findById(productId)).thenReturn(Optional.of(product));
        when(storage.upload(file)).thenReturn(new StoredImage("https://res.cloudinary.com/demo/polo.jpg", "catalog/polo"));
        when(images.saveAndFlush(any())).thenThrow(new IllegalStateException("database unavailable"));
        var service = new ProductImageService(products, images, storage);

        assertThatThrownBy(() -> service.upload(productId, file, 0, true))
                .isInstanceOf(IllegalStateException.class);
        verify(storage).delete("catalog/polo");
    }
}

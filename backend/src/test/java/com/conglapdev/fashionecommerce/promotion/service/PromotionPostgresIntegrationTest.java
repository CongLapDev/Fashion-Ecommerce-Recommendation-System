package com.conglapdev.fashionecommerce.promotion.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.catalog.entity.Brand;
import com.conglapdev.fashionecommerce.catalog.entity.Category;
import com.conglapdev.fashionecommerce.catalog.entity.Product;
import com.conglapdev.fashionecommerce.catalog.entity.ProductVariant;
import com.conglapdev.fashionecommerce.catalog.repository.BrandRepository;
import com.conglapdev.fashionecommerce.catalog.repository.CategoryRepository;
import com.conglapdev.fashionecommerce.catalog.repository.ProductRepository;
import com.conglapdev.fashionecommerce.catalog.repository.ProductVariantRepository;
import com.conglapdev.fashionecommerce.promotion.dto.CouponLineRequest;
import com.conglapdev.fashionecommerce.promotion.dto.CouponRequest;
import com.conglapdev.fashionecommerce.promotion.dto.CouponValidationRequest;
import com.conglapdev.fashionecommerce.promotion.entity.Coupon;
import com.conglapdev.fashionecommerce.promotion.repository.CouponRepository;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

// Do not cache a context whose class-owned database/Redis container is stopped after this class.
@org.springframework.test.annotation.DirtiesContext(classMode = org.springframework.test.annotation.DirtiesContext.ClassMode.AFTER_CLASS)
@SpringBootTest
@ActiveProfiles("test")
@Import(TestMessagingConfig.class)
@Testcontainers
class PromotionPostgresIntegrationTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", POSTGRES::getDriverClassName);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.jpa.properties.hibernate.dialect", () -> "org.hibernate.dialect.PostgreSQLDialect");
        registry.add("spring.flyway.enabled", () -> "true");
    }

    @Autowired PromotionService service;
    @Autowired CouponRepository coupons;
    @Autowired ProductVariantRepository variants;
    @Autowired ProductRepository products;
    @Autowired CategoryRepository categories;
    @Autowired BrandRepository brands;

    @BeforeEach
    void clean() {
        coupons.deleteAll();
        products.deleteAll();
        brands.deleteAll();
        categories.deleteAll();
    }

    @Test
    void concurrentConsumeAtLimitAllowsExactlyOneUse() throws Exception {
        ProductVariant variant = variant();
        Instant now = Instant.now();
        service.create(new CouponRequest("LASTONE", Coupon.Type.FIXED_AMOUNT, new BigDecimal("5"),
                BigDecimal.ZERO, null, 1, now.minusSeconds(60), now.plusSeconds(3600),
                true, Set.of(), null));
        var request = new CouponValidationRequest("LASTONE", List.of(new CouponLineRequest(variant.getId(), 1)));

        List<String> results = concurrent(2, () -> {
            try {
                service.consume(request);
                return "OK";
            } catch (AppException exception) {
                return exception.code();
            }
        });

        assertThat(results).containsExactlyInAnyOrder("OK", "COUPON_USAGE_LIMIT_REACHED");
        assertThat(coupons.findByCodeIgnoreCase("LASTONE").orElseThrow().getUsedCount()).isEqualTo(1);
    }

    private ProductVariant variant() {
        Category category = categories.saveAndFlush(new Category("Promotion", "promotion"));
        Brand brand = brands.saveAndFlush(new Brand("Promotion", "promotion"));
        Product product = products.saveAndFlush(new Product(category, brand, "Promotion product",
                "promotion-product", new BigDecimal("50")));
        return variants.saveAndFlush(new ProductVariant(product, "PROMO-SKU", new BigDecimal("50")));
    }

    private static <T> List<T> concurrent(int count, Callable<T> task) throws Exception {
        var ready = new CountDownLatch(count);
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(count)) {
            var futures = new ArrayList<java.util.concurrent.Future<T>>();
            for (int index = 0; index < count; index++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    start.await();
                    return task.call();
                }));
            }
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            var results = new ArrayList<T>();
            for (var future : futures) results.add(future.get(15, TimeUnit.SECONDS));
            return results;
        }
    }
}

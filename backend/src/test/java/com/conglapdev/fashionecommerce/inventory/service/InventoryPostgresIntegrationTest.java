package com.conglapdev.fashionecommerce.inventory.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.catalog.entity.Brand;
import com.conglapdev.fashionecommerce.catalog.entity.Category;
import com.conglapdev.fashionecommerce.catalog.entity.Product;
import com.conglapdev.fashionecommerce.catalog.entity.ProductVariant;
import com.conglapdev.fashionecommerce.catalog.repository.BrandRepository;
import com.conglapdev.fashionecommerce.catalog.repository.CategoryRepository;
import com.conglapdev.fashionecommerce.catalog.repository.ProductRepository;
import com.conglapdev.fashionecommerce.catalog.repository.ProductVariantRepository;
import com.conglapdev.fashionecommerce.inventory.dto.InventoryUpdateRequest;
import com.conglapdev.fashionecommerce.inventory.domain.StockStatus;
import com.conglapdev.fashionecommerce.inventory.repository.InventoryRepository;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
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
class InventoryPostgresIntegrationTest {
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
        registry.add("app.inventory.lock-timeout-sql", () -> "SET LOCAL lock_timeout = '3s'");
    }

    @Autowired InventoryService service;
    @Autowired InventoryRepository inventories;
    @Autowired ProductVariantRepository variants;
    @Autowired ProductRepository products;
    @Autowired CategoryRepository categories;
    @Autowired BrandRepository brands;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;

    @BeforeEach
    void clean() {
        inventories.deleteAll();
        products.deleteAll();
        brands.deleteAll();
        categories.deleteAll();
    }

    @Test
    void tenConcurrentReservationsForNineItemsAllowExactlyNine() throws Exception {
        UUID variantId = variant("RACE-9");
        setQuantity(variantId, 9);

        var results = concurrent(10, () -> reserveResult(variantId));

        assertThat(results).containsExactlyInAnyOrderElementsOf(expectedResults(9, 1, "OK", "INSUFFICIENT_STOCK"));
        assertThat(service.getAvailability(variantId).reservedQuantity()).isEqualTo(9);
        assertThat(service.getAvailability(variantId).availableQuantity()).isZero();
    }

    @Test
    void twoAdminUpdatesWithSameVersionRejectOneAsStale() throws Exception {
        UUID variantId = variant("ADMIN-RACE");
        long version = inventories.findByVariantId(variantId).orElseThrow().getVersion();

        var quantity = new java.util.concurrent.atomic.AtomicInteger(20);
        var results = concurrent(2, new Callable<>() {
            @Override public String call() {
                int next = quantity.getAndIncrement();
                try {
                    service.update(variantId, new InventoryUpdateRequest(next, 5, version));
                    return "OK";
                } catch (AppException exception) {
                    return exception.code();
                }
            }
        });

        assertThat(results).containsExactlyInAnyOrder("OK", "INVENTORY_VERSION_CONFLICT");
    }

    @Test
    void reversedBatchInputDoesNotDeadlockOrOversell() throws Exception {
        UUID first = variant("LOCK-A");
        UUID second = variant("LOCK-B");
        setQuantity(first, 2);
        setQuantity(second, 2);

        var batches = List.of(
                List.of(new StockRequest(first, 1), new StockRequest(second, 1)),
                List.of(new StockRequest(second, 1), new StockRequest(first, 1)));
        var index = new java.util.concurrent.atomic.AtomicInteger();
        var results = concurrent(2, () -> {
            service.reserveAll(batches.get(index.getAndIncrement()));
            return "OK";
        });

        assertThat(results).containsOnly("OK");
        assertThat(service.getAvailability(first).availableQuantity()).isZero();
        assertThat(service.getAvailability(second).availableQuantity()).isZero();
    }

    @Test
    void concurrentReleaseAndConsumeNeverMakeReservationNegative() throws Exception {
        UUID variantId = variant("RELEASE-CONSUME");
        setQuantity(variantId, 10);
        service.reserveAll(List.of(new StockRequest(variantId, 2)));
        var index = new java.util.concurrent.atomic.AtomicInteger();

        var results = concurrent(2, () -> {
            if (index.getAndIncrement() == 0) service.releaseAll(List.of(new StockRequest(variantId, 1)));
            else service.consumeReservedAll(List.of(new StockRequest(variantId, 1)));
            return "OK";
        });

        assertThat(results).containsOnly("OK");
        var availability = service.getAvailability(variantId);
        assertThat(availability.reservedQuantity()).isZero();
        assertThat(availability.quantity()).isEqualTo(9);
    }

    @Test
    void insufficientItemRollsBackWholeBatch() {
        UUID enough = variant("BATCH-ENOUGH");
        UUID insufficient = variant("BATCH-LOW");
        setQuantity(enough, 10);
        setQuantity(insufficient, 1);

        assertThatThrownBy(() -> service.reserveAll(List.of(
                new StockRequest(enough, 2), new StockRequest(insufficient, 2))))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.code()).isEqualTo("INSUFFICIENT_STOCK"));
        assertThat(service.getAvailability(enough).reservedQuantity()).isZero();
        assertThat(service.getAvailability(insufficient).reservedQuantity()).isZero();
    }

    @Test
    void adminListIncludesNullableVariantAttributes() {
        UUID variantId = variant("ATTRIBUTES-NULL");

        var response = service.list(0, 20, null, variantId, null, null).content().getFirst();

        assertThat(response.size()).isNull();
        assertThat(response.color()).isNull();
    }

    @Test
    void adminListIncludesVariantAttributesFromCatalogProjection() {
        UUID variantId = variant("ATTRIBUTES", "M", "Black");

        var response = service.list(0, 20, null, variantId, null, null).content().getFirst();

        assertThat(response.size()).isEqualTo("M");
        assertThat(response.color()).isEqualTo("Black");
    }

    @Test
    void dashboardStockFiltersMatchAvailableQuantityAndOnlyActiveCatalog() {
        UUID low = variant("LOW"), out = variant("OUT"), healthy = variant("HEALTHY"), hidden = variant("HIDDEN"), inactive = variant("INACTIVE");
        setQuantity(low, 10); setQuantity(out, 5); setQuantity(healthy, 10);
        setQuantity(hidden, 1); setQuantity(inactive, 2);
        service.reserveAll(List.of(new StockRequest(low, 7), new StockRequest(out, 5)));
        jdbc.update("UPDATE product_variants SET is_active=false WHERE id=?", hidden);
        jdbc.update("UPDATE products SET status='INACTIVE' WHERE id=(SELECT product_id FROM product_variants WHERE id=?)", inactive);

        assertThat(service.list(0, 20, null, null, null, null, StockStatus.LOW, true).content())
                .extracting(item -> item.variantId()).containsExactly(low);
        assertThat(service.list(0, 20, null, null, null, null, StockStatus.OUT_OF_STOCK, true).content())
                .extracting(item -> item.variantId()).containsExactly(out);
        assertThat(service.list(0, 20, null, null, null, null, StockStatus.HEALTHY, true).content())
                .extracting(item -> item.variantId()).containsExactly(healthy);
        assertThat(service.list(0, 20, null, null, null, null, StockStatus.LOW, false).totalElements()).isEqualTo(3);
        // The existing inclusive lowStock contract remains compatible.
        assertThat(service.list(0, 20, null, null, true, null).totalElements()).isEqualTo(4);
    }

    private UUID variant(String sku) {
        return variant(sku, null, null);
    }

    private UUID variant(String sku, String size, String color) {
        var category = categories.saveAndFlush(new Category("Category " + sku, "category-" + sku.toLowerCase()));
        var brand = brands.saveAndFlush(new Brand("Brand " + sku, "brand-" + sku.toLowerCase()));
        var product = products.saveAndFlush(new Product(category, brand, "Product " + sku,
                "product-" + sku.toLowerCase(), BigDecimal.TEN));
        var variant = new ProductVariant(product, sku, BigDecimal.TEN);
        variant.update(sku, size, color, null, BigDecimal.TEN, null, null, true);
        return variants.saveAndFlush(variant).getId();
    }

    private void setQuantity(UUID variantId, int quantity) {
        var inventory = inventories.findByVariantId(variantId).orElseThrow();
        service.update(variantId, new InventoryUpdateRequest(quantity, 5, inventory.getVersion()));
    }

    private String reserveResult(UUID variantId) {
        try {
            service.reserveAll(List.of(new StockRequest(variantId, 1)));
            return "OK";
        } catch (AppException exception) {
            return exception.code();
        }
    }

    private static List<String> expectedResults(int successes, int failures, String success, String failure) {
        var values = new ArrayList<String>();
        values.addAll(Collections.nCopies(successes, success));
        values.addAll(Collections.nCopies(failures, failure));
        return values;
    }

    private static <T> List<T> concurrent(int count, Callable<T> task) throws Exception {
        var ready = new CountDownLatch(count);
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(count)) {
            var futures = new ArrayList<java.util.concurrent.Future<T>>();
            for (int i = 0; i < count; i++) {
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

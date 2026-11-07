package com.conglapdev.fashionecommerce.cart.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.cart.dto.CartItemRequest;
import com.conglapdev.fashionecommerce.cart.dto.CartMergeRequest;
import com.conglapdev.fashionecommerce.cart.dto.GuestCartItemRequest;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestMessagingConfig.class)
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class CartMutationPostgresIntegrationTest {
    @Container static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", POSTGRES::getDriverClassName);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.jpa.properties.hibernate.dialect", () -> "org.hibernate.dialect.PostgreSQLDialect");
        registry.add("spring.flyway.enabled", () -> "true");
        registry.add("app.recommendation.scheduler.enabled", () -> "false");
        registry.add("app.recommendation.purchase-backfill-enabled", () -> "false");
    }

    @Autowired CartService carts;
    @Autowired JdbcTemplate jdbc;

    @Test void simultaneousFirstAddCreatesOneCartAndPreservesBothAcceptedQuantities() throws Exception {
        Fixture f = fixture();
        race(() -> { carts.add(f.user(), new CartItemRequest(f.variant(), 2)); return null; },
                () -> { carts.add(f.user(), new CartItemRequest(f.variant(), 3)); return null; });
        assertThat(carts.get(f.user()).items()).singleElement().satisfies(item -> assertThat(item.quantity()).isEqualTo(5));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM carts WHERE user_id=?", Integer.class, f.user())).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT reserved_quantity FROM inventory WHERE variant_id=?", Integer.class, f.variant())).isZero();
    }

    @Test void mergeRacingWithAddUsesMaxAndDoesNotLoseTheAddition() throws Exception {
        Fixture f = fixture();
        carts.add(f.user(), new CartItemRequest(f.variant(), 1));
        var merge = new CartMergeRequest(1, List.of(new GuestCartItemRequest(f.variant(), 4, Instant.now())));
        race(() -> { carts.merge(f.user(), merge); return null; },
                () -> { carts.add(f.user(), new CartItemRequest(f.variant(), 2)); return null; });
        // Serialized outcomes: max(1,4)+2=6, or max(1+2,4)=4.
        assertThat(carts.get(f.user()).items()).singleElement().satisfies(item -> assertThat(item.quantity()).isIn(4, 6));
    }

    @Test void competingAddsAcceptWholeRequestsAndRejectTheOneThatWouldExceedTen() throws Exception {
        Fixture f = fixture();
        var outcomes = new java.util.concurrent.ConcurrentLinkedQueue<String>();
        race(() -> { outcomes.add(addOutcome(f, 6)); return null; },
                () -> { outcomes.add(addOutcome(f, 5)); return null; });
        assertThat(outcomes.stream().filter(value -> value.equals("ACCEPTED")).count()).isEqualTo(1);
        assertThat(outcomes.stream().filter(value -> value.equals("VALIDATION_ERROR")).count()).isEqualTo(1);
        assertThat(carts.get(f.user()).items()).singleElement().satisfies(item -> assertThat(item.quantity()).isIn(5, 6));
        assertThat(jdbc.queryForObject("SELECT reserved_quantity FROM inventory WHERE variant_id=?",Integer.class,f.variant())).isZero();
    }

    private String addOutcome(Fixture fixture, int quantity) {
        try { carts.add(fixture.user(),new CartItemRequest(fixture.variant(),quantity));return "ACCEPTED"; }
        catch (com.conglapdev.fashionecommerce.shared.exception.AppException failure) { return failure.code(); }
    }

    private void race(Callable<Void> first, Callable<Void> second) throws Exception {
        try (var workers = Executors.newFixedThreadPool(2)) {
            var ready = new CountDownLatch(2);
            var start = new CountDownLatch(1);
            var a = workers.submit(() -> { ready.countDown(); if (!start.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Start timeout"); return first.call(); });
            var b = workers.submit(() -> { ready.countDown(); if (!start.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Start timeout"); return second.call(); });
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            a.get(15, TimeUnit.SECONDS);
            b.get(15, TimeUnit.SECONDS);
        }
    }

    private Fixture fixture() {
        UUID user = UUID.randomUUID(), category = UUID.randomUUID(), brand = UUID.randomUUID();
        UUID product = UUID.randomUUID(), variant = UUID.randomUUID();
        jdbc.update("INSERT INTO users(id,email,username,password_hash,full_name,status) VALUES (?,?,?,'hash','Cart Test','ACTIVE')", user, user + "@example.com", user.toString());
        jdbc.update("INSERT INTO categories(id,name,slug) VALUES (?,'Cart category',?)", category, category.toString());
        jdbc.update("INSERT INTO brands(id,name,slug) VALUES (?,?,?)", brand, brand.toString(), brand.toString());
        jdbc.update("INSERT INTO products(id,category_id,brand_id,name,slug,base_price) VALUES (?,?,?,'Cart shirt',?,100000)", product, category, brand, product.toString());
        jdbc.update("INSERT INTO product_variants(id,product_id,sku,size,color,price) VALUES (?,?,?,'M','White',100000)", variant, product, variant.toString());
        jdbc.update("UPDATE inventory SET quantity=20 WHERE variant_id=?", variant);
        return new Fixture(user, variant);
    }

    private record Fixture(UUID user, UUID variant) {}
}

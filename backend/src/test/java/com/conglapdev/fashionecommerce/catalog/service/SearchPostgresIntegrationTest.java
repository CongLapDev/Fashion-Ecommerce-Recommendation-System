package com.conglapdev.fashionecommerce.catalog.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.conglapdev.fashionecommerce.catalog.dto.ProductFilter;
import com.conglapdev.fashionecommerce.catalog.dto.ProductResponse;
import com.conglapdev.fashionecommerce.catalog.entity.*;
import com.conglapdev.fashionecommerce.catalog.repository.*;
import com.conglapdev.fashionecommerce.shared.api.PageResponse;
import com.conglapdev.fashionecommerce.TestMessagingConfig;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageRequest;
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
class SearchPostgresIntegrationTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", POSTGRES::getDriverClassName);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
        registry.add("spring.jpa.properties.hibernate.dialect", () -> "org.hibernate.dialect.PostgreSQLDialect");
        registry.add("spring.flyway.enabled", () -> "true");
    }

    @Autowired CatalogQueryService catalogQueryService;
    @Autowired ProductRepository productRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired BrandRepository brandRepository;
    @Autowired TagRepository tagRepository;
    @Autowired ProductVariantRepository variantRepository;

    private Category catAoThun;
    private Category catAoSoMi;
    private Brand brandAligro;
    private Brand brandNovelty;
    private Tag tagCooling;
    private Product prodVaiExact;
    private Product prodVaiStarts;
    private Product prodVaiContains;
    private Product prodMaterial;
    private Product prodStyle;
    private Product prodSku;
    private Product prodInactive;

    @BeforeEach
    void setUp() {
        productRepository.deleteAll();
        categoryRepository.deleteAll();
        brandRepository.deleteAll();
        tagRepository.deleteAll();

        catAoThun = categoryRepository.save(new Category("Áo thun nam", "ao-thun-nam"));
        catAoSoMi = categoryRepository.save(new Category("Áo sơ mi nam", "ao-so-mi-nam"));
        brandAligro = brandRepository.save(new Brand("Aligro", "aligro"));
        brandNovelty = brandRepository.save(new Brand("Novelty", "novelty"));
        tagCooling = tagRepository.save(new Tag("Thoáng khí", "thoang-khi"));

        // 1. Exact match name "Vải"
        prodVaiExact = new Product(catAoThun, brandAligro, "Vải", "vai-exact", BigDecimal.valueOf(100000));
        prodVaiExact.update(catAoThun, brandAligro, "Vải", "vai-exact", "Mo ta", Product.Status.ACTIVE, Product.Gender.MALE, "Casual", "Cotton", BigDecimal.valueOf(100000), java.util.Set.of());
        productRepository.save(prodVaiExact);

        // 2. Starts with "Vải Bamboo"
        prodVaiStarts = new Product(catAoThun, brandAligro, "Vải Bamboo cao cấp", "vai-bamboo", BigDecimal.valueOf(150000));
        prodVaiStarts.update(catAoThun, brandAligro, "Vải Bamboo cao cấp", "vai-bamboo", "Mo ta", Product.Status.ACTIVE, Product.Gender.MALE, "Casual", "Bamboo", BigDecimal.valueOf(150000), java.util.Set.of());
        productRepository.save(prodVaiStarts);

        // 3. Contains "Áo polo vải Coolmax"
        prodVaiContains = new Product(catAoThun, brandNovelty, "Áo polo vải Coolmax nhẹ", "ao-polo-vai-coolmax", BigDecimal.valueOf(250000));
        prodVaiContains.update(catAoThun, brandNovelty, "Áo polo vải Coolmax nhẹ", "ao-polo-vai-coolmax", "Mo ta", Product.Status.ACTIVE, Product.Gender.MALE, "Office", "Coolmax", BigDecimal.valueOf(250000), java.util.Set.of());
        productRepository.save(prodVaiContains);

        // 4. Material search match ("Chất liệu Vải sợi tre")
        prodMaterial = new Product(catAoSoMi, brandAligro, "Áo sơ mi trắng", "ao-so-mi-trang", BigDecimal.valueOf(300000));
        prodMaterial.update(catAoSoMi, brandAligro, "Áo sơ mi trắng", "ao-so-mi-trang", "Mo ta", Product.Status.ACTIVE, Product.Gender.MALE, "Office", "Vải sợi tre", BigDecimal.valueOf(300000), java.util.Set.of());
        productRepository.save(prodMaterial);

        // 5. Style match
        prodStyle = new Product(catAoThun, brandAligro, "Áo ba lỗ thể thao", "ao-ba-lo-the-thao", BigDecimal.valueOf(120000));
        prodStyle.update(catAoThun, brandAligro, "Áo ba lỗ thể thao", "ao-ba-lo-the-thao", "Mo ta", Product.Status.ACTIVE, Product.Gender.MALE, "Vintage", "Thun", BigDecimal.valueOf(120000), java.util.Set.of(tagCooling));
        productRepository.save(prodStyle);

        // 6. SKU match via variant
        prodSku = new Product(catAoThun, brandNovelty, "Áo thun cơ bản", "ao-thun-co-ban", BigDecimal.valueOf(180000));
        prodSku.update(catAoThun, brandNovelty, "Áo thun cơ bản", "ao-thun-co-ban", "Mo ta", Product.Status.ACTIVE, Product.Gender.FEMALE, "Casual", "Cotton", BigDecimal.valueOf(180000), java.util.Set.of());
        productRepository.save(prodSku);
        var variant = new ProductVariant(prodSku, "SKU-VAI-SPECIAL-01", BigDecimal.valueOf(180000));
        variantRepository.save(variant);

        // 7. Inactive product (should NEVER appear)
        prodInactive = new Product(catAoThun, brandAligro, "Vải ẩn", "vai-an", BigDecimal.valueOf(100000));
        prodInactive.changeStatus(Product.Status.INACTIVE);
        productRepository.save(prodInactive);
    }

    @Test
    @DisplayName("Tìm từ có dấu 'vải' và không dấu 'vai' trả về cùng tập kết quả")
    void searchAccentedAndUnaccentedMatchSameProducts() {
        PageResponse<ProductResponse> resAccented = catalogQueryService.listProducts(
                new ProductFilter(null, null, null, null, null, null, "vải"),
                PageRequest.of(0, 20),
                "relevance"
        );

        PageResponse<ProductResponse> resUnaccented = catalogQueryService.listProducts(
                new ProductFilter(null, null, null, null, null, null, "vai"),
                PageRequest.of(0, 20),
                "relevance"
        );

        assertThat(resAccented.totalElements()).isEqualTo(resUnaccented.totalElements());
        assertThat(resAccented.content())
                .extracting(ProductResponse::id)
                .containsExactlyElementsOf(resUnaccented.content().stream().map(ProductResponse::id).toList());

        // Inactive product must not appear
        assertThat(resAccented.content())
                .extracting(ProductResponse::id)
                .doesNotContain(prodInactive.getId());
    }

    @Test
    @DisplayName("Relevance ranking ưu tiên exact > startsWith > contains")
    void searchRelevanceRankingOrder() {
        PageResponse<ProductResponse> res = catalogQueryService.listProducts(
                new ProductFilter(null, null, null, null, null, null, "vải"),
                PageRequest.of(0, 20),
                "relevance"
        );

        // First is exact match "Vải"
        assertThat(res.content().get(0).id()).isEqualTo(prodVaiExact.getId());
        // Second is starts-with "Vải Bamboo cao cấp"
        assertThat(res.content().get(1).id()).isEqualTo(prodVaiStarts.getId());
        // Third is contains "Áo polo vải Coolmax nhẹ"
        assertThat(res.content().get(2).id()).isEqualTo(prodVaiContains.getId());
    }

    @Test
    @DisplayName("Tìm theo material, style, category, brand, tag và SKU")
    void searchByVariousFields() {
        // Material
        PageResponse<ProductResponse> resMat = catalogQueryService.listProducts(
                new ProductFilter(null, null, null, null, null, null, "sợi tre"),
                PageRequest.of(0, 10), "relevance"
        );
        assertThat(resMat.content()).extracting(ProductResponse::id).contains(prodMaterial.getId());

        // Style
        PageResponse<ProductResponse> resStyle = catalogQueryService.listProducts(
                new ProductFilter(null, null, null, null, null, null, "Vintage"),
                PageRequest.of(0, 10), "relevance"
        );
        assertThat(resStyle.content()).extracting(ProductResponse::id).contains(prodStyle.getId());

        // Category
        PageResponse<ProductResponse> resCat = catalogQueryService.listProducts(
                new ProductFilter(null, null, null, null, null, null, "Áo sơ mi nam"),
                PageRequest.of(0, 10), "relevance"
        );
        assertThat(resCat.content()).extracting(ProductResponse::id).contains(prodMaterial.getId());

        // Brand
        PageResponse<ProductResponse> resBrand = catalogQueryService.listProducts(
                new ProductFilter(null, null, null, null, null, null, "Novelty"),
                PageRequest.of(0, 10), "relevance"
        );
        assertThat(resBrand.content()).extracting(ProductResponse::id).contains(prodVaiContains.getId(), prodSku.getId());

        // Tag
        PageResponse<ProductResponse> resTag = catalogQueryService.listProducts(
                new ProductFilter(null, null, null, null, null, null, "Thoáng khí"),
                PageRequest.of(0, 10), "relevance"
        );
        assertThat(resTag.content()).extracting(ProductResponse::id).contains(prodStyle.getId());

        // SKU
        PageResponse<ProductResponse> resSku = catalogQueryService.listProducts(
                new ProductFilter(null, null, null, null, null, null, "SKU-VAI-SPECIAL-01"),
                PageRequest.of(0, 10), "relevance"
        );
        assertThat(resSku.content()).extracting(ProductResponse::id).contains(prodSku.getId());
    }

    @Test
    @DisplayName("Kết hợp search với bộ lọc gender và pagination ổn định")
    void searchCombinedWithFilterAndPagination() {
        PageResponse<ProductResponse> resMale = catalogQueryService.listProducts(
                new ProductFilter(null, null, Product.Gender.MALE, null, null, null, "vải"),
                PageRequest.of(0, 2), "relevance"
        );

        assertThat(resMale.totalElements()).isGreaterThanOrEqualTo(3);
        assertThat(resMale.content()).hasSize(2);
        assertThat(resMale.totalPages()).isGreaterThanOrEqualTo(2);

        PageResponse<ProductResponse> resMalePage2 = catalogQueryService.listProducts(
                new ProductFilter(null, null, Product.Gender.MALE, null, null, null, "vải"),
                PageRequest.of(1, 2), "relevance"
        );

        // Content of page 2 does not overlap with page 1
        assertThat(resMalePage2.content())
                .extracting(ProductResponse::id)
                .doesNotContainAnyElementsOf(resMale.content().stream().map(ProductResponse::id).toList());
    }

    @Test
    @DisplayName("Query tìm kiếm tôn trọng sort explicit: newest, popular, price_asc, price_desc")
    void searchRespectsExplicitSort() {
        // Explicit sort = price_asc
        PageResponse<ProductResponse> resPriceAsc = catalogQueryService.listProducts(
                new ProductFilter(null, null, null, null, null, null, "vải"),
                PageRequest.of(0, 10), "price_asc"
        );
        assertThat(resPriceAsc.content()).isSortedAccordingTo(
                java.util.Comparator.comparing(ProductResponse::basePrice)
        );

        // Explicit sort = price_desc
        PageResponse<ProductResponse> resPriceDesc = catalogQueryService.listProducts(
                new ProductFilter(null, null, null, null, null, null, "vải"),
                PageRequest.of(0, 10), "price_desc"
        );
        assertThat(resPriceDesc.content()).isSortedAccordingTo(
                (p1, p2) -> p2.basePrice().compareTo(p1.basePrice())
        );

        // Explicit sort = newest
        PageResponse<ProductResponse> resNewest = catalogQueryService.listProducts(
                new ProductFilter(null, null, null, null, null, null, "vải"),
                PageRequest.of(0, 10), "newest"
        );
        assertThat(resNewest.content()).isNotEmpty();
    }

    @Test
    @DisplayName("Lọc danh mục cha trả về sản phẩm thuộc danh mục con")
    void parentCategoryFilterIncludesDirectChildren() {
        Category parent = categoryRepository.save(new Category("Quần dài nam", "quan-dai-nam"));
        Category child = new Category("Quần jeans nam", "quan-jeans-nam");
        child.update("Quần jeans nam", "quan-jeans-nam", null, null, 0, true, parent);
        child = categoryRepository.save(child);

        Product jeans = new Product(child, brandAligro, "Quần jeans ống đứng", "quan-jeans-ong-dung",
                BigDecimal.valueOf(450000));
        productRepository.save(jeans);

        PageResponse<ProductResponse> filtered = catalogQueryService.listProducts(
                new ProductFilter(parent.getId(), null, null, null, null, null, null),
                PageRequest.of(0, 20), "newest"
        );
        assertThat(filtered.content()).extracting(ProductResponse::id).contains(jeans.getId());

        PageResponse<ProductResponse> searched = catalogQueryService.listProducts(
                new ProductFilter(parent.getId(), null, null, null, null, null, "jeans"),
                PageRequest.of(0, 20), "relevance"
        );
        assertThat(searched.content()).extracting(ProductResponse::id).contains(jeans.getId());
    }
}

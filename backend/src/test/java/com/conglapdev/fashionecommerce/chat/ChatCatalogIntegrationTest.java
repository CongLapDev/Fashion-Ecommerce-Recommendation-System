package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import com.conglapdev.fashionecommerce.catalog.entity.*;
import com.conglapdev.fashionecommerce.catalog.service.ChatCatalogAdapter;
import com.conglapdev.fashionecommerce.inventory.service.ChatInventoryAdapter;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Criteria;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest(showSql = false, properties = {"logging.level.org.hibernate.SQL=OFF", "logging.level.org.springframework.jdbc=OFF",
        "spring.datasource.url=jdbc:h2:mem:chat_catalog;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;INIT=CREATE ALIAS IF NOT EXISTS unaccent FOR 'com.conglapdev.fashionecommerce.test.H2Functions.unaccent'"})
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({ChatCatalogAdapter.class, ChatInventoryAdapter.class})
class ChatCatalogIntegrationTest {
    @Autowired TestEntityManager em;
    @Autowired ChatCatalogAdapter catalog;
    @Autowired ChatInventoryAdapter inventory;
    @Autowired JdbcTemplate jdbc;
    private Category category;
    private Brand brand;
    private Product product;
    private ProductVariant small;
    private ProductVariant large;
    @BeforeEach void seed() {
        category = em.persist(new Category("Áo sơ mi", "ao-" + UUID.randomUUID()));
        brand = em.persist(new Brand("HCL", "hcl-" + UUID.randomUUID()));
        product = em.persist(new Product(category, brand, "Áo sơ mi trắng", "ao-" + UUID.randomUUID(), new BigDecimal("400000")));
        small = variant("S", "400000"); large = variant("L", "550000");
        em.flush();
        stock(small, 2, 0); stock(large, 1, 1);
    }
    private ProductVariant variant(String size, String price) {
        var v = new ProductVariant(product, UUID.randomUUID().toString(), new BigDecimal(price));
        v.update(v.getSku(), size, "Trắng", "#ffffff", new BigDecimal(price), null, null, true);
        return em.persist(v);
    }
    private void stock(ProductVariant v, int quantity, int reserved) {
        jdbc.update("INSERT INTO inventory(id,variant_id,quantity,reserved_quantity,reorder_threshold,updated_at,version) VALUES (?,?,?,?,5,CURRENT_TIMESTAMP,0)",
                UUID.randomUUID(), v.getId(), quantity, reserved);
    }
    @Test void filtersActualVariantPriceInsteadOfBasePrice() {
        assertThat(catalog.search(new Criteria("ao so mi", "L", "trang", "HCL", null, new BigDecimal("500000")), null, null, 12)).isEmpty();
        assertThat(catalog.search(new Criteria("ao", "S", "Trắng", "HCL", null, new BigDecimal("500000")), null, null, 12))
                .extracting(v -> v.variantId()).containsExactly(small.getId());
    }
    @Test void exactVariantAvailabilitySubtractsReservations() {
        assertThat(inventory.availableVariants(List.of(small.getId(), large.getId()))).containsExactly(small.getId());
        assertThat(inventory.availableQuantities(List.of(small.getId(),large.getId()))).containsEntry(small.getId(),2L).doesNotContainKey(large.getId());
    }
    @Test void excludesInactiveProductCategoryBrandAndVariant() {
        small.deactivate(); em.flush();
        assertThat(catalog.search(Criteria.empty(), List.of(small.getId()), null, 12)).isEmpty();
        small.activate(); product.changeStatus(Product.Status.INACTIVE); em.flush();
        assertThat(catalog.search(Criteria.empty(), null, List.of(product.getId()), 12)).isEmpty();
        product.changeStatus(Product.Status.DISCONTINUED);em.flush();
        assertThat(catalog.search(Criteria.empty(),null,List.of(product.getId()),12)).isEmpty();
        product.changeStatus(Product.Status.ACTIVE); category.deactivate(); em.flush();
        assertThat(catalog.search(Criteria.empty(), null, List.of(product.getId()), 12)).isEmpty();
        category.update(category.getName(), category.getSlug(), null, null, 0, true, null);
        brand.deactivate(); em.flush();
        assertThat(catalog.search(Criteria.empty(), null, List.of(product.getId()), 12)).isEmpty();
    }
    @Test void unknownBrandAndWildcardDoNotReturnSubstitutes() {
        assertThat(catalog.search(new Criteria("áo", null, null, "Gucci", null, null), null, null, 12)).isEmpty();
        assertThat(catalog.search(new Criteria("%", null, null, null, null, null), null, null, 12)).isEmpty();
    }
    @Test void advertisedUnisexCannotBypassOppositeVerifiedGender() {
        jdbc.update("UPDATE products SET name=?, gender='FEMALE' WHERE id=?", "Áo sơ mi unisex công sở", product.getId());
        var c = new Criteria("áo", null, null, null, null, null,
                com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Gender.MALE, List.of(), List.of(), List.of(), null);
        var found = catalog.search(c, List.of(small.getId()), null, 12);
        assertThat(found).isEmpty(); // A title is no longer permission to bypass the confirmed DB gender.
    }
    @Test void negativeColorsAreFilteredBeforeSizesAndColorsAreAggregated() {
        var black = new ProductVariant(product, UUID.randomUUID().toString(), new BigDecimal("450000"));
        black.update(black.getSku(), "M", "Đen", "#000000", new BigDecimal("450000"), null, null, true);
        em.persist(black); em.flush(); stock(black, 2, 0);
        var json = new com.fasterxml.jackson.databind.ObjectMapper();
        var values = json.convertValue(AiChatTypes.Need.empty("SELF"), java.util.Map.class);
        values.put("negatives", List.of(new AiChatTypes.Negative(AiChatTypes.Field.COLOR,
                AiChatTypes.PredicateOp.NOT_IN, List.of("trang"), null)));
        var need = json.convertValue(values, AiChatTypes.Need.class);
        var state = new AiChatTypes.State(5, 0, need, List.of(), List.of(), List.of(), List.of(), "NONE", AiChatTypes.Intent.SEARCH);
        var tools = new AiCatalogTools(catalog, inventory, state, List.of());
        var result = tools.search(new AiChatTypes.Search(List.of(), List.of(), null)).products().stream().map(AiCatalogTools.Candidate::variant).toList();
        assertThat(result).hasSize(1);
        assertThat(result.getFirst().availableSizes()).containsExactly("M");
        assertThat(result.getFirst().availableColors()).containsExactly("Đen");
    }
}

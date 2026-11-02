package com.conglapdev.fashionecommerce.catalog.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.catalog.entity.Brand;
import com.conglapdev.fashionecommerce.catalog.entity.Category;
import com.conglapdev.fashionecommerce.catalog.entity.Product;
import com.conglapdev.fashionecommerce.catalog.entity.ProductImage;
import com.conglapdev.fashionecommerce.catalog.entity.ProductVariant;
import com.conglapdev.fashionecommerce.catalog.entity.Tag;
import com.conglapdev.fashionecommerce.catalog.repository.BrandRepository;
import com.conglapdev.fashionecommerce.catalog.repository.CategoryRepository;
import com.conglapdev.fashionecommerce.catalog.repository.ProductRepository;
import com.conglapdev.fashionecommerce.catalog.repository.ProductImageRepository;
import com.conglapdev.fashionecommerce.catalog.repository.ProductVariantRepository;
import com.conglapdev.fashionecommerce.catalog.repository.TagRepository;
import com.conglapdev.fashionecommerce.catalog.service.ImageStorage;
import com.conglapdev.fashionecommerce.catalog.service.StoredImage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.autoconfigure.web.servlet.MultipartProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.util.unit.DataSize;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestMessagingConfig.class)
class CatalogControllerIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ProductRepository products;
    @Autowired ProductImageRepository images;
    @Autowired ProductVariantRepository variants;
    @Autowired CategoryRepository categories;
    @Autowired BrandRepository brands;
    @Autowired TagRepository tags;
    @MockitoBean ImageStorage storage;
    @Autowired MultipartProperties multipartProperties;

    @BeforeEach
    void cleanCatalog() {
        products.deleteAll();
        tags.deleteAll();
        brands.deleteAll();
        categories.deleteAll();
    }

    @Test
    void categoryUpdatePreservesFullPayloadIncludingInactiveParentAndOrder() throws Exception {
        var parent = categories.saveAndFlush(new Category("Parent", "parent"));
        var child = categories.saveAndFlush(new Category("Child", "child"));
        mvc.perform(put("/v1/admin/categories/{id}", child.getId()).with(adminJwt())
                .contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"Child updated","slug":"child-updated","description":"Description",
                 "imageUrl":"https://cdn/category.jpg","sortOrder":17,"active":false,"parentId":"%s"}
                """.formatted(parent.getId())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.sortOrder").value(17))
            .andExpect(jsonPath("$.data.parentId").value(parent.getId().toString()))
            .andExpect(jsonPath("$.data.active").value(false))
            .andExpect(jsonPath("$.data.description").value("Description"))
            .andExpect(jsonPath("$.data.imageUrl").value("https://cdn/category.jpg"));
        assertThat(categories.findById(child.getId()).orElseThrow().getSortOrder()).isEqualTo(17);
    }

    @Test
    void brandUpdatePreservesDescriptionLogoAndInactiveStatus() throws Exception {
        var brand = brands.saveAndFlush(new Brand("HCL", "hcl"));
        mvc.perform(put("/v1/admin/brands/{id}", brand.getId()).with(adminJwt())
                .contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"HCL updated","slug":"hcl-updated","description":"Description",
                 "logoUrl":"https://cdn/logo.jpg","active":false}
                """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.active").value(false))
            .andExpect(jsonPath("$.data.logoUrl").value("https://cdn/logo.jpg"))
            .andExpect(jsonPath("$.data.description").value("Description"));
    }

    @Test
    void adminDetailIncludesDraftInactiveVariantsImagesAndTagsButPublicCannotReadDraft() throws Exception {
        var product = product("Draft", "draft");
        product.changeStatus(Product.Status.DRAFT);
        var tag = tags.saveAndFlush(new Tag("Summer", "summer"));
        product.getTags().add(tag);
        products.saveAndFlush(product);
        var inactive = new ProductVariant(product, "DRAFT-INACTIVE", BigDecimal.valueOf(99000));
        inactive.deactivate();
        variants.saveAndFlush(inactive);
        variants.saveAndFlush(new ProductVariant(product, "DRAFT-ACTIVE", BigDecimal.valueOf(99000)));
        images.saveAndFlush(new ProductImage(product, "https://cdn/detail.jpg", "catalog/detail", 0, true));
        mvc.perform(get("/v1/admin/products/{id}", product.getId()).with(adminJwt()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("DRAFT"))
            .andExpect(jsonPath("$.data.variants.length()").value(2))
            .andExpect(jsonPath("$.data.variants[?(@.active == false)].sku").value(org.hamcrest.Matchers.hasItem("DRAFT-INACTIVE")))
            .andExpect(jsonPath("$.data.images[0].primary").value(true))
            .andExpect(jsonPath("$.data.tags[0].slug").value("summer"));
        mvc.perform(get("/v1/products/{slug}", product.getSlug())).andExpect(status().isNotFound());
        mvc.perform(get("/v1/products")).andExpect(jsonPath("$.data.totalElements").value(0));
    }

    @Test
    void adminDetailRequiresAdminAndMissingIdReturnsNotFound() throws Exception {
        var id = java.util.UUID.randomUUID();
        mvc.perform(get("/v1/admin/products/{id}", id)).andExpect(status().isUnauthorized());
        mvc.perform(get("/v1/admin/products/{id}", id).with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
            .andExpect(status().isForbidden());
        mvc.perform(get("/v1/admin/products/{id}", id).with(adminJwt()))
            .andExpect(status().isNotFound()).andExpect(jsonPath("$.error.code").value("CATALOG_PRODUCT_NOT_FOUND"));
    }

    @Test
    void productsArePublic() throws Exception {
        mvc.perform(get("/v1/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void adminProductCreationRequiresAdminRole() throws Exception {
        var body = """
                {"categoryId":"00000000-0000-0000-0000-000000000001",
                 "brandId":"00000000-0000-0000-0000-000000000002",
                 "name":"Ao polo","slug":"ao-polo","basePrice":399000,"status":"ACTIVE"}
                """;
        mvc.perform(post("/v1/admin/products").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/v1/admin/products")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER")))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanCreateProduct() throws Exception {
        var category = categories.saveAndFlush(new Category("Ao nam", "ao-nam"));
        var brand = brands.saveAndFlush(new Brand("HCL", "hcl"));
        mvc.perform(post("/v1/admin/products")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId":"%s","brandId":"%s",
                                 "name":"Ao polo","slug":"ao-polo","basePrice":399000,"status":"ACTIVE"}
                                """.formatted(category.getId(), brand.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.slug").value("ao-polo"));
    }

    @Test
    void updatingCategoryToDuplicateSlugReturnsConflict() throws Exception {
        categories.saveAndFlush(new Category("Ao nam", "ao-nam"));
        var target = categories.saveAndFlush(new Category("Ao nu", "ao-nu"));

        mvc.perform(put("/v1/admin/categories/{id}", target.getId())
                        .with(adminJwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ao nu","slug":"ao-nam","sortOrder":0,"active":true}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("CATEGORY_SLUG_EXISTS"))
                .andExpect(jsonPath("$.error.message").value("Category slug already exists"));
    }

    @Test
    void updatingBrandToDuplicateNameReturnsConflict() throws Exception {
        brands.saveAndFlush(new Brand("HCL", "hcl"));
        var target = brands.saveAndFlush(new Brand("Local Brand", "local-brand"));

        mvc.perform(put("/v1/admin/brands/{id}", target.getId())
                        .with(adminJwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"HCL","slug":"local-brand","active":true}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("BRAND_NAME_EXISTS"))
                .andExpect(jsonPath("$.error.message").value("Brand name already exists"));
    }

    @Test
    void updatingTagToDuplicateSlugReturnsConflict() throws Exception {
        tags.saveAndFlush(new Tag("Mua he", "mua-he"));
        var target = tags.saveAndFlush(new Tag("Mua dong", "mua-dong"));

        mvc.perform(put("/v1/admin/tags/{id}", target.getId())
                        .with(adminJwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Mua dong","slug":"mua-he"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("TAG_SLUG_EXISTS"))
                .andExpect(jsonPath("$.error.message").value("Tag slug already exists"));
    }

    @Test
    void updatingProductToDuplicateSlugReturnsConflict() throws Exception {
        var category = categories.saveAndFlush(new Category("Ao nam", "ao-nam"));
        var brand = brands.saveAndFlush(new Brand("HCL", "hcl"));
        products.saveAndFlush(new Product(category, brand, "Ao polo", "ao-polo", BigDecimal.valueOf(399000)));
        var target = products.saveAndFlush(new Product(category, brand, "Ao khoac", "ao-khoac", BigDecimal.valueOf(599000)));

        mvc.perform(put("/v1/admin/products/{id}", target.getId())
                        .with(adminJwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId":"%s","brandId":"%s","name":"Ao khoac",
                                 "slug":"ao-polo","basePrice":599000,"status":"ACTIVE"}
                                """.formatted(category.getId(), brand.getId())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("PRODUCT_SLUG_EXISTS"))
                .andExpect(jsonPath("$.error.message").value("Product slug already exists"));
    }

    @Test
    void inactiveVariantIsVisibleToAdminButHiddenFromPublic() throws Exception {
        var product = product("Ao polo", "ao-polo");
        var variant = new ProductVariant(product, "POLO-INACTIVE", BigDecimal.valueOf(399000));
        variant.deactivate();
        variants.saveAndFlush(variant);

        mvc.perform(get("/v1/admin/products?page=0&size=20").with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].variants[0].sku").value("POLO-INACTIVE"))
                .andExpect(jsonPath("$.data.content[0].variants[0].active").value(false));

        mvc.perform(get("/v1/products/{slug}", product.getSlug()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.variants.length()").value(0));
    }

    @Test
    void adminCanReactivateVariant() throws Exception {
        var product = product("Ao khoac", "ao-khoac");
        var variant = new ProductVariant(product, "JACKET-INACTIVE", BigDecimal.valueOf(599000));
        variant.deactivate();
        variants.saveAndFlush(variant);

        mvc.perform(patch("/v1/admin/products/{productId}/variants/{variantId}/activate",
                        product.getId(), variant.getId()).with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(true));
    }

    @Test
    void changingPrimaryImageDemotesPreviousPrimary() throws Exception {
        var product = product("Ao so mi", "ao-so-mi");
        var first = images.saveAndFlush(new ProductImage(product, "https://cdn/first.jpg", "catalog/first", 0, true));
        var second = images.saveAndFlush(new ProductImage(product, "https://cdn/second.jpg", "catalog/second", 1, false));

        mvc.perform(put("/v1/admin/products/{productId}/images/{imageId}", product.getId(), second.getId())
                        .with(adminJwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sortOrder":1,"primary":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.primary").value(true));

        mvc.perform(get("/v1/admin/products?page=0&size=20").with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].images[0].id").value(first.getId().toString()))
                .andExpect(jsonPath("$.data.content[0].images[0].primary").value(false))
                .andExpect(jsonPath("$.data.content[0].images[1].id").value(second.getId().toString()))
                .andExpect(jsonPath("$.data.content[0].images[1].primary").value(true));
    }

    @Test
    void uploadsImagesAtOnePointTwoMegabytesAndExactlyEightMebibytes() throws Exception {
        assertThat(multipartProperties.getMaxFileSize()).isEqualTo(DataSize.ofMegabytes(10));
        assertThat(multipartProperties.getMaxRequestSize()).isEqualTo(DataSize.ofMegabytes(10));
        var product = product("Ao upload", "ao-upload");
        when(storage.upload(any(MultipartFile.class))).thenAnswer(invocation ->
                new StoredImage("https://cdn/upload.jpg", "catalog/" + java.util.UUID.randomUUID()));

        for (int size : new int[] {1_200_000, 8 * 1024 * 1024}) {
            var file = new MockMultipartFile("file", "upload.jpg", "image/jpeg", new byte[size]);
            mvc.perform(multipart("/v1/admin/products/{id}/images", product.getId())
                            .file(file).param("sortOrder", "0").param("primary", "false")
                            .with(adminJwt()))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.success").value(true));
        }
    }

    @Test
    void rejectsImageImmediatelyAboveEightMebibytes() throws Exception {
        var product = product("Ao qua lon", "ao-qua-lon");
        var file = new MockMultipartFile(
                "file", "too-large.jpg", "image/jpeg", new byte[8 * 1024 * 1024 + 1]);

        mvc.perform(multipart("/v1/admin/products/{id}/images", product.getId())
                        .file(file).param("sortOrder", "0").param("primary", "false")
                        .with(adminJwt()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("PRODUCT_IMAGE_TOO_LARGE"))
                .andExpect(jsonPath("$.error.message").value("Product image exceeds the 8 MB limit"));
    }

    @Test
    void adminCanCreateUpdateAndDeleteCategory() throws Exception {
        mvc.perform(post("/v1/admin/categories").with(adminJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ao nam","slug":"ao-nam","description":"Danh muc ao nam",
                                 "sortOrder":1,"active":true}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.slug").value("ao-nam"));

        var category = categories.findAll().getFirst();
        mvc.perform(put("/v1/admin/categories/{id}", category.getId()).with(adminJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Ao nam cao cap","slug":"ao-nam-cao-cap","sortOrder":2,"active":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Ao nam cao cap"))
                .andExpect(jsonPath("$.data.sortOrder").value(2));

        mvc.perform(delete("/v1/admin/categories/{id}", category.getId()).with(adminJwt()))
                .andExpect(status().isOk());
        mvc.perform(get("/v1/admin/categories").with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].active").value(false));
    }

    @Test
    void adminCanCreateUpdateAndDeleteBrand() throws Exception {
        mvc.perform(post("/v1/admin/brands").with(adminJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"HCL","slug":"hcl","description":"Local brand","active":true}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.slug").value("hcl"));

        var brand = brands.findAll().getFirst();
        mvc.perform(put("/v1/admin/brands/{id}", brand.getId()).with(adminJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"HCL Fashion","slug":"hcl-fashion","active":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("HCL Fashion"));

        mvc.perform(delete("/v1/admin/brands/{id}", brand.getId()).with(adminJwt()))
                .andExpect(status().isOk());
        mvc.perform(get("/v1/admin/brands").with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].active").value(false));
    }

    @Test
    void adminCanCreateUpdateAndDeleteTag() throws Exception {
        mvc.perform(post("/v1/admin/tags").with(adminJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Mua he","slug":"mua-he"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.slug").value("mua-he"));

        var tag = tags.findAll().getFirst();
        mvc.perform(put("/v1/admin/tags/{id}", tag.getId()).with(adminJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"He 2026","slug":"he-2026"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("He 2026"));

        mvc.perform(delete("/v1/admin/tags/{id}", tag.getId()).with(adminJwt()))
                .andExpect(status().isOk());
        mvc.perform(get("/v1/admin/tags").with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void adminCanUpdateAndDeleteProduct() throws Exception {
        var product = product("Ao polo", "ao-polo");

        mvc.perform(put("/v1/admin/products/{id}", product.getId()).with(adminJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId":"%s","brandId":"%s","name":"Ao polo premium",
                                 "slug":"ao-polo-premium","description":"Updated","status":"ACTIVE",
                                 "basePrice":499000}
                                """.formatted(product.getCategory().getId(), product.getBrand().getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.slug").value("ao-polo-premium"))
                .andExpect(jsonPath("$.data.basePrice").value(499000));

        mvc.perform(delete("/v1/admin/products/{id}", product.getId()).with(adminJwt()))
                .andExpect(status().isOk());
        mvc.perform(get("/v1/admin/products?status=DISCONTINUED&page=0&size=20").with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].status").value("DISCONTINUED"));
    }

    @Test
    void adminProductListIsPaginated() throws Exception {
        var category = categories.saveAndFlush(new Category("Ao nam", "ao-nam"));
        var brand = brands.saveAndFlush(new Brand("HCL", "hcl"));
        products.saveAndFlush(new Product(category, brand, "Ao mot", "ao-mot", BigDecimal.valueOf(100000)));
        products.saveAndFlush(new Product(category, brand, "Ao hai", "ao-hai", BigDecimal.valueOf(200000)));
        products.saveAndFlush(new Product(category, brand, "Ao ba", "ao-ba", BigDecimal.valueOf(300000)));

        mvc.perform(get("/v1/admin/products?page=1&size=2").with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.size").value(2))
                .andExpect(jsonPath("$.data.totalElements").value(3))
                .andExpect(jsonPath("$.data.totalPages").value(2))
                .andExpect(jsonPath("$.data.content.length()").value(1))
                .andExpect(jsonPath("$.data.last").value(true));
    }

    private Product product(String name, String slug) {
        var category = categories.saveAndFlush(new Category("Danh muc " + slug, "category-" + slug));
        var brand = brands.saveAndFlush(new Brand("Brand " + slug, "brand-" + slug));
        return products.saveAndFlush(new Product(category, brand, name, slug, BigDecimal.valueOf(399000)));
    }

    private static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor adminJwt() {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }
}

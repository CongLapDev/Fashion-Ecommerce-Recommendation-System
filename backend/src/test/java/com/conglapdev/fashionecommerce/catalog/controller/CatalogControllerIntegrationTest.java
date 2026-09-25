package com.conglapdev.fashionecommerce.catalog.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import com.conglapdev.fashionecommerce.catalog.dto.ProductResponse;
import com.conglapdev.fashionecommerce.catalog.service.CatalogAdminService;
import com.conglapdev.fashionecommerce.catalog.service.CatalogQueryService;
import com.conglapdev.fashionecommerce.catalog.service.ProductImageService;
import com.conglapdev.fashionecommerce.shared.api.PageResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestMessagingConfig.class)
class CatalogControllerIntegrationTest {
    @Autowired MockMvc mvc;
    @MockitoBean CatalogQueryService queries;
    @MockitoBean CatalogAdminService admin;
    @MockitoBean ProductImageService images;

    @Test
    void productsArePublic() throws Exception {
        when(queries.listProducts(any(), any())).thenReturn(new PageResponse<>(List.of(), 0, 20, 0, 0, true));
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
        when(admin.createProduct(any())).thenReturn(ProductResponse.stub("ao-polo"));
        mvc.perform(post("/v1/admin/products")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"categoryId":"00000000-0000-0000-0000-000000000001",
                                 "brandId":"00000000-0000-0000-0000-000000000002",
                                 "name":"Ao polo","slug":"ao-polo","basePrice":399000,"status":"ACTIVE"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.slug").value("ao-polo"));
    }
}

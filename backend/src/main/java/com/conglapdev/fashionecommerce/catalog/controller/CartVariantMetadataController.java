package com.conglapdev.fashionecommerce.catalog.controller;

import com.conglapdev.fashionecommerce.catalog.service.CartCatalogReader;
import com.conglapdev.fashionecommerce.catalog.service.CartVariantItem;
import com.conglapdev.fashionecommerce.shared.api.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/products/variants/metadata")
public class CartVariantMetadataController {
    public record Request(@NotNull @Size(max=1000) List<@NotNull UUID> variantIds) {}
    private final CartCatalogReader catalog;
    public CartVariantMetadataController(CartCatalogReader catalog) { this.catalog=catalog; }
    @PostMapping public ApiResponse<List<CartVariantItem>> read(@Valid @RequestBody Request request) {
        return ApiResponse.success(catalog.findPublicVariants(request.variantIds()));
    }
}

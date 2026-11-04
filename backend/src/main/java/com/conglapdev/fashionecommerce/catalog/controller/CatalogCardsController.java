package com.conglapdev.fashionecommerce.catalog.controller;

import com.conglapdev.fashionecommerce.catalog.dto.ProductResponse;
import com.conglapdev.fashionecommerce.catalog.service.CatalogCardReader;
import com.conglapdev.fashionecommerce.shared.api.ApiResponse;
import com.conglapdev.fashionecommerce.shared.read.InventoryAvailabilityReader;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/products/cards")
public class CatalogCardsController {
    public record Request(@NotNull @Size(max = 100) List<@NotNull UUID> productIds) {}
    public record Response(List<ProductResponse> products, Set<UUID> availableProductIds) {}
    private final CatalogCardReader cards;
    private final InventoryAvailabilityReader inventory;
    public CatalogCardsController(CatalogCardReader cards, InventoryAvailabilityReader inventory) { this.cards = cards; this.inventory = inventory; }

    @PostMapping
    public ApiResponse<Response> read(@Valid @RequestBody Request request) {
        var products = cards.findCards(request.productIds());
        return ApiResponse.success(new Response(products, inventory.findAvailableProductIds(products.stream().map(ProductResponse::id).toList())));
    }
}

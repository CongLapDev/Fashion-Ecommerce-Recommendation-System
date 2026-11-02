package com.conglapdev.fashionecommerce.inventory.controller;

import com.conglapdev.fashionecommerce.inventory.dto.InventoryResponse;
import com.conglapdev.fashionecommerce.inventory.domain.StockStatus;
import com.conglapdev.fashionecommerce.inventory.dto.InventoryUpdateRequest;
import com.conglapdev.fashionecommerce.inventory.service.InventoryService;
import com.conglapdev.fashionecommerce.shared.api.ApiResponse;
import com.conglapdev.fashionecommerce.shared.api.PageResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/admin/inventory")
public class AdminInventoryController {
    private final InventoryService inventory;

    public AdminInventoryController(InventoryService inventory) {
        this.inventory = inventory;
    }

    @GetMapping
    public ApiResponse<PageResponse<InventoryResponse>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) UUID productId,
            @RequestParam(required = false) UUID variantId,
            @RequestParam(required = false) Boolean lowStock,
            @RequestParam(required = false) StockStatus stockStatus,
            @RequestParam(defaultValue = "false") boolean activeOnly,
            @RequestParam(required = false) String q) {
        return ApiResponse.success(stockStatus == null && !activeOnly
                ? inventory.list(page, size, productId, variantId, lowStock, q)
                : inventory.list(page, size, productId, variantId, lowStock, q, stockStatus, activeOnly));
    }

    @PutMapping("/{variantId}")
    public ApiResponse<InventoryResponse> update(
            @PathVariable UUID variantId,
            @Valid @RequestBody InventoryUpdateRequest request) {
        return ApiResponse.success(inventory.update(variantId, request));
    }
}

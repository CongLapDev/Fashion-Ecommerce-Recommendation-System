package com.conglapdev.fashionecommerce.cart.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.conglapdev.fashionecommerce.cart.dto.CartMergeRequest;
import com.conglapdev.fashionecommerce.cart.dto.GuestCartItemRequest;
import com.conglapdev.fashionecommerce.cart.entity.Cart;
import com.conglapdev.fashionecommerce.cart.repository.CartRepository;
import com.conglapdev.fashionecommerce.catalog.service.CartCatalogReader;
import com.conglapdev.fashionecommerce.catalog.service.CartVariantItem;
import com.conglapdev.fashionecommerce.inventory.service.InventoryAvailability;
import com.conglapdev.fashionecommerce.inventory.service.InventoryFacade;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {
    @Mock CartRepository carts;
    @Mock CartCatalogReader catalog;
    @Mock InventoryFacade inventory;
    private CartService service;
    private UUID userId;

    @BeforeEach
    void setUp() {
        service = new CartService(carts, catalog, inventory);
        userId = UUID.randomUUID();
    }

    @Test
    void mergeUsesMaximumOfServerAndGuestQuantity() {
        UUID variantId = UUID.randomUUID();
        Cart cart = new Cart(userId);
        cart.addItem(variantId, 7, Instant.now());
        when(carts.findByUserId(userId)).thenReturn(Optional.of(cart));
        availableVariant(variantId, 9);

        var result = service.merge(userId, merge(item(variantId, 3)));

        assertThat(result.cart().items()).singleElement().extracting(i -> i.quantity()).isEqualTo(7);
        assertThat(result.skippedItems()).isEmpty();
    }

    @Test
    void mergeCapsQuantityByBackendCapAndAvailability() {
        UUID cappedAtTen = UUID.randomUUID();
        UUID cappedAtStock = UUID.randomUUID();
        when(carts.findByUserId(userId)).thenReturn(Optional.empty());
        when(carts.save(org.mockito.ArgumentMatchers.any(Cart.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        availableVariant(cappedAtTen, 50);
        availableVariant(cappedAtStock, 4);

        var result = service.merge(userId, merge(item(cappedAtTen, 99), item(cappedAtStock, 8)));

        assertThat(result.cart().items()).extracting(i -> i.quantity()).containsExactlyInAnyOrder(10, 4);
    }

    @Test
    void mergeSkipsMissingInactiveAndOutOfStockVariants() {
        UUID missing = UUID.randomUUID();
        UUID inactive = UUID.randomUUID();
        UUID outOfStock = UUID.randomUUID();
        when(carts.findByUserId(userId)).thenReturn(Optional.empty());
        when(carts.save(org.mockito.ArgumentMatchers.any(Cart.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(catalog.findVariant(missing)).thenReturn(Optional.empty());
        when(catalog.findVariant(inactive)).thenReturn(Optional.of(variant(inactive, false)));
        when(catalog.findVariant(outOfStock)).thenReturn(Optional.of(variant(outOfStock, true)));
        when(inventory.getAvailability(outOfStock)).thenReturn(new InventoryAvailability(outOfStock, 2, 2, 0));

        var result = service.merge(userId, merge(item(missing, 1), item(inactive, 1), item(outOfStock, 1)));

        assertThat(result.cart().items()).isEmpty();
        assertThat(result.skippedItems()).extracting(i -> i.reason())
                .containsExactly("VARIANT_NOT_FOUND", "VARIANT_INACTIVE", "OUT_OF_STOCK");
    }

    private void availableVariant(UUID variantId, int available) {
        when(catalog.findVariant(variantId)).thenReturn(Optional.of(variant(variantId, true)));
        when(inventory.getAvailability(variantId))
                .thenReturn(new InventoryAvailability(variantId, available, 0, available));
    }

    private static CartVariantItem variant(UUID id, boolean active) {
        return new CartVariantItem(id, UUID.randomUUID(), "Shirt", "shirt", "SKU", "M", "Black",
                "image", BigDecimal.valueOf(100_000), active);
    }

    private static GuestCartItemRequest item(UUID variantId, int quantity) {
        return new GuestCartItemRequest(variantId, quantity, Instant.parse("2026-09-29T00:00:00Z"));
    }

    private static CartMergeRequest merge(GuestCartItemRequest... items) {
        return new CartMergeRequest(1, List.of(items));
    }
}

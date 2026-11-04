package com.conglapdev.fashionecommerce.cart.service;

import com.conglapdev.fashionecommerce.cart.dto.CartItemRequest;
import com.conglapdev.fashionecommerce.cart.dto.CartItemResponse;
import com.conglapdev.fashionecommerce.cart.dto.CartMergeRequest;
import com.conglapdev.fashionecommerce.cart.dto.CartMergeResponse;
import com.conglapdev.fashionecommerce.cart.dto.CartQuantityRequest;
import com.conglapdev.fashionecommerce.cart.dto.CartResponse;
import com.conglapdev.fashionecommerce.cart.dto.GuestCartItemRequest;
import com.conglapdev.fashionecommerce.cart.dto.SkippedCartItemResponse;
import com.conglapdev.fashionecommerce.cart.entity.Cart;
import com.conglapdev.fashionecommerce.cart.entity.CartItem;
import com.conglapdev.fashionecommerce.cart.repository.CartRepository;
import com.conglapdev.fashionecommerce.catalog.service.CartCatalogReader;
import com.conglapdev.fashionecommerce.catalog.service.CartVariantItem;
import com.conglapdev.fashionecommerce.inventory.service.InventoryAvailability;
import com.conglapdev.fashionecommerce.inventory.service.InventoryFacade;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CartService implements com.conglapdev.fashionecommerce.shared.read.CartContextReader {
    public static final int MAX_QUANTITY_PER_VARIANT = 10;

    private final CartRepository carts;
    private final CartCatalogReader catalog;
    private final InventoryFacade inventory;

    public CartService(CartRepository carts, CartCatalogReader catalog, InventoryFacade inventory) {
        this.carts = carts;
        this.catalog = catalog;
        this.inventory = inventory;
    }

    @Transactional(readOnly = true)
    public CartResponse get(UUID userId) {
        return carts.findByUserId(userId).map(this::response).orElseGet(CartService::emptyCart);
    }

    @Override
    @Transactional(readOnly = true)
    public List<com.conglapdev.fashionecommerce.shared.read.CartContextReader.Line> findCartVariants(UUID userId) {
        return carts.findByUserId(userId).map(cart -> cart.getItems().stream()
                .sorted(Comparator.comparing(CartItem::getAddedAt).reversed().thenComparing(CartItem::getVariantId))
                .map(item -> new com.conglapdev.fashionecommerce.shared.read.CartContextReader.Line(item.getVariantId(), item.getAddedAt()))
                .toList()).orElseGet(List::of);
    }

    @Transactional
    public CartResponse add(UUID userId, CartItemRequest request) {
        CartVariantItem variant = activeVariant(request.variantId());
        int available = availability(request.variantId()).availableQuantity();
        Cart cart = findOrCreate(userId);
        int current = cart.findByVariantId(request.variantId()).map(CartItem::getQuantity).orElse(0);
        int requested = current + request.quantity();
        validateFinalQuantity(requested, available);
        cart.findByVariantId(request.variantId())
                .ifPresentOrElse(item -> item.setQuantity(requested),
                        () -> cart.addItem(variant.variantId(), request.quantity(), Instant.now()));
        return response(cart);
    }

    @Transactional
    public CartResponse update(UUID userId, UUID itemId, CartQuantityRequest request) {
        Cart cart = cart(userId);
        CartItem item = cart.findByItemId(itemId).orElseThrow(CartService::itemNotFound);
        activeVariant(item.getVariantId());
        validateFinalQuantity(request.quantity(), availability(item.getVariantId()).availableQuantity());
        item.setQuantity(request.quantity());
        return response(cart);
    }

    @Transactional
    public void delete(UUID userId, UUID itemId) {
        if (!cart(userId).removeItem(itemId)) throw itemNotFound();
    }

    @Transactional
    public CartMergeResponse merge(UUID userId, CartMergeRequest request) {
        Cart cart = findOrCreate(userId);
        List<SkippedCartItemResponse> skipped = new ArrayList<>();
        Map<UUID, GuestCartItemRequest> normalized = normalize(request.items());

        for (GuestCartItemRequest guest : normalized.values()) {
            Optional<CartVariantItem> metadata = catalog.findVariant(guest.variantId());
            if (metadata.isEmpty()) {
                skipped.add(skip(guest.variantId(), "VARIANT_NOT_FOUND"));
                continue;
            }
            if (!metadata.get().active()) {
                skipped.add(skip(guest.variantId(), "VARIANT_INACTIVE"));
                continue;
            }
            Optional<InventoryAvailability> stock = findAvailability(guest.variantId());
            if (stock.isEmpty()) {
                skipped.add(skip(guest.variantId(), "VARIANT_NOT_FOUND"));
                continue;
            }
            if (stock.get().availableQuantity() <= 0) {
                skipped.add(skip(guest.variantId(), "OUT_OF_STOCK"));
                continue;
            }
            Optional<CartItem> serverItem = cart.findByVariantId(guest.variantId());
            int serverQuantity = serverItem.map(CartItem::getQuantity).orElse(0);
            int requested = Math.max(serverQuantity, guest.quantity());
            int finalQuantity = Math.min(MAX_QUANTITY_PER_VARIANT,
                    Math.min(stock.get().availableQuantity(), requested));
            serverItem.ifPresentOrElse(item -> item.setQuantity(finalQuantity),
                    () -> cart.addItem(guest.variantId(), finalQuantity, guest.addedAt()));
        }

        return new CartMergeResponse(response(cart), List.copyOf(skipped));
    }

    @Transactional
    public CheckoutCart lockForCheckout(UUID userId) {
        Cart cart = carts.findByUserIdForUpdate(userId).orElseThrow(() ->
                new AppException(HttpStatus.BAD_REQUEST, "CART_EMPTY", "Cart is empty"));
        if (cart.getItems().isEmpty()) {
            throw new AppException(HttpStatus.BAD_REQUEST, "CART_EMPTY", "Cart is empty");
        }
        return new CheckoutCart(cart.getId(), cart.getItems().stream()
                .map(item -> new CheckoutCartItem(
                        item.getVariantId(), item.getQuantity(), item.getAddedAt()))
                .toList());
    }

    @Transactional
    public void clearForCheckout(UUID userId) {
        Cart cart = carts.findByUserIdForUpdate(userId).orElseThrow(() ->
                new AppException(HttpStatus.CONFLICT, "CART_CHANGED", "Cart changed during checkout"));
        cart.clearItems();
    }

    @Transactional
    public void restoreAfterFailedCheckout(UUID userId, List<CheckoutCartItem> originalItems) {
        Cart cart = carts.findByUserIdForUpdate(userId).orElseGet(() -> carts.save(new Cart(userId)));
        for (CheckoutCartItem original : originalItems) {
            cart.findByVariantId(original.variantId()).ifPresentOrElse(
                    current -> current.setQuantity(Math.max(current.getQuantity(), original.quantity())),
                    () -> cart.addItem(original.variantId(), original.quantity(), original.addedAt()));
        }
    }

    private Map<UUID, GuestCartItemRequest> normalize(List<GuestCartItemRequest> items) {
        Map<UUID, GuestCartItemRequest> result = new LinkedHashMap<>();
        for (GuestCartItemRequest item : items) {
            result.merge(item.variantId(), item, (left, right) ->
                    right.quantity() > left.quantity() ? right : left);
        }
        return result;
    }

    private Cart findOrCreate(UUID userId) {
        carts.initializeForMutation(userId);
        return cart(userId);
    }

    private Cart cart(UUID userId) {
        return carts.findForMutation(userId).orElseThrow(CartService::itemNotFound);
    }

    private CartVariantItem activeVariant(UUID variantId) {
        CartVariantItem variant = catalog.findVariant(variantId).orElseThrow(() ->
                new AppException(HttpStatus.NOT_FOUND, "CATALOG_VARIANT_NOT_FOUND", "Product variant not found"));
        if (!variant.active()) {
            throw new AppException(HttpStatus.CONFLICT, "CART_VARIANT_UNAVAILABLE", "Product variant is unavailable");
        }
        return variant;
    }

    private InventoryAvailability availability(UUID variantId) {
        return inventory.getAvailability(variantId);
    }

    private Optional<InventoryAvailability> findAvailability(UUID variantId) {
        try {
            return Optional.of(availability(variantId));
        } catch (AppException exception) {
            if ("INVENTORY_NOT_FOUND".equals(exception.code())) return Optional.empty();
            throw exception;
        }
    }

    private void validateFinalQuantity(int quantity, int available) {
        if (quantity > MAX_QUANTITY_PER_VARIANT) {
            throw new AppException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Quantity cannot exceed " + MAX_QUANTITY_PER_VARIANT);
        }
        if (quantity > available) {
            throw new AppException(HttpStatus.CONFLICT, "INSUFFICIENT_STOCK", "Insufficient available stock");
        }
    }

    private CartResponse response(Cart cart) {
        List<CartItemResponse> items = cart.getItems().stream()
                .map(this::response)
                .sorted(Comparator.comparing(CartItemResponse::productName, Comparator.nullsLast(String::compareToIgnoreCase)))
                .toList();
        BigDecimal subtotal = items.stream().map(CartItemResponse::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CartResponse(items, subtotal);
    }

    private CartItemResponse response(CartItem item) {
        Optional<CartVariantItem> metadata = catalog.findVariant(item.getVariantId());
        Optional<InventoryAvailability> stock = findAvailability(item.getVariantId());
        int availableQuantity = stock.map(InventoryAvailability::availableQuantity).orElse(0);
        if (metadata.isEmpty()) {
            return new CartItemResponse(item.getId(), item.getVariantId(), null, "Sản phẩm không còn tồn tại",
                    null, null, null, null, null, BigDecimal.ZERO, item.getQuantity(), 0,
                    BigDecimal.ZERO, false);
        }
        CartVariantItem variant = metadata.get();
        BigDecimal lineTotal = variant.price().multiply(BigDecimal.valueOf(item.getQuantity()));
        boolean available = variant.active() && availableQuantity >= item.getQuantity();
        return new CartItemResponse(item.getId(), item.getVariantId(), variant.productId(), variant.productName(),
                variant.productSlug(), variant.sku(), variant.size(), variant.color(), variant.imageUrl(), variant.price(),
                item.getQuantity(), availableQuantity, lineTotal, available);
    }

    private static CartResponse emptyCart() {
        return new CartResponse(List.of(), BigDecimal.ZERO);
    }

    private static SkippedCartItemResponse skip(UUID variantId, String reason) {
        return new SkippedCartItemResponse(variantId, reason);
    }

    private static AppException itemNotFound() {
        return new AppException(HttpStatus.NOT_FOUND, "CART_ITEM_NOT_FOUND", "Cart item not found");
    }
}

package com.conglapdev.fashionecommerce.wishlist.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record WishlistItemRequest(@NotNull UUID productId) {
}

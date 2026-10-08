package com.conglapdev.fashionecommerce.cart.service;

import java.time.Instant;
import java.util.UUID;

public record CheckoutCartItem(UUID variantId, int quantity, Instant addedAt) {}

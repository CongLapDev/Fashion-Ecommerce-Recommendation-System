package com.conglapdev.fashionecommerce.cart.service;

import java.util.List;
import java.util.UUID;

public record CheckoutCart(UUID cartId, List<CheckoutCartItem> items) {}

package com.conglapdev.fashionecommerce.order.dto;

import com.conglapdev.fashionecommerce.order.domain.PaymentMethod;
import com.conglapdev.fashionecommerce.order.domain.ShippingMethod;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CheckoutRequest(
        @NotNull UUID addressId,
        @NotNull PaymentMethod paymentMethod,
        @NotNull ShippingMethod shippingMethod,
        @Size(max = 50) String couponCode,
        @Size(max = 1000) String notes) {}

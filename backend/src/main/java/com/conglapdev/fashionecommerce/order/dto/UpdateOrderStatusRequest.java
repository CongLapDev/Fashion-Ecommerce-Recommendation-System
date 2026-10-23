package com.conglapdev.fashionecommerce.order.dto;

import com.conglapdev.fashionecommerce.order.domain.OrderStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateOrderStatusRequest(
        @NotNull OrderStatus status,
        @Size(max = 1000) String note,
        OrderStatus expectedStatus) {
    public UpdateOrderStatusRequest(OrderStatus status, String note) {
        this(status, note, null);
    }
}

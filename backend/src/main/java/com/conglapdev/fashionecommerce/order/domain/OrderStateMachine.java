package com.conglapdev.fashionecommerce.order.domain;

import com.conglapdev.fashionecommerce.shared.exception.AppException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class OrderStateMachine {
    public boolean canCustomerCancel(OrderStatus status) {
        return status == OrderStatus.PENDING || status == OrderStatus.CONFIRMED;
    }

    public void requireCustomerCancellation(OrderStatus status) {
        if (!canCustomerCancel(status)) throw invalidTransition();
    }

    public OrderStatus paymentConfirmation(OrderStatus current) {
        if (current == OrderStatus.PENDING) return OrderStatus.CONFIRMED;
        if (current == OrderStatus.CONFIRMED || current == OrderStatus.CANCELLED) return current;
        throw invalidTransition();
    }

    public static AppException invalidTransition() {
        return new AppException(HttpStatus.BAD_REQUEST, "INVALID_STATUS_TRANSITION",
                "Order status transition is not allowed");
    }
}

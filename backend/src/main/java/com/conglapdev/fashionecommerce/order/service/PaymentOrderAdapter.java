package com.conglapdev.fashionecommerce.order.service;

import com.conglapdev.fashionecommerce.order.repository.OrderRepository;
import com.conglapdev.fashionecommerce.shared.payment.PaymentOrderReader;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class PaymentOrderAdapter implements PaymentOrderReader {
    private final OrderRepository orders;

    public PaymentOrderAdapter(OrderRepository orders) {
        this.orders = orders;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PaymentOrder> findById(UUID orderId) {
        return orders.findById(orderId).map(order -> new PaymentOrder(
                order.getId(),
                order.getOrderNumber(),
                order.getStatus().name(),
                order.getPaymentStatus().name(),
                order.getTotalAmount()));
    }
}

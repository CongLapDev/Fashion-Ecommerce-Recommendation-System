package com.conglapdev.fashionecommerce.order.service;

import com.conglapdev.fashionecommerce.order.domain.PaymentMethod;
import com.conglapdev.fashionecommerce.order.dto.CheckoutRequest;
import com.conglapdev.fashionecommerce.order.dto.CheckoutResponse;
import com.conglapdev.fashionecommerce.payment.service.CreatePaymentCommand;
import com.conglapdev.fashionecommerce.payment.service.PaymentFacade;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class OrderCheckoutService {
    private final OrderCheckoutTransaction checkout;
    private final PaymentFacade payments;
    private final OrderCompensationService compensation;

    public OrderCheckoutService(OrderCheckoutTransaction checkout, PaymentFacade payments,
            OrderCompensationService compensation) {
        this.checkout = checkout;
        this.payments = payments;
        this.compensation = compensation;
    }

    public CheckoutResponse checkout(UUID userId, CheckoutRequest request) {
        PlacedOrder order = checkout.create(userId, request);
        if (order.paymentMethod() == PaymentMethod.COD) return response(order, null);
        try {
            var session = payments.create(new CreatePaymentCommand(order.id(), order.appUser(),
                    order.totalAmount(), order.returnUrl(), order.paymentLines()));
            return response(order, session.paymentUrl());
        } catch (RuntimeException exception) {
            compensation.compensatePaymentFailure(order);
            throw exception;
        }
    }

    private static CheckoutResponse response(PlacedOrder order, String paymentUrl) {
        return new CheckoutResponse(order.id(), order.orderNumber(), order.status(), order.paymentStatus(),
                order.paymentMethod(), order.totalAmount(), paymentUrl);
    }
}

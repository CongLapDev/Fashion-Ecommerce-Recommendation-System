package com.conglapdev.fashionecommerce.shared.payment;

@FunctionalInterface
public interface PaymentCallbackHandler {
    void paymentCompleted(PaymentResult result);

    default void paymentFailed(PaymentFailedResult result) {}
}

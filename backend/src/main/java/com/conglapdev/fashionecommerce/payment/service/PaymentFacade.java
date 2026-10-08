package com.conglapdev.fashionecommerce.payment.service;

public interface PaymentFacade {
    PaymentSession create(CreatePaymentCommand command);
}

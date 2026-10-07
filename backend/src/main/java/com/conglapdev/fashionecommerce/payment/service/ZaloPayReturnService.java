package com.conglapdev.fashionecommerce.payment.service;

import com.conglapdev.fashionecommerce.payment.controller.ZaloPayReturnRequest;
import com.conglapdev.fashionecommerce.payment.entity.PaymentStatus;
import com.conglapdev.fashionecommerce.payment.repository.PaymentTransactionRepository;
import com.conglapdev.fashionecommerce.payment.zalopay.ZaloPayProperties;
import com.conglapdev.fashionecommerce.payment.zalopay.ZaloPaySigner;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.payment.PaymentOrderReader;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class ZaloPayReturnService {
    private static final String USER_CANCELLED_STATUS = "-49";
    private final PaymentTransactionRepository transactions;
    private final ZaloPaySigner signer;
    private final ZaloPayProperties properties;
    private final PaymentService payments;
    private final PaymentOrderReader orders;

    public ZaloPayReturnService(
            PaymentTransactionRepository transactions,
            ZaloPaySigner signer,
            ZaloPayProperties properties,
            PaymentService payments,
            PaymentOrderReader orders) {
        this.transactions = transactions;
        this.signer = signer;
        this.properties = properties;
        this.payments = payments;
        this.orders = orders;
    }

    public ZaloPayReturnResponse verify(ZaloPayReturnRequest request) {
        if (!properties.getAppId().equals(request.appId()) || !signer.verifyRedirect(
                request.appId(), request.appTransId(), request.pmcid(), request.bankCode(),
                request.amount(), request.discountAmount(), request.status(), request.checksum())) {
            throw new AppException(HttpStatus.BAD_REQUEST, "INVALID_CHECKSUM", "Checksum is invalid");
        }

        var payment = transactions.findByAppTransId(request.appTransId()).orElseThrow(() ->
                new AppException(HttpStatus.NOT_FOUND, "TRANSACTION_NOT_FOUND", "Transaction was not found"));
        if (payment.getStatus() == PaymentStatus.PENDING
                && !USER_CANCELLED_STATUS.equals(request.status())) {
            payments.reconcile(request.appTransId());
        }

        var order = orders.findById(payment.getOrderId()).orElseThrow(() ->
                new AppException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order was not found"));
        return new ZaloPayReturnResponse(order.id(), order.orderNumber(), order.orderStatus(),
                order.paymentStatus(), order.totalAmount(), payment.getAppTransId());
    }
}

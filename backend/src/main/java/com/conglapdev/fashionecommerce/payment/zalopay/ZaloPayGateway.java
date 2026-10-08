package com.conglapdev.fashionecommerce.payment.zalopay;

import com.conglapdev.fashionecommerce.payment.service.PaymentLine;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface ZaloPayGateway {
    CreateResult createOrder(CreateRequest request);
    Optional<VerifiedCallback> verifyCallback(String data, String mac);
    QueryResult query(String appTransId);

    record CreateRequest(String appTransId, String appUser, long amount, List<PaymentLine> items, String returnUrl) {}
    record CreateResult(String paymentUrl, Map<String, Object> rawResponse) {}
    record VerifiedCallback(String appTransId, long amount, String zpTransId, Map<String, Object> rawResponse) {}
    record QueryResult(QueryStatus status, long amount, String zpTransId, Map<String, Object> rawResponse) {}
    enum QueryStatus { PENDING, SUCCESS, FAILED }
}

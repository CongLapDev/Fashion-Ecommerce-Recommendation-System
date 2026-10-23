package com.conglapdev.fashionecommerce.shared.read;

import java.util.Optional;
import java.util.UUID;

public interface ReturnCouponReader {
    Optional<ReturnCoupon> findReturnCoupon(UUID orderId, UUID returnId);
    record ReturnCoupon(String couponCode) {}
}

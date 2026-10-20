package com.conglapdev.fashionecommerce.promotion.service;

import com.conglapdev.fashionecommerce.promotion.entity.CouponReturnReceipt;
import com.conglapdev.fashionecommerce.promotion.repository.CouponRepository;
import com.conglapdev.fashionecommerce.promotion.repository.CouponReturnReceiptRepository;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.read.ReturnCouponReader;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CouponReturnService implements PromotionFacade {
    private final CouponRepository coupons;
    private final CouponReturnReceiptRepository receipts;
    private final ReturnCouponReader returns;

    public CouponReturnService(CouponRepository coupons, CouponReturnReceiptRepository receipts, ReturnCouponReader returns) {
        this.coupons = coupons; this.receipts = receipts; this.returns = returns;
    }

    @Override
    @Transactional
    public void revertCouponUsage(UUID orderId, UUID returnId) {
        var source = returns.findReturnCoupon(orderId, returnId).orElseThrow(() ->
                new AppException(HttpStatus.CONFLICT, "RETURN_NOT_FOUND", "Return does not belong to this order"));
        if (source.couponCode() == null) return;
        var coupon = coupons.findByCodeForUpdate(source.couponCode()).orElseThrow(() ->
                new AppException(HttpStatus.CONFLICT, "RETURN_COUPON_REFERENCE_MISSING", "Original coupon is missing"));
        var receipt = receipts.findById(returnId);
        if (receipt.isPresent()) {
            if (!receipt.get().getOrderId().equals(orderId) || !receipt.get().getCouponId().equals(coupon.getId())) {
                throw new AppException(HttpStatus.CONFLICT, "RETURN_RECEIPT_MISMATCH", "Coupon receipt does not match return");
            }
            return;
        }
        if (coupon.getUsedCount() <= 0) {
            throw new AppException(HttpStatus.CONFLICT, "RETURN_COUPON_USAGE_CONFLICT", "Coupon has no usage to restore");
        }
        coupon.decrementUsage();
        receipts.saveAndFlush(new CouponReturnReceipt(returnId, orderId, coupon.getId()));
    }
}

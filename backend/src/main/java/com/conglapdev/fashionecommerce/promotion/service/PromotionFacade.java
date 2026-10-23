package com.conglapdev.fashionecommerce.promotion.service;

import java.util.UUID;

public interface PromotionFacade {
    void revertCouponUsage(UUID orderId, UUID returnId);
}

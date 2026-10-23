package com.conglapdev.fashionecommerce.order.service;

import com.conglapdev.fashionecommerce.order.repository.OrderReturnRepository;
import com.conglapdev.fashionecommerce.shared.read.ReturnCouponReader;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderReturnCouponReader implements ReturnCouponReader {
    private final OrderReturnRepository returns;
    public OrderReturnCouponReader(OrderReturnRepository returns) { this.returns = returns; }

    @Override
    @Transactional(readOnly = true)
    public Optional<ReturnCoupon> findReturnCoupon(UUID orderId, UUID returnId) {
        return returns.findById(returnId).filter(value -> value.getOrder().getId().equals(orderId))
                .map(value -> new ReturnCoupon(value.getOrder().getCouponCode()));
    }
}

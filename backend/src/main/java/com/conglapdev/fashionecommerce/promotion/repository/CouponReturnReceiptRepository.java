package com.conglapdev.fashionecommerce.promotion.repository;

import com.conglapdev.fashionecommerce.promotion.entity.CouponReturnReceipt;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CouponReturnReceiptRepository extends JpaRepository<CouponReturnReceipt, UUID> {}

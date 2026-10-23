package com.conglapdev.fashionecommerce.shared.read;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

public interface AdminUserOrderReader {
    Overview read(UUID userId);
    record RecentOrder(UUID id, String orderNumber, String status, String paymentStatus, BigDecimal totalAmount, Instant orderedAt) {}
    record Overview(long totalOrders, long deliveredOrders, long returnedOrders, BigDecimal deliveredPaidAmount, List<RecentOrder> recentOrders) {}
}

package com.conglapdev.fashionecommerce.shared.read.dashboard;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

public interface DashboardOrderReader {
    Financial financial(ReportWindow window);
    Series series(ReportWindow window);
    List<TopProduct> topProducts(ReportWindow window);
    List<TopCustomer> topCustomers(ReportWindow window);
    Queue codQueue();
    List<RecentOrder> recentOrders();

    record Financial(BigDecimal deliveredRevenue, BigDecimal returnDeduction, long revenueOrders,
            long placedOrders, long cancelledOrders, long approvedReturns, long excludedDeliveryEvidence) {}
    record Day(LocalDate date, BigDecimal deliveredRevenue, BigDecimal returnDeduction, long deliveredOrders) {}
    record Slice(String label, long orders, BigDecimal revenue) {}
    record Category(UUID id, String name, BigDecimal deliveredRevenue, BigDecimal returnDeduction,
            BigDecimal adjustedRevenue, boolean historicalApproximation) {}
    record Series(List<Day> daily, List<Slice> statuses, List<Slice> payments, List<Category> categories) {}
    record TopProduct(UUID id, String name, String imageUrl, long soldQuantity, BigDecimal soldAmount,
            long returnedQuantity, BigDecimal returnAmount) {}
    record TopCustomer(UUID userId, long orders, BigDecimal deliveredRevenue, BigDecimal returnDeduction) {}
    record RecentOrder(UUID id, String orderNumber, UUID userId, String status, String paymentStatus,
            String paymentMethod, BigDecimal totalAmount, Instant orderedAt) {}
    record Queue(long count, List<RecentOrder> oldest) {}
}

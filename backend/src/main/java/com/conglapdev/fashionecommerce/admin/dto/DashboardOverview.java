package com.conglapdev.fashionecommerce.admin.dto;

import com.conglapdev.fashionecommerce.shared.read.dashboard.ReportWindow;
import java.math.BigDecimal;
import java.util.Map;

public record DashboardOverview(ReportWindow window, String timezone, Kpis current, Kpis previous,
        Map<String,BigDecimal> growthPercent, long excludedDeliveryEvidence) {
    public record Kpis(BigDecimal deliveredRevenue, BigDecimal returnDeduction, BigDecimal adjustedRevenue,
            long placedOrders, long deliveredOrders, long approvedReturns, BigDecimal aov, BigDecimal cancellationRate) {}
}

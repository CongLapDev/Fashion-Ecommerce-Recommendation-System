package com.conglapdev.fashionecommerce.admin.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record DashboardTopCustomer(UUID id, String name, String email, long orders, BigDecimal deliveredRevenue, BigDecimal returnDeduction) {}

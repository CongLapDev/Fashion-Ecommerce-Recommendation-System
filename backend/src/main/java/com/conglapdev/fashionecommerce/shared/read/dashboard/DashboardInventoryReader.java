package com.conglapdev.fashionecommerce.shared.read.dashboard;

public interface DashboardInventoryReader {
    Stock read();
    record Stock(long lowStockSkus, long outOfStockSkus) {}
}

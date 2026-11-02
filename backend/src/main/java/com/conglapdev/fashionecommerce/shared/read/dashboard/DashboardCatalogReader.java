package com.conglapdev.fashionecommerce.shared.read.dashboard;

public interface DashboardCatalogReader {
    Counts read();
    record Counts(long totalProducts, long active, long draft, long inactive) {}
}

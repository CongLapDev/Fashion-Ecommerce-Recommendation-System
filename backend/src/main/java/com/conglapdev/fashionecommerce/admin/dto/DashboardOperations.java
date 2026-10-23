package com.conglapdev.fashionecommerce.admin.dto;

import com.conglapdev.fashionecommerce.shared.read.dashboard.*;
import java.time.Instant;

public record DashboardOperations(Instant updatedAt, DashboardOrderReader.Queue codPending, long pendingReviews,
        DashboardInventoryReader.Stock stock, DashboardCatalogReader.Counts catalog) {}

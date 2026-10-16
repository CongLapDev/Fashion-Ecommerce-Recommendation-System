package com.conglapdev.fashionecommerce.shared.read;

import java.util.List;

public interface OrderPurchaseBackfillReader {
    List<OrderPurchaseReader.PurchaseOrderSnapshot> findEligiblePurchaseHistory();
}

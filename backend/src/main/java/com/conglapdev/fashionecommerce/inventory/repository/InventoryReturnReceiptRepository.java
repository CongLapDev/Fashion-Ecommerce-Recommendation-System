package com.conglapdev.fashionecommerce.inventory.repository;

import com.conglapdev.fashionecommerce.inventory.entity.InventoryReturnReceipt;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryReturnReceiptRepository extends JpaRepository<InventoryReturnReceipt, UUID> {}

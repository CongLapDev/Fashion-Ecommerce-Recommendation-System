package com.conglapdev.fashionecommerce.inventory.service;

import com.conglapdev.fashionecommerce.inventory.entity.Inventory;
import com.conglapdev.fashionecommerce.inventory.entity.InventoryReturnReceipt;
import com.conglapdev.fashionecommerce.inventory.repository.InventoryRepository;
import com.conglapdev.fashionecommerce.inventory.repository.InventoryReturnReceiptRepository;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.TreeMap;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryReturnService {
    private final InventoryRepository inventories;
    private final InventoryReturnReceiptRepository receipts;
    private final JdbcTemplate jdbc;
    private final String lockTimeoutSql;

    public InventoryReturnService(InventoryRepository inventories, InventoryReturnReceiptRepository receipts,
            JdbcTemplate jdbc, @Value("${app.inventory.lock-timeout-sql:SET LOCAL lock_timeout = '3s'}") String lockTimeoutSql) {
        this.inventories = inventories; this.receipts = receipts; this.jdbc = jdbc; this.lockTimeoutSql = lockTimeoutSql;
    }

    @Transactional
    public void restockReturn(UUID returnId, List<ReturnItemCommand> items) {
        var quantities = normalize(returnId, items);
        String fingerprint = fingerprint(quantities.toString());
        jdbc.execute(lockTimeoutSql);
        var locked = new ArrayList<Inventory>();
        for (UUID variantId : quantities.keySet()) {
            locked.add(inventories.findByVariantIdForUpdate(variantId).orElseThrow(() ->
                    new AppException(HttpStatus.CONFLICT, "RETURN_STOCK_REFERENCE_MISSING", "Returned variant inventory is missing")));
        }
        var receipt = receipts.findById(returnId);
        if (receipt.isPresent()) {
            if (!receipt.get().getItemsFingerprint().equals(fingerprint)) {
                throw new AppException(HttpStatus.CONFLICT, "RETURN_RECEIPT_MISMATCH", "Return items differ from the existing receipt");
            }
            return;
        }
        for (Inventory stock : locked) stock.restockReturn(quantities.get(stock.getVariantId()));
        receipts.saveAndFlush(new InventoryReturnReceipt(returnId, fingerprint));
    }

    private TreeMap<UUID, Integer> normalize(UUID returnId, List<ReturnItemCommand> items) {
        if (returnId == null || items == null || items.isEmpty()) throw invalid();
        var quantities = new TreeMap<UUID, Integer>();
        for (var item : items) {
            if (item == null || item.variantId() == null || item.quantity() <= 0) throw invalid();
            try { quantities.merge(item.variantId(), item.quantity(), Math::addExact); }
            catch (ArithmeticException overflow) { throw invalid(); }
        }
        return quantities;
    }

    private static String fingerprint(String items) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(items.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }

    private static AppException invalid() {
        return new AppException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Invalid return stock items");
    }
}

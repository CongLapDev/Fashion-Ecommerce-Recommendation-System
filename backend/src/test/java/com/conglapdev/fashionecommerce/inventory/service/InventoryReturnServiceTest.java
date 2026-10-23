package com.conglapdev.fashionecommerce.inventory.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.conglapdev.fashionecommerce.inventory.entity.Inventory;
import com.conglapdev.fashionecommerce.inventory.entity.InventoryReturnReceipt;
import com.conglapdev.fashionecommerce.inventory.repository.*;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class InventoryReturnServiceTest {
    final InventoryRepository inventories = mock(InventoryRepository.class);
    final InventoryReturnReceiptRepository receipts = mock(InventoryReturnReceiptRepository.class);
    final InventoryReturnService service = new InventoryReturnService(inventories, receipts, mock(JdbcTemplate.class), "SET LOCK_TIMEOUT 3000");
    final UUID returnId = UUID.randomUUID();

    @Test void groupsDuplicateVariantsAndLocksInSameOrderAsExistingInventoryMutations() {
        UUID first = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID second = UUID.fromString("00000000-0000-0000-0000-000000000002");
        var one = new Inventory(first, 10, 3, 5);
        var two = new Inventory(second, 20, 4, 5);
        when(inventories.findByVariantIdForUpdate(first)).thenReturn(Optional.of(one));
        when(inventories.findByVariantIdForUpdate(second)).thenReturn(Optional.of(two));
        when(receipts.findById(returnId)).thenReturn(Optional.empty());
        service.restockReturn(returnId, List.of(new ReturnItemCommand(second, 1), new ReturnItemCommand(first, 2), new ReturnItemCommand(second, 2)));
        var sequence = inOrder(inventories);
        sequence.verify(inventories).findByVariantIdForUpdate(first);
        sequence.verify(inventories).findByVariantIdForUpdate(second);
        assertThat(one.getQuantity()).isEqualTo(12);
        assertThat(two.getQuantity()).isEqualTo(23);
        assertThat(one.getReservedQuantity()).isEqualTo(3);
        assertThat(two.getReservedQuantity()).isEqualTo(4);
        verify(receipts).saveAndFlush(any(InventoryReturnReceipt.class));
    }

    @Test void invalidEmptyNegativeOrOverflowItemsNeverLockStock() {
        UUID variant = UUID.randomUUID();
        for (List<ReturnItemCommand> invalid : List.of(List.<ReturnItemCommand>of(),
                List.of(new ReturnItemCommand(variant, 0)), List.of(new ReturnItemCommand(variant, -1)),
                List.of(new ReturnItemCommand(null, 1)),
                List.of(new ReturnItemCommand(variant, Integer.MAX_VALUE), new ReturnItemCommand(variant, 1)))) {
            assertThatThrownBy(() -> service.restockReturn(returnId, invalid)).isInstanceOf(AppException.class);
        }
        verifyNoInteractions(inventories, receipts);
    }
}

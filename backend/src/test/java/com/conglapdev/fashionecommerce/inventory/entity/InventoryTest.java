package com.conglapdev.fashionecommerce.inventory.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.Test;

class InventoryTest {

    @Test
    void availableQuantityIsQuantityMinusReservedQuantity() {
        var inventory = new Inventory(UUID.randomUUID(), 10, 3, 5);

        assertThat(inventory.getAvailableQuantity()).isEqualTo(7);
    }

    @Test
    void invariantRejectsReservedQuantityAboveQuantity() {
        assertThatThrownBy(() -> new Inventory(UUID.randomUUID(), 2, 3, 5))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void releaseAndConsumeCannotMakeReservedQuantityNegative() {
        var inventory = new Inventory(UUID.randomUUID(), 10, 2, 5);

        assertThatThrownBy(() -> inventory.release(3))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> inventory.consumeReserved(3))
                .isInstanceOf(IllegalStateException.class);
        assertThat(inventory.getReservedQuantity()).isEqualTo(2);
        assertThat(inventory.getQuantity()).isEqualTo(10);
    }
}

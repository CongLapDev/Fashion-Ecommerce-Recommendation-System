package com.conglapdev.fashionecommerce.user.entity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class UserEventTypeTest {

    @Test
    void matchesTheFiveV7LiteralsExactly() {
        assertThat(UserEventType.values())
                .extracting(Enum::name)
                .containsExactly(
                        "VIEW_PRODUCT",
                        "ADD_TO_CART",
                        "ADD_TO_WISHLIST",
                        "PURCHASE",
                        "REVIEW");
    }
}

package com.conglapdev.fashionecommerce.payment.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PaymentTransactionTest {
    private static final Instant NOW = Instant.parse("2026-10-02T10:00:00Z");

    @Test
    void successIsIdempotentAndCannotBeDowngraded() {
        var payment = payment();

        assertThat(payment.succeed("zp-1", Map.of("return_code", 1), NOW.plusSeconds(1))).isTrue();
        assertThat(payment.succeed("zp-1", Map.of("return_code", 1), NOW.plusSeconds(2))).isFalse();
        assertThat(payment.fail(Map.of("return_code", 3), NOW.plusSeconds(3))).isFalse();
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
    }

    @Test
    void verifiedSuccessCanRecoverAPreviouslyFailedQueryResult() {
        var payment = payment();

        assertThat(payment.fail(Map.of("return_code", 3), NOW.plusSeconds(1))).isTrue();
        assertThat(payment.succeed("zp-2", Map.of("callback", true), NOW.plusSeconds(2))).isTrue();
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCESS);
    }

    private static PaymentTransaction payment() {
        return new PaymentTransaction(
                UUID.randomUUID(),
                "261002_12345678901234567890123456789012",
                new BigDecimal("10000.00"),
                NOW);
    }
}

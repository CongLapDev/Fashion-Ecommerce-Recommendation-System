package com.conglapdev.fashionecommerce.order.service;

import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OrderExpirationJob {
    private final OrderExpirationService expiration;
    private final Clock clock;
    private final boolean enabled;
    private final Duration pendingAge;

    public OrderExpirationJob(OrderExpirationService expiration, Clock clock,
            @Value("${app.order.expiration-enabled:true}") boolean enabled,
            @Value("${app.order.expiration-age:PT15M}") Duration pendingAge) {
        this.expiration = expiration;
        this.clock = clock;
        this.enabled = enabled;
        this.pendingAge = pendingAge;
    }

    @Scheduled(cron = "${app.order.expiration-cron:0 * * * * *}")
    public void expirePendingOrders() {
        if (!enabled) return;
        var now = clock.instant();
        expiration.expirePendingBefore(now.minus(pendingAge), now);
    }
}

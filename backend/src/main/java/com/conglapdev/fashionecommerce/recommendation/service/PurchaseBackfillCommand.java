package com.conglapdev.fashionecommerce.recommendation.service;

import com.conglapdev.fashionecommerce.shared.read.OrderPurchaseBackfillReader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.recommendation.purchase-backfill-enabled", havingValue = "true")
public class PurchaseBackfillCommand implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(PurchaseBackfillCommand.class);
    private final OrderPurchaseBackfillReader purchases;
    private final SystemBehaviorEventService behavior;

    public PurchaseBackfillCommand(OrderPurchaseBackfillReader purchases, SystemBehaviorEventService behavior) {
        this.purchases = purchases;
        this.behavior = behavior;
    }

    @Override
    public void run(ApplicationArguments args) {
        int inserted = purchases.findEligiblePurchaseHistory().stream()
                .mapToInt(order -> behavior.recordPurchase(order, true)).sum();
        log.info("Historical PURCHASE backfill completed inserted={}", inserted);
    }
}

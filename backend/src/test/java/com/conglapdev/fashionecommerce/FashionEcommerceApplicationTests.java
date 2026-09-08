package com.conglapdev.fashionecommerce;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Application context load test.
 * Verifies the Spring context starts correctly using the "test" profile
 * which configures an H2 in-memory database (no external DB required).
 * TestMessagingConfig mocks RabbitMQ, Redis, and SMTP connections.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(TestMessagingConfig.class)
class FashionEcommerceApplicationTests {

    @Test
    void contextLoads() {
        // Verifies Spring Application Context starts without errors
    }

}

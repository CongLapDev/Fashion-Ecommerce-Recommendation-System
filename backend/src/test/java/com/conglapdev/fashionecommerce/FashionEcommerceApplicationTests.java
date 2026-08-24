package com.conglapdev.fashionecommerce;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Application context load test.
 * Verifies the Spring context starts correctly using the "test" profile
 * which configures an H2 in-memory database (no external DB required).
 */
@SpringBootTest
@ActiveProfiles("test")
class FashionEcommerceApplicationTests {

    @Test
    void contextLoads() {
        // Verifies Spring Application Context starts without errors
    }

}

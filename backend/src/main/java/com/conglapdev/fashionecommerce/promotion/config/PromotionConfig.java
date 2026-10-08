package com.conglapdev.fashionecommerce.promotion.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PromotionConfig {
    @Bean Clock applicationClock() { return Clock.systemUTC(); }
}

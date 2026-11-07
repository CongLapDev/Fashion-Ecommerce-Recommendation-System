package com.conglapdev.fashionecommerce.recommendation.service;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.env.MockEnvironment;

class FreshnessConfigurationTest {
    @Test void defaultsEnableFreshnessAndAllowExplicitDisableInBothProfiles() throws Exception {
        for (String resource : new String[] {"application.yml", "application-prod.yml"}) {
            MockEnvironment environment = new MockEnvironment();
            for (var source : new YamlPropertySourceLoader().load(resource, new ClassPathResource(resource))) {
                environment.getPropertySources().addLast(source);
            }
            assertThat(environment.getProperty("app.recommendation.freshness.enabled", Boolean.class)).isTrue();
            assertThat(environment.getProperty("app.recommendation.freshness.cooldown-seconds", Integer.class)).isEqualTo(60);
            assertThat(environment.getProperty("app.recommendation.freshness.new-user-cooldown-seconds", Integer.class)).isEqualTo(10);
            assertThat(environment.getProperty("app.recommendation.freshness.view-threshold", Integer.class)).isEqualTo(3);
            environment.setProperty("RECOMMENDATION_FRESHNESS_ENABLED", "false");
            assertThat(environment.getProperty("app.recommendation.freshness.enabled", Boolean.class)).isFalse();
            if (resource.equals("application.yml")) {
                assertThat(environment.getProperty("app.recommendation.scheduler.enabled", Boolean.class)).isFalse();
            }
        }
    }
}

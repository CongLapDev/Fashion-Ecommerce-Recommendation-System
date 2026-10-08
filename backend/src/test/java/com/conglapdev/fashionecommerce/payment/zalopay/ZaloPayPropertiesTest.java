package com.conglapdev.fashionecommerce.payment.zalopay;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class ZaloPayPropertiesTest {
    @Test
    void outboundCallsHaveFiniteTimeoutsByDefault() {
        var properties = new ZaloPayProperties();

        assertThat(properties.getConnectTimeout()).isEqualTo(Duration.ofSeconds(3));
        assertThat(properties.getReadTimeout()).isEqualTo(Duration.ofSeconds(10));
    }

    @Test
    void callbackConfigurationNeedsOnlyEnabledAppIdAndCallbackKey() {
        var properties = new ZaloPayProperties();
        properties.setEnabled(true);
        properties.setAppId("test-app");
        properties.setKey2("test-callback-key");

        assertThat(properties.isCallbackConfigured()).isTrue();
        assertThat(properties.isCreateConfigured()).isFalse();
        assertThat(properties.isQueryConfigured()).isFalse();
    }

    @Test
    void queryConfigurationDoesNotDependOnBrowserUrlsOrCallbackKey() {
        var properties = new ZaloPayProperties();
        properties.setEnabled(true);
        properties.setAppId("test-app");
        properties.setKey1("test-query-key");

        assertThat(properties.isQueryConfigured()).isTrue();
        assertThat(properties.isCallbackConfigured()).isFalse();
        assertThat(properties.isCreateConfigured()).isFalse();
    }
}

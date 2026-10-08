package com.conglapdev.fashionecommerce.payment.zalopay;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.zalopay")
public class ZaloPayProperties {
    private boolean enabled;
    private String appId = "";
    private String key1 = "";
    private String key2 = "";
    private String createUrl = "https://sb-openapi.zalopay.vn/v2/create";
    private String queryUrl = "https://sb-openapi.zalopay.vn/v2/query";
    private String callbackUrl = "";
    private String redirectUrl = "";
    private Duration connectTimeout = Duration.ofSeconds(3);
    private Duration readTimeout = Duration.ofSeconds(10);
    private boolean reconciliationEnabled;
    private Duration pendingAge = Duration.ofMinutes(5);
    private Duration reconcileDelay = Duration.ofMinutes(5);

    public boolean isCreateConfigured() {
        return isQueryConfigured() && !callbackUrl.isBlank() && !redirectUrl.isBlank();
    }

    public boolean isQueryConfigured() {
        return enabled && !appId.isBlank() && !key1.isBlank();
    }

    public boolean isCallbackConfigured() {
        return enabled && !appId.isBlank() && !key2.isBlank();
    }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getAppId() { return appId; }
    public void setAppId(String appId) { this.appId = appId; }
    public String getKey1() { return key1; }
    public void setKey1(String key1) { this.key1 = key1; }
    public String getKey2() { return key2; }
    public void setKey2(String key2) { this.key2 = key2; }
    public String getCreateUrl() { return createUrl; }
    public void setCreateUrl(String createUrl) { this.createUrl = createUrl; }
    public String getQueryUrl() { return queryUrl; }
    public void setQueryUrl(String queryUrl) { this.queryUrl = queryUrl; }
    public String getCallbackUrl() { return callbackUrl; }
    public void setCallbackUrl(String callbackUrl) { this.callbackUrl = callbackUrl; }
    public String getRedirectUrl() { return redirectUrl; }
    public void setRedirectUrl(String redirectUrl) { this.redirectUrl = redirectUrl; }
    public Duration getConnectTimeout() { return connectTimeout; }
    public void setConnectTimeout(Duration connectTimeout) { this.connectTimeout = connectTimeout; }
    public Duration getReadTimeout() { return readTimeout; }
    public void setReadTimeout(Duration readTimeout) { this.readTimeout = readTimeout; }
    public boolean isReconciliationEnabled() { return reconciliationEnabled; }
    public void setReconciliationEnabled(boolean reconciliationEnabled) {
        this.reconciliationEnabled = reconciliationEnabled;
    }
    public Duration getPendingAge() { return pendingAge; }
    public void setPendingAge(Duration pendingAge) { this.pendingAge = pendingAge; }
    public Duration getReconcileDelay() { return reconcileDelay; }
    public void setReconcileDelay(Duration reconcileDelay) { this.reconcileDelay = reconcileDelay; }

    @Override
    public String toString() {
        return "ZaloPayProperties[enabled=" + enabled + ", appId=***, key1=***, key2=***]";
    }
}

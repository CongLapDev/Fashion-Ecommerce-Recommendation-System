package com.conglapdev.fashionecommerce.payment.zalopay;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ZaloPaySignerTest {

    @Test
    void createOrderMacUsesTheDocumentedFieldOrder() {
        var signer = new ZaloPaySigner(
                "unit-test-create-key",
                "unit-test-callback-key");

        String mac = signer.createOrderMac(
                "2553",
                "220817_1660717311101",
                "ZaloPayDemo",
                10_000,
                1_660_717_311_101L,
                "{}",
                "[]");

        assertThat(mac).isEqualTo(
                "f08e141e7ea7a5d08e344c2174b5cccb3acd15106c1a3c1ac079a9638a2f200a");
    }

    @Test
    void callbackVerificationRejectsChangedDataAndMalformedMac() {
        var signer = new ZaloPaySigner("create-key", "callback-key");
        String data = "{\"app_trans_id\":\"261002_example\"}";
        String mac = signer.callbackMac(data);

        assertThat(signer.verifyCallback(data, mac)).isTrue();
        assertThat(signer.verifyCallback(data + " ", mac)).isFalse();
        assertThat(signer.verifyCallback(data, "not-hex")).isFalse();
    }

    @Test
    void redirectVerificationUsesCallbackKeyAndDocumentedFieldOrder() {
        var signer = new ZaloPaySigner("create-key", "callback-key");
        String checksum = signer.callbackMac(
                "2554|261005_example|0||611100|0|-49");

        assertThat(signer.verifyRedirect(
                "2554", "261005_example", "0", "", "611100", "0", "-49", checksum)).isTrue();
        assertThat(signer.verifyRedirect(
                "2554", "261005_other", "0", "", "611100", "0", "-49", checksum)).isFalse();
        assertThat(signer.verifyRedirect(
                "2554", "261005_example", "0", "", "611100", "0", "-49", "not-hex")).isFalse();
    }
}

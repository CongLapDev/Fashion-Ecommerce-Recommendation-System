package com.conglapdev.fashionecommerce.payment.zalopay;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public final class ZaloPaySigner {
    private static final String HMAC_SHA_256 = "HmacSHA256";

    private final byte[] createKey;
    private final byte[] callbackKey;

    public ZaloPaySigner(String createKey, String callbackKey) {
        this.createKey = bytes(createKey);
        this.callbackKey = bytes(callbackKey);
    }

    public String createOrderMac(
            String appId,
            String appTransId,
            String appUser,
            long amount,
            long appTime,
            String embedData,
            String items) {
        return sign(createKey, String.join("|", appId, appTransId, appUser,
                Long.toString(amount), Long.toString(appTime), embedData, items));
    }

    public String queryMac(String appId, String appTransId) {
        return sign(createKey, String.join("|", appId, appTransId,
                new String(createKey, StandardCharsets.UTF_8)));
    }

    public String callbackMac(String data) {
        return sign(callbackKey, data);
    }

    public boolean verifyCallback(String data, String suppliedMac) {
        if (data == null || suppliedMac == null) return false;
        try {
            byte[] supplied = HexFormat.of().parseHex(suppliedMac);
            byte[] expected = HexFormat.of().parseHex(callbackMac(data));
            return MessageDigest.isEqual(expected, supplied);
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private static String sign(byte[] key, String data) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA_256);
            mac.init(new SecretKeySpec(key, HMAC_SHA_256));
            return HexFormat.of().formatHex(mac.doFinal(bytes(data)));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("HMAC-SHA256 is unavailable", exception);
        }
    }

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}

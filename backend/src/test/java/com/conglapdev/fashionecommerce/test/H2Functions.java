package com.conglapdev.fashionecommerce.test;

import java.text.Normalizer;

public class H2Functions {
    public static String unaccent(String text) {
        if (text == null) return null;
        String nfd = Normalizer.normalize(text, Normalizer.Form.NFD);
        return nfd.replaceAll("\\p{M}", "").replace('đ', 'd').replace('Đ', 'd');
    }
}

package com.conglapdev.fashionecommerce.auth.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SecureTokenServiceTest {

    private final SecureTokenService tokenService = new SecureTokenService();

    @Test
    void generatesUrlSafe256BitTokensAndStoresOnlySha256Hash() {
        String first = tokenService.generate();
        String second = tokenService.generate();

        assertThat(first).hasSize(43).matches("[A-Za-z0-9_-]+");
        assertThat(second).isNotEqualTo(first);
        assertThat(tokenService.hash(first)).hasSize(64).doesNotContain(first);
        assertThat(tokenService.hash(first)).isEqualTo(tokenService.hash(first));
    }
}

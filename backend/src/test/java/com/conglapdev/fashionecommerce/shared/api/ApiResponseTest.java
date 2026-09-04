package com.conglapdev.fashionecommerce.shared.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ApiResponseTest {

    @Test
    void successFactoryWrapsDataAndMessage() {
        ApiResponse<String> response = ApiResponse.success("ok", "Operation successful");

        assertThat(response.success()).isTrue();
        assertThat(response.data()).isEqualTo("ok");
        assertThat(response.message()).isEqualTo("Operation successful");
    }
}

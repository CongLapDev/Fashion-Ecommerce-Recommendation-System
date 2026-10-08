package com.conglapdev.fashionecommerce.shared.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class GlobalExceptionHandlerTest {

    @Test
    void mapsMultipartTransportLimitToProductImageTooLarge() {
        var request = new MockHttpServletRequest();
        request.setRequestURI("/api/v1/admin/products/id/images");
        var handler = new GlobalExceptionHandler();

        var response = handler.handleMaxUploadSizeExceeded(
                new MaxUploadSizeExceededException(10 * 1024 * 1024), request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().error().code()).isEqualTo("PRODUCT_IMAGE_TOO_LARGE");
        assertThat(response.getBody().error().message()).isEqualTo("Product image exceeds the 8 MB limit");
    }

    @Test
    void unexpectedExceptionDoesNotLeakTechnicalDetails() throws Exception {
        var mvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mvc.perform(get("/sensitive-error"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.error.message").value("Internal server error"))
                .andExpect(content().string(not(containsString("SELECT * FROM users"))))
                .andExpect(content().string(not(containsString("jdbc:postgresql://db/internal"))));
    }

    @RestController
    static class ThrowingController {
        @GetMapping("/sensitive-error")
        void fail() {
            throw new RuntimeException("SELECT * FROM users via jdbc:postgresql://db/internal");
        }
    }
}

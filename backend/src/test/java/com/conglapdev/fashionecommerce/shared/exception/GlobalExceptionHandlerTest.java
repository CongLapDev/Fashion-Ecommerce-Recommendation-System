package com.conglapdev.fashionecommerce.shared.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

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
}

package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import com.conglapdev.fashionecommerce.shared.exception.GlobalExceptionHandler;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.*;

class ChatDisconnectTest {
    @Test void windowsDisconnectDoesNotWriteJsonIntoSse() {
        var request = new MockHttpServletRequest("POST", "/api/v1/chat/stream");
        var response = new MockHttpServletResponse();
        response.setContentType("text/event-stream");
        assertThat(new GlobalExceptionHandler().handleIo(new IOException(
                "An established connection was aborted by the software in your host machine"), request, response)).isNull();
        assertThat(response.getContentAsByteArray()).isEmpty();
    }
    @Test void genuineIoFailureRemainsAnErrorWithoutLeakingDetails() {
        var result = new GlobalExceptionHandler().handleIo(new IOException("private filesystem detail"),
                new MockHttpServletRequest("GET", "/api/v1/products"), new MockHttpServletResponse());
        assertThat(result.getStatusCode().value()).isEqualTo(500);
        assertThat(result.getBody().toString()).doesNotContain("private filesystem detail");
    }
}

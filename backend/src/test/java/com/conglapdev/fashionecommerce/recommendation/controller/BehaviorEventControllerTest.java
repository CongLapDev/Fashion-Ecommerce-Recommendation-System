package com.conglapdev.fashionecommerce.recommendation.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.conglapdev.fashionecommerce.recommendation.dto.EventRequest;
import com.conglapdev.fashionecommerce.recommendation.service.BehaviorEventService;
import com.conglapdev.fashionecommerce.recommendation.service.ClientIpResolver;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class BehaviorEventControllerTest {
    @Test
    void malformedSessionHeaderUsesCanonicalCode() {
        BehaviorEventController controller = new BehaviorEventController(
                mock(BehaviorEventService.class), mock(ClientIpResolver.class));
        assertThatThrownBy(() -> controller.record(null, "not-a-uuid",
                new EventRequest("VIEW_PRODUCT", UUID.randomUUID(), Map.of()), mock(HttpServletRequest.class)))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.code()).isEqualTo("INVALID_SESSION_ID"));
    }
}

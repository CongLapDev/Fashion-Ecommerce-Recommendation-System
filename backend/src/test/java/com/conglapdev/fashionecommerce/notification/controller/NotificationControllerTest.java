package com.conglapdev.fashionecommerce.notification.controller;

import com.conglapdev.fashionecommerce.notification.dto.NotificationResponse;
import com.conglapdev.fashionecommerce.notification.entity.Notification;
import com.conglapdev.fashionecommerce.notification.service.NotificationService;
import com.conglapdev.fashionecommerce.shared.api.PageResponse;
import com.conglapdev.fashionecommerce.shared.config.SecurityConfig;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NotificationController.class)
@ActiveProfiles("test")
@Import(SecurityConfig.class)
class NotificationControllerTest {
    @org.springframework.test.context.bean.override.mockito.MockitoBean
    com.conglapdev.fashionecommerce.shared.read.UserReadPort users;

    private static final UUID TEST_USER_ID = UUID.randomUUID();

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NotificationService notificationService;

    @Test
    void getNotifications_returnsPage() throws Exception {
        var response = new NotificationResponse(
                UUID.randomUUID(), Notification.Type.SYSTEM,
                "Test", "Content", false, null, null, Instant.now(), null);
        var pageResponse = new PageResponse<>(
                List.of(response), 0, 10, 1, 1, true);
        when(notificationService.getNotifications(eq(TEST_USER_ID), anyInt(), anyInt()))
                .thenReturn(pageResponse);

        mockMvc.perform(get("/v1/notifications")
                        .with(jwt().jwt(token -> token.subject(TEST_USER_ID.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.content").isArray())
                .andExpect(jsonPath("$.data.totalElements").value(1));

        verify(notificationService).getNotifications(TEST_USER_ID, 0, 10);
    }

    @Test
    void getUnreadCount_returnsCount() throws Exception {
        when(notificationService.getUnreadCount(TEST_USER_ID)).thenReturn(5L);

        mockMvc.perform(get("/v1/notifications/unread-count")
                        .with(jwt().jwt(token -> token.subject(TEST_USER_ID.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.count").value(5));

        verify(notificationService).getUnreadCount(TEST_USER_ID);
    }

    @Test
    void markAsRead_returnsSuccess() throws Exception {
        UUID notificationId = UUID.randomUUID();

        mockMvc.perform(put("/v1/notifications/" + notificationId + "/read")
                        .with(jwt().jwt(token -> token.subject(TEST_USER_ID.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(notificationService).markAsRead(TEST_USER_ID, notificationId);
    }

    @Test
    void markAllAsRead_returnsSuccess() throws Exception {
        mockMvc.perform(put("/v1/notifications/read-all")
                        .with(jwt().jwt(token -> token.subject(TEST_USER_ID.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        verify(notificationService).markAllAsRead(TEST_USER_ID);
    }
}

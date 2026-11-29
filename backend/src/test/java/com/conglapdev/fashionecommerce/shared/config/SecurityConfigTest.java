package com.conglapdev.fashionecommerce.shared.config;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.conglapdev.fashionecommerce.TestMessagingConfig;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.MediaType;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestMessagingConfig.class)
class SecurityConfigTest {

    @Test
    void guestCanReachChatValidationWithoutAuthentication() throws Exception {
        mockMvc.perform(post("/v1/chat/stream").header("X-Chat-Token", java.util.UUID.randomUUID())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"sessionId\":\"" + java.util.UUID.randomUUID() + "\",\"turnId\":\"" + java.util.UUID.randomUUID() + "\",\"message\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Autowired
    private MockMvc mockMvc;

    @Test
    void publicAuthPathIsNotBlockedByAuthentication() throws Exception {
        mockMvc.perform(get("/v1/auth/login").with(csrf()))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void nonPublicPathRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/v1/private").with(csrf()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void zaloPayCallbackIsPublicButStillRequiresAValidMac() throws Exception {
        mockMvc.perform(post("/v1/payments/zalopay/callback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"data\":\"{}\",\"mac\":\"invalid\",\"type\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.return_code").value(-1))
                .andExpect(jsonPath("$.return_message").value("invalid mac"));
    }

    @Test
    void zaloPayCallbackRejectsMalformedPayload() throws Exception {
        mockMvc.perform(post("/v1/payments/zalopay/callback")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"data\":\"\",\"mac\":\"\"}"))
                .andExpect(status().isBadRequest());
    }
}

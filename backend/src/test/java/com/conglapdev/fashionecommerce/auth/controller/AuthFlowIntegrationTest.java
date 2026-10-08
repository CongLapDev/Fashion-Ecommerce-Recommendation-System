package com.conglapdev.fashionecommerce.auth.controller;

import com.conglapdev.fashionecommerce.TestMessagingConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import com.conglapdev.fashionecommerce.shared.messaging.EmailVerificationRequestedMessage;
import com.conglapdev.fashionecommerce.shared.messaging.PasswordResetRequestedMessage;
import com.conglapdev.fashionecommerce.auth.service.GoogleIdentityVerifier;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import org.springframework.http.HttpStatus;
import com.conglapdev.fashionecommerce.user.entity.User;
import com.fasterxml.jackson.databind.*;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestMessagingConfig.class)
class AuthFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired private RabbitTemplate rabbitTemplate;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private GoogleIdentityVerifier googleIdentityVerifier;
    @Autowired private com.conglapdev.fashionecommerce.user.repository.UserRepository userRepository;

    @Test
    void completePasswordAccountLifecycleRotatesAndRevokesTokens() throws Exception {
        mockMvc.perform(post("/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "lan.nguyen@example.com",
                                  "username": "lannguyen",
                                  "password": "Secret123",
                                  "fullName": "Lan Nguyen"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.verificationRequired").value(true));

        mockMvc.perform(post("/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"lan.nguyen@example.com","password":"Secret123"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("EMAIL_NOT_VERIFIED"));

        EmailVerificationRequestedMessage first = lastMessage(EmailVerificationRequestedMessage.class);
        reset(rabbitTemplate);
        mockMvc.perform(post("/v1/auth/resend-verification").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"lan.nguyen@example.com\"}"))
                .andExpect(status().isOk());
        EmailVerificationRequestedMessage second = lastMessage(EmailVerificationRequestedMessage.class);
        assertNotEquals(first.token(), second.token());

        postToken("/v1/auth/verify-email", first.token()).andExpect(status().isBadRequest());
        postToken("/v1/auth/verify-email", second.token()).andExpect(status().isOk());
        postToken("/v1/auth/verify-email", second.token()).andExpect(status().isBadRequest());

        JsonNode login = login("Secret123", 200);
        String refresh1 = login.at("/data/refreshToken").asText();
        String refreshBody = objectMapper.writeValueAsString(java.util.Map.of("refreshToken", refresh1));
        JsonNode refreshed = body(mockMvc.perform(post("/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON).content(refreshBody))
                .andExpect(status().isOk()).andReturn());
        String refresh2 = refreshed.at("/data/refreshToken").asText();
        assertNotEquals(refresh1, refresh2);
        mockMvc.perform(post("/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON).content(refreshBody)).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/v1/auth/logout").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(java.util.Map.of("refreshToken", refresh2)))).andExpect(status().isOk());
        mockMvc.perform(post("/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(java.util.Map.of("refreshToken", refresh2)))).andExpect(status().isUnauthorized());

        reset(rabbitTemplate);
        mockMvc.perform(post("/v1/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"lan.nguyen@example.com\"}")).andExpect(status().isOk());
        PasswordResetRequestedMessage passwordReset = lastMessage(PasswordResetRequestedMessage.class);
        mockMvc.perform(post("/v1/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(java.util.Map.of("token", passwordReset.token(), "newPassword", "NewSecret123"))))
                .andExpect(status().isOk());
        login("Secret123", 401);
        login("NewSecret123", 200);

        when(googleIdentityVerifier.verify("valid-google-id-token")).thenReturn(
                new GoogleIdentityVerifier.GoogleIdentity("google-subject", "google.user@example.com", "Google User", null));
        mockMvc.perform(post("/v1/auth/google").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"credential\":\"valid-google-id-token\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty());
        when(googleIdentityVerifier.verify("invalid-google-id-token")).thenThrow(
                new AppException(HttpStatus.UNAUTHORIZED, "INVALID_GOOGLE_TOKEN", "Google credential is invalid"));
        mockMvc.perform(post("/v1/auth/google").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"credential\":\"invalid-google-id-token\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("INVALID_GOOGLE_TOKEN"));
    }

    @Test
    void googleLoginStoresPictureWithoutOverwritingCustomAvatar() throws Exception {
        String credential = "google-avatar-id-token";
        String googleAvatar = "https://lh3.googleusercontent.com/avatar-one";
        String changedGoogleAvatar = "https://lh3.googleusercontent.com/avatar-two";
        String customAvatar = "https://res.cloudinary.com/hcl-shop/custom-avatar.jpg";

        when(googleIdentityVerifier.verify(credential)).thenReturn(
                new GoogleIdentityVerifier.GoogleIdentity(
                        "google-avatar-subject", "avatar.user@example.com", "Avatar User", googleAvatar));

        JsonNode firstLogin = body(mockMvc.perform(post("/v1/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of("credential", credential))))
                .andExpect(status().isOk())
                .andReturn());
        String firstAccessToken = firstLogin.at("/data/accessToken").asText();

        mockMvc.perform(get("/v1/users/me").header("Authorization", "Bearer " + firstAccessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.avatarUrl").value(googleAvatar));

        User u = userRepository.findByEmailIgnoreCase("avatar.user@example.com").orElseThrow();
        u.setAvatar(customAvatar, "hcl-fashion/avatars/custom");
        userRepository.save(u);

        mockMvc.perform(put("/v1/users/me")
                        .header("Authorization", "Bearer " + firstAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of(
                                "fullName", "Avatar User",
                                "avatarUrl", "https://ignored.example.com/ignored.jpg"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.avatarUrl").value(customAvatar));

        when(googleIdentityVerifier.verify(credential)).thenReturn(
                new GoogleIdentityVerifier.GoogleIdentity(
                        "google-avatar-subject", "avatar.user@example.com", "Avatar User", changedGoogleAvatar));

        JsonNode secondLogin = body(mockMvc.perform(post("/v1/auth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(java.util.Map.of("credential", credential))))
                .andExpect(status().isOk())
                .andReturn());
        String secondAccessToken = secondLogin.at("/data/accessToken").asText();

        mockMvc.perform(get("/v1/users/me").header("Authorization", "Bearer " + secondAccessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.avatarUrl").value(customAvatar));
    }

    private org.springframework.test.web.servlet.ResultActions postToken(String path, String token) throws Exception {
        return mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(java.util.Map.of("token", token))));
    }

    private JsonNode login(String password, int status) throws Exception {
        var result = mockMvc.perform(post("/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(java.util.Map.of("email", "lan.nguyen@example.com", "password", password))))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().is(status)).andReturn();
        return body(result);
    }

    private JsonNode body(org.springframework.test.web.servlet.MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private <T> T lastMessage(Class<T> type) {
        ArgumentCaptor<Object> messages = ArgumentCaptor.forClass(Object.class);
        verify(rabbitTemplate, atLeastOnce()).convertAndSend(eq("fashionshop.events"), anyString(), messages.capture());
        return messages.getAllValues().stream().filter(type::isInstance).map(type::cast).reduce((a,b)->b).orElseThrow();
    }
}

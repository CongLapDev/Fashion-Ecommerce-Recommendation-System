package com.conglapdev.fashionecommerce.shared.config;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.conglapdev.fashionecommerce.TestMessagingConfig;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestMessagingConfig.class)
class SecurityConfigTest {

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
}

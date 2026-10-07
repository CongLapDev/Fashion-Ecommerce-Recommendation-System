package com.conglapdev.fashionecommerce.auth.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.conglapdev.fashionecommerce.user.dto.ChangePasswordRequest;
import java.util.List;
import org.junit.jupiter.api.Test;

class SensitiveRequestToStringTest {

    @Test
    void sensitiveRequestStringsNeverExposeCredentials() {
        var secrets = List.of(
                "login-password",
                "register-password",
                "reset-token",
                "new-password",
                "current-password",
                "changed-password",
                "google-credential",
                "refresh-token",
                "verification-token");
        List<Record> requests = List.of(
                new LoginRequest("admin@example.com", secrets.get(0)),
                new RegisterRequest("customer@example.com", "customer", secrets.get(1), "Customer"),
                new ResetPasswordRequest(secrets.get(2), secrets.get(3)),
                new ChangePasswordRequest(secrets.get(4), secrets.get(5)),
                new GoogleLoginRequest(secrets.get(6)),
                new TokenRequest(secrets.get(7)),
                new VerifyTokenRequest(secrets.get(8)));

        requests.forEach(request -> {
            assertThat(request.toString()).contains("***");
            secrets.forEach(secret -> assertThat(request.toString()).doesNotContain(secret));
        });
    }
}

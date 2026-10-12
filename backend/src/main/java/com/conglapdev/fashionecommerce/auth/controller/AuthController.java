package com.conglapdev.fashionecommerce.auth.controller;

import com.conglapdev.fashionecommerce.auth.dto.*;
import com.conglapdev.fashionecommerce.auth.service.AuthEventMergeService;
import com.conglapdev.fashionecommerce.auth.service.AuthService;
import com.conglapdev.fashionecommerce.shared.api.ApiResponse;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/v1/auth")
public class AuthController {
    private final AuthService auth;
    private final AuthEventMergeService eventMerge;

    public AuthController(AuthService auth, AuthEventMergeService eventMerge) {
        this.auth = auth;
        this.eventMerge = eventMerge;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<RegisterResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.success(auth.register(request), "Registration successful. Check your email to verify the account.");
    }

    @PostMapping("/login")
    public ApiResponse<TokenResponse> login(@Valid @RequestBody LoginRequest request,
            @RequestHeader(value = "X-Session-Id", required = false) String sessionHeader,
            HttpServletRequest http) {
        UUID sessionId = parseSession(sessionHeader);
        TokenResponse tokens = auth.login(request, http.getHeader("User-Agent"), http.getRemoteAddr());
        eventMerge.mergeBestEffort(tokens, sessionId);
        return ApiResponse.success(tokens, "Login successful");
    }

    @PostMapping("/verify-email")
    public ApiResponse<Void> verify(@Valid @RequestBody VerifyTokenRequest request) {
        auth.verifyEmail(request.token());
        return ApiResponse.success(null, "Email verified");
    }

    @PostMapping("/resend-verification")
    public ApiResponse<Void> resend(@Valid @RequestBody EmailRequest request) {
        auth.resendVerification(request.email());
        return ApiResponse.success(null, "If the account is eligible, a verification email has been sent");
    }

    @PostMapping("/refresh")
    public ApiResponse<TokenResponse> refresh(@Valid @RequestBody TokenRequest request, HttpServletRequest http) {
        return ApiResponse.success(auth.refresh(request.refreshToken(), http.getHeader("User-Agent")));
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(@Valid @RequestBody TokenRequest request) {
        auth.logout(request.refreshToken());
        return ApiResponse.success(null, "Logged out");
    }

    @PostMapping("/forgot-password")
    public ApiResponse<Void> forgot(@Valid @RequestBody EmailRequest request) {
        auth.forgotPassword(request.email());
        return ApiResponse.success(null, "If the account exists, a reset email has been sent");
    }

    @PostMapping("/reset-password")
    public ApiResponse<Void> reset(@Valid @RequestBody ResetPasswordRequest request) {
        auth.resetPassword(request.token(), request.newPassword());
        return ApiResponse.success(null, "Password reset successful");
    }

    @PostMapping("/google")
    public ApiResponse<TokenResponse> google(@Valid @RequestBody GoogleLoginRequest request,
            @RequestHeader(value = "X-Session-Id", required = false) String sessionHeader,
            HttpServletRequest http) {
        UUID sessionId = parseSession(sessionHeader);
        TokenResponse tokens = auth.googleLogin(request.credential(), http.getHeader("User-Agent"));
        eventMerge.mergeBestEffort(tokens, sessionId);
        return ApiResponse.success(tokens);
    }

    private UUID parseSession(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException exception) {
            throw new AppException(HttpStatus.BAD_REQUEST, "INVALID_SESSION_ID", "X-Session-Id must be a UUID");
        }
    }
}

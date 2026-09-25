package com.conglapdev.fashionecommerce.auth.controller;

import com.conglapdev.fashionecommerce.auth.dto.*;
import com.conglapdev.fashionecommerce.auth.service.AuthService;
import com.conglapdev.fashionecommerce.shared.api.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/v1/auth")
public class AuthController {
    private final AuthService auth;
    public AuthController(AuthService auth) { this.auth=auth; }

    @PostMapping("/register") @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<RegisterResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.success(auth.register(request), "Registration successful. Check your email to verify the account.");
    }

    @PostMapping("/login")
    public ApiResponse<TokenResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return ApiResponse.success(auth.login(request,http.getHeader("User-Agent"),http.getRemoteAddr()), "Login successful");
    }

    @PostMapping("/verify-email") public ApiResponse<Void> verify(@Valid @RequestBody VerifyTokenRequest r){auth.verifyEmail(r.token());return ApiResponse.success(null,"Email verified");}
    @PostMapping("/resend-verification") public ApiResponse<Void> resend(@Valid @RequestBody EmailRequest r){auth.resendVerification(r.email());return ApiResponse.success(null,"If the account is eligible, a verification email has been sent");}
    @PostMapping("/refresh") public ApiResponse<TokenResponse> refresh(@Valid @RequestBody TokenRequest r,HttpServletRequest http){return ApiResponse.success(auth.refresh(r.refreshToken(),http.getHeader("User-Agent")));}
    @PostMapping("/logout") public ApiResponse<Void> logout(@Valid @RequestBody TokenRequest r){auth.logout(r.refreshToken());return ApiResponse.success(null,"Logged out");}
    @PostMapping("/forgot-password") public ApiResponse<Void> forgot(@Valid @RequestBody EmailRequest r){auth.forgotPassword(r.email());return ApiResponse.success(null,"If the account exists, a reset email has been sent");}
    @PostMapping("/reset-password") public ApiResponse<Void> reset(@Valid @RequestBody ResetPasswordRequest r){auth.resetPassword(r.token(),r.newPassword());return ApiResponse.success(null,"Password reset successful");}
    @PostMapping("/google") public ApiResponse<TokenResponse> google(@Valid @RequestBody GoogleLoginRequest r,HttpServletRequest http){return ApiResponse.success(auth.googleLogin(r.credential(),http.getHeader("User-Agent")));}
}

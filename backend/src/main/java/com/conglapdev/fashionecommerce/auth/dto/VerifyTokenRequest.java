package com.conglapdev.fashionecommerce.auth.dto;
import jakarta.validation.constraints.NotBlank;
public record VerifyTokenRequest(@NotBlank String token){}

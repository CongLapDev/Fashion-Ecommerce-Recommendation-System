package com.conglapdev.fashionecommerce.auth.dto;
import jakarta.validation.constraints.*;
public record EmailRequest(@NotBlank @Email String email){}

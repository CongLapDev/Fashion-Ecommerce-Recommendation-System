package com.conglapdev.fashionecommerce.user.dto;
import jakarta.validation.constraints.*;
public record UpdateProfileRequest(@NotBlank @Size(max=150) String fullName,@Size(max=20) String phone,@Size(max=2000) String avatarUrl){}

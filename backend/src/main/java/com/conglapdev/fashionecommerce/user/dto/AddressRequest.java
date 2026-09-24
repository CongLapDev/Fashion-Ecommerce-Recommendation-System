package com.conglapdev.fashionecommerce.user.dto;
import jakarta.validation.constraints.*;
public record AddressRequest(@NotBlank @Size(max=150) String fullName,@NotBlank @Size(max=20) String phone,@NotBlank @Size(max=100) String province,@NotBlank @Size(max=100) String district,@Size(max=100) String ward,@NotBlank @Size(max=255) String street,boolean defaultAddress){}

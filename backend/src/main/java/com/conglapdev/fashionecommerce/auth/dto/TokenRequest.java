package com.conglapdev.fashionecommerce.auth.dto;
import jakarta.validation.constraints.NotBlank;
public record TokenRequest(@NotBlank String refreshToken){
 @Override public String toString(){return "TokenRequest[refreshToken=***]";}
}

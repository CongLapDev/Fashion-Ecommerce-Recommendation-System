package com.conglapdev.fashionecommerce.auth.dto;
import jakarta.validation.constraints.NotBlank;
public record GoogleLoginRequest(@NotBlank String credential){
 @Override public String toString(){return "GoogleLoginRequest[credential=***]";}
}

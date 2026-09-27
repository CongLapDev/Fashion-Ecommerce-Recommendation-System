package com.conglapdev.fashionecommerce.auth.dto;
import jakarta.validation.constraints.NotBlank;
public record VerifyTokenRequest(@NotBlank String token){
 @Override public String toString(){return "VerifyTokenRequest[token=***]";}
}

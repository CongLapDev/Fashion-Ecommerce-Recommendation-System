package com.conglapdev.fashionecommerce.auth.dto;
import jakarta.validation.constraints.*;
public record ResetPasswordRequest(@NotBlank String token,@NotBlank @Size(min=8,max=72) String newPassword){
 @Override public String toString(){return "ResetPasswordRequest[token=***, newPassword=***]";}
}

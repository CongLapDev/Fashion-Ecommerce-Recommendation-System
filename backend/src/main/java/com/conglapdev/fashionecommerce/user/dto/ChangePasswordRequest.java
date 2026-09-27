package com.conglapdev.fashionecommerce.user.dto;
import jakarta.validation.constraints.*;
public record ChangePasswordRequest(@NotBlank String currentPassword,@NotBlank @Size(min=8,max=72) String newPassword){
 @Override public String toString(){return "ChangePasswordRequest[currentPassword=***, newPassword=***]";}
}

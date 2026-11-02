package com.conglapdev.fashionecommerce.user.dto;

import jakarta.validation.constraints.*;

public record ChangeUserStatusRequest(@NotNull Action status, @NotBlank @Size(max = 1000) String reason,
        @NotNull @Min(0) Long expectedSecurityVersion) {
    public enum Action { BANNED, RESTORE }
}

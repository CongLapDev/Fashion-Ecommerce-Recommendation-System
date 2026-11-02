package com.conglapdev.fashionecommerce.recommendation.dto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
public record TelemetryBatch(@NotEmpty @Size(max=40) List<@NotNull @Valid Event> events) {
    public enum EventType { IMPRESSION, CLICK }
    public record Event(@NotNull UUID renderId,@NotNull UUID productId,@NotBlank @Size(max=4096) String token,
            @NotNull EventType eventType,boolean implicit) {
        @Override public String toString(){return "TelemetryEvent[renderId="+renderId+",type="+eventType+",token=REDACTED]";}
    }
}

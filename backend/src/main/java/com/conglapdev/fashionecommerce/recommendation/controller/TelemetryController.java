package com.conglapdev.fashionecommerce.recommendation.controller;
import com.conglapdev.fashionecommerce.recommendation.dto.TelemetryBatch;
import com.conglapdev.fashionecommerce.recommendation.service.TelemetryIngestionService;
import com.conglapdev.fashionecommerce.shared.api.ApiResponse;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import jakarta.validation.Valid;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/v1/recommendations/telemetry")
public class TelemetryController {
    private final TelemetryIngestionService telemetry;
    public TelemetryController(TelemetryIngestionService telemetry){this.telemetry=telemetry;}
    @PostMapping public ApiResponse<Map<String,Integer>> ingest(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody TelemetryBatch batch){
        List<String> roles=jwt.getClaimAsStringList("roles");
        if(roles==null||!roles.contains("ROLE_CUSTOMER")||roles.contains("ROLE_ADMIN"))throw new AppException(HttpStatus.FORBIDDEN,"TELEMETRY_CUSTOMER_ONLY","Customer-only telemetry");
        return ApiResponse.success(Map.of("accepted",telemetry.ingest(UUID.fromString(jwt.getSubject()),batch)));
    }
}

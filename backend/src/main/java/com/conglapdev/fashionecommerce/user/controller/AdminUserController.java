package com.conglapdev.fashionecommerce.user.controller;

import com.conglapdev.fashionecommerce.shared.api.*;
import com.conglapdev.fashionecommerce.user.dto.*;
import com.conglapdev.fashionecommerce.user.service.AdminUserService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/admin/users")
public class AdminUserController {
    private final AdminUserService users;
    public AdminUserController(AdminUserService users) { this.users = users; }
    @GetMapping public ApiResponse<PageResponse<AdminUserSummary>> list(@RequestParam(required=false) String search,
            @RequestParam(required=false) String role, @RequestParam(required=false) String status,
            @RequestParam(required=false) Boolean verified, @RequestParam(required=false) LocalDate from,
            @RequestParam(required=false) LocalDate to, @RequestParam(defaultValue="0") int page,
            @RequestParam(defaultValue="20") int size) {
        return ApiResponse.success(users.list(search, role, status, verified, from, to, page, size));
    }
    @GetMapping("/{id}") public ApiResponse<AdminUserDetail> detail(@PathVariable UUID id) { return ApiResponse.success(users.detail(id)); }
    @PatchMapping("/{id}/status") public ApiResponse<AdminUserSummary> status(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @Valid @RequestBody ChangeUserStatusRequest command) {
        return ApiResponse.success(users.changeStatus(UUID.fromString(jwt.getSubject()), id, command));
    }
}

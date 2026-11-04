package com.conglapdev.fashionecommerce.user.controller;

import com.conglapdev.fashionecommerce.shared.api.ApiResponse;
import com.conglapdev.fashionecommerce.user.service.RecentlyViewedService;
import com.conglapdev.fashionecommerce.user.service.UserBehaviorReader;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/users/me/recently-viewed")
public class RecentlyViewedController {
    private final RecentlyViewedService history;
    public RecentlyViewedController(RecentlyViewedService history) { this.history=history; }
    @GetMapping public ApiResponse<List<UserBehaviorReader.ViewedProduct>> read(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue="20") int limit) {
        return ApiResponse.success(history.read(UUID.fromString(jwt.getSubject()), limit));
    }
}

package com.conglapdev.fashionecommerce.recommendation.service;

import jakarta.servlet.http.HttpServletRequest;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ClientIpResolver implements com.conglapdev.fashionecommerce.shared.read.ClientIpReader {
    private final Set<String> trustedProxies;

    public ClientIpResolver(@Value("${app.security.trusted-proxies:}") List<String> trustedProxies) {
        this.trustedProxies = new HashSet<>(trustedProxies.stream().filter(v -> !v.isBlank()).toList());
    }

    public String resolve(HttpServletRequest request) {
        String direct = request.getRemoteAddr();
        if (!trustedProxies.contains(direct)) return direct;
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded == null || forwarded.isBlank()) return direct;
        return forwarded.split(",", 2)[0].trim();
    }
}

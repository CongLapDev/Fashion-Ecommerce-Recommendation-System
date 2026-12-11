package com.conglapdev.fashionecommerce.shared.read;

import jakarta.servlet.http.HttpServletRequest;

public interface ClientIpReader {
    String resolve(HttpServletRequest request);
}

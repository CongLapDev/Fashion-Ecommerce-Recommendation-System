package com.conglapdev.fashionecommerce.admin.dto;

import java.time.*;

public record DashboardQuery(String range, LocalDate from, LocalDate to, Instant asOf) {}

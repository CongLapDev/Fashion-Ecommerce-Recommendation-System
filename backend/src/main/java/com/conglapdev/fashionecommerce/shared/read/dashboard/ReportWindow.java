package com.conglapdev.fashionecommerce.shared.read.dashboard;

import java.time.*;

public record ReportWindow(LocalDate from, LocalDate to, Instant fromInclusive, Instant toExclusive, Instant asOf) {
    public static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    public ReportWindow previous() {
        long days = java.time.temporal.ChronoUnit.DAYS.between(from, to) + 1;
        LocalDate start = from.minusDays(days), end = from.minusDays(1);
        return new ReportWindow(start, end, start.atStartOfDay(ZONE).toInstant(), fromInclusive, asOf);
    }
}

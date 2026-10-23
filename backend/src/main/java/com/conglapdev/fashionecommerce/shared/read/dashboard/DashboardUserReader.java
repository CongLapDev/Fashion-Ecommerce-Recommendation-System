package com.conglapdev.fashionecommerce.shared.read.dashboard;

import java.time.*;
import java.util.*;

public interface DashboardUserReader {
    Overview read(ReportWindow window);
    record NewUser(UUID id, String fullName, String email, String avatarUrl, boolean verified, Instant createdAt) {}
    record Registrations(LocalDate date, long count) {}
    record Overview(long totalUsers, long newUsers, List<NewUser> newestToday, List<Registrations> registrations) {}
}

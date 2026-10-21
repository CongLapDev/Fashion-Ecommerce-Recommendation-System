package com.conglapdev.fashionecommerce.user.service;

import com.conglapdev.fashionecommerce.shared.read.dashboard.*;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class DashboardUserAdapter implements DashboardUserReader {
    private final JdbcTemplate jdbc;
    private final Clock clock;
    public DashboardUserAdapter(JdbcTemplate jdbc, Clock clock) { this.jdbc = jdbc; this.clock = clock; }
    public Overview read(ReportWindow w) {
        Timestamp start = Timestamp.from(w.fromInclusive()), end = Timestamp.from(w.toExclusive()), asOf = Timestamp.from(w.asOf());
        long total = Objects.requireNonNull(jdbc.queryForObject("SELECT count(*) FROM users",Long.class));
        long added = Objects.requireNonNull(jdbc.queryForObject("SELECT count(*) FROM users WHERE created_at>=? AND created_at<? AND created_at<=?",Long.class,start,end,asOf));
        var registrations = jdbc.query("SELECT (created_at AT TIME ZONE 'Asia/Ho_Chi_Minh')::date report_date,count(*) n FROM users WHERE created_at>=? AND created_at<? AND created_at<=? GROUP BY report_date ORDER BY report_date",
                (rs,row) -> new Registrations(rs.getDate("report_date").toLocalDate(),rs.getLong("n")),start,end,asOf);
        var now = clock.instant(); var today = now.atZone(ReportWindow.ZONE).toLocalDate();
        var newest = jdbc.query("SELECT id,full_name,email,avatar_url,email_verified_at,created_at FROM users WHERE created_at>=? AND created_at<? AND created_at<=? ORDER BY created_at DESC,id DESC LIMIT 5",
                (rs,row) -> new NewUser(rs.getObject("id",UUID.class),rs.getString("full_name"),rs.getString("email"),rs.getString("avatar_url"),rs.getTimestamp("email_verified_at")!=null,rs.getTimestamp("created_at").toInstant()),
                Timestamp.from(today.atStartOfDay(ReportWindow.ZONE).toInstant()),Timestamp.from(today.plusDays(1).atStartOfDay(ReportWindow.ZONE).toInstant()),Timestamp.from(now));
        return new Overview(total,added,newest,registrations);
    }
}

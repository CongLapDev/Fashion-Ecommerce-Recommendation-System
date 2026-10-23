package com.conglapdev.fashionecommerce.admin.service;

import com.conglapdev.fashionecommerce.admin.dto.*;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.read.UserReadPort;
import com.conglapdev.fashionecommerce.shared.read.dashboard.*;
import java.math.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@Transactional(readOnly=true, isolation=Isolation.REPEATABLE_READ)
public class DashboardService {
    private final DashboardOrderReader orders;
    private final DashboardUserReader users;
    private final DashboardInventoryReader inventory;
    private final DashboardReviewReader reviews;
    private final DashboardCatalogReader catalog;
    private final UserReadPort userNames;
    private final Clock clock;
    public DashboardService(DashboardOrderReader orders, DashboardUserReader users, DashboardInventoryReader inventory,
            DashboardReviewReader reviews, DashboardCatalogReader catalog, UserReadPort userNames, Clock clock) {
        this.orders=orders;this.users=users;this.inventory=inventory;this.reviews=reviews;this.catalog=catalog;this.userNames=userNames;this.clock=clock;
    }
    public ReportWindow window(DashboardQuery query) {
        Instant now=clock.instant(), asOf=query.asOf()==null?now:query.asOf();
        if (asOf.isAfter(now.plusSeconds(5)) || asOf.isBefore(Instant.EPOCH)) throw invalid();
        LocalDate today=asOf.atZone(ReportWindow.ZONE).toLocalDate(), from, to;
        String range=query.range()==null?"30days":query.range();
        switch(range) {
            case "today" -> { from=today;to=today; }
            case "7days" -> { from=today.minusDays(6);to=today; }
            case "30days" -> { from=today.minusDays(29);to=today; }
            case "custom" -> { from=query.from();to=query.to(); }
            default -> throw invalid();
        }
        if (from==null || to==null || from.getYear()<1 || to.isAfter(today) || from.isAfter(to) || ChronoUnit.DAYS.between(from,to)>=366) throw invalid();
        return new ReportWindow(from,to,from.atStartOfDay(ReportWindow.ZONE).toInstant(),to.plusDays(1).atStartOfDay(ReportWindow.ZONE).toInstant(),asOf);
    }
    public DashboardOverview overview(DashboardQuery query) { return overview(window(query)); }
    private DashboardOverview overview(ReportWindow w) {
        var current=orders.financial(w);var previous=orders.financial(w.previous());
        var a=kpis(current);var b=kpis(previous); Map<String,BigDecimal> growth=new LinkedHashMap<>();
        growth.put("deliveredRevenue",growth(a.deliveredRevenue(),b.deliveredRevenue()));
        growth.put("returnDeduction",growth(a.returnDeduction(),b.returnDeduction()));
        growth.put("adjustedRevenue",growth(a.adjustedRevenue(),b.adjustedRevenue()));
        growth.put("placedOrders",growth(BigDecimal.valueOf(a.placedOrders()),BigDecimal.valueOf(b.placedOrders())));
        growth.put("deliveredOrders",growth(BigDecimal.valueOf(a.deliveredOrders()),BigDecimal.valueOf(b.deliveredOrders())));
        growth.put("aov",growth(a.aov(),b.aov()));growth.put("cancellationRate",growth(a.cancellationRate(),b.cancellationRate()));
        return new DashboardOverview(w,ReportWindow.ZONE.getId(),a,b,growth,current.excludedDeliveryEvidence());
    }
    private static DashboardOverview.Kpis kpis(DashboardOrderReader.Financial f) {
        return new DashboardOverview.Kpis(f.deliveredRevenue(),f.returnDeduction(),f.deliveredRevenue().subtract(f.returnDeduction()),
                f.placedOrders(),f.revenueOrders(),f.approvedReturns(),divide(f.deliveredRevenue(),f.revenueOrders()),
                divide(BigDecimal.valueOf(f.cancelledOrders()).multiply(BigDecimal.valueOf(100)),f.placedOrders()));
    }
    private static BigDecimal divide(BigDecimal numerator,long denominator) { return denominator==0?null:numerator.divide(BigDecimal.valueOf(denominator),2,RoundingMode.HALF_UP); }
    private static BigDecimal growth(BigDecimal a,BigDecimal b) { return a==null||b==null||b.signum()<=0?null:a.subtract(b).multiply(BigDecimal.valueOf(100)).divide(b,2,RoundingMode.HALF_UP); }
    public DashboardOperations operations() { return new DashboardOperations(clock.instant(),orders.codQueue(),reviews.pendingCount(),inventory.read(),catalog.read()); }
    public List<DashboardOrderReader.RecentOrder> recentOrders() { return orders.recentOrders(); }
    public DashboardOrderReader.Series series(DashboardQuery query) {
        ReportWindow w=window(query);var result=orders.series(w);var byDate=new HashMap<LocalDate,DashboardOrderReader.Day>();
        result.daily().forEach(day->byDate.put(day.date(),day));var days=new ArrayList<DashboardOrderReader.Day>();
        for(LocalDate day=w.from();!day.isAfter(w.to());day=day.plusDays(1)) days.add(byDate.getOrDefault(day,new DashboardOrderReader.Day(day,BigDecimal.ZERO,BigDecimal.ZERO,0)));
        return new DashboardOrderReader.Series(days,result.statuses(),result.payments(),result.categories());
    }
    public List<DashboardOrderReader.TopProduct> topProducts(DashboardQuery query) { return orders.topProducts(window(query)); }
    public List<DashboardTopCustomer> topCustomers(DashboardQuery query) {
        var rows=orders.topCustomers(window(query));var names=userNames.findByIds(rows.stream().map(DashboardOrderReader.TopCustomer::userId).toList());
        return rows.stream().map(row->{var user=names.get(row.userId());return new DashboardTopCustomer(row.userId(),user==null?"Tài khoản không còn tồn tại":user.fullName(),user==null?null:user.email(),row.orders(),row.deliveredRevenue(),row.returnDeduction());}).toList();
    }
    public DashboardUserReader.Overview customers(DashboardQuery query) { return users.read(window(query)); }
    public byte[] export(DashboardQuery query) {
        var w=window(query);var fixed=new DashboardQuery("custom",w.from(),w.to(),w.asOf());
        return DashboardCsv.write(overview(w),series(fixed),topProducts(fixed),topCustomers(fixed),customers(fixed));
    }
    private static AppException invalid() { return new AppException(HttpStatus.BAD_REQUEST,"DASHBOARD_INVALID_RANGE","Choose a valid reporting range, at most 366 days"); }
}

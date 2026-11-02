package com.conglapdev.fashionecommerce.admin.controller;

import com.conglapdev.fashionecommerce.admin.dto.*;
import com.conglapdev.fashionecommerce.admin.service.DashboardService;
import com.conglapdev.fashionecommerce.shared.api.ApiResponse;
import com.conglapdev.fashionecommerce.shared.read.dashboard.*;
import java.util.List;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/admin/dashboard")
public class AdminDashboardController {
    private final DashboardService dashboard;
    public AdminDashboardController(DashboardService dashboard){this.dashboard=dashboard;}
    @GetMapping("/operations") public ApiResponse<DashboardOperations> operations(){return ApiResponse.success(dashboard.operations());}
    @GetMapping("/overview") public ApiResponse<DashboardOverview> overview(@ModelAttribute DashboardQuery query){return ApiResponse.success(dashboard.overview(query));}
    @GetMapping("/series") public ApiResponse<DashboardOrderReader.Series> series(@ModelAttribute DashboardQuery query){return ApiResponse.success(dashboard.series(query));}
    @GetMapping("/top-products") public ApiResponse<List<DashboardOrderReader.TopProduct>> products(@ModelAttribute DashboardQuery query){return ApiResponse.success(dashboard.topProducts(query));}
    @GetMapping("/top-customers") public ApiResponse<List<DashboardTopCustomer>> customers(@ModelAttribute DashboardQuery query){return ApiResponse.success(dashboard.topCustomers(query));}
    @GetMapping("/customers-overview") public ApiResponse<DashboardUserReader.Overview> customerOverview(@ModelAttribute DashboardQuery query){return ApiResponse.success(dashboard.customers(query));}
    @GetMapping("/recent-orders") public ApiResponse<List<DashboardOrderReader.RecentOrder>> recent(){return ApiResponse.success(dashboard.recentOrders());}
    @GetMapping("/export") public ResponseEntity<byte[]> export(@ModelAttribute DashboardQuery query){
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=\"hcl-dashboard.csv\"")
                .cacheControl(CacheControl.noStore()).body(dashboard.export(query));
    }
}

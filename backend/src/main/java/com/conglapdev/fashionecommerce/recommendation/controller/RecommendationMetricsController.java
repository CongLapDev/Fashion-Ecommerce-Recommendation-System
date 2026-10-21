package com.conglapdev.fashionecommerce.recommendation.controller;
import com.conglapdev.fashionecommerce.recommendation.dto.MetricsQuery;
import com.conglapdev.fashionecommerce.recommendation.service.RecommendationMetricsService;
import com.conglapdev.fashionecommerce.shared.api.ApiResponse;
import java.util.List;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/v1/admin/recommendation-metrics")
public class RecommendationMetricsController {
    private final RecommendationMetricsService metrics;
    public RecommendationMetricsController(RecommendationMetricsService metrics){this.metrics=metrics;}
    @GetMapping("/overview") public ApiResponse<RecommendationMetricsService.Overview> overview(@ModelAttribute MetricsQuery q){return ApiResponse.success(metrics.overview(q));}
    @GetMapping("/series") public ApiResponse<RecommendationMetricsService.Series> series(@ModelAttribute MetricsQuery q){return ApiResponse.success(metrics.series(q));}
    @GetMapping("/products") public ApiResponse<List<RecommendationMetricsService.Product>> products(@ModelAttribute MetricsQuery q){return ApiResponse.success(metrics.products(q));}
    @GetMapping("/coverage") public ApiResponse<RecommendationMetricsService.Coverage> coverage(){return ApiResponse.success(metrics.coverage());}
}

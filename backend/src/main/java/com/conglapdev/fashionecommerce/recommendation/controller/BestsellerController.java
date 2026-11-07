package com.conglapdev.fashionecommerce.recommendation.controller;

import com.conglapdev.fashionecommerce.catalog.dto.ProductResponse;
import com.conglapdev.fashionecommerce.catalog.service.CatalogCardReader;
import com.conglapdev.fashionecommerce.recommendation.dto.BestsellerRequest;
import com.conglapdev.fashionecommerce.recommendation.service.BestsellerService;
import com.conglapdev.fashionecommerce.recommendation.service.RecommendationPresentationService;
import com.conglapdev.fashionecommerce.shared.api.ApiResponse;
import jakarta.validation.Valid;
import java.util.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/recommendations/cart/bestsellers")
public class BestsellerController {
    public record Response(RecommendationPresentationService.Response presentation, List<ProductResponse> products, String title) {}
    private final BestsellerService sales;
    private final CatalogCardReader cards;
    private final RecommendationPresentationService presentation;
    public BestsellerController(BestsellerService sales, CatalogCardReader cards, RecommendationPresentationService presentation) {
        this.sales=sales; this.cards=cards; this.presentation=presentation;
    }
    @PostMapping
    public ApiResponse<Response> read(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody BestsellerRequest request) {
        var result = sales.read(jwt == null ? null : UUID.fromString(jwt.getSubject()), request);
        var products = cards.findCards(result.productIds());
        return ApiResponse.success(new Response(presentation.presentSales(products.stream().map(ProductResponse::id).toList(), jwt, result.salesRanking(), request.limit()),
                products, result.salesRanking() ? "Sản phẩm bán chạy" : "Khám phá sản phẩm"));
    }
}

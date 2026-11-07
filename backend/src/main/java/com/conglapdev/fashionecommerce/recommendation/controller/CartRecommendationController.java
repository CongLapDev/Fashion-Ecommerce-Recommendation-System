package com.conglapdev.fashionecommerce.recommendation.controller;

import com.conglapdev.fashionecommerce.catalog.dto.ProductResponse;
import com.conglapdev.fashionecommerce.catalog.service.CatalogCardReader;
import com.conglapdev.fashionecommerce.recommendation.dto.CartRecommendationRequest;
import com.conglapdev.fashionecommerce.recommendation.service.CartRecommendationService;
import com.conglapdev.fashionecommerce.recommendation.service.RecommendationPresentationService;
import com.conglapdev.fashionecommerce.recommendation.service.RecommendationServingService;
import com.conglapdev.fashionecommerce.shared.api.ApiResponse;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/v1/recommendations/cart")
public class CartRecommendationController {
    public record Response(RecommendationPresentationService.Response presentation, List<ProductResponse> products,
            boolean contextLimited, int totalVariantCount, int contextVariantCount) {}
    private final CartRecommendationService serving;
    private final CatalogCardReader cards;
    private final RecommendationPresentationService presentation;
    public CartRecommendationController(CartRecommendationService serving, CatalogCardReader cards, RecommendationPresentationService presentation) {
        this.serving=serving; this.cards=cards; this.presentation=presentation;
    }

    @PostMapping
    public ApiResponse<Response> recommend(@AuthenticationPrincipal Jwt jwt,
            @RequestHeader(value="X-Session-Id", required=false) String sessionHeader,
            @Valid @RequestBody CartRecommendationRequest request) {
        UUID session = sessionId(sessionHeader);
        var result = serving.recommend(jwt == null ? null : UUID.fromString(jwt.getSubject()), session, request);
        var products = cards.findCards(result.recommendations().recommendations().stream().map(RecommendationServingService.RecommendationItem::productId).toList());
        Set<UUID> publicIds = products.stream().map(ProductResponse::id).collect(java.util.stream.Collectors.toSet());
        var finalItems = result.recommendations().recommendations().stream().filter(item -> publicIds.contains(item.productId())).toList();
        var finalResult = new RecommendationServingService.RecommendationResult(finalItems, result.recommendations().source(), request.limit());
        return ApiResponse.success(new Response(presentation.present(finalResult, jwt, request.placement()), products,
                result.contextLimited(), result.totalVariantCount(), result.contextVariantCount()));
    }

    static UUID sessionId(String header) {
        if (header == null) return null;
        try {
            UUID session = UUID.fromString(header);
            if (!session.toString().equalsIgnoreCase(header)) throw new IllegalArgumentException();
            return session;
        } catch (IllegalArgumentException failure) {
            throw new AppException(HttpStatus.BAD_REQUEST,"INVALID_SESSION_ID","X-Session-Id must be a UUID");
        }
    }
}

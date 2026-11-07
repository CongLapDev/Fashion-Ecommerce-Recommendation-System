package com.conglapdev.fashionecommerce.recommendation.service;
import com.conglapdev.fashionecommerce.shared.read.TelemetryAudienceReader;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
@Service
public class RecommendationPresentationService {
    public record Item(UUID productId,BigDecimal baseScore,BigDecimal finalScore,String source,String poolSource,
            String fallbackReason,String itemOrigin,String placement,int position,String telemetryToken) {}
    public record Response(List<Item> recommendations,String source,int k,UUID responseId,UUID renderId,String placement,String poolSource) {}
    private final TelemetryTokenService tokens;private final TelemetryAudienceReader audience;
    public RecommendationPresentationService(TelemetryTokenService tokens,TelemetryAudienceReader audience){this.tokens=tokens;this.audience=audience;}
    public Response present(RecommendationServingService.RecommendationResult result,Jwt jwt,String placement){
        UUID response=UUID.randomUUID(),render=UUID.randomUUID();
        var roles=jwt==null?List.<String>of():jwt.getClaimAsStringList("roles");
        UUID user=jwt==null?null:UUID.fromString(jwt.getSubject());
        boolean allowed=user!=null&&roles!=null&&roles.contains("ROLE_CUSTOMER")&&!roles.contains("ROLE_ADMIN")&&audience.isCustomerOnly(user);
        var items=new ArrayList<Item>();
        for(int i=0;i<result.recommendations().size();i++){
            var item=result.recommendations().get(i);int position=i+1;
            String token=allowed?tokens.issue(user,response,render,item.productId(),item.poolSource(),item.fallbackReason(),placement,position,item.itemOrigin()):null;
            items.add(new Item(item.productId(),item.baseScore(),item.finalScore(),item.source(),item.poolSource(),item.fallbackReason(),item.itemOrigin(),placement,position,token));
        }
        String pool=items.stream().anyMatch(i->i.poolSource().equals("PERSONALIZED"))?"PERSONALIZED":items.stream().anyMatch(i->i.poolSource().equals("TRENDING"))?"TRENDING":items.stream().anyMatch(i->i.poolSource().equals("BESTSELLER"))?"BESTSELLER":"CATALOG_FALLBACK";
        return new Response(items,result.source(),result.k(),response,render,placement,pool);
    }
    public Response presentSales(List<UUID> ids,Jwt jwt,boolean salesRanking,int limit){
        String source=salesRanking?"bestseller":"discovery";
        var items=ids.stream().map(id->new RecommendationServingService.RecommendationItem(id,BigDecimal.ZERO,BigDecimal.ZERO,source,
                salesRanking?"BESTSELLER":"CATALOG_FALLBACK",salesRanking?null:"NO_POSITIVE_SALES",salesRanking?"SALES_RANKING":"POOL")).toList();
        return present(new RecommendationServingService.RecommendationResult(items,source,limit),jwt,"CART_BESTSELLER");
    }
}

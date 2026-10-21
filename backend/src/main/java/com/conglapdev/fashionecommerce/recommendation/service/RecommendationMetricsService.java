package com.conglapdev.fashionecommerce.recommendation.service;
import com.conglapdev.fashionecommerce.recommendation.dto.MetricsQuery;
import com.conglapdev.fashionecommerce.shared.exception.AppException;
import com.conglapdev.fashionecommerce.shared.read.TelemetryProductReader;
import com.conglapdev.fashionecommerce.shared.read.dashboard.ReportWindow;
import java.math.*;
import java.sql.Timestamp;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

@Service
@Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
public class RecommendationMetricsService {
    public record Counts(long impressions,long clickedImpressions,BigDecimal ctr,long visibleRenders,long personalizedRenders,BigDecimal personalizedRate) {}
    public record Overview(ReportWindow window,String timezone,String metricVersion,Counts counts,Instant measurementStartedAt,String placement,String poolSource) {}
    public record Point(String label,long impressions,long clickedImpressions,BigDecimal ctr) {}
    public record Series(List<Point> daily,List<Point> placements,List<Point> pools,List<Point> fallbacks,List<Point> origins) {}
    public record Product(UUID productId,String name,String slug,long impressions,long clickedImpressions,BigDecimal ctr) {}
    public record Coverage(Instant asOf,long eligibleCustomers,long coveredCustomers,BigDecimal coverage,long freshWithin24h,Instant oldestComputedAt,Instant newestComputedAt,int schemaVersion) {}
    private static final String COHORT="""
        WITH cohort AS (
          SELECT i.*,EXISTS(SELECT 1 FROM recommendation_telemetry c WHERE c.impression_id=i.id
              AND c.event_type='CLICK' AND c.provenance='LIVE' AND c.occurred_at<=:asOf) clicked
          FROM recommendation_telemetry i WHERE i.event_type='IMPRESSION' AND i.provenance='LIVE'
            AND i.occurred_at>=:start AND i.occurred_at<:end AND i.occurred_at<=:asOf
            AND (:placement IS NULL OR i.placement=:placement) AND (:pool IS NULL OR i.pool_source=:pool)
        )
        """;
    private final NamedParameterJdbcTemplate jdbc;private final Clock clock;private final TelemetryProductReader products;
    public RecommendationMetricsService(NamedParameterJdbcTemplate jdbc,Clock clock,TelemetryProductReader products){this.jdbc=jdbc;this.clock=clock;this.products=products;}
    private ReportWindow window(MetricsQuery q){
        Instant asOf=q.asOf()==null?clock.instant():q.asOf();if(asOf.isBefore(Instant.EPOCH)||asOf.isAfter(clock.instant().plusSeconds(5)))throw invalid();
        LocalDate today=asOf.atZone(ReportWindow.ZONE).toLocalDate(),from,to;
        switch(q.range()==null?"30days":q.range()){
            case "today"->{from=today;to=today;}case "7days"->{from=today.minusDays(6);to=today;}
            case "30days"->{from=today.minusDays(29);to=today;}case "custom"->{from=q.from();to=q.to();}default->throw invalid();
        }
        if(from==null||to==null||from.getYear()<1||from.isAfter(to)||to.isAfter(today)||ChronoUnit.DAYS.between(from,to)>=366)throw invalid();
        if(q.placement()!=null&&!Set.of("HOME","PDP").contains(q.placement()))throw invalid();
        if(q.poolSource()!=null&&!Set.of("PERSONALIZED","TRENDING","CATALOG_FALLBACK").contains(q.poolSource()))throw invalid();
        if(q.minImpressions()!=null&&(q.minImpressions()<1||q.minImpressions()>1_000_000))throw invalid();
        return new ReportWindow(from,to,from.atStartOfDay(ReportWindow.ZONE).toInstant(),to.plusDays(1).atStartOfDay(ReportWindow.ZONE).toInstant(),asOf);
    }
    private MapSqlParameterSource params(MetricsQuery q,ReportWindow w){return new MapSqlParameterSource("start",Timestamp.from(w.fromInclusive()))
            .addValue("end",Timestamp.from(w.toExclusive())).addValue("asOf",Timestamp.from(w.asOf()))
            .addValue("placement",q.placement(),java.sql.Types.VARCHAR).addValue("pool",q.poolSource(),java.sql.Types.VARCHAR)
            .addValue("min",q.minImpressions()==null?20:q.minImpressions());}
    public Overview overview(MetricsQuery q){
        var w=window(q);var p=params(q,w);
        Counts counts=jdbc.queryForObject(COHORT+"""
            SELECT count(*) impressions,count(*) FILTER(WHERE clicked) clicks,
              count(DISTINCT render_id) renders,count(DISTINCT render_id) FILTER(WHERE pool_source='PERSONALIZED') personalized FROM cohort
            """,p,(rs,row)->new Counts(rs.getLong("impressions"),rs.getLong("clicks"),percent(rs.getLong("clicks"),rs.getLong("impressions")),rs.getLong("renders"),rs.getLong("personalized"),percent(rs.getLong("personalized"),rs.getLong("renders"))));
        Instant started=jdbc.queryForObject("SELECT min(occurred_at) FROM recommendation_telemetry WHERE provenance='LIVE' AND event_type='IMPRESSION'",Map.of(),(rs,row)->rs.getTimestamp(1)==null?null:rs.getTimestamp(1).toInstant());
        return new Overview(w,ReportWindow.ZONE.getId(),"exposure-cohort-v1",counts,started,q.placement(),q.poolSource());
    }
    public Series series(MetricsQuery q){
        var w=window(q);var p=params(q,w);var raw=points("(occurred_at AT TIME ZONE 'Asia/Ho_Chi_Minh')::date::text",p);
        var mapped=new HashMap<String,Point>();raw.forEach(point->mapped.put(point.label(),point));var days=new ArrayList<Point>();
        for(LocalDate date=w.from();!date.isAfter(w.to());date=date.plusDays(1))days.add(mapped.getOrDefault(date.toString(),new Point(date.toString(),0,0,null)));
        return new Series(days,points("placement",p),points("pool_source",p),points("coalesce(fallback_reason,'NONE')",p),points("item_origin",p));
    }
    private List<Point> points(String expression,MapSqlParameterSource p){
        return jdbc.query(COHORT+"SELECT "+expression+" label,count(*) impressions,count(*) FILTER(WHERE clicked) clicks FROM cohort GROUP BY label ORDER BY label",p,
                (rs,row)->new Point(rs.getString("label"),rs.getLong("impressions"),rs.getLong("clicks"),percent(rs.getLong("clicks"),rs.getLong("impressions"))));
    }
    public List<Product> products(MetricsQuery q){
        var w=window(q);var rows=jdbc.query(COHORT+"""
            SELECT product_id,count(*) impressions,count(*) FILTER(WHERE clicked) clicks,
              count(*) FILTER(WHERE clicked)*100.0/count(*) ctr FROM cohort GROUP BY product_id HAVING count(*)>=:min
              ORDER BY ctr DESC,impressions DESC,product_id LIMIT 20
            """,params(q,w),(rs,row)->new Product(rs.getObject("product_id",UUID.class),null,null,rs.getLong("impressions"),rs.getLong("clicks"),percent(rs.getLong("clicks"),rs.getLong("impressions"))));
        var names=products.findNames(rows.stream().map(Product::productId).toList());
        return rows.stream().map(row->{var name=names.get(row.productId());return new Product(row.productId(),name==null?"Sản phẩm không còn tồn tại":name.name(),name==null?null:name.slug(),row.impressions(),row.clickedImpressions(),row.ctr());}).toList();
    }
    public Coverage coverage(){
        Instant now=clock.instant();var p=new MapSqlParameterSource("now",Timestamp.from(now)).addValue("fresh",Timestamp.from(now.minusSeconds(86400)));
        return jdbc.queryForObject("""
            WITH profiles AS (
              SELECT e.id,s.last_computed_at,coalesce(s.schema_version=2 AND s.last_computed_at<=:now
                AND jsonb_typeof(s.category_scores)='object' AND jsonb_typeof(s.brand_scores)='object'
                AND jsonb_typeof(s.price_preference->'observationCount')='number'
                AND jsonb_typeof(s.price_preference->'p25')='number' AND jsonb_typeof(s.price_preference->'p75')='number'
                AND jsonb_typeof(s.price_preference->'center')='number',false) covered
              FROM recommendation_eligible_customers e LEFT JOIN user_preference_snapshots s ON s.user_id=e.id
            ) SELECT count(*) eligible,count(*) FILTER(WHERE covered) covered,
              count(*) FILTER(WHERE covered AND last_computed_at>=:fresh) fresh,
              min(last_computed_at) FILTER(WHERE covered) oldest,max(last_computed_at) FILTER(WHERE covered) newest FROM profiles
            """,p,(rs,row)->new Coverage(now,rs.getLong("eligible"),rs.getLong("covered"),percent(rs.getLong("covered"),rs.getLong("eligible")),rs.getLong("fresh"),rs.getTimestamp("oldest")==null?null:rs.getTimestamp("oldest").toInstant(),rs.getTimestamp("newest")==null?null:rs.getTimestamp("newest").toInstant(),2));
    }
    private static BigDecimal percent(long numerator,long denominator){return denominator==0?null:BigDecimal.valueOf(numerator).multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(denominator),2,RoundingMode.HALF_UP);}
    private static AppException invalid(){return new AppException(HttpStatus.BAD_REQUEST,"METRICS_INVALID_RANGE","Invalid metrics filter");}
}

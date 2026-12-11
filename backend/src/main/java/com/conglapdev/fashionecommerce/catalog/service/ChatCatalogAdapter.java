package com.conglapdev.fashionecommerce.catalog.service;

import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader;
import java.util.*;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ChatCatalogAdapter implements ChatCatalogReader {
    private final NamedParameterJdbcTemplate jdbc;
    private final boolean postgres;
    public ChatCatalogAdapter(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.postgres = Boolean.TRUE.equals(jdbc.getJdbcTemplate().execute((ConnectionCallback<Boolean>) connection ->
                connection.getMetaData().getDatabaseProductName().equalsIgnoreCase("PostgreSQL")));
    }

    @Override
    public Facets facets() {
        var categories = jdbc.query("""
                SELECT c.slug,c.name,parent.slug AS parent_slug FROM categories c
                LEFT JOIN categories parent ON parent.id=c.parent_id WHERE c.is_active=true ORDER BY c.name,c.slug
                """, Map.of(), (row, index) -> new CategoryOption(row.getString("slug"), row.getString("name"), row.getString("parent_slug")));
        var styles = jdbc.query("""
                SELECT DISTINCT p.style FROM products p JOIN categories c ON c.id=p.category_id
                JOIN brands b ON b.id=p.brand_id
                WHERE p.status='ACTIVE' AND c.is_active=true AND b.is_active=true AND p.style IS NOT NULL
                  AND TRIM(p.style)<>'' ORDER BY p.style
                """, Map.of(), (row, index) -> row.getString("style"));
        return new Facets(categories, styles);
    }

    @Override
    public List<Variant> search(Criteria criteria, List<UUID> variantIds, List<UUID> productIds, int limit, int offset) {
        return search(criteria,variantIds,productIds,limit,offset,null);
    }

    @Override public List<Variant> searchCatalogText(Criteria criteria, TextQuery text, List<UUID> productIds, int limit, int offset) {
        return search(criteria,null,productIds,limit,offset,text);
    }

    private List<Variant> search(Criteria criteria, List<UUID> variantIds, List<UUID> productIds, int limit, int offset, TextQuery text) {
        if (variantIds != null && variantIds.isEmpty() || productIds != null && productIds.isEmpty()) return List.of();
        var sql = new StringBuilder("""
                SELECT pv.id, p.id AS product_id, p.name, p.slug,
                  COALESCE(pv.image_url, (SELECT pi.image_url FROM product_images pi
                    WHERE pi.product_id=p.id ORDER BY pi.is_primary DESC, pi.sort_order, pi.id LIMIT 1)) AS image_url,
                  pv.size,pv.color,pv.price,p.material,p.avg_rating,c.slug AS category_slug,c.name AS category_name,p.style,p.gender,
                  LEFT(p.description,600) AS reference_description,p.total_sold,b.name AS brand_name
                FROM product_variants pv JOIN products p ON p.id=pv.product_id
                JOIN categories c ON c.id=p.category_id JOIN brands b ON b.id=p.brand_id
                WHERE p.status='ACTIVE' AND c.is_active=true AND b.is_active=true AND pv.is_active=true
                """);
        var params = new MapSqlParameterSource().addValue("limit", Math.max(1, Math.min(limit, 200))).addValue("offset", Math.max(0, offset));
        exact(sql, params, "pv.size", "size", criteria.size());
        exact(sql, params, "pv.color", "color", criteria.color());
        exact(sql, params, "b.name", "brand", criteria.brand());
        if (criteria.gender() != null) {
            sql.append(criteria.gender() == Gender.UNISEX ? " AND p.gender=:gender" : " AND p.gender IN (:gender,'UNISEX')");
            params.addValue("gender", criteria.gender().name());
        }
        if (!criteria.categorySlugs().isEmpty()) { sql.append(" AND c.slug IN (:categories)"); params.addValue("categories", criteria.categorySlugs()); }
        if (!criteria.styles().isEmpty()) {
            sql.append(" AND LOWER(unaccent(p.style)) IN (:styles)");
            params.addValue("styles", criteria.styles().stream().map(ChatCatalogAdapter::normalize).toList());
        }
        if (!criteria.excludedProductIds().isEmpty()) {
            sql.append(" AND p.id NOT IN (:excluded)"); params.addValue("excluded", criteria.excludedProductIds());
        }
        if (criteria.minPrice() != null) { sql.append(" AND pv.price >= :min"); params.addValue("min", criteria.minPrice()); }
        if (criteria.maxPrice() != null) { sql.append(" AND pv.price <= :max"); params.addValue("max", criteria.maxPrice()); }
        if (criteria.query() != null && !criteria.query().isBlank()) {
            int index = 0;
            for (String token : criteria.query().trim().split("\\s+")) {
                String key = "q" + index++;
                sql.append(" AND (").append(matches("p.name", key)).append(" OR ").append(matches("c.name", key))
                        .append(" OR ").append(matches("p.style", key))
                        .append(" OR ").append(matches("p.description", key))
                        .append(" OR EXISTS (SELECT 1 FROM product_tags pt JOIN tags t ON t.id=pt.tag_id WHERE pt.product_id=p.id AND ")
                        .append(matches("t.name", key)).append("))");
                params.addValue(key, word(token));
            }
        }
        if (variantIds != null) { sql.append(" AND pv.id IN (:variants)"); params.addValue("variants", variantIds); }
        if (text != null) {
            int index=0;
            boolean identity=true;
            for (var group:text.requiredGroups()) {
                sql.append(" AND (");
                for (int i=0;i<group.size();i++) {
                    if(i>0)sql.append(" OR ");
                    String key="cg"+index++;
                    sql.append(phrasePredicate(key,identity));params.addValue(key,TextQuery.words(group.get(i)));
                }
                sql.append(")");
                identity=false;
            }
            for (String excluded:text.excludedPhrases()) {
                String key="cx"+index++;
                sql.append(" AND NOT (").append(phrasePredicate(key,false)).append(")");
                params.addValue(key,TextQuery.words(excluded));
            }
        }
        if (productIds != null) { sql.append(" AND p.id IN (:products)"); params.addValue("products", productIds); }
        sql.append(" ORDER BY p.total_sold DESC,p.avg_rating DESC,p.id,pv.price,pv.id LIMIT :limit OFFSET :offset");
        var rows = jdbc.query(sql.toString(), params, (row, index) -> new Variant(row.getObject("id", UUID.class),
                row.getObject("product_id", UUID.class), row.getString("name"), row.getString("slug"), row.getString("image_url"),
                row.getString("size"), row.getString("color"), row.getBigDecimal("price"), row.getString("material"), row.getBigDecimal("avg_rating"),
                row.getString("category_slug"), row.getString("category_name"), row.getString("style"),
                row.getString("gender") == null ? null : Gender.valueOf(row.getString("gender")), List.of(), List.of(),
                row.getString("reference_description"), row.getLong("total_sold"),List.of(),row.getString("brand_name")));
        if (rows.isEmpty()) return rows;
        var tags = new HashMap<UUID, List<String>>();
        jdbc.query("SELECT pt.product_id,t.name FROM product_tags pt JOIN tags t ON t.id=pt.tag_id WHERE pt.product_id IN (:ids) ORDER BY t.name",
                Map.of("ids", rows.stream().map(Variant::productId).distinct().toList()), row -> {
                    tags.computeIfAbsent(row.getObject("product_id", UUID.class), ignored -> new ArrayList<>()).add(row.getString("name"));
                });
        return rows.stream().map(v -> new Variant(v.variantId(), v.productId(), v.name(), v.slug(), v.imageUrl(),
                v.size(), v.color(), v.price(), v.material(), v.avgRating(), v.categorySlug(), v.categoryName(), v.style(), v.gender(),
                v.availableSizes(), tags.getOrDefault(v.productId(), List.of()), v.referenceDescription(), v.totalSold(),
                List.of(), v.brandName())).toList();
    }

    @Override public List<TypeOption> typeOptions() {
        return List.of(new TypeOption("TOP",List.of("ao-so-mi-nam","ao-thun-nam","ao-thun-nu")),
                new TypeOption("SHIRT",List.of("ao-so-mi-nam","ao-thun-nu"),
                        Map.of("ao-thun-nu",List.of("áo sơ mi","áo somi","button up shirt","button down shirt"))),
                new TypeOption("PANTS",List.of("quan-jeans-nam","quan-kaki-nam-dai","quan-nu")),
                new TypeOption("JEANS",List.of("quan-jeans-nam","quan-nu"),Map.of("quan-nu",List.of("quần jean","quần jeans","quần denim","quần bò","quần nữ jean","quần nữ jeans","quần nữ denim","quần nữ bò"))),
                new TypeOption("CHINO",List.of("quan-kaki-nam-dai","quan-nu"),Map.of("quan-nu",List.of("quần kaki","quần khaki","quần chino","quần nữ kaki","quần nữ khaki","quần nữ chino"))),
                new TypeOption("SHORTS",List.of("quan-jeans-nam","quan-kaki-nam-dai","quan-nu"),
                        Map.of("quan-jeans-nam",List.of("quần đùi","quần short","shorts"),"quan-kaki-nam-dai",List.of("quần đùi","quần short","shorts"),"quan-nu",List.of("quần đùi","quần short","shorts"))),
                new TypeOption("SKIRT",List.of("chan-vay")),new TypeOption("DRESS",List.of("dam-nu")),
                new TypeOption("FOOTWEAR",List.of("giay-the-thao-nam","giay-the-thao-nu","giay-sandals-nu")),
                new TypeOption("ATHLETIC",List.of("giay-the-thao-nam","giay-the-thao-nu")),
                new TypeOption("SANDAL",List.of("giay-sandals-nu")),new TypeOption("BELT",List.of("that-lung-day-nit-nam")));
    }

    private String matches(String field, String key) {
        return postgres ? "LOWER(unaccent(" + field + ")) ~* :" + key
                : "REGEXP_LIKE(LOWER(unaccent(" + field + ")),:" + key + ")";
    }
    private String phrasePredicate(String key,boolean identity) {
        var fields=identity?List.of("p.name","c.name"):List.of("p.name","c.name","p.style","p.material");
        return fields.stream().map(field->phraseContains(field,key)).collect(java.util.stream.Collectors.joining(" OR "))
                +(identity?"":" OR EXISTS (SELECT 1 FROM product_tags pt JOIN tags t ON t.id=pt.tag_id WHERE pt.product_id=p.id AND "+phraseContains("t.name",key)+")");
    }
    private String phraseContains(String field,String key) {
        // Position uses bound literal phrases, so %, _, quotes and regex operators have no special meaning.
        return "POSITION(:"+key+" IN (' ' || TRIM(REGEXP_REPLACE(LOWER(unaccent(COALESCE("+field+",''))), '[^a-z0-9]+', ' ', 'g')) || ' ')) > 0";
    }
    private String word(String token) {
        // User/model terms are literals, never arbitrary regex programs.
        String escaped = normalize(token).replaceAll("([\\\\.\\[\\]{}()*+?^$|])", "\\\\$1");
        return boundary(escaped);
    }
    private String boundary(String expression) { return postgres ? "\\m" + expression + "\\M" : "\\b" + expression + "\\b"; }
    private static void exact(StringBuilder sql, MapSqlParameterSource params, String column, String key, String value) {
        if (value == null || value.isBlank()) return;
        sql.append(" AND LOWER(unaccent(").append(column).append("))=:").append(key);
        params.addValue(key, normalize(value.trim()));
    }
    private static String normalize(String value) {
        return java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replace('đ', 'd').replace('Đ', 'd').toLowerCase(Locale.ROOT);
    }
}

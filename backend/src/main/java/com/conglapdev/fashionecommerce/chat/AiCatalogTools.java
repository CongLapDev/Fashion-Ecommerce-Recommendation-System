package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import com.conglapdev.fashionecommerce.shared.read.*;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;

/** Per-turn read ledger. Reference descriptions never become confirmed product attributes. */
public final class AiCatalogTools {
    public record Tuple(UUID variantId,String size,String color,BigDecimal price) {}
    public record Candidate(Variant variant,List<Fact> facts,Set<ProductType> confirmedTypes,String referenceDescription,List<Unknown> unknowns,List<Tuple> variants) {
        /** The model needs decision evidence, not image URLs or repeated presentation metadata. */
        @com.fasterxml.jackson.annotation.JsonValue public Map<String,Object> evidence() {
            var data=new LinkedHashMap<String,Object>();
            data.put("productId",variant.productId());data.put("variantId",variant.variantId());data.put("name",variant.name());
            data.put("categorySlug",variant.categorySlug());data.put("categoryName",variant.categoryName());data.put("gender",variant.gender());
            data.put("price",variant.price());data.put("brandName",variant.brandName());data.put("material",variant.material());data.put("style",variant.style());
            data.put("availableSizes",variant.availableSizes());data.put("availableColors",variant.availableColors());data.put("confirmedTypes",confirmedTypes);
            data.put("facts",facts.stream().map(f->Map.of("id",f.id(),"variantId",f.variantId(),"field",f.field(),"value",f.value())).toList());
            data.put("referenceDescription",referenceDescription==null?null:referenceDescription.substring(0,Math.min(320,referenceDescription.length())));
            data.put("referenceTags",variant.tags().stream().limit(8).toList());data.put("unknowns",unknowns);data.put("variants",variants);
            return data;
        }
    }
    public record CandidateIndex(UUID productId,String name,String categorySlug) {}
    public record Page(List<Candidate> products,boolean complete,boolean truncated,String nextCursor,int eligibleProducts,ChatContracts.Outcome emptyOutcome,long appliedNeedRevision,List<UUID> unavailableAnchorIds,List<CandidateIndex> additionalCandidates, Sort order, ResultScope scope, String priceBasis) {}
    private final ChatCatalogReader catalog;
    private final ChatInventoryReader inventory;
    private final State state;
    private final Set<UUID> viewIds;
    private final Map<String,Integer> cursors=new HashMap<>();
    private final Map<UUID,Candidate> ledger=new LinkedHashMap<>();
    private final Map<UUID,Variant> issuedVariants=new HashMap<>();
    private final Set<UUID> indexedProducts=new LinkedHashSet<>();
    private final List<UUID> discoveryRanking;
    private boolean searched,exhaustive,detailsRead,overviewRead;
    private int eligibleProducts;
    private UUID extremeVariantId;
    private ChatContracts.Outcome emptyOutcome=ChatContracts.Outcome.NO_EXACT_MATCH;
    public AiCatalogTools(ChatCatalogReader catalog,ChatInventoryReader inventory,State state,List<UUID> ranking) {
        this.catalog=catalog;this.inventory=inventory;this.state=state;this.discoveryRanking=ranking==null?List.of():ranking;
        this.viewIds=new HashSet<>();state.views().forEach(v->viewIds.addAll(v.products()));
    }
    public Object overview() {overviewRead=true;return Map.of("facets",catalog.facets(),"stockedGroups",overviewGroups(),"types",catalog.typeOptions(),"verifiedFields",List.of("category","gender","variantPrice","size","color","brand","materialIfPresent","styleIfPresent"));}
    public List<ProductType> overviewGroups() {
        var rows=scan(null);var available=inventory.availableVariants(rows.stream().map(Variant::variantId).toList());
        var groups=new LinkedHashSet<ProductType>();
        for(var type:List.of(ProductType.TOP,ProductType.PANTS,ProductType.SKIRT,ProductType.DRESS,ProductType.FOOTWEAR,ProductType.BELT))
            if(rows.stream().anyMatch(v->available.contains(v.variantId())&&typeMatches(type,v)==Verdict.TRUE))groups.add(type);
        return List.copyOf(groups);
    }
    public Page search(Search plan) {
        if(plan==null)throw invalid();
        int offset=0;
        if(plan.cursor()!=null) {var next=cursors.remove(plan.cursor());if(next==null)throw invalid();offset=next;}
        var need=state.need();
        var raw=scan(null);
        var available=inventory.availableVariants(raw.stream().map(Variant::variantId).toList());
        var eligible=new ArrayList<Variant>();var unknowns=new LinkedHashSet<Unknown>();
        long typeMatches=raw.stream().filter(v->typeMatches(need.productType(),v)==Verdict.TRUE).count();
        boolean typeUnknown=false,hasStock=false;
        for(var v:raw) {
            if(typeMatches(need.productType(),v)==Verdict.UNKNOWN)typeUnknown=true;
            if(available.contains(v.variantId())&&typeMatches(need.productType(),v)==Verdict.TRUE)hasStock=true;
            if(!available.contains(v.variantId()))continue;
            if(!need.outfit()&&!need.anchors().isEmpty()&&!need.anchors().contains(v.productId()))continue;
            if(state.expanding()&&state.shown().contains(v.productId())&&!need.anchors().contains(v.productId())&&state.lastIntent()!=Intent.COMPARE&&state.lastIntent()!=Intent.RESTORE)continue;
            if(need.resultScope()==ResultScope.LAST_RESULTS&&(state.views().isEmpty()||!state.views().getLast().products().contains(v.productId())))continue;
            Verdict verdict=eligible(need,v,need.outfit());
            if(verdict==Verdict.TRUE)eligible.add(v);
            else if(verdict==Verdict.UNKNOWN) {
                var missing=unknowns(need,v);
                if(missing.isEmpty())unknowns.add(Unknown.ATTRIBUTE_UNVERIFIED);else unknowns.addAll(missing);
            }
        }
        if(typeUnknown)unknowns.add(Unknown.TYPE_UNVERIFIED);
        var groups=new LinkedHashMap<UUID,List<Variant>>();
        eligible.forEach(v->groups.computeIfAbsent(v.productId(),ignored->new ArrayList<>()).add(v));
        var ordered=new ArrayList<>(groups.values());
        eligibleProducts=ordered.size();
        var relevance=relevance(ordered,plan);
        for(var rows:ordered)rows.sort(need.sort()==Sort.PRICE_DESC?Comparator.comparing(Variant::price).reversed().thenComparing(Variant::variantId):Comparator.comparing(Variant::price).thenComparing(Variant::variantId));
        Comparator<List<Variant>> order=Comparator.comparingDouble((List<Variant> rows)->need.anchors().contains(rows.getFirst().productId())?Double.MAX_VALUE:relevance.get(rows.getFirst().productId())).reversed();
        if(need.sort()==Sort.PRICE_ASC)order=Comparator.comparing(rows->rows.getFirst().price());
        if(need.sort()==Sort.PRICE_DESC)order=Comparator.comparing((List<Variant> rows)->rows.getFirst().price()).reversed();
        ordered.sort(order.thenComparing(rows->rows.getFirst().productId()));
        extremeVariantId=ordered.isEmpty()?null:ordered.getFirst().getFirst().variantId();
        if(offset>ordered.size())throw invalid();
        var result=new ArrayList<Candidate>();
        for(var rows:ordered.subList(offset,Math.min(offset+12,ordered.size()))) {
            var representative=rows.getFirst();
            issuedVariants.put(representative.variantId(),representative);
            var c=candidate(representative,rows,false);result.add(c);ledger.put(c.variant().productId(),c);
        }
        if(ledger.size()>72)throw invalid();
        boolean complete=offset+result.size()>=ordered.size();
        String cursor=null;if(!complete){cursor=UUID.randomUUID().toString();cursors.put(cursor,offset+result.size());}
        searched=true;exhaustive=complete&&plan.keywords().isEmpty()&&plan.categorySlugs().isEmpty();
        var missingAnchors=need.anchors().stream().filter(id->!groups.containsKey(id)).toList();
        emptyOutcome=!unknowns.isEmpty()?ChatContracts.Outcome.INSUFFICIENT_EVIDENCE:!missingAnchors.isEmpty()?ChatContracts.Outcome.VARIANT_UNAVAILABLE
                : typeMatches==0&&need.productType()!=ProductType.ANY?ChatContracts.Outcome.NOT_CARRIED
                : typeMatches>0&&!hasStock?ChatContracts.Outcome.VARIANT_UNAVAILABLE:ChatContracts.Outcome.NO_EXACT_MATCH;
        var additional=ordered.stream().map(List::getFirst).filter(v->!ledger.containsKey(v.productId())).limit(60)
                .map(v->new CandidateIndex(v.productId(),v.name(),v.categorySlug())).toList();
        additional.forEach(v->indexedProducts.add(v.productId()));
        return new Page(result,complete,false,cursor,ordered.size(),emptyOutcome,state.revision(),missingAnchors,additional,need.sort(),need.resultScope(),need.sort()==Sort.PRICE_DESC?"HIGHEST_AVAILABLE_VARIANT":"LOWEST_AVAILABLE_VARIANT");
    }
    public List<Candidate> details(Details details) {
        if(details==null||details.productIds().isEmpty())throw invalid();
        for(var id:details.productIds())if(!ledger.containsKey(id)&&!viewIds.contains(id)&&!indexedProducts.contains(id))throw invalid();
        detailsRead=true;
        var raw=scan(details.productIds());
        var available=inventory.availableVariants(raw.stream().map(Variant::variantId).toList());
        var groups=new LinkedHashMap<UUID,List<Variant>>();
        raw.stream().filter(v->available.contains(v.variantId())).forEach(v->groups.computeIfAbsent(v.productId(),ignored->new ArrayList<>()).add(v));
        var result=new ArrayList<Candidate>();
        for(var rows:groups.values()) {
            rows.forEach(v->issuedVariants.put(v.variantId(),v));
            var c=candidate(rows.getFirst(),rows,true);ledger.put(c.variant().productId(),c);result.add(c);
        }
        return result;
    }
    public List<Variant> fresh(List<UUID> ids) {
        if(ids.size()>5||!issuedVariants.keySet().containsAll(ids))throw invalid("CURRENT_TURN_READ_REQUIRED_FOR_SELECTED_VARIANTS");
        var raw=scan(ids.stream().map(id->issuedVariants.get(id).productId()).distinct().toList());
        var stock=inventory.availableVariants(raw.stream().map(Variant::variantId).toList());
        var result=new ArrayList<Variant>();var seen=new HashSet<UUID>();
        for(var id:ids) {
            var found=raw.stream().filter(v->v.variantId().equals(id)&&stock.contains(id)&&eligible(state.need(),v,state.need().outfit())==Verdict.TRUE).findFirst();
            if(found.isEmpty()&&raw.stream().anyMatch(v->v.variantId().equals(id)&&stock.contains(id)))throw invalid("SELECTED_VARIANT_VIOLATES_CURRENT_NEED");
            if(found.isEmpty())throw new StaleEvidenceException();
            if(!seen.add(found.get().productId()))throw invalid("DUPLICATE_PRODUCT_CHOICES_USE_ONE_VARIANT_PER_PRODUCT");
            var v=found.get();
            issuedVariants.put(v.variantId(),v);
            var siblings=raw.stream().filter(p->p.productId().equals(v.productId())&&stock.contains(p.variantId())&&eligible(state.need(),p,state.need().outfit())==Verdict.TRUE).toList();
            result.add(display(v,siblings));
        }
        return result;
    }
    public enum Verdict { TRUE,FALSE,UNKNOWN }
    public boolean hasQuantity(UUID variantId,int quantity) {
        return inventory.availableQuantities(List.of(variantId)).getOrDefault(variantId,0L)>=quantity;
    }
    public Verdict eligible(Need n,Variant v,boolean outfit) {
        if(!outfit&&!n.anchors().isEmpty()&&!n.anchors().contains(v.productId()))return Verdict.FALSE;
        if(!outfit&&typeMatches(n.productType(),v)!=Verdict.TRUE)return typeMatches(n.productType(),v);
        if(n.gender()!=null&&v.gender()!=n.gender()&&v.gender()!=Gender.UNISEX)return Verdict.FALSE;
        if(applies(n,v,Field.BRAND)&&n.brand()!=null&&!norm(n.brand()).equals(norm(v.brandName())))return Verdict.FALSE;
        if(!within(v.price(),applies(n,v,Field.MIN_PRICE)?n.minPrice():null,applies(n,v,Field.MAX_PRICE)?n.maxPrice():null))return Verdict.FALSE;
        if(applies(n,v,Field.SIZE)&&n.size()!=null) {String actual=size(v.size());if(actual==null)return Verdict.UNKNOWN;if(!actual.equals(size(n.size())))return Verdict.FALSE;}
        if(applies(n,v,Field.COLOR)&&n.color()!=null) {var actual=colors(v.color());if(actual.isEmpty())return Verdict.UNKNOWN;if(!actual.equals(colors(n.color())))return Verdict.FALSE;}
        for(var requirement:n.textRequirements())if(requirement.strength()==RequirementStrength.REQUIRED&&!textMatches(requirement,v))return Verdict.FALSE;
        if(n.fit()!=null)return Verdict.UNKNOWN;
        for(var attribute:n.requiredAttributes()) {
            if(attribute==Attribute.MATERIAL&&v.material()!=null&&!v.material().isBlank())continue;
            if(attribute==Attribute.STYLE&&v.style()!=null&&!v.style().isBlank())continue;
            return Verdict.UNKNOWN;
        }
        for(var negative:n.negatives()) {
            if(negative.field()==Field.FIT)return Verdict.UNKNOWN;
            if(negative.field()==Field.COLOR) {
                var actual=colors(v.color());if(actual.isEmpty())return Verdict.UNKNOWN;
                for(var value:negative.values()) {
                    var forbidden=colors(value);if(forbidden.isEmpty())return Verdict.UNKNOWN;
                    if(!Collections.disjoint(actual,forbidden))return Verdict.FALSE;
                }
            }
            if(negative.field()==Field.PRODUCT_TYPE)for(String value:negative.values()) {
                var match=typeMatches(ProductType.valueOf(value),v);if(match==Verdict.TRUE)return Verdict.FALSE;if(match==Verdict.UNKNOWN)return Verdict.UNKNOWN;
            }
        }
        var pinnedProduct=n.anchoredVariantProductId()!=null?n.anchoredVariantProductId():n.anchors().size()==1?n.anchors().getFirst():null;
        if(n.anchoredVariantId()!=null&&pinnedProduct==null)return Verdict.UNKNOWN;
        if(n.anchoredVariantId()!=null&&v.productId().equals(pinnedProduct)&&!n.anchoredVariantId().equals(v.variantId()))return Verdict.FALSE;
        return Verdict.TRUE;
    }
    public Verdict typeMatches(ProductType type,Variant v) {
        if(type==ProductType.ANY)return Verdict.TRUE;
        var option=catalog.typeOptions().stream().filter(t->t.code().equals(type.name())).findFirst();
        return option.isEmpty()?Verdict.UNKNOWN:option.get().categorySlugs().contains(v.categorySlug())?Verdict.TRUE:Verdict.FALSE;
    }
    public List<Fact> facts(Variant v) {
        var facts=new ArrayList<Fact>();
        add(facts,v,FactField.CATEGORY,v.categoryName());add(facts,v,FactField.PRICE,v.price().toPlainString());
        add(facts,v,FactField.GENDER,v.gender()==null?null:v.gender().name());add(facts,v,FactField.SIZE,size(v.size()));
        add(facts,v,FactField.COLOR,v.color());add(facts,v,FactField.BRAND,v.brandName());add(facts,v,FactField.MATERIAL,v.material());add(facts,v,FactField.STYLE,v.style());
        return facts;
    }
    private static boolean applies(Need n,Variant v,Field field){var owners=n.anchorConstraintProductIds().isEmpty()?n.anchors():n.anchorConstraintProductIds();return !n.outfit()||!n.anchorScopedFields().contains(field)||owners.contains(v.productId());}
    private void add(List<Fact> facts,Variant v,FactField field,String value) {
        if(value==null||value.isBlank())return;
        String id=UUID.nameUUIDFromBytes((v.variantId()+":"+field+":"+value).getBytes(StandardCharsets.UTF_8)).toString();
        facts.add(new Fact(id,v.productId(),v.variantId(),field,value,SourceKind.VERIFIED_FIELD));
    }
    private Candidate candidate(Variant v,List<Variant> rows,boolean details) {
        var types=new HashSet<ProductType>();
        for(var t:catalog.typeOptions())if(t.categorySlugs().contains(v.categorySlug()))types.add(ProductType.valueOf(t.code()));
        var issued=details?rows:List.of(v);var facts=new ArrayList<Fact>();issued.forEach(p->facts.addAll(facts(p)));
        return new Candidate(display(v,rows),facts,types,v.referenceDescription(),unknowns(state.need(),v),issued.stream().map(p->new Tuple(p.variantId(),size(p.size()),p.color(),p.price())).toList());
    }
    private Variant display(Variant v,List<Variant> rows) {
        boolean pricedVariant=rows.stream().map(Variant::price).distinct().count()>1;
        return new Variant(v.variantId(),v.productId(),v.name(),v.slug(),v.imageUrl(),pricedVariant?v.size():state.need().size()==null||!applies(state.need(),v,Field.SIZE)?null:v.size(),pricedVariant?v.color():state.need().color()==null||!applies(state.need(),v,Field.COLOR)?null:v.color(),v.price(),v.material(),v.avgRating(),v.categorySlug(),v.categoryName(),v.style(),v.gender(),
                rows.stream().map(p->size(p.size())).filter(Objects::nonNull).distinct().sorted().toList(),v.tags(),null,v.totalSold(),rows.stream().map(Variant::color).filter(Objects::nonNull).distinct().sorted().toList(),v.brandName());
    }
    private List<Unknown> unknowns(Need n,Variant v) {
        var result=new ArrayList<Unknown>();
        if(n.fit()!=null||n.negatives().stream().anyMatch(x->x.field()==Field.FIT))result.add(Unknown.FIT_UNVERIFIED);
        if(n.fittingQuestion())result.add(Unknown.SIZE_CHART_MISSING);
        if(!n.requiredAttributes().isEmpty())result.add(Unknown.ATTRIBUTE_UNVERIFIED);
        if(n.color()!=null&&colors(v.color()).isEmpty())result.add(Unknown.COLOR_UNKNOWN);
        return result;
    }
    private Map<UUID,Double> relevance(List<List<Variant>> groups,Search plan) {
        var texts=new HashMap<UUID,String>();
        for(var rows:groups) {
            var v=rows.getFirst();
            texts.put(v.productId()," "+norm(v.name()+" "+v.categoryName()+" "+Objects.toString(v.referenceDescription(),"")+" "+String.join(" ",v.tags())).replaceAll("[^a-z0-9]+"," ").trim()+" ");
        }
        var terms=new LinkedHashSet<String>();
        for(String raw:plan.keywords()) {
            if(raw==null||raw.length()>120)throw invalid();
            String term=norm(raw).replaceAll("[^a-z0-9]+"," ").trim();
            if(!term.isEmpty())terms.add(" "+term+" ");
        }
        var scores=new HashMap<UUID,Double>();
        for(var rows:groups) {
            var v=rows.getFirst();double score=plan.categorySlugs().contains(v.categorySlug())?.5:0;
            if(discoveryRanking.contains(v.productId()))score+=.1;
            for(var requirement:state.need().textRequirements())if(textMatches(requirement,v))score+=2;
            scores.put(v.productId(),score);
        }
        // Inverse document frequency stops generic terms from drowning out a useful feature or phrase.
        for(String term:terms) {
            long frequency=texts.values().stream().filter(text->text.contains(term)).count();
            double weight=Math.log1p((double)groups.size()/(1+frequency));
            texts.forEach((id,text)->{if(text.contains(term))scores.merge(id,weight,Double::sum);});
        }
        return scores;
    }
    private static boolean textMatches(TextRequirement requirement,Variant variant) {
        String text=" "+norm(variant.name()+" "+Objects.toString(variant.referenceDescription(),"")+" "+String.join(" ",variant.tags())).replaceAll("[^a-z0-9]+"," ").trim()+" ";
        return requirement.anyOf().stream().anyMatch(term->text.contains(" "+norm(term).replaceAll("[^a-z0-9]+"," ").trim()+" "))
                &&requirement.noneOf().stream().noneMatch(term->text.contains(" "+norm(term).replaceAll("[^a-z0-9]+"," ").trim()+" "));
    }
    public String referenceText(UUID productId) {
        var candidate=ledger.get(productId);if(candidate==null)return "";
        var v=candidate.variant();String description=candidate.referenceDescription();
        return v.name()+"\n"+(description==null?"":description.substring(0,Math.min(320,description.length())))+"\n"+String.join("\n",v.tags().stream().limit(8).toList());
    }
    private List<Variant> scan(List<UUID> scope) {
        var result=new ArrayList<Variant>();
        for(int offset=0;offset<20000;offset+=200) {
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
            var page=catalog.search(Criteria.empty(),null,scope,200,offset);result.addAll(page);
            if(page.size()<200)return result;
        }
        throw new IllegalStateException("Catalog scan limit exceeded");
    }
    public Map<UUID,Candidate> ledger(){return Collections.unmodifiableMap(ledger);}
    public Map<UUID,Variant> issued(){return Collections.unmodifiableMap(issuedVariants);}
    public boolean searched(){return searched;}
    public boolean detailsRead(){return detailsRead;}
    public boolean overviewRead(){return overviewRead;}
    public boolean hasMoreThan(int selected){return searched&&eligibleProducts>selected;}
    void markReplayedSearch(){searched=true;}
    public boolean exhaustive(){return exhaustive;}
    public ChatContracts.Outcome emptyOutcome(){return emptyOutcome;}
    public State state(){return state;}
    public UUID extremeVariantId(){return extremeVariantId;}
    public static boolean within(BigDecimal value,Bound min,Bound max) {
        return (min==null||value.compareTo(min.amount())>(min.inclusive()?-1:0))&&(max==null||value.compareTo(max.amount())<(max.inclusive()?1:0));
    }
    public static String norm(String value){return Normalizer.normalize(Objects.toString(value,""),Normalizer.Form.NFD).replaceAll("\\p{M}","").replace('đ','d').replace('Đ','D').toLowerCase(Locale.ROOT).trim().replaceAll("\\s+"," ");}
    static String size(String raw) {
        String s=norm(raw).toUpperCase(Locale.ROOT).replaceFirst("^SIZE +","");
        s=switch(s){case "2XL"->"XXL";case "3XL"->"XXXL";default->s;};
        return s.matches("XXS|XS|S|M|L|XL|XXL|XXXL|2XL|3XL|4XL|5XL|[2-4][0-9]|FREE SIZE|BIGSIZE")?s:null;
    }
    static Set<String> colors(String raw) {
        if(raw==null||raw.isBlank())return Set.of();
        var result=new HashSet<String>();
        for(String part:norm(raw).split("[,/&+]| va ")) {
            String c=part.trim();
            c=switch(c){case "white"->"trang";case "black"->"den";case "red"->"do";default->c;};
            if(!Set.of("trang","den","do","xanh","xanh den","xanh navy","navy","xanh duong","xanh la","ghi","xam","hong","vang","nau","be","kem","tim","cam").contains(c))return Set.of();
            result.add(c);
        }
        return result;
    }
    public static class StaleEvidenceException extends IllegalStateException {public StaleEvidenceException(){super("Product evidence changed");}}
}

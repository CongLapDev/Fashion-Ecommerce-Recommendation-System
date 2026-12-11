package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Variant;
import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Pattern;

/** Checks provenance and explicit prices; does not claim to prove the meaning of arbitrary prose. */
final class AiNarrativeGuard {
    private static final Pattern LINK = Pattern.compile("(?i)(https?://|www\\.|javascript:|data:|mailto:|\\]\\(|<[^>]+>|\\b[a-z0-9-]+\\.(com|vn|net|org|io|shop)\\b)");
    private static final Pattern MONEY = Pattern.compile("(?i)([0-9]+(?:[.,][0-9]+)*)\\s*(triệu|trieu|nghìn|nghin|ngàn|ngan|k\\b|₫|đ\\b|vnd\\b|đồng)");
    private static final Pattern SIZE_LABEL = Pattern.compile("(?iu)\\b(?:size|cỡ|co)\\s*[:=-]?\\s*(?:[2-5]XL|XXXS|XXS|XXXL|XXL|XL|XS|S|M|L|[2-4][0-9])\\b|(?-i:\\b(?:[2-5]XL|XXXS|XXS|XXXL|XXL|XL|XS|S|M|L)\\b)");

    static Narrative verify(Narrative narrative, List<Variant> products, Map<String,Fact> facts,
                            Set<String> currentFacts, AiCatalogTools tools, BigDecimal outfitTotal) {
        if(narrative==null)return null;
        String text=narrative.text();
        if(text==null||text.isBlank()||text.length()>1800||LINK.matcher(text).find()
                ||text.chars().anyMatch(c->Character.isISOControl(c)&&c!='\n'&&c!='\t'))throw invalid("UNSAFE_NARRATIVE_TEXT");
        var state=tools.state();
        boolean bodyKnown=state.profiles().stream().filter(p->p.recipient().equals(state.need().recipient())).anyMatch(p->p.heightCm()!=null||p.weightKg()!=null);
        if(bodyKnown&&state.need().size()==null&&SIZE_LABEL.matcher(text).find())throw invalid("BODY_METRICS_DO_NOT_VERIFY_SIZE_USE_CARD_AVAILABILITY_ONLY");
        var ids=new HashSet<UUID>();products.forEach(p->ids.add(p.productId()));
        if(!ids.equals(new HashSet<>(narrative.productIds())))throw invalid("NARRATIVE_MUST_CITE_SELECTED_PRODUCTS");
        for(String id:narrative.factIds()) {
            var fact=facts.get(id);
            if(fact==null||!currentFacts.contains(id)||!ids.contains(fact.productId()))throw invalid("NARRATIVE_FACT_NOT_CURRENT");
        }
        for(var quote:narrative.referenceQuotes()) {
            if(quote==null||!ids.contains(quote.productId())||quote.quote()==null||quote.quote().isBlank()
                    ||!tools.referenceText(quote.productId()).contains(quote.quote()))throw invalid("NARRATIVE_REFERENCE_NOT_ISSUED");
        }
        for(var product:products)if(narrative.factIds().stream().map(facts::get).noneMatch(f->f.productId().equals(product.productId()))
                &&narrative.referenceQuotes().stream().noneMatch(q->q.productId().equals(product.productId())))throw invalid("NARRATIVE_PRODUCT_NEEDS_EVIDENCE");
        var amounts=new TreeSet<BigDecimal>();products.forEach(p->amounts.add(p.price()));
        for(var a:products)for(var b:products)amounts.add(a.price().subtract(b.price()).abs());
        if(outfitTotal!=null)amounts.add(outfitTotal);
        var money=MONEY.matcher(text);
        while(money.find()) {
            String raw=money.group(1),unit=money.group(2).toLowerCase(Locale.ROOT);
            boolean scaled=Set.of("triệu","trieu","nghìn","nghin","ngàn","ngan","k").contains(unit);
            BigDecimal amount;
            try { amount=new BigDecimal(scaled?raw.replace(',','.'):vndNumber(raw)); }
            catch(NumberFormatException error){throw invalid("INVALID_NARRATIVE_PRICE");}
            if(scaled)amount=amount.multiply(new BigDecimal(Set.of("triệu","trieu").contains(unit)?"1000000":"1000"));
            if(!amounts.contains(amount))throw invalid("NARRATIVE_PRICE_NOT_VERIFIED");
        }
        return narrative;
    }
    private static String vndNumber(String raw) {
        int decimal=Math.max(raw.lastIndexOf(','),raw.lastIndexOf('.'));
        if(decimal>=0&&raw.length()-decimal-1<=2)
            return raw.substring(0,decimal).replaceAll("[.,]","")+"."+raw.substring(decimal+1);
        return raw.replaceAll("[.,]","");
    }
    static final class RejectedNarrative extends IllegalStateException {
        RejectedNarrative(String code){super(code);}
    }
    private static RejectedNarrative invalid(String code){return new RejectedNarrative(code);}
    private AiNarrativeGuard() {}
}

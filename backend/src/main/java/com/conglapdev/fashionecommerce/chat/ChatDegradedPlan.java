package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Variant;
import java.math.BigDecimal;
import java.util.*;

/** Bounded DB-only selection. The ordinary fact guard still makes the final decision. */
final class ChatDegradedPlan {
    static Response from(AiCatalogTools tools) {
        var state=tools.state();var need=state.need();
        var variants=tools.ledger().values().stream().map(c->c.variant()).toList();
        List<Variant> selected;
        Outfit outfit=null;
        if(need.outfit()||state.lastIntent()==Intent.OUTFIT) {
            var roles=new LinkedHashSet<ProductType>();need.outfitPieces().forEach(p->roles.add(AiFactGuard.family(p)));
            var anchors=new ArrayList<Variant>();
            for(var id:need.anchors()) {
                var anchor=variants.stream().filter(v->v.productId().equals(id)).findFirst();
                if(anchor.isEmpty())return incomplete();
                anchors.add(anchor.get());roles.add(role(tools,anchor.get()));
            }
            if(roles.isEmpty())roles.add(ProductType.TOP);
            if(roles.size()<2)roles.add(roles.contains(ProductType.TOP)?ProductType.PANTS:roles.contains(ProductType.PANTS)?ProductType.TOP:ProductType.FOOTWEAR);
            int[] budget={1000};
            selected=assemble(tools,variants,new ArrayList<>(roles),0,anchors,budget);
            if(selected==null)return incomplete();
            outfit=new Outfit(selected.stream().map(v->new OutfitItem(v.variantId(),1,role(tools,v))).toList(),need.anchors());
        } else {
            selected=variants.stream().limit(3).toList();
            if(!selected.stream().map(Variant::productId).toList().containsAll(need.anchors()))return incomplete();
        }
        var choices=selected.stream().map(v->new Choice(v.variantId(),List.of(Reason.TYPE_MATCH),
                tools.facts(v).stream().filter(f->f.field()==FactField.PRICE||f.field()==FactField.CATEGORY).map(Fact::id).toList())).toList();
        return new Response(choices,List.of(),outfit,List.of(),List.of(),ChatContracts.Outcome.FOUND,"NONE",List.of(),List.of());
    }
    private static List<Variant> assemble(AiCatalogTools tools,List<Variant> available,List<ProductType> roles,int index,List<Variant> selected,int[] budget) {
        if(--budget[0]<0||selected.size()>5)return null;
        var need=tools.state().need();var sum=selected.stream().map(Variant::price).reduce(BigDecimal.ZERO,BigDecimal::add);
        if(need.outfitMaxPrice()!=null&&(sum.compareTo(need.outfitMaxPrice().amount())>0||!need.outfitMaxPrice().inclusive()&&sum.compareTo(need.outfitMaxPrice().amount())==0))return null;
        if(index==roles.size())return selected.size()>=2&&AiCatalogTools.within(sum,need.outfitMinPrice(),need.outfitMaxPrice())?List.copyOf(selected):null;
        var role=roles.get(index);
        if(selected.stream().anyMatch(v->role(tools,v)==role))return assemble(tools,available,roles,index+1,selected,budget);
        for(var candidate:available) {
            if(selected.stream().anyMatch(v->v.productId().equals(candidate.productId()))||tools.typeMatches(role,candidate)!=AiCatalogTools.Verdict.TRUE)continue;
            var next=new ArrayList<>(selected);next.add(candidate);
            var result=assemble(tools,available,roles,index+1,next,budget);if(result!=null)return result;
        }
        return null;
    }
    private static ProductType role(AiCatalogTools tools,Variant variant) {
        return tools.ledger().get(variant.productId()).confirmedTypes().stream().map(AiFactGuard::family)
                .filter(t->t!=ProductType.ANY&&t!=ProductType.OTHER).sorted().findFirst().orElse(ProductType.OTHER);
    }
    private static Response incomplete() {
        return new Response(List.of(),List.of(),null,List.of(),List.of(Unknown.OUTFIT_INCOMPLETE),ChatContracts.Outcome.INSUFFICIENT_EVIDENCE,"NONE",List.of(),List.of());
    }
}

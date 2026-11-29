package com.conglapdev.fashionecommerce.chat;

import java.math.BigDecimal;
import java.util.*;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Variant;

final class ChatOutfit {
    static boolean valid(UserNeed need, List<Variant> products) {
        if (products.size() < 2) return false;
        var kinds = new HashSet<String>();
        for (var v : products) { kinds.add(ChatProductRelevance.kind(v)); kinds.add(ChatProductRelevance.family(v)); }
        if (need.preferences().outfitPieces().stream().anyMatch(p -> !kinds.contains(p.name()))) return false;
        if (products.stream().map(ChatProductRelevance::kind).distinct().count() < 2) return false;
        if (need.preferences().outfitPieces().isEmpty() && products.stream().map(ChatProductRelevance::family).distinct().count() < 2) return false;
        if (need.preferences().budgetScope() != BudgetScope.OUTFIT_TOTAL) return true;
        BigDecimal sum=products.stream().map(Variant::price).reduce(BigDecimal.ZERO,BigDecimal::add);
        return (need.minPrice()==null||sum.compareTo(need.minPrice())>=0)&&(need.maxPrice()==null||sum.compareTo(need.maxPrice())<=0);
    }
}

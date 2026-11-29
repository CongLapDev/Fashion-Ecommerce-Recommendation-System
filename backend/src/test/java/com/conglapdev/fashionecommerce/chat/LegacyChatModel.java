package com.conglapdev.fashionecommerce.chat;

import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Variant;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Facets;
import java.util.List;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;

public interface LegacyChatModel {
    default Plan plan(Session session, String message) { return plan(session, message, Facets.empty()); }
    Plan plan(Session session, String message, Facets facets);
    default Selection select(Plan plan, List<Variant> candidates) { return select(plan, "", candidates); }
    Selection select(Plan plan, String userMessage, List<Variant> candidates);
    /** Native tool dispatch in the production adapter. Default supports older typed adapters. */
    default ToolStep next(Consultation context) {
        if (context.toolResults().isEmpty() || context.mustBroaden())
            return new ToolStep(ToolName.search_shop_variants, SearchPlan.broad(), List.of(), null);
        Selection selected = select(context.turn(), context.userMessage(), context.candidates());
        var choices = selected.matchedVariantIds().stream().map(id -> new Choice(id, selected.reasonCodes(),
                context.candidates().stream().filter(v -> v.variantId().equals(id)).findFirst()
                        .map(v -> List.of(new MatchedFact(FactField.PRICE, v.price().toPlainString()))).orElse(List.of()))).toList();
        return new ToolStep(ToolName.finish_consultation, null, List.of(),
                new ResponsePlan(choices, List.of(), choices.isEmpty() ? Outcome.NO_EXACT_MATCH : Outcome.FOUND,
                        QuestionCode.NONE, List.of()));
    }
}

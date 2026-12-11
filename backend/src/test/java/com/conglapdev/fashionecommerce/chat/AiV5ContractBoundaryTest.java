package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.AiChatTypes.*;
import static org.assertj.core.api.Assertions.*;

import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AiV5ContractBoundaryTest {
    @ParameterizedTest
    @ValueSource(strings = {"fittingQuestion", "inclusive"})
    void removedModelFieldsAreRejectedAndCannotBypassSourcedUpdates(String field) {
        var fixture = new AiV5Fixture();
        var patch = new Patch(0, Intent.SEARCH, Operation.NEW_SEARCH, null,
                List.of(fixture.set(Field.PRODUCT_TYPE, "SHIRT", "fixture")), List.of(), null, List.of(), "NONE");
        ObjectNode malformed = fixture.json.valueToTree(patch);
        if (field.equals("fittingQuestion")) malformed.put(field, true);
        else ((ObjectNode) malformed.path("updates").get(0)).put(field, true);

        var calls = new AtomicInteger();
        var feedback = new ArrayList<String>();
        var evidence = fixture.searched(fixture.need("productType", ProductType.SHIRT));
        ChatModel model = (input, cancelled, deadline) -> new ChatModel.NativeTurn() {
            public List<ChatModel.Call> next(List<String> allowed) {
                int step = calls.incrementAndGet();
                return List.of(switch (step) {
                    case 1 -> new ChatModel.Call("bad", "understand_turn", malformed);
                    case 2 -> new ChatModel.Call("fixed", "understand_turn", fixture.json.valueToTree(patch));
                    case 3 -> new ChatModel.Call("read", "search_products", fixture.json.valueToTree(new Search(List.of(), List.of(), null)));
                    default -> new ChatModel.Call("finish", "finish_consultation", fixture.json.valueToTree(fixture.response(evidence, "shirt")));
                });
            }
            public void respond(ChatModel.Call call, Object result) { feedback.add(result.toString()); }
            public int remainingGenerations() { return 5 - calls.get(); }
        };
        var engine = new ChatService(model, fixture.catalog, fixture.inventory, (user, session) -> List.of(),
                new AiNeedReducer(fixture.json), new AiFactGuard(), new AiVerifiedRenderer(), fixture.json);
        var answer = engine.answer(null, fixture.request(), ChatContracts.Session.empty(), status -> {}, () -> false);

        assertThat(feedback).anyMatch(value -> value.contains("INVALID_NEED_PATCH") && value.contains("INVALID_STRUCTURED_ARGUMENTS"));
        assertThat(answer.session().aiState().need().fittingQuestion()).isFalse();
        assertThat(answer.result().products()).hasSize(1);
        assertThat(calls.get()).isEqualTo(4);
    }

    @Test
    void outsideCatalogOutcomeIsNotRewrittenAsAnUnsuccessfulShopSearch() {
        var fixture = new AiV5Fixture();
        var state = new State(5, 1, Need.empty("SELF"), List.of(), List.of(), List.of(), List.of(), "NONE", Intent.OUTSIDE_CATALOG);
        var tools = new AiCatalogTools(fixture.catalog, fixture.inventory, state, List.of());
        var verified = new AiFactGuard().verify(ChatService.emptyResponse(ChatContracts.Outcome.NOT_CARRIED, "NONE"), tools);
        var result = new AiVerifiedRenderer().render(fixture.request(), verified);
        assertThat(result.outcome()).isEqualTo(ChatContracts.Outcome.NOT_CARRIED);
        assertThat(result.products()).isEmpty();
        assertThat(tools.searched()).isFalse();
    }
}

package com.conglapdev.fashionecommerce.chat;

import static org.assertj.core.api.Assertions.*;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;
import static com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class ChatV4StateTest {
    @Test void thousandsSeparatorsAndHalfMillionAmountsKeepTheirActualValue() {
        for (String text : List.of("tìm áo nam dưới 500.000 đồng", "tìm áo nam dưới 500,000 vnd", "tìm áo nam dưới 500k")) {
            var result = ChatConversationState.resolveNeed(Session.empty(), proposal(Criteria.empty(), Preferences.empty()), text, Facets.empty());
            assertThat(result.plan().criteria().maxPrice()).isEqualByComparingTo("499999.99");
        }
        var million = ChatConversationState.resolveNeed(Session.empty(), proposal(Criteria.empty(), Preferences.empty()), "áo nam trên 1.000.000 đồng", Facets.empty());
        assertThat(million.plan().criteria().minPrice()).isEqualByComparingTo("1000000.01");
        var half = ChatConversationState.resolveNeed(Session.empty(), proposal(Criteria.empty(), Preferences.empty()), "áo nam dưới 1 triệu rưỡi", Facets.empty());
        assertThat(half.plan().criteria().maxPrice()).isEqualByComparingTo("1499999.99");
    }
    private Plan proposal(Criteria criteria, Preferences prefs, ClearField... clear) {
        return new Plan(ResponseType.SEARCH, criteria, List.of(), QuestionCode.NONE, TurnIntent.REFINE,
                List.of(clear), BodyProfile.empty(), null, prefs);
    }
    @Test void recipientSwitchNeverCarriesSomeoneElsesMeasurementsAndSelfRestoresOwnProfile() {
        var c = new Criteria("áo", "L", "Đen", null, null, null, Gender.MALE, List.of(), List.of(), List.of(), Purpose.WORK);
        var own = UserNeed.from(c, new BodyProfile(175.0, 70.0), true).withPreferences(Preferences.empty());
        var memory = new ConversationMemory(List.of(new SavedView(own, List.of(UUID.randomUUID()), "áo nam")), List.of(), false);
        var state = new Session(c, List.of(), List.of(), List.of(), own.bodyProfile(), true, List.of(), QuestionCode.NONE, "áo nam", own, memory);
        var partner = ChatV4State.prepare(state, proposal(Criteria.empty(), Preferences.empty()), "tìm váy cho bạn gái 1m60");
        assertThat(partner.previous().bodyProfile()).isEqualTo(BodyProfile.empty());
        assertThat(partner.previous().criteria().gender()).isEqualTo(Gender.FEMALE);
        assertThat(partner.previous().criteria().size()).isNull();
        var partnerNeed = UserNeed.from(partner.previous().criteria(), new BodyProfile(160.0, null), true).withPreferences(partner.proposal().preferences());
        var partnerState = new Session(partnerNeed.criteria(), List.of(), List.of(), List.of(), partnerNeed.bodyProfile(), true,
                List.of(), QuestionCode.NONE, "váy", partnerNeed, memory);
        var restored = ChatV4State.prepare(partnerState, proposal(Criteria.empty(), Preferences.empty()), "cho mình");
        assertThat(restored.previous().bodyProfile()).isEqualTo(own.bodyProfile());
        assertThat(restored.previous().criteria().gender()).isEqualTo(Gender.MALE);
    }
    @Test void negatedColorDoesNotBecomePositiveButExplicitContradictionIsPreserved() {
        var c = new Criteria(null, null, "Trắng", null, null, null);
        assertThat(ChatV4State.prepare(Session.empty(), proposal(c, Preferences.empty()), "áo nữ tránh màu trắng")
                .proposal().criteria().color()).isNull();
        assertThat(ChatV4State.prepare(Session.empty(), proposal(c, Preferences.empty()), "áo màu trắng nhưng tránh màu trắng")
                .proposal().criteria().color()).isEqualTo("Trắng");
    }
    @Test void explicitBodyClearAndNewWeatherAreAppliedWithoutDroppingNewValues() {
        var previous = new Session(Criteria.empty(), List.of(), List.of(), List.of(), new BodyProfile(175.0, 70.0), true,
                List.of(), QuestionCode.NONE, "áo");
        var prefs = new Preferences(Weather.HOT, null, List.of(), null, false, null);
        var result = ChatConversationState.resolveNeed(previous, proposal(Criteria.empty(), prefs, ClearField.BODY_PROFILE, ClearField.WEATHER),
                "bỏ số đo, chọn đồ mùa hè", Facets.empty());
        assertThat(result.plan().bodyProfile()).isEqualTo(BodyProfile.empty());
        assertThat(result.plan().preferences().seasonOrWeather()).isEqualTo(Weather.HOT);
    }
    @Test void modelPreferencePayloadIsBounded() {
        assertThatThrownBy(() -> new Preferences(null, null, Collections.nCopies(21, "SLIM"), null, false, null))
                .isInstanceOf(IllegalArgumentException.class);
    }
    @Test void plannerClearQueryCannotEraseTheExplicitProductFamily() {
        var c = new Criteria("áo", null, null, null, null, null, Gender.FEMALE, List.of(), List.of(), List.of(), Purpose.WORK);
        var p = new Plan(ResponseType.SEARCH, c, List.of(), QuestionCode.NONE, TurnIntent.NEW_SEARCH,
                List.of(ClearField.QUERY), BodyProfile.empty(), "ao");
        var resolved = ChatConversationState.resolveNeed(Session.empty(), p, "Mình cần áo nữ mặc ở văn phòng", Facets.empty());
        assertThat(resolved.plan().productType()).isEqualTo("áo");
    }
}

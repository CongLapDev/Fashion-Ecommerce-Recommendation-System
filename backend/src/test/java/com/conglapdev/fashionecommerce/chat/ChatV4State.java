package com.conglapdev.fashionecommerce.chat;

import java.util.*;
import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.*;

/** Merges semantic preferences separately from an ephemeral retrieval plan. */
final class ChatV4State {
    record Prepared(Session previous, Plan proposal) {}
    static Prepared prepare(Session previous, Plan proposal, String message) {
        String text = ChatConversationState.fold(message);
        var old = previous.userNeed().preferences();
        var delta = proposal.preferences();
        Recipient person = recipient(text, delta.recipient());
        boolean changed = person != null && person != old.person();
        boolean refinement = previous.pendingQuestion() == QuestionCode.ASK_GENDER && text.matches(".*\\b(nam|nu|tat ca|unisex)\\b.*")
                || text.matches("^(?:(?:cho|minh|toi|nam|nu|cao|nang|kg|cm|m|\\d|\\s|[.,])+)$")
                || text.matches("^(khong|tranh|tru|mau|size|doi mau|doi size)\\b.*") && !text.contains("tim ");
        TurnIntent intent = refinement && !changed ? TurnIntent.REFINE : proposal.turnIntent();
        boolean fresh = changed || intent == TurnIntent.NEW_SEARCH || text.matches("^(?:toi muon |minh muon )?tim .*");
        Weather weather = delta.seasonOrWeather();
        if (text.matches(".*\\b(mua dong|mua ret|troi lanh|giu am|ao am|thoi tiet lanh)\\b.*")) weather = Weather.COLD;
        if (text.matches(".*\\b(mua he|troi nong|mac mat|mua nong|thoang mat)\\b.*")) weather = Weather.HOT;
        if (weather == null && !fresh && !proposal.clearFields().contains(ClearField.WEATHER)) weather = old.seasonOrWeather();
        String style = delta.fitOrStylePreference() == null ? fresh || proposal.clearFields().contains(ClearField.STYLE_PREFERENCE) ? null : old.fitOrStylePreference() : delta.fitOrStylePreference();
        if (text.matches(".*\\b(form rong|dang rong|oversize|rong rai)\\b.*")) style = "LOOSE";
        var negative = new LinkedHashSet<String>(fresh || proposal.clearFields().contains(ClearField.NEGATIVES) ? List.of() : old.negativeConstraints());
        negative.addAll(delta.negativeConstraints());
        if (text.matches(".*\\b(khong bo|khong om|tranh dang om|khong slim)\\b.*")) negative.add("SLIM");
        if (text.matches(".*\\b(khong ba lo|khong sat nach|khong tank)\\b.*")) negative.add("TANK");
        for (String color : List.of("trang", "den", "do", "xanh", "hong", "vang"))
            if (text.matches(".*\\b(?:tranh|khong lay|khong thich|khong mau|tru)(?: mau)? " + color + "\\b.*")) negative.add("COLOR:" + color);
        boolean fitting = delta.fittingQuestion() || text.matches(".*\\b(vua khong|co vua|size nao|chon size|mac size|tu van size|do vua|bang size)\\b.*");
        var scope = delta.budgetScope() != null ? delta.budgetScope() : !fresh ? old.budgetScope() : null;
        if (text.matches(".*\\b(ca bo|tong ngan sach|ca set|nguyen bo)\\b.*")) scope = BudgetScope.OUTFIT_TOTAL;
        var pieces = new LinkedHashSet<Piece>(fresh ? List.of() : old.outfitPieces());
        pieces.addAll(delta.outfitPieces());
        if (proposal.responseType() == ResponseType.OUTFIT || text.contains("phoi")) {
            String previousType = ChatConversationState.fold(previous.userNeed().productType());
            if (previousType.startsWith("ao")) pieces.add(Piece.TOP);
            if (previousType.equals("vay") || previousType.equals("dam")) pieces.add(Piece.DRESS);
            if (text.contains("quan")) pieces.add(Piece.PANTS);
            if (text.contains("chan vay")) pieces.add(Piece.SKIRT);
            if (text.contains("khoac")) pieces.add(Piece.JACKET);
            if (text.contains("giay") || text.contains("dep")) pieces.add(Piece.SHOES);
            if (pieces.isEmpty()) { pieces.add(Piece.TOP); pieces.add(Piece.PANTS); }
        }
        var prefs = new Preferences(weather, style, List.copyOf(negative), person == null ? old.person() : person, fitting, scope, List.copyOf(pieces));
        Session base = previous;
        if (changed) {
            var saved = previous.memory().views().stream().filter(v -> v.need().preferences().person() == person)
                    .reduce((a,b) -> b).map(SavedView::need).orElse(null);
            var profile = saved == null ? BodyProfile.empty() : saved.bodyProfile();
            var c = previous.criteria();
            Gender gender = switch (person) {
                case BOYFRIEND, FATHER -> Gender.MALE;
                case GIRLFRIEND, MOTHER -> Gender.FEMALE;
                default -> saved == null ? null : saved.criteria().gender();
            };
            var reset = new Criteria(c.query(), null, null, null, null, null, gender, List.of(), List.of(), List.of(), null);
            base = new Session(reset, previous.messages(), List.of(), previous.actions(), profile, gender != null,
                    List.of(), QuestionCode.NONE, "", null, previous.memory());
        }
        var c = proposal.criteria();
        // Negated colors belong to exclusions, never to the positive color filter.
        String color = c.color();
        String positive = text.replaceAll("\\b(?:tranh|khong lay|khong thich|khong mau|tru)(?: mau)? (?:trang|den|do|xanh|hong|vang)\\b", "");
        if (color != null && !positive.matches(".*\\b" + java.util.regex.Pattern.quote(ChatConversationState.fold(color)) + "\\b.*")
                && prefs.negativeConstraints().stream().anyMatch(n -> n.equalsIgnoreCase("COLOR:" + ChatConversationState.fold(c.color())))) color = null;
        var criteria = new Criteria(c.query(), c.size(), color, c.brand(), c.minPrice(), c.maxPrice(), c.gender(), c.categorySlugs(), c.styles(), c.excludedProductIds(), c.purpose());
        return new Prepared(base, new Plan(proposal.responseType(), criteria, proposal.adviceCodes(), proposal.questionCode(),
                changed ? TurnIntent.NEW_SEARCH : intent, proposal.clearFields(), proposal.bodyProfile(), proposal.productType(), prefs));
    }
    private static Recipient recipient(String text, Recipient model) {
        if (text.matches(".*\\b(cho ban gai|cho vo)\\b.*")) return Recipient.GIRLFRIEND;
        if (text.matches(".*\\b(cho ban trai|cho chong)\\b.*")) return Recipient.BOYFRIEND;
        if (text.matches(".*\\b(cho bo|cho ba|cho cha)\\b.*")) return Recipient.FATHER;
        if (text.matches(".*\\b(cho me|cho ma)\\b.*")) return Recipient.MOTHER;
        if (text.matches(".*\\b(cho minh|cho toi|ban than)\\b.*")) return Recipient.SELF;
        return model;
    }
}

package com.conglapdev.fashionecommerce.chat;

import static com.conglapdev.fashionecommerce.chat.ChatContracts.*;
import com.conglapdev.fashionecommerce.shared.read.ChatCatalogReader.Criteria;
import java.util.List;

final class ChatTurnRouter {
    static ResponseType route(String message) {
        String t = ChatConversationState.fold(message);
        if (t.matches(".*\\b(link|mua o|mua tren|tim tren|sang|o ngoai)\\b.*\\b(shopee|zara|uniqlo|lazada|tiki|cua hang khac)\\b.*")
                || t.matches(".*https?://.*")) return ResponseType.EXTERNAL_REQUEST;
        if (t.matches(".*\\b(quay lai|xem lai cac mau|mau luc nay|cac mau truoc)\\b.*") && !t.contains("so sanh")) return ResponseType.RESTORE;
        if (t.matches(".*\\b(so sanh|khac nhau|mau nao re hon)\\b.*")) return ResponseType.COMPARE;
        if (t.matches(".*\\b(shop|cua hang|ben minh|o day)\\b.*\\b(ban gi|nhung loai|loai do nao|co do gi|mat hang nao|chuyen ban|co ban gi)\\b.*")
                || t.matches(".*\\b(gioi thieu|cho xem)\\b.*\\b(cac loai hang|do shop dang co|nhom quan ao)\\b.*")) return ResponseType.STORE_OVERVIEW;
        if (t.matches(".*\\b(laptop|dien thoai|iphone|may tinh|dien tu|vai may|vai cuon|vai de may)\\b.*")
                || t.matches(".*\\b(ban|mua) vai\\b.*") && !t.matches(".*\\b(ao|quan|vay|dam) vai\\b.*")) return ResponseType.OUTSIDE_CATALOG;
        if (t.matches(".*\\b(phoi do|phoi cung|phoi voi|ca set|ca bo|nguyen bo)\\b.*")) return ResponseType.OUTFIT;
        if (t.matches(".*\\b(co ban|ban .*khong|shop co|cua hang co)\\b.*")) return ResponseType.AVAILABILITY_CHECK;
        return null;
    }
    static Plan direct(ResponseType type) {
        return new Plan(type, Criteria.empty(), List.of(), QuestionCode.NONE);
    }
    static String outsideLabel(String message) {
        String t = ChatConversationState.fold(message);
        if (t.contains("vai")) return "vải may mặc";
        if (t.contains("laptop") || t.contains("may tinh")) return "máy tính/laptop";
        if (t.contains("dien thoai") || t.contains("iphone")) return "điện thoại";
        return "đồ điện tử";
    }
}

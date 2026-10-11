# 03 — Sơ đồ phụ thuộc giữa các module

> **Diagram:** [`03-modular-monolith.puml`](../diagrams/architecture/03-modular-monolith.puml)
> **Tham chiếu:** [mo-ta-do-an.md §9](../mo-ta-do-an.md) · [detailed_design.md](../detailed_design.md)

---

## Mô tả

Diagram liệt kê tất cả **11 domain modules** + **1 shared module** và dependency (gọi nhau) giữa chúng. Đây là phần quan trọng nhất trong kiểm tra kiến trúc: đảm bảo **không có circular dependency** (vòng lặp) và mỗi module có trách nhiệm rõ ràng.

---

## Danh sách modules

| # | Module | Responsibility | Entity chính (DB) |
|---|--------|---------------|-------------------|
| 1 | **Auth** | Register, email verification link, login gate, Google login, JWT, Refresh Token, Forgot/Reset Password, cleanup unverified account sau 7 ngày | `refresh_tokens`, `email_verification_tokens`, `password_reset_tokens` |
| 2 | **User** | Account/Profile/Role CRUD, Address CRUD, ghi behavior event và implement idempotent `GuestEventMergePort` | `users`, `roles`, `user_roles`, `addresses`, `user_events` |
| 3 | **Catalog** | Product, Category, Brand, Tag, Variant, Image CRUD + Search (tsvector) | `products`, `categories`, `brands`, `tags`, `product_variants`, `product_images` |
| 4 | **Cart** | Cart CRUD, Wishlist CRUD, Move Wishlist → Cart | `carts`, `cart_items`, `wishlist_items` |
| 5 | **Inventory** | Stock management, Pessimistic Locking (`SELECT FOR UPDATE`) | `inventory` |
| 6 | **Order** | Checkout flow (atomic transaction), State machine, Cancel, Status history | `orders`, `order_items`, `order_status_history` |
| 7 | **Payment** | ZaloPay sandbox: tạo payment, verify webhook, query reconciliation dự phòng, theo dõi transaction | `payment_transactions` |
| 8 | **Promotion** | Validate và áp dụng coupon loại PERCENTAGE/FIXED_AMOUNT | `coupons` |
| 9 | **Review** | Create review (PENDING), Admin moderate (SYNC — rating aggregation trong cùng transaction), notification | `reviews` |
| 10 | **Recommendation** | Engine hai tầng theo [đặc tả chuẩn](09-two-tier-recommendation-engine.md): batch candidate cache, online hard-filter/session/diversity. Đọc behavior, stock và purchase history qua read port; không truy cập repository module khác | `user_preference_snapshots`, `recommendation_logs` |
| 11 | **Notification** | Gửi email thật qua Brevo SMTP và lưu thông báo in-app; mail nghiệp vụ chỉ gửi tới email đã xác minh | `notifications` |
| 12 | **Shared** | GlobalExceptionHandler, ApiResponse, PageResponse, Constants, DTOs và cross-module ports như `PaymentCallbackHandler` | _(không có table riêng)_ |

---

## Bảng dependency chi tiết

```
Module A        → depends on Module B       | Lý do
─────────────────────────────────────────────────────────────────────
Auth            → User                      | lookup user by email (authenticate)
Auth            → Notification              | publish verification/reset/password-changed email event (async)
Catalog         → (không gọi domain module nào)  | leaf module, chỉ gọi infrastructure (DB, Redis)
Cart            → User                      | xác minh chủ sở hữu cart
Cart            → Catalog                   | lấy thông tin product/variant để hiển thị và validation
Cart            → Inventory                 | kiểm tra tồn kho khả dụng trước khi thêm/cập nhật
Inventory       → Catalog                   | tra cứu variant để lấy SKU và giá
Order           → User                      | lấy thông tin user và địa chỉ cho order snapshot
Order           → Cart                      | đọc cart item, tạo `order_items`, rồi xóa cart
Order           → Inventory                 | giữ trước tồn kho khi checkout, hoàn trả khi hủy
Order           → Catalog                   | lấy product snapshot gồm tên, ảnh và giá tại thời điểm đặt
Order           → Promotion                 | validate coupon và tính discount
Order           → Payment                   | khởi tạo ZaloPay khi `paymentMethod = ZALOPAY`
Order           → Notification              | publish các event tạo đơn, đổi trạng thái và hoàn tất thanh toán
Order           → Recommendation            | publish `payment.completed` để ghi behavior logging (async)
Payment         → Order                     | gọi đồng bộ `PaymentCallbackHandler` sau khi xác minh kết quả webhook/query
Promotion       → Catalog                   | validate coupon theo category
Review          → User                      | lấy thông tin người đánh giá
Review          → Catalog                   | tra cứu product và cập nhật `avg_rating`, `review_count` (SYNC, cùng transaction)
Review          → Notification              | thông báo cho Admin về review mới đang chờ duyệt
Recommendation  → Catalog                   | đọc product để scoring và candidate generation
Recommendation  → User                      | dùng `UserBehaviorReader` (read port) và PreferenceSnapshot
Recommendation  → Inventory                 | dùng `InventoryAvailabilityReader` để lọc stock bằng một batch query
Recommendation  → Order                     | dùng `OrderPurchaseReader` chỉ để resolve item của PURCHASE message
```

---

## Đồ thị phụ thuộc theo phân cấp

```
                        ┌──────────────┐
                        │   Shared     │  ← tất cả modules đều depend vào Shared
                        └──────────────┘
                               ↑
         ┌─────────────────────┼─────────────────────┐
         │                     │                     │
    ┌────┴─────┐        ┌──────┴──────┐        ┌────┴──────┐
    │ Auth     │        │  User       │        │ Catalog   │
    │          │        │             │        │ (leaf)    │
    └──┬───┬───┘        └──────┬──────┘        └──┬───┬───┘
       │   │                   │                  │   │
       │   │ ┌─────────────────┼──────────────────┘   │
       │   │ │                 │                      │
       ▼   ▼ ▼                 ▼                      │
     User Notif               Notif                   │
                                                   │
    ┌───────────────────────────────────────────────┘
    │
    ├─── Cart ──→ User, Catalog, Inventory
    ├─── Inventory ──→ Catalog
    ├─── Order ──→ User, Cart, Inventory, Catalog, Promotion, Payment; async → Notification, Recommendation
    ├─── Payment ──→ PaymentCallbackHandler (Shared port, Order implementation)
    ├─── Promotion ──→ Catalog
    ├─── Review ──→ User, Catalog, Notification
    └─── Recommendation ──→ Catalog, User, Inventory, Order (chỉ read ports)
```

---

## Phân tích circular dependency

### Kết quả: ✅ Không có circular dependency ở cấp module

**Phân tích Payment ↔ Order:**

- `Order → Payment` **[SYNC]**: CheckoutService gọi PaymentService để tạo giao dịch ZaloPay và nhận `paymentUrl` trước khi trả response.
- `Payment → Order` **[SYNC, in-process]**: Khi webhook đã được verify (hoặc query reconciliation có kết quả), Payment gọi `PaymentCallbackHandler` để Order cập nhật `payment_status` ngay trong request xử lý kết quả.
- `Order → RabbitMQ` **[ASYNC, post-update]**: Sau khi cập nhật Order thành công, Order publish `payment.completed`; Notification và Recommendation logging tiêu thụ side effect này. Event không được dùng để cập nhật Order lần thứ hai.

→ **Dependency Inversion Pattern:** contract `PaymentCallbackHandler` nằm trong Shared contracts và được Order implement. Payment chỉ phụ thuộc contract, không import `OrderService` hay repository của Order.
→ Hai chiều gọi tồn tại ở runtime nhưng **không tạo circular dependency khi biên dịch package/module**.

**Recommendation → Inventory/Order:** đây là dependency đọc một chiều. Hai port do module sở hữu dữ liệu cung cấp, chỉ trả projection tối thiểu và không gọi ngược Recommendation. Order vẫn chỉ phát event async; Recommendation không mutation Order/Inventory, nên không tạo vòng mới.

---

## Phân loại SYNC vs ASYNC — Bảng chi tiết

```
Order → Module        | Loại    | Lý do
──────────────────────────────────────────────────────────────────────
User                  | SYNC    | Cần thông tin user và địa chỉ để tạo order snapshot
Cart                  | SYNC    | Đọc cart item → tạo `order_items` → xóa cart
Inventory             | SYNC    | Giữ trước tồn kho bằng SELECT FOR UPDATE, bắt buộc xử lý đồng bộ
Catalog               | SYNC    | Lấy product snapshot gồm tên, ảnh và giá tại thời điểm đặt
Promotion             | SYNC    | Validate coupon và tính discount trước khi tạo order
Payment               | SYNC    | Khởi tạo ZaloPay; cần redirect URL ngay
Notification          | ASYNC   | Publish `order.created`, `order.status.changed`, `payment.completed` lên RabbitMQ mà không chặn core transaction
Recommendation        | ASYNC   | Consume `payment.completed` để ghi nhận hành vi sau thanh toán
```

> **Pattern:** Sync dùng khi core state phải đúng ngay; async chỉ chạy sau commit/update thành công cho email, notification và behavior logging.

---

## UserBehaviorReader — Read Port Pattern

**Vấn đề:** Recommendation Module cần đọc dữ liệu `user_events` để tính snapshot và sinh candidate. Nếu query trực tiếp bảng `user_events` (thuộc User Module theo bảng phân công), Recommendation sẽ vi phạm module boundary — đọc data của module khác mà không qua interface.

**Giải pháp: Read Port (Dependency Inversion)**

User Module khai báo và implement interface `UserBehaviorReader`:

```java
// User Module — khai báo read port
public interface UserBehaviorReader {
    List<UserEvent> getUserRecentEvents(UUID userId, int limit);
    List<UserEvent> getSessionEvents(String sessionId, int limit);
    Map<String, Long> getEventCountsByType(UUID userId, int days);
}

// User Module — implement
@Component
public class UserBehaviorReaderImpl implements UserBehaviorReader {
    private final UserEventRepository eventRepo;

    @Override
    public List<UserEvent> getUserRecentEvents(UUID userId, int limit) {
        return eventRepo.findRecentByUserId(userId, limit);
    }
    // ...
}
```

```java
// Recommendation Module — inject read port (KHÔNG inject Repository)
@Service
public class CandidateGenerator {
    private final UserBehaviorReader behaviorReader; // interface từ User Module

    public Set<ProductCandidate> generateCandidates(PreferenceDTO pref) {
        List<UserEvent> recent = behaviorReader.getUserRecentEvents(pref.getUserId(), 50);
        // ...
    }
}
```

→ Recommendation **KHÔNG** import hoặc query trực tiếp bảng `user_events`. Snapshot và dữ liệu scoring chỉ đọc behavior thông qua `UserBehaviorReader`; `recommendation_logs` không được đọc cho các bước này.

---

## Effective Sync Dependency Count — by module

| Module | Tổng deps | Sync | Async | Sync count |
|--------|-----------|------|-------|------------|
| **Shared** | 0 | 0 | 0 | **0** ✅ |
| **Catalog** | 0 | 0 | 0 | **0** ✅ |
| **Notification** | 0 | 0 | 0 | **0** ✅ |
| **Inventory** | 1 | 1 (Catalog) | 0 | **1** ✅ |
| **Promotion** | 1 | 1 (Catalog) | 0 | **1** ✅ |
| **User** | 1 | 0 | 1 (Notification) | **0** ✅ |
| **Auth** | 2 | 1 (User) | 1 (Notification) | **1** ✅ |
| **Cart** | 3 | 3 (User, Catalog, Inventory) | 0 | **3** ✅ |
| **Review** | 3 | 2 (User, Catalog) | 1 (Notification) | **2** ✅ |
| **Recommendation** | 4 | 4 (Catalog, User, Inventory, Order qua read ports) | 0 | **4** ✅ |
| **Payment** | 1 | 1 (Order qua Shared port) | 0 | **1** ✅ |
| **Order** | 8 | **6** | 2 (Notification, Recommendation) | **6** (accepted trade-off) |

> **Số lời gọi sync của Order = 6** — Vẫn cao hơn ngưỡng 4-5, nhưng **đã giảm từ 7** bằng cách chuyển Notification sang async. Checkout vốn cần nhiều lời gọi sync vì phải có kết quả ngay trước khi commit transaction. Đây là mức **chấp nhận được** cho luồng checkout trong monolith và cần được theo dõi nếu module tiếp tục phát triển.

---

## Kiểm tra antipatterns (cập nhật)

| Antipattern | Kết quả | Ghi chú |
|-------------|---------|---------|
| **Circular Dependency** | ✅ Không có ở compile-time | Payment gọi Order đồng bộ qua Shared port; không import Order implementation |
| **God Module** | Accepted trade-off: Order (6 sync + 1 async) | Sync count = 6, cao hơn ngưỡng 4-5 nhưng hợp lý cho Checkout; chỉ xem xét lại nếu phạm vi tăng |
| **Dependency Inversion Violation** | ✅ OK | Payment inject `PaymentCallbackHandler` từ Shared contracts; Order cung cấp implementation |
| **Missing Module** | ✅ Không thiếu | Tất cả 29 tables đều có module tương ứng |
| **Shared Module Poisoning** | ✅ OK | Shared chỉ chứa DTO/response/exception — không chứa business logic |

---

## Quyết định đã chốt

> Tất cả 4 điểm đã được xác nhận và áp dụng vào thiết kế.

| # | Vấn đề | Trạng thái |
|---|--------|-----------|
| 1 | **Payment → Order callback** | ✅ Payment gọi `PaymentCallbackHandler` SYNC để cập nhật Order; sau đó Order phát `payment.completed` ASYNC cho side effect. |
| 2 | **Review → Notification** | ✅ Async — Review publish `review.created` event → RabbitMQ → NotificationConsumer. |
| 3 | **Recommendation cache lifecycle** | ✅ Candidate cache TTL 7 giờ cho batch 6 giờ; Admin/PURCHASE recompute và ghi đè; cache miss có single-flight. |
| 4 | **Cart → Inventory double-check** | ✅ Đúng design — optimistic check ở cart, pessimistic lock ở checkout. |

---

*Phiên bản tài liệu: 1.2 — 2026-10-12*

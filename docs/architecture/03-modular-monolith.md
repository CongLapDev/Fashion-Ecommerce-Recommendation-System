# 03 — Module Dependency Diagram

> **Diagram:** [`03-modular-monolith.puml`](../diagrams/architecture/03-modular-monolith.puml)
> **Tham chiếu:** [mo-ta-do-an.md §9](../mo-ta-do-an.md) · [detailed_design.md](../detailed_design.md)

---

## Mô tả

Diagram liệt kê tất cả **11 domain modules** + **1 shared module** và dependency (gọi nhau) giữa chúng. Đây là phần quan trọng nhất trong kiểm tra kiến trúc: đảm bảo **không có circular dependency** (vòng lặp) và mỗi module có trách nhiệm rõ ràng.

---

## Danh sách modules

| # | Module | Responsibility | Entity chính (DB) |
|---|--------|---------------|-------------------|
| 1 | **Auth** | Register, Login (email + Google), JWT, Refresh Token, Forgot/Reset Password | `users`, `roles`, `refresh_tokens`, `password_reset_tokens` |
| 2 | **User** | Profile CRUD, Address CRUD, merge session events (synchronous) | `users`, `addresses` |
| 3 | **Catalog** | Product, Category, Brand, Tag, Variant, Image CRUD + Search (tsvector) | `products`, `categories`, `brands`, `tags`, `product_variants`, `product_images` |
| 4 | **Cart** | Cart CRUD, Wishlist CRUD, Move Wishlist → Cart | `carts`, `cart_items`, `wishlist_items` |
| 5 | **Inventory** | Stock management, Pessimistic Locking (`SELECT FOR UPDATE`) | `inventory` |
| 6 | **Order** | Checkout flow (atomic transaction), State machine, Cancel, Status history | `orders`, `order_items`, `order_status_history` |
| 7 | **Payment** | ZaloPay sandbox — create order, query status, track transactions | `payment_transactions` |
| 8 | **Promotion** | Coupon validate + apply, PERCENTAGE / FIXED_AMOUNT | `coupons` |
| 9 | **Review** | Create review (PENDING), Admin moderate (SYNC — rating aggregation trong cùng transaction), notification | `reviews` |
| 10 | **Recommendation** | Preference scoring, fallback chain. Đọc user_events qua **UserBehaviorReader** interface (read port do User Module cung cấp) | `user_preference_snapshots`, `recommendation_logs` |
| 11 | **Notification** | In-app notification (DB-based), read/unread tracking | `notifications` |
| 12 | **Shared** | GlobalExceptionHandler, ApiResponse, PageResponse, Constants, DTOs | _(không có table riêng)_ |

---

## Bảng dependency chi tiết

```
Module A        → depends on Module B       | Lý do
─────────────────────────────────────────────────────────────────────
Auth            → User                      | lookup user by email (authenticate)
Auth            → Notification              | send password-changed email (async)
User            → Notification              | send password-reset email (async)
Catalog         → (không gọi domain module nào)  | leaf module — chỉ gọi infrastructure (DB, Redis)
Cart            → User                      | cart belongs to user
Cart            → Catalog                   | get product/variant info for display + validation
Cart            → Inventory                 | check available stock before add/update
Inventory       → Catalog                   | variant lookup (get SKU, price)
Order           → User                      | get user info + addresses for order snapshot
Order           → Cart                      | read cart items → create order_items → clear cart
Order           → Inventory                 | reserve stock on checkout, release on cancel
Order           → Catalog                   | product snapshots (name, image, price at order time)
Order           → Promotion                 | validate coupon + calculate discount
Order           → Payment                   | initiate ZaloPay when paymentMethod = ZALOPAY
Order           → Notification              | send order-created/status-changed events
Payment         → Order                     | update order.payment_status (callback after query)
Promotion       → Catalog                   | category-specific coupon validation
Review          → User                      | reviewer info
Review          → Catalog                   | product lookup + update avg_rating, review_count (SYNC, cùng transaction)
Review          → Notification              | notify admin of new pending review
Recommendation  → Catalog                   | read products for scoring + candidate generation
Recommendation  → User                      | UserBehaviorReader (read port) + PreferenceSnapshot
```

---

## Dependency graph — Hierarchical view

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
    ├─── Order ──→ User, Cart, Inventory, Catalog, Promotion, Payment, Notification
    ├─── Payment ──→ Order (callback)
    ├─── Promotion ──→ Catalog
    ├─── Review ──→ User, Catalog, Notification
    └─── Recommendation ──→ Catalog, User
```

---

## Phân tích Circular Dependency

### Kết quả: ✅ KHÔNG CÓ circular dependency tại module level

**Phân tích Payment ↔ Order:**

- `Order → Payment` **[SYNC]**: CheckoutService gọi PaymentService để initiate ZaloPay, cần kết quả ngay (paymentUrl) trước khi trả response cho client.
- `Payment → Order` **[ASYNC]**: Sau khi query ZaloPay thành công, Payment publish event `payment.completed` → RabbitMQ → Order handler cập nhật `order.payment_status`. Payment **KHÔNG** gọi trực tiếp Order service.

→ **Dependency Inversion Pattern:** Order khai báo interface `PaymentCallbackHandler`, implement trong chính Order module. Payment inject interface này (DIP), không import Order module trực tiếp.
→ **Không có circular dependency ở package level.**

---

## Phân loại SYNC vs ASYNC — Bảng chi tiết

```
Order → Module        | Loại    | Lý do
──────────────────────────────────────────────────────────────────────
User                  | SYNC    | Cần user info + addresses để tạo order snapshot
Cart                  | SYNC    | Đọc cart items → tạo order_items → xóa cart
Inventory             | SYNC    | Reserve stock (SELECT FOR UPDATE) — bắt buộc synchronous
Catalog               | SYNC    | Lấy product snapshot (tên, ảnh, giá tại thời điểm đặt)
Promotion             | SYNC    | Validate coupon + tính discount trước khi tạo order
Payment               | SYNC    | Initiate ZaloPay, cần redirect URL ngay
Notification          | ASYNC   | Publish order.created → RabbitMQ, không block checkout flow
```

> **Pattern:** Tất cả sync dependencies đều là **trước khi tạo order** (data collection + validation + atomic write). Async dependency chỉ là **sau khi tạo order thành công** (side-effect notification).

---

## UserBehaviorReader — Read Port Pattern

**Vấn đề:** Recommendation Module cần đọc dữ liệu `user_events` để sinh candidatge. Nếu query trực tiếp bảng `user_events` (thuộc User Module theo bảng phân công), Recommendation sẽ vi phạm module boundary — đọc data của module khác mà không qua interface.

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

→ Recommendation **KHÔNG** import hoặc query trực tiếp bảng `user_events`. Chỉ thông qua `UserBehaviorReader` interface.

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
| **Recommendation** | 2 | 2 (Catalog, User) | 0 | **2** ✅ |
| **Payment** | 1 | 0 | 1 (Order) | **0** ✅ |
| **Order** | 7 | **6** | 1 (Notification) | **6** ⚠️ |

> **Order sync count = 6** — Vẫn cao hơn ngưỡng 4-5, nhưng **đã giảm từ 7** (bằng cách chuyển Notification sang async). Checkout là nghiệp vụ tự nhiên đòi hỏi nhiều sync call (cần kết quả ngay trước khi commit transaction). Đây là mức **chấp nhận được** cho Checkout Flow trong monolith — olacağı cần theo dõi nếu module tiếp tục phát triển.

---

## Kiểm tra antipatterns (cập nhật)

| Antipattern | Kết quả | Ghi chú |
|-------------|---------|---------|
| **Circular Dependency** | ✅ Không có | Payment → Order qua event (async), dùng DIP interface |
| **God Module** | ⚠️ Order (6 sync + 1 async) | Sync count = 6, cao hơn ngưỡng 4-5 nhưng hợp lý cho Checkout; cần theo dõi |
| **Dependency Inversion Violation** | ✅ OK | Payment inject `PaymentCallbackHandler` interface từ Order module |
| **Missing Module** | ✅ Không thiếu | Tất cả 28 tables đều có module tương ứng |
| **Shared Module Poisoning** | ✅ OK | Shared chỉ chứa DTO/response/exception — không chứa business logic |

---

## ⚠️ Cần xác nhận

> Tất cả 4 điểm đã được xác nhận và áp dụng vào thiết kế.

| # | Vấn đề | Trạng thái |
|---|--------|-----------|
| 1 | **Payment → Order callback** | ✅ Dùng `PaymentCallbackHandler` interface (DIP) trong Order module. Payment inject interface, không gọi Order service trực tiếp. Async callback qua RabbitMQ `payment.completed` event. |
| 2 | **Review → Notification** | ✅ Async — Review publish `review.created` event → RabbitMQ → NotificationConsumer. |
| 3 | **Recommendation cache invalidation** | ✅ TTL-based (30 min), không listen Catalog events. |
| 4 | **Cart → Inventory double-check** | ✅ Đúng design — optimistic check ở cart, pessimistic lock ở checkout. |

---

*Document version: 1.0 — 2026-08-26*

# 02 — Mô hình dữ liệu logic (ERD)

> **Tham chiếu:** [`detailed_design.md §2-3`](../detailed_design.md) · [`01-domain-model.md`](01-domain-model.md)
> **File sơ đồ:** [`docs/diagrams/architecture/04-erd.puml`](../diagrams/architecture/04-erd.puml)
> **Ngày:** 2026-08-26 · **Phiên bản:** 1.3

---

## Mô tả tổng quan

ERD biểu diễn **29 bảng** trong hệ thống fashion e-commerce, được nhóm theo 8 domain nghiệp vụ. Toàn bộ entity và thuộc tính được đối chiếu trực tiếp với SQL schema trong `detailed_design.md §3`, không bổ sung entity mới. Các bảng thuộc **Recommendation & Behavior** được tách thành nhóm riêng và đánh dấu `(*)` vì đây là điểm nhấn kỹ thuật của đồ án.

Hệ thống dùng UUID làm PK cho tất cả bảng và `TIMESTAMPTZ` cho mọi trường thời gian. Mỗi quan hệ n:n có một bảng liên kết riêng (`user_roles`, `product_tags`). Address snapshot trong `orders` bảo đảm tính bất biến của lịch sử đơn hàng.

---

## Sơ đồ ERD

> **Render file này:** Mở `04-erd.puml` bằng PlantUML plugin (VS Code/IntelliJ) hoặc dán nội dung vào https://www.plantuml.com/plantuml/uml/
>
> File dùng **class diagram mode** với nhãn cardinality để tương thích với các phiên bản PlantUML.

**Xem file sơ đồ:** [`04-erd.puml`](../diagrams/architecture/04-erd.puml)

---

## Bảng tổng hợp entity theo domain

| Domain | Bảng | FK đến domain khác |
|--------|------|--------------------|
| **User & Auth** | users, roles, user_roles, refresh_tokens, email_verification_tokens, password_reset_tokens, addresses, security_audit_logs | — |
| **Catalog** | categories, brands, products, product_variants, product_images, tags, product_tags | — |
| **Inventory** | inventory | Catalog (variant_id) |
| **Cart & Wishlist** | carts, cart_items, wishlist_items | User, Catalog |
| **Order & Payment** | orders, order_items, order_status_history, coupons, payment_transactions | User, Catalog |
| **Review** | reviews | User, Catalog, Order |
| **(*) Rec & Behavior** | user_events, user_preference_snapshots, recommendation_logs | User, Catalog |
| **Notification** | notifications | User |
| **Tổng** | **29 bảng** | |

---

## Tổng hợp cardinality

| Cặp quan hệ | Cardinality | Ghi chú |
|-------------|-------------|---------|
| User -- Role | n:n | Bảng liên kết `user_roles` |
| Product -- Tag | n:n | Bảng liên kết `product_tags` |
| User -- Cart | 1:0..1 | UNIQUE constraint `carts.user_id`; user mới có thể chưa tạo cart |
| ProductVariant -- Inventory | 1:1 | UNIQUE constraint `inventory.variant_id` |
| User -- UserPreferenceSnapshot | 1:0..1 | UNIQUE constraint `user_preference_snapshots.user_id`; snapshot chỉ có sau lần tính đầu tiên |
| User -> RefreshToken | 1:n | Nhiều thiết bị |
| User -> EmailVerificationToken | 1:n | Token hash one-time, 24 giờ; resend vô hiệu token cũ |
| User -> Address | 1:n | — |
| User -> Order | 1:n | — |
| Order -> OrderItem | 1:n | — |
| Order -> PaymentTransaction | 1:n | Retry có thể tạo nhiều transaction |
| Order -> OrderStatusHistory | 1:n | Lịch sử state machine |
| Product -> ProductVariant | 1:n | — |
| Cart -> CartItem | 1:n | — |
| User -> Review | 1:n | UNIQUE (`user_id`, `product_id`) — một review trên mỗi product |
| User -> UserEvent | 1:n | `user_id` nullable; Guest dùng `session_id` |
| User -> RecommendationLog | 1:n | — |

---

## Ghi chú thiết kế quan trọng

| # | Vấn đề | Đánh giá |
|---|--------|---------|
| 1 | `order_items.variant_id` là nullable FK | `ON DELETE SET NULL` để giữ lịch sử đơn khi variant bị xóa |
| 2 | `security_audit_logs.user_id` là nullable | Guest cũng có thể sinh audit log khi đăng nhập thất bại |
| 3 | `user_events` có constraint `user_id IS NOT NULL OR session_id IS NOT NULL` | Bảo đảm mỗi event thuộc một user hoặc guest session |
| 4 | `orders.coupon_code` không có FK đến `coupons` | Lưu text snapshot vì coupon có thể bị vô hiệu hóa sau khi dùng |
| 5 | `recommendation_logs.clicked_product_id` là nullable | Chỉ có giá trị khi `type = CLICK`; bảng thuộc nhánh CTR Should Have cho Customer và không làm input tính recommendation |
| 6 | Guest Cart chưa được thiết kế | `carts.user_id NOT NULL`; Guest không có cart trong DB. Redis/localStorage chỉ được xem xét nếu phạm vi này được bổ sung sau. |
| 7 | Email verification tách khỏi account status | `users.email_verified_at` nullable; login yêu cầu trường này khác NULL. Account chưa xác minh bị xóa sau 7 ngày. |

---

*Phiên bản tài liệu: 1.4 — 2026-08-27*

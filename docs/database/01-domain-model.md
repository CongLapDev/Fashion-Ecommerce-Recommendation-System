# 01 — Mô hình domain logic

> **Tham chiếu:** [`detailed_design.md §3`](../detailed_design.md) · [`03-modular-monolith.md`](../architecture/03-modular-monolith.md)
> **Ngày:** 2026-08-26 · **Phiên bản:** 1.0

---

## Tổng quan cấu trúc dữ liệu

Hệ thống fashion e-commerce được tổ chức thành **8 domain**, tổng cộng **29 bảng** trong PostgreSQL. Trục trung tâm là **`users`** — kết nối trực tiếp với hầu hết domain thông qua FK. Domain **Catalog** đóng vai trò "leaf node": được tham chiếu từ mọi domain nghiệp vụ nhưng không phụ thuộc ngược lại, tạo ra mô hình phân tầng không có circular dependency. Domain **Recommendation & Behavior** là điểm nhấn kỹ thuật của đồ án: bảng `user_events` ghi nhận hành vi Guest lẫn Customer (phân biệt qua `session_id` / `user_id`), `user_preference_snapshots` lưu hồ sơ sở thích chỉ được tính từ `user_events` theo lịch 6 giờ hoặc theo lệnh recompute một User của Admin, còn `recommendation_logs` là dữ liệu đo lường CTR thuộc Should Have và không tham gia tính gợi ý. Domain **Order & Payment** sử dụng address snapshot (sao chép địa chỉ vào lúc đặt hàng) để đảm bảo tính bất biến lịch sử đơn hàng.

---

## Domain 1 — User & Auth

> **Module:** Auth + User  
> **Bảng:** `users`, `roles`, `user_roles`, `refresh_tokens`, `email_verification_tokens`, `password_reset_tokens`, `addresses`, `security_audit_logs`

### Entity và quan hệ

| Entity | Mô tả |
|--------|-------|
| **User** | Thực thể trung tâm; có thể là Customer hoặc Admin |
| **Role** | Vai trò hệ thống: `ROLE_CUSTOMER`, `ROLE_ADMIN` |
| **RefreshToken** | JWT refresh token, gắn với một User + thiết bị |
| **EmailVerificationToken** | Link token xác minh email, chỉ lưu hash, one-time và hết hạn sau 24 giờ |
| **PasswordResetToken** | Token đặt lại mật khẩu (one-time use) |
| **Address** | Địa chỉ giao hàng của User |
| **SecurityAuditLog** | Nhật ký bảo mật (login success/fail, password change) |

### Quan hệ

```
User  ──n:n──  Role              (qua bảng trung gian user_roles)
User  ──1:n──  RefreshToken      (một user nhiều thiết bị)
User  ──1:n──  EmailVerificationToken
User  ──1:n──  PasswordResetToken
User  ──1:n──  Address
User  ──1:n──  SecurityAuditLog  (nullable user_id — guest cũng sinh log)
```

---

## Domain 2 — Catalog

> **Module:** Catalog  
> **Bảng:** `categories`, `brands`, `products`, `product_variants`, `product_images`, `tags`, `product_tags`

### Entity và quan hệ

| Entity | Mô tả |
|--------|-------|
| **Category** | Danh mục sản phẩm, tự tham chiếu (max 2 cấp: cha → con) |
| **Brand** | Thương hiệu |
| **Product** | Sản phẩm; chứa `avg_rating`, `review_count`, `total_sold` (được cập nhật SYNC khi Admin approve review) |
| **ProductVariant** | Biến thể (size/color/price) của Product |
| **ProductImage** | Ảnh minh họa (nhiều ảnh/product, có `is_primary`) |
| **Tag** | Nhãn phân loại mềm |

### Quan hệ

```
Category  ──1:n──  Category      (self-ref, parent → children)
Category  ──1:n──  Product
Brand     ──1:n──  Product
Product   ──1:n──  ProductVariant
Product   ──1:n──  ProductImage
Product   ──n:n──  Tag           (qua bảng trung gian product_tags)
```

---

## Domain 3 — Cart & Wishlist

> **Module:** Cart  
> **Bảng:** `carts`, `cart_items`, `wishlist_items`

### Entity và quan hệ

| Entity | Mô tả |
|--------|-------|
| **Cart** | Giỏ hàng — mỗi User có tối đa một Cart; user mới có thể chưa tạo cart |
| **CartItem** | Dòng sản phẩm trong giỏ; tham chiếu đến ProductVariant |
| **WishlistItem** | Danh sách yêu thích; gắn trực tiếp với User (không có bảng Wishlist riêng) |

### Quan hệ

```
User         ──1:0..1──  Cart
Cart         ──1:n──  CartItem
CartItem     ──n:1──  ProductVariant
User         ──1:n──  WishlistItem
WishlistItem ──n:1──  Product         (wishlist theo product, không phải variant)
```

---

## Domain 4 — Order & Payment

> **Module:** Order + Payment + Promotion  
> **Bảng:** `orders`, `order_items`, `order_status_history`, `coupons`, `payment_transactions`

### Entity và quan hệ

| Entity | Mô tả |
|--------|-------|
| **Order** | Đơn hàng; chứa address snapshot (bất biến), `shipping_method`, `payment_status` |
| **OrderItem** | Dòng sản phẩm trong đơn; chứa product/variant snapshot |
| **OrderStatusHistory** | Lịch sử thay đổi trạng thái đơn hàng |
| **Coupon** | Mã giảm giá (PERCENTAGE / FIXED_AMOUNT) |
| **PaymentTransaction** | Giao dịch thanh toán ZaloPay (có `app_trans_id`, `raw_response`) |

### Quan hệ

```
User                ──1:n──  Order
Order               ──1:n──  OrderItem
Order               ──1:n──  OrderStatusHistory
Order               ──1:n──  PaymentTransaction    (có thể retry → nhiều transaction / order)
OrderItem           ──n:1──  ProductVariant        (nullable FK, ON DELETE SET NULL)
OrderStatusHistory  ──n:1──  User                  (changed_by, nullable)
```

> **Lưu ý thiết kế:** `Coupon` không có FK từ `Order` — đơn hàng chỉ lưu `coupon_code` dạng snapshot text (tránh ràng buộc FK khi coupon bị xóa).

---

## Domain 5 — Inventory

> **Module:** Inventory  
> **Bảng:** `inventory`

### Entity và quan hệ

| Entity | Mô tả |
|--------|-------|
| **Inventory** | Tồn kho theo variant; có `reserved_quantity` (hold trong checkout) và `version` (optimistic lock backup) |

### Quan hệ

```
ProductVariant  ──1:1──  Inventory   (strict 1:1, unique constraint trên variant_id)
```

---

## Domain 6 — Review

> **Module:** Review  
> **Bảng:** `reviews`

### Entity và quan hệ

| Entity | Mô tả |
|--------|-------|
| **Review** | Đánh giá sản phẩm; có state machine `PENDING → APPROVED/REJECTED`. Khi APPROVED → cập nhật SYNC `products.avg_rating` + `products.review_count` trong cùng transaction |

### Quan hệ

```
User        ──1:n──  Review
Product     ──1:n──  Review
OrderItem   ──1:1──  Review   (nullable; xác minh đã mua, ON DELETE SET NULL)
```

---

## Domain 7 — Recommendation & Behavior ⭐

> **Module:** Recommendation  
> **Bảng:** `user_events`, `user_preference_snapshots`, `recommendation_logs`

> ⭐ **Điểm nhấn kỹ thuật của đồ án**

### Entity và quan hệ

| Entity | Mô tả |
|--------|-------|
| **UserEvent** | Sự kiện hành vi (VIEW, ADD_TO_CART, PURCHASE...); có cả `user_id` (Customer) và `session_id` (Guest). Khi Guest đăng nhập → `mergeSessionEvents` cập nhật `user_id` SYNC |
| **UserPreferenceSnapshot** | Hồ sơ sở thích đã tính sẵn (category/brand/tag scores, price range, style prefs); scheduler 6 giờ và endpoint Admin theo từng User cùng tổng hợp từ `user_events` qua một computation service |
| **RecommendationLog** | Log impression/click thuộc Should Have, chỉ ghi cho Customer để đo CTR; không làm input cho snapshot, candidate hoặc scoring |

### Quan hệ

```
User     ──1:n──  UserEvent                    (nullable user_id — Guest có session_id)
Product  ──1:n──  UserEvent                    (nullable product_id)
Category ──1:n──  UserEvent                    (nullable category_id)
User     ──1:0..1──  UserPreferenceSnapshot
User     ──1:n──  RecommendationLog
Product  ──1:n──  RecommendationLog            (nullable clicked_product_id)
```

> **Read Port Pattern:** Recommendation Module **không** query trực tiếp bảng `user_events`. Thay vào đó, gọi qua interface `UserBehaviorReader` do User Module cung cấp (Dependency Inversion).

---

## Domain 8 — Notification

> **Module:** Notification  
> **Bảng:** `notifications`

### Entity và quan hệ

| Entity | Mô tả |
|--------|-------|
| **Notification** | Thông báo in-app; có `ref_type`/`ref_id` để link đến Order/Product |

### Quan hệ

```
User  ──1:n──  Notification
```

---

## Tổng quan quan hệ giữa các domain

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                              USER (trục trung tâm)                          │
│                                                                             │
│  ──1:n──▶ RefreshToken, EmailVerificationToken, PasswordResetToken,         │
│           Address, SecurityAuditLog                                         │
│  ──1:0..1──▶ Cart, UserPreferenceSnapshot                                   │
│  ──1:n──▶ WishlistItem, Order, Review, UserEvent, RecommendationLog         │
│  ──1:n──▶ Notification                                                      │
└─────────────────────────────────────────────────────────────────────────────┘

CATALOG (leaf node — được tham chiếu bởi mọi domain):
  Category ──1:n──▶ Product ──1:n──▶ ProductVariant ──1:1──▶ Inventory
                              ──1:n──▶ ProductImage
                   Product ──n:n──▶ Tag  (qua product_tags)
                   Product ──1:n──▶ Review
                   Product ──1:n──▶ WishlistItem
                   Product ──1:n──▶ UserEvent
                   Product ──1:n──▶ RecommendationLog

COMMERCE:
  CartItem  ──n:1──▶ ProductVariant
  OrderItem ──n:1──▶ ProductVariant (nullable snapshot)
```

---

## Các điểm phạm vi đã xác nhận

| # | Vấn đề | Trạng thái |
|---|--------|-----------|
| 1 | `security_audit_logs` trong ERD | ✅ Có trong SQL (V1), nên thể hiện trong ERD audit trail |
| 2 | `Coupon` → `Order` relationship | ✅ Chủ ý dùng `coupon_code` text snapshot thay vì FK — đúng thiết kế |
| 3 | Guest Cart (cart không có user_id) | ✅ Lưu ở frontend bằng `localStorage` schema version 2 với metadata chỉ để hiển thị; chỉ cart server của Customer dùng bảng `carts` với `user_id NOT NULL`, sau login frontend ánh xạ sang merge request version 1 và gọi `/api/v1/cart/merge` |
| 4 | GiftCard / Voucher | ✅ Không có trong SQL schema — ngoài scope đồ án |
| 5 | `ShippingMethod` bảng riêng | ✅ Chủ ý dùng VARCHAR enum trong `orders.shipping_method` — phù hợp scope |

---

*Phiên bản tài liệu: 1.1 — 2026-08-27*

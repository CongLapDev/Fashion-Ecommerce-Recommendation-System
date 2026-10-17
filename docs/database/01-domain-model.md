# 01 — Mô hình domain và quyền sở hữu dữ liệu

Đối chiếu V1–V18 và metadata PostgreSQL READ ONLY ngày 17/10/2026: **31 bảng nghiệp vụ**, không tính flyway_schema_history. Nhóm dữ liệu bên dưới không đồng nghĩa số Java module; hiện có 12 business package.

| Nhóm | Bảng | Ownership/đặc điểm |
|---|---|---|
| User/Auth (8) | users, roles, user_roles, refresh_tokens, email_verification_tokens, password_reset_tokens, addresses, security_audit_logs | Tài khoản/vai trò, opaque token lưu hash, địa chỉ; Auth/User còn vòng import cần ghi nhận |
| Catalog (7) | categories, brands, products, product_variants, product_images, tags, product_tags | Giá, thuộc tính, ảnh, aggregate rating/sold; style/tag tồn tại nhưng không phải signal gợi ý |
| Inventory (1) | inventory | Theo variant; available = quantity − reserved_quantity |
| Cart/Wishlist (3) | carts, cart_items, wishlist_items | Hai module riêng. Cart server theo User; Guest cart ở localStorage, merge qua API sau login |
| Promotion (2) | coupons, coupon_categories | Coupon giới hạn category qua bảng liên kết; Order lưu coupon_code snapshot, không FK coupon |
| Order/Payment (5) | orders, order_items, order_status_history, order_daily_counters, payment_transactions | Snapshot giá/địa chỉ; bộ đếm mã đơn theo ngày; tối đa một payment transaction mỗi order |
| Review (1) | reviews | User/product unique; PENDING → APPROVED hoặc REJECTED; approve cập nhật aggregate Catalog trong cùng transaction |
| Behavior/Recommendation (3) | user_events, user_preference_snapshots, recommendation_logs | User sở hữu ghi event/merge; Recommendation đọc qua port, sở hữu snapshot/cache; recommendation_logs hiện chỉ có schema, chưa có writer |
| Notification (1) | notifications | Consumer tạo bản ghi, API fetch/read; chưa có notification center frontend |

## Những phân biệt bắt buộc

- Refresh token không phải JWT; access token mới là JWT.
- avg_rating/review_count có thể chứa aggregate seed; không được coi bằng số review nội bộ. total_sold được cập nhật theo luồng Order, không phải khi approve review.
- Snapshot hoạt động dùng category/brand, price_preference, interaction_count, last_computed_at. Các cột tag/style cũ không tham gia engine. Cột giá/thời gian V7 được mirror khi UPSERT, không phải nguồn tính độc lập.
- Event Guest có session_id và user_id nullable. Khi login, merge chỉ gắn các row chưa có user, không làm login thất bại.
- Quan hệ FK không chứng minh dependency module một chiều. Xem [đồ thị import thực tế](../architecture/03-modular-monolith.md), gồm Auth ↔ User và truy cập AddressRepository trực tiếp từ Order.
- Inventory row unique theo variant; DB cho phép variant chưa có row, dù trigger/default flow tạo row khi thêm variant.

Chi tiết từng cột/constraint/index: [dictionary hiện hành](../detailed_design.md). Quan hệ: [logical model](02-logical-data-model.md). Không dùng sơ đồ này làm DDL hay lệnh reset.

# 01 — Domain và quyền sở hữu dữ liệu hiện hành

Đối chiếu source/Flyway V1–V22 và metadata PostgreSQL READ ONLY 22/10/2026: **36 bảng nghiệp vụ,295 cột,6 view** (không tính Flyway history). Admin aggregation không sở hữu bảng mới. [Dictionary](../detailed_design.md), [ERD toàn hệ thống](../diagrams/architecture/04-erd.puml), [ERD trọng tâm Phase11](../diagrams/architecture/09-phase11-erd.puml).

| Nhóm | Bảng |
|---|---|
| User/Auth (9) | users, roles, user_roles, refresh_tokens, email_verification_tokens, password_reset_tokens, addresses, security_audit_logs, user_status_history |
| Catalog (7) | categories, brands, products, product_variants, product_images, tags, product_tags |
| Inventory (2) | inventory, inventory_return_receipts |
| Cart/Wishlist (3) | carts, cart_items, wishlist_items |
| Promotion (3) | coupons, coupon_categories, coupon_return_receipts |
| Order/Payment (6) | orders, order_items, order_status_history, order_daily_counters, order_returns, payment_transactions |
| Review (1) | reviews |
| Behavior/Recommendation (4) | user_events, user_preference_snapshots, recommendation_logs (legacy), recommendation_telemetry |
| Notification (1) | notifications |

User sở hữu event persistence/merge; Recommendation đọc qua ports. Refresh là opaque credential lưu hash, access mới là JWT. security_version và status_before_ban bảo vệ revoke/restore; history ghi target/actor/reason.

Return là một hồ sơ/toàn đơn; hai owner Inventory/Promotion quản receipt. Approve cộng quantity và giữ reserved; coupon usage giảm một lần, không gia hạn/reactivate. Order/Payment vẫn độc lập: RETURNED + PAID không xác nhận chuyển tiền hoàn.

Order giữ địa chỉ/giá/coupon snapshot; V21 thêm category/net snapshots cho reporting. Coupon code/category snapshot không tự trở thành FK. Catalog aggregate có thể gồm seed; không suy từ review_count ra số review nội bộ.

Telemetry tách user_events và legacy logs, giữ provenance/signature context; không feed scoring. Snapshot legacy schema1 khác profile schema2 hiện hành. Six views là projection read-only, Redis là dẫn xuất, không gộp vào số bảng. [Module graph và nợ boundaries](../architecture/03-modular-monolith.md).

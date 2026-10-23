# 03 — Thiết kế dữ liệu vật lý hiện hành

PostgreSQL16, Flyway V1–V22;36 bảng nghiệp vụ,295 cột,6 view (đối chiếu metadata READ ONLY ngày22/10/2026). [Dictionary đầy đủ](../detailed_design.md) ghi kiểu, nullable/default, constraint và index thực tế; không có bản DDL sao chép để chạy độc lập.

**Bổ sung source 21/10/2026:** V19 Return/receipts, V20 User security/audit và V21 Dashboard. V21 thêm orders.paid_at, order_items.category_id_snapshot/category_name_snapshot/net_amount_snapshot (NUMERIC 12,2, CHECK >=0), 3 reporting indexes và 5 views: order_reporting_facts/lines/events/line_events, catalog_active_skus. Không đổi migration V1–V20. Metadata local22/10 xác nhận V1–V22 đã apply ở DB được đọc; không suy ra staging/production đã migrate. [Quy tắc snapshot/legacy/cent](../requirements/04-admin-business-dashboard.md).

## Lưu trữ và constraint

**11E / V22:** thêm recommendation_telemetry, unique(user,render,product,event_type), unique(impression_id), composite self-FK bảo vệ parent của click, indexes reporting/product; không sửa V7 recommendation_logs hoặc user_events. User-owned view recommendation_eligible_customers cho coverage. Snapshot thêm schema_version, legacy default1, upsert hiện hành ghi2; không backfill fake profile/exposure. [Đặc tả](../requirements/05-recommendation-telemetry.md).

- UUID cho entity chính; PK kép cho user_roles/product_tags/coupon_categories; order_daily_counters dùng DATE.
- Tiền lưu NUMERIC; precision/scale theo từng cột, không áp một quy tắc tưởng tượng cho mọi numeric.
- JSONB cho metadata event, map điểm/price preference, gateway response và recommendation-log payload.
- Inventory bảo vệ quantity/reserved và optimistic version; checkout/state mutation dùng row lock.
- Unique user/product review, cart/variant, user/product wishlist; unique order_id trên payment_transactions.
- V17 partial unique expression index trên metadata.idempotencyKey bảo vệ PURCHASE/REVIEW/backfill/synthetic có key. Consumer dùng ON CONFLICT DO NOTHING; VIEW dedup 5 phút là read-before-write, không có cùng mức unique enforcement.
- V18 bổ sung price_preference/interaction_count/last_computed_at. Engine đọc nguồn mới; store mirror các cột giá/thời gian cũ để tương thích, không sửa V7.

## Index và truy vấn

Catalog có index active/category/brand/giá, trending/newest/rating và GIN search. Event có index user/type/time, user/time và guest session; xem định nghĩa cụ thể ở dictionary. Inventory bulk availability và Catalog batch read tránh query từng candidate. Index tồn tại không chứng minh một execution plan luôn dùng index; cần EXPLAIN trên workload thực trước khi kết luận hiệu năng.

## Transaction và lifecycle

Checkout commit core state trước khi gọi provider; thao tác payment failure có compensation. Payment callback cập nhật Order đồng bộ qua shared port; publish RabbitMQ sau commit, chưa có transactional outbox. Không tuyên bố ACID bao trùm ZaloPay/RabbitMQ/Cloudinary.

Order history là append theo service. Job xóa account chưa xác minh quá 7 ngày đã có. Order expiration giải phóng hold quá hạn đã có (15 phút mặc định). Chưa có retention cleanup cho user_events; không được ghi như đã vận hành.

Mỗi FK có ON DELETE riêng, không suy ra quy tắc cascade chung. Schema/dictionary là căn cứ. Còn debt Order → AddressRepository của User; không mô tả mọi cross-module access đều đã qua port. Migration đã apply không được sửa trực tiếp.

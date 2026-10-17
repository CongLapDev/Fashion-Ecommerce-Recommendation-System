# 02 — Mô hình dữ liệu logic (ERD)

Nguồn: [dictionary V1–V18](../detailed_design.md), metadata PostgreSQL READ ONLY ngày 17/10/2026. [Sơ đồ ERD 31 bảng](../diagrams/architecture/04-erd.puml) thể hiện toàn bộ cột và FK; index/CHECK chi tiết ở dictionary.

## Cardinality và khóa

| Quan hệ | Ràng buộc thực tế |
|---|---|
| User–Role, Product–Tag, Coupon–Category | n:n qua user_roles, product_tags, coupon_categories; PK kép |
| User–Cart | 1 : 0..1, unique user_id; giỏ Guest không nằm trong DB |
| Variant–Inventory | 1 : 0..1 ở mức constraint; trigger/default flow tạo row inventory |
| User–PreferenceSnapshot | 1 : 0..1, unique user_id |
| Order–PaymentTransaction | **1 : 0..1**, unique index uk_payment_order; không phải nhiều transaction khi retry |
| Order–OrderItem/StatusHistory | 1 : 0..n theo FK; service tạo item/history cho đơn hợp lệ |
| User–Review và Product–Review | 1 : 0..n; unique cặp user_id/product_id |
| OrderItem–Review | 1 : 0..1; review.order_item_id nullable |
| Category–Category | parent nullable, tự tham chiếu |
| User/Product/Category–UserEvent | FK có thể nullable; event phải có User hoặc session identity |

Không phải mọi PK đều UUID: ba bảng liên kết dùng PK kép; order_daily_counters dùng order_date kiểu DATE. Thời gian nghiệp vụ chủ yếu TIMESTAMPTZ, nhưng order_date là DATE; xem chính xác từng cột ở dictionary.

## Tính bất biến và dữ liệu dẫn xuất

Order lưu snapshot tên/ảnh/giá/địa chỉ/coupon để bảo toàn lịch sử. order_items.product_id (V15) và variant_id có thể NULL khi record nguồn bị xóa; không đoán product bằng tên. Coupon snapshot không tạo FK từ orders sang coupons.

user_events là durable input của snapshot. Redis candidate/session là dẫn xuất, không phải bảng nghiệp vụ. recommendation_logs có schema đo impression/click nhưng chưa có producer/API/widget tracking thực thi. Các trường tag/style legacy của snapshot không được hiểu là thuật toán đã sử dụng chúng.

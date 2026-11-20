# Rà soát ERD — 09/11/2026

Lần rà soát này đọc lại các migration hiện tại theo số phiên bản V1–V24. Cột, kiểu, nullable, mặc định và quan hệ được tổng hợp từ CREATE/ALTER hiện hành; không lấy số cột hoặc schema từ hội thoại hay từ sơ đồ cũ. Không truy vấn database runtime. Tên mô tả tiếng Việt là nhãn trình bày, không thay định nghĩa SQL.

## Kết quả và điều chỉnh

- Trang tổng thể trước chỉ chọn PK/FK, làm mất email, giá, trạng thái, số lượng và các thuộc tính khác. Đã thay bằng đầy đủ mọi cột của 38 bảng trong một sơ đồ tổng thể, giữ nguyên các liên kết khóa ngoại.
- Bảng trong các trang nhóm, kể cả bảng tham chiếu, cũng hiện đầy đủ tên cột, kiểu PostgreSQL, NULL và ký hiệu khóa. Bảng roles và các bảng nối có thể thực sự chỉ có hai cột; không thêm cột để đủ số dòng.
- Tất cả bảng có cùng cấu trúc hàng. Không thu nhỏ font để nhét vào trang cố định; kích thước nhóm/canvas được tính theo chiều cao thực tế của các bảng. Dùng trang chi tiết khi đưa vào báo cáo; bản tổng thể nhiều bảng cần khổ lớn hoặc xem phóng to.
- Trang Chen tổng quát đã bổ sung các thuộc tính nghiệp vụ thay vì chỉ mã định danh. Chen là mức khái niệm có chọn lọc; bản vật lý mới là nơi đối chiếu đầy đủ từng cột. Thuộc tính khóa vẫn gạch chân, quan hệ hình thoi, không dùng mũi tên luồng xử lý.
- Xét lực lượng quan hệ theo cả PK và UNIQUE. Với telemetry, UNIQUE(impression_id) là tập con của FK ghép nên mỗi IMPRESSION có tối đa một CLICK. Sửa đầu nối tự tham chiếu thành 0..1; không coi FK ghép luôn là quan hệ một-nhiều.
- U1/U2 nhận diện từng bộ UNIQUE ghép, PK ghép được ghi theo bộ. Partial/expression unique index không bị biến thành UNIQUE toàn cột; định nghĩa và điều kiện vẫn được ghi trong tài liệu index.
- Giữ đúng các khác biệt: product_id telemetry không FK sang products; snapshot và coupon_code không được thêm FK theo suy đoán; phiên bản placement/pool_source/item_origin lấy thay đổi V24.

## Kiểm kê từ SQL hiện tại

| Bảng | Số cột | PK | FK (số bộ ràng buộc) | Migration tạo bảng |
|---|---:|---|---:|---|
| addresses | 11 | id | 1 | V1__create_users_and_auth.sql |
| admin_notification_recipients | 6 | id | 2 | V23__create_admin_notifications.sql |
| admin_notifications | 8 | id | 0 | V23__create_admin_notifications.sql |
| brands | 7 | id | 0 | V2__create_catalog.sql |
| cart_items | 6 | id | 2 | V4__create_commerce.sql |
| carts | 4 | id | 1 | V4__create_commerce.sql |
| categories | 10 | id | 1 | V2__create_catalog.sql |
| coupon_categories | 2 | coupon_id, category_id | 2 | V12__promotion_coupon_rules.sql |
| coupon_return_receipts | 4 | return_id | 3 | V19__create_order_returns.sql |
| coupons | 14 | id | 0 | V4__create_commerce.sql |
| email_verification_tokens | 6 | id | 1 | V1__create_users_and_auth.sql |
| inventory | 7 | id | 1 | V3__create_inventory.sql |
| inventory_return_receipts | 3 | return_id | 1 | V19__create_order_returns.sql |
| notifications | 10 | id | 1 | V8__create_notifications.sql |
| order_daily_counters | 2 | order_date | 0 | V14__order_checkout_support.sql |
| order_items | 15 | id | 3 | V4__create_commerce.sql |
| order_returns | 12 | id | 3 | V19__create_order_returns.sql |
| order_status_history | 6 | id | 2 | V4__create_commerce.sql |
| orders | 22 | id | 1 | V4__create_commerce.sql |
| password_reset_tokens | 6 | id | 1 | V1__create_users_and_auth.sql |
| payment_transactions | 10 | id | 1 | V5__create_payment.sql |
| product_images | 7 | id | 1 | V2__create_catalog.sql |
| product_tags | 2 | product_id, tag_id | 2 | V2__create_catalog.sql |
| product_variants | 12 | id | 1 | V2__create_catalog.sql |
| products | 16 | id | 2 | V2__create_catalog.sql |
| recommendation_logs | 7 | id | 2 | V7__create_personalization.sql |
| recommendation_telemetry | 16 | id | 2 | V22__recommendation_telemetry.sql |
| refresh_tokens | 7 | id | 1 | V1__create_users_and_auth.sql |
| reviews | 9 | id | 3 | V6__create_reviews.sql |
| roles | 2 | id | 0 | V1__create_users_and_auth.sql |
| security_audit_logs | 7 | id | 1 | V1__create_users_and_auth.sql |
| tags | 3 | id | 0 | V2__create_catalog.sql |
| user_events | 8 | id | 3 | V7__create_personalization.sql |
| user_preference_snapshots | 14 | id | 1 | V7__create_personalization.sql |
| user_roles | 2 | user_id, role_id | 2 | V1__create_users_and_auth.sql |
| user_status_history | 8 | id | 2 | V20__user_security_and_status_history.sql |
| users | 14 | id | 0 | V1__create_users_and_auth.sql |
| wishlist_items | 4 | id | 2 | V4__create_commerce.sql |

## Nguồn đọc lại để đối chiếu

1. [Draw.io — Insert from SQL](https://www.drawio.com/docs/manual/insert/insert-sql/): hình entity chứa các hàng thuộc tính từ SQL. Áp dụng nguyên tắc đầy đủ thuộc tính ở bản vật lý; không dùng danh sách PK/FK làm đại diện toàn bảng.
2. [Draw.io — Entity relationship tables](https://www.drawio.com/docs/diagram-types/entity-relationship-tables/): cấu trúc bảng và kết nối vào hàng khóa.
3. [Draw.io — Crow’s foot notation](https://www.drawio.com/docs/tutorials/crows-foot-notation/): diễn đạt min/max ở hai đầu liên kết; không dùng mũi tên xử lý để thay quan hệ dữ liệu.
4. [PostgreSQL 16 — Constraints](https://www.postgresql.org/docs/16/ddl-constraints.html): PK/UNIQUE/FK/CHECK/NOT NULL, ràng buộc ghép và cách xử lý NULL.
5. [Viblo — Mô hình quan hệ thực thể](https://viblo.asia/p/mo-hinh-quan-he-thuc-the-entity-relationship-model-oOVlYEenl8W): nguồn Chen người dùng chỉ định, chỉ áp dụng ký pháp và bước mô hình hóa; không lấy schema ví dụ làm schema HCL Fashion.

## Sửa định tuyến — 10/11/2026

853 cặp đường trong bản trước có đoạn thẳng trùng nhau. Bộ định tuyến mới tránh tuyến đã có, chia điểm ra/vào, tách tuyến ngay ngoài thực thể hoặc hàng khóa, và dùng cầu vượt tại giao cắt. Thuộc tính Chen nối bằng đoạn thẳng ngắn; hình thoi không được đặt chặn các đoạn này. Không gộp quan hệ hoặc thay lực lượng quan hệ để giảm số đường. Kiểm tra độc lập từ XML đã xuất ghi nhận 0 cặp trùng đoạn và 0 đường xuyên hình không liên quan trên cả 16 trang; xem routing-before.json và routing-validation.json. Các giao cắt ngang/dọc vẫn có thể tồn tại, số liệu này không khẳng định mọi nhãn đều tối ưu khi xem trên web.

## Mức kiểm chứng

Bộ tạo kiểm tra XML sau xuất: đủ 38 bảng, 309 cột và 52 FK, đối chiếu tên bảng/cột được lưu trên từng đường. Đầu nối vật lý trải trên cạnh bảng để tránh bó cổng; nhãn FK thay việc neo vào hàng khóa. Bảng tham chiếu vẫn đủ cột. Ngoài ra kiểm tra trùng đoạn, phân bố cổng, đường xuyên hình, parent/ID và hash bảo vệ phần khác. Chưa kiểm tra hiển thị trên web, không xuất ảnh và không xác nhận schema runtime.

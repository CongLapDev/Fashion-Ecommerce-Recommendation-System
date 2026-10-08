# Tóm tắt Thiết kế Dữ liệu Vật lý

Tài liệu này tóm tắt các quyết định thiết kế vật lý trên PostgreSQL cho mô hình 8 domain và 29 bảng. Nội dung chủ động không lặp lại DDL; xem [`../detailed_design.md`](../detailed_design.md) để có định nghĩa bảng đầy đủ, SQL theo hướng Flyway, kiểu cột và câu lệnh tạo index.

## Quy ước lưu trữ

- PostgreSQL 16 là durable source of truth duy nhất; toàn bộ primary key dùng UUID.
- Giá trị tiền tệ dùng `DECIMAL(12,2)`. Timestamp nghiệp vụ dùng `TIMESTAMPTZ`.
- Các quan hệ có cấu trúc được chuẩn hóa. JSONB chỉ dùng cho metadata biến đổi, map điểm preference dẫn xuất, raw gateway response và identifier của kết quả recommendation.
- Shipping address của Order, tên/ảnh Product, unit price và coupon code được lưu dạng snapshot để dữ kiện thương mại lịch sử không thay đổi theo record nguồn.

## Constraint quan trọng

| Nhóm | Tóm tắt constraint |
|---------|--------------------|
| Identity | Email và username unique; role name unique; refresh/reset/verification token hash unique; `email_verified_at` nullable |
| Catalog | Slug của category/brand/product/tag, SKU của variant và `product_images.cloudinary_public_id` (khi có) là unique; giá không âm; rating trong khoảng 0-5 |
| Inventory | Mỗi variant có một row; số lượng không âm; `reserved_quantity <= quantity`; cột version hỗ trợ phát hiện thay đổi |
| Cart/Wishlist | Mỗi User có tối đa một Cart; mỗi cặp Cart/Variant có một CartItem; mỗi cặp User/Product có một WishlistItem; quantity phải dương |
| Order/Payment | Order number và ZaloPay `app_trans_id` là unique; enum shipping/payment/order được kiểm tra; item quantity phải dương |
| Review | Rating từ 1-5; mỗi cặp User/Product có một Review; mỗi OrderItem xác minh tối đa một Review; status chỉ gồm `PENDING`, `APPROVED`, `REJECTED` |
| Behavior | Mỗi event phải xác định User hoặc Guest `session_id`; event type bị giới hạn bởi constraint |
| Preference | User foreign key unique tạo cardinality snapshot tùy chọn `1 : 0..1` |

Application service tiếp tục thực thi quy tắc state transition và business invariant liên row mà `CHECK` đơn giản không thể biểu diễn.

## Chiến lược index

| Workload | Index quan trọng |
|----------|-------------------|
| Duyệt/tìm Product | Status kết hợp category/brand/price/gender; foreign key category và brand; GIN full-text vector; partial index trending/newest/top-rated trên Product active |
| Checkout/lịch sử Order | Order theo User/status, status/date; OrderItem theo Order; payment transaction theo Order/status |
| Behavior/recommendation | User + event type + date, User + created date, product event, partial Guest session index; recommendation log theo User/type/date chỉ phục vụ CTR Should Have và không làm input cho snapshot/scoring |
| Review | Tra cứu theo Product và Product/status để tổng hợp review đã duyệt |
| Notification | Tra cứu theo User và partial index `(user_id, is_read)` cho notification chưa đọc |
| Vòng đời token/audit | Owner và expiry của refresh/reset/verification token; partial index `users(created_at) WHERE email_verified_at IS NULL` cho cleanup; audit index theo User/type/date |

Composite index đặt cột equality/filter trước cột date/range và phải khớp query shape đã chứng minh. Index mới cần có bằng chứng từ `EXPLAIN ANALYZE`; tránh standalone index có cardinality thấp và JSONB index mang tính dự đoán.

## Foreign key và quy tắc xóa

- Các child record thuộc aggregate như CartItem, ProductImage, ProductTag, token và preference snapshot bị cascade khi parent bị xóa.
- Các tham chiếu lịch sử có thể biến mất như Variant của OrderItem, OrderItem của Review, User của audit và Product/Category của event dùng nullable reference với `SET NULL` khi record vẫn cần được giữ lại.
- Order và Payment được giữ để audit. Khi User có lịch sử giao dịch, hệ thống dùng account status/chính sách ẩn danh thay vì cascade xóa Order.
- Khi xóa Category cha, foreign key dùng `SET NULL` để Category con vẫn là root hợp lệ.

## Concurrency và vòng đời dữ liệu

- Checkout dùng pessimistic lock trên inventory row và cập nhật tổng số lượng giữ chỗ trong cùng transaction tạo Order.
- Theo góc nhìn ứng dụng, `order_status_history` chỉ được append.
- Expiry job dọn refresh/reset/verification token. Scheduled job hằng ngày xóa account chưa xác minh quá 7 ngày; account này chưa được login nên không có Order cần giữ. Behavior event có retention policy giới hạn; preference snapshot và Redis cache là dữ liệu dẫn xuất có thể tái tạo.
- Partial index được dùng cho hot path theo trạng thái active/unread/session để giảm kích thước index.

## Quyền sở hữu dữ liệu

Mỗi module chỉ ghi vào bảng thuộc sở hữu của mình. Read/command liên module đi qua module interface; repository không được chia sẻ giữa các domain package. Thứ tự Flyway migration tuân theo dependency của foreign key và migration đã áp dụng không được sửa trực tiếp.

---

*Phiên bản tài liệu: 1.0 - 2026-08-27*

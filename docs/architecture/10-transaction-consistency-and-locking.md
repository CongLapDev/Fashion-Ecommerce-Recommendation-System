# Transaction, khóa và tính nhất quán

Source `d123adf`,24/10/2026. Cùng PostgreSQL không tự làm mọi API thành một transaction; ranh giới Spring proxy/service quyết định phạm vi commit. Không có XA hoặc outbox hiện hành.

## Ma trận thao tác

| Thao tác | Đơn vị atomic/khóa | Side effect và giới hạn |
|---|---|---|
| Checkout core | OrderCheckoutTransaction tạo snapshot/order/items, reserve stock, consume coupon và xử lý giỏ trong transaction | Core commit trước gọi provider; không rollback transaction đã commit bằng cách ném exception ở bước sau |
| Tạo payment | ensureAttempt khóa Order và lưu một attempt; requestProvider là transaction khác, khóa Order và gọi gateway | Network provider vẫn có thể diễn ra khi giữ row lock; timeout hữu hạn. Mất response không chứng minh provider chưa nhận |
| Callback/reconcile | MAC/amount hợp lệ, payment/order handler và idempotency theo service | Event sau commit; không giữ stock tới khi gateway thành công mới reserve |
| Hủy/expire/compensate | Row lock/order state guard, nhả reservation và hoàn coupon khi phù hợp | Đã thanh toán có manual refund marker; không gọi provider refund |
| Approve return | **Order → Return → Inventory theo variant UUID tăng → Coupon** cùng transaction | Return APPROVED/Order RETURNED; quantity cộng, reserved giữ; usedCount giảm đúng một lần qua receipt; PAID giữ |
| Reject return | Khóa Order → Return, version guard | Chỉ hồ sơ quyết định; order/kho/coupon không đổi |
| Inventory batch | TreeMap gộp cùng variant; lock tất cả → validate tất cả → apply | Sai một dòng rollback cả batch; quantity/reserved không âm; không nói không bao giờ deadlock toàn hệ thống |
| Admin sửa kho | Row lock + expectedVersion | Quantity không thấp hơn reserved; stale409 yêu cầu reload |
| Consume coupon | Khóa coupon, validate ngay trong lock, tăng usage | Validation preview không giữ quota; quyết định cuối ở checkout |
| Review moderation | Product → Review, cập nhật aggregate trong transaction | PENDING chỉ đi APPROVED/REJECTED; terminal lặp cùng đích idempotent |
| Ban/restore | ROLE_ADMIN row → target User → actor User; recheck sau lock | Ban tăng securityVersion, revoke refresh và history cùng transaction; restore không trả version cũ |
| Avatar | Upload bên ngoài → DB transaction → xóa asset cũ afterCommit | DB rollback dọn asset mới; xóa ngoài DB best effort, không có distributed atomicity |
| Catalog một trang | Nhiều HTTP: DRAFT → upload → SKU → readback → ACTIVE | Checkpoint frontend cho kết quả đã xác nhận, không transaction xuyên các request |

## Các bất biến để phản biện

- `available = quantity - reservedQuantity`; reserve chỉ tăng reserved; DELIVERED consume làm giảm quantity và reserved cùng lượng. Return của đơn đã consume chỉ tăng quantity.
- `order_returns.order_id` unique và2 receipt theo returnId chống lặp side effect. Idempotency phải kiểm payload/đích; không suy ra “mọi request lặp đều200”.
- Return cùng terminal/note có thể trả hồ sơ cũ trước check stale version; approve/reject đối nghịch hoặc dữ liệu thay đổi có conflict. Không mô tả version như điều kiện tuyệt đối chặn mọi retry.
- Giá/địa chỉ/category/net amount snapshot thuộc đơn, không được render bằng tên/giá hiện tại rồi gọi đó là lịch sử đơn.
- Order.status, Order.paymentStatus và PaymentTransaction.status là các state khác nhau; tên giống nhau không cùng enum/ý nghĩa.

## After-commit không phải hàng đợi bền vững trong DB

RabbitMQProducer đăng ký callback sau commit để tránh gửi event của transaction rollback. Nhưng commit DB xong mà process chết/publish thất bại vẫn có khoảng trống; retry/backoff có thể chạy trên thread gọi và tăng latency HTTP. Chưa có outbox/inbox tổng quát. Consumer có dedup ở một số nghiệp vụ, không có exactly-once toàn hệ thống.

Public behavior ghi DB trước Redis session; Redis lỗi không được rollback event bền vững. Snapshot/cache recommendation cũng không atomic cross-store; serving có fallback. Redis lock lease60s giảm compute trùng, chưa fencing/renewal đầy đủ cho worker chạy quá TTL.

## Lỗi và cách phục hồi

| Lỗi | Cách xử lý có trong code/UI | Không được suy ra |
|---|---|---|
| ExpectedVersion/Status cũ | HTTP409; refresh rồi người dùng quyết định lại | Tự replay mutation vô hạn |
| Inventory lock timeout | Mã lỗi công khai, transaction thất bại | Đã đặt đơn một phần |
| Provider create lỗi sau core commit | Compensation transaction riêng | Rollback tất cả request trước đó bằng ACID |
| Upload/SKU giữa create thất bại | Giữ DRAFT và checkpoint, sửa lỗi/retry | Exactly-once nếu mất response create/upload chưa xác nhận |
| Đổi ảnh một màu lỗi giữa nhiều PUT | Báo x/y, reload, retry phần còn lại | Cả màu rollback cùng transaction |

## Source và test

[OrderCheckoutTransaction](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderCheckoutTransaction.java), [OrderCheckoutService](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderCheckoutService.java), [PaymentCreationService](../../backend/src/main/java/com/conglapdev/fashionecommerce/payment/service/PaymentCreationService.java), [OrderReturnService](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderReturnService.java), [InventoryService](../../backend/src/main/java/com/conglapdev/fashionecommerce/inventory/service/InventoryService.java), [AdminUserService](../../backend/src/main/java/com/conglapdev/fashionecommerce/user/service/AdminUserService.java), [UserService](../../backend/src/main/java/com/conglapdev/fashionecommerce/user/service/UserService.java), [RabbitMQProducer](../../backend/src/main/java/com/conglapdev/fashionecommerce/shared/messaging/RabbitMQProducer.java).

Các test OrderReturnPostgresIntegrationTest, InventoryPostgresIntegrationTest, PaymentPostgresIntegrationTest, ReviewPostgresIntegrationTest, AdminUserPostgresIntegrationTest và UserServiceAvatarTransactionTest có trong [danh mục kiểm thử](../testing/01-comprehensive-testing-report.md). Xem [sơ đồ bổ sung](../diagrams/defense/README.md) về consistency, inventory và coupon.

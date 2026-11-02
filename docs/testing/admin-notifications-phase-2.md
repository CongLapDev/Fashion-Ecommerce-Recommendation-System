# Thông báo quản trị — Đợt 2

## Kiến trúc và phạm vi

Module `notification` bổ sung dữ liệu admin tập trung trong `admin_notifications` và trạng thái đọc riêng trong `admin_notification_recipients`. Hai entity có tiền tố `Admin` để không xung đột với entity `Notification` và bảng `notifications` cũ phục vụ API khách hàng. Không xóa, chuyển đổi hoặc backfill dữ liệu thông báo cũ.

Migration mới: `V23__create_admin_notifications.sql`. Không sửa migration V1–V22.

Luồng:

```text
Order / Payment / Review / Inventory
  -> RabbitMQ exchange fashionshop.events
  -> queue fashionshop.admin.notification.queue
  -> AdminNotificationConsumer (@Transactional)
  -> AdminNotificationService
  -> PostgreSQL: notification + recipients
  -> listener AUTO ACK sau khi transaction commit
```

Queue mới độc lập với `fashionshop.notification.queue`, tránh hai consumer cạnh tranh cùng một message. Queue durable, retry stateless tối đa 3 lần với backoff theo cấu hình chung; hết retry thì reject không requeue, chuyển sang `fashionshop.dead.queue` qua `fashionshop.dlx`. Listener tôn trọng `spring.rabbitmq.listener.simple.auto-startup` để các test dùng profile `test` không chạy consumer mới trên broker ngoài ý muốn.

Chưa có SSE hoặc thay đổi frontend trong đợt này.

## Các sự kiện

| Routing key | Điều kiện | Loại / tham chiếu | source_event_id |
|---|---|---|---|
| `order.created` | Chỉ `paymentMethod=COD` | `ORDER_NEEDS_ACTION` / `ORDER` | `ORDER_COD_{orderId}` |
| `payment.completed` | Chỉ `method=ZALOPAY`, phương thức online hiện có | `ORDER_NEEDS_ACTION` / `ORDER` | `ORDER_PAID_{orderId}` |
| `order.return.requested` | Tạo yêu cầu mới thành công, không phát khi trả về yêu cầu đã tồn tại | `RETURN_REQUESTED` / `RETURN` | `RETURN_{returnId}` |
| `review.created` | Mọi rating 1–5 ở thời điểm tạo review chờ duyệt | `REVIEW_PENDING` / `REVIEW` | `REVIEW_{reviewId}` |
| `inventory.low-stock` | Chuyển từ khỏe xuống bằng/dưới ngưỡng hoặc từ còn hàng xuống 0 khả dụng | `LOW_STOCK_ALERT` / `INVENTORY` | `LOW_STOCK_{variantId}_{LOW/OUT}_{transitionEventId}` |

Consumer dùng allowlist routing key và lớp message cố định. Nếu có `__TypeId__`, header phải khớp với lớp dự kiến. Không dùng `Class.forName` theo header. Payload lỗi được retry/DLQ, không nuốt exception.

## Chống trùng và recipient

- Unique constraint trên `source_event_id` kết hợp `INSERT ... ON CONFLICT DO NOTHING` chống trùng kể cả hai delivery xử lý đồng thời. Không dựa vào check-then-save.
- Notification và toàn bộ recipient cùng transaction. Nếu insert recipient thất bại, notification rollback; cùng event có thể được xử lý lại.
- `UserReadPort.findAdminUserIds()` cung cấp các admin `ACTIVE` ở lần xử lý đầu tiên; không phụ thuộc trực tiếp entity/repository của User.
- Một recipient trên mỗi cặp `(notification_id, admin_id)`; thao tác đọc luôn có điều kiện `admin_id` lấy từ JWT.
- Admin được cấp quyền sau đó chỉ nhận sự kiện mới; redelivery không backfill recipient cho lịch sử cũ.
- Nếu không có admin đang hoạt động, vẫn lưu notification nhưng không có recipient. Không tự backfill sau này.
- `/read` và `/read-all` chỉ đổi dòng chưa đọc, giữ nguyên `read_at` của dòng đã đọc.
- Số chưa đọc đọc trực tiếp PostgreSQL, không dùng cache Redis của hệ thống thông báo cũ.

Tài liệu PostgreSQL về [ON CONFLICT](https://www.postgresql.org/docs/16/sql-insert.html#SQL-ON-CONFLICT) và Spring AMQP về [xử lý lỗi listener](https://docs.spring.io/spring-amqp/reference/amqp/receiving-messages/async-annotation-driven/error-handling.html).

## Cảnh báo tồn kho

`availableQuantity = quantity - reservedQuantity`. Giữ hàng làm giảm khả dụng. Giao hàng tiêu thụ cả quantity và reserved quantity nên không làm giảm khả dụng thêm.

`InventoryService` so sánh trước/sau khi reserve/release/consume và cập nhật admin, trên dòng inventory đã khóa:

1. Trên ngưỡng -> bằng/dưới ngưỡng: phát LOW, hoặc OUT nếu đã bằng 0.
2. Đã LOW, tiếp tục giảm nhưng vẫn >0: không phát thêm.
3. Đã LOW -> 0: phát OUT một lần.
4. Phục hồi lên trên ngưỡng rồi giảm lại: một chu kỳ cảnh báo mới, kể cả cùng ngày.

UUID transition được tạo tại nguồn và giữ nguyên khi RabbitMQ giao lại. Không dedup theo ngày vì cách đó có thể bỏ mất chu kỳ phục hồi rồi hết hàng mới trong cùng ngày.

Không quét/báo lại toàn bộ SKU thấp sẵn có ở thời điểm deploy. Khởi tạo tồn kho 0 cho SKU mới không tự sinh cảnh báo; cảnh báo phát từ chuyển trạng thái tại thao tác nghiệp vụ.

## Hợp đồng REST

Context path thực tế là `/api`; các route dưới đây cần `ROLE_ADMIN`.

| Method / route | Kết quả |
|---|---|
| `GET /v1/admin/notifications?page=0&size=20&unreadOnly=false` | `ApiResponse<PageResponse<AdminNotificationResponse>>`, mới nhất trước, tie-break ID giảm dần |
| `GET /v1/admin/notifications/unread-count` | `ApiResponse<{count: number}>` |
| `PUT /v1/admin/notifications/{notificationId}/read` | `ApiResponse<Void>`, chỉ người nhận hiện tại |
| `PUT /v1/admin/notifications/read-all` | `ApiResponse<Void>`, chỉ admin hiện tại |

`AdminNotificationResponse`: `id`, `type`, `title`, `content`, `refType`, `refId`, `createdAt`, `isRead`, `readAt`. `id` là notification ID, không phải recipient ID. Không trả `source_event_id`, admin ID hoặc URL điều hướng tùy ý.

Giới hạn: `page >= 0`, `1 <= size <= 100`; sai trả 400 `VALIDATION_ERROR`. Không có hoặc không được gán notification trả 404 `ADMIN_NOTIFICATION_NOT_FOUND`. `unreadOnly=false` lấy tất cả; `true` chỉ lấy chưa đọc. Không nhận admin ID từ query/body. Principal là `Jwt` theo cơ chế Resource Server hiện có, thay vì `UserDetails` trong bản yêu cầu ban đầu.

## Giới hạn giao sự kiện

Kế thừa `RabbitMQProducer`: đăng ký một callback sau commit và retry gửi tối đa 3 lần. Rollback nghiệp vụ không publish. Không đăng ký callback sau commit lồng nhau.

Đây chưa phải transactional outbox. Nếu process chết giữa commit nghiệp vụ và publish, hoặc broker ngừng quá thời gian retry, sự kiện vẫn có thể mất. Chống trùng ở consumer không giải quyết khoảng trống này. Không tuyên bố giao sự kiện end-to-end tuyệt đối; muốn bảo đảm hơn cần bổ sung outbox, publisher confirms và cơ chế phục hồi trong đợt riêng.

## Chạy kiểm thử

Từ `backend`, cần Docker hoạt động:

```powershell
.\mvnw.cmd '-Dtest=AdminNotificationPostgresIntegrationTest,AdminNotificationConsumerTest,InventoryNotificationTest,OrderReturnServiceTest,RabbitMQConfigTest' test
.\mvnw.cmd clean verify
```

Các test PostgreSQL/RabbitMQ tạo container cô lập, không reset database ứng dụng:

- Flyway V23 thực thi và Hibernate validate.
- Cùng event vào đồng thời chỉ một notification/tập recipient.
- Chưa trả tiền online không thông báo; thanh toán thành công thông báo một lần.
- Hai admin có số chưa đọc và trạng thái đọc độc lập; read lặp giữ thời điểm đọc đầu.
- Phân trang/lọc/sort và 400/401/403/404 bằng MockMvc với JWT ký thật.
- Recipient lỗi rollback notification, lần retry lưu lại được.
- Review 1 và 5 sao đều vào hàng đợi; return lặp không tạo bản ghi mới.
- Giữ hàng chạm ngưỡng, mua tiếp dưới ngưỡng không spam, chuyển OUT và phục hồi chu kỳ mới.
- Transaction inventory rollback không publish; return request cạnh tranh chỉ publish một lần.
- RabbitMQ thật giao các event COD/paid/return/review/stock lặp; consumer tạo đúng 5 notification và 10 recipient cho hai admin; payload hỏng hết retry vào DLQ.

## Kết quả kiểm chứng 2026-10-27

`.\mvnw.cmd -q clean verify` kết thúc exit code 0, tạo executable JAR thành công. Tổng hợp 98 suite trong `backend/target/surefire-reports`:

- Tổng 483 test: 479 qua, 0 failure, 0 error, 4 skip.
- 4 test opt-in không chạy: CatalogBrowserSmokeTest (1), ZaloPaySandboxSmokeTest (2), RecommendationComputeBenchmarkTest (1). Không gọi provider thanh toán sandbox trong công việc này.

| Suite liên quan | Tests | Failures / Errors / Skip |
|---|---:|---|
| AdminNotificationPostgresIntegrationTest | 8 | 0 / 0 / 0 |
| AdminNotificationConsumerTest | 2 | 0 / 0 / 0 |
| InventoryNotificationTest | 2 | 0 / 0 / 0 |
| OrderReturnPostgresIntegrationTest | 16 | 0 / 0 / 0 |
| OrderReturnServiceTest | 17 | 0 / 0 / 0 |
| RabbitMQConfigTest | 6 | 0 / 0 / 0 |

PostgreSQL 16 và RabbitMQ 3.13 chạy trong Testcontainers cô lập. Các migration V1–V23 được áp dụng vào database test; Hibernate `validate` qua. Không áp migration lên database dev/production đang chạy trong phiên này.

## Danh sách file của đợt này

Tiền tố Java: `backend/src/main/java/com/conglapdev/fashionecommerce/`.

Tạo mới:

- `backend/src/main/resources/db/migration/V23__create_admin_notifications.sql`
- `notification/entity/AdminNotification.java`
- `notification/entity/AdminNotificationRecipient.java`
- `notification/repository/AdminNotificationRepository.java`
- `notification/repository/AdminNotificationRecipientRepository.java`
- `notification/dto/AdminNotificationResponse.java`
- `notification/service/AdminNotificationService.java`
- `notification/controller/AdminNotificationController.java`
- `notification/consumer/AdminNotificationConsumer.java`
- `shared/messaging/ReturnRequestedMessage.java`
- `shared/messaging/LowStockAlertMessage.java`

Sửa:

- `inventory/service/InventoryService.java`
- `order/service/OrderReturnService.java`
- `shared/config/RabbitMQConfig.java`

Tiền tố test: `backend/src/test/java/com/conglapdev/fashionecommerce/`.

Tạo mới:

- `notification/AdminNotificationPostgresIntegrationTest.java`
- `notification/consumer/AdminNotificationConsumerTest.java`
- `inventory/service/InventoryNotificationTest.java`

Sửa:

- `order/service/OrderReturnServiceTest.java`
- `order/service/OrderReturnPostgresIntegrationTest.java`
- `shared/config/RabbitMQConfigTest.java`

Tài liệu: `docs/testing/admin-notifications-phase-2.md` (file này). Không sửa các file frontend trong đợt 2.

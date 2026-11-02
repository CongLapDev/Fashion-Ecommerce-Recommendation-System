# Danh mục sự kiện, retry và giới hạn giao nhận

Đối chiếu24/10/2026: [RabbitMQConfig](../../backend/src/main/java/com/conglapdev/fashionecommerce/shared/config/RabbitMQConfig.java), [producer](../../backend/src/main/java/com/conglapdev/fashionecommerce/shared/messaging/RabbitMQProducer.java), [EmailConsumer](../../backend/src/main/java/com/conglapdev/fashionecommerce/notification/consumer/EmailConsumer.java), [NotificationConsumer](../../backend/src/main/java/com/conglapdev/fashionecommerce/notification/consumer/NotificationConsumer.java), [RecommendationEventConsumer](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/consumer/RecommendationEventConsumer.java).

## 1. Topology hiện hành

Topic exchange `fashionshop.events` và ba worker queue durable:

- `fashionshop.email.queue`: thư qua BrevoEmailService/SMTP.
- `fashionshop.notification.queue`: ghi bảng notifications trong PostgreSQL.
- `fashionshop.recommendation.queue`: ghi hành vi hệ thống PURCHASE/REVIEW, không phải consumer ML tương lai dù comment cũ trong config còn dùng tên này.

DLX `fashionshop.dlx` dẫn tới `fashionshop.dead.queue`. Config có hai queue `.retry` cho email/notification với TTL60000ms và default exchange route về worker; **không thấy đường tự động publish vào retry queue trong các producer/consumer được kiểm**. Không vẽ TTL queue như bước chắc chắn của mọi lần thất bại.

## 2. Event → consumer

| Routing key / message | Email | Notification | Recommendation |
|---|---|---|---|
| `auth.email.verification.requested` / EmailVerificationRequestedMessage | Gửi verification, ngoại lệ không cần email đã verified | — | — |
| `auth.password.reset.requested` / PasswordResetRequestedMessage | Chỉ recipient verified và email hiện tại khớp | — | — |
| `auth.password.changed` / PasswordChangedMessage | Chỉ recipient verified và email khớp | — | — |
| `order.created` / OrderCreatedMessage | Bỏ pending ZaloPay; COD theo guard recipient | Ghi thông báo đặt đơn | — |
| `order.status.changed` / OrderStatusChangedMessage | Bỏ PENDING→CONFIRMED và CANCELLED; các nhánh khác theo guard | Ghi thay đổi trạng thái | Chỉ DELIVERED của COD tạo PURCHASE |
| `payment.completed` / PaymentCompletedMessage | ZaloPay với snapshot CONFIRMED hợp lệ, recipient verified | Ghi xác nhận thanh toán | Chỉ ZaloPay, đọc OrderPurchaseReader rồi ghi PURCHASE |
| `review.created` / ReviewCreatedMessage | — | Customer đã gửi review + các Admin cần duyệt | Ghi REVIEW qua SystemBehaviorEventService |

Đây là binding/handling, không bảo đảm thư luôn đến inbox. Return badge/queue count là API polling, không có return-request WebSocket/event mới được suy diễn ở đây. Public VIEW/CART/WISHLIST ingestion đi API ghi DB/Redis, không đi RabbitMQ.

## 3. Publish và retry thực tế

1. `RabbitMQProducer.publish` đăng ký synchronization trong transaction; rollback không publish. Khi gọi độc lập qua Spring proxy, annotation tạo transaction phù hợp cho callback.
2. Sau commit thử `convertAndSend` tối đa3 lần; backoff giữa lần có sleep trên thread gọi. Thất bại cuối log “Message lost”, không có outbox bền vững để tự replay từ DB.
3. Listener factory dùng stateless retry tối đa3 attempts, initial1s, multiplier2, max5s; hết lần dùng RejectAndDontRequeueRecoverer. Worker queue cấu hình DLX/DLQ, không requeue vô hạn.
4. Thành công xử lý không có nghĩa side effect exactly-once. SMTP có thể đã nhận trước khi consumer gặp lỗi; ack/redelivery có thể lặp.

## 4. Mức idempotency khác nhau

| Đường | Cơ chế / giới hạn |
|---|---|
| Return inventory/coupon | Receipt riêng trong transaction; khác cơ chế Rabbit consumer |
| System PURCHASE/REVIEW | SystemBehaviorEventService dùng định danh/dedup nghiệp vụ theo source; xem tests tương ứng |
| NotificationConsumer | Tạo Notification mới bằng save; chưa có inbox/unique event receipt tổng quát. Replay có thể tạo thông báo trùng |
| EmailConsumer | Guard recipient và nhánh trạng thái; không có receipt gửi email exactly-once tổng quát |
| Producer afterCommit | Tránh event của rollback nhưng có cửa sổ mất message; không là outbox |

Không gọi toàn hệ thống “exactly-once”. Khi xử lý DLQ, xác định event type/đích/side effect đã xảy ra trước replay; không dump body chứa token/email ra ticket. Notification API có source nhưng hiện chưa có route `/account/notifications` riêng.

## 5. Test và hướng phát triển

Các test `RabbitMQProducerTest`, `EmailConsumerTest`, `NotificationConsumerTest`, `RecommendationEventConsumerTest` và integration liên quan được kê trong [test report](../testing/01-comprehensive-testing-report.md). Unit kiểm nhánh không thay broker crash/redelivery drill.

Ưu tiên tiếp: transactional outbox, consumer inbox/dedup khi cần, allowlist message type rõ ràng, vận hành DLQ và theo dõi publish/consume latency. Email/Notification hiện dùng parse type header với reflection; không mô tả như schema registry hoặc whitelist parser đầy đủ. Những thay đổi này chưa triển khai trong đợt docs.

[Sequence giao nhận](../diagrams/rendered/sequence/26-async-event-delivery.svg), [transaction boundary](10-transaction-consistency-and-locking.md), [runbook](../deployment/operations-runbook.md).

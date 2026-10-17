# Phase 10B — Behavior Ingestion, Boundaries & Session Infrastructure

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](../../docs/current-system.md) và [bảng coverage](../../docs/00-documentation-audit.md) trước khi sử dụng.


## Tóm tắt

Phase 10B hoàn thiện nền tảng thu nhận hành vi bền vững cho Recommendation: sự kiện được ghi vào PostgreSQL, ngữ cảnh phiên được duy trì trong Redis, các sự kiện giao dịch được tiếp nhận qua RabbitMQ, và phiên guest được gộp best-effort khi đăng nhập. Phase này chưa triển khai thuật toán chấm điểm hay sinh candidate; đầu ra là dữ liệu và boundary ổn định để Phase 10C xây Tier 1 Batch Computation & Candidate Scoring.

`InventoryAvailabilityReader` đã được khóa chữ ký trong đặc tả kiến trúc nhưng chưa có Java implementation ở 10B. Theo quyết định Gate-Close ngày 2026-10-12, port và bulk query này được hoãn sang Phase 10C; tài liệu không ghi nhận nó là code đã triển khai.

## Scope implemented

### Database và dữ liệu hành vi

- Bổ sung migration `V17__user_event_idempotency.sql` với unique partial index trên `metadata.idempotencyKey`. PURCHASE, REVIEW, backfill và synthetic seed dùng cùng cơ chế idempotency ở tầng PostgreSQL.
- Bổ sung entity/repository/write service cho `user_events`, enum event thống nhất với schema hiện có, cùng read boundary `UserBehaviorReader` phục vụ Recommendation mà không cho module này truy cập trực tiếp repository của User.
- Backfill PURCHASE chạy có cờ, dùng cùng đường ghi idempotent như consumer, giữ `created_at` theo thời điểm hiệu lực của giao dịch thay vì thời điểm command chạy.

### Read ports và dependency boundary

- `OrderPurchaseReader`: Order sở hữu việc resolve order thành `userId`, `paymentMethod`, `effectiveAt` và item snapshot gồm `productId`, quantity, unit price.
- `OrderPurchaseBackfillReader`: Order cung cấp danh sách lịch sử COD đã giao và ZaloPay đã thanh toán cho command backfill.
- `EventCatalogReader`: Catalog cung cấp snapshot category, brand và price cần cho event/session; Recommendation không đọc Catalog repository trực tiếp.
- `UserBehaviorReader`: User sở hữu truy vấn lịch sử hành vi và PURCHASE phục vụ các phase tính toán/lọc sau.
- `GuestEventMergePort`: User sở hữu thao tác gộp event guest vào user; thao tác idempotent và không chuyển event đã thuộc user khác.
- `InventoryAvailabilityReader`: mới khóa ở mức thiết kế, hoãn Java implementation và một bulk query lọc tồn kho sang Phase 10C.

### Event Ingestion API

- Cung cấp `POST /api/v1/events` (mapping ứng dụng: `POST /v1/events`) cho hành vi public được phép; timestamp luôn lấy theo UTC phía server, không tin thời gian client.
- Chấp nhận JWT user hoặc `X-Session-Id`; thiếu cả hai identity bị từ chối. Metadata client được whitelist và Catalog bổ sung snapshot do server sở hữu.
- VIEW được dedup trong cửa sổ 5 phút ở durable store nhưng vẫn refresh ngữ cảnh phiên hợp lệ.
- Dual rate limiter bắt buộc đồng thời:
  - identity: mặc định 60 sự kiện/phút;
  - IP: mặc định 300 sự kiện/phút.
- Rate-limit dùng Redis Lua nguyên tử; Redis lỗi thì fail-open để cache không trở thành durable dependency. `X-Forwarded-For` chỉ được tin khi remote address thuộc allow-list trusted proxy.

### Redis session infrastructure

- `session-upsert-v1.lua` upsert theo cặp `(productId, eventType)`, chỉ giữ bản mới nhất, trim ZSET còn 20 pair mới nhất và refresh TTL 7.200 giây sau mỗi lần ghi hợp lệ.
- Member session giữ đủ `productId`, `categoryId`, `brandId`, `price`, event type và thời điểm server để Phase online tính similarity mà không tạo N+1.
- `rate-limit-increment-v1.lua` thực hiện `INCR` và đặt `EXPIRE` nguyên tử ở lần tăng đầu tiên.
- `compare-delete-v1.lua` chỉ giải phóng compute lock khi token owner khớp, tạo nền tảng single-flight cho computation phase sau.

### RabbitMQ consumers và PURCHASE/REVIEW

- Recommendation queue chỉ nhận `payment.completed`, `order.status.changed` và `review.created`.
- ZaloPay tạo PURCHASE từ `payment.completed`; status `DELIVERED` của ZaloPay là no-op. COD tạo PURCHASE ở lần đầu `DELIVERED`.
- Mỗi PURCHASE dùng idempotency key `PURCHASE:{orderId}:{productId}`; partial redelivery vẫn ghi được item còn thiếu mà không làm hỏng transaction.
- REVIEW dùng idempotency key theo review ID.
- Runner chuyển tiếp gỡ binding `order.created` cũ theo cách idempotent, quiet no-op trên broker/queue mới. Runner được giữ trong release đầu có 10B và gỡ ở release kế tiếp sau khi mọi môi trường đã chạy qua migration binding.

### Auth merge và frontend session

- Password login và Google login nhận optional `X-Session-Id`; Auth gọi `GuestEventMergePort` sau khi transaction phát token đã hoàn tất.
- Merge là best-effort: lỗi được bắt, ghi log và metric; login vẫn trả token, event guest còn nguyên để retry sau.
- Frontend sinh UUID trong `localStorage` với key `behaviorSessionId`, tự gắn `X-Session-Id` vào Event API và hai login flow.
- Logout luôn xoay sang UUID mới trong `finally`, kể cả khi request logout backend thất bại.
- CORS cho phép `X-Session-Id`.

## Verification evidence

### Automated gates

- Backend: `./mvnw.cmd test` — **305 tests run, 0 failures, 0 errors, 2 skipped**.
- Hai test skipped là ZaloPay sandbox opt-in (`createsRealSandboxPaymentForManualCompletion` và `queriesRealCompletedSandboxPayment`), thuộc Phase 7/provider smoke, không phải regression 10B.
- Frontend: `npm test` — **28/28 tests passed**.
- Frontend: `npm run lint` — passed.
- Frontend: `npm run build` — production build passed.
- `git diff --check` — passed trước Gate-Close.

Các regression quan trọng đã được chạy với PostgreSQL/Redis thật qua Testcontainers: lỗi DB thật trong guest merge không rollback login; concurrent/partial PURCHASE không tạo duplicate; session ZSET dedup/trim/TTL đúng; rate-limit cần cả hai bucket và mọi key đều có TTL.

### Runtime smoke

- Khởi động ứng dụng trên RabbitMQ vhost độc lập sạch; không có lỗi/noise do binding `order.created`. Các worker queue được khai báo và cuối smoke đều drain về 0 message.
- COD: tạo order qua API, chuyển đến `DELIVERED`, ghi đúng một PURCHASE/product với `created_at = effectiveAt`; phát lại message không thêm dòng.
- ZaloPay: publish `payment.completed` thật qua broker cho order thật, ghi đúng một PURCHASE; redelivery là no-op.
- REVIEW: tạo review qua API và ghi đúng một REVIEW event.
- Password login: guest event được gộp vào user. Khi cố ý tạo lỗi DB trong merge, login vẫn trả access/refresh token và guest event không mất.
- Browser smoke thủ công đã đạt 100%: UUID được giữ trong Local Storage; Event API, password login và Google login có `X-Session-Id`; login tự gộp session; logout xoay UUID mới.
- Fixture smoke, Redis key thử nghiệm và RabbitMQ vhost tạm đã được dọn sau kiểm tra.

### Backfill proof

- Backup trước backfill: `phase10b-before-backfill-20261012-2149.dump`.
- Kích thước: `510060` bytes.
- SHA-256: `EF15B1DC8E4B9BF95DEC22B3C811933B57762FD97C30D83A3DA15B198144E5BA`.
- Trước backfill: 5 cặp `(order, product)` hợp lệ, 0 PURCHASE lịch sử.
- Lần chạy thứ nhất: `inserted=5`; DB có đúng 5 PURCHASE, cả 5 có `metadata.backfilled=true` và 5 idempotency key phân biệt.
- Lần chạy thứ hai: `inserted=0`; tổng số vẫn là 5, chứng minh command có thể chạy lại an toàn.
- `PURCHASE_BACKFILL_ENABLED` mặc định là `false` sau khi hoàn tất.

## Definition of Done §15 — đối chiếu phạm vi 10B

| Tiêu chí §15 liên quan 10B | Kết quả | Bằng chứng |
|---|---|---|
| Redis down không làm mất durable event hoặc rollback dữ liệu đã ghi | Đạt | DB write tách khỏi session cache; test Redis exception xác nhận event vẫn được lưu và response đánh dấu session update thất bại |
| Event API bắt buộc cả identity bucket 60/phút và IP bucket 300/phút | Đạt | Redis integration test kiểm tra từng bucket, TTL và fail-open |
| Không tin `X-Forwarded-For` ngoài trusted proxy allow-list | Đạt | Unit test direct client và trusted proxy; cấu hình mặc định allow-list rỗng |
| Consumer redelivery không duplicate PURCHASE/REVIEW | Đạt | Unique partial index, sequential/concurrent/partial-redelivery tests và runtime replay |
| Unique enforcement cho mọi `metadata.idempotencyKey` | Đạt | Migration V17 và PostgreSQL Testcontainers cho PURCHASE, REVIEW, backfill, synthetic seed |
| Runtime evidence tách khỏi automated tests | Đạt | RabbitMQ/HTTP/PostgreSQL/Redis smoke và browser smoke được ghi riêng ở trên |
| Scheduler/Admin/PURCHASE dùng chung computation path và single-flight | Chưa áp dụng ở 10B | 10B mới cung cấp refresh trigger/compute lock; computation path được triển khai và đóng gate trong Phase 10C |
| Không có N+1 trong Inventory/Order reads | Order đạt; Inventory chuyển 10C | Order resolve theo boundary; `InventoryAvailabilityReader` và bulk query là DoD bắt buộc của 10C |

## Giới hạn và lưu ý vận hành

- Login merge thất bại không chặn đăng nhập; event guest chỉ được gộp khi một lần login đủ điều kiện sau đó retry thành công.
- Client có thể xoay session UUID/IP để giảm hiệu lực rate-limit và popularity daily cap; đây vẫn là giới hạn đã ghi trong đặc tả.
- Runner gỡ binding cũ là code chuyển tiếp, không phải thành phần vĩnh viễn.
- Backup trước backfill được giữ ngoài repository; không commit dump hoặc dữ liệu nhạy cảm.

## Phase 10C handoff — Preference Snapshot & Candidate Scoring

Phase 10B đã cung cấp durable behavior history, session context, transaction consumers, idempotency và module read boundaries cần thiết. Phase 10C có thể bắt đầu Tier 1 Batch Computation & Candidate Scoring với các đầu việc chính:

1. Materialize `InventoryAvailabilityReader` và bulk query theo product IDs; không import Inventory repository/entity vào Recommendation.
2. Tính preference snapshot và năm thành phần base score theo đặc tả chuẩn.
3. Tạo candidate pool và cache `rec:{userId}`/`rec:trending` với TTL lớn hơn chu kỳ batch.
4. Dùng compute lock/single-flight đã có cho scheduler, Admin recompute và refresh sau PURCHASE.
5. Bổ sung test vector scoring, query-count/N+1 proof và runtime evidence riêng trước khi đóng Phase 10C.

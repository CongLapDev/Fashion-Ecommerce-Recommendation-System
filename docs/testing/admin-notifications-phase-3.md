# Thông báo quản trị — Đợt 3: SSE và chuông

## Luồng đã triển khai

```text
RabbitMQ consumer -> transaction lưu notification + recipients
  -> ApplicationEventPublisher
  -> @TransactionalEventListener(AFTER_COMMIT)
  -> AdminNotificationSseHub
  -> fetch streaming với Authorization header
  -> đồng bộ REST danh sách + số chưa đọc
  -> cập nhật chuông
```

`AdminNotificationCreatedEvent` mang snapshot DTO bất biến và danh sách người nhận. Giao dịch rollback không đẩy SSE. `AdminNotificationReadEvent` cập nhật các tab khác của cùng admin sau khi đọc/đọc tất cả; không thay đổi trạng thái đọc của admin khác.

Đường stream: `GET /api/v1/admin/notifications/stream`, bảo vệ `ROLE_ADMIN`, principal `Jwt`. Headers `Cache-Control: no-cache, no-transform`, `X-Accel-Buffering: no`, content type `text/event-stream`.

Các event:

- `ready`: bắt tay, không phải thông báo nghiệp vụ.
- `notification`: DTO `AdminNotificationResponse`, SSE ID là notification ID.
- `notifications-changed`: tín hiệu tải lại trạng thái đọc ở các tab của cùng admin.
- Comment `:ping`: heartbeat mặc định 20 giây.

## Vòng đời và xác thực

- Hub dùng ConcurrentHashMap theo admin, CopyOnWriteArrayList theo kết nối; một admin được tối đa 8 stream/tab đồng thời.
- Timeout mặc định 180 giây, giới hạn thêm bởi hạn JWT; không giữ stream vượt hạn token.
- `onCompletion`, `onTimeout`, `onError` và lỗi gửi đều dọn kết nối. Shutdown đóng toàn bộ emitter.
- Heartbeat kiểm tra lại admin ACTIVE, quyền admin và securityVersion; không xác minh được tài khoản thì đóng stream. Không phát dữ liệu sau khi JWT hết hạn.
- Ngắt client hoặc timeout là trường hợp bình thường; không cố viết JSON lỗi vào response SSE đã đóng.
- Lỗi gửi tới một client được xử lý độc lập, không rollback notification đã commit.

Frontend dùng native `fetch`/`ReadableStream.getReader()` và header `Authorization: Bearer ...`; không đưa token vào query, local log hoặc báo cáo. Dùng cơ chế refresh single-flight hiện có; token đổi thì thay kết nối. `LOGOUT_STARTED` đóng stream ngay khi bắt đầu đăng xuất, không đợi request logout hoàn tất.

Parser hỗ trợ UTF-8 bị cắt giữa chunk, LF/CRLF/CR, comment, nhiều dòng `data`, trường `event` và `id`; bỏ event chưa kết thúc ở EOF. Giới hạn kích thước mỗi event 1 MiB.

Reconnect: 2, 4, 8, 16, tối đa 30 giây. Offline dừng kết nối, online thử ngay. Watchdog 45 giây phát hiện stream im lặng. Cleanup abort request, cancel/release reader, hủy timer và gỡ listener.

## Đồng bộ dữ liệu và UI

REST là nguồn số đếm chính xác: tải lần đầu, tải lại khi stream mở/nối lại, nhận notification hoặc thay đổi trạng thái đọc. Không cộng badge trực tiếp theo số SSE event, tránh đếm trùng và race với thao tác đọc.

Các refresh được tuần tự hóa/coalesce; khi có event trong lúc đang tải sẽ tải tiếp một lượt. Hủy/loại kết quả cũ khi đổi tài khoản, bộ lọc hoặc unmount. Khi tải thêm, đồng bộ lại các trang đã mở và dedup theo notification ID.

- Badge unread dùng accent, hiển thị `99+` khi trên 99.
- Panel có Tất cả / Chưa đọc, đọc tất cả, thời gian tương đối, icon cho 4 loại, tải thêm, loading/empty/error/retry.
- Mở panel không đánh dấu đã đọc. Click item chỉ điều hướng sau khi markRead thành công; lỗi giữ panel và phản hồi.
- Escape trả focus về chuông; click/focus ra ngoài đóng panel. Tab/Shift+Tab dùng thứ tự tự nhiên của disclosure.
- Panel rộng tối đa 400px, mobile giới hạn trong viewport. Sidebar đang đóng không nhận pointer hoặc focus, kể cả trong lúc chuyển động.

Điều hướng allowlist:

| refType / type | Đích |
|---|---|
| ORDER / ORDER_NEEDS_ACTION | `/admin/orders?orderId={UUID}` |
| RETURN / RETURN_REQUESTED | `/admin/returns?returnId={UUID}`, trang danh sách chuyển tới detail tương ứng |
| REVIEW / REVIEW_PENDING | `/admin/reviews` |
| INVENTORY / LOW_STOCK_ALERT | `/admin/inventory?variantId={UUID}` |

UUID được kiểm tra; không dùng URL tùy ý từ payload. Bộ lọc variant có nút quay lại toàn bộ tồn kho. Đọc thông báo không gọi API đổi trạng thái order/return.

## Kiểm thử và bằng chứng

Chạy từ frontend:

```powershell
npm run lint
npx tsc --noEmit
npm run build
npm test
```

Chạy từ backend, cần Docker và Chrome cho browser smoke:

```powershell
.\mvnw.cmd clean verify '-Dnotifications.browserSmoke=true'
```

Test PostgreSQL/RabbitMQ dùng container cô lập; không reset dữ liệu ứng dụng. Test HTTP thật mở stream, kiểm tra nhiều tab/admin, payload JSON sau commit, không có event khi rollback, heartbeat định kỳ, account revocation và số kết nối về 0 sau disconnect. Unit test kiểm tra giới hạn tab và timeout theo JWT.

`AdminNotificationPostgresIntegrationTest.realChromeConsumesBackendSseAndRecoversMissedNotifications` chạy `scripts/admin-notifications-browser-smoke.cjs` với Spring HTTP/SSE và PostgreSQL thật. Fixture chỉ tồn tại trong test, không tạo endpoint thử nghiệm trong production. Thao tác tạo notification được điều phối qua pipe của process test, không ghi JWT ra file.

Chrome đã kiểm chứng:

- Badge REST ban đầu 1, mở panel giữ nguyên.
- Backend commit thông báo mới -> badge thành 2 không reload.
- Đọc tất cả -> badge biến mất, bộ lọc chưa đọc rỗng.
- Chọn order -> mở drawer của đúng order được lưu trong PostgreSQL.
- Offline -> tạo notification trong DB -> online tải bù danh sách/count.
- Server đóng stream -> hiển thị reconnect và tự phục hồi.
- Mobile không tràn panel; Escape trả focus; logout đóng stream.
- Request stream dùng JWT header, không có query token; không có page error.

Artifacts gitignored tại `backups/admin-notifications-phase-3/`: `01-desktop-initial.png`, `02-live-event.png`, `03-mobile-notifications.png`, `browser.log`, `report.json`.

Script hồi quy layout `node scripts/admin-layout-browser-smoke.cjs` tiếp tục kiểm tra desktop/mobile bằng API fixture.

## Kết quả kiểm chứng 2026-10-27

- `npm test`: 30 file, 206 test qua; không failure.
- `npm run lint`: qua, không warning.
- `npx tsc --noEmit`: qua. `npm run build` (`tsc -b` + Vite): qua, vẫn có cảnh báo chunk chính trên 500 kB.
- `.\mvnw.cmd -q clean verify '-Dnotifications.browserSmoke=true'`: exit code 0, 489 test; 485 qua, 0 failure/error, 4 skip.
- 4 test skip là opt-in sẵn có: CatalogBrowserSmokeTest (1), ZaloPaySandboxSmokeTest (2), RecommendationComputeBenchmarkTest (1).
- AdminNotificationPostgresIntegrationTest: 12/12 qua, gồm Chrome với backend/PostgreSQL thật; AdminNotificationSseHubTest: 2/2 qua; AdminNotificationConsumerTest: 2/2 qua.
- HTTP tests xác nhận số emitter về 0 sau client disconnect, account revocation và sau browser logout; frontend fake-timer test xác nhận không còn timer sau cleanup.
- Script hồi quy layout desktop/mobile qua, không page error. `git diff --check` qua.

## Giới hạn triển khai

Hub hiện nằm trong bộ nhớ một backend instance, phù hợp mô hình demo hiện tại. Nếu chạy nhiều replica, cần thêm broadcast liên instance; RabbitMQ worker queue cạnh tranh hiện tại không tự phát tới hub ở mọi replica.

SSE không có event log/replay riêng; REST bù dữ liệu đã lưu khi nối lại. Khoảng trống publish nguồn khi broker lỗi lâu vẫn là giới hạn của producer Đợt 2, chưa có transactional outbox.

Đã kiểm thử HTTP local, chưa deploy hoặc kiểm thử HTTPS qua Caddy production. Caddyfile hiện có reverse_proxy; response SSE có header tương thích streaming. Không thay đổi cổng hoặc thêm dịch vụ realtime.

Nguồn kỹ thuật: [Spring MVC asynchronous/SSE](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-ann-async.html), [chuẩn SSE WHATWG](https://html.spec.whatwg.org/multipage/server-sent-events.html#event-stream-interpretation).

## File của đợt này

Backend, dưới `backend/src/main/java/com/conglapdev/fashionecommerce/notification/`:

- Mới: `event/AdminNotificationCreatedEvent.java`, `event/AdminNotificationReadEvent.java`, `service/AdminNotificationSseHub.java`.
- Sửa: `service/AdminNotificationService.java`, `controller/AdminNotificationController.java`.
- Test mới: `backend/src/test/java/com/conglapdev/fashionecommerce/notification/AdminNotificationSseHubTest.java`.
- Test sửa: `backend/src/test/java/com/conglapdev/fashionecommerce/notification/AdminNotificationPostgresIntegrationTest.java`.
- Sửa handler ngắt async sớm: `backend/src/main/java/com/conglapdev/fashionecommerce/shared/exception/GlobalExceptionHandler.java`.

Frontend, dưới `frontend/src/`:

- Mới: `api/adminNotification.ts`, `types/adminNotification.ts`, `utils/sse.ts`, `utils/adminNotifications.ts`, `hooks/useAdminNotificationStream.ts`, `hooks/useAdminNotifications.ts`, `components/admin/AdminNotificationBell.tsx`, `test/sse.test.ts`, `test/admin-notifications.test.tsx`.
- Sửa: `api/client.ts`, `auth/AuthContext.tsx`, `components/AdminLayout.tsx`, `App.css`, `hooks/useAdminDrawer.ts`, `pages/AdminReturnsPage.tsx`, `pages/AdminInventoryPage.tsx`, `test/admin-layout.test.tsx`, `test/return-polling.test.tsx`, `test/returns-ui.test.tsx`.

Khác: `DESIGN.md`, `scripts/admin-notifications-browser-smoke.cjs` (mới), `scripts/admin-layout-browser-smoke.cjs` và tài liệu này.

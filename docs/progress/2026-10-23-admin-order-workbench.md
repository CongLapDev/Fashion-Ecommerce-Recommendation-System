# Cải tiến trải nghiệm quản lý đơn hàng — 23/10/2026

Nhánh `feature/admin-orders-workbench`, tách từ `feature/phase-11-admin-dashboard` tại `614616f`. Chỉ giao phần xử lý đơn hàng; các thay đổi diagram/deployment có trước được giữ ngoài commit này. Không merge/deploy hoặc đóng nghiệm thu Phase11.

## Hành vi mới

- COD chờ xác nhận mở mặc định, cũ nhất trước. Tabs có số đếm toàn hệ thống cho COD/chuẩn bị/bàn giao/đang giao/tất cả; giữ advanced filters, URL và phân trang.
- Bảng hiển thị người nhận/điện thoại, số đơn vị sản phẩm, thời gian chờ, method/payment status, bước tiếp theo. Không cần mở chi tiết để xác nhận/chuẩn bị/bàn giao/hoàn tất.
- Drawer bên phải có liên hệ, sản phẩm/biến thể, breakdown tiền, ghi chú khách và timeline; footer thao tác cố định. Mobile toàn chiều rộng, Escape/focus trap/khôi phục focus.
- Hủy nằm trong menu phụ, lý do bắt buộc. Xác nhận đã giao phải tick xác nhận nhận hàng/thu đủ COD; không tự nhảy trạng thái hoặc thực hiện refund provider.
- Polling30s visible-only chỉ lấy số đếm/latest marker; báo đơn mới, giữ nguyên bảng và nội dung đang nhập. Người dùng chủ động refresh; lỗi giữ dữ liệu trước đó.
- PATCH gửi expectedStatus, backend kiểm dưới Order row lock trước side effects; stale409 reload thay vì replay. Unpaid ZaloPay không được admin advance fulfillment. Không migration, không đổi Customer summary hoặc default newest-first của API cũ.

[Contract đầy đủ](../requirements/06-admin-order-workbench.md), [API addendum](../api/01-current-api.md).

## Kiểm thử tự động

| Gate | Kết quả |
|---|---|
| `cd backend; mvn verify` | BUILD SUCCESS;464 tests,461 passed,3 opt-in skipped,0 failures/errors |
| AdminOrderControllerTest | Admin-only work queue, filter/list enriched response |
| OrderPostgresIntegrationTest | COD vs pending ZaloPay queue, recipient/units, stale expected status trước inventory effects, unpaid online guard |
| `cd frontend; npm run test` | 21 files,128 tests passed;12 workbench cases mới |
| `cd frontend; npm run lint` | PASS, không warning/error |
| `cd frontend; npm run build` | PASS |

Các test frontend mới bao phủ thao tác trực tiếp/single-flight, drawer sản phẩm/liên hệ/history/ghi chú, delivery acknowledgement, reason hủy, stale reload, deep link/tab filters, polling giữ draft và pause hidden, failed refresh giữ banner/bảng; báo đúng khi conflict recovery thất bại và không chờ tải số đếm nền mới mở khóa giao diện.

## Smoke Chrome/API/DB

Harness: `node scripts/acceptance/admin-orders-workbench.cjs`. Backend JAR mới, Chrome headless thật, PG16/Redis7 container tạm và RabbitMQ vhost riêng; Vite/backend cổng45197/45196. Tạo account/catalog fixture ở DB cô lập; các đơn COD được đặt qua cart/checkout API thật và xử lý qua UI/API thật. Một pending ZaloPay fixture chỉ kiểm tra quyền thao tác, không gọi gateway hoặc dùng thẻ sandbox.

**7/7 nhóm kịch bản PASS**, Chrome155, PostgreSQL16.15, Redis7.4.11;0 browser errors. Có kiểm tra cadence30s thật, không rút timer hoặc mock API. Migration V1–V22 thành công ở DB thử; các container/vhost thử đã được dọn.

| Kịch bản live | Bằng chứng |
|---|---|
| COD oldest-first, người nhận/SL, xác nhận ngay tại bảng | [01 desktop](evidence/admin-orders-workbench/01-orders-desktop.png) |
| Drawer sản phẩm/liên hệ/history/ghi chú và chuẩn bị hàng | [02 drawer](evidence/admin-orders-workbench/02-order-drawer.png) |
| Bàn giao → xác nhận nhận hàng/thu COD → DELIVERED/PAID | [03 xác nhận giao](evidence/admin-orders-workbench/03-delivery-confirmation.png); stock100/0 →98/0 cho2 đơn vị |
| Checkout mới qua API thật → notice sau30s, không thay bảng/draft | [04 notice](evidence/admin-orders-workbench/04-new-order-notice.png) |
| Admin khác đổi trạng thái, stale UI nhận409 và reload | [JSON](evidence/admin-orders-workbench/live-acceptance.json), staleActionHttp409 |
| Hủy bắt buộc reason, hoàn reserved; pending ZaloPay không nút xác nhận | [05 tất cả](evidence/admin-orders-workbench/05-orders-all.png); Q98/R2 sau hủy,2 reserved còn lại thuộc đơn khác |
| Mobile390×844, drawer trong viewport, Escape đóng | [06 mobile](evidence/admin-orders-workbench/06-order-mobile.png) |

[Kết quả runtime/DB/cleanup](evidence/admin-orders-workbench/live-acceptance.json), [tổng hợp regression](evidence/admin-orders-workbench/verification.json). Log đầy đủ local ở `backups/admin-orders-maven-20261023.log` và `backups/admin-orders-workbench`; không commit runtime config/secrets. Không dùng kết quả Phase11F cũ thay bằng chứng lượt này.

## File giao trong commit

Backend: AdminOrderController, OrderService, OrderRepository, OrderItemRepository, UpdateOrderStatusRequest; thêm AdminOrderSummaryResponse/OrderWorkQueueResponse và cập nhật hai test controller/PostgreSQL.

Frontend: AdminOrdersPage, order API/types, ReturnDialog focus selector; thêm AdminOrderDrawer, AdminOrderDecision, useAdminOrders, adminOrders helpers và admin-orders-workbench tests. Hai script acceptance, contract/API addendum, báo cáo và bằng chứng nghiệm thu đi kèm.

## Giới hạn

Polling không phải push realtime hoặc event stream; latestOrderId không đếm chính xác mọi đơn mới. Counts toàn hệ thống, list theo filters; refresh giữ filter/page. expectedStatus optional cho client cũ, UI mới luôn gửi. Không bulk actions; không thay luồng return/refund, transport tracking hoặc scheduled completion. Smoke cô lập không tự restart backend localhost8080 hoặc migrate DB người dùng.

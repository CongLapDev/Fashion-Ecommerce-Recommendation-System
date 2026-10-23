# Phase 11B-1 — Backend core hoàn hàng đơn giản

Ngày: 21/10/2026. Nhánh: **feature/phase-11b-1-order-returns**. Local implementation, chưa commit/push/deploy hoặc migrate DB dev/production. Các thay đổi deployment và tài liệu có sẵn trước task được giữ nguyên, không nằm trong phần backend mới.

## 1. Kết quả và phạm vi

- 8 Customer/Admin mappings; xác thực/ownership theo SecurityConfig hiện có, lookup khác chủ trả 404.
- Eligibility dùng Clock server, first DELIVERED history và 7 ngày inclusive; hỗ trợ COMPLETED + PAID, thiếu history/future history bị loại. Một thời điểm đánh giá được dùng cả validate và requestedAt.
- Double-click tạo request trả cùng id, unique order_id và Order lock chống race. Order Return dùng @Version, Admin expectedVersion bắt buộc, quyết định có actor/time/note.
- Approve qua OrderReturn.approve → Order.markReturnedByApprovedReturn, không thay generic OrderStateMachine. Order RETURNED, Return APPROVED, paymentStatus **giữ PAID**; không gọi Payment module/provider refund.
- Kho được nhóm theo variant và khóa theo thứ tự TreeMap UUID giống reserve/release/consume hiện tại. Chỉ tăng quantity; reservedQuantity không thay đổi.
- PromotionFacade trả coupon usage qua shared ReturnCouponReader do Order implement; không import Order repository/entity vào Promotion. Không coupon thì không tạo coupon receipt. Coupon expired/inactive vẫn trả usage, không thay expiry/active.
- Inventory receipt có fingerprint của items đã normalize; cùng payload không restock thêm, khác payload trả conflict. Coupon receipt unique returnId/orderId; usedCount không âm.
- Bất kỳ lỗi kho/coupon làm rollback cả trạng thái, history, counter và receipts.
- PurchaseEligibilityReader đã chỉ nhận DELIVERED/COMPLETED; không cần thêm predicate RETURNED thừa. PostgreSQL tests xác nhận returned item không tạo review mới, review cũ/rating không bị xóa, đơn giao khác cùng sản phẩm vẫn đủ điều kiện.
- **UUID thay Long trong chữ ký mẫu** để khớp schema/API Order/User/Variant hiện hữu. Long chỉ là expectedVersion, không đổi ID của dự án.

Chưa làm: Customer/Admin UI và badge/polling thực tế, notification push/email return, return một phần/đổi hàng, REFUND_PENDING, ghi nhận đã chuyển tiền, refund gateway, dashboard và CTR. GET pending-count/list là backend bền vững để làm inbox sau, không tự khẳng định đã có notification UI.

## 2. Diff chính — migration V19

File mới duy nhất cho migration: [V19__create_order_returns.sql](../../backend/src/main/resources/db/migration/V19__create_order_returns.sql). V1–V18 không sửa.

```diff
+ CREATE TABLE order_returns (
+   id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
+   order_id UUID NOT NULL UNIQUE REFERENCES orders(id),
+   user_id UUID NOT NULL REFERENCES users(id),
+   status VARCHAR(20) NOT NULL CHECK (status IN ('REQUESTED','APPROVED','REJECTED')),
+   reason VARCHAR(1000) NOT NULL, admin_note VARCHAR(1000),
+   requested_at TIMESTAMPTZ NOT NULL, decided_at TIMESTAMPTZ,
+   decided_by UUID REFERENCES users(id), version BIGINT NOT NULL DEFAULT 0,
+   created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
+   updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
+   -- Actual migration also checks decision metadata and nonblank reasons.
+ );
+ CREATE TABLE inventory_return_receipts (
+   return_id UUID PRIMARY KEY REFERENCES order_returns(id),
+   items_fingerprint VARCHAR(64) NOT NULL,
+   created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
+ );
+ CREATE TABLE coupon_return_receipts (
+   return_id UUID PRIMARY KEY REFERENCES order_returns(id),
+   order_id UUID NOT NULL UNIQUE REFERENCES orders(id),
+   coupon_id UUID NOT NULL REFERENCES coupons(id),
+   created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
+ );
```

Đây là excerpt rút gọn để review, không chạy như SQL độc lập. Migration có index status/requestedAt/id cho list/count; FK không cascade xóa receipt/audit vì xóa catalog/order không phải nghiệp vụ của task.

## 3. Diff chính — transaction và khóa

Trong [OrderReturnService](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderReturnService.java):

```diff
+ @Transactional
+ public ReturnSummaryResponse approve(UUID adminId, UUID returnId, ApproveReturnRequest command) {
+   var request = lockOrderThenReturn(returnId);
+   // Same completed decision/note is replayed without side effects.
+   // REQUESTED requires expectedVersion to match.
+   request.approve(adminId, note, clock.instant());
+   inventory.restockReturn(returnId, lines);
+   promotions.revertCouponUsage(request.getOrder().getId(), returnId);
+   returns.flush();
+   return summary(request);
+ }
+ // Scalar order-id lookup does not hydrate Return ahead of Order lock.
+ UUID orderId = returns.findOrderId(returnId).orElseThrow(...);
+ orders.findByIdForUpdate(orderId).orElseThrow(...);
+ returns.findByIdForUpdate(returnId).orElseThrow(...);
```

Inventory locks tất cả variant theo cùng thứ tự deterministic trước mutate; receipt kiểm sau khi giữ stock locks. Coupon lock chạy sau Inventory. JPA có thể flush thay đổi domain trước các SELECT tiếp theo nhưng vẫn trong cùng transaction, không phải đã commit. Receipt unique và @Version bổ sung PESSIMISTIC_WRITE Order/Return.

## 4. Controllers và request contract

| Quyền | Method | URL |
|---|---|---|
| Customer owned | GET | /api/v1/orders/{id}/return-eligibility |
| Customer owned | POST | /api/v1/orders/{id}/return-request |
| Customer owned | GET | /api/v1/orders/{id}/return-request |
| Admin | GET | /api/v1/admin/returns |
| Admin | GET | /api/v1/admin/returns/pending-count |
| Admin | GET | /api/v1/admin/returns/{id} |
| Admin | POST | /api/v1/admin/returns/{id}/approve |
| Admin | POST | /api/v1/admin/returns/{id}/reject |

```diff
+ @RequestMapping("/v1/orders/{orderId}")
+ @GetMapping("/return-eligibility")
+ @PostMapping("/return-request")
+ @GetMapping("/return-request")
+ @RequestMapping("/v1/admin/returns")
+ @GetMapping
+ @GetMapping("/pending-count")
+ @GetMapping("/{id}")
+ @PostMapping("/{id}/approve")
+ @PostMapping("/{id}/reject")
```

Context path /api do application config thêm một lần. Create body `{ "reason": "Không vừa" }`. Approve `{ "expectedVersion": 0, "adminNote": "Đã nhận và kiểm tra" }`; reject `{ "expectedVersion": 0, "reason": "Không đạt điều kiện" }`. Không cho client khai quantity/userId/coupon để tự hoàn. [API chi tiết](../api/01-current-api.md).

Admin detail tách customerName/customerEmail hiện tại từ UserReadPort với shipping snapshot của đơn; contactPhone là shippingPhone, không tự nhận đó là số điện thoại profile hiện tại. Response không có JWT/token/chi tiết ngân hàng.

## 5. File mới/chỉnh sửa trong backend

Tất cả Java dưới `backend/src/main/java/com/conglapdev/fashionecommerce/`:

| Nhóm | File mới |
|---|---|
| Inventory | entity/InventoryReturnReceipt.java; repository/InventoryReturnReceiptRepository.java; service/InventoryReturnService.java; service/ReturnItemCommand.java |
| Order domain/entity/repository | domain/ReturnStatus.java; entity/OrderReturn.java; repository/OrderReturnRepository.java |
| Order DTO | dto/CreateReturnRequest.java; dto/ApproveReturnRequest.java; dto/RejectReturnRequest.java; dto/ReturnEligibilityResponse.java; dto/ReturnSummaryResponse.java; dto/ReturnDetailResponse.java |
| Order service/controller | service/OrderReturnService.java; service/OrderReturnCouponReader.java; controller/OrderReturnController.java; controller/AdminReturnController.java |
| Promotion | entity/CouponReturnReceipt.java; repository/CouponReturnReceiptRepository.java; service/PromotionFacade.java; service/CouponReturnService.java |
| Shared | read/ReturnCouponReader.java |

Các file main chỉnh sửa: inventory/entity/Inventory.java; inventory/service/InventoryFacade.java; inventory/service/InventoryService.java; order/entity/Order.java.

Migration mới: backend/src/main/resources/db/migration/V19__create_order_returns.sql; README migration cập nhật trạng thái.

4 test mới dưới `backend/src/test/java/com/conglapdev/fashionecommerce/`:

- order/service/OrderReturnServiceTest.java.
- order/service/OrderReturnPostgresIntegrationTest.java.
- order/controller/OrderReturnControllerTest.java.
- inventory/service/InventoryReturnServiceTest.java.

Docs đồng bộ: docs/requirements/02-simple-order-return.md, docs/requirements/01-project-overview.md, docs/current-system.md, docs/api/01-current-api.md, docs/implementation-roadmap.md, docs/README.md, phase-11-admin-dashboard.md, README migrations và báo cáo này. Đồng bộ sơ đồ Order/Inventory state, Admin use cases, state README và use-case text. Không chỉnh frontend hoặc file deployment trong task backend.

## 6. Kiểm chứng

Targeted test mới: **37 run / 37 passed / 0 skipped** (16 service, 14 PostgreSQL, 5 MockMvc, 2 inventory unit), exit 0. PostgreSQL container chạy Flyway V1–V19, Hibernate validate; mock các dịch vụ ngoài ở ranh giới test, không dùng H2 để kết luận concurrency/migration.

Full **clean verify: BUILD SUCCESS, exit 0; 421 run / 418 passed / 3 skipped / 0 failures / 0 errors**, kết thúc 00:12:38 +07 ngày 21/10/2026, thời gian 03:00 phút. 3 skip là 2 ZaloPaySandboxSmokeTest opt-in và 1 RecommendationComputeBenchmarkTest opt-in; không gọi là 421 passed. Cả 37 test mới vẫn pass trong full clean gate; không đổi source backend sau gate này.

Log local ignored: [full verify](../../backups/phase11b1/verify.log), [targeted](../../backups/phase11b1/targeted.log). Báo cáo không lấy số test lịch sử làm kết quả mới.

```powershell
# Chạy từ backend; cache Maven đọc từ profile hiện có.
mvn.cmd '-Dmaven.repo.local=C:\Users\ADMIN\.m2\repository' '-Ddebug=false' `
  '-Dlogging.level.root=WARN' '-Dlogging.level.com.conglapdev.fashionecommerce=WARN' `
  '-Dspring.rabbitmq.virtual-host=/phase11b1-20261021-test' `
  '-Dspring.rabbitmq.dynamic=true' clean verify
```

Vhost test do task tạo đã được kiểm tra 6 queue đều 0 ready/0 unacked/0 consumers và xóa đúng vhost sau gate. Không purge/xóa vhost mặc định hoặc DB dev. Testcontainers PostgreSQL được dọn theo lifecycle JUnit. Kiểm tra diff xác nhận V1–V18 không đổi; liên kết docs và whitespace được rà riêng.

Lệnh targeted dùng Maven từ backend với selector `-Dtest=OrderReturnServiceTest,OrderReturnControllerTest,OrderReturnPostgresIntegrationTest,InventoryReturnServiceTest`. Full verify dùng vhost RabbitMQ riêng `/phase11b1-20261021-test`, dynamic=true để khai báo topology; không purge queue hoặc migrate DB dev.

API validator Python có sẵn báo “No API files found” vì scanner không hỗ trợ Java controller; không dùng output đó làm bằng chứng API pass. MockMvc kiểm 8 mappings, JWT roles/ownership/error/validation; PostgreSQL integration kiểm service thực và transaction rollback/concurrency.

Runtime giới hạn: đã thực thi controller trong MockMvc và service trên PostgreSQL Testcontainers. Chưa browser/real provider smoke, chưa migrate DB dev/production. Không chạy frontend gate vì không chỉnh frontend.

Các sửa PlantUML là bổ sung transition/note source đã kiểm; chưa render lại bằng PlantUML trong lượt này.

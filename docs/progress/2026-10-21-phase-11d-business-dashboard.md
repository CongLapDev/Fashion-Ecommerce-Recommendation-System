# Phase 11D — Dashboard kinh doanh, COD và CSV

**ĐÃ HOÀN THÀNH VÀ KIỂM CHỨNG — 21/10/2026**, theo phạm vi yêu cầu Phase 11D.

Nhánh: `feature/phase-11d-admin-dashboard`, kế thừa 11B/11C đã commit. Có trang `/admin`, 8 Dashboard read APIs, SQL aggregates do từng module sở hữu và migration mới V21. Không sửa V1–V20, không chuyển tiền/refund, không đổi thuật toán recommendation hay bật scheduler/freshness mặc định. Các thay đổi deployment có sẵn được giữ riêng.

Contract: [04-admin-business-dashboard](../requirements/04-admin-business-dashboard.md). [Evidence live được lọc thông tin nhạy cảm](evidence/phase-11d-live-acceptance.json). Harness: [dashboard.cjs](../../scripts/acceptance/dashboard.cjs).

## 1. Gate và nghiệm thu

| Gate | Kết quả |
|---|---|
| Backend `clean verify` | **BUILD SUCCESS — 448 tests: 445 passed, 3 opt-in skipped, 0 failures/errors**; 05:23, kết thúc 21:16:28 +07 |
| Tests riêng 11D | 10 PostgreSQL dashboard scenarios + 1 domain allocation; V1–V21 validate, real JWT/MockMvc/SQL |
| Frontend | **97/97 tests trong 15 files; lint và TypeScript/Vite build PASS** |
| HTTP/Chrome + DB thật | **6/6 nhóm PASS**, không page errors; không mock/intercept API; PG16/Redis7 riêng, Rabbit vhost riêng |

Ba backend tests opt-in skipped là ZaloPaySandboxSmokeTest (2) và RecommendationComputeBenchmarkTest (1). Không có test dashboard bị skip, không test provider/card trong task này. Suite có cảnh báo H2 dialect, Testcontainers connection shutdown và lần JVM test thoát chậm sau 30s; đối chiếu kết luận bằng Surefire reports và Maven BUILD SUCCESS, không giấu cảnh báo này. Frontend Happy DOM vẫn cảnh báo Google GIS trong test auth có sẵn; không phải test failure.

| Kiểm chứng | Bằng chứng |
|---|---|
| Doanh thu lịch sử giữ nguyên khi RETURNED/REFUNDED; hàng trả ở kỳ duyệt, không ship | `saleAndReturnUseDifferentPeriodsAndShippingNeverEntersRevenue`, `returnOnlyPeriodIsNegativeAndRefundFlagDoesNotDeductTwice`; live SALE 90.000 − RETURN 180.000 = −90.000, AOV 90.000 |
| Ranh giới ngày VN, thiếu tiền/chưa giao, paid sau giao | `exactVietnamDayBoundaryAndZeroDenominators`, `unpaidAndUnshippedDoNotCountAndLatePaidUsesEvidenceNotUpdatedAt`; 17:00 UTC là đầu ngày VN, kỳ rỗng AOV/cancel null |
| asOf/previous | `asOfExcludesLaterDeliveriesAndApprovalsAndLimitsGrowthWindow`; không cộng giao/duyệt trả/hủy sau cutoff, previous cùng độ dài; legacy hủy thiếu history chỉ tính khi row đã hủy trước cutoff |
| Allocation đến cent và snapshot | `allocationReconcilesEveryCentAndPreservesKnownCategorySnapshots`, `OrderAllocationTest`; 0,03 − 0,01 chia 3 dòng thành 0,01/0,01/0,00; tổng danh mục khớp KPI; live checkout lưu category/net, rename không đổi lịch sử |
| COD operations độc lập kỳ, không lẫn ZaloPay, list filter thật | `codOperationsIgnorePeriodAndZaloPayAndSortOldestFirst`; live đơn COD 50 ngày tuổi vẫn đứng đầu; dashboard link sang orders chỉ có 2 COD PENDING |
| SKU hoạt động và available stock | `stockWarningsOnlyUseActiveProductsAndActiveSkus`; low/out không trùng, exclude INACTIVE product; live available=3, threshold=5 → low=1 |
| Auth/range/bounded data | `dashboardEndpointsRequireAdminValidateRangesAndReturnBoundedData`; anonymous401, Customer403, >366 ngày400; mặc định30 daily rows |
| CSV BOM, formula text, negative numeric | `csvBomInjectionAndNumericNegativeArePreserved`, `dashboard-api.test`; live API bytes EFBBBF, product `=QA Shirt` thành `'=QA Shirt`, −90.000 vẫn numeric; Chrome tải CSV qua client binary |
| UI range/stale/export | `dashboard-ui.test`; filters mặc định30, 7/custom, reject quá dài, giữ số âm khi lỗi, disabled CSV cũ, export dùng ngày/asOf đang hiển thị |
| Poll 30s / hidden / slow request / old responses | `dashboard-polling.test`; không fetch ban đầu khi ẩn, pause và refresh khi hiện, bỏ response filter cũ và queued poll khi ẩn; Chrome quan sát poll thật, 31s hidden không phát sinh request |
| Deep links/mobile/network | Chrome orders dialog/review status, 390×844 không overflow; offline thật giữ report và disable CSV, online Retry hồi phục; không page errors |
| paid_at | Chrome/API Customer login → address/cart/COD checkout → CONFIRMED/PROCESSING/SHIPPED/DELIVERED → COMPLETED; paid_at ghi tại giao và giữ nguyên sau hoàn tất |

## 2. Diff chính

### Financial recognition và SQL ownership

V21 tạo Order-owned views. Đơn hiện RETURNED vẫn có SALE lịch sử; return là event độc lập:

```sql
CASE WHEN delivered_at IS NOT NULL AND paid_evidence_at IS NOT NULL
          AND payment_status IN ('PAID','REFUNDED')
     THEN greatest(delivered_at,paid_evidence_at) END AS recognized_at,
subtotal-discount_amount AS merchandise_amount
-- SALE event_at = recognized_at
-- RETURN event_at = r.decided_at, chỉ r.status='APPROVED'
```

Không dùng `updated_at` để ghi nhận doanh thu. Status chart dùng trạng thái hiện tại khi updated_at <= asOf; nếu mutation sau asOf thì tìm history trước cutoff, thiếu history thì UNKNOWN, tránh suy hiện trạng ngược vào quá khứ hoặc chọn sai giữa các history cùng timestamp. Cancellation fallback legacy cũng phải có updated_at <= asOf. Đây là guard snapshot trạng thái, không thay event recognition.

`DashboardOrderAdapter` thực thi aggregate, thay vì load Order entities:

```sql
SELECT coalesce(sum(CASE WHEN kind='SALE' THEN amount ELSE 0 END),0) sales,
       coalesce(sum(CASE WHEN kind='RETURN' THEN amount ELSE 0 END),0) returns,
       count(*) FILTER (WHERE kind='SALE') deliveries
FROM order_reporting_events
WHERE event_at>=:start AND event_at<:end AND event_at<=:asOf;
-- daily GROUP BY (event_at AT TIME ZONE 'Asia/Ho_Chi_Minh')::date
-- top products/customers GROUP BY snapshot identity, ORDER BY aggregate, LIMIT 5
```

Admin orchestration gọi DashboardOrderReader/UserReader/InventoryReader/ReviewReader/CatalogReader và UserReadPort batch tối đa 5 tên khách. Inventory aggregate qua Catalog-owned `catalog_active_skus`, không import Catalog repository. Có thể trả aggregate theo danh mục; không tải catalog/orders nguyên bảng vào Java RAM.

KPI tại DashboardService:

```java
f.deliveredRevenue().subtract(f.returnDeduction()) // adjusted
divide(f.deliveredRevenue(), f.revenueOrders()) // AOV
divide(BigDecimal.valueOf(f.cancelledOrders()).multiply(BigDecimal.valueOf(100)), f.placedOrders())
// divide: denominator==0 ? null : numerator.divide(BigDecimal.valueOf(denominator),2,RoundingMode.HALF_UP)
// growth null nếu previous<=0/null; tất cả tiền và phần trăm dùng BigDecimal.
```

CSV một outer transaction `readOnly=true, isolation=REPEATABLE_READ`; frontend nhiều HTTP requests có chung asOf, không tuyên bố chúng cùng MVCC snapshot. Late/backdated writes giữa các request vẫn có thể khác nhau; refresh để chốt lại.

### Snapshots khi checkout và thu tiền

```diff
 orders.saveAndFlush(order);
+order.captureLineAllocations(); // ID đã có, phân bổ cent theo UUID
+orders.flush();
-order.markPaid();
+order.markPaid(clock.instant()); // COD DELIVERED
+order.markPaid(result.completedAt()); // ZaloPay callback
```

`markPaid(at)` chỉ ghi paid_at lần đầu. Snapshot category đi từ Catalog reader → CartVariantItem → OrderItemSnapshot → OrderItem. Constructors cũ vẫn tương thích fixtures/callers. Legacy không sửa hàng loạt: dựa history/snapshot có sẵn, thiếu dữ liệu có warning/Unknown.

### Controller và filter thật

```java
@RequestMapping("/v1/admin/dashboard") // context path /api từ config
@GetMapping("/operations")
@GetMapping("/overview")
@GetMapping("/series")
@GetMapping("/top-products")
@GetMapping("/top-customers")
@GetMapping("/customers-overview")
@GetMapping("/recent-orders")
@GetMapping("/export") // text/csv;charset=UTF-8, attachment, no-store
```

Overview/series/top/customers/export bind DashboardQuery(range,from,to,asOf). Operations/recent không dùng kỳ. SecurityConfig hiện có bảo vệ `/v1/admin/**` bằng ROLE_ADMIN, không mở API public.

```diff
 // GET /v1/admin/orders
+@RequestParam(required=false) PaymentMethod paymentMethod
+if (paymentMethod != null) predicates.add(cb.equal(root.get("paymentMethod"), paymentMethod));
```

Frontend `/admin/orders?paymentMethod=COD&status=PENDING` khởi tạo cả hai filters; link mã đơn có `search`/`orderId` mở dialog. `/admin/reviews?status=PENDING` dùng trạng thái từ URL. Không thêm transition RETURNED generic.

## 3. Commands và logs

Chạy PowerShell từ backend/frontend tương ứng; vhost test đã tạo riêng trên RabbitMQ local và cấp quyền guest trước suite:

```powershell
# backend/
mvn.cmd '-Dmaven.repo.local=C:\Users\ADMIN\.m2\repository' '-Ddebug=false' '-Dlogging.level.root=WARN' '-Dlogging.level.com.conglapdev.fashionecommerce=WARN' '-Dspring.rabbitmq.virtual-host=/phase11d-test-20261021' '-Dspring.rabbitmq.dynamic=true' clean verify
# frontend/
npm.cmd test
npm.cmd run lint
npm.cmd run build
# root; cần JAR mới, Docker, Chrome và root pg/puppeteer-core dependencies
node scripts/acceptance/dashboard.cjs
```

Logs local ignored: `backups/phase11d/backend-clean-verify.log`, `frontend-tests.log`, `frontend-lint.log`, `frontend-build.log`, `live-run.log`, `live-backend.log`, `live-vite.log`. Screenshot đã kiểm tra: `live-dashboard-desktop.png`, `live-dashboard-mobile.png`; CSV browser tại downloads-* dưới cùng thư mục ignored. Không có credential/JWT/card trong evidence tracked. Runtime properties có secret được harness xóa sau chạy; container/vhost tạo riêng được dọn, không reset dữ liệu dev.

Các lượt đầu đã phát hiện và sửa SQL alias `day` không hợp lệ, test mock controller thiếu paymentMethod và truy cập Array.at ngoài TS target hiện có. Browser launcher chuyển sang đường dẫn Chrome chuẩn có forward slashes sau một lượt không launch được; không thay Chrome của người dùng. Vhost tạo mới cần `spring.rabbitmq.dynamic=true` để declare queue; lượt thiếu flag đã được chạy lại với cấu hình đúng. Các lượt fail ban đầu không được dùng làm bằng chứng nghiệm thu.

## 4. File list

- [backend/src/main/java/com/conglapdev/fashionecommerce/admin/controller/AdminDashboardController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/admin/controller/AdminDashboardController.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/admin/dto/DashboardOperations.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/admin/dto/DashboardOperations.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/admin/dto/DashboardOverview.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/admin/dto/DashboardOverview.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/admin/dto/DashboardQuery.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/admin/dto/DashboardQuery.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/admin/dto/DashboardTopCustomer.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/admin/dto/DashboardTopCustomer.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/admin/service/DashboardCsv.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/admin/service/DashboardCsv.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/admin/service/DashboardService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/admin/service/DashboardService.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/catalog/service/CartCatalogReader.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/service/CartCatalogReader.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/catalog/service/CartVariantItem.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/service/CartVariantItem.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/catalog/service/DashboardCatalogAdapter.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/service/DashboardCatalogAdapter.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/inventory/service/DashboardInventoryAdapter.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/inventory/service/DashboardInventoryAdapter.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/order/controller/AdminOrderController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/controller/AdminOrderController.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/order/entity/Order.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/entity/Order.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/order/entity/OrderItem.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/entity/OrderItem.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/order/entity/OrderItemSnapshot.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/entity/OrderItemSnapshot.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/order/service/DashboardOrderAdapter.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/service/DashboardOrderAdapter.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderCheckoutTransaction.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderCheckoutTransaction.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderService.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/review/service/DashboardReviewAdapter.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/review/service/DashboardReviewAdapter.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/shared/read/dashboard/DashboardCatalogReader.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/shared/read/dashboard/DashboardCatalogReader.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/shared/read/dashboard/DashboardInventoryReader.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/shared/read/dashboard/DashboardInventoryReader.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/shared/read/dashboard/DashboardOrderReader.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/shared/read/dashboard/DashboardOrderReader.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/shared/read/dashboard/DashboardReviewReader.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/shared/read/dashboard/DashboardReviewReader.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/shared/read/dashboard/DashboardUserReader.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/shared/read/dashboard/DashboardUserReader.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/shared/read/dashboard/ReportWindow.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/shared/read/dashboard/ReportWindow.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/user/service/DashboardUserAdapter.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/user/service/DashboardUserAdapter.java)
- [backend/src/main/resources/db/migration/V21__dashboard_reporting_snapshots.sql](../../backend/src/main/resources/db/migration/V21__dashboard_reporting_snapshots.sql)
- [backend/src/test/java/com/conglapdev/fashionecommerce/admin/DashboardPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/admin/DashboardPostgresIntegrationTest.java)
- [backend/src/test/java/com/conglapdev/fashionecommerce/order/controller/AdminOrderControllerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/controller/AdminOrderControllerTest.java)
- [backend/src/test/java/com/conglapdev/fashionecommerce/order/entity/OrderAllocationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/entity/OrderAllocationTest.java)
- [docs/README.md](../../docs/README.md)
- [docs/api/01-current-api.md](../../docs/api/01-current-api.md)
- [docs/current-system.md](../../docs/current-system.md)
- [docs/database/03-physical-data-design.md](../../docs/database/03-physical-data-design.md)
- [docs/design/sitemap.md](../../docs/design/sitemap.md)
- [docs/progress/2026-10-21-phase-11d-business-dashboard.md](../../docs/progress/2026-10-21-phase-11d-business-dashboard.md)
- [docs/progress/evidence/phase-11d-live-acceptance.json](../../docs/progress/evidence/phase-11d-live-acceptance.json)
- [docs/requirements/04-admin-business-dashboard.md](../../docs/requirements/04-admin-business-dashboard.md)
- [frontend/src/App.tsx](../../frontend/src/App.tsx)
- [frontend/src/api/client.ts](../../frontend/src/api/client.ts)
- [frontend/src/api/dashboard.ts](../../frontend/src/api/dashboard.ts)
- [frontend/src/api/order.ts](../../frontend/src/api/order.ts)
- [frontend/src/components/AdminLayout.tsx](../../frontend/src/components/AdminLayout.tsx)
- [frontend/src/components/DashboardCharts.tsx](../../frontend/src/components/DashboardCharts.tsx)
- [frontend/src/components/DashboardKpis.tsx](../../frontend/src/components/DashboardKpis.tsx)
- [frontend/src/components/DashboardOperationsPanel.tsx](../../frontend/src/components/DashboardOperationsPanel.tsx)
- [frontend/src/components/DashboardTables.tsx](../../frontend/src/components/DashboardTables.tsx)
- [frontend/src/hooks/useDashboardResource.ts](../../frontend/src/hooks/useDashboardResource.ts)
- [frontend/src/pages/AdminDashboardPage.tsx](../../frontend/src/pages/AdminDashboardPage.tsx)
- [frontend/src/pages/AdminOrdersPage.tsx](../../frontend/src/pages/AdminOrdersPage.tsx)
- [frontend/src/pages/AdminReviewsPage.tsx](../../frontend/src/pages/AdminReviewsPage.tsx)
- [frontend/src/test/dashboard-api.test.ts](../../frontend/src/test/dashboard-api.test.ts)
- [frontend/src/test/dashboard-fixtures.ts](../../frontend/src/test/dashboard-fixtures.ts)
- [frontend/src/test/dashboard-polling.test.tsx](../../frontend/src/test/dashboard-polling.test.tsx)
- [frontend/src/test/dashboard-ui.test.tsx](../../frontend/src/test/dashboard-ui.test.tsx)
- [frontend/src/types/dashboard.ts](../../frontend/src/types/dashboard.ts)
- [frontend/src/utils/dashboardLabels.ts](../../frontend/src/utils/dashboardLabels.ts)
- [frontend/src/utils/errors.js](../../frontend/src/utils/errors.js)
- [phase-11-admin-dashboard.md](../../phase-11-admin-dashboard.md)
- [phase-11d-implementation.md](../../phase-11d-implementation.md)
- [scripts/acceptance/dashboard.cjs](../../scripts/acceptance/dashboard.cjs)

Pre-existing deployment files are excluded.

## 5. Giới hạn bàn giao

- V21 kiểm chứng trên database test cô lập; không tự migrate/dev reset/deploy. Giữ các thay đổi deployment có sẵn, chưa commit/push trong task này.
- Đơn legacy thiếu history/paid evidence có cảnh báo và không cộng sale; category thiếu là Unknown. Không “chữa” bằng catalog hiện tại/updatedAt.
- Return APPROVED là điều chỉnh doanh thu hàng hóa, chưa phải dòng tiền đã refund. Chưa có bảng refund completed evidence; không dựng KPI tiền đã hoàn.
- Số user/product/recent/operations là hiện tại, kỳ báo cáo không lọc chúng; nhãn UI/contract giải thích rõ.
- asOf không đóng băng metadata/catalog/user qua nhiều HTTP calls; CSV transaction riêng cho snapshot DB nhất quán. Không temporal audit/materialized reporting store trong phạm vi 11D.
- 11E telemetry recommendation và 11F gate toàn Phase 11 chưa triển khai ở task này.

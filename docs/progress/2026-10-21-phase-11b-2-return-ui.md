# Phase 11B-2 — Customer và Admin UI hoàn hàng đơn giản

Ngày: 21/10/2026. Nhánh: `feature/phase-11b-1-order-returns` (tiếp tục 11B-1). Chưa commit/push/deploy. Không thay migration V1–V19 hoặc migrate database dev/production.

## 1. Chức năng đã triển khai

- Customer tại chi tiết đơn DELIVERED/COMPLETED tự tải eligibility và request; RETURNED cũng tải request để không mất thông tin sau approve. Không có return thì chỉ 404 RETURN_NOT_FOUND được coi là null; lỗi ownership/network không bị che thành chưa gửi.
- Form toàn bộ đơn, reason bắt buộc/trim/max 1000, busy/ref guard chống double submit và disable đóng/submit khi đang gửi. Có ngày hết hạn giờ Việt Nam, pending/approved/rejected, reason/adminNote và ngày quyết định; quá hạn/thiếu history có thông báo.
- APPROVED chỉ ghi **“Đã chấp nhận hoàn hàng (Đã hoàn kho và lượt sử dụng ưu đãi)”**, kèm tiền do cửa hàng xử lý bên ngoài. REFUNDED legacy không được diễn giải giả là đã chuyển tiền: paymentStatusLabel dùng “Cần hoàn tiền thủ công”. System return history note được dịch sang tiếng Việt; note tùy chỉnh giữ nguyên.
- Admin thêm 2 route ROLE_ADMIN: `/admin/returns` và `/admin/returns/:id`. List có filter status, tìm mã/UUID order, phân trang, tên tài khoản/tổng đơn và link detail. Bộ lọc nằm query string, quay lại giữ bộ lọc.
- Detail tách tài khoản hiện tại (customerName/email) với người nhận/địa chỉ/phone snapshot; SKU/size/màu/SL/giá, totals, ngày giao/ngày gửi/reason/note. Không lưu payload return/contact vào localStorage/sessionStorage; auth vẫn dùng cơ chế hiện có.
- Approve cảnh báo admin đã nhận đủ hàng/kiểm tra, không xác nhận chuyển tiền; reject bắt buộc reason. Cả hai gửi expectedVersion, chống double submission, 409 hiển thị lỗi và tự tải lại detail; thất bại tải lại không để lộ nút quyết định trên data cũ.
- Ghi chú approve có nhãn **khách hàng có thể xem**. Không gọi đó là ghi chú nội bộ bí mật vì API/đặc tả cùng trả adminNote cho Customer.
- Sidebar dưới Đơn hàng và topbar có pending badge. Poll 30s khi document.hidden=false, dừng khi ẩn, refresh khi tab hiện và ngay sau quyết định. Nếu count request còn chạy khi có event update, xếp thêm refresh để không mất event. Lỗi giữ số cũ có cảnh báo/thử lại, không giả số 0.
- Data load có generation guard; account/order/return identity đổi thì bỏ response cũ. Modal trap Tab, Escape, trả focus, khóa body scroll và dùng tokens DESIGN.md. Admin mobile nav wrap, bảng scroll trong container.

## 2. File frontend

Tất cả đường dẫn dưới `frontend/src/`.

| Trạng thái | File |
|---|---|
| Mới — API/types | api/return.ts; types/return.ts |
| Mới — logic | hooks/usePendingReturnsCount.ts; hooks/useReturnResource.ts; utils/returnEvents.ts; utils/returnLabels.ts |
| Mới — components | components/CustomerReturnSection.tsx; components/ReturnDialog.tsx; components/ReturnDecisionDialog.tsx; components/ReturnStatusBadge.tsx |
| Mới — pages | pages/AdminReturnsPage.tsx; pages/AdminReturnDetailPage.tsx |
| Mới — tests/fixture | test/return-api.test.ts; test/returns-ui.test.tsx; test/return-polling.test.tsx; test/return-fixtures.ts |
| Sửa | App.tsx; App.css; components/AdminLayout.tsx; pages/OrderDetailPage.tsx; utils/errors.js; utils/orderLabels.ts |

Không thêm dependency hoặc đổi package/lockfile. Các thay đổi deployment có sẵn trước task được giữ nguyên.

## 3. Diff chính để review

### OrderDetailPage và CustomerReturnSection

```diff
+ // Isolate state and pending responses by current identity/order.
+ const { userId } = useAuth()
+ return <OrderDetailContent key={`${userId}:${id}`} id={id} />
+ // Delivered/completed: eligibility; returned: continue showing request result.
+ {(order.status === 'DELIVERED' || order.status === 'COMPLETED' || order.status === 'RETURNED')
+   && <CustomerReturnSection key={order.id} order={order} />}
+ // The form sets a synchronous ref before awaiting the API.
+ if (submitting.current) return
+ submitting.current = true
+ setBusy(true)
+ const result = await createReturnRequest(order.id, { reason })
+ setCreated(result)
```

CustomerReturnSection tách form/status khỏi OrderDetailPage; server giữ quyền quyết định thời hạn, frontend không tự tính lại deadline để bypass eligibility. Chỉ lỗi 409 mới đóng modal/tải lại resource; lỗi mạng giữ reason và có thể thử lại.

### AdminLayout và pending hook

```diff
+ const pending = usePendingReturnsCount()
+ <NavLink to="/admin/returns">Yêu cầu hoàn hàng{badge}</NavLink>
+ // Hook only runs for ready/authenticated ROLE_ADMIN.
+ document.addEventListener('visibilitychange', visibilityChanged)
+ window.addEventListener(RETURN_UPDATED, updated)
+ // visibilityChanged clears the old interval; visible tabs refresh immediately.
+ timer = setInterval(() => { void refresh() }, 30_000)
+ // Decisions notify immediately, with no contact/order payload in the event.
+ notifyReturnUpdated()
```

Hook cleanup interval/listeners, bỏ response từ identity cũ, không overlap các count request. Badge là số REQUESTED chung, không gọi là notification unread cá nhân; không WebSocket/email/push.

### AdminReturnsPage và AdminReturnDetailPage

```diff
+ const load = useCallback(() => getAdminReturns({ status, search, page, size: 20 }), [status, search, page])
+ const { data, loading, error, refresh } = useReturnResource(load)
+ <td>{request.customerName || 'Chưa có tên tài khoản'}</td>
+ <td>{returnMoney.format(request.totalAmount)}</td>
+ <Link to={`/admin/returns/${request.id}?${params}`}>Xem chi tiết</Link>
+ // Detail action payload always carries the loaded version.
+ await approveReturn(id, { expectedVersion: data.request.version, adminNote: note || undefined })
+ // Reject uses expectedVersion + required reason.
+ // On 409: close dialog, retain a clear conflict/business error, reload detail.
```

Các excerpt đã rút gọn; source đầy đủ ở [OrderDetailPage](../../frontend/src/pages/OrderDetailPage.tsx), [AdminLayout](../../frontend/src/components/AdminLayout.tsx), [AdminReturnsPage](../../frontend/src/pages/AdminReturnsPage.tsx), [AdminReturnDetailPage](../../frontend/src/pages/AdminReturnDetailPage.tsx).

## 4. Bổ sung backend nhỏ để đủ contract bảng

11B-1 summary chỉ có orderNumber/userId, không customerName/totalAmount. Thêm 2 field tương thích trong ReturnSummaryResponse, lấy tên theo **batch UserReadPort.findByIds**, Order được EntityGraph fetch trong list; không detail request theo từng dòng từ frontend. Summary ngoài list cho phép customerName=null, detail giữ customerName/email riêng.

File liên quan, dưới `backend/src/`:

- main/java/com/conglapdev/fashionecommerce/order/dto/ReturnSummaryResponse.java.
- main/java/com/conglapdev/fashionecommerce/order/repository/OrderReturnRepository.java.
- main/java/com/conglapdev/fashionecommerce/order/service/OrderReturnService.java.
- test/java/com/conglapdev/fashionecommerce/order/controller/OrderReturnControllerTest.java.
- test/java/com/conglapdev/fashionecommerce/order/service/OrderReturnPostgresIntegrationTest.java.

Không thay approve/return transaction, payment status hoặc schema. 37 backend return tests chạy lại đạt, gồm 14 PostgreSQL Testcontainers tests và assertion tên/tổng tiền list. Full backend 421 test của báo cáo 11B-1 là gate trước bổ sung DTO này; không giả nhận đã chạy lại full suite ở 11B-2.

## 5. Kết quả kiểm chứng

| Gate | Kết quả |
|---|---|
| 18 frontend tests mới | API 8 endpoints/404 phân biệt, Customer guard/deadline/status, Admin version/conflict/list/race, polling/visibility/identity |
| npm run test | **81/81 passed**, 11 test files, exit 0 |
| npm run lint | **0 errors / 0 warnings**, exit 0 |
| npm run build | TypeScript + Vite production build đạt, exit 0; 107 modules |
| npm audit --audit-level=high --offline | Cache audit báo 0 vulnerabilities; không coi là live registry security assessment |
| Static accessibility checker, 8 UI files thay đổi | Không finding; không phải chứng nhận WCAG toàn ứng dụng |
| Backend return selector | **37/37 passed, 0 skipped**, BUILD SUCCESS, exit 0, 21.364s; PostgreSQL Flyway V1–V19/Hibernate validate |

Frontend suite có cảnh báo Happy DOM không tải Google GIS script của các login test cũ; 81 test vẫn pass. Không sửa code login chỉ để tắt cảnh báo.

### Chrome desktop/mobile smoke

Chrome headless mở Vite thật trên cổng 45177. **Mọi API được intercept bằng fixture**; fixture auth không phải login thật, không kết nối backend/provider/dev DB. Không coi đây là live full-stack smoke hoặc bằng chứng chuyển tiền/nhận hàng thật.

- Customer gửi đúng một request, xem REQUESTED rồi APPROVED sau reload, không có nhãn “Đã hoàn tiền”.
- Admin list có tên/tổng tiền, detail tách account và shipping; approve/reject đều chạy một lần, payload có expectedVersion.
- Badge refresh ngay sau quyết định; mobile 390×844 không overflow trang, bảng có scroll riêng; desktop 1440×1100.
- Không page error trong Chrome; 6 screenshot và JSON kết quả, đã xem ảnh detail/mobile/modal để kiểm tra bố cục.

Bằng chứng local ignored (fixture, không có credentials thật): [frontend gates](../../backups/phase11b2/frontend-gates.log), [backend selector](../../backups/phase11b2/backend-return-tests.log), [browser JSON](../../backups/phase11b2/browser-result.json), [script fixture](../../backups/phase11b2/browser-smoke.cjs), [Admin mobile](../../backups/phase11b2/admin-return-mobile.png), [approve modal mobile](../../backups/phase11b2/admin-approve-modal-mobile.png), [Customer approved](../../backups/phase11b2/customer-return-approved.png).

Docs đã đồng bộ đặc tả, roadmap, current-system, API, requirements, sitemap (25 routes), plan/index và use-case return note. Không render lại PlantUML trong lượt UI.

## 6. Giới hạn và bước tiếp

Chưa migrate DB dev/production, chưa smoke live full-stack Customer → Admin → kho/coupon trên backend đang chạy, chưa hoàn tiền thủ công/gateway hoặc dashboard/CTR. API polling là notification vận hành đơn giản, không bổ sung notification center tổng quát. Không tự bật scheduler/freshness hay triển khai production.

Muốn demo với backend thật cần chạy backend source mới và áp V19 qua Flyway theo quy trình môi trường, sau đó dùng tài khoản Customer/Admin riêng kiểm tra vòng đời và đối soát tồn/coupon. Đó là bước kiểm chứng tiếp theo, không giả nhận đã hoàn tất trong report này.

# Phase 11B-3 — Nghiệm thu tích hợp luồng hoàn hàng

Ngày nghiệm thu: **21/10/2026**, nhánh `feature/phase-11b-1-order-returns`.

**11B ĐÃ HOÀN THÀNH VÀ NGHIỆM THU** trong phạm vi hoàn hàng đơn giản đã chốt: Customer gửi yêu cầu → Admin liên hệ/kiểm tra bên ngoài → approve/reject → hoàn kho và lượt coupon atomic/idempotent. Không bao gồm chuyển tiền, refund gateway, dashboard hoặc quản lý người dùng 11C. Đây là nghiệm thu local trên môi trường cô lập, không phải triển khai dev/production hay xác nhận đã nhận hàng/chuyển tiền thật.

## 1. Kết quả và môi trường

| Cổng kiểm chứng | Kết quả lần chạy này |
|---|---|
| Backend `clean verify` | **423 tests: 420 passed, 3 skipped, 0 failures/errors; BUILD SUCCESS**, 4 phút 04 giây, kết thúc 00:58:44 +07 |
| Nhóm test Return | **39 passed**: service 16, PostgreSQL 16, controller 5, inventory 2 |
| Frontend Vitest | **81/81 passed**, 11 files |
| Frontend ESLint / production build | Thành công; lint không có lỗi/cảnh báo |
| API + Chrome live | **10/10 scenario groups PASS**, 01:00:26–01:01:04 +07 |
| Flyway trên DB live cô lập | V1–V19 áp dụng thành công; không sửa V1–V18 |

Backend chạy từ JAR hiện tại trên cổng 45178, Vite 45179. PostgreSQL 16 và Redis 7 dùng container mới, RabbitMQ dùng vhost riêng. Ba tài khoản fixture đăng nhập qua **form UI thật**; API dùng JWT do backend cấp từ các phiên này. Chrome gọi backend thật, **không intercept/mock API**; không mock các service Order/Return/Inventory/Promotion/Review. SMTP không gửi và mail health check được tắt trong cấu hình kiểm thử; không gọi Cloudinary, Google hoặc ZaloPay.

Ba tests skipped là hai `ZaloPaySandboxSmokeTest` cần `zalopay.sandbox.tests`, và một `RecommendationComputeBenchmarkTest` cần `rec.benchmark.enabled`. Không có test Return bị skip. Các exception được cố ý gây ra trong test rollback không phải failures của suite.

## 2. Acceptance checklist

| Yêu cầu | Kết quả và bằng chứng |
|---|---|
| [x] Biên 7 × 24 giờ | PostgreSQL với `Clock.fixed`: `requestAtExactlySevenDaysSucceedsButOneMicrosecondLaterFails` chứng minh đúng 7 ngày gửi thành công, quá 1 µs GET báo hết hạn và POST bị chặn, không tạo hồ sơ. API live kiểm tra hai phía biên ±60 giây, thêm COMPLETED, chưa PAID và chưa giao. `eligibilityUsesFirstDeliveryAndAllowsCompletedAndExactlySevenDays` xác nhận dùng DELIVERED đầu tiên. |
| [x] Chống request trùng | API live gọi `Promise.all` hai POST và một POST tiếp theo: cùng return ID, DB count=1. `duplicateRequestsAreSerializedAndOtherUserIsDenied` kiểm tra transaction đồng thời trên PostgreSQL. |
| [x] Reject | API từ chối reason trắng với HTTP 400; dialog không cho submit khi trống. Chrome Admin từ chối và Customer đọc đúng lý do. Snapshot trước/sau: Order, inventory, coupon, hai receipts và RETURNED history không đổi; Return REJECTED/version 1. |
| [x] Approve atomic, không giả refund | API và Chrome: APPROVED/version 1; Order RETURNED, paymentStatus PAID; hai variant tăng đúng 2 và 1, reserved giữ nguyên. Coupon đã hết hạn/inactive giảm 1→0, expiry và inactive giữ nguyên. Mỗi bảng receipt đúng một dòng gắn return ID; gọi approve lại không cộng/trừ thêm. Đơn không coupon cũng PASS. |
| [x] Review | API eligibility trước approve=true, sau approve=false cho item chưa review; POST review mới bị 403 `ORDER_ITEM_NOT_ELIGIBLE`. Review APPROVED cũ giữ nguyên nội dung/trạng thái và aggregate. PostgreSQL test kiểm tra thêm đơn giao khác cùng sản phẩm vẫn có quyền review. |
| [x] Hai Admin cùng version 0 | Chrome hai phiên Admin cùng mở REQUESTED: A approve → version 1; B reject version 0 → **409 `RETURN_VERSION_CONFLICT`**. B tự đóng dialog, hiện thông báo và tải lại APPROVED; không còn nút quyết định. API approve/reject chạy song song cũng chỉ một thắng, một 409. |
| [x] Rollback | API live gây lỗi `RETURN_COUPON_USAGE_CONFLICT` bằng usedCount=0 trên fixture riêng, sau bước restock. Snapshot toàn bộ trước/sau giống nhau: REQUESTED/version 0, DELIVERED/PAID, kho/reserved giữ nguyên, không receipt hoặc RETURNED history. PostgreSQL kiểm tra thêm thiếu coupon/variant. |
| [x] Inbox, badge và thông tin Customer | Chrome Customer tạo → Admin inbox thấy mã đơn, tên và tổng tiền. Pending count/badge **5→6→5** sau tạo/approve; số 5 ban đầu là các fixture REQUESTED khác. |
| [x] Phân quyền và UI | Customer gọi Admin API bị 403, người khác xem đơn bị 404. Chrome không có page errors; Customer mobile 390×844 không tràn ngang; approved không hiển thị “Đã hoàn tiền”. |

Test class: [OrderReturnPostgresIntegrationTest](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/service/OrderReturnPostgresIntegrationTest.java), [OrderReturnServiceTest](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/service/OrderReturnServiceTest.java), [OrderReturnControllerTest](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/controller/OrderReturnControllerTest.java), [InventoryReturnServiceTest](../../backend/src/test/java/com/conglapdev/fashionecommerce/inventory/service/InventoryReturnServiceTest.java). Browser/component conflict guard còn được kiểm tra trong `frontend/src/test/returns-ui.test.tsx`.

## 3. Đối soát DB sau approve và retry

Fixture `approve` có order ID `d7245984-0c4b-4682-8745-6816a9806642`, return ID **`46022444-349a-4c1b-a20e-687a4b1c02e0`**. Dữ liệu được đọc trực tiếp từ PostgreSQL qua `pg`, không suy từ response API.

| Dữ liệu | Trước | Sau approve và replay |
|---|---|---|
| Return | REQUESTED / version 0 | APPROVED / version 1 |
| Order / payment | DELIVERED / PAID | RETURNED / PAID |
| Variant `a2a39c2b-ba51-4e58-9f75-ac95c18aa314` | quantity 10 / reserved 3 | quantity **12** / reserved **3** |
| Variant `f2702f4d-8d76-4bc3-8892-1da50ea03a2b` | quantity 20 / reserved 4 | quantity **21** / reserved **4** |
| Coupon usedCount | 1 | **0** |
| Coupon expiry / active | 2026-10-19T18:00:54.648Z / false | Giữ nguyên |
| `inventory_return_receipts` | 0 | 1, return_id đúng ID trên |
| `coupon_return_receipts` | 0 | 1, return_id đúng ID trên; order_id đúng đơn; coupon_id `478a7a09-462a-40a9-bef7-f15dd721e372` |
| RETURNED history | 0 | 1; ghi rõ chưa xác nhận refund |

Fingerprint inventory receipt: `af7358c5c58db5a3b175ef55d2a4c38df61e903481253673438d1dde34df3b6d`.

[Bằng chứng JSON được lưu cùng tài liệu](evidence/2026-10-21-phase-11b-3-live.json) chứa thời điểm, status HTTP, scenarios, snapshots trước/sau, receipts, rollback, kết quả race, badge và Flyway. Không lưu password/JWT hoặc thông tin khách thật. Fixture DB đã được dọn sau khi chụp bằng chứng.

## 4. Lệnh tái hiện và logs

Từ `backend`, chuẩn bị vhost test riêng trước khi chạy full suite để listener không dùng queue dev:

```powershell
docker exec fashion_ecommerce_rabbitmq rabbitmqctl add_vhost /phase11b3-suite-20261021
docker exec fashion_ecommerce_rabbitmq rabbitmqctl set_permissions -p /phase11b3-suite-20261021 guest '.*' '.*' '.*'
mvn.cmd '-Dmaven.repo.local=C:\Users\ADMIN\.m2\repository' '-Ddebug=false' '-Dlogging.level.root=WARN' '-Dlogging.level.com.conglapdev.fashionecommerce=WARN' '-Dspring.rabbitmq.virtual-host=/phase11b3-suite-20261021' '-Dspring.rabbitmq.dynamic=true' clean verify
docker exec fashion_ecommerce_rabbitmq rabbitmqctl list_queues -p /phase11b3-suite-20261021 name messages consumers
docker exec fashion_ecommerce_rabbitmq rabbitmqctl delete_vhost /phase11b3-suite-20261021
```

Từ `frontend`:

```powershell
npm.cmd run test -- --run
npm.cmd run lint
npm.cmd run build
```

Từ root, sau khi JAR được build:

```powershell
node scripts/acceptance/order-returns.cjs
```

[Harness live](../../scripts/acceptance/order-returns.cjs) dùng dependencies `pg`/`puppeteer-core` đã có, Docker/PostgreSQL/Redis và Chrome Windows; không thêm dependency. Cần RabbitMQ dev đang chạy với local guest, hai cổng 45178/45179 trống; có thể đổi tên container bằng `ACCEPTANCE_RABBIT_CONTAINER`, Chrome bằng `CHROME_PATH`. Harness preflight cổng, sinh credentials ngẫu nhiên trong file ignored, tạo data mới và chỉ dọn container/vhost do chính lượt chạy tạo. Không reset/reseed DB dev.

Logs local ignored tại `backups/phase11b3/`: `backend-verify.log`, `frontend-test.log`, `frontend-lint.log`, `frontend-build.log`, `live-run.log`, `live-backend.log`, `live-vite.log`, `live-acceptance.json`. Ảnh: `live-admin-inbox.png`, `live-customer-approved-mobile.png`, `live-customer-rejected.png`, `live-admin-stale-409.png`.

Lượt live cuối dọn thành công PostgreSQL/Redis test, RabbitMQ vhost riêng và Java/Vite/Chrome. Vhost full-suite có sáu queues đều 0 messages/0 consumers trước khi xóa. Ba container dev vẫn chạy; cổng 45178/45179 không còn listener. File cấu hình tạm chứa secrets đã xóa.

## 5. Sửa lỗi phát hiện và danh sách file 11B-3

- `OrderReturnService.java`: giữ replay cùng action/note; nếu quyết định trái kết quả với version cũ, kiểm tra version trước khi trả lỗi terminal để trả đúng `RETURN_VERSION_CONFLICT`. Với version mới nhưng cố đổi quyết định, vẫn trả `RETURN_ALREADY_DECIDED`. Không đổi thứ tự khóa Order → Return → Inventory → Coupon.
- `OrderReturnPostgresIntegrationTest.java`: cập nhật expectation race, thêm test stale decision/replay và biên 7 ngày ±1 µs.
- `scripts/acceptance/order-returns.cjs`: harness live có API, Chrome, đối soát DB và cleanup.
- Báo cáo này và `docs/progress/evidence/2026-10-21-phase-11b-3-live.json`: evidence nghiệm thu.
- `docs/requirements/02-simple-order-return.md`, `phase-11-admin-dashboard.md`: chốt hoàn thành 11B, cập nhật semantics conflict và bàn giao 11C.
- `docs/api/01-current-api.md`, `docs/current-system.md`, `docs/implementation-roadmap.md`, `docs/README.md`: đồng bộ trạng thái và liên kết nghiệm thu.

Không tạo migration mới ở 11B-3; V19 từ 11B-1 đã chạy trên DB nghiệm thu. Các thay đổi deployment và các file 11B-1/11B-2 có sẵn trong worktree được giữ nguyên; không commit/push trong lượt này.

## 6. Điều kiện chuyển sang 11C

**Đủ điều kiện bắt đầu triển khai 11C**; các việc dưới đây thuộc 11C, chưa được tuyên bố hoàn thành:

1. Read-only preflight schema/data môi trường đích trước migration; source đang V19, migration mới phải tiếp sau version thực tế, không sửa V1–V19 đã áp dụng.
2. Chốt User Admin list/detail/filter/ban/unban và audit reason; dùng contract giữa User/Auth, không cấp role hoặc xác minh email tùy tiện.
3. Thêm securityVersion, revoke refresh và kiểm tra status/version cho protected access token. Test token cũ bị chặn cả sau unban; không chỉ dựa UI. Bảo vệ self-ban và admin hoạt động cuối cùng, kể cả ban chéo đồng thời.
4. Recompute đặt tại user detail, tái sử dụng endpoint từng user hiện có; có feedback thực tế, `RECOMPUTE_IN_PROGRESS`/`RECOMPUTE_UNAVAILABLE`, computedAt/candidateCount và cold-start. Không thêm nút recompute toàn hệ thống.
5. Phân biệt **freshness cooldown 60 giây** với **scheduler batch 6 giờ**: 60 giây không phải thời gian chạy compute hoặc lịch batch mới. Hai tính năng mặc định `false` trong base config; 11B không bật hoặc đổi cấu hình này. Cần kiểm tra effective config và đo runtime riêng khi triển khai 11C.
6. Đưa token-before-ban, refresh, ban/unban, concurrency last-admin, recompute conflict/cold-start vào acceptance matrix 11C. Dashboard/CTR và refund tiền tiếp tục ngoài phạm vi 11B.

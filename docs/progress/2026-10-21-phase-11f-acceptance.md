# Phase 11F — Nghiệm thu tích hợp và bàn giao

Ngày21/10/2026 · Nhánh `feature/phase-11-admin-dashboard` · **PHASE 11 HOÀN THÀNH VÀ SẴN SÀNG MERGE trong phạm vi đã chốt**.

Readiness này áp dụng cho returns, users/security/recompute, dashboard/CSV và telemetry/metrics. Chưa commit/push/merge/deploy; chưa migrate DB dev/staging/production. Ghi nhận chuyển tiền thủ công và refund gateway vẫn là phần đề xuất, không được gọi là đã triển khai.

## Gate cuối cùng

| Gate | Kết quả thực thi mới |
|---|---|
| Backend `clean verify` | Exit0, BUILD SUCCESS; 458 tests: **455 passed, 3 opt-in skipped**, 0 failures/errors; 03:42, kết thúc22:27:12+07 |
| Frontend `npm run test` | Exit0, **111/111**, 18 files; 7.32s; không cảnh báo |
| Frontend `npm run lint` | Exit0, không lỗi/cảnh báo |
| Frontend `npm run build` | Exit0, TypeScript/Vite thành công; JS457.19kB, không cảnh báo |
| Browser smoke tổng | **7/7 nhóm PASS**, 15 screenshots; 22:29:53–22:30:45+07; browserErrors rỗng |
| Migration | V1–V22 liên tục, Flyway success22/22; V1–V18 khớp HEAD (chuẩn hóa CRLF/LF để đối chiếu nội dung); không repair/reset |
| Hygiene | Changed + untracked nonignored files được quét; không phát hiện private key/provider key/JWT literal/thẻ sandbox/credential file; diff whitespace sạch |

[Regression JSON](evidence/phase-11f/regression.json), [browser/HTTP/DB evidence](evidence/phase-11f/live-acceptance.json), [audit/hash migration](evidence/phase-11f/audit.json), [CSV thực tải](evidence/phase-11f/dashboard.csv).

Backend còn cảnh báo nền về dialect khai báo dư, Java-agent/CDS và stacktrace từ các test cố tình gây lỗi rollback. Không gọi backend log sạch hoàn toàn: gate là BUILD SUCCESS và không test failure/error. Lỗi Surefire shutdown timeout và cảnh báo Hikari kết nối đã đóng của lượt đầu đã được xử lý; không xuất hiện ở lượt cuối. Ba test skip là hai method `ZaloPaySandboxSmokeTest` và một `RecommendationComputeBenchmarkTest`; không coi là passed hoặc bằng chứng thanh toán provider.

## Môi trường và cách chạy

Chrome thật headless `Chrome/155.0.8059.85`, Spring Boot JAR thật, PostgreSQL16.15, Redis7.4.11 và RabbitMQ vhost riêng. Không intercept/mock API. Backend45186/API context `/api`, Vite45187. Fixture accounts/catalog được seed SQL trên database tạm; đơn được tạo qua checkout thật với COD/coupon, rồi Admin API chuyển tuần tự tới DELIVERED để có consumption, PAID và PURCHASE thật. Các thao tác nghiệm thu chính thực hiện qua UI Customer/Admin trong browser context riêng.

Mỗi lần chạy tạo password/JWT secret ngẫu nhiên trong file runtime gitignored; không đưa token/key vào evidence. Scheduler/freshness giữ false; order expiration/ZaloPay reconciliation tắt trong môi trường cô lập. Không dùng thẻ sandbox hoặc SMTP/provider thật; lỗi gửi email tới SMTP local không thuộc nghiệm thu chuyển thư. Nghiệm thu không đụng dữ liệu dev hoặc Cloudinary. PostgreSQL/Redis containers, processes và Rabbit vhost riêng được dọn sau khi chạy; runtime.properties bị xóa.

Full regression từ root, PowerShell (Maven chạy trong `backend`):

```powershell
docker exec fashion_ecommerce_rabbitmq rabbitmqctl add_vhost /phase11f-test-20261021
docker exec fashion_ecommerce_rabbitmq rabbitmqctl set_permissions -p /phase11f-test-20261021 guest '.*' '.*' '.*'
cd backend
mvn.cmd '-Dmaven.repo.local=C:\Users\ADMIN\.m2\repository' '-Ddebug=false' '-Dlogging.level.root=WARN' '-Dlogging.level.com.conglapdev.fashionecommerce=WARN' '-Dspring.rabbitmq.virtual-host=/phase11f-test-20261021' '-Dspring.rabbitmq.dynamic=true' clean verify
cd ../frontend
npm.cmd run test
npm.cmd run lint
npm.cmd run build
cd ..
node scripts/acceptance/phase11.cjs
node scripts/acceptance/phase11-audit.cjs
git diff --check
docker exec fashion_ecommerce_rabbitmq rabbitmqctl delete_vhost /phase11f-test-20261021
```

Repo Maven cache path có thể thay bằng đường dẫn local của máy chạy. Cần Docker Desktop, RabbitMQ container, JDK21, root Node dependencies (`pg`, `puppeteer-core`) và frontend dependencies đã cài. `CHROME_PATH` và `ACCEPTANCE_RABBIT_CONTAINER` có thể override. Browser harness tự tạo Rabbit vhost khác, không dùng vhost regression hoặc purge dev. Đọc [payment-fixture rules](../testing/payment-sandbox-fixtures.md) trước khi mở rộng sang provider sandbox; lượt11F này dùng COD.

Raw logs trên máy nghiệm thu: `backups/phase11f/backend-verify-final.log`, `frontend-test.log`, `frontend-lint.log`, `frontend-build.log`, `browser-run.log`. Log được Git ignore; regression JSON lưu hash và JAR SHA256, xác nhận JAR browser dùng trùng build cuối. Surefire XML nằm `backend/target/surefire-reports`. Muốn tái lập phải chạy harness, không dùng raw credential/config của lần cũ.

## Checklist và đối soát xuyên suốt

| Nhóm | Thao tác và bằng chứng | Kết quả |
|---|---|---|
| 11B request/inbox | Customer login UI, mở DELIVERED/PAID, gửi toàn đơn; Admin badge0→1, list/detail có đúng khách và đơn | PASS |
| 11B approve | Admin xác nhận nhận đủ/đạt chuẩn; Customer thấy APPROVED/Đã trả hàng, không có nhãn Đã hoàn tiền | PASS |
| 11C security | Users search/detail có đơn vừa trả; khóa/mở khóa có reason; old JWT401 ngay sau ban và vẫn401 sau unban; UI login mới200 | PASS |
| 11C recompute | Nút Tính lại gợi ý chạy engine thật trên hành vi từ checkout; lastComputedAt mới, candidateCount14, cacheAvailable=true | PASS |
| 11D financial/CSV | Cùng đơn giữ SALE, phát sinh RETURN tại decidedAt; COD pending2, oldest trước, không đưa ZaloPay vào queue; tải CSV BOM, UI/API/CSV cùng window/asOf | PASS |
| 11E exposure/click | Home/PDP card đã tải, dwell được hook ghi; fast-click trước1s tạo implicit impression+click; token server-signed được backend chấp nhận | PASS |
| 11E metrics | UI totals, placement và Top min1 đối chiếu cùng cohort DB/asOf; mọi click có impression parent; không thêm IMPRESSION/CLICK vào user_events | PASS |

Không thay thế các ma trận biên/race/rollback bằng 7 nhóm happy path này: backend regression vẫn bao gồm `OrderReturnServiceTest`, `OrderReturnPostgresIntegrationTest`, `AdminUserPostgresIntegrationTest`, `UserSecurityTokenValidatorTest`, `UserFreshnessTrackerTest`, `DashboardPostgresIntegrationTest`, `TelemetryPostgresIntegrationTest`; frontend có returns/user/dashboard/telemetry/transport tests. Các báo cáo [11B-3](2026-10-21-phase-11b-3-acceptance.md), [11C](2026-10-21-phase-11c-users-security-recompute.md), [11D](2026-10-21-phase-11d-business-dashboard.md), [11E](2026-10-21-phase-11e-recommendation-telemetry.md) giữ bằng chứng riêng từng mốc.

Đơn có2 dòng: 2×100.000 + 1×100.000, coupon10%=30.000, ship30.000. Tổng thu COD300.000 nhưng doanh thu hàng hóa270.000. Sau nhận đủ hàng và approve:

| Đối soát | Trước approve | Sau approve |
|---|---|---|
| Order / payment | DELIVERED / PAID | RETURNED / PAID |
| Return / version | REQUESTED / 0 | APPROVED / 1 |
| Variant mua2 | quantity98 / reserved0 | quantity100 / reserved0 |
| Variant mua1 | quantity99 / reserved0 | quantity100 / reserved0 |
| Coupon used_count | 1 | 0, expires_at giữ nguyên |
| Receipt | Chưa có | 1 inventory receipt + 1 coupon receipt, cùng returnId và đúng orderId/couponId |
| Doanh thu giao hàng | 270.000 | 270.000 |
| Điều chỉnh hàng trả | 0 | 270.000 |
| Doanh thu sau điều chỉnh | 270.000 | 0 |

JSON giữ UUID, inventory rows, receipt fingerprint và SALE/RETURN event_at để đối chiếu. Reserved0 ở fixture liên hoàn vì delivery đã consume; regression riêng kiểm chứng reserved khác0 vẫn giữ nguyên. Sales/returns của cùng đơn trong kỳ này không thay thế case bán kỳ trước/trả kỳ này đã kiểm chứng ở11D. Không có order/payment REFUNDED hoặc bằng chứng chuyển tiền.

Telemetry cuối: 11 impressions, 1 clicked impression, **CTR9,09%**; HOME6/1 (16,67%), PDP5/0 (0%). CTR tổng là1/11, không lấy trung bình hai tỷ lệ. UI/SQL/Top min1/placement cùng asOf khớp; default Top20 vẫn giữ nguyên, test đổi ngưỡng1 để xem dữ liệu mẫu. Snapshot telemetry ở bước scroll có thể ít hơn snapshot metrics sau khi đóng tab/flush batch cuối; đối soát dùng metrics.dbCounts tại cùng asOf. Đây là fixture nhỏ, không chứng minh hiệu quả recommendation trên khách thật.

## Ảnh chụp từng bước

Ảnh chỉ chứa tài khoản/catalog giả, không chứa token/credential/thẻ. Ảnh full-page giữ được cả thông tin đơn và các trạng thái nghiệp vụ.

| Bước | Screenshot |
|---|---|
| 1. Customer mở đơn DELIVERED/PAID | [01-customer-delivered-paid](evidence/phase-11f/01-customer-delivered-paid.png) |
| 2. Customer gửi yêu cầu | [02-customer-return-requested](evidence/phase-11f/02-customer-return-requested.png) |
| 3. Admin inbox/badge | [03-admin-return-inbox](evidence/phase-11f/03-admin-return-inbox.png) |
| 4. Chi tiết khách và toàn bộ đơn | [04-admin-return-detail](evidence/phase-11f/04-admin-return-detail.png) |
| 5. Admin approve | [05-admin-approved](evidence/phase-11f/05-admin-approved.png) |
| 6. Customer APPROVED, payment giữ PAID | [06-customer-approved-paid](evidence/phase-11f/06-customer-approved-paid.png) |
| 7. Users search | [07-admin-users-search](evidence/phase-11f/07-admin-users-search.png) |
| 8. Ban tài khoản | [08-admin-user-banned](evidence/phase-11f/08-admin-user-banned.png) |
| 9. Unban, yêu cầu phiên mới | [09-admin-user-restored](evidence/phase-11f/09-admin-user-restored.png) |
| 10. Recompute và lịch sử mua | [10-admin-recomputed](evidence/phase-11f/10-admin-recomputed.png) |
| 11. Dashboard/CSV cùng số liệu | [11-dashboard-csv-reconciled](evidence/phase-11f/11-dashboard-csv-reconciled.png) |
| 12. Home viewport | [12-home-viewport](evidence/phase-11f/12-home-viewport.png) |
| 13. PDP sau fast-click | [13-pdp-viewport](evidence/phase-11f/13-pdp-viewport.png) |
| 14. Admin metrics/Top/placement | [14-admin-recommendation-metrics](evidence/phase-11f/14-admin-recommendation-metrics.png) |
| 15. Metrics mobile không tràn ngang | [15-admin-metrics-mobile](evidence/phase-11f/15-admin-metrics-mobile.png) |

## Các chỉnh sửa trong 11F

- `scripts/acceptance/phase11.cjs`: khởi tạo/dọn môi trường, Flyway22/22, service versions, real Chrome, lỗi/exit code và sanitized evidence.
- `scripts/acceptance/phase11-flow.cjs`: một kịch bản liên hoàn cùng customer/order; CSV thật và đối chiếu kho/coupon/finance/telemetry. Sửa download policy đúng Admin browser context sau lượt đầu timeout lưu file (API lúc đó đã200).
- `scripts/acceptance/phase11-audit.cjs`: quét tracked diff + untracked nonignored, migration continuity/hashes, xác nhận `.env`/sandbox cards/runtime ignored. Scan toàn nội dung file còn phát hiện một password cố định của integration fixture cũ; đã đối chiếu HEAD, không phải secret runtime hoặc thay đổi mới. Detector là kiểm tra heuristic cùng review diff, không chứng nhận tuyệt đối không có mọi loại secret.
- `frontend/src/test/setup.ts`: stub Google client ID rỗng cho password-auth unit tests; không tải SDK ngoài từ `.env`, không che console warning và không thay login production.
- `frontend/src/components/DashboardCharts.tsx`: thêm marker số đơn giao để kỳ chỉ1 ngày vẫn thấy điểm dữ liệu; đã chạy lại frontend gate và browser sau sửa.
- 16 Spring Boot Testcontainers classes thêm `DirtiesContext(AFTER_CLASS)` để không giữ context/pool của container đã dừng tới lúc JVM shutdown: Dashboard, AuthMerge, Search, Inventory, Order/Checkout/Expiration, Payment, Promotion, RecommendationOnline, PreferenceSnapshot, Telemetry, Review/ReviewRuntime, AdminUser, UserEventIndex. Không đổi production transaction/locking/ranking.
- Đồng bộ `phase-11-admin-dashboard.md`, `README.md`, `docs/current-system.md`, `docs/api/01-current-api.md`, `docs/design/sitemap.md`, `docs/implementation-roadmap.md`, `docs/README.md`, migration README; thêm report/evidence và `phase-11f-acceptance.md`. D/E file list riêng ở report tương ứng; danh sách đường dẫn 11F đầy đủ trong [changed-files](evidence/phase-11f/changed-files.json).

## Đóng gói commit và merge — hướng dẫn, chưa thực hiện

Worktree giữ thay đổi hạ tầng có trước: `.gitignore`, `.gitattributes`, Dockerfile/.dockerignore, application-prod.yml, infrastructure/production và deployment docs/progress. Những file này chưa được Phase11F nghiệm thu production. Tách chúng khi review/stage; không dùng `git add .`. Chưa có staged changes tại bàn giao.

1. Review file lists của11D/11E/11F và các phần dùng chung; stage các đường dẫn Phase11 đã duyệt. Tạo commit theo phần business dashboard, telemetry, rồi QA/docs nếu cần; bảo đảm file mới/read ports/tests/evidence không bị bỏ sót.
2. Chạy `git diff --cached --name-status`, `git diff --cached --check`, review diff + credential scan. Mỗi lần sửa business logic sau gate phải chạy lại test/smoke liên quan.
3. Khi được yêu cầu publish: `git fetch origin --prune`; so base với `origin/dev`, xử lý conflict bằng source/contracts hiện hành, không force-push. Push nhánh `feature/phase-11-admin-dashboard`, mở PR vào `dev`, gắn report11F; đối chiếu HEAD/local/origin và danh sách file trong PR trước merge.
4. Chỉ merge sau review/CI đạt. Sau merge đối chiếu commit/file list trên remote, không coi push nhánh là đã merge hoặc deploy.

## Migrate staging/production — hướng dẫn, chưa thực hiện

1. Xác nhận đúng DB đích và backup database có thể restore. Đọc `flyway_schema_history`, đối chiếu migrations/checksums; không sửa V1–V18, không `repair`, reset/seed hoặc `docker compose down -v` để né lỗi. Nếu DB đã có V19/V20 thì chỉ áp dụng phần còn thiếu, không chạy lại SQL thủ công.
2. Deploy backend artifact có V1–V22 theo quy trình môi trường; Flyway do ứng dụng quản lý chạy migrations pending theo thứ tự và JPA validate. V19 returns/receipts; V20 security_version/history; V21 snapshots/reporting views; V22 telemetry/schema_version/eligible-customer view. Kiểm tra disk/time/locking cho index và snapshot update trên dữ liệu staging trước production.
3. Sau startup kiểm tra health, Flyway22/22 success, không validation/checksum error, đăng nhập Admin mới và protected API. Các JWT legacy thiếu version tương đương0; version tăng khi ban khiến phiên cũ bị chặn; unban không phục hồi phiên đó.
4. Giữ `RECOMMENDATION_SCHEDULER_ENABLED=false`, `RECOMMENDATION_FRESHNESS_ENABLED=false` trừ khi có cấu hình bật riêng. Khóa HMAC lấy secret riêng nếu cấu hình, nếu không dùng JWT secret đã domain-separate; không đưa signing secret vào Vite/client. Analytics LIVE chỉ cho traffic thực; automation trên môi trường chia sẻ phải dùng server provenance TEST hoặc DB riêng.
5. Snapshot legacy schema1 không được giả thành covered; recompute có kiểm soát để sinh schema2. Đơn cũ thiếu delivery/payment/category evidence được loại hoặc đánh lịch sử chưa đầy đủ theo contract11D; không backfill danh mục hiện tại thành lịch sử chắc chắn. Telemetry legacy không được backfill thành exposure thật.
6. Deploy frontend cùng contract mới; smoke Customer/Admin bằng tài khoản staging, kiểm tra receipts/KPI/CSV/token và telemetry. Trên production dùng dữ liệu đã được phê duyệt; không chạy harness fixture vào production. SMTP, ZaloPay hosted payment, Cloudinary và quy trình chuyển tiền ngoài hệ thống cần nghiệm thu riêng nếu cấu hình môi trường thay đổi.
7. Nếu deployment lỗi, dừng rollout và kiểm tra migrations đã áp dụng trước khi rollback app; không giả định mọi migration có down migration. Khôi phục DB từ backup chỉ theo kế hoạch phục hồi đã duyệt, có đánh giá mất dữ liệu sau backup.

Nợ ngoài phạm vi tiếp tục giữ ở roadmap: refund gateway/manual-money record, outbox, module-cycle refactor, freshness đa instance/lease fencing, cart bulk hydration/exclusion, CI/deployment nghiệm thu và đánh giá relevance/causal uplift khách thật. Các hạng mục đó không làm APPROVED trở thành xác nhận hoàn tiền.

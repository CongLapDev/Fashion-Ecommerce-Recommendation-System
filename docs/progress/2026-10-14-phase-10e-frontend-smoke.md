# Phase 10E — Widget gợi ý, runtime smoke và hướng dẫn triển khai

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](../../docs/current-system.md) và [bảng coverage](../../docs/00-documentation-audit.md) trước khi sử dụng.


Ngày thực hiện: **2026-10-14**. Nhánh: `feature/phase-10-recommendation`.
Mốc đầu vào: `6d9907f` (10D), tiếp nối `bf735be` (10C), `4145145` (10B).
Nguồn công thức và contract: [Spec 09](../architecture/09-two-tier-recommendation-engine.md), giữ nguyên.

## 1. Phạm vi và giải trình

| Hạng mục | Triển khai |
|---|---|
| API client | `frontend/src/api/recommendation.ts`: kiểu response, query `k`/`excludeProductId`, giữ thứ tự serving; dùng client chung để đính JWT và session |
| Best-effort | Dùng cờ hiện có của `api()` để bỏ refresh/retry 401 riêng cho recommendation; không thay hành vi Auth/Cart/Catalog; response sai shape cũng được coi là lỗi |
| Hook | `useRecommendations`: một request mỗi mount/exclusion, không polling; reuse promise trong StrictMode; bỏ response cũ sau đổi PDP/unmount |
| Widget | `RecommendationSection`: đợi Auth ready, skeleton 4 thẻ, load detail song song, giữ thứ tự, bỏ detail bị lỗi; không còn sản phẩm thì ẩn cả section |
| UI | Dùng nguyên `ProductCard`; grid 2/3/4 cột; personalized có title “Gợi ý cho bạn”, trending “Xu hướng”; PDP giữ custom title và thêm label trending |
| Home | Sau section thực tế “Thiết kế mới nhất”, trước marketing “Tại sao chọn HCL Fashion”; không thay section cũ |
| PDP | Sau `ProductReviewsSection`, truyền `product.id`; key theo ID để không giữ kết quả sản phẩm trước khi chuyển route |
| Triển khai | Root `.env.example` bổ sung `TRUSTED_PROXIES`; [hướng dẫn proxy](../deployment/trusted-proxy.md) mô tả chính xác implementation |

Các khác biệt giữa prompt minh họa và repo được xử lý theo code thật:

- Catalog hiện cung cấp `catalogApi.detail(id)` (backend nhận cả slug và UUID), không có `getProduct`. Không thêm endpoint/alias hay cache toàn cục mới; repo chưa có cache detail lâu dài để tái dùng. Widget giữ promise theo lần mount để tránh request trùng khi effect replay.
- Spring import `.env` ở root; bổ sung root `.env.example` thay vì tạo nguồn cấu hình backend thứ hai.
- Resolver proxy chỉ so khớp **IP cụ thể**, không hỗ trợ CIDR. Không chép comment CIDR trong prompt vì sẽ hướng dẫn cấu hình sai.
- Request recommendation không retry, kể cả refresh/retry 401 vốn có của client chung. Widget chờ Auth ready để không lấy guest pool khi phiên đang phục hồi token.
- Giỏ hàng chưa được lọc client-side: đây là tùy chọn, không thêm dependency Recommendation → Cart hay contract mới.

Không sửa Spec 09, migration V1–V18, ProductCard hoặc contract Cart/Wishlist/Inventory/Order.
Không triển khai novelty, benchmark chronological replay, Dashboard hay impression/click/CTR.

## 2. Runtime thật và an toàn dữ liệu

Smoke dùng **Spring Boot profile dev + Vite + PostgreSQL/Redis/RabbitMQ Docker dev có sẵn**,
không dùng Testcontainers cho S1–S6. Cô lập dữ liệu để không động vào các row dev chưa rõ nguồn gốc từ audit 10C.1:

- PostgreSQL: `phase10e_smoke_20261014`, clone của DB baseline đã phục hồi dump trước smoke 10B; 300 products, có inventory và đơn lịch sử; ban đầu `user_events=0`.
- Backend: `http://localhost:48081/api`; frontend: `http://localhost:45174`.
- Redis DB **15**, kiểm tra `DBSIZE=0` trước dùng; không dùng/xóa key ở DB dev mặc định.
- RabbitMQ vhost `/phase10e20261014`, tạo mới và quyền cho user dev hiện có. Các queue được app khai báo, recommendation queue có consumer; tại kiểm tra messages_ready=0.
- Tắt recommendation scheduler/backfill tự động, order expiration và ZaloPay reconciliation trong runtime smoke để tránh side-effect vào dữ liệu clone.
- Sau S1, copy **đúng 5 PURCHASE có `metadata.backfilled=true`** từ dev; không copy guest VIEW chưa rõ nguồn. Đây là fixture từ backfill đã nghiệm thu, **không phải chạy backfill mới** ở 10E.
- Đăng nhập qua API thật. Riêng password hash của customer trong DB clone được đặt bằng hash account test local để dùng credential kiểm thử; không thay tài khoản DB dev. Không lưu password/JWT vào tài liệu/commit.

Backup dev trước smoke: `backups/phase10e/dev-before-20261014.dump` (gitignored).

```text
SHA256 6CF15B43240A616C04272C84668323B1D3D8F206E4E766EF878F56BF997FB3DD
```

Backup được phục hồi vào `phase10e_dev_before_20261014` để so sánh với dev sau smoke.
Đối chiếu **32 bảng public** bằng count và MD5 của toàn bộ row JSONB đã sắp xếp:
`tablesCompared=32, differences=0`. Như vậy lượt smoke này không làm thay đổi DB dev.
Việc chưa xác định cart/wishlist/guest VIEW cũ **vẫn còn chờ xác nhận**, không bị xóa hoặc coi là đã giải quyết.

### Lệnh khởi động đã dùng

Tạo DB clone từ baseline đã có; ở máy khác cần phục hồi dump trước smoke 10B vào baseline trước.
Không clone dev có event rồi gọi đó là cold start.

```powershell
docker exec fashion_ecommerce_postgres pg_dump -U fashion_user -d fashion_ecommerce_db -Fc -f /tmp/phase10e-dev-before-20261014.dump
docker cp fashion_ecommerce_postgres:/tmp/phase10e-dev-before-20261014.dump backups/phase10e/dev-before-20261014.dump
docker exec fashion_ecommerce_postgres psql -U fashion_user -d postgres -c 'CREATE DATABASE phase10e_smoke_20261014 TEMPLATE phase10c1_baseline_20261013'
docker exec fashion_ecommerce_rabbitmq rabbitmqctl add_vhost /phase10e20261014
docker exec fashion_ecommerce_rabbitmq rabbitmqctl set_permissions -p /phase10e20261014 guest '.*' '.*' '.*'
```

Từ thư mục `backend`:

```powershell
.\mvnw.cmd spring-boot:run '-Dspring-boot.run.arguments=--server.port=48081 --spring.datasource.url=jdbc:postgresql://localhost:5432/phase10e_smoke_20261014 --spring.data.redis.database=15 --spring.rabbitmq.virtual-host=/phase10e20261014 --spring.rabbitmq.listener.simple.auto-startup=false --app.order.expiration-enabled=false --app.zalopay.reconciliation-enabled=false --app.recommendation.purchase-backfill-enabled=false --app.recommendation.scheduler.enabled=false --app.security.allowed-origins=http://localhost:45174 --spring.jpa.show-sql=false --logging.level.com.conglapdev.fashionecommerce=INFO --logging.level.org.springframework.security=INFO --logging.level.org.flywaydb=INFO --spring.devtools.restart.enabled=false'
```

Custom Rabbit listener factory vẫn khởi tạo các consumer; cờ `listener.simple.auto-startup` không tắt factory này.
Không tạo order/review/register hay gửi mail/provider request trong lượt smoke; không coi cờ này là chặn mọi outbound.

Từ thư mục `frontend`:

```powershell
$env:VITE_API_URL='http://localhost:48081/api'
npm run dev -- --host localhost --port 45174
```

### S1–S5: lệnh HTTP và kết quả

Các biến `$userId`, `$productId`, `$customerHeaders`, `$adminHeaders` được lấy từ fixture/login;
headers chứa Bearer token trong bộ nhớ, không in ra output.
Login đúng route repo là `/api/v1/auth/login`, không phải `/api/auth/login` trong ví dụ prompt.

| Step | Lệnh (base `$api = 'http://localhost:48081/api'`) | Kết quả đã chạy |
|---|---|---|
| S1 | `Invoke-RestMethod "$api/v1/recommendations"` trước import PURCHASE | source=trending, 12 items, DB user_events=0 |
| S2 | `POST "$api/v1/auth/login"`, sau đó `GET "$api/v1/recommendations"` với customer JWT | Login thành công; lượt đầu source=trending, 12 items; DB có 5 PURCHASE backfill. Lượt resume sau S3 trả personalized như dự kiến |
| S3 | `Invoke-RestMethod "$api/v1/admin/recommendations/users/$userId/recompute" -Method Post -Headers $adminHeaders` | HTTP 200, status=RECOMPUTED, candidateCount=150; snapshot=1; Redis `TTL rec:{userId}`=25200; GET sau đó personalized, 12 items |
| S4 | Hai POST recompute chồng lấp cùng user | Một HTTP 200 RECOMPUTED, một HTTP 409 `error.code=RECOMPUTE_IN_PROGRESS` |
| S5 | `Invoke-RestMethod "$api/v1/recommendations?excludeProductId=$productId" -Headers $customerHeaders` | Chọn một ID từ kết quả trước, excludedMatches=0; vẫn trả 12 items từ pool |

S3 mất **177 ms** lượt đầu, **43 ms** lượt lặp sau cache warm. Đây là đo một user trên fixture,
không phải benchmark batch/cam kết latency production.

S4 dùng transaction PostgreSQL giữ **row snapshot của fixture** bằng `SELECT ... FOR UPDATE` và
`pg_sleep(8)` để bảo đảm hai request chồng lấp: request đầu giữ Redis compute lock trong khi chờ DB,
request thứ hai trả 409; transaction kết thúc, request đầu trả 200. Không thêm sleep/hook vào code backend,
không giữ lock trên DB dev, không dùng timing may rủi để kết luận concurrency.

Script kiểm thử local và output nằm ở `backups/phase10e/smoke.ps1`, `runtime-results.json` (gitignored).
Harness PowerShell ban đầu không đọc được body lỗi 409 qua `ErrorDetails`; chuyển sang HttpClient và
chạy lại S2–S5 thành công. Không phải lỗi endpoint và không sửa backend để né lỗi harness.

### S6: browser thật

Đã chạy **Chrome 155 headless qua DevTools Protocol**, frontend và backend thật, không mock response,
không thêm browser library vào dependency dự án. Script dùng `ws` đã có trong node_modules.
Đây là browser smoke tự động, **không ghi nhận giả rằng người dùng đã chạy thủ công**.

| Kiểm tra | Bằng chứng |
|---|---|
| Home guest | 12 ProductCard, source=trending; widget đứng sau `#products` |
| Desktop/mobile | CSS grid computed 4 cột ở 1440px, 2 cột ở 390px |
| PDP | 12 card, title “Có thể bạn cũng thích”, nằm sau `#reviews-heading`; link sản phẩm đang xem không có trong widget |
| Password login UI | Điền form thật, submit, đồng bộ giỏ flow hiện có thành công; không bypass bằng chèn JWT thủ công |
| Login → Home → reload | 12 card, source=personalized; session UUID ở localStorage |
| Headers | Cả 4 recommendation GET và password login đều có `X-Session-Id` (không tính OPTIONS preflight) |
| JavaScript | 0 uncaught exceptions |

Đã mở và kiểm tra screenshot, giữ local (gitignored):
`backups/phase10e/home-desktop.png`, `home-mobile.png`, `pdp-desktop.png`, `home-personalized.png`.
Script/output: `browser-smoke.cjs`, `browser-results.json` cùng thư mục.
Lượt này không test lại Google sandbox, payment callback hoặc review consumer; các hạng mục này thuộc
bằng chứng 10B và regression 10D, không được suy ra từ S1–S6.

## 3. Automated gate và test matrix

| Nhóm | Kiểm chứng |
|---|---|
| API | Thứ tự ID, exclusion/k query, JWT và session headers |
| Best-effort | 401 không refresh/retry; 429/500/network và response sai shape không làm vỡ trang |
| Hook lifecycle | StrictMode một request, rerender không refresh, bỏ stale response khi đổi exclusion |
| Widget | 4 skeleton, hydrate giữ thứ tự, ProductCard thật, trending/custom title; list ngắn không pad |
| Filtering/error | Skip detail bị lỗi; exclusion phòng thủ trước hydrate; empty/all-detail-error không render section |

File mới `frontend/src/test/recommendation-widget.test.tsx`: **12 tests**.
Frontend tổng: **46/46 pass**, ESLint pass, TypeScript + production build pass.
Happy DOM có cảnh báo script Google GIS không được tải trong test Auth cũ; không phải test failure,
và không dùng cảnh báo này làm bằng chứng Google browser integration.

Backend: lượt incremental đầu có 340 tests, 0 failures, **1 error**, 2 skips ở
`SensitiveRequestToStringTest` (`ClassCastException` sang MethodSource, không có phép cast đó trong source).
Sau `clean test -Dtest=SensitiveRequestToStringTest`, test đó pass, không sửa source backend.
Full suite sau clean: **340 tests run, 0 failures, 0 errors, 2 skipped**, BUILD SUCCESS (2 phút 28 giây).
Hai skips thuộc `ZaloPaySandboxSmokeTest`: `queriesRealCompletedSandboxPayment` và
`createsRealSandboxPaymentForManualCompletion`, vì không bật property `zalopay.sandbox.tests`;
không thêm skip để làm gate pass.
Lỗi incremental biến mất khi biên dịch lại sạch, phù hợp với stale compiled artifact;
chưa xác định công cụ đã tạo artifact lỗi. Không cần sửa backend hay test cũ.

Kiểm tra bảo mật bổ sung: `npm audit --omit=dev --audit-level=high` trả **0 vulnerabilities**.
Audit gồm dev dependencies trả **2 high** ở `brace-expansion` (ESLint/typescript-eslint) và
`source-map-js` (Tailwind/Vite/PostCSS). Đây là dependency lockfile hiện có, không được thêm bởi 10E;
ghi nhận để harden tooling riêng, chưa cập nhật dependency hoặc tuyên bố full audit sạch.

Lệnh gate (thư mục đúng):

```powershell
# backend
.\mvnw.cmd clean test '-Dtest=SensitiveRequestToStringTest' '-Dlogging.level.root=INFO'
.\mvnw.cmd test '-Ddebug=false' '-Dlogging.level.root=INFO'
# frontend
npm run test
npm run lint
npm run build
# root
git diff --check
```

## 4. DoD và chốt phạm vi

| Bước | Trạng thái | Giải trình |
|---|---|---|
| 0 — Đọc source of truth/handoff/pages/session/card | DONE | Đối chiếu repo thật trước viết code |
| 1 — Recommendation client | DONE | Typed response/query, shared headers, no retry |
| 2 — Hook | DONE | Fetch once, cancellation logic, fail silent |
| 3 — Widget | DONE | Skeleton, hydrate parallel, existing cards, empty hide |
| 4 — Home | DONE | Đúng thứ tự section, giữ phần cũ |
| 5 — PDP | DONE | Sau reviews, exclusion bằng UUID thật |
| 6 — Proxy config/docs | DONE | Root env sample, exact IP, default deny XFF |
| 7 — Runtime S1–S6 | DONE | Real dev infra cô lập và Chrome thật; DB dev không đổi |
| 8 — Tests frontend | DONE | 12 test mới, tổng 46 pass |
| 9 — Full gate | DONE | 340 backend, 0 failures/errors, 2 external skips; 46 frontend, lint/build/whitespace đạt |
| 10 — Docs/memory/local commit | DONE | Progress và local memory cập nhật; commit Phase 10E, không push; hash tra bằng thông điệp bên dưới |

Cleanup đã hoàn tất: dừng riêng backend PID 18512, frontend port 45174 và Chrome CDP smoke;
xóa đúng DB `phase10e_smoke_20261014`, `phase10e_dev_before_20261014`, vhost `/phase10e20261014`,
2 key trong Redis DB15 (sau đó DBSIZE=0) và Chrome profile riêng có token kiểm thử.
Các DB/fixture này chỉ phục vụ smoke, có thể dựng lại từ dump; giữ backup, screenshot, script và output
để kiểm chứng. Không xóa baseline DB 10C.1 hay fixture dev chưa rõ nguồn; không FLUSHDB dev.

Commit local, không push:

```text
feat(recommendation): implement frontend recommendation widget and complete Phase 10 runtime smoke
```

Memory `.agents/memory/fashion-ecommerce.md` cập nhật local theo quy ước repo;
thư mục `.agents/` gitignored, không force-add memory vào commit.

## 5. Handoff Phase 11 và giới hạn còn mở

Theo prompt 10E mới, benchmark chronological replay **không thuộc 10E**, thay cho dòng handoff cũ của 10D;
novelty chưa phê duyệt và vẫn tắt. Không sửa Spec 09 để làm biến mất các yêu cầu nghiên cứu.

Phase 11 sở hữu:

- Admin Dashboard: KPI order/revenue/user/product và top products.
- Ghi impression khi widget hiển thị cho **Customer**, click khi Customer chọn sản phẩm từ widget.
- Guest không ghi `recommendation_logs`; lỗi logging phải best-effort, không block serving.
- CTR dashboard cho Admin, phân biệt impression/click/nguồn và quyết định denominator trước triển khai.
- **`recommendation_logs` đã tồn tại ở V7** (có type IMPRESSION/CLICK, product_ids, clicked_product_id).
  Audit schema hiện có trước; chỉ tạo migration mới nếu cần mở rộng, không tạo lại bảng hay sửa V7.

Các khoản chưa được lượt này giải quyết: xác nhận fixture dev của 10C.1; audit nguồn giá V18/V7 và
edge-case coverage bổ sung 10C.1; chronological benchmark/real-vs-synthetic và đánh giá dữ liệu;
đo full batch trước khi bật scheduler demo. Không gọi những việc này đã DONE chỉ vì widget/runtime pass.

Phase 10 có thể đóng **phạm vi implementation 10B–10E theo prompt hiện tại** sau khi gate đạt;
điều đó không chứng nhận đã hoàn thành toàn bộ nghiên cứu hoặc các khoản audit 10C.1 còn mở.

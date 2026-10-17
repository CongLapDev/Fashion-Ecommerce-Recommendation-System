# Phase 10D — Tier 2 Online Serving, Diversity & Single-Flight

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](../../docs/current-system.md) và [bảng coverage](../../docs/00-documentation-audit.md) trước khi sử dụng.


## Tóm tắt và phạm vi đóng gate

Phase 10D hoàn thành implementation và automated gate trên nhánh `feature/phase-10-recommendation`, từ mốc Phase 10C `bf735be`. Engine hiện có đường precompute chung cho Admin, scheduler và PURCHASE; serving đọc candidate cache, kiểm tra eligibility bằng bulk reads, áp session context và chọn greedy diversity.

Nguồn sự thật vẫn là [Spec 09](../architecture/09-two-tier-recommendation-engine.md), đặc biệt §3, §6–§8, §9.3, §10 và §15. Không sửa Spec 09 hoặc migration V1–V18. Không thay mutation API, state machine hay transaction contract của Cart, Wishlist, Inventory và Order.

Đây là gate implementation/automated verification của 10D. Runtime smoke toàn pipeline, benchmark và giao diện recommendation vẫn phải hoàn thành tại 10E; không dùng source inspection hoặc MockMvc để tuyên bố đã có runtime smoke trên DB dev.

## Scope implemented

### Inventory và Catalog read boundaries

- Thêm `shared/read/InventoryAvailabilityReader`, do `inventory/service/InventoryAvailabilityReadService` implement.
- Bulk query trả product có ít nhất một variant active và lượng tồn khả dụng dương. Query dùng schema thực tế `inventory`, `product_variants.is_active`; SQL minh họa trong prompt dùng `inventory_items` và `pv.status` không tồn tại trong schema.
- Catalog cung cấp bulk ACTIVE check theo candidate IDs. Không suy ra ACTIVE từ `CandidateRecord`, vì record không có trường trạng thái và metadata có thể cũ theo TTL; rule online eligibility tại Spec §8 và §14.5 được giữ đúng.
- Catalog cung cấp bulk event product snapshots cho PURCHASE nhiều product, tránh gọi `findEventProduct` cho từng item.
- Catalog cung cấp bootstrap pool bằng query có `LIMIT 150`, không đọc/chấm toàn catalog trong serving request.
- User cung cấp một query DISTINCT cho purchased product IDs và một query DISTINCT cho batch user IDs. Recommendation không import repository/entity Inventory, Catalog, Order hoặc User để thực hiện các read này; event enum hiện có tiếp tục dùng giá trị canonical.

### Coordinator, scheduler và refresh sau PURCHASE

- `RecommendationPrecomputeCoordinator` nối trực tiếp `CandidateScoringService.recomputeUser`; method này đã tính snapshot trước khi chấm điểm/ghi cache. Coordinator không gọi lại `PreferenceComputationService` lần hai.
- Admin chạy đồng bộ; scheduler và behavior refresh chạy qua Spring executor riêng có số worker/queue hữu hạn.
- Acquire compute lock trước enqueue. User đang có lock bị bỏ qua ở async path; Admin nhận `409 RECOMPUTE_IN_PROGRESS`.
- Worker kiểm tra owner token trước khi thực thi để bỏ qua task đã hết lock trong thời gian chờ. Chỉ worker thành công release bằng Lua compare-delete; worker thất bại để lock tự hết TTL theo §6.
- Redis projection write nằm sau snapshot commit; lỗi Redis không rollback snapshot PostgreSQL. Lỗi lock acquire ở Admin trả `503 RECOMPUTE_UNAVAILABLE`, async path ghi log và bỏ qua.
- Có log cấu trúc và counters `recommendation.precompute.success`, `recommendation.precompute.failure` (theo stage), `recommendation.precompute.skipped`.
- Scheduler cá nhân hóa chạy cron 6 giờ theo UTC; mỗi batch dùng một evaluation time. Lỗi một user không chặn các user tiếp theo.
- `SystemBehaviorEventService.recordPurchase` ghi toàn bộ item trong transaction của Recommendation; trigger đăng ký after-commit, tối đa một lần cho lần xử lý order có insert mới. Redelivery không insert thì không refresh; rollback không refresh. Backfill không kích hoạt precompute.
- REVIEW vẫn giữ refresh hook hiện có, chuyển từ stub sang implementation async; semantics event và payload không thay đổi.

### Các lựa chọn vận hành triển khai

Spec không quy định cụ thể tập user của scheduler hoặc chu kỳ refresh trending. Các lựa chọn dưới đây được ghi ở progress note, giữ nguyên spec đã khóa:

| Cấu hình/hành vi | Lựa chọn | Lý do |
|---|---|---|
| User trong batch | User `ACTIVE` có durable event tới evaluation time | Không tạo snapshot hàng loạt cho Guest/User chưa có hành vi |
| `RECOMMENDATION_SCHEDULER_ENABLED` | Mặc định `false` | Dev/test không tự gây mutation hoặc background workload |
| `RECOMMENDATION_SCHEDULER_CRON` | Mặc định `0 0 */6 * * *`, UTC | Khớp lịch Tier 1 |
| `RECOMMENDATION_TRENDING_REFRESH_DELAY` | Mặc định `PT10M` | Giữ pool behavior-based còn hiệu lực trước TTL 15 phút; batch cá nhân hóa cũng refresh trending cuối lượt |
| Executor | 1 core worker, tối đa 2, queue 100 | Có giới hạn tài nguyên; task bị reject được log, lock tự hết TTL |
| Missing/unavailable trending cache | Dùng projection còn TTL; nếu thiếu thì Catalog bootstrap giới hạn, kể cả đã có behavior (mở rộng A2 ngày 16/10/2026) | Nếu đã có behavior: enqueue rebuild, chỉ dùng fallback cho request hiện tại, không ghi fallback đè trending cache |

Mở rộng A2 ngày 16/10/2026: nếu đã có event nhưng Redis/projection thiếu hoặc hết TTL, request enqueue refresh và trả Catalog bootstrap ngay; không yêu cầu khách reload để nhìn thấy sản phẩm. Fallback không ghi cache trending trong nhánh có behavior, vẫn qua ACTIVE/stock/purchased/exclusion. Log nội bộ `source=catalog-fallback`; API giữ `source=trending`, Home giữ “Xu hướng”. AtomicBoolean single-flight trending chỉ áp dụng trong một JVM; batch cuối lượt vẫn rebuild tuần tự theo thiết kế. Khi Redis write thất bại, computed trending có thể phục vụ từ projection trong bộ nhớ trong TTL bình thường. Không cộng `total_sold` vào personalized hybrid score.

### API Admin

- `POST /api/v1/admin/recommendations/users/{userId}/recompute`, chỉ `ROLE_ADMIN`.
- Thành công trả envelope `ApiResponse` theo convention hiện có; `data` gồm `status`, `userId`, `candidateCount`, `computedAt`.
- User không tồn tại trả 404. Lock bận trả 409 với mã `RECOMPUTE_IN_PROGRESS` ở `error.code` theo `GlobalExceptionHandler` hiện có.
- Ví dụ prompt dùng trường `error` dạng string và success object không envelope; implementation giữ envelope lỗi/thành công của dự án, không thay global error contract.

### Serving và frontend

- `GET /api/v1/recommendations` cho Guest hoặc JWT hợp lệ; optional `X-Session-Id`, `excludeProductId`, `k` (mặc định 12, chấp nhận 12–20).
- Personalized cache hit dùng pool của user. Cache miss có snapshot enqueue single-flight; request hiện tại vẫn trả trending. Customer chưa có snapshot dùng cùng fallback Guest và không được tạo long-term snapshot trong request.
- Đọc lại ACTIVE, tồn kho, purchased IDs theo bulk; loại product trên PDP trước ranking. Kết quả có thể ít hơn K sau hard-filter, không bù bằng product không hợp lệ.
- Session store đọc tối đa 20 pair từ Redis, bỏ malformed member và PURCHASE/REVIEW. Redis session read lỗi thì tiếp tục với context rỗng.
- `OnlineRanking` thực hiện session similarity/decay/saturation theo §7 và greedy diversity/tie-break theo §8. Mỗi vị trí đánh giá lại toàn bộ candidate còn lại; dùng BigDecimal cho diversity comparison để giữ tie-break chính xác.
- Response chỉ chứa product ID, base/final scores, source; không lộ category/brand/schemaVersion.
- `frontend/src/api/events.ts`: `recordEvent` fire-and-forget, swallow network/429/5xx, không toast và không retry các lỗi đó.
- API client gửi `X-Session-Id` cả trên Recommendation API; widget hiển thị chưa thuộc 10D.

## Verification evidence và test matrix

Build sạch và lệnh backend gate cuối sau khi hoàn thiện fallback:

```powershell
cd backend
.\mvnw.cmd clean test
.\mvnw.cmd test
```

```text
Tests run: 340, Failures: 0, Errors: 0, Skipped: 2
BUILD SUCCESS
```

Hai skip vẫn là `ZaloPaySandboxSmokeTest.queriesRealCompletedSandboxPayment` và `createsRealSandboxPaymentForManualCompletion`, không thuộc Recommendation. Full gate được chạy lại bằng build sạch và logging chuẩn sau khi một lượt kiểm tra bị ảnh hưởng bởi class cũ và việc giảm log làm mất warning mà test Order cần assert; không sửa code Order để làm test pass.

Frontend: `npm test -- --run` đạt 34/34; `npm run lint` và `npm run build` đều đạt. Cảnh báo tải Google GIS trong Happy DOM không phải failure và không phải bằng chứng Google browser smoke.

| Test/bằng chứng | Kết quả |
|---|---|
| TV-05: session saturation tại ba giá trị chuẩn | DONE |
| Session half-life 30 phút, future event bị bỏ qua, price không dương | DONE |
| TV-06: hai penalty, final score tie-break và UUID tie-break | DONE |
| Greedy đánh giá lại sau mỗi item | DONE |
| TV-07: cache miss có snapshot, hai request trong lúc worker đang chạy chỉ compute một lần; cả hai trả trending | DONE — MockMvc + Redis/PostgreSQL Testcontainers |
| Wrong token không xóa lock | DONE — Redis integration regression từ 10B |
| Worker thành công có candidate cache TTL khoảng 7 giờ và lock đã mất | DONE |
| Worker lỗi giữ lock; queued worker mất ownership không tính/xóa lock | DONE |
| Inventory active/empty/inactive variant/reserved availability | DONE — PostgreSQL 16 |
| Bulk inventory đúng một SQL prepare; empty input không phát SQL | DONE — Connection interceptor trong test, không thêm thư viện |
| Admin: Guest 401, Customer 403, hai request cạnh tranh 200/409 | DONE |
| Personalized cache hit, purchased/stock/PDP exclusion và stale ACTIVE | DONE |
| Guest session boost đọc từ Redis thật; invalid UUID/k trả 400 | DONE |
| Cold User không bị tạo snapshot; trending miss cache được ghi TTL 15 phút | DONE |
| Redis cache read/write lỗi: serving vẫn trả fallback; snapshot không rollback | DONE — fault injection tại cache boundary |
| Không bootstrap từ total_sold khi đã có behavior; trending projection giữ TTL và không tồn tại vĩnh viễn trong bộ nhớ | DONE — integration/unit fallback tests |
| PURCHASE hai product: một after-commit trigger; retry zero row; rollback không trigger | DONE — PostgreSQL integration |
| Batch lỗi một user vẫn chạy user tiếp theo với cùng evaluation time | DONE |
| Event API errors fire-and-forget, không retry; Recommendation session header | DONE — frontend tests |

## DoD và trạng thái các bước

| Bước | Trạng thái | Giải trình |
|---|---|---|
| 0 — Đọc spec, handoff và boundaries | DONE | Đối chiếu schema/API thực tế trước triển khai |
| 1 — InventoryAvailabilityReader | DONE | Shared port, Inventory-owned bulk SQL, query-count test |
| 2 — Coordinator/scheduler/PURCHASE | DONE | Chung computation path, lock, after-commit, metrics và fault isolation |
| 3 — Admin controller | DONE | Quyền, success, busy, missing user và concurrency |
| 4 — Serving API | DONE | Cache, fallback, bulk filters, session, greedy diversity và top K |
| 5 — Frontend fire-and-forget | DONE | Error swallowing và session header regression |
| 6 — Tests | DONE | TV-05/06/07, SQL/Redis/PostgreSQL/MockMvc gates |
| 7 — Full regression gate | DONE | 340 backend, 34 frontend; lint/build và whitespace gate |
| Runtime smoke toàn pipeline trên môi trường demo/dev | NOT DONE ở 10D | Prompt giao rõ cho 10E; bằng chứng trên là automated integration |

## Giới hạn và việc chưa đóng

- Điều tra dữ liệu dev của 10C.1 còn chờ xác nhận giỏ/wishlist/guest VIEW là smoke hay thao tác thật. Lượt 10D dùng DB/Redis Testcontainers riêng, không sửa DB dev hoặc xóa các row chưa xác định.
- Lock TTL 60 giây giữ theo spec. Queued task mất ownership sẽ bị bỏ qua; computation đã bắt đầu cần đo thời gian thực tế trên dữ liệu demo lớn tại 10E. Không triển khai lease renewal/fencing cho computation kéo dài vượt TTL trong 10D.
- Khi Redis không khả dụng, session intent và personalized pool tạm mất; trending chỉ dùng projection còn TTL hoặc bootstrap khi chưa có event. Chưa có projection sau cold start thì có thể trả rỗng trong lúc worker tính lại. PostgreSQL vẫn là nguồn sự thật.
- Snapshot V18 và compatibility columns V7 chưa được gộp trong 10D; audit một nguồn sự thật và edge-case tests bổ sung của 10C.1 vẫn cần review riêng trước benchmark.
- Chưa triển khai recommendation widget, benchmark chronological replay hoặc novelty slot.

## Handoff Phase 10E

1. Benchmark chronological replay theo §12; tách real/synthetic, giữ cutoff/evaluation time và không nhìn trước tương lai.
2. Novelty slot chỉ triển khai sau phê duyệt; mặc định vẫn tắt.
3. Frontend widget dùng `GET /api/v1/recommendations`, hiển thị personalized/trending và xử lý danh sách ngắn sau filter.
4. Bổ sung `TRUSTED_PROXIES` vào `.env.example` và docs triển khai; cấu hình backend hiện đã có mặc định allow-list rỗng.
5. Runtime smoke toàn pipeline với HTTP/JWT/RabbitMQ/PostgreSQL/Redis và browser; ghi lệnh, bằng chứng TTL, concurrency, event-to-refresh và cleanup fixture.
6. Chốt dữ liệu dev còn chờ, hoàn tất audit V18/price source và đo thời gian batch trước khi bật scheduler trên môi trường demo.

Không push remote trong gate-close 10D.

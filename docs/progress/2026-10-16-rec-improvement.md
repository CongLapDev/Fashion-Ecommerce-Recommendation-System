# Cải thiện Recommendation A → D — 16/10/2026

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](../../docs/current-system.md) và [bảng coverage](../../docs/00-documentation-audit.md) trước khi sử dụng.


Nhánh: `feature/rec-improvement`, tạo từ `feature/phase-10-recommendation` tại `2a622b3`. Không commit/push/deploy. Nguồn yêu cầu: prompt A–D của người dùng; nguồn công thức: Spec 09.

**Cập nhật mới nhất 17/10/2026: Step D = DONE.** Đã triển khai policy PDP interleaved blending do người dùng duyệt. Fixture cũ đạt 4/12 liên quan, đúng slot 1/4/7/10; backend 384 run/0 failure/0 error/3 skip, MavenExit=0; frontend 63/63/lint/build; dev 32 bảng 0 diff. Các mục PARTIAL bên dưới giữ lại làm lịch sử chẩn đoán, không xóa bằng chứng lượt cũ. Gate và giới hạn cuối cùng được ghi ở mục chốt Step D.

## Step A — Cold cache, single-flight, identity và trạng thái hook

**Status: DONE (unit/frontend regression); runtime chờ D.**

- `RecommendationPrecomputeCoordinator`: AtomicBoolean chặn submit trending trùng trong một JVM, reset cả khi worker lỗi và submit bị từ chối. Batch giữ đường rebuild riêng theo prompt.
- `RecommendationServingService`: behavior cold-cache enqueue rebuild và phục vụ Catalog fallback ngay; không write fallback vào trending cache. API/source/heading giữ nguyên, log nội bộ phân biệt fallback. Không bypass hard filter.
- Auth context expose `userId` từ JWT sub; provider cập nhật khi auth events đổi. Logout rotate session trước khi phát LOGOUT để request Guest dùng session mới.
- Hook key gồm exclusion, user identity, session UUID (và context ở B); response identity cũ bị bỏ. Token refresh cùng user/session không refetch.
- Hook tách error/empty; widget ẩn lỗi không toast/polling.

**Tests:** backend test đỏ chứng minh 5 concurrent misses submit 5 task và fallback trả rỗng; sau sửa A đạt 9/9. Frontend test đỏ chứng minh không đổi identity và chưa có error flag; regression A/B ban đầu 61/61, lint/build đạt. Test bổ sung sau đó được tính ở gate cuối, không cộng số lượt chạy.

**Spec cập nhật:** Spec 09 §5.3; progress 10D phần Missing/unavailable trending cache.

## Step B — PDP context

**Status: DONE (unit wiring/ranking); HTTP/browser chờ D.**

- Controller/client/hook/widget/PDP truyền optional `contextProductId` độc lập exclusion. Giữ overload serving cũ cho internal callers hiện có.
- Resolve snapshot bằng Catalog boundary; VIEW ảo chỉ ở memory, dùng công thức OnlineRanking nguyên bản. Có pair VIEW cùng product thì giữ timestamp cũ, không cộng đôi; lookup thất bại no-op.
- Không sửa `OnlineRanking`, trọng số, m=5, decay, alpha, pool hoặc commerce mutation.

**Tests:** context không có event bền vững vẫn nâng candidate base 0.8 → final 1.0; VIEW đã 30 phút cho final xấp xỉ 0.93333333, không bị refresh thành 1.0 hoặc double-count; lookup lỗi vẫn phục vụ, exclusion độc lập. Backend unit A/B 12/12 ở lượt đầu. Frontend bổ sung query context và PDP không await VIEW; gate cuối ghi riêng.

**Spec cập nhật:** Spec 09 §7.

## Step C0 — Baseline trước C1/C2

**Status: DONE.**

- Backup dev: `backups/rec-improvement-20261016/dev-before.dump`, SHA256 `729DEDE793A967F9732A19C9810F2BD9A3F85C1E25DF1E6AA3AA1A9AD9DA3EFD`.
- Restore vào DB mới `rec_improvement_20261016`; baseline 300 products, 25 events, 2 users có history. Không tạo persona, không ghi DB dev.
- Redis DB14 riêng cho benchmark. Benchmark JUnit opt-in `-Drec.benchmark.enabled=true`, mặc định skip; RabbitMQ outbound/template mock, kết nối broker port1, scheduler/backfill/order expiration/payment reconciliation tắt.
- Warmup 5 lượt, đo 30 mẫu, dùng `System.nanoTime`; show-sql để kiểm tra Hibernate và datasource proxy đếm cả JDBC/ORM. Các lần thử instrumentation đầu chỉ đếm prepareStatement hoặc cộng Hibernate statistics không dùng làm số query chính thức vì có nguy cơ thiếu/double count; kết quả cuối dùng execute trên cả Statement/PreparedStatement.
- Log local gitignored: `c0-baseline*.log`. Chưa dùng số liệu local nhỏ để tuyên bố khả năng chịu tải nhiều user.

Kết quả chuẩn từ `c0-baseline-statement.log`:

| Operation | Samples | Min ms | p50 ms | p95 ms | Max ms | SQL/lượt |
|---|---:|---:|---:|---:|---:|---:|
| recomputeUser | 30, sau 5 warmup | 24.683 | 36.378 | 47.242 | 47.835 | 4 |
| rebuildTrending | 30 | 12.082 | 16.611 | 39.182 | 42.105 | 2 |

Các lần đo sau có dao động; không dùng min hoặc chọn một mẫu dưới 100ms làm tiêu chí. C0 p95 dưới 100ms trên catalog/history hiện tại cho phép giữ cooldown 60s theo prompt, freshness vẫn mặc định tắt. Không chứng minh throughput, cold startup hoặc tải đồng thời.

## Step C1/C2 — Global context và freshness

**Status: DONE ở code/unit/benchmark; chưa bật mặc định.**

### C1

- BatchScoringContext bất biến chứa products, popularity, popularityMax, catalogMean; mỗi batch dựng một lần, truyền cho mọi user và trending cuối lượt. Path Admin/async đơn lẻ vẫn có overload riêng.
- Test đỏ chứng minh trước sửa global reads lặp theo user/trending; sau sửa xác nhận đúng một lần. Test cùng evaluationTime xác nhận shared path trả chính xác CandidateRecord/score như standalone.
- Benchmark controlled sau C1 có reference pre-C1 (chỉ tái hiện số lần đọc global, không dùng thuật toán khác), cùng 2 user/300 sản phẩm/25 event, single worker, 2 warmup + 10 mẫu mỗi path. Barrier executor đợi **toàn bộ batch kể cả trending**. Log `c1-controlled-comparison.log`.

| Full batch | p50 ms | p95 ms | SQL/lượt |
|---|---:|---:|---:|
| Reference trước C1 | 67.051 | 91.543 | 11 |
| Shared context C1 | 45.540 | 49.065 | 7 |

Số liệu initial completionMs ở các log C0/C1 chỉ đợi đủ success user, chưa đợi trending cuối lượt nên **không dùng làm full-batch comparison**. Các con số trên là local microbenchmark nhỏ; thứ tự chạy reference trước/shared sau có ảnh hưởng warm-cache, không suy rộng mức tăng tốc cho tải lớn.

### C2

- `UserFreshnessTracker`: ConcurrentHashMap best-effort, synchronized theo user; threshold 3 VIEW mới, high-value CART/WISHLIST qua cooldown. Hồ sơ mỏng interactionCount<3 dùng 10s; thông thường 60s. Không delay first trigger khi chưa có snapshot.
- `DeferredRecommendationRefreshTrigger.behaviorChanged(UUID)` giữ nguyên cho PURCHASE/REVIEW, thêm overload typed public events. BehaviorEventService chỉ gọi cho insert mới sau commit (kể cả khi tham gia outer transaction); dedup/Guest không kích hoạt freshness.
- Chỉ trừ counter đã claim khi enqueue được nhận; lock bận giữ nguyên. Completion không xóa các event đến sau cutoff, không tự requeue vòng lặp. Worker lỗi khôi phục counter. Cooldown tính mốc mới hơn giữa enqueue và computation hoàn tất; có regression riêng cho Admin/batch cập nhật mốc.
- Tracker nhận completion/failure bằng Spring application event, không thêm circular bean dependency hoặc công nghệ. Batch là dự phòng; không có timer bảo đảm xử lý đúng thời điểm cooldown hết, restart mất tracker nhưng durable history còn.
- Config trong application.yml và .env.example; mặc định false. Tests: threshold/cooldown 60s, hồ sơ mỏng 10s, pending khi lock bận/worker lỗi/compute đang chạy, concurrent events, Guest/disabled/system events, public after-commit/rollback.

## Step D — Gate/runtime

**Status hiện tại: DONE (17/10/2026)** — policy PDP đã duyệt giúp fixture đạt D3.2, xem mục chốt cuối báo cáo. Phần runtime ngay bên dưới là lịch sử lượt 16/10 khi D còn PARTIAL (D1/D2 và các nhóm khác đạt, riêng PDP chưa đạt), không phải kết luận cuối cùng.

### Runtime cô lập đã chạy

- Spring dev port48083, Vite45176, DB `rec_improvement_20261016`, Redis DB13 (preflight rỗng), RabbitMQ vhost `/rec-improvement-20261016`. Scheduler/backfill/freshness/order expiration/ZaloPay/reconciliation tắt trong smoke A/B.
- Không tạo persona hoặc sửa catalog/rating/sold. Dùng hai tài khoản có sẵn trong clone; tạm dùng hash account test local cho password login Customer, restore hash/verifiedAt trong finally. Không ghi credential/JWT vào tài liệu/source.
- `backups/rec-improvement-20261016/runtime-smoke.mjs` là harness local gitignored, không thành tooling/demo trong repo; ảnh/results/log cũng gitignored. Test credential lấy từ .env.test.local.
- Lượt harness đầu assert log count thất bại vì file redirect PowerShell là UTF-16 nhưng đọc UTF-8; sửa bộ đọc harness rồi chạy lại, không sửa backend để né assertion.

| Kịch bản | Status | Bằng chứng |
|---|---|---|
| Cold cache | DONE | DEL đúng rec:trending ở DB13, request đầu source=trending/12 món; log catalog-fallback; rebuild xong TTL900s |
| PDP context: wiring/tính điểm | DONE | Chrome GET có contextProductId; 12 ID chung giữ nguyên base, 6 final tăng; GET không thêm event hoặc key session |
| PDP context: cùng category/brand trên fixture thật | PARTIAL | Context `03f9b0ae-78bb-41de-a0c4-e351dd4f3d31`: top12 vẫn 12 ID cũ, đổi 2 vị trí, **0/12 cùng category/brand**. Tăng điểm chủ yếu từ PriceSim; chưa đạt tiêu chí liên quan nhóm hàng của D3.2 |
| Login/logout isolation | DONE | UI password login thật → personalized; logout button thật → trending, UUID xoay, GET Guest không JWT và đúng session mới |
| VIEW không block PDP | DONE | Chrome giữ request Event API chưa hoàn tất, PDP và 12 card gợi ý vẫn hiện; sau đó abort request; không lỗi JS chưa bắt |
| Single-flight | DONE | 3 GET Guest đồng thời + một user worker giữ trên row snapshot clone; tất cả fallback có sản phẩm, sau nhả lock chỉ 1 log trending task. Dùng row lock để tạo overlap chắc chắn, không thêm delay production |

Ảnh local: guest-home.png, pdp-view-pending.png, logout-home.png; `runtime-results.json` giữ IDs/điểm/source trước-sau. `dev-comparison.json`: so sánh count + MD5 toàn bộ row JSONB sắp thứ tự của **32 bảng dev với bản restore backup, differences=[]**.

### Điểm cần giữ trung thực

- B đúng theo yêu cầu merge context và giữ công thức nhưng chưa bảo đảm relevance PDP. Không tự thêm candidate/đổi multiplier hoặc chỉnh catalog để làm đẹp; cần quyết định riêng nếu muốn giải quyết giới hạn pool/base/PriceSim.
- D chưa được xác nhận hoàn tất; không commit/push. C2 hiện kiểm chứng bằng tests, không mặc định đã được bật trên app dev của người dùng.

### Smoke C2 thực tế bổ sung

Sau C0, khởi động lại backend cô lập với `--app.recommendation.freshness.enabled=true` (không đổi mặc định hoặc .env dev). Chrome password login bằng tài khoản clone, mở PDP và bấm nút thêm wishlist thật. Durable event commit xong thì typed trigger enqueue recompute; snapshot từ `2026-10-16T15:20:38.707Z`, interactionCount=18 sang `2026-10-16T15:28:18.141Z`, interactionCount=20 (VIEW + WISHLIST). Bằng chứng `freshness-runtime.json`; không dùng API Admin để tạo thay đổi này. Credential clone được phục hồi trong finally.

### Gate và an toàn dữ liệu

- Full frontend: **63/63 tests**, lint và production build đạt. Happy DOM cảnh báo không tải Google GIS là cảnh báo test environment đã có; Chrome thật có 0 uncaught JS errors. `lint_runner.py frontend` đạt npm lint/tsc; `type_coverage.py frontend` đạt, không explicit any/@ts-ignore mới.
- Backend full clean gate **cuối cùng trên code đã đóng băng**: **371 tests run, 0 failures, 0 errors, 3 skipped**, `BUILD SUCCESS`, 03:08 phút. Log `d-backend-verified.log`; command `./mvnw.cmd clean test -Ddebug=false -Dlogging.level.root=INFO -Dspring.rabbitmq.virtual-host=/rec-improvement-20261016`. Ba skip: hai ZaloPay sandbox opt-in cũ và `RecommendationComputeBenchmarkTest` opt-in mới (đã chạy riêng đạt trong C0/C1). Không cộng dồn số test các lượt chạy.
- Đã bắt lỗi mới ở test cooldown: Admin/batch completion mới hơn phải thay mốc enqueue cũ. Test đỏ phát hiện 2 enqueue thay vì 1; sửa lấy max của hai mốc; targeted regression sau sửa đạt **34/34**, gồm PostgreSQL/Redis thật cho HTTP và rollback. Thêm test Redis lỗi lúc worker đọc ownership: phải phát failure để tracker không mắc kẹt computing; dirty recovery idempotent khi nhận failure hơn một lần.
- Một assertion HTTP viết nhầm fixture base=1 thành expected final=1.0; corrected expected=1.25 theo công thức, không sửa production ranking. Giữ log các lượt đỏ, không báo thành gate đạt.
- `OnlineRanking.java`, `HybridScoring.java`, migration V1–V18 và mutation commerce không đổi trong nhánh này. Git whitespace check đạt; Git có cảnh báo LF→CRLF, không có whitespace error.
- Dev before dump SHA256 đã ghi ở C0. Dump clone sau smoke: `isolated-after.dump`, SHA256 `1FD47A65EDDF5C38578AD63FBACFCB3BFA5B88F95FFEA4F05D6D0FCCC5106BE1`.
- Đối chiếu lại 32 bảng sau smoke C2: differences=0. Dừng đúng backend smoke PID9012 rồi PID4544 và Vite PID14388; không dừng app dev thường. Các DB/vhost/Redis fixture chỉ cleanup sau khi test cuối không còn dùng chúng; backup/log/ảnh giữ trong backups gitignored.

Cleanup cuối: sau clean gate, đối chiếu lại 32 bảng dev với baseline phục hồi (0 khác biệt), xác nhận dump sau có SHA đúng và không có connection vào DB tạm. Đã xóa **đúng** `rec_improvement_20261016` và `rec_improvement_before_20261016`; có thể phục hồi từ hai dump đã lưu. Redis DB13 về DBSIZE=0 (chỉ 2 key smoke còn lại được xóa); DB14 chỉ xóa rec:trending và rec:{id} của hai user đã được benchmark, không flush DB14. RabbitMQ vhost `/rec-improvement-20261016` được gỡ sau khi kiểm tra cả 6 queue đều 0 ready/unacked/consumer. Không xóa DB dev hoặc queue/vhost mặc định.

## Kết luận bàn giao

**Snapshot lịch sử trước policy 17/10.** Kết luận hiện tại được thay thế bởi mục chốt Step D ở cuối báo cáo.

| Step | Trạng thái | Kết luận |
|---|---|---|
| A | DONE | Cold-cache không cần reload; trending single-flight trong JVM; identity/error state có regression và browser smoke |
| B | DONE ở implementation | Context/exclusion độc lập, không persist/double-count, giữ công thức; chưa bảo đảm relevance thực tế |
| C0 | DONE | Backup/clone, 30 mẫu p95 và SQL count đúng cả JDBC/ORM |
| C1 | DONE | Chia sẻ global context, records giữ nguyên, full-batch reference comparison |
| C2 | DONE | Threshold/cooldown/dirty recovery, after-commit, default false; Chrome wishlist thật kích hoạt computation khi bật riêng |
| D | PARTIAL | Backend/frontend gates đạt và runtime đã chạy; D3.2 còn 0/12 cùng category/brand trong trường hợp đã đo |

Không commit/push vì D chưa được xác nhận hoàn tất. Phần cần người dùng quyết định tiếp: có mở rộng candidate generation theo ngữ cảnh PDP hay không. Đây là mở rộng ngoài prompt hiện tại; không tự tăng trọng số context hoặc sửa pool 150 để vượt giới hạn đã khóa. Default freshness vẫn false; không sửa .env dev hoặc restart app dev thường của người dùng.

## Danh sách file thay đổi theo nhóm

| Nhóm | Files |
|---|---|
| Backend serving/context | `RecommendationServingService.java`, `RecommendationController.java` |
| Coordinator và batch | `RecommendationPrecomputeCoordinator.java`, `CandidateScoringService.java` |
| Freshness/ingestion | `UserFreshnessTracker.java` (mới), `DeferredRecommendationRefreshTrigger.java`, `BehaviorEventService.java` |
| Cấu hình | `backend/src/main/resources/application.yml`, `.env.example` |
| Backend tests | `RecommendationServingServiceTest.java` (mới), `UserFreshnessTrackerTest.java` (mới), `RecommendationComputeBenchmarkTest.java` (opt-in mới), `RecommendationPrecomputeCoordinatorTest.java`, `CandidateScoringServiceTest.java`, `BehaviorEventServiceTest.java`, `RecommendationOnlineIntegrationTest.java` |
| Frontend auth | `frontend/src/auth/AuthContext.tsx`, `frontend/src/auth/auth-context.ts` |
| Frontend recommendation | `frontend/src/api/recommendation.ts`, `frontend/src/hooks/useRecommendations.ts`, `frontend/src/components/RecommendationSection.tsx`, `frontend/src/pages/ProductDetailPage.tsx` |
| Frontend tests | `frontend/src/test/recommendation-widget.test.tsx`, `frontend/src/test/behavior-tracking-ui.test.tsx` |
| Docs/plan | Spec 09, progress 10D, báo cáo này, `rec-improvement-plan.md` |

Không thêm dependency hoặc migration. Các harness/ảnh/dump/log trong `backups/rec-improvement-20261016` bị gitignore, không phải code demo/persona được đưa vào repository.

## Task tiếp nối — PDP context candidate augmentation

### Kết luận: Step D vẫn PARTIAL

Đã triển khai augmentation đúng boundary và kiểm tra runtime, nhưng **chưa đạt mục tiêu ít nhất 4/12 liên quan**. Không chuyển DONE chỉ theo yêu cầu ghi báo cáo nếu bằng chứng thực tế chưa đạt. Không chỉnh công thức, tham số, catalog hoặc điểm trung bình để làm đẹp kết quả.

Một giả thuyết trong task cần sửa: pool cũ không phải hoàn toàn thiếu sản phẩm cùng category/brand. Đọc cache cá nhân sau recompute cho thấy **2/150 món liên quan**, chỉ là không lọt top12. Retrieval thiếu độ phủ là một giới hạn, nhưng **không phải nguyên nhân duy nhất**.

### Thay đổi ở lượt này

- `EventCatalogReader` thêm `findContextCandidates(UUID categoryId, UUID brandId, int limit)`; Catalog thực thi bằng một JDBC query, bind/clamp limit 40, product/category/brand active, category OR brand. Thứ tự category trước, sold/rating giảm dần, UUID tăng dần. Predicate tương thích hai index V9; không tuyên bố planner chắc chắn dùng index cho catalog 300 món.
- Serving resolve context một lần cho cả retrieval và virtual VIEW; merge bằng productId, ưu tiên toàn bộ CandidateRecord cũ. Pool trong request tối đa 190, cache vẫn 150, không thêm Redis key theo PDP, không persist context VIEW. Truy vấn rỗng/lỗi tiếp tục với pool gốc.
- Với món mới chọn bootstrap `sold/maxSoldContext` trong [0,1] theo phương án task cho phép. Rating chỉ là tie-break Bayesian m=5 với mean có trọng số review trong tập context; không sửa prior/global rating của engine batch. Đây là fallback retrieval, không phải five-factor personalized base, và prior cục bộ là giới hạn so sánh giữa nguồn. Không dùng base trung bình hoặc điểm sàn để ép cạnh tranh.
- Mọi ứng viên bổ sung vẫn đi qua bulk active/stock/purchased/exclusion rồi OnlineRanking hiện có. Source response vẫn là source của pool gốc theo contract; không nên diễn giải rằng mọi item được trả với source personalized đều có base hybrid cá nhân.
- Tests mới: pool chỉ category A + context B có supplements vào top12; duplicate giữ base; query lỗi/rỗng; Home không lookup; zero sold không nhận điểm sàn; inactive/out-of-stock/purchased/exclude bị loại; Catalog thật kiểm tra ordering, activation, limit kể cả caller truyền 500.

### Số liệu runtime fixture cũ

DB clone từ backup dev mới, **không tạo persona hoặc sửa catalog**. Cùng user có lịch sử và context `03f9b0ae-78bb-41de-a0c4-e351dd4f3d31`. Scheduler/freshness/backfill/order expiration/ZaloPay/reconciliation tắt, Redis DB13/vhost cô lập như lượt trước.

| Chỉ số | Kết quả |
|---|---:|
| Pool gốc | 150 |
| Món liên quan trong pool gốc | 2 |
| Query context trả | 33 |
| Món mới sau dedup | 31 |
| Pool online sau merge | 181 |
| Món liên quan top12 trước/sau | 0 / 0 |
| Base lớn nhất của món mới | 0.0358208955 |
| Trần final món mới với multiplier 1.5 | 0.0537313433 |
| Final nhỏ nhất trong top12 đã đo | 0.48905442 |
| Lặp 3 request cùng input | Cùng IDs/thứ tự/điểm |
| Cache candidate cá nhân | Byte-for-byte không đổi |
| GET thêm user_events/session key | 0 / không |
| Món cũ xuất hiện sau merge giữ đúng base | 12/12 |

Trong 33 món context có sản phẩm sold=335 đã ở pool cũ; base cũ của nó được giữ là 0.16574989. Món cũ liên quan còn lại sold=14 có base=0.17137260. Món mới sold cao nhất chỉ 12 nên normalized base tối đa =12/335. **Ngay cả boost cực đại cũng không thể cạnh tranh** với top12 này. Diversity là penalty mềm, không phải quota category; nó không bảo đảm đủ 4 món liên quan. Không loại món sold cao khỏi mẫu số, thay normalizer hay nâng base sau khi thấy số liệu.

`augmentation-runtime.json` lưu pool liên quan, supplements, top12, điểm, cache invariance và kết quả Guest. Admin recompute được gọi trước phép đo để tạo cache; mọi request so sánh sau đó không recompute, không ghi Event API. Không dùng unit fixture có base thuận lợi để tuyên bố runtime đã đạt.

### Latency

HTTP loopback, cùng user/cache, 5 cặp warmup rồi 30 cặp request, đảo thứ tự gọi theo cặp. Baseline là không truyền context; augmentation truyền context, nên chênh lệch bao gồm resolve context + catalog query + chấm thêm ứng viên, **không phải riêng thời gian SQL**.

| Path | p50 ms | p95 ms |
|---|---:|---:|
| Không context | 22.552 | 40.205 |
| Có context augmentation | 31.229 | 45.835 |
| Chênh lệch các percentile | +8.677 | +5.629 |

Đây là lượt đo local 30 mẫu/catalog nhỏ, có hoạt động test trên cùng máy; không coi là SLO production hoặc thống kê tải đồng thời. Cache/context không có thay đổi giữa các mẫu.

### An toàn dữ liệu và quyết định còn thiếu

- Backup trước runtime: `augmentation-dev-before.dump`, SHA256 `25B2C3353D2C39C267AB03BFC3F2D740FE3C63ADBDAAC8CDE79B1C2AEF26B037`.
- Restore backup vào `rec_augmentation_before_20261016`, so toàn bộ 32 bảng với dev bằng count + MD5 ordered row JSONB: **0 differences**, `augmentation-dev-comparison.json`.
- Dump clone sau runtime: `augmentation-isolated-after.dump`, SHA256 `90EE820F85CAF06DAC1FC3780B0B63EB901D8562CB751BE7D51CAF64271EE71E`.
- Login dùng tài khoản có sẵn trong clone; hash/verifiedAt tạm phục vụ test được phục hồi trong finally. Không chạm credential dev, không lưu JWT/password trong báo cáo. Freshness mặc định vẫn false.
- Cần người dùng duyệt chính sách cạnh tranh của supplemental candidates hoặc chính sách trộn PDP trước khi mở rộng tiếp. Việc thay point scale, thêm quota hoặc chuyển sang scorer khác không được tự coi là đã được chốt. Giữ patch để review; không commit/push, không tự chuyển Step D sang DONE.

### Gate lượt augmentation

Frontend: **63/63**, lint và production build đạt. Targeted backend: **28/28** đạt trước khi mở rộng thêm assertion cap/top12; full clean gate cuối cùng sẽ được ghi ngay dưới đây. Hai lượt targeted trước có lỗi thiết lập test (fixture inactive variant chưa inactive product; restub Mockito đã ném exception) và broker vhost mới chưa có queue email; đã sửa thiết lập và chạy lại, không sửa commerce hoặc công thức để né lỗi.

Full clean gate cuối lượt: **377 tests run, 0 failures, 0 errors, 3 skipped**, BUILD SUCCESS, 03:03 phút, kết thúc 23:19:48 +07 ngày 16/10/2026. Log `augmentation-backend-clean.log`. Lệnh: `./mvnw.cmd clean test -Ddebug=false -Dlogging.level.root=INFO -Dspring.rabbitmq.virtual-host=/rec-improvement-20261016`. Ba skip như lượt trước: hai ZaloPay ngoài và benchmark opt-in. Không diễn giải là 377 test passed; 374 executed passed, 3 skipped. Source backend không đổi sau gate này.

`lint_runner.py frontend`: npm lint và tsc đạt, không lỗi; `type_coverage.py frontend`: acceptable, không explicit any/@ts-ignore, phân tích 73 file. Frontend vẫn có cảnh báo Happy DOM không tải script Google GIS trong test, không phải bằng chứng Chrome Google flow. Lượt này chạy HTTP runtime backend, không chạy lại browser smoke của A/B; bằng chứng browser trước đó được giữ nguyên, không giả nhận đã chạy lại.

| Mục task tiếp nối | Trạng thái | Bằng chứng/kết luận |
|---|---|---|
| 1. Catalog read boundary và query bounded | DONE | Query limit clamp 40, real PostgreSQL test activation/ordering/cap |
| 2. Merge supplements và giữ filters/ranking | DONE | Dedup giữ record, Home không query context; filters bulk; không key PDP |
| 3. Unit/integration | DONE | 6 test mới, full clean 377 run/0 failure/0 error/3 skip |
| 3. Runtime top12 đạt ≥4 liên quan | PARTIAL | 31 món mới đã vào pool; vẫn 0/12 liên quan, có trần điểm chứng minh nguyên nhân |
| 3. Frontend gate | DONE | 63/63, lint/tsc/build đạt |
| 3. Dev nguyên vẹn | DONE | 32 bảng so với restore backup, 0 diff; kiểm lại sau full gate |
| 4. Báo cáo và không commit/push | DONE | Báo cáo/spec/plan cập nhật, chưa commit/push |
| Chuyển Step D sang DONE | NOT DONE | Không đủ bằng chứng đạt D3.2; cần chốt chính sách PDP tiếp theo |

File thêm/sửa **riêng task tiếp nối**: `EventCatalogReader.java`, `EventCatalogReadService.java`, `RecommendationServingService.java`, `RecommendationServingServiceTest.java`, `RecommendationOnlineIntegrationTest.java`, spec 09, báo cáo này, `rec-improvement-plan.md`. Không sửa frontend ở lượt này. `OnlineRanking.java`, `HybridScoring.java` và toàn bộ migration vẫn không có git diff. Những thay đổi A–C đang có trong worktree được giữ nguyên.

Cleanup đã hoàn tất sau gate: dừng đúng backend smoke PID11596/cổng48083; xóa đúng hai DB tạm `rec_improvement_20261016`, `rec_augmentation_before_20261016` sau khi xác nhận không còn connection và dump sau có hash đúng. Có thể khôi phục từ hai dump augmentation đã lưu. Xóa đúng 2 key của Redis DB13 về DBSIZE=0; gỡ vhost smoke sau khi kiểm tra 6 queue đều 0 ready/unacked/consumer. Không đụng DB dev, Redis mặc định hay app dev thường. Bằng chứng `augmentation-cleanup.json`; artifact/harness tiếp tục gitignored, không thêm công cụ demo được track.

## Chốt Step D — PDP interleaved blending (17/10/2026)

### Chính sách đã được người dùng duyệt

Thay **selection policy trên PDP**, không sửa công thức điểm: sau lọc/scoring chung, tạo nguồn context (cùng category hoặc brand) và nguồn gốc (thuộc cache cá nhân/trending trước augmentation). Vị trí 1,4,7,10 ưu tiên context, còn lại ưu tiên nguồn gốc; mỗi lần gọi OnlineRanking.chooseNext với **toàn bộ prefix** để diversity xuyên nguồn. Chọn xong xóa productId khỏi cả hai tập. Nguồn cạn được bù tại chỗ; không thiếu K nếu union đủ món. Context không resolve được và Home tiếp tục dùng OnlineRanking.diversify nguyên trạng.

Đây là đánh đổi sản phẩm có chủ đích: chấp nhận một số món có final thấp hơn để đáp ứng ngữ cảnh PDP, không gán điểm ảo để cạnh tranh trên một scale. Vì vậy kết quả không cần giảm dần theo finalScore toàn cục. 4 vị trí không phải hạn mức tối đa cho related items, cũng không ép đủ 4 nếu thiếu món hợp lệ.

### Runtime fixture thực tế

Giữ nguyên fixture context `03f9b0ae-78bb-41de-a0c4-e351dd4f3d31`, DB clone có backup, không tạo persona hoặc sửa catalog/sold/rating. Cùng pool 150, query context 33, 31 món mới, union 181. Ba lần HTTP cùng input cho kết quả giống nhau. Guest cũng trả đủ 12 và có 4 món liên quan.

| Vị trí context | ProductId | baseScore | finalScore |
|---|---|---:|---:|
| 1 | `4c0b26e5-e325-4dd2-9881-867e860c4006` | 0.17137260 | 0.20034575 |
| 4 | `be02208b-ac4d-4cd6-9616-16790f5b4b6b` | 0.16574989 | 0.19362678 |
| 7 | `68815241-8099-4ae7-8415-2190f75454b9` | 0.03582089552238806 | 0.04311151 |
| 10 | `92eed0cf-11c7-4fb1-a0e7-ddfedc041507` | 0.03283582089552239 | 0.04088939 |

Cả 4 cùng category `6198d5ec-d6d7-43f3-bf6d-f00da4ef9400` với context. **Top12 từ 0/12 lên 4/12 liên quan**. 12 productId duy nhất, không có bộ ba category trùng liền nhau trong fixture. Hai related đầu đã thuộc pool gốc, hai món còn lại được augmentation bổ sung: không nâng base cũ hoặc mới. 10 món thuộc cache cũ xuất hiện trong kết quả đều giữ đúng base; cache user byte-for-byte không đổi, GET không thêm user_events hoặc key session.

`blending-runtime.json` lưu IDs/thứ tự/điểm, slot, triple check, Guest, cache invariance và latency. Không coi kết quả này là đánh giá người dùng thật/CTR. Lượt này không chạy lại Chrome UI smoke; các browser checks A/B trước đó giữ bằng chứng riêng, không giả nhận mới chạy lại.

### Test và giới hạn diversity

`PdpInterleavingTest` bổ sung 7 test:

1. Base context thấp vẫn được chọn đúng vị trí, base không đổi và không ghi cache/session.
2. Context chỉ có 2 món vẫn bù đủ K=12/16/20, không trùng.
3. Nguồn gốc hết món hợp lệ vẫn lấy bù từ context để đủ K.
4. Món thuộc cả hai nguồn chỉ xuất hiện một lần.
5. Brand penalty từ món context vừa chọn làm đổi lựa chọn ở **vị trí cá nhân hóa**, dù final gốc của món bị phạt cao hơn.
6. Home bằng chính xác IDs/thứ tự/final của OnlineRanking.diversify trên cùng input cố định, không lookup context.
7. Context không tồn tại hoặc lookup ném lỗi cho kết quả giống đường bình thường.

Home HTTP không truyền context của lượt này có cùng 12 IDs và thứ tự với evidence trước patch. Các giá trị điểm cross-run không hoàn toàn bằng nhau vì recompute ở evaluationTime khác; **không dùng so sánh hai thời điểm đó để kết luận numeric equality**. Test cùng input cố định ở trên là bằng chứng equality của thuật toán Home.

Penalty 0.75 là mềm: **không thể cam kết cấm ba món cùng category liên tiếp trong mọi catalog** mà vẫn giữ nguyên công thức và bù đủ K khi pool chỉ có một category. Task này giữ penalty, chứng minh cross-source effect và triple=0 trên fixture; không thêm hard constraint trái thiết kế.

### Chi phí và an toàn dữ liệu

30 cặp HTTP loopback, 5 cặp warmup, đảo thứ tự theo cặp:

| Path | p50 ms | p95 ms |
|---|---:|---:|
| Không context | 15.957 | 20.789 |
| PDP retrieval + blending | 22.202 | 29.525 |

Chênh lệch +6.245ms p50/+8.736ms p95 bao gồm resolve, retrieval và selection; không phải riêng chi phí blending hay SLO production. Không so sánh số local của hai lượt khác nhau như benchmark tăng tốc có kiểm soát.

- Backup mới trước runtime: `blending-dev-before.dump`, SHA256 `24224798AE29812AE36E985E2164BCF142BEB41C716CE4FFDDB07DFC9AC562E0`.
- Dump clone sau runtime: `blending-isolated-after.dump`, SHA256 `C68F8B632E8ABF194B5EF90D67A9C73855457C9B78C686B360DA156ECB48FC47`.
- Restore backup vào DB đối chiếu riêng rồi so đủ 32 bảng với dev: **differences=[]**, evidence `blending-dev-comparison.json`. Hash/password clone tạm phục vụ login đã phục hồi trong finally; không ghi DB dev, không đổi .env dev, freshness vẫn false.
- Source đợt này: `RecommendationServingService.java`, test mới `PdpInterleavingTest.java`, spec09, báo cáo này và plan. Không thêm dependency/migration/cache key, không sửa OnlineRanking/HybridScoring hoặc frontend. Mọi thay đổi A–C và augmentation trước đó vẫn được giữ nguyên trong worktree.

### Gate cuối và quyết định đóng D

**Step D chuyển PARTIAL → DONE ngày 17/10/2026**, giới hạn ở các tiêu chí kỹ thuật và fixture đã kiểm chứng, không tuyên bố chất lượng trên khách thật đã đạt tối ưu.

| Tiêu chí | Trạng thái | Bằng chứng |
|---|---|---|
| D3.2 PDP liên quan | DONE | Fixture cũ 4/12, đúng 1/4/7/10, lặp 3 lần ổn định; Guest cũng 4/12 |
| Dedup và diversity xuyên nguồn | DONE | 12 ID duy nhất; fixture không category triple; test chọn món khác do penalty từ nguồn context |
| Fallback đủ K và context thiếu/lỗi | DONE | Tests K=12/16/20, context 2 món, nguồn gốc cạn; context resolve lỗi/missing giống đường thường |
| Home không đổi | DONE | Fixed-input equality với OnlineRanking.diversify; HTTP cùng 12 ID/thứ tự so evidence trước policy |
| Backend clean regression | DONE | **384 run, 381 passed, 3 skipped, 0 failures, 0 errors**, BUILD SUCCESS, **MavenExit=0** |
| Frontend | DONE | **63/63**, npm lint, tsc, production build; lint_runner/type_coverage đạt |
| DB dev | DONE | 32 bảng đối chiếu restore baseline, 0 differences; kiểm lại sau clean gate |
| Cleanup / Git | DONE | Tài nguyên smoke đã dọn, backup còn; không commit/push, nhánh feature/rec-improvement |

Backend gate authoritative: `blending-backend-verified.log`, kết thúc **00:13:45 +07, 17/10/2026**, 03:01 phút. Chạy `cmd.exe /d /c "mvnw.cmd clean test -Ddebug=false -Dlogging.level.root=INFO -Dspring.rabbitmq.virtual-host=/rec-improvement-20261016 > .../blending-backend-verified.log 2>&1"`, lấy và exit theo `$LASTEXITCODE`; launcher in `MavenExit=0`. Lượt trước cũng báo BUILD SUCCESS/384 test nhưng wrapper PowerShell trả 1 do đường capture native stderr chưa rõ; không dùng riêng mã wrapper đó làm kết luận, đã chạy lại và xác minh exit 0. Không sửa source để làm suite xanh. Ba skip: hai ZaloPay external và benchmark opt-in đã có, không bỏ qua test PDP mới.

Không cộng dồn hai lượt backend. Frontend logs `blending-frontend-test.log`, `blending-frontend-lint.log`, `blending-frontend-build.log`; Happy DOM Google GIS warning cũ không phải lỗi production. Git diff --check đạt (exit0), chỉ cảnh báo LF/CRLF. OnlineRanking/HybridScoring/migrations không có diff.

Cleanup: dừng đúng backend smoke PID16176/cổng48083, xóa đúng `rec_improvement_20261016` và `rec_augmentation_before_20261016` sau khi dump và kiểm tra không còn connection; có thể khôi phục từ hai dump blending nêu trên. Redis DB13 xóa đúng 2 key smoke, DBSIZE=0. Vhost riêng được dọn; do chạy lại gate để xác minh exit code, tạo lại **chỉ topology** 6 queue/2 exchange trong vhost riêng, không sao chép message hoặc sửa vhost mặc định; sau gate kiểm tra 6 queue 0 ready/unacked/consumer rồi gỡ lần cuối. `blending-cleanup.json` và `blending-dev-comparison.json` lưu bằng chứng. App dev thường, DB dev, Redis mặc định không bị sửa.

Không còn quyết định bắt buộc để đóng D trong scope này. Giới hạn giữ nguyên: diversity mềm không cấm tuyệt đối category triple; prior/rating và provenance của bootstrap supplements như §7; source personalized là source pool gốc; đo local/fixture không suy ra CTR hay mức phù hợp khách thật. Freshness mặc định **false**, không tự bật hoặc triển khai lên dev/deploy. **Không commit/push.**

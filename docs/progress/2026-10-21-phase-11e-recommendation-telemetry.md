# Phase 11E — Tracking và báo cáo hiệu quả recommendation

**ĐÃ HOÀN THÀNH VÀ KIỂM CHỨNG — 21/10/2026.** Nhánh `feature/phase-11e-recommendation-telemetry`, mang theo worktree 11D chưa commit và deployment changes có sẵn. Không tự commit/push hoặc migrate dev/production. [Contract](../requirements/05-recommendation-telemetry.md), [evidence](evidence/phase-11e-live-acceptance.json), [harness](../../scripts/acceptance/recommendation-telemetry.cjs).

## 1. Kết quả kiểm chứng

| Gate | Kết quả |
|---|---|
| Backend clean verify | **458 tests: 455 passed, 3 opt-in skipped, 0 failures/errors; BUILD SUCCESS**; 06:13, kết thúc21:46:51 +07 |
| TelemetryPostgresIntegrationTest | **10/10**, PostgreSQL16 + Flyway V1–V22, real JWT/HTTP/transactions và SQL metrics |
| Targeted telemetry/serving/PDP | **27/27**; giữ source cũ, scores/interleaving/eligibility; metadata context riêng |
| Frontend | **111/111 trong18 files**, bao gồm8 hook viewport +3 transport +3 Admin metrics; ESLint và TypeScript/Vite build PASS |
| HTTP + Chrome + PostgreSQL/Redis thật | **7/7 nhóm PASS**, không mock/intercept API, không page errors; desktop1440/mobile390 không overflow |

Ba backend tests skipped là hai ZaloPaySandboxSmokeTest và một RecommendationComputeBenchmarkTest opt-in; không có test 11E bị skip. Suite có cảnh báo H2 dialect/Testcontainers reconnect sau shutdown và Surefire buộc JVM test thoát sau30s; test report và Maven result cuối vẫn SUCCESS. Frontend Happy DOM còn warning Google GIS trong test auth cũ, không phải test failure. Không test payment/card trong task này.

| Kịch bản | Bằng chứng |
|---|---|
| Chữ ký, expiry, user/product/render bind | `tokenCannotBeTamperedReplayedForDifferentUserProductRenderOrAfterExpiry`; live token tamper, đổi render, token Customer dùng bởi user khác đều400 |
| Implicit click + atomic dedup | `implicitClickIsAtomicIdempotentAndDoesNotTouchFiveFactorEvents`; live2 request song song cùng key → đúng1 IMPRESSION,1 CLICK,0 user_events |
| Parent bắt buộc/rollback | `explicitClickRequiresImpressionAndInvalidBatchRollsBackEverything`; explicit click thiếu impression409, batch có event sai rollback tất cả |
| Concurrency | `parallelRetryCreatesExactlyOneImpressionAndClick`: hai thread/transaction thật, đúng1 parent/1 child; live FK audit invalid parents=0 |
| Weighted CTR/render ratio/min sample | `ctrIsWeightedNotAveragesAndWidgetRatioUsesObservedRenders`: 1 clicked/10 impression=10%; personalized render1/9=11,11%; min20 rỗng/min1 có2 sản phẩm |
| Ngày VN/click muộn/asOf | `impressionCohortKeepsLaterClicksAtAsOfAndVietnamDayBoundary`: 17:00 UTC thuộc ngày mới VN; click sau cutoff chưa tính; zero denominator=null |
| Provenance | `legacyAndTestRowsNeverEnterLiveMetrics`; live thêm TEST telemetry + legacy logs không đổi cohort LIVE |
| Coverage cùng audience/schema | `coverageUsesSameVerifiedCustomerOnlyAudienceAndVersionedProfiles`; unverified/banned/dual ADMIN bị loại, schema legacy1/JSON thiếu field không tính. Live Customer recompute lưu2, cold legacy1: **1/2=50%**, fresh24h=1 |
| Auth/rate/filter | `httpGuardsBatchValidationAndRateLimits`; anonymous401, Admin403, empty batch400,429, Redis null503, Admin-only metrics và quá366ngày400. Live60 batch thành công, batch61=429 |
| Serving origin/legacy | `responseTokensAreCustomerOnlyAndLegacyFieldsRemain`, serving/PDP/Redis cache regressions; live source personalized/trending giữ nguyên, bootstrap/cached bootstrap vẫn CATALOG_FALLBACK, Guest/Admin token=null |
| Hook viewport | `recommendation-telemetry.test`: exactly50%/1s, reset khi ra khỏi viewport/hidden, đợi ảnh load, fast-click implicit, normal click/impression link, dedup/StrictMode/rerender, Guest/Admin excluded |
| Transport | `telemetry-transport.test`: đổi user/logout/Admin thì drop, JWT keepalive, retry cùng payload/key, không auth refresh/lỗi signature không retry |
| Admin UI | `admin-recommendations.test`: số mẫu/weighted %, default20, date/placement/pool/min filters, giữ số liệu cũ/stale. Chrome render Top1, coverage50%, charts/breakdowns/mobile |
| Viewport thực tế + navigation | Chrome Home ghi nhận ít nhất5 impression ở mốc quan sát ban đầu từ ảnh tải thật, PDP có8, click nhanh qua React navigation được lưu implicit. Scroll đến item context xác nhận row CONTEXT_AUGMENTATION + CATALOG_FALLBACK thực sự được ghi |

Đối soát lần live cuối: **25 impressions,2 clicked impressions → CTR8%**;4/4 render nhìn thấy có PERSONALIZED →100%; coverage1/2→50%. Database có0 click thiếu parent, user_events chỉ có1 VIEW_PRODUCT của luồng PDP sẵn có; impression/click không tạo behavioral event. Các số này là fixture trên DB cô lập, không phải kết quả khách thật hoặc bằng chứng causal uplift. Chi tiết thời điểm/counters ở JSON evidence.

## 2. Migration V22 và diff chính

[V22 đầy đủ](../../backend/src/main/resources/db/migration/V22__recommendation_telemetry.sql), không sửa V1–V21. Một bảng telemetry mới, User-owned view cho coverage và snapshot version marker; không sửa V7 logs/events.

Đã so SHA-256 từng migration V1–V21 trong source với bản đã đóng gói ở JAR nghiệm thu 11D: **21/21 khớp byte**, bao gồm V21 chưa commit trong worktree. application.yml và các source five-factor/scoring/interleaving không đổi trong 11E.

```sql
ALTER TABLE user_preference_snapshots ADD COLUMN schema_version INTEGER NOT NULL DEFAULT 1;
-- upsert mới: schema_version=2; legacy không được tự backfill thành profile đã kiểm chứng.
UNIQUE (user_id,render_id,product_id,event_type),
UNIQUE (impression_id),
FOREIGN KEY (impression_id,user_id,render_id,product_id)
    REFERENCES recommendation_telemetry(id,user_id,render_id,product_id)
-- event_type/placement/pool_source/provenance/position đều có CHECK;
-- click cần impression_id, impression không có parent.
```

Token dùng key domain riêng, TTL900s và constant-time comparison:

```java
new Claims(1,user,response,render,product,pool,fallback,placement,position,
           origin,provenance,clock.instant().plusSeconds(900).getEpochSecond());
// HMAC-SHA256(body) với key SHA256("recommendation-telemetry-v1:" + secret)
MessageDigest.isEqual(sign(parts[0]), Base64.getUrlDecoder().decode(parts[1]));
// verify userId, renderId, productId, version, provenance và expiry trước khi ghi.
```

ResponseToken không phải access JWT. Controller xác thực JWT/roles; User-owned port kiểm tra ACTIVE/CUSTOMER và không ADMIN một lần nữa. Payload không chọn user/nguồn/placement/position/provenance authoritative. Event.toString che token.

Ingestion transaction sort khóa theo render/product/type; fast-click implicit trước tiên upsert IMPRESSION, sau đó CLICK select parent đúng response và unique key; batch lỗi rollback. Server lưu Clock nhận event. Redis limiter riêng TTL60s,60 batch/phút/user; unavailable fail closed503. Client best effort nên navigation/commerce không chờ API này.

SQL aggregation tại Recommendation, theo **cohort impression**, click đến mốc asOf:

```sql
WITH cohort AS (
  SELECT i.*, EXISTS (
    SELECT 1 FROM recommendation_telemetry c
    WHERE c.impression_id=i.id AND c.event_type='CLICK'
      AND c.provenance='LIVE' AND c.occurred_at<=:asOf
  ) clicked
  FROM recommendation_telemetry i
  WHERE i.event_type='IMPRESSION' AND i.provenance='LIVE'
    AND i.occurred_at>=:start AND i.occurred_at<:end AND i.occurred_at<=:asOf
)
SELECT count(*) impressions, count(*) FILTER(WHERE clicked) clicks,
       count(DISTINCT render_id) renders,
       count(DISTINCT render_id) FILTER(WHERE pool_source='PERSONALIZED') personalized
FROM cohort;
```

CTR = clicks/impressions×100, không AVG(CTR). Click parent unique + EXISTS bảo đảm <=100%; mẫu0 null. Top SQL GROUP BY product_id/HAVING count>=min/ORDER BY unrounded CTR LIMIT20; tên/slug lấy qua Catalog read port batch, không N+1. Coverage join User-owned eligible projection, kiểm tra schema2/JSONshape/computedAt, trả độ mới riêng.

## 3. Hook viewport và UI

```ts
new IntersectionObserver(entries => { /* lưu ratio, evaluate card */ },
                         { threshold: [0, 0.5, 1] })
// Chỉ primary image.complete && naturalWidth>0 và reveal xong.
if (document.hidden || ratio < 0.5 || !loaded || !shown) cancelTimer()
else startTimer(1000) // chưa qualify; không cộng dồn nhiều lượt đi qua
const implicit = type === 'CLICK' && !impressions.has(productId)
// debounce250ms/max40, keepalive + bearer JWT; retry1 lần sau800ms cùng key.
```

RenderId lấy từ response server, không random lại trong React render/effect. Hooks cũ tiếp tục reuse serving promise trong StrictMode. Bộ đếm và metadata gắn theo response/user; bỏ responses cũ và drop queue khi chuyển identity/logout. Home và PDP dùng chung RecommendationSection nên cùng cơ chế, không copy logic ở PDP. Chỉ navigation links (left/middle/keyboard), không gán quick-add thành recommendation click.

Trang `/admin/recommendations` dùng DESIGN.md, SVG/CSS và form/table có labels; không thêm thư viện. Mặc định30 ngày/min20; date custom max366, placement/pool filters, Top threshold chỉ ảnh hưởng sản phẩm. Dùng window/asOf từ overview cho series/products; coverage hiện tại có timestamp riêng. CTR chart ngắt khi không có mẫu, có marker cho ngày đơn lẻ/bảng số liệu; counts cạnh tỷ lệ. Loading skeleton, empty và stale/error/retry; ngưỡng/kỳ được ghi theo dataset đã tải thành công.

## 4. Commands, logs và cleanup

PowerShell, tạo vhost riêng và cấp guest quyền trước suite; không purge RabbitMQ/dev database:

```powershell
# backend/
mvn.cmd '-Dmaven.repo.local=C:\Users\ADMIN\.m2\repository' '-Ddebug=false' '-Dlogging.level.root=WARN' '-Dlogging.level.com.conglapdev.fashionecommerce=WARN' '-Dspring.rabbitmq.virtual-host=/phase11e-test-20261021' '-Dspring.rabbitmq.dynamic=true' clean verify
# frontend/
npm.cmd test
npm.cmd run lint
npm.cmd run build
# root: có JAR vừa build, Docker và Chrome
node scripts/acceptance/recommendation-telemetry.cjs
```

Logs ignored: backups/phase11e/backend-clean-verify.log, backend-targeted.log, frontend-tests.log, frontend-build.log, frontend-lint.log, live-run.log, live-backend.log, live-vite.log. Screenshot: live-home-viewport.png, live-recommendation-metrics-desktop.png, live-recommendation-metrics-mobile.png; đã xem desktop, browser kiểm tra mobile width390. Harness xóa runtime properties chứa credential, đóng Java/Vite/Chrome và xóa PG/Redis/vhost tạo riêng. Test vhost của suite cũng dọn sau gate. Không chạm Cloudinary/dev data/payment fixtures.

Lượt đầu harness cần sửa parse body rỗng của401 và thời điểm seed legacy snapshot (serving có thể enqueue recompute từ snapshot có sẵn); đã chạy lại toàn bộ live cuối PASS. TypeScript bắt mock IntersectionObserverEntry thiếu trường; mock đã có full shape và build cuối PASS. Những lượt đầu không phải bằng chứng nghiệm thu cuối.

## 5. File list

- [backend/src/main/java/com/conglapdev/fashionecommerce/catalog/service/TelemetryProductAdapter.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/service/TelemetryProductAdapter.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/controller/RecommendationController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/controller/RecommendationController.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/controller/RecommendationMetricsController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/controller/RecommendationMetricsController.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/controller/TelemetryController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/controller/TelemetryController.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/dto/MetricsQuery.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/dto/MetricsQuery.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/dto/TelemetryBatch.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/dto/TelemetryBatch.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/entity/UserPreferenceSnapshot.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/entity/UserPreferenceSnapshot.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/model/CandidateRecord.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/model/CandidateRecord.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/PreferenceSnapshotStore.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/PreferenceSnapshotStore.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/RecommendationMetricsService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/RecommendationMetricsService.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/RecommendationPresentationService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/RecommendationPresentationService.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/RecommendationServingService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/RecommendationServingService.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/RedisCandidateCache.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/RedisCandidateCache.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/TelemetryIngestionService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/TelemetryIngestionService.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/TelemetryRateLimiter.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/TelemetryRateLimiter.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/TelemetryTokenService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/TelemetryTokenService.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/shared/read/TelemetryAudienceReader.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/shared/read/TelemetryAudienceReader.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/shared/read/TelemetryProductReader.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/shared/read/TelemetryProductReader.java)
- [backend/src/main/java/com/conglapdev/fashionecommerce/user/service/TelemetryAudienceAdapter.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/user/service/TelemetryAudienceAdapter.java)
- [backend/src/main/resources/db/migration/V22__recommendation_telemetry.sql](../../backend/src/main/resources/db/migration/V22__recommendation_telemetry.sql)
- [backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/PdpInterleavingTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/PdpInterleavingTest.java)
- [backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/RecommendationServingServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/RecommendationServingServiceTest.java)
- [backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/RedisCandidateCacheIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/RedisCandidateCacheIntegrationTest.java)
- [backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/RedisCandidateFallbackTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/RedisCandidateFallbackTest.java)
- [backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/TelemetryPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/TelemetryPostgresIntegrationTest.java)
- [docs/README.md](../../docs/README.md)
- [docs/api/01-current-api.md](../../docs/api/01-current-api.md)
- [docs/architecture/09-two-tier-recommendation-engine.md](../../docs/architecture/09-two-tier-recommendation-engine.md)
- [docs/current-system.md](../../docs/current-system.md)
- [docs/database/03-physical-data-design.md](../../docs/database/03-physical-data-design.md)
- [docs/design/sitemap.md](../../docs/design/sitemap.md)
- [docs/progress/2026-10-21-phase-11e-recommendation-telemetry.md](../../docs/progress/2026-10-21-phase-11e-recommendation-telemetry.md)
- [docs/progress/evidence/phase-11e-live-acceptance.json](../../docs/progress/evidence/phase-11e-live-acceptance.json)
- [docs/requirements/05-recommendation-telemetry.md](../../docs/requirements/05-recommendation-telemetry.md)
- [frontend/src/App.tsx](../../frontend/src/App.tsx)
- [frontend/src/api/recommendation.ts](../../frontend/src/api/recommendation.ts)
- [frontend/src/api/recommendationMetrics.ts](../../frontend/src/api/recommendationMetrics.ts)
- [frontend/src/api/recommendationTelemetry.ts](../../frontend/src/api/recommendationTelemetry.ts)
- [frontend/src/components/AdminLayout.tsx](../../frontend/src/components/AdminLayout.tsx)
- [frontend/src/components/RecommendationSection.tsx](../../frontend/src/components/RecommendationSection.tsx)
- [frontend/src/hooks/useRecommendationTelemetry.ts](../../frontend/src/hooks/useRecommendationTelemetry.ts)
- [frontend/src/hooks/useRecommendations.ts](../../frontend/src/hooks/useRecommendations.ts)
- [frontend/src/pages/AdminRecommendationsPage.tsx](../../frontend/src/pages/AdminRecommendationsPage.tsx)
- [frontend/src/test/admin-recommendations.test.tsx](../../frontend/src/test/admin-recommendations.test.tsx)
- [frontend/src/test/recommendation-telemetry.test.tsx](../../frontend/src/test/recommendation-telemetry.test.tsx)
- [frontend/src/test/telemetry-transport.test.ts](../../frontend/src/test/telemetry-transport.test.ts)
- [phase-11-admin-dashboard.md](../../phase-11-admin-dashboard.md)
- [phase-11e-implementation.md](../../phase-11e-implementation.md)
- [scripts/acceptance/recommendation-telemetry.cjs](../../scripts/acceptance/recommendation-telemetry.cjs)

## 6. Giới hạn

- V22 chỉ apply trong DB test/acceptance. Worktree 11D + deployment còn nguyên; chưa commit/push/deploy, 11F vẫn là mốc riêng.
- Token/batch không chứng minh người thật/attention thật; telemetry quan sát và có thể mất log do offline/đóng browser/token15phút/JWT expiry. Queue RAM, retry hữu hạn; không có exactly-once transport hoặc replay log bền vững.
- occurred_at là giờ server nhận, không backdate theo browser. Nhiều HTTP query chung asOf không phải cùng MVCC snapshot; refresh để đối soát khi có late/backdated writes.
- Legacy recommendation_logs không backfill exposure; cache thiếu origin được ghi unknown fallback; snapshot schema1 cần recompute để vào coverage. Profile coverage không đồng nghĩa hồ sơ mới/đủ hành vi hoặc HTTP serving personalized.
- Server provenance mặc định LIVE; automation phải dùng môi trường riêng hoặc config TEST. Không có client param cho phép biến test thành LIVE.
- Không đo causal uplift/A-B, không purchase/cart attribution; five-factor/ranking/legacy behavior events giữ nguyên.

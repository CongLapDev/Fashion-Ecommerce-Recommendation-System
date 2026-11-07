# Phạm vi bổ sung Cart upgrade — 05/11/2026

Đối chiếu commit `5548359`: công thức và GET HOME/PDP trong đặc tả bên dưới giữ nguyên. Contract mới ADD_TO_CART/CART/sales và history được mô tả ở [as built](../requirements/10-cart-recommendation-upgrade.md), [luồng dữ liệu cập nhật](07-recommendation-data-flow.md) và [sequence cart/sales](../diagrams/sequence/27-cart-recommendation-serving.puml). Augment mới có budget40 tổng, context100 và full exclusions độc lập. “Union normalize” chỉ là union các ứng viên **augment** sau dedup; pool cache giữ điểm gốc, không normalize chung với augment. Session multiplier/diversity không bảo đảm cân bằng hai thang điểm. Không đổi CandidateScoringService/OnlineRanking hoặc tuyên bố chất lượng/A-B mới từ lượt docs.

# 09 — Đặc tả Engine Gợi ý Hai tầng (Hybrid Scoring v2)

> **Trạng thái:** Accepted toàn bộ cho Phase 10A.1; các quyết định vận hành tại §16 đã được phê duyệt.
> **Ngày khóa gốc:** 12/10/2026; đồng bộ implementation 17/10/2026 (62a0c5a).
> **Phạm vi:** đặc tả chuẩn đã triển khai Phase 10B–10F và cải tiến A–D. Benchmark/ablation ở §12 là giao thức đánh giá, không đồng nghĩa đã có harness hoặc kết quả thực nghiệm. Bằng chứng runtime nằm trong progress theo ngày.
> **Source of truth:** mọi công thức, TTL, cache shape, event contract, read port và benchmark của Recommendation phải trỏ về tài liệu này. Tài liệu khác không được sao chép lại công thức chi tiết.

## 1. Mục tiêu và ranh giới

**Bổ sung 11E ngày21/10/2026:** telemetry và `/admin/recommendations` đã triển khai tách khỏi engine scoring. Candidate cache thêm poolOrigin cho provenance; response metadata ký user/response/render/product/source/position/placement. Không đổi điểm, TTL, five-factor hoặc PDP interleaving. Snapshot schema_version dùng cho coverage, profile legacy vẫn được engine đọc như trước. [Contract telemetry/viewport/metrics](../requirements/05-recommendation-telemetry.md), [báo cáo kiểm chứng](../progress/2026-10-21-phase-11e-recommendation-telemetry.md). Không dùng CTR mới để sửa weights/ranking hoặc chứng minh causal uplift.

Engine phản ứng với cả sở thích dài hạn và ý định trong phiên mà vẫn giải thích, kiểm thử và triển khai được trong Spring Boot modular monolith hiện tại.

Ràng buộc:

- Chỉ dùng Java Spring, PostgreSQL, Redis và RabbitMQ hiện có; không có Python service, ML library, vector database hoặc model training.
- Giữ đúng weighted sum năm yếu tố; không thêm novelty/style/màu thành yếu tố thứ sáu.
- Không thay đổi state machine, mutation API hoặc transaction contract của Cart, Inventory và Order.
- Recommendation không truy cập repository thuộc module khác; mọi cross-module read đi qua read port.
- PostgreSQL là source of truth. Redis chứa dữ liệu dẫn xuất hoặc ngữ cảnh ngắn hạn có thể mất và tạo lại.

Ngoài phạm vi lõi: cosine similarity, co-occurrence, collaborative filtering, propensity correction, online A/B test và novelty multiplier.

## 2. Thuật ngữ và đồng hồ chuẩn

| Ký hiệu | Ý nghĩa |
|---|---|
| `t` | thời điểm prediction/held-out event |
| `b` | batch boundary gần nhất thỏa `b <= t` |
| `ageDays`, `ageMin` | tuổi event tính từ cùng một evaluation time, không gọi clock riêng cho từng item |
| `PurchasedProducts(u)` | product đã có PURCHASE event hợp lệ của User `u` |
| `CandidateRecord` | bản ghi ứng viên đã có `baseScore`, dùng chung cho personalized và trending cache |

Toàn bộ tính toán và benchmark dùng UTC. Giao diện mới chuyển múi giờ khi hiển thị.

Implementation read cutoff hiện dùng created_at <= evaluationTime (UserBehaviorReader và scoring); giao thức replay §12 yêu cầu created_at < b và session < t để chống leakage. Harness replay phải lọc strict cutoff riêng, không truyền nguyên tập <= b rồi tự nhận TV-10 đã đạt. Lượt đồng bộ tài liệu không đổi code hay giao thức đã khóa.

## 3. Kiến trúc hai tầng

```text
TẦNG 1 — PRECOMPUTE (scheduler opt-in 6h / Admin / PURCHASE / REVIEW / khởi tạo đầu / freshness mặc định bật)
user_events
  -> PreferenceComputationService
  -> user_preference_snapshots
  -> CandidateScoringService
  -> rec:{userId}, top 150 CandidateRecord, TTL 7 giờ

TẦNG 2 — ONLINE (mỗi request)
candidate cache hoặc rec:trending
  -> hard filter ACTIVE / stock / purchased
  -> session boost từ sess:{sessionId}:recent
  -> Home: greedy diversity; PDP hợp lệ: bổ sung context + trộn 1:2, diversity xuyên nguồn
  -> top K (12..20)
```

Phân trách nhiệm:

- `PreferenceComputationService`: full recompute snapshot, deterministic và idempotent với cùng input/evaluation time.
- `CandidateScoringService`: sinh/chấm candidate và ghi đè candidate cache.
- `RecommendationPrecomputeCoordinator`: điều phối scheduler, Admin recompute, PURCHASE/REVIEW, khởi tạo lần đầu từ serving, freshness và single-flight. Freshness mặc định bật từ 08/11/2026; scheduler mặc định tắt. Mỗi batch dùng chung evaluationTime và BatchScoringContext riêng; job đơn lẻ/Admin tái sử dụng context RAM tối đa5 phút, gộp lần xây đang chạy. Worker theo sau đăng ký continuation rồi trả luồng thay vì chờ builder; Admin đồng bộ có thể chờ context.
- Serving path không tính lại snapshot hoặc chấm toàn catalog.

Admin recompute chạy đồng bộ một User. Scheduler và PURCHASE chạy bất đồng bộ; nếu User đang có computation lock thì bỏ qua, vì event bền vững vẫn còn trong PostgreSQL cho lần kế tiếp.

Scheduler hiện chọn User ACTIVE có ít nhất một user_event với created_at <= evaluationTime qua UserBehaviorReader.findUsersWithBehavior; không quét mọi tài khoản hay tạo snapshot cho Guest. Cờ mặc định tắt; cron 6 giờ và trending refresh delay 10 phút cấu hình được.

## 4. Snapshot và trọng số dài hạn

Trọng số:

| Event | Weight |
|---|---:|
| `VIEW_PRODUCT` | 1 |
| `ADD_TO_CART` | 3 |
| `ADD_TO_WISHLIST` | 4 |
| `REVIEW` | 5 |
| `PURCHASE` | 6 |

Decay dài hạn:

```text
longTermDecay(e) = exp(-0.01 * ageDays(e))
weightedEvent(e) = eventWeight(e) * longTermDecay(e)
```

Với PURCHASE, contribution theo quantity là:

```text
purchaseContribution = 6 * min(quantity, 3) * longTermDecay(e)
```

Category/brand snapshot là tổng contribution theo category/brand. Mọi phép tính trong một batch dùng cùng evaluation time.

Price observations chỉ lấy một giá snapshot dương từ mỗi event thuộc `ADD_TO_CART`, `ADD_TO_WISHLIST` hoặc `PURCHASE`. Không lấy `VIEW_PRODUCT`, vì view chịu ảnh hưởng exposure và tò mò nhiều hơn willingness-to-pay. Không lấy `REVIEW`, vì PURCHASE đã đại diện giá giao dịch và giá Catalog lúc review có thể đã trôi. REVIEW vẫn giữ interaction weight `5`. PURCHASE quantity chỉ ảnh hưởng interaction contribution, không nhân bản price observation theo số lượng.

Price center là trung bình cộng. P25/P75 dùng nội suy tuyến tính tương đương `percentile_cont`: sắp giá tăng dần, với percentile `p` tính vị trí zero-based `x=p*(n-1)`; nếu `x` không nguyên thì nội suy giữa hai phần tử kề nhau. Dưới 3 observation thì price multiplier trung tính theo §5.5.

## 5. Công thức base score

```text
score = 0.30 * categoryMatch
      + 0.20 * brandMatch
      + 0.20 * interaction
      + 0.15 * popularity
      + 0.15 * rating

baseScore = score * priceMatchMultiplier * recentContextBoost
```

Năm signal được clamp về `[0,1]`. Mẫu số bằng `0` cho kết quả signal bằng `0`. `recentContextBoost` là cấu hình, mặc định `1.0`; giá trị `1.3` chỉ dùng cho baseline v1/ablation.

### 5.1 Category và brand

```text
categoryMatch(u,p) = categoryScore(u, category(p)) / maxCategoryScore(u)
brandMatch(u,p)    = brandScore(u, brand(p)) / maxBrandScore(u)
```

Nếu max bằng `0`, signal bằng `0`.

### 5.2 Interaction

```text
I(u,p) = SUM(weightedEvent(e))
         với event của u trên p

EligibleInteractionProducts(u) =
    products có event của u MINUS PurchasedProducts(u)

ImaxEligible(u) = max I(u,q)
                  với q thuộc EligibleInteractionProducts(u)

interaction(u,p) = 0                                      nếu p đã mua
                   0                                      nếu ImaxEligible = 0
                   clamp(I(u,p)/ImaxEligible, 0, 1)       trường hợp khác
```

Mẫu số không phụ thuộc candidate pool. Dạng `I/(I+kInteraction)` chỉ là ablation, không phải core v2.

### 5.3 Popularity

```text
P(p) = SUM(global popularityEvent(e) cho product p)
Pmax = max P(q) trên catalog

popularity(p) = 0                                  nếu Pmax = 0
                ln(1 + P(p)) / ln(1 + Pmax)       trường hợp khác
```

Không cộng `products.total_sold` vào popularity personalized. Khi toàn hệ thống chưa có behavior event, riêng builder của `rec:trending` được bootstrap thứ tự bằng `total_sold`; đó là fallback vận hành, không phải term trong hybrid score. Mở rộng A2 ngày 16/10/2026: khi đã có behavior nhưng trending cache/projection thiếu, serving cũng dùng Catalog bootstrap giới hạn cho request hiện tại và enqueue rebuild; không ghi bootstrap đè `rec:trending` ở nhánh này. API giữ source `trending`, log nội bộ `catalog-fallback`, mọi hard filter vẫn áp dụng.

Với `VIEW_PRODUCT`, mỗi cặp `(canonicalIdentity, productId)` chỉ đóng góp tối đa một event trong mỗi ngày UTC; chọn event mới nhất trong ngày, tie-break bằng `id DESC`. `canonicalIdentity = user_id` nếu có, ngược lại là `session_id`. Dedup 5 phút khi ingestion vẫn giữ để giảm ghi thừa; daily cap là bước aggregation riêng nhằm giảm spam/exposure bias. Các event type khác giữ contribution theo rule của chúng.

### 5.4 Rating — Weighted Rating

```text
C = SUM(reviewCount * avgRating) / SUM(reviewCount)
    chỉ trên product có reviewCount > 0

C = 0 nếu toàn catalog không có review

WR(p) = v/(v+m) * R + m/(v+m) * C
rating(p) = clamp(WR(p)/5, 0, 1)
```

- `v = reviewCount`, `R = avgRating`, `m = 5` cố định trong core v2.
- Nếu `v=0`, `WR=C`.
- Catalog có thể chứa aggregate crawl/seed ngoài review nội bộ. Admin moderation recompute aggregate từ APPROVED reviews; không mặc định mọi môi trường có cùng phân bố seed. Đây là giới hạn dữ liệu, không phải bằng chứng rating khách thật.

### 5.5 Price multiplier

```text
priceMatchMultiplier = 1.0                         nếu có < 3 price observations
priceMatchMultiplier = 1.0                         nếu priceCenter <= 0
priceMatchMultiplier = 1.2                         nếu price thuộc [P25,P75]
deviation = abs(price-priceCenter)/priceCenter
priceMatchMultiplier = 1.0                         nếu ngoài [P25,P75] và deviation <= 0.50
priceMatchMultiplier = 0.8                         nếu deviation > 0.50
```

Giá không hợp lệ phải bị loại ở Catalog validation; scoring không dùng original price.

Guard implementation: price NULL/không dương cũng trả multiplier trung tính 1.0, không phát sinh exception hoặc điểm thưởng. Đây là defensive behavior, không thay trọng số.

### 5.6 Recent context

Core v2 đặt `recentContextBoost=1.0`. Cấu hình hiện tại là scalar nhân base của mọi candidate; chỉ đổi scalar thành 1.3 **không** tái lập điều kiện theo category của v1. Giao thức baseline v1 (cần harness riêng, không được tự nhận đã có):

```text
baseline v1: 1.3 nếu category thuộc tối đa 5 `VIEW_PRODUCT` gần nhất trong [b-1h,b)
             1.0 nếu không
```

Không bật đồng thời boost cũ trong production v2 vì candidate cache sống 7 giờ và session layer đã sở hữu short-term intent.

## 6. Candidate cache và single-flight

```text
CandidateRecord {
  productId: UUID
  baseScore: decimal
  ratingScore: decimal (Bayesian signal; tie-break only)
  categoryId: UUID
  brandId: UUID
  price: decimal
  computedAt: instant (UTC)
  schemaVersion: integer
}
```

Phase 10F: cache schemaVersion=2 có ratingScore, không cộng thêm vào baseScore. Record v1 bị coi là cache miss để không dùng rating mặc định giả. Candidate batch/trending sort `baseScore DESC, ratingScore DESC, productId ASC`.

| Key | Shape | Giới hạn | TTL |
|---|---|---:|---:|
| `rec:{userId}` | candidate records | 150 | 7 giờ |
| `rec:trending` | cùng shape; `baseScore` là global trending score, không chạy hybrid cá nhân | 150 | 15 phút |
| `rec:compute:{userId}` | owner token | 1 | 60 giây |

Cache miss có snapshot, hoặc user đã có lịch sử nhưng chưa có snapshot (DEC-10F-02):

1. thử `SET rec:compute:{userId} ownerToken NX EX 60`;
2. chỉ owner kích hoạt async precompute;
3. mọi request trả `rec:trending` trong lần gọi hiện tại;
4. owner ghi đè candidate cache rồi compare-and-delete lock;
5. không `DEL` lock mù; worker lỗi để TTL tự giải phóng.

Admin recompute đang gặp lock trả `409 RECOMPUTE_IN_PROGRESS`. Redis lỗi không rollback snapshot PostgreSQL.

Khi chưa có snapshot, serving chỉ đọc tối đa một event qua `UserBehaviorReader.findRecentByUser(userId,1)`
để xác định có lịch sử. Có lịch sử thì enqueue qua coordinator; không compute trong request và không chờ worker.
Guest hoặc user không có event chỉ dùng trending, không tự tạo snapshot. Cache hit tự nó không kích hoạt recompute. Freshness mặc định bật: public VIEW/CART/WISHLIST insert mới gọi tracker để coalesce theo threshold/cooldown tại §16, không recompute đồng bộ mỗi click. Env `RECOMMENDATION_FRESHNESS_ENABLED=false` tắt trigger này; online rerank và trigger hệ thống vẫn hoạt động.

## 7. Session context và online score

`sess:{sessionId}:recent` có TTL 2 giờ và tối đa 20 cặp `(productId,eventType)` duy nhất. Event mới cùng pair thay timestamp/metadata của event cũ, refresh TTL và không chiếm slot mới. `VIEW_PRODUCT` và `ADD_TO_CART` của cùng product là hai pair khác nhau. Replace/insert/trim phải nguyên tử bằng Lua script đã Accepted tại §16.

Trọng số phiên:

| Event | Weight |
|---|---:|
| `VIEW_PRODUCT` | 1 |
| `ADD_TO_WISHLIST` | 2 |
| `ADD_TO_CART` | 3 |

PURCHASE và REVIEW không vào session cache.

PDP context (Step B, 16/10/2026): API nhận optional `contextProductId` độc lập với `excludeProductId`. Backend resolve category/brand/price qua Catalog và bổ sung một VIEW chỉ trong bộ nhớ tại evaluationTime nếu chưa có pair VIEW cùng product. Nếu đã có pair thì giữ event/timestamp gốc, không double-count và không refresh thời gian từ GET. Context thiếu/lỗi lookup thì tiếp tục với session gốc. Không persist VIEW ngữ cảnh vào DB/Redis. Các công thức dưới đây giữ nguyên; VIEW public vẫn ghi độc lập best-effort, không block PDP. Context không bảo đảm mỗi lần đổi PDP thay toàn bộ top K.

#### PDP candidate augmentation — bổ sung ngày 16/10/2026

- Chỉ khi resolve được context, gọi `EventCatalogReader.findContextCandidates(categoryId, brandId, 40)` một lần. Catalog query lọc product/category/brand active, cùng category **hoặc** brand, ưu tiên cùng category rồi `total_sold DESC, avg_rating DESC, id ASC`; LIMIT được bind và clamp tối đa 40. Dùng các predicate tương thích index V9, không ép query planner chọn index khi bảng nhỏ.
- Merge theo productId, giữ nguyên **toàn bộ CandidateRecord cũ** khi trùng. Cache vẫn tối đa 150; pool **trong request PDP** tối đa 190, không ghi đè cache và không tạo key theo PDP. Home không có context thì giữ đường cũ.
- Với ứng viên mới, chọn một trong các phương án được task PDP augmentation cho phép: `baseScore = normalized(total_sold, maxSoldContext)` trong [0,1], giống dạng bootstrap sold; không gán điểm sàn/trung bình hoặc thêm term vào hybrid. Đây là điểm retrieval fallback, **không phải điểm hybrid cá nhân hóa**. `ratingScore` của phần bổ sung dùng Bayesian m=5 với review-weighted mean của tập context đã query; chỉ dùng tie-break theo OnlineRanking hiện hành, không cộng vào base. Prior cục bộ này không thay global prior của batch hoặc trending; là giới hạn so sánh rating giữa hai nguồn cần lưu ý.
- Query rỗng/lỗi giữ pool gốc; resolve context được dùng chung với virtual VIEW. Sau merge, active, inventory, purchased và exclusion vẫn được bulk-filter như trước, rồi dùng OnlineRanking nguyên trạng. Không thêm truy vấn repository chéo module hoặc truy vấn từng supplement.
- Giới hạn của augmentation đơn thuần (lượt 16/10): base thấp có thể khiến không có supplement vào top K. Chính sách selection dưới đây được người dùng duyệt ngày 17/10 để giải quyết riêng PDP, không nâng base hoặc sửa scoring.

#### PDP interleaved blending — Accepted 17/10/2026

- Chỉ áp dụng khi `contextProductId` resolve được snapshot. Home hoặc context không tồn tại/lookup lỗi giữ nguyên `OnlineRanking.diversify(eligible, k)`.
- Sau hard filter và scoring chung, tách `contextRemaining` (cùng category **hoặc** brand với context) và `personalizedRemaining` (productId thuộc pool cá nhân hóa/trending gốc). Một món được phép thuộc cả hai tập trước selection.
- Tại vị trí zero-based `step % 3 == 0`, ưu tiên nguồn context; hai vị trí sau ưu tiên nguồn gốc. Với K=12 là các vị trí context 1,4,7,10; K=16/20 tiếp tục cùng nhịp.
- Mỗi lần chọn gọi `OnlineRanking.chooseNext(targetList, selected)` với toàn bộ prefix đã chọn, không reset diversity giữa nguồn. Sau đó xóa theo productId khỏi **cả hai** danh sách. Nguồn ưu tiên rỗng thì chọn nguồn còn lại; chỉ kết thúc sớm khi cả hai cạn, không để thiếu K khi union đủ món hợp lệ.
- Bốn vị trí là dành chỗ có điều kiện, không phải điểm thưởng hay hạn mức tối đa. Nếu món liên quan được chọn ở vị trí nguồn gốc thì tổng liên quan có thể >4. Khi đã chọn hết ứng viên liên quan, các vị trí context sau được bù từ nguồn gốc. Giữ số học base/final, tie-break và penalty 0.75 nguyên trạng; thứ tự trả về do policy+diversity, không phải sort finalScore toàn cục.
- Diversity vẫn là **penalty mềm**, không phải luật cấm ba category liên tiếp. Nếu một nguồn không còn lựa chọn khác, vẫn trả món hợp lệ và đủ K; không bổ sung hard constraint ngoài task.
- Không thêm key/cache/migration/query theo từng item. Supplemental bootstrap và source response giữ như phần augmentation; không diễn giải source personalized là mọi item có five-factor personalized base. Home không đổi thuật toán, PDP đổi **selection policy**, không đổi công thức điểm.

```text
PriceSim(a,b) = max(0, 1 - abs(ln(priceA/priceB))/ln(3))

sim(p,v) = 0.5 * [same category]
         + 0.3 * [same brand]
         + 0.2 * PriceSim(p,v)

S(p) = SUM(w(e) * 2^(-ageMin(e)/30) * sim(p,eventProduct))
sessionSim(p) = S(p)/(S(p)+1)
finalScore(p) = baseScore(p) * (1 + 0.5 * sessionSim(p))
```

Nếu price không dương, `PriceSim=0`. Nếu không có session/event hợp lệ, `S=0`, `sessionSim=0`, `finalScore=baseScore`.

## 8. Online eligibility và diversity

Serving hard-filter loại:

- product không `ACTIVE`;
- product không có ít nhất một active variant với `quantity-reserved_quantity > 0`;
- product thuộc `PurchasedProducts(u)`;
- product hiện tại trên PDP khi endpoint truyền exclusion.

Inventory check là một bulk read qua `InventoryAvailabilityReader`, không gọi theo từng candidate.

Diversity chọn greedy từng vị trí. Với mỗi candidate còn lại:

```text
adjusted = finalScore
if category trùng CẢ hai item vừa chọn: adjusted *= 0.75
if brand trùng item liền trước:       adjusted *= 0.75
```

Nếu vi phạm cả hai, multiplier là `0.75*0.75=0.5625`. Không sort toàn bộ lại một lần rồi kết thúc; mỗi vị trí đánh giá lại trên danh sách còn lại. Tie-break Phase 10F đã Accepted: `adjusted DESC`, `finalScore DESC`, `baseScore DESC`, `ratingScore DESC`, `productId ASC` theo biểu diễn UUID chuẩn. Rating không override session boost/diversity và không phải signal thứ sáu.

Novelty mặc định tắt. Khi được phê duyệt bật, tối đa khoảng 10% pool dành cho product tuổi dưới 7 ngày; product vẫn dùng năm signal và không có novelty multiplier.

## 9. Event ingestion và merge phiên

### 9.1 Event API

```text
POST /api/v1/events
Authorization: Bearer <JWT>        optional
X-Session-Id: <UUID>               optional
Content-Type: application/json
```

Request:

```json
{
  "eventType": "VIEW_PRODUCT | ADD_TO_CART | ADD_TO_WISHLIST",
  "productId": "uuid",
  "metadata": {
    "source": "homepage | product-detail | catalog | search | recommendation",
    "variantId": "optional uuid"
  }
}
```

`user_events.metadata` là JSONB có whitelist theo nguồn; client không được gửi arbitrary identity hoặc score:

| Nguồn | Keys được lưu | Chủ sở hữu giá trị |
|---|---|---|
| Public `VIEW_PRODUCT`/`ADD_TO_CART`/`ADD_TO_WISHLIST` API | client: `source`, `variantId`; backend enrich: `brandId`, `price` | client keys được validate; snapshot keys do Catalog boundary cung cấp; tối đa 1 KiB sau serialize |
| PURCHASE consumer | `orderId`, `quantity`, `paymentMethod`, `idempotencyKey`, `backfilled`, `brandId`, `price` | backend/RabbitMQ consumer; ưu tiên order snapshot price |
| REVIEW consumer | `reviewId`, `rating`, `idempotencyKey`, `brandId` | backend/RabbitMQ consumer + Catalog snapshot; không tạo price observation |
| Synthetic seed | `synthetic=true`, `seedRunId`, `idempotencyKey=SEED:{seedRunId}:{n}` cùng metadata hợp lệ của event | seed application; `n` ổn định và duy nhất trong một seed run |

`user_id`, `session_id`, `product_id`, `category_id`, `event_type` và `created_at` là cột riêng do backend xác định; không sao chép identity từ metadata. `category_id` được resolve từ Catalog tại thời điểm ghi để giữ event snapshot ổn định.

Identity rule:

- JWT hợp lệ xác định `user_id` từ token, không nhận `userId` từ client.
- Guest bắt buộc có session header hợp lệ.
- Khi có cả JWT và session header, ghi `user_id` và giữ `session_id` để cập nhật đúng session cache; không tin identity trong metadata.

Response khi insert mới — `201`:

```json
{
  "success": true,
  "data": {
    "eventId": "uuid",
    "status": "RECORDED",
    "sessionContextUpdated": true
  }
}
```

`VIEW_PRODUCT` trùng cùng identity + product trong 5 phút không insert row mới; trả `200`, `status=DEDUPLICATED`. Redis update là best-effort sau DB commit; lỗi Redis không rollback và trả `sessionContextUpdated=false`.

Event API dùng cùng pattern counter + TTL Redis đang áp dụng cho Auth, nhưng mọi request phải qua đồng thời hai bucket cấu hình được trong cửa sổ một phút:

- identity bucket: `ratelimit:event:identity:{identityFingerprint}`, mặc định `60/phút`; identity là User ID khi authenticated, ngược lại là session UUID;
- IP bucket: `ratelimit:event:ip:{ipFingerprint}`, mặc định `300/phút`, để giảm việc bot xoay session UUID.

Chỉ chấp nhận request khi cả hai bucket còn hạn mức; vượt một trong hai trả `429 RATE_LIMITED`. Redis lỗi thì fail-open như Auth rate limiter để không biến cache thành dependency bền vững. IP trực tiếp lấy từ kết nối. Chỉ đọc `X-Forwarded-For` khi request đến từ reverse proxy nằm trong allow-list cấu hình; không tin header này từ client trực tiếp. Key chỉ lưu fingerprint, không lưu IP thô.

Mã lỗi:

| HTTP | Code | Khi nào |
|---:|---|---|
| 400 | `INVALID_EVENT_TYPE` | loại event không thuộc public event API |
| 400 | `INVALID_SESSION_ID` | header có nhưng không phải UUID hợp lệ |
| 400 | `EVENT_IDENTITY_REQUIRED` | không JWT và không session header |
| 400 | `INVALID_EVENT_METADATA` | metadata sai enum/UUID/kích thước |
| 401 | `UNAUTHORIZED` | JWT có nhưng không hợp lệ/hết hạn |
| 404 | `EVENT_PRODUCT_NOT_FOUND` | product không tồn tại |
| 429 | `RATE_LIMITED` | vượt ngưỡng Event API trong cửa sổ cấu hình |

PURCHASE/REVIEW không được client gửi qua endpoint này.

### 9.2 Session merge khi login — Accepted

Password login đã verify và Google login nhận optional `X-Session-Id`. Sau xác thực thành công nhưng trước khi trả token, Auth gọi port merge do User implement:

```text
GuestEventMergePort.merge(UUID userId, UUID sessionId) -> MergeResult
```

Registration/email verification không merge. Merge idempotent: chỉ update event có cùng session và `user_id IS NULL`.

Merge là best effort đối với availability của login: lỗi merge không làm login thất bại và không thu hồi token. Auth bắt lỗi, log có cấu trúc và tăng metric; cùng session có thể retry an toàn ở lần gọi đủ điều kiện tiếp theo. Frontend sinh UUID session khi chưa có và gửi `X-Session-Id` cho Event API, Recommendation API, password login và Google login. Khi logout, frontend xóa session UUID cũ và sinh UUID mới trước hành vi Guest tiếp theo. `X-Session-Id` phải nằm trong CORS `allowedHeaders`; thiếu header vẫn hợp lệ cho login/Customer recommendation, sai UUID trả `400 INVALID_SESSION_ID` ở endpoint sử dụng session.

Trade-off đã chấp nhận: nếu merge lỗi và User logout trước lần retry, session cũ có thể còn event chưa gắn User; login vẫn được ưu tiên availability và event bền vững không bị xóa.

### 9.3 RabbitMQ PURCHASE/REVIEW

- ZaloPay PURCHASE từ `payment.completed`.
- COD PURCHASE từ lần đầu `order.status.changed` có `newStatus=DELIVERED`.
- `order.created` không tạo PURCHASE.
- Consumer resolve item qua `OrderPurchaseReader`, ghi một logical PURCHASE cho mỗi product.
- `user_events.created_at` của PURCHASE bằng `effectiveAt` do Order trả: ZaloPay dùng `paidAt`, COD dùng thời điểm lần đầu `DELIVERED`; không dùng thời điểm consumer xử lý message.
- Idempotency key: `PURCHASE:{orderId}:{productId}`; redelivery trả kết quả no-op và không recompute/cache-write lần hai.
- REVIEW nhận từ `review.created`, dùng key `REVIEW:{reviewId}`; redelivery là no-op. Event thể hiện hành vi viết review, không phụ thuộc kết quả kiểm duyệt nội dung.

Idempotency key được lưu tại `metadata.idempotencyKey`. Phase implementation phải thêm unique partial expression index cho mọi row có key này, bao gồm PURCHASE/REVIEW/backfill/synthetic seed; chỉ kiểm tra tồn tại ở application layer không đủ chống hai writer đồng thời. Unique-conflict được map thành no-op thành công. Đã triển khai bằng V17; consumer insert ON CONFLICT DO NOTHING để partial redelivery không phá transaction. Không sửa migration đã apply.

### 9.4 Event type canonical và đối chiếu schema

| Canonical value | V7 CHECK constraint | Java enum hiện tại | Ghi chú |
|---|---|---|---|
| `VIEW_PRODUCT` | Có | Có: UserEventType | Spec cũ từng viết tắt `VIEW`; đã chuẩn hóa |
| `ADD_TO_CART` | Có | Có: UserEventType | Spec cũ từng viết tắt `CART`; đã chuẩn hóa |
| `ADD_TO_WISHLIST` | Có | Có: UserEventType | Spec cũ từng viết tắt `WISHLIST`; đã chuẩn hóa |
| `PURCHASE` | Có | Có: UserEventType | Chỉ backend consumer/seed ghi |
| `REVIEW` | Có | Có: UserEventType | Chỉ backend consumer/seed ghi |

V7 là contract dữ liệu hiện hành và không được sửa. Java enum UserEventType hiện dùng đúng năm literal trên; RabbitMQ routing key như `payment.completed`, `order.status.changed`, `review.created` là message name, không phải `user_events.event_type`.

Recommendation chỉ bind `payment.completed`, `order.status.changed` và `review.created`; binding `order.created` từng tồn tại ở broker cũ phải được gỡ vì event này không mang ngữ nghĩa PURCHASE. `RecommendationBindingMigration` là runner chuyển tiếp idempotent: nếu recommendation queue chưa tồn tại thì no-op không cảnh báo; nếu tồn tại thì gỡ đúng binding cũ, còn consumer vẫn bỏ qua message lạ để an toàn khi rolling upgrade. Giữ runner trong bản phát hành đầu tiên có Phase 10B và gỡ ở bản phát hành kế tiếp sau khi đã xác nhận mọi môi trường được triển khai ít nhất một lần và RabbitMQ không còn binding `order.created` trên recommendation queue.

## 10. Read-port contracts

Các chữ ký dưới đây tóm tắt read-port hiện đã có trong shared/read; record PurchaseOrderSnapshot/PurchasedItem và MergeResult là nested record của interface tương ứng trong Java source.

```java
// Shared read contract; Inventory Module implements.
public interface InventoryAvailabilityReader {
    Set<UUID> findAvailableProductIds(Collection<UUID> productIds);
}
```

Kết quả chỉ chứa product có ít nhất một variant active với inventory available `>0`. Trạng thái product `ACTIVE` do Catalog read boundary cung cấp, không đẩy ownership đó sang Inventory. Implementation thực hiện một bulk query; Recommendation không import Inventory repository/entity.

```java
// Shared read contract; Order Module implements.
public interface OrderPurchaseReader {
    Optional<PurchaseOrderSnapshot> findPurchaseByOrderId(UUID orderId);
}

public record PurchaseOrderSnapshot(
    UUID orderId,
    UUID userId,
    String paymentMethod,
    Instant effectiveAt,
    List<PurchasedItem> items
) {}

public record PurchasedItem(
    UUID productId,
    int quantity,
    BigDecimal unitPrice
) {}
```

Port này chỉ resolve payload PURCHASE theo `orderId`. `paymentMethod` chỉ nhận `ZALOPAY|COD`; `effectiveAt` là `paidAt` của ZaloPay hoặc first-DELIVERED timestamp của COD. Order trả `productId`, quantity và `unitPrice` snapshot từ order item. Item thiếu product ID bị bỏ qua có warning/metric, không suy đoán bằng product name. Purchased hard filter vẫn đọc PURCHASE event qua `UserBehaviorReader`, không đọc lại Order history trong request.

```java
// Shared write/read contract; User Module implements, Auth calls.
public interface GuestEventMergePort {
    MergeResult merge(UUID userId, UUID sessionId);
}

public record MergeResult(int mergedEventCount) {}
```

## 11. Module graph và dependency rule

```text
Recommendation -> Catalog
Recommendation -> User       (UserBehaviorReader)
Recommendation -> Shared ports -> Inventory implementation (InventoryAvailabilityReader)
Recommendation -> Shared ports -> Order implementation     (OrderPurchaseReader)

Order -> RabbitMQ -> RecommendationConsumer   [async event, không import Recommendation]
Review -> RabbitMQ -> RecommendationConsumer  [async event, không import Recommendation]
```

Shared chứa cả contract và cross-cutting infrastructure/config, không sở hữu domain aggregate. Order/Inventory implement port, Recommendation không import repository/entity của chúng. Đồ thị trên mô tả runtime read; graph import đầy đủ ở 03-modular-monolith.md ghi nhận Auth ↔ User còn vòng import. Không suy từ port Recommendation rằng toàn hệ thống đã là DAG.

## 12. Benchmark và siêu tham số

Đây là giao thức nghiên cứu/đánh giá, **không phải báo cáo kết quả đã chạy**. Final tree không chứa bộ persona/demo/replay đã bị loại khỏi phạm vi; không tạo lại chúng trong đợt đồng bộ docs. Test vectors và regression không thay thế đánh giá relevance trên khách thật.

Chronological replay:

- Với prediction tại `t`, lấy batch boundary gần nhất `b<=t`.
- Batch chỉ đọc event `created_at < b`.
- Session chỉ đọc event của session có timestamp `<t`.
- Target tại `t` và future event không xuất hiện trong snapshot, candidate hoặc session context.
- Baseline v1 dùng tối đa 5 `VIEW_PRODUCT` trong `[b-1h,b)` để bật `recentContextBoost=1.3`.
- v2 dùng boost `1.0` tại batch và session reranking tại `t`.
- Iterative revealing: `e1 -> predict e2`, `e1,e2 -> predict e3`, ...
- Cố định UTC, lịch batch, random seed và train/validation/test cutoff. Event trùng timestamp được replay theo `(created_at ASC, id ASC)`; product tie theo rule §8.

Đánh giá trên toàn catalog. Báo Precision@K, Recall@K, NDCG@K, HR@K; session thêm MRR@K; diversity thêm intra-list diversity và category/brand coverage. Baseline: popularity-only, content-only, hybrid v1 và v2. Ablation: rating WR, popularity decay, session boost, diversity, recent boost cũ, novelty và interaction saturation.

Mỗi lần chỉ thay một siêu tham số trên validation; test chỉ chạy/báo cáo sau khi khóa cấu hình. Benchmark real chỉ đọc row có `metadata.synthetic != true`; benchmark synthetic chỉ đọc đúng một `seedRunId`, tuyệt đối không trộn hai tập. Synthetic data chứng minh tính đúng và khả năng phân biệt persona, không chứng minh hiệu quả người dùng thật.

## 13. Test vectors chuẩn

### TV-01 — Mẫu số bằng 0

| Input | Expected |
|---|---|
| max category/brand score = 0 | match = 0 |
| `ImaxEligible=0` | interaction = 0 |
| `Pmax=0` | popularity = 0 |
| catalog không review | `C=0`, product `v=0` có rating = 0 |
| `S=0` | session multiplier = 1.0 |

### TV-02 — Interaction loại purchased product

Tại cùng evaluation time, bỏ qua decay để dễ kiểm tra:

| Product | Events | I | Purchased? | Expected interaction |
|---|---|---:|---|---:|
| A | PURCHASE | 6 | yes | 0 |
| B | `VIEW_PRODUCT` | 1 | no | `1/3 = 0.333333` |
| C | ADD_TO_CART | 3 | no | `3/3 = 1` |

`ImaxEligible=3`, không phải 6.

### TV-03 — Weighted Rating với C có trọng số

Catalog rated: P1 `v=10,R=4.5`; P2 `v=5,R=3.0`.

```text
C=(10*4.5+5*3.0)/(10+5)=4.0
m=5
WR(P1)=10/15*4.5+5/15*4.0=4.333333
rating(P1)=0.866667
WR(product v=0)=C=4.0; rating=0.8
```

### TV-04 — Price multiplier biên

Fixture đã có ít nhất 3 price observations và cho `P25=80`, `P75=120`, `center=100`.

Collector check: `VIEW_PRODUCT(price=60)`, `ADD_TO_CART(80)`, `ADD_TO_WISHLIST(120)`, `PURCHASE(100, quantity=3)`, `REVIEW(90)` tạo đúng observations `[80,120,100]`; VIEW và REVIEW bị loại, PURCHASE chỉ thêm một observation.

Percentile compatibility vectors:

| Sorted observations | Expected P25 | Expected P75 |
|---|---:|---:|
| `[100,200,300,400]` | 175 | 325 |
| `[100,200,300,400,500]` | 200 | 400 |

Java calculator và PostgreSQL `percentile_cont` phải cho cùng kết quả với hai vector này.

| Price | Expected |
|---:|---:|
| 80 | 1.2 |
| 120 | 1.2 |
| 150 | 1.0 (đúng biên 50%) |
| 151 | 0.8 |
| bất kỳ, observations=2 | 1.0 |
| bất kỳ, center=0 | 1.0 |

### TV-05 — Session saturation

| S | sessionSim | Final multiplier (`alpha=0.5`) |
|---:|---:|---:|
| 0 | 0 | 1.0 |
| 1 | 0.5 | 1.25 |
| 3 | 0.75 | 1.375 |

### TV-06 — Diversity penalty và tie-break

Candidate X có `final=0.8`, category trùng cả hai item trước và brand trùng item trước:

```text
adjusted(X)=0.8*0.75*0.75=0.45
```

Tie-break:

| A | B | Winner |
|---|---|---|
| A `final=0.9`, không vi phạm → `adjusted=0.9` | B `final=1.2`, vi phạm brand → `adjusted=1.2*0.75=0.9` | B vì `adjusted` bằng nhau nhưng `finalScore` lớn hơn |
| A/B cùng `adjusted=0.9`, cùng `final=1.2`, cùng base/rating, UUID chuẩn của A nhỏ hơn B | — | A vì tie-break cuối `productId ASC` (Phase 10F bổ sung base/rating trước UUID) |

### TV-07 — Single-flight

Hai request R1/R2 đồng thời miss cùng User:

| Step | R1 | R2 | Expected |
|---|---|---|---|
| `SET NX` | success token T1 | fail | chỉ R1 enqueue compute; cả hai trả trending |
| worker cũ compare-delete bằng token sai | fail | — | lock mới không bị xóa |
| worker T1 hoàn tất đúng token | delete success | — | candidate cache tồn tại, lock mất |

### TV-08 — Session dedupe và trim

1. Insert `VIEW_PRODUCT(A,10:00)`, `VIEW_PRODUCT(A,10:05)` -> một pair `VIEW_PRODUCT/A` với timestamp 10:05.
2. Insert `ADD_TO_CART(A,10:06)` -> hai pair `VIEW_PRODUCT/A` và `ADD_TO_CART/A`.
3. Insert 20 pair khác mới hơn -> từ 22 pair trim còn đúng 20 pair mới nhất; hai pair cũ nhất bị loại.
4. Event hợp lệ refresh TTL về 2 giờ.

### TV-09 — PURCHASE idempotent

Consumer nhận hai lần cùng `payment.completed(order=O1)`; port trả `userId=U1`, `paymentMethod=ZALOPAY`, `effectiveAt=12:05`, P1 quantity 2/unitPrice 100 và P2 quantity 1/unitPrice 250:

- lần đầu tạo đúng hai logical event với key `PURCHASE:O1:P1`, `PURCHASE:O1:P2` và trigger tối đa một user recompute;
- lần hai tạo `0` row, không tăng contribution và không trigger recompute;
- hai delivery đồng thời vẫn tạo đúng một row mỗi key nhờ unique enforcement; loser xử lý unique-conflict như no-op;
- contribution P1 dùng `6*min(2,3)=12`, P2 dùng `6` trước decay.
- cả hai PURCHASE row có `user_id=U1`, `created_at=12:05`; price observations lần lượt là 100 và 250, không phải thời điểm/giá lúc consumer chạy.

### TV-10 — Đồng hồ benchmark

Batch boundaries: 06:00, 12:00, 18:00 UTC. Prediction `t=14:25`, nên `b=12:00`.

- batch/snapshot/candidate chỉ đọc event `<12:00`;
- baseline v1 recent window là `[11:00,12:00)` và tối đa 5 `VIEW_PRODUCT`;
- v2 session đọc event session `<14:25`;
- held-out event đúng 14:25 và mọi event sau đó bị loại khỏi input;
- event đúng 12:00 không thuộc batch 12:00, chỉ có thể vào batch kế tiếp/session nếu xảy ra trước `t`.

### TV-11 — Popularity daily VIEW cap

Bỏ qua decay để dễ kiểm tra. Trong ngày `2026-10-12 UTC`, U1 xem P1 lúc 08:00 và 20:00; U2 xem P1 lúc 09:00. Ngày `2026-10-13`, U1 xem P1 lúc 07:00.

- ngày 12 chỉ VIEW 20:00 của U1 và VIEW 09:00 của U2 đóng góp: `2`, không phải `3`;
- ngày 13 VIEW của U1 đóng góp thêm `1`;
- tổng VIEW contribution của P1 là `3`; dedup 5 phút không thay đổi expected này.

### TV-12 — Synthetic seed isolation

Seed run `S1` ghi hai event với key `SEED:S1:1`, `SEED:S1:2`; chạy lại cùng `seedRunId` tạo `0` row mới. Seed run `S2` dùng key riêng và được phép ghi.

- benchmark real loại mọi row `metadata.synthetic=true`;
- benchmark synthetic S1 chỉ lấy `seedRunId=S1`, không lấy S2 hoặc real row;
- unique-conflict của lần chạy lại được xử lý như no-op.

### TV-13 — Event API dual rate limit và trusted proxy

- Identity U1 gửi request thứ 61 trong cùng cửa sổ một phút, trong khi IP mới có 61 request: request thứ 61 trả `429 RATE_LIMITED` do identity bucket.
- Cùng một IP gửi 301 request qua nhiều session UUID, mỗi session dưới 60 request: request thứ 301 trả `429 RATE_LIMITED` do IP bucket.
- Client kết nối trực tiếp tự đặt `X-Forwarded-For`: header bị bỏ qua và IP bucket vẫn dùng remote address.
- Request đến từ proxy trong allow-list: dùng client IP hợp lệ đã resolve từ forwarded chain; không dùng địa chỉ proxy làm chung bucket cho mọi client.

## 14. Known limitations

1. Purchased hard filter chỉ dựa PURCHASE đã xác nhận; COD chưa giao và ZaloPay chưa thanh toán chưa bị loại.
2. Popularity có exposure bias; v2 chỉ giảm bằng `VIEW_PRODUCT` dedup 5 phút, daily cap UTC, decay và log normalization, chưa propensity correction. Bot vẫn có thể xoay session UUID/IP để tạo nhiều canonical identity và né daily cap; lớp IP `300/phút` chỉ giảm tốc độ, không chứng minh một người thật duy nhất.
3. Rating dùng aggregate crawl/seed, không phải hoàn toàn từ review nội bộ.
4. Synthetic data chỉ chứng minh pipeline đúng và phân biệt được persona.
5. Candidate metadata có thể cũ tối đa theo TTL; online eligibility phải chặn product không còn bán/còn hàng.
6. `review.created` phát khi review còn `PENDING`; interaction REVIEW đo hành vi đóng góp, không khẳng định nội dung sau đó được duyệt.
7. Sản phẩm đang trong giỏ vẫn có thể được gợi ý vì không thêm dependency Recommendation → Cart. Hướng giảm thiểu đã đề xuất là lọc client-side theo cart state, không thêm contract backend; **chưa triển khai trong widget hiện tại**. Hook mới dedup ID và exclude PDP. Nếu làm mitigation sau này, kết quả có thể ngắn hơn K.
8. Merge session lỗi không chặn login; nếu User logout trước lần retry thì event session cũ có thể chưa được gắn User.

9. Diversity là phạt mềm, không bảo đảm cấm ba category liền nhau. PDP có slot ngữ cảnh nên kết quả không sort finalScore toàn cục.
10. Lock 60 giây chưa có lease renewal/fencing; worker lâu hơn TTL có thể chồng lấn. Freshness tracker in-process mất dirty state khi restart, chưa có coordination tracker đa instance hoặc bound/cleanup rõ ràng.
11. Public VIEW dedup 5 phút dùng read-before-write, chưa có constraint chống race như idempotency key của consumer. Impression/click writer chưa triển khai.

## 15. Definition of Done cho implementation sau 10A

- Công thức và edge case pass toàn bộ test vector §13.
- Không có N+1 trong inventory/order reads.
- Redis down không làm mất durable event hoặc rollback snapshot.
- Event API chỉ nhận request khi cả identity bucket `60/phút` và IP bucket `300/phút` còn hạn mức; test không tin `X-Forwarded-For` từ nguồn ngoài trusted-proxy allow-list.
- Consumer redelivery không tạo duplicate PURCHASE/REVIEW.
- PostgreSQL có unique enforcement cho mọi `metadata.idempotencyKey` của PURCHASE/REVIEW/backfill/synthetic seed; test gồm retry tuần tự và đồng thời.
- Scheduler/Admin/PURCHASE/khởi tạo lần đầu dùng cùng computation path và single-flight policy.
- Runtime evidence tách khỏi automated tests; source inspection không được coi là hoàn tất Phase 10.

## 16. Quyết định vận hành đã Accepted

### PDP augmentation và interleaved blending — Accepted (17/10/2026)

Task augmentation cho phép tối đa 40 context candidates, giữ record cũ và cache 150, chọn bootstrap sold thay vì gán điểm trung bình. Lượt 16/10 cho 0/12 liên quan dù đã mở rộng pool vì chênh lệch scale. Người dùng sau đó duyệt chính sách PDP **1 context : 2 nguồn gốc**, với fallback và diversity xuyên nguồn như §7. Trade-off chấp nhận: một số món có final thấp hơn được dành chỗ vì mục tiêu context, làm giảm số slot dành cho sở thích dài hạn. Không thay thang điểm, không tuyên bố cải thiện CTR/chất lượng khách thật. Fixture cũ ngày 17/10 đạt 4/12 đúng slot, không trùng, không ba category liền nhau trong fixture; báo cáo progress giữ bằng chứng và giới hạn.

### Recommendation improvement C — freshness theo nhu cầu (16/10/2026)

- Giữ batch định kỳ và trigger Admin/PURCHASE/REVIEW. Public VIEW/CART/WISHLIST insert mới sau commit gọi typed overload của DeferredRecommendationRefreshTrigger; interface `behaviorChanged(UUID)` cũ không đổi.
- UserFreshnessTracker in-process, best-effort, mặc định bật từ 08/11/2026 (trước đó tắt). View-threshold=3, cooldown=60s, new-user-cooldown=10s; cấu hình được. Hồ sơ mỏng được định nghĩa interactionCount<3; user chưa có snapshot không bị chặn lượt khởi tạo đầu, kể cả VIEW đầu tiên. C0 p95<100ms là bằng chứng DB clone lịch sử, không phải số đo mới; số mới tại báo cáo08/11.
- Cooldown tính từ mốc mới hơn giữa lần enqueue được nhận gần nhất và computedAt (kể cả Admin/batch/PURCHASE/REVIEW vừa hoàn tất). Không áp cooldown để trì hoãn chính trigger cũ. Counter chỉ giảm phần đã claim khi enqueue được nhận; lock bận giữ nguyên. Hành vi đến trong lúc compute giữ pending. Completion không tự enqueue vòng lặp; lần hành vi mới hoặc sweeper sau cooldown xử lý phần còn lại. Worker lỗi trả lại counter đã claim; event vẫn bền vững trong PostgreSQL.
- Dirty state mất khi restart và không có timer tự chạy đúng thời điểm hết cooldown. Không cam kết mọi event được phản ánh trong base trong 60s. Tracker dành cho một process; single-flight Redis của user vẫn giữ. Không thay trọng số hoặc thuật toán OnlineRanking.
- BatchScoringContext gồm catalog, popularity/max, catalogMean; xây đúng một lần tại evaluationTime của batch và dùng cho mọi user cùng trending cuối lượt. Không tái sử dụng qua các lượt batch. Từ 08/11/2026, path đơn lẻ/Admin dùng cache RAM TTL5 phút, tính tuổi từ evaluationTime xây context; dữ liệu global có thể cũ trong cửa sổ này, user history vẫn đọc theo evaluationTime của job. Lần xây lỗi không giữ future lỗi làm cache; job sau có thể thử lại. Không đổi công thức Hybrid Scoring.

#### Cập nhật freshness 08/11/2026

Base/prod mặc định enabled=true, view-threshold=3, cooldown=60s, hồ sơ mỏng/new-user=10s; env vẫn override. Sweeper fixedDelay60s xét pending đủ điều kiện theo mốc enqueue/compute gần nhất, bỏ điều kiện phải im lặng thêm một cooldown sau lastDirtyAt. Vì còn chờ sweep/queue/compute, cooldown không phải SLA trả pool mới. State và shared context mất khi restart; không chạy bù lịch sử dirty đã mất. Hành vi DB còn nguyên, các trigger hiện có có thể tính lại sau đó. Scheduler6h/trending10m vẫn opt-in=false. Bằng chứng HTTP và giới hạn: [báo cáo 08/11](../progress/2026-11-08-recommendation-freshness.md).

### DEC-10F-01 — Bayesian rating tie-break (Accepted 2026-10-15)

Khi baseScore hòa ở batch/trending builder, ưu tiên ratingScore Bayesian giảm dần rồi UUID tăng dần. Online giữ adjusted/final làm khóa chính, sau đó base/rating/UUID như §8 (người dùng đã xác nhận thứ tự). Không đổi công thức, trọng số, m=5, pool 150, penalty 0.75 hoặc recentContextBoost=1.0. Cache v2 bổ sung ratingScore; cache cũ miss và được rebuild theo cơ chế hiện có. Cold total_sold bootstrap cũng dùng cùng ratingScore từ catalog mean toàn catalog. User chưa có snapshot vẫn dùng fallback; Admin recompute user không có event tạo pool theo contract hiện có.

### TV-14 — Rating tie-break, không đổi score

Hai candidate A UUID=...001, B UUID=...002 đều base=final=0, ratingScore A=0.8, B=0.9: chọn B trước A, kể cả adjusted vẫn 0 sau penalty. Nếu rating cũng bằng nhau, chọn UUID nhỏ hơn. Nếu adjusted hoặc final khác nhau, giữ ưu tiên adjusted/final trước rating. Áp dụng batch sort và trending serving; năm signal/base/final không thay đổi.

### DEC-10F-02 — Khởi tạo snapshot từ lịch sử có sẵn (Accepted 2026-10-15)

Người dùng phê duyệt: khi authenticated user có event nhưng chưa có snapshot/candidate cache gọi API gợi ý,
enqueue precompute bất đồng bộ qua coordinator và compute lock hiện có. Request hiện tại vẫn trả trending;
request sau khi worker hoàn tất dùng personalized. Nhiều request cùng user chỉ tạo một computation trong khi lock còn hiệu lực.
Không đổi công thức, tham số, TTL, contract commerce hoặc dependency graph. User không có event và guest giữ nguyên cold-start.
Regression integration dùng PostgreSQL/Redis Testcontainers kiểm chứng hai request lúc worker đang chạy chỉ compute một lần,
snapshot/cache TTL 7 giờ được tạo, request tiếp theo personalized, guest/user không history không bị khởi tạo.

### ACCEPTED-01 — Backfill và phân tách synthetic data

| Phương án | Ưu điểm | Nhược điểm |
|---|---|---|
| Không backfill | đơn giản | hard filter/popularity bỏ toàn bộ lịch sử cũ |
| Flyway insert event | chạy một lần | trộn domain logic/idempotency vào migration, khó tái chạy theo môi trường |
| Application backfill idempotent trước khi bật scheduler/API | dùng chung port và idempotency, audit được | cần command/job vận hành một lần |

**Decision Accepted:** application backfill idempotent chạy trước khi bật scheduler/Event API. Chọn ZaloPay đã `PAID` và COD đã `DELIVERED/COMPLETED`; key `PURCHASE:{orderId}:{productId}`. Timestamp ưu tiên payment completed/first delivered từ history, fallback `ordered_at` kèm `metadata.backfilled=true`. Synthetic event bắt buộc có `metadata.synthetic=true`, `seedRunId` và key `SEED:{seedRunId}:{n}`. Backfill chạy trước seed; benchmark lọc real/synthetic theo §12.

### ACCEPTED-02 — Nguyên tử Redis session/lock bằng Lua

| Phương án | Ưu điểm | Nhược điểm |
|---|---|---|
| Redis transaction/WATCH | API quen thuộc | cần retry và khó biểu diễn conditional replace/trim |
| Lua script qua Spring Data Redis | một round trip, nguyên tử cho replace/trim và compare-delete | phải version/test script |

**Decision Accepted:** Lua script qua Spring Data Redis, không thêm hạ tầng. Dùng script riêng cho session upsert/trim và lock compare-delete; version script và test với Redis thật ở Phase 10B/10E. Trade-off chấp nhận là phải quản lý/test script, đổi lại thao tác nguyên tử trong một round trip và không cần retry WATCH.

### ACCEPTED-03 — `X-Session-Id` và login merge best effort

| Phương án | Ưu điểm | Nhược điểm |
|---|---|---|
| `X-Session-Id` optional header | đã xuất hiện trong docs, không đổi login request body | custom header cần CORS allow-list |
| `sessionId` trong body login/event | explicit DTO | sửa nhiều DTO và có hai nguồn identity |

**Decision Accepted:** dùng optional `X-Session-Id`, UUID do frontend sinh và lưu `localStorage`; cho phép header trên Event API, Recommendation API, password login và Google login. Auth gọi `GuestEventMergePort` sau xác thực và trước response nhưng lỗi merge không làm login thất bại; bắt lỗi, log và metric để retry an toàn. Logout xoay UUID mới. CORS phải allow header này. Missing header là hợp lệ; header sai format trả `400 INVALID_SESSION_ID`.

---

*Phiên bản đồng bộ: 1.3 — 17/10/2026; giữ nguyên công thức/siêu tham số đã khóa.*

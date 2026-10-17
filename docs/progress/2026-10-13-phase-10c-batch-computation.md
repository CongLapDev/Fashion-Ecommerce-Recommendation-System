# Phase 10C — Tier 1 Batch Computation & Candidate Scoring Engine

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](../../docs/current-system.md) và [bảng coverage](../../docs/00-documentation-audit.md) trước khi sử dụng.


## Tóm tắt

Phase 10C hoàn thiện lõi tính toán dài hạn của hệ thống gợi ý hai tầng trên nhánh `feature/phase-10-recommendation`. Dữ liệu hành vi bền vững từ Phase 10B được tổng hợp thành preference snapshot tại một `evaluationTime` thống nhất, sau đó năm tín hiệu hybrid được chuẩn hóa và kết hợp thành `baseScore`. Kết quả top 150 được ghi đè vào Redis để Phase 10D chỉ thực hiện hard-filter và re-ranking online, không chấm lại toàn catalog trong request.

Phase này không thay đổi contract của Cart, Wishlist, Inventory hoặc Order; Recommendation chỉ đọc dữ liệu qua các read boundary do module sở hữu. Scheduler, Admin recompute, PURCHASE-triggered recompute và Tier 2 serving vẫn thuộc Phase 10D.

## Scope implemented

### Migration V18 và preference snapshot

- Bổ sung migration `V18__recommendation_preference_snapshot.sql` theo hướng additive, không sửa migration V7 đã áp dụng.
- Bảng `user_preference_snapshots` được bổ sung:
  - `price_preference` dạng JSONB;
  - `interaction_count`;
  - `last_computed_at`.
- `UserPreferenceSnapshot` ánh xạ snapshot dài hạn; `PreferenceSnapshotStore` dùng `INSERT ... ON CONFLICT (user_id) DO UPDATE` để bảo đảm một snapshot hiện hành cho mỗi user và có thể chạy lại an toàn.
- Các cột giá legacy trong V7 vẫn được đồng bộ khi UPSERT để giữ tương thích dữ liệu hiện có.

### PreferenceComputationService

- `computeSnapshot(UUID userId, Instant evaluationTime)` chỉ đọc durable event có `created_at <= evaluationTime`; mọi phép decay trong một lần tính dùng chung mốc thời gian này.
- Trọng số dài hạn:
  - `VIEW_PRODUCT = 1`;
  - `ADD_TO_CART = 3`;
  - `ADD_TO_WISHLIST = 4`;
  - `REVIEW = 5`;
  - `PURCHASE = 6 * min(quantity, 3)`.
- Exponential decay dùng `exp(-0.01 * ageDays)`.
- Category và brand scores là tổng contribution theo category/brand.
- Price observations chỉ nhận một price snapshot dương từ `ADD_TO_CART`, `ADD_TO_WISHLIST` và `PURCHASE`; `VIEW_PRODUCT` và `REVIEW` bị loại. Quantity của PURCHASE không nhân bản price observation.
- `priceCenter` là trung bình cộng. P25/P75 dùng nội suy tuyến tính tại vị trí `p * (n - 1)`, tương đương PostgreSQL `percentile_cont`.

### HybridScoring — năm tín hiệu

- `categoryMatch` và `brandMatch` được chia cho maximum tương ứng của user; mẫu số bằng 0 trả về 0.
- `interaction` dùng `I(u,p) / ImaxEligible`; sản phẩm đã mua trả về 0 và bị loại khỏi tập xác định `ImaxEligible`.
- `popularity` dùng `ln(1 + P(p)) / ln(1 + Pmax)` với contribution có time decay. Riêng `VIEW_PRODUCT`, mỗi cặp `(canonicalIdentity, productId)` chỉ đóng góp tối đa một VIEW mới nhất mỗi ngày UTC.
- `rating` dùng Bayesian Weighted Rating với `m=5`; catalog mean `C` được tính có trọng số theo `reviewCount` trên sản phẩm có review.
- Cả năm tín hiệu được clamp về `[0,1]`.
- `priceMatchMultiplier` tuân thủ Spec 09: trung tính khi có dưới ba observations hoặc center không dương; `1.2` trong `[P25,P75]`; `1.0` khi lệch không quá 50%; `0.8` khi lệch trên 50%.
- Core v2 giữ `recentContextBoost=1.0`; tham số vẫn cấu hình được để phục vụ baseline/ablation.

### CandidateScoringService và trending pool

- Công thức được triển khai đúng theo Spec 09:

```text
score = 0.30 * categoryMatch
      + 0.20 * brandMatch
      + 0.20 * interaction
      + 0.15 * popularity
      + 0.15 * rating

baseScore = score * priceMatchMultiplier * recentContextBoost
```

- Candidate mang đủ `productId`, `baseScore`, `categoryId`, `brandId`, `price`, `computedAt` và `schemaVersion`.
- Chỉ giữ top 150, sắp xếp xác định theo `baseScore DESC, productId ASC`.
- `rec:trending` dùng global popularity khi có behavior event; khi toàn hệ thống chưa có behavior data thì bootstrap thứ tự bằng `products.total_sold`. `total_sold` không được cộng vào personalized hybrid score.

### RedisCandidateCache

| Key | Nội dung | Giới hạn | TTL |
|---|---|---:|---:|
| `rec:{userId}` | Personalized `CandidateRecord` | 150 | 7 giờ |
| `rec:trending` | Global trending `CandidateRecord` | 150 | 15 phút |

- Mỗi lần recompute ghi đè toàn bộ danh sách JSON và refresh TTL; Redis chỉ là projection có thể tái tạo, không phải source of truth.
- `schemaVersion=1` được ghi trong từng record để serving layer có thể kiểm tra tương thích.

### Ranh giới module

- `UserBehaviorReader` được mở rộng để đọc lịch sử user và global behavior tới một `evaluationTime`; Recommendation không import `UserEventRepository`.
- `EventCatalogReader` được mở rộng để trả snapshot scoring gồm category, brand, base price, aggregate rating, review count, total sold và trạng thái active bằng một bulk query; Recommendation không import Catalog repository/entity.
- Không phát sinh dependency ngược từ User hoặc Catalog về Recommendation.

## Verification evidence

### Automated gate

Lệnh gate cuối:

```powershell
.\mvnw.cmd test
```

Kết quả ngày 2026-10-13:

```text
Tests run: 316, Failures: 0, Errors: 0, Skipped: 2
BUILD SUCCESS
```

Hai test skipped là ZaloPay sandbox opt-in bên ngoài phạm vi Recommendation:

- `ZaloPaySandboxSmokeTest.queriesRealCompletedSandboxPayment`;
- `ZaloPaySandboxSmokeTest.createsRealSandboxPaymentForManualCompletion`.

`git diff --check` không phát hiện lỗi whitespace trước Gate-Close.

### Test matrix Phase 10C

| Test/bằng chứng | Kết quả | Nội dung đã chứng minh |
|---|---|---|
| TV-01 | Đạt | Category/brand maximum, `ImaxEligible`, `Pmax` và catalog rating denominator bằng 0 đều trả signal 0 |
| TV-02 | Đạt | PURCHASE có contribution 6 không trở thành denominator; VIEW nhận `1/3`, CART nhận `1`, purchased product nhận `0` |
| TV-03 | Đạt | Catalog mean có trọng số bằng `4.0`; product `v=10,R=4.5` cho normalized rating xấp xỉ `0.866667`; product chưa có review nhận `0.8` |
| TV-04 | Đạt | `[100,200,300,400]` cho P25/P75 `175/325`; `[100,200,300,400,500]` cho `200/400`; multiplier đúng tại các biên 80, 120, 150 và 151 |
| TV-11 | Đạt | Chỉ VIEW mới nhất theo canonical identity/product/ngày UTC được đưa vào popularity aggregation |
| Price collector | Đạt | VIEW và REVIEW không tạo observation; PURCHASE quantity 3 chỉ tạo một observation |
| Hybrid integration fixture | Đạt | Năm tín hiệu và price multiplier kết hợp cho `baseScore = 1.17600000` |
| Candidate ordering | Đạt | Chỉ giữ 150 record và tie-break xác định bằng `productId ASC` |
| Trending bootstrap | Đạt | Không có behavior data thì thứ tự dùng `total_sold` |
| PostgreSQL Testcontainer | Đạt | Flyway V18 chạy trên PostgreSQL 16; hai lần UPSERT cùng user chỉ giữ một row và đọc lại JSONB đúng kiểu |
| Redis Testcontainer | Đạt | Ghi đè đúng hai key, JSON có `schemaVersion=1`, TTL user 7 giờ và trending 15 phút |

## Definition of Done Phase 10C

| Tiêu chí | Kết quả |
|---|---|
| Snapshot deterministic với cùng input và `evaluationTime` | Đạt |
| UPSERT snapshot idempotent trên PostgreSQL thật | Đạt |
| Công thức hybrid năm tín hiệu đúng Spec 09 | Đạt |
| TV-01, TV-02, TV-03, TV-04 và TV-11 | Đạt |
| Candidate cache top 150, TTL và schema đúng | Đạt |
| Trending có behavior score và `total_sold` bootstrap | Đạt |
| Recommendation không query chéo repository User/Catalog | Đạt |
| Full backend regression suite | Đạt: 316 test, 0 failure/error |

## Phase 10D handoff — Tier 2 Online Serving, Diversity & Single-Flight

Phase 10C đã cung cấp snapshot PostgreSQL, scoring engine và Redis candidate pool. Phase 10D tiếp tục bằng các hạng mục sau:

1. Tạo `RecommendationPrecomputeCoordinator` dùng chung computation path cho scheduler 6 giờ, Admin recompute `POST /v1/admin/recommendations/users/{userId}/recompute` và recompute sau PURCHASE.
2. Triển khai serving API `GET /api/v1/recommendations`, đọc candidate cache; cache miss trả `rec:trending` trong request hiện tại và chỉ owner kích hoạt async precompute.
3. Hoàn thiện single-flight bằng `rec:compute:{userId}`, owner token và `compare-delete-v1.lua`; Admin gặp lock trả `409 RECOMPUTE_IN_PROGRESS`.
4. Materialize `InventoryAvailabilityReader` trong `shared/read`, do Inventory module implement bằng một bulk query; chỉ giữ product có ít nhất một variant active với `quantity - reserved_quantity > 0`.
5. Online hard-filter sản phẩm đã mua, product không active/hết hàng; PDP recommendation loại chính product đang xem.
6. Tính session boost với `sessionSim = S(p) / (S(p) + 1)` từ tối đa 20 pair mới nhất trong `sess:{sessionId}:recent`.
7. Áp greedy diversity: phạt category `x0.75` khi trùng cả hai vị trí trước, phạt brand `x0.75` khi trùng vị trí liền trước; tie-break theo adjusted score, final score và product ID.
8. Cắt top K cấu hình trong khoảng 12–20, bổ sung test vectors online, query-count/N+1 proof và runtime smoke trước khi đóng 10D.

Không mở lại contract Cart/Wishlist, Inventory hoặc Order để hoàn thành các đầu việc trên.

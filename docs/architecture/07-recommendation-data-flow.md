# 07 — Luồng dữ liệu Recommendation hiện hành

Đối chiếu source22/10/2026, HEAD614616f. Công thức/TTL/contract/test vectors tại [spec09](09-two-tier-recommendation-engine.md); [sơ đồ](../diagrams/architecture/07-recommendation-data-flow.puml).

## Bổ sung Cart upgrade — đối chiếu commit 5548359, 05/11/2026

Phần Tier2 bên dưới mô tả endpoint GET HOME/PDP legacy, vẫn giữ k12..20. Hai POST mới phục vụ ADD_TO_CART/CART và CART_BESTSELLER, dùng lại pool/session/filter qua owner read ports, không đổi five-factor/batch. [Contract và trade-off](../requirements/10-cart-recommendation-upgrade.md), [sequence cart/sales](../diagrams/sequence/27-cart-recommendation-serving.puml), [history](../diagrams/sequence/28-recently-viewed-history.puml).

Account đọc giỏ JWT qua CartContextReader; Guest context<=100 và full exclusion<=1000, superset/fallback được mô tả trong [API](../api/01-current-api.md#request-contextexclusion-của-guest). Resolve toàn membership trước loại product trong giỏ; tổng augmentation40 chia đều nhóm category+brand. Normalize trong hợp augment sau dedup, giữ điểm pool gốc khi union. Interleave1:2/diversity prefix không bảo đảm calibration giữa hai nguồn; không persist synthetic cart context.

Bestseller là nguồn sales riêng từ totalSold catalog/seed dương, stock/public/exclusions trước topN; thiếu sales dùng discovery đúng nhãn. Server hydrate cards và ký danh sách cuối; reconcile gọi lại để có token/vị trí mới. Các rows dùng batch, không N HTTP detail. Local/server recently-viewed giữ thứ tự thời gian và namespace, không vào scoring/CTR hoặc replay VIEW. Telemetry có V24 placements/pool/origin, suspend thẻ nền khi có mọi modal và reset dwell ở overflow chưa visible. Chỉ đọc source trong lượt docs, không tái nghiệm thu runtime hoặc apply V24 lên DB.

## Ingestion

UI VIEW sau load PDP; CART/WISHLIST sau thêm thành công. Public Event API identity60/phút và IP300/phút, ghi user_events trực tiếp PostgreSQL rồi Redis session best effort. Không đi RabbitMQ, không cho client synthetic metadata/PURCHASE/REVIEW. Dedup5 phút và daily UTC cap là hai cơ chế khác nhau; dedup concurrent read-before-write chưa được bảo đảm transaction.

PURCHASE đến từ payment.completed ZaloPay hoặc COD DELIVERED, resolve order items/effectiveAt/unitPrice qua Order-owned boundary. REVIEW từ review.created. Business idempotency key/V17 chống redelivery; PURCHASE nhiều product chỉ trigger một recompute sau commit nếu có row mới. Backfill có cờ false mặc định.

## Tier 1

Coordinator → CandidateScoringService → PreferenceComputationService/Store, đọc UserBehaviorReader và Catalog. Snapshot dài hạn, hybrid5 tín hiệu và top150 candidate; rec:user TTL7h. Batch có global context và evaluationTime dùng chung, scheduler6h/trending10m **chỉ khi bật**, mặc địnhfalse.

Admin đồng bộ, PURCHASE/REVIEW/khởi tạo đầu bất đồng bộ. Cache miss user có snapshot/lịch sử enqueue single-flight Redis, trả fallback ngay. Từ 08/11/2026 freshness VIEW/CART/WISHLIST mặc địnhtrue, cooldown60s/hồ sơ mỏng10s và threshold3 VIEW; RAM sweeper fixedDelay60000 quét states.values, xét pending/threshold/computing và cooldown từ enqueue/compute, không đợi thêm từ lastDirtyAt. Không scan toàn DB, không hứa xử lý xong đúng60s. Scheduler vẫn mặc địnhfalse. Coordinator chia sẻ context RAM TTL5 phút cho job đơn lẻ/Admin; batch luôn xây riêng.

## Tier 2

GET /api/v1/recommendations?k=12 (12..20), optional excludeProductId/contextProductId và X-Session-Id. Đọc cache cá nhân hoặc trending; trending miss có Catalog bootstrap + enqueue rebuild, không để UI phải reload chỉ để nhận bất kỳ sản phẩm nào.

Resolve context một lần; Catalog query tối đa40 supplements, giữ record cũ, cache150 không đổi/không thêm PDP key, union tối đa190. Bulk ACTIVE, inventory availability, purchased set và exclusion. Virtual VIEW chỉ memory; session score dùng công thức cũ.

Home/context missing: diversify trên pool bình thường. PDP có context: chọn1 context :2 pool gốc, chooseNext với prefix chung, xóa ID ở cả hai nguồn, fallback bù đủK khi đủ union. Diversity vẫn phạt mềm, không phải hard quota chống mọi category triple.

## Measurement và giới hạn

Presentation giữ rank/score/source và thêm response/render IDs + metadata HMAC cho Customer-only ACTIVE/verified. Browser ghi impression khi ảnh primary loaded, tab visible và >=50% liên tục1s; fast-click tạo implicit impression. Backend validate audience/signature/TTL, rate limit Redis fail-closed, ghi recommendation_telemetry idempotent và atomic.

Admin `/admin/recommendations` đọc LIVE impression cohort theo window/asOf, clicked impression, weighted CTR, placement/pool/origin/top products và coverage snapshot schema2. recommendation_logs legacy không được backfill; telemetry không ghi user_events hoặc làm input scoring. [Sequence telemetry](../diagrams/sequence/12-telemetry-metrics-flow.puml), [activity viewport](../diagrams/activity/04-recommendation-exposure.puml), [sequence recompute](../diagrams/sequence/13-freshness-recompute-flow.puml), [class](../diagrams/class/03-recommendation-pipeline.puml).

Nguồn PostgreSQL durable; Redis/session/freshness mất không xóa event. In-process tracker/trending lock khác user Redis lease. Base của supplements là bootstrap, không phải hybrid cá nhân; source personalized vẫn là source pool. Kết quả4/12 trên fixture và latency local không chứng minh chất lượng khách thật.

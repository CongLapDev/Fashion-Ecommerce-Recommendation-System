# 07 — Luồng dữ liệu Recommendation hiện hành

Đối chiếu source22/10/2026, HEAD614616f. Công thức/TTL/contract/test vectors tại [spec09](09-two-tier-recommendation-engine.md); [sơ đồ](../diagrams/architecture/07-recommendation-data-flow.puml).

## Ingestion

UI VIEW sau load PDP; CART/WISHLIST sau thêm thành công. Public Event API identity60/phút và IP300/phút, ghi user_events trực tiếp PostgreSQL rồi Redis session best effort. Không đi RabbitMQ, không cho client synthetic metadata/PURCHASE/REVIEW. Dedup5 phút và daily UTC cap là hai cơ chế khác nhau; dedup concurrent read-before-write chưa được bảo đảm transaction.

PURCHASE đến từ payment.completed ZaloPay hoặc COD DELIVERED, resolve order items/effectiveAt/unitPrice qua Order-owned boundary. REVIEW từ review.created. Business idempotency key/V17 chống redelivery; PURCHASE nhiều product chỉ trigger một recompute sau commit nếu có row mới. Backfill có cờ false mặc định.

## Tier 1

Coordinator → CandidateScoringService → PreferenceComputationService/Store, đọc UserBehaviorReader và Catalog. Snapshot dài hạn, hybrid5 tín hiệu và top150 candidate; rec:user TTL7h. Batch có global context và evaluationTime dùng chung, scheduler6h/trending10m **chỉ khi bật**, mặc địnhfalse.

Admin đồng bộ, PURCHASE/REVIEW/khởi tạo đầu bất đồng bộ. Cache miss user có snapshot/lịch sử enqueue single-flight Redis, trả fallback ngay. Freshness VIEW/CART/WISHLIST opt-in, cooldown60s/hồ sơ mỏng10s và threshold3 VIEW; có RAM sweeper fixedDelay60000 quét states.values, xét pending/threshold/computing/lastDirtyAt/cooldown. Không scan toàn DB, không hứa xử lý xong đúng60s. Cả scheduler/freshness mặc địnhfalse.

## Tier 2

GET /api/v1/recommendations?k=12 (12..20), optional excludeProductId/contextProductId và X-Session-Id. Đọc cache cá nhân hoặc trending; trending miss có Catalog bootstrap + enqueue rebuild, không để UI phải reload chỉ để nhận bất kỳ sản phẩm nào.

Resolve context một lần; Catalog query tối đa40 supplements, giữ record cũ, cache150 không đổi/không thêm PDP key, union tối đa190. Bulk ACTIVE, inventory availability, purchased set và exclusion. Virtual VIEW chỉ memory; session score dùng công thức cũ.

Home/context missing: diversify trên pool bình thường. PDP có context: chọn1 context :2 pool gốc, chooseNext với prefix chung, xóa ID ở cả hai nguồn, fallback bù đủK khi đủ union. Diversity vẫn phạt mềm, không phải hard quota chống mọi category triple.

## Measurement và giới hạn

Presentation giữ rank/score/source và thêm response/render IDs + metadata HMAC cho Customer-only ACTIVE/verified. Browser ghi impression khi ảnh primary loaded, tab visible và >=50% liên tục1s; fast-click tạo implicit impression. Backend validate audience/signature/TTL, rate limit Redis fail-closed, ghi recommendation_telemetry idempotent và atomic.

Admin `/admin/recommendations` đọc LIVE impression cohort theo window/asOf, clicked impression, weighted CTR, placement/pool/origin/top products và coverage snapshot schema2. recommendation_logs legacy không được backfill; telemetry không ghi user_events hoặc làm input scoring. [Sequence telemetry](../diagrams/sequence/12-telemetry-metrics-flow.puml), [activity viewport](../diagrams/activity/04-recommendation-exposure.puml), [sequence recompute](../diagrams/sequence/13-freshness-recompute-flow.puml), [class](../diagrams/class/03-recommendation-pipeline.puml).

Nguồn PostgreSQL durable; Redis/session/freshness mất không xóa event. In-process tracker/trending lock khác user Redis lease. Base của supplements là bootstrap, không phải hybrid cá nhân; source personalized vẫn là source pool. Kết quả4/12 trên fixture và latency local không chứng minh chất lượng khách thật.

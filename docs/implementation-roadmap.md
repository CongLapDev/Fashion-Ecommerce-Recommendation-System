# Roadmap — trạng thái đối chiếu 17/10/2026

Baseline source: dev@62a0c5a (Phase 10 + rec-improvement đã merge). Đây là roadmap hiện hành, không dùng kế hoạch 15 tuần cũ làm bằng chứng tiến độ thực tế. Ước lượng gốc còn trong lịch sử Git; báo cáo tiến độ theo ngày giữ nguyên số liệu tại thời điểm nghiệm thu.

## Trạng thái theo phase

| Phase | Phần đã có trong source | Bằng chứng lịch sử / giới hạn |
|---|---|---|
| 0 — Foundation | Spring Boot/shared/security baseline, Compose 3 infra, Flyway hiện đến V18 | [schema/migration](../backend/src/main/resources/db/migration/README.md), không app-container deployment |
| 1 — Notification | Email consumer/SMTP, in-app records/API, retry/dead-letter topology | [handoff 1–2](progress/2026-09-25-phase-1-phase-2-handoff.md); chưa có notification center UI |
| 2 — User/Auth | Register/verify/login/Google, refresh/logout/reset/change, profile/address/avatar, audit/protection | [handoff](progress/2026-09-25-phase-1-phase-2-handoff.md); Auth ↔ User import cycle còn |
| 3 — Catalog | Public/admin catalog, biến thể/ảnh/tag/search | [progress](progress/2026-09-25-phase-3-catalog.md), Cloudinary/env cần cấu hình |
| 4/4.1 — Inventory | Stock/version/reserve/release/commit, Admin UI | [progress](progress/2026-09-28-phase-4-inventory.md) |
| 5 — Cart/Wishlist | Guest local/server cart/merge, wishlist riêng, UI shopping | Contract đã đóng; không tạo endpoint move wishlist→cart |
| 6 — Promotion | Coupon CRUD/validate/consume/category restriction | [progress](progress/2026-10-01-phase-6-promotion.md) |
| 7 — Payment | Create/verified callback/browser-return/query, idempotency một attempt/order | [progress](progress/2026-10-02-phase-7-payment.md); sandbox opt-in không phải production |
| 8 — Order | Checkout commit-before-provider, compensation, state/cancel/history, expiration, manual COMPLETED | [progress](progress/2026-10-06-phase-8-order.md); RETURNED/refund gateway chưa có |
| 9 — Review/UX | Eligibility/moderation/rating aggregate, storefront hardening | [review](progress/2026-10-07-phase-9-review.md), [UX](progress/2026-10-08-phase-9-ux-stabilization.md) |
| 10B — Ingestion | Event API/rate limit/session/merge/PURCHASE/REVIEW/read boundaries/V17 | [progress](progress/2026-10-12-phase-10b-ingestion.md) |
| 10C/C.1 — Tier 1 | Snapshot V18, 5-factor scoring/candidate, coordinator/triggers/single-flight | [progress](progress/2026-10-13-phase-10c-batch-computation.md); không còn “sẵn sàng bắt đầu 10B” |
| 10D — Serving | Bulk eligibility, session/diversity/fallback | [progress](progress/2026-10-13-phase-10d-online-serving.md) |
| 10E — Widget | Home/PDP, identity/header/tracking infrastructure | [progress](progress/2026-10-14-phase-10e-frontend-smoke.md) |
| 10F + A–D | UI VIEW/CART/WISHLIST, tie-break, first-init, cold UX, opt-in freshness, context augmentation + PDP interleave | [rec improvement](progress/2026-10-16-rec-improvement.md), [spec §16](architecture/09-two-tier-recommendation-engine.md); không tái đưa persona/demo harness đã loại khỏi final tree |
| 11 — Dashboard/CTR | Schema recommendation_logs tồn tại | **Chưa triển khai** writer impression/click/dashboard/user-management. Không tự coi là xong vì Phase 10 đã merge |

Tên C/D/E từng điều chỉnh trong quá trình thực hiện; source và spec hiện hành quyết định ownership công việc, không suy chỉ từ nhãn phase cũ.

## Gate gần nhất và cách hiểu

Bằng chứng lần trước: backend 384 run / 381 passed / 3 skipped, frontend 63 tests + lint/build. Lần đồng bộ docs này không chạy lại business suite hoặc sandbox/browser smoke. Hai ZaloPay opt-in và một benchmark opt-in là skip, không được tính “384 passed”.

Đã đối chiếu schema local READ ONLY: 31 bảng nghiệp vụ + Flyway, 245 cột, 18 migration thành công. Đây là metadata, không đánh giá mức relevance hay dữ liệu khách thật.

## Tồn đọng cần quyết định tiếp, không tự triển khai

1. Cart-item exclusion frontend chưa làm; hydration widget hiện gọi detail từng ID song song.
2. Auth ↔ User cycle và Order → AddressRepository là nợ module boundary; cần task refactor/test riêng, không giấu trong sơ đồ.
3. Freshness/scheduler mặc định tắt; Redis lease 60s chưa renewal/fencing, tracker in-process chưa giới hạn/cleanup rõ. Không cam kết cập nhật base trong đúng 60s hoặc scale đa instance.
4. VIEW dedup còn race read-before-write; consumer key có V17 unique enforcement mạnh hơn.
5. Publish sau commit chưa có outbox; Rabbit fresh-vhost test topology cần hoàn thiện để full suite hermetic.
6. Offline relevance khách thật, impression/click/CTR và dashboard chưa được chứng minh/triển khai. Tài liệu benchmark chỉ là giao thức.
7. Deployment không nằm trong lượt cập nhật này; app containers/proxy/production smoke chưa được xác nhận.

Bước tiếp theo phải chốt phạm vi mới với người dùng. Không tự mở contract phase đã đóng, không tuning scoring hay dựng lại demo data từ roadmap.

# Roadmap — bổ sung Admin Catalog 23/10/2026

Source lượt này: `feature/admin-catalog-refactor`, dựa trên `dev@09904c1`, implementation `9f9725f`; refactor Catalog chưa merge dev. Các hàng 11B–11F và số liệu gate21/10 bên dưới giữ trạng thái/bằng chứng tại từng mốc, không phải trạng thái Git mới nhất. Phase11/order workbench đã hợp nhất lên dev trước refactor này. Không suy source đã kiểm chứng thành đã deploy/migrate production.

## Trạng thái theo phase

| Phase | Phần đã có trong source | Bằng chứng lịch sử / giới hạn |
|---|---|---|
| 0 — Foundation | Spring Boot/shared/security baseline, Compose 3 infra, Flyway source V1–V22 | [schema/migration](../backend/src/main/resources/db/migration/README.md), không chứng nhận production deployment |
| 1 — Notification | Email consumer/SMTP, in-app records/API, retry/dead-letter topology | [handoff 1–2](progress/2026-09-25-phase-1-phase-2-handoff.md); chưa có notification center UI |
| 2 — User/Auth | Register/verify/login/Google, refresh/logout/reset/change, profile/address/avatar, audit/protection | [handoff](progress/2026-09-25-phase-1-phase-2-handoff.md); Auth ↔ User import cycle còn |
| 3 — Catalog | Public/admin catalog, biến thể/ảnh/tag/search | [progress](progress/2026-09-25-phase-3-catalog.md), Cloudinary/env cần cấu hình |
| Catalog refactor — Phase1/2 (23/10) | Bốn màn hình AdminLayout; create DRAFT → edit theo ID → ảnh/SKU → xuất bản; drawer giữ payload tham chiếu | [Nghiệm thu](progress/2026-10-23-admin-catalog-refactor.md): backend466 pass/3 skipped, frontend149/149, Chrome HTTP/H2; provider ảnh là test double; [đồng bộ sơ đồ source](progress/2026-10-23-admin-catalog-docs-sync.md); chưa merge dev |
| Catalog UX tiếp theo — nhánh feature | Chọn màu/size, SKU gợi ý, chặn trùng; create một trang lưu tuần tự/retry; ảnh đại diện chung theo màu và PDP thumbnail | [Nghiệm thu mới](progress/2026-10-23-catalog-unified-create-color-images.md); tận dụng API/imageUrl hiện có, không đổi backend/schema |
| 4/4.1 — Inventory | Stock/version/reserve/release/commit, Admin UI | [progress](progress/2026-09-28-phase-4-inventory.md) |
| 5 — Cart/Wishlist | Guest local/server cart/merge, wishlist riêng, UI shopping | Contract đã đóng; không tạo endpoint move wishlist→cart |
| 6 — Promotion | Coupon CRUD/validate/consume/category restriction | [progress](progress/2026-10-01-phase-6-promotion.md) |
| 7 — Payment | Create/verified callback/browser-return/query, idempotency một attempt/order | [progress](progress/2026-10-02-phase-7-payment.md); sandbox opt-in không phải production |
| 8 — Order | Checkout commit-before-provider, compensation, state/cancel/history, expiration, manual COMPLETED; RETURNED qua11B | [progress](progress/2026-10-06-phase-8-order.md); refund gateway chưa có |
| 9 — Review/UX | Eligibility/moderation/rating aggregate, storefront hardening | [review](progress/2026-10-07-phase-9-review.md), [UX](progress/2026-10-08-phase-9-ux-stabilization.md) |
| 10B — Ingestion | Event API/rate limit/session/merge/PURCHASE/REVIEW/read boundaries/V17 | [progress](progress/2026-10-12-phase-10b-ingestion.md) |
| 10C/C.1 — Tier 1 | Snapshot V18, 5-factor scoring/candidate, coordinator/triggers/single-flight | [progress](progress/2026-10-13-phase-10c-batch-computation.md); không còn “sẵn sàng bắt đầu 10B” |
| 10D — Serving | Bulk eligibility, session/diversity/fallback | [progress](progress/2026-10-13-phase-10d-online-serving.md) |
| 10E — Widget | Home/PDP, identity/header/tracking infrastructure | [progress](progress/2026-10-14-phase-10e-frontend-smoke.md) |
| 10F + A–D | UI VIEW/CART/WISHLIST, tie-break, first-init, cold UX, opt-in freshness, context augmentation + PDP interleave | [rec improvement](progress/2026-10-16-rec-improvement.md), [spec §16](architecture/09-two-tier-recommendation-engine.md); không tái đưa persona/demo harness đã loại khỏi final tree |
| 11 — Admin/Return/CTR | Returns, users/security/recompute, dashboard/CSV và signed telemetry/metrics | [Gate tổng 11F](progress/2026-10-21-phase-11f-acceptance.md); chưa merge/deploy, chuyển tiền refund ngoài phạm vi |
| 11B-1 — Return backend (21/10) | V19, 8 Customer/Admin mappings, Order → Return → Inventory → Coupon, receipts và version, không đổi payment status | [Báo cáo](progress/2026-10-21-phase-11b-1-order-returns.md); chưa UI/inbox/hoàn tiền, không phải toàn bộ Phase 11 DONE |
| 11B-2 — Return UI (21/10) | Customer form/status; Admin list/detail/approve/reject, badge 30s/visibility, conflict reload, list DTO thêm tên/tiền theo lô | [Báo cáo](progress/2026-10-21-phase-11b-2-return-ui.md); Chrome fixture smoke, chưa live full-stack/refund; không phải dashboard/CTR DONE |
| 11B-3 — HOÀN THÀNH VÀ NGHIỆM THU (21/10) | 10/10 scenario groups API/Chrome live, DB/receipts/rollback; backend 420 passed + 3 opt-in skipped, frontend 81/81 + lint/build | [Acceptance và bàn giao 11C](progress/2026-10-21-phase-11b-3-acceptance.md); thay thế giới hạn chưa live ở hai mốc trước, không triển khai dev/production hoặc chuyển tiền |
| 11C — HOÀN THÀNH (21/10) | V20, Admin Users APIs/UI, ban/restore/audit, JWT securityVersion + refresh deletion, concurrency guards, recompute UI và sweeper RAM 60s | [Báo cáo](progress/2026-10-21-phase-11c-users-security-recompute.md); 434 passed + 3 opt-in skipped, frontend 88/88 + lint/build, live API/Chrome/sweeper PASS; base flags vẫn false |
| 11D — HOÀN THÀNH | V21, aggregation qua read ports, financial asOf, COD operations, CSV BOM | [Bằng chứng11D](progress/2026-10-21-phase-11d-business-dashboard.md) |
| 11E — HOÀN THÀNH | V22, signed telemetry, implicit click/idempotency, weighted CTR/coverage | [Bằng chứng11E](progress/2026-10-21-phase-11e-recommendation-telemetry.md) |
| 11F — Đạt gate kỹ thuật, đang nghiệm thu giao diện | Browser liên hoàn, regression/audit; tối ưu Recharts/donut/growth và stock deep links theo phản hồi | [Gate gốc](progress/2026-10-21-phase-11f-acceptance.md), [bản tối ưu](progress/2026-10-21-dashboard-ux-refinement.md); chưa đóng task/merge/deploy |

Tên C/D/E từng điều chỉnh trong quá trình thực hiện; source và spec hiện hành quyết định ownership công việc, không suy chỉ từ nhãn phase cũ.

## Phạm vi Phase 11 đã triển khai

[Kế hoạch chi tiết](../phase-11-admin-dashboard.md) và [đặc tả hoàn hàng đơn giản](requirements/02-simple-order-return.md) ghi hướng mới đã chốt: khách có đơn đã giao/PAID yêu cầu trong 7 ngày; Admin nhận thông tin khách/đơn, liên hệ và kiểm tra bên ngoài, chấp nhận/từ chối một lần. Chấp nhận thì Order RETURNED, hoàn kho và một lượt coupon đúng một lần. Không có quy trình duyệt sơ bộ/nhận hàng/kiểm định nhiều bước trên website; không coi chấp nhận return là bằng chứng tiền đã hoàn.

Đã triển khai nền dữ liệu → return/inbox/hoàn kho-coupon → Admin user/recompute → dashboard → impression/click/CTR → nghiệm thu. Cảnh báo đơn chỉ COD PENDING; recompute tại user detail. Chuyển tiền refund và hồ sơ ghi nhận chuyển tiền thủ công tiếp tục là đề xuất riêng, ngoài nghiệm thu hiện tại.

## Gate gần nhất và cách hiểu

Bằng chứng mới: [11F](progress/2026-10-21-phase-11f-acceptance.md) ghi command/exit code, test counts/skips và browser/DB evidence. Hai ZaloPay opt-in và một benchmark opt-in không bật được ghi skipped, không tính passed. Kết quả backend384/381/3 và frontend63 là lịch sử 17/10.

Đã đối chiếu schema local READ ONLY: 31 bảng nghiệp vụ + Flyway, 245 cột, 18 migration thành công. Đây là metadata, không đánh giá mức relevance hay dữ liệu khách thật.

## Tồn đọng cần quyết định tiếp, không tự triển khai

1. Cart-item exclusion frontend chưa làm; hydration widget hiện gọi detail từng ID song song.
2. Auth ↔ User cycle và Order → AddressRepository là nợ module boundary; cần task refactor/test riêng, không giấu trong sơ đồ.
3. Freshness/scheduler mặc định tắt; Redis lease 60s chưa renewal/fencing, tracker in-process chưa giới hạn/cleanup rõ. Không cam kết cập nhật base trong đúng 60s hoặc scale đa instance.
4. VIEW dedup còn race read-before-write; consumer key có V17 unique enforcement mạnh hơn.
5. Publish sau commit chưa có outbox; Rabbit fresh-vhost test topology cần hoàn thiện để full suite hermetic.
6. Offline relevance/causal uplift khách thật chưa được chứng minh. Telemetry/CTR/dashboard đã có pipeline và fixture acceptance; không thay bằng chứng hiệu quả kinh doanh thật.
7. Deployment không nằm trong lượt cập nhật này; app containers/proxy/production smoke chưa được xác nhận.

Bước tiếp theo phải chốt phạm vi mới với người dùng. Không tự mở contract phase đã đóng, không tuning scoring hay dựng lại demo data từ roadmap.

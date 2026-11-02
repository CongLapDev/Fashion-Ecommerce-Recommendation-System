# Phase 11E — Recommendation telemetry

- [x] Audit source/provenance và thêm metadata pool/context không đổi ranking, giữ legacy source.
- [x] V22: telemetry impression/click unique, FK liên kết impression, indexes; User-owned eligible audience projection.
- [x] Token HMAC TTL 15 phút gắn user/response/render/product/source/placement/position; JWT Customer only, batch bounded, Redis rate limit và transaction idempotent.
- [x] Recommendation-owned SQL metrics: cohort impression/asOf, weighted CTR, daily/placement/pool/fallback, top min20, profile coverage đúng audience/schema.
- [x] Hook viewport: 50%/1s liên tục, ảnh đã tải, hidden reset, stable render, implicit click, bounded best-effort batching và identity guard.
- [x] UI /admin/recommendations theo DESIGN.md, shared reporting window/asOf, counts cạnh tỷ lệ, empty/loading/stale.
- [x] Backend/frontend tests, live HTTP/Chrome/DB; clean verify, lint/build; docs/diff/file list/evidence.

Hoàn thành21/10/2026: backend455 passed/3 opt-in skipped, frontend111/111 + lint/build, live7/7 groups PASS. [Báo cáo bàn giao](docs/progress/2026-10-21-phase-11e-recommendation-telemetry.md).

11D và deployment changes có sẵn được giữ nguyên, không tự commit/push. Không ghi user_events, không đổi five-factor/interleaving. Chỉ triển khai cơ chế đo exposure/click, không gọi CTR là causal uplift. Token bind renderId do server cấp để không cho replay bằng renderId tùy ý. Metrics mặc định chỉ provenance LIVE; test/legacy không backfill giả.

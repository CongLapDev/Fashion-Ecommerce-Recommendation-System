# Phase 9 Review Hardening

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](docs/current-system.md) và [bảng coverage](docs/00-documentation-audit.md) trước khi sử dụng.


## Goal
Resolve the messaging, concurrency, API-contract, performance, runtime-evidence, documentation, and Git-hygiene gaps in Phase 9.

## Tasks
- [x] Add regression tests for transaction-bound event publishing and same-review concurrent moderation.
- [x] Fix review event publishing and lock Product plus Review before terminal-state transitions.
- [x] Align frontend/backend review DTOs, eligibility parameters, and the 1,000-character limit.
- [x] Batch-load review authors and remove public user identifiers.
- [x] Run targeted tests, backend `clean verify`, frontend lint/build, and diff checks.
- [x] Run a real HTTP/JWT/RabbitMQ smoke against the local Docker infrastructure.
- [x] Synchronize Phase 9 documentation with verified evidence and remaining limitations.
- [x] Split Phase 9 into explicit backend, test/runtime, frontend, and documentation commits; inspect each staged diff and push the current branch.

## Done When
- [x] All regression and project gates pass, real RabbitMQ delivery is evidenced, documentation is truthful, and `feature/phase-9-review` is pushed without merging.

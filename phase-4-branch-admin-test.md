# Phase 4 Branch and Admin Test Account

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](docs/current-system.md) và [bảng coverage](docs/00-documentation-audit.md) trước khi sử dụng.


## Goal
Isolate the completed Inventory work on a feature branch and prepare a reusable local Admin account without committing credentials.

## Tasks
- [x] Create the `feature/phase-4-inventory` branch from current `dev` while preserving the Phase 4 worktree.
- [x] Store the supplied test credentials in a gitignored local environment file.
- [x] Register or reuse the account, ensure `ROLE_ADMIN` through the existing dev initializer, and obtain a fresh JWT.
- [x] Smoke-test real Inventory GET and PUT requests with that Admin JWT.
- [x] Commit only Phase 4 source, tests, migrations, docs, and plans to the feature branch.

## Done When
- [x] Phase 4 is committed on its feature branch, credentials remain ignored, and authenticated runtime smoke passes.

## Notes
- Never print or commit the password or JWT.
- Do not modify Cart or Order.

# Phase 4 Inventory

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](docs/current-system.md) và [bảng coverage](docs/00-documentation-audit.md) trước khi sử dụng.


## Goal
Implement PostgreSQL-backed inventory management, atomic stock commands, and secured Admin APIs without changing Cart or Order.

## Tasks
- [x] Add failing entity/service/API tests for invariants, atomic batches, filters, authorization, and errors.
- [x] Add PostgreSQL Testcontainers concurrency tests for oversell, stale Admin updates, lock ordering, release/consume, and rollback.
- [x] Add V11 backfill/trigger migration and deterministic stock seeding.
- [x] Add the one-way Catalog read boundary and Inventory entity/repository/facade/service.
- [x] Add paginated Admin Inventory GET/PUT APIs and exception mappings.
- [x] Update current design/progress documentation.
- [x] Run `mvn verify`, frontend lint/build, migration/runtime API smoke where credentials permit.

## Done When
- [x] All Phase 4 automated gates pass and remaining operational blockers are explicit.

## Notes
- No Cart/Order code, Redis cache, reservation-expiry job, or temporary stock endpoint.
- Final gates: backend 99/99 tests, frontend lint/build, and seed dry-run 80/80 passed.
- Local PostgreSQL is at Flyway V11 with 2,340 inventory rows for 2,340 variants and the default-inventory trigger installed.
- The running backend is healthy, rejects unauthenticated Inventory Admin requests with 401, and passes real GET/PUT smoke with a fresh `ROLE_ADMIN` JWT. Test credentials remain only in a gitignored local file.

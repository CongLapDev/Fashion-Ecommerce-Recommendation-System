# Phase 7 - ZaloPay Payment

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](docs/current-system.md) và [bảng coverage](docs/00-documentation-audit.md) trước khi sử dụng.


## Goal

Implement a secure, idempotent ZaloPay sandbox adapter that Phase 8 Order can call without creating a compile-time Payment-to-Order dependency.

## Tasks

- [x] Lock the internal payment, callback, persistence, and error contracts in tests.
- [x] Add ZaloPay configuration, HMAC signing, create-order, and query clients.
- [x] Persist payment transactions and process signed callbacks idempotently.
- [x] Add pending-payment reconciliation through the same result handler.
- [x] Expose only the anonymous provider callback and keep payment creation internal until Phase 8.
- [x] Add Flyway hardening, environment placeholders, and Phase 7 documentation.
- [x] Run focused tests, PostgreSQL concurrency tests, full backend verification, frontend checks, and local runtime checks.
- [x] Create a real sandbox payment through a public Cloudflare quick tunnel.
- [x] Complete the manual sandbox payment and verify its successful callback.
- [x] Persist and flush a local attempt before calling ZaloPay; serialize concurrent creates per Order.
- [x] Define active-attempt and failed-retry semantics with database constraints and tests.
- [x] Split create/query/callback configuration gates so callback recovery has minimal dependencies.
- [x] Replace credential-like fixtures; re-run focused reliability and security tests.
- [x] Re-run the full backend, frontend, runtime, security, and diff checks.
- [x] Review, commit, push, and open the Phase 7 pull request.

## Done When

- [x] Create-order returns a sandbox payment URL; valid callbacks and query results converge idempotently; invalid MAC is rejected; no secret is committed or logged.

## Notes

- `orders` remains the parent of `payment_transactions`; Phase 7 tests use database fixtures and Phase 8 creates the real pending Order first.
- The project-specific sandbox keys stay only in the gitignored local `.env`.

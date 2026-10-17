# Phase 4 — Inventory

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](../../docs/current-system.md) và [bảng coverage](../../docs/00-documentation-audit.md) trước khi sử dụng.


## Phạm vi triển khai

- Module `inventory` sở hữu entity/repository/service/controller và không sửa Cart/Order.
- `InventoryFacade` cung cấp read availability và ba batch command `reserveAll`, `releaseAll`, `consumeReservedAll` all-or-nothing.
- Mọi mutation lấy `PESSIMISTIC_WRITE`, timeout 3 giây; batch gộp variant trùng và lock theo UUID tăng dần.
- Admin API gồm danh sách phân trang/filter và PUT tuyệt đối có `expectedVersion` chống stale update.
- Catalog chỉ cung cấp read boundary metadata; dependency giữ một chiều Inventory → Catalog.
- Flyway V11 backfill inventory thiếu và tạo trigger mặc định `quantity=0`, `reserved_quantity=0`, `reorder_threshold=5` cho variant mới.
- Seed stock deterministic theo SKU trong khoảng 10–200, với ba SKU demo stock 0/1/5.

## Contract và invariant

- `availableQuantity = quantity - reservedQuantity` đọc trực tiếp từ PostgreSQL, không cache Redis.
- Invariant: `0 <= reservedQuantity <= quantity`.
- Batch có một item lỗi thì rollback toàn bộ.
- Không có REST endpoint cho reserve/release/consume và không có reservation expiry job trong Phase 4.

## Kiểm chứng

- Unit test entity/invariant.
- Controller contract/security/error-envelope test.
- PostgreSQL Testcontainers kiểm tra oversell, stale Admin update, thứ tự lock, release/consume đồng thời và rollback batch.
- `mvn verify`: 99 test, 0 failure, 0 error, 0 skipped; build thành công.
- PostgreSQL Testcontainers: 5 kịch bản concurrent/atomic đều qua.
- `node scripts/dry-run-seed.js`: 80/80 assertion qua.
- Frontend `npm run lint` và `npm run build`: đều thành công.
- PostgreSQL local: Flyway V11 thành công; 2.340 variant có đủ 2.340 inventory row, không có row thiếu; trigger mặc định tồn tại.
- Backend local `/api/actuator/health` trả 200 và Admin Inventory không JWT trả 401 đúng security contract.
- Đăng nhập tài khoản dev khớp `APP_ADMIN_EMAIL`, nhận JWT `ROLE_ADMIN`, gọi GET Inventory thành công.
- PUT thật đã đổi tạm `reorderThreshold`, xác nhận `version` tăng sau mỗi mutation, rồi khôi phục giá trị ban đầu thành công.
- Credential test chỉ nằm trong `.env.test.local` đã được gitignore; JWT không được ghi ra file hoặc log.

## Việc thuộc Phase sau

- Phase 5 chỉ đọc availability khi thao tác Cart.
- Phase 8 gọi facade trong transaction Order và triển khai expiry 15 phút cho `ZALOPAY + PENDING`.

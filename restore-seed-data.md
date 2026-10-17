# Restore Local Seed Data

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](docs/current-system.md) và [bảng coverage](docs/00-documentation-audit.md) trước khi sử dụng.


## Goal
Restore the existing development seed dataset without changing Flyway history or duplicating Cloudinary assets.

## Tasks
- [x] Inspect seed inputs, database writes, and Cloudinary upload behavior -> Verify: identified every table and external side effect.
- [x] Prove rerun safety on the current empty database -> Verify: dry-run passes and Cloudinary reuse mode performs no upload/delete.
- [x] Record the database-reset cause from Git/Flyway/Docker evidence -> Verify: migration consolidation timeline matches the empty-schema Flyway rerun.
- [x] Run the category/brand and product seeders -> Verify: both completed without errors.
- [x] Validate restored row counts, relationships, Flyway history, and Cloudinary references -> Verify: expected counts and zero broken relations/duplicates.
- [x] Rerun the seeders or an equivalent no-op check -> Verify: categories/brands inserted 0; products inserted 0 and skipped 300.

## Done When
- [x] The local catalog and inventory match the committed seed dataset, migrations remain unchanged, and rerun safety is supported by runtime evidence.

## Notes
Do not print credentials, modify `V1` through `V13`, or upload an image until reuse behavior is confirmed.

The first catalog attempt exposed the V11 inventory trigger conflict and rolled back completely. The seeder now upserts the deterministic stock quantity into the trigger-created inventory row.

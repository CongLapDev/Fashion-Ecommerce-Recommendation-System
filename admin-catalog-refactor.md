# Chuẩn hóa quản trị Catalog

- [x] Phase 1: Tách ReferenceManager, giữ đầy đủ payload/prefill và xác nhận xóa.
- [x] Gate Phase 1: 19 integration tests, 3 frontend tests, frontend build đạt.
- [x] Phase 2: GET chi tiết admin, bao gồm biến thể inactive; kiểm thử quyền và dữ liệu.
- [x] Tách danh sách, tạo nháp, chỉnh sửa, tham chiếu thành bốn route AdminLayout.
- [x] Hoàn thiện ảnh, SKU, publishing guard, drawer và cảnh báo chưa lưu.
- [x] Regression backend: 469 tests, 466 pass/3 skipped; frontend 149/149, lint/build và Chrome HTTP smoke đạt.

Giữ nguyên entity/DTO/migration và ranh giới Catalog–Inventory. Tạo sản phẩm luôn DRAFT.

Báo cáo: [Nghiệm thu hai phase](docs/progress/2026-10-23-admin-catalog-refactor.md).

UX tiếp theo theo duyệt của người dùng: [form tạo một trang, SKU trực quan và ảnh đại diện chung theo màu](docs/progress/2026-10-23-catalog-unified-create-color-images.md). Thay luồng chuyển trang sớm; dùng API hiện có và checkpoint frontend. Phần này đã được yêu cầu commit/push trên nhánh feature, chưa merge dev.

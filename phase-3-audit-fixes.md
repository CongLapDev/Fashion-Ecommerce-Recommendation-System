# Phase 3 Audit Fixes

## Goal
Khép các lỗi P0/P1/P2 của audit Phase 3 mà không tick gate smoke test thủ công.

## Tasks
- [x] Trả 409 có field cụ thể khi create/update catalog bị trùng -> Verify: integration test lỗi uniqueness.
- [x] Giữ variant inactive trong admin response và hỗ trợ kích hoạt lại -> Verify: admin thấy, public không thấy.
- [x] Nối phân trang admin với API hiện có -> Verify: frontend build.
- [x] Quản lý `primary` và `sortOrder` của ảnh -> Verify: service/controller test và frontend build.
- [x] Đổi breadcrumb danh mục sang catalog filter -> Verify: frontend build.
- [x] Bổ sung coverage CRUD catalog còn thiếu -> Verify: `mvn verify` tăng từ baseline 65 test.
- [x] Chạy gate cuối `mvn verify`, `npm run build`, `npm run lint`.

## Done When
- [x] Tất cả gate tự động xanh; `phase-3-catalog.md` vẫn giữ nguyên trạng thái Done thủ công.

## Notes
- Không thực hiện smoke test bằng tài khoản admin thật.

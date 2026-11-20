# Cập nhật production HCL Fashion

## Mục tiêu
Cập nhật bản đã merge vào master, bật các chức năng nghiệp vụ đã có cấu hình hợp lệ, giữ nguyên dữ liệu và ghi lại lệnh thực thi cùng kết quả.

## Công việc
- [x] Xác minh origin/master, phạm vi thay đổi và phiên bản frontend đang phục vụ.
- [x] Rà soát cờ chức năng, provider, jobs, migration và cấu hình Azure hiện tại.
- [x] Chạy backend verify; frontend TypeScript, build, lint và tests.
- [x] Sao lưu PostgreSQL và cấu hình production; đối soát trạng thái order/payment trước khi bật jobs.
- [x] Đóng gói JAR đã kiểm thử trên runtime Linux amd64 đã xác minh trên Azure; gắn master nền và hash hotfix. Build chuẩn Docker Hub không khả dụng do DNS.
- [x] Thử V24 trên bản sao DB cách ly; Flyway production áp dụng thành công.
- [x] Cập nhật image/config, khởi động lại riêng backend và xác minh runtime.
- [x] Viết báo cáo tiếng Việt gồm từng lệnh, tác dụng, kết quả và giới hạn kiểm chứng.

## Điều kiện hoàn tất
Các kiểm tra bắt buộc đạt; frontend/backend đúng phiên bản; cờ nghiệp vụ được kiểm chứng; dữ liệu được bảo toàn; báo cáo không chứa secrets. Mọi tích hợp chưa kiểm chứng phải được ghi rõ.

## Kết quả
Hoàn tất sau 00:04 ngày 21/11/2026 (giờ Việt Nam). Backend `hcl-fashion-backend:4f60483-notification-jwt`, V24, health UP; sáu cờ nghiệp vụ true; backend 529 tests (8 skipped), frontend 263 tests; API smoke 40 mục và browser smoke 11 mục đạt. Source hotfix, biên bản và các nhánh `dev`/`master` được đồng bộ trong đợt giao mã tiếp theo theo yêu cầu của chủ dự án. Báo cáo: `docs/deployment/production-update-2026-11-20.md`.

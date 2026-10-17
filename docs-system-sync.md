# Đồng bộ tài liệu phân tích và thiết kế — 17/10/2026

## Mục tiêu

Rà toàn bộ tài liệu dự án được Git quản lý (Markdown/PlantUML; không gồm bộ skill, thư viện và artefact backup) so với code tại `62a0c5a`, không sửa code/schema/data, không commit/push.

## Công việc

- [x] Lập inventory, phân biệt mô tả hiện tại / kế hoạch / bằng chứng lịch sử; ghi trạng thái từng file.
- [x] Kiểm kê code: module, endpoint, schema V1–V18, route frontend, config và luồng nghiệp vụ.
- [x] Đồng bộ README, requirement, kiến trúc, recommendation, database và detailed design theo implementation.
- [x] Đồng bộ toàn bộ nguồn UML và diễn giải use case/sequence/activity/state với code.
- [x] Rà kế hoạch, progress, UI/design và hướng dẫn vận hành; đánh dấu lịch sử, không làm sai bằng chứng cũ.
- [x] Kiểm tra link/anchor, PlantUML, claim/schema/API consistency và Git diff chỉ tài liệu; hoàn tất bảng coverage.

## Tiêu chí hoàn tất

Mỗi file trong inventory có kết quả và lý do; có danh sách lệch đã sửa và giới hạn chưa kiểm chứng. Không dùng số liệu local/synthetic để khẳng định production; không tự đánh dấu tính năng chưa có là đã triển khai.

## Kết quả đóng lượt tài liệu

92/92 file baseline được quét/phân loại và xử lý; thêm 3 Markdown, tổng 95. Đối chiếu 86 controller mappings, 31 bảng/245 cột, 23 route. 35 file lịch sử giữ nội dung và chỉ thêm banner/sửa link. 24 sơ đồ qua checkonly và render SVG/PNG; link/anchor, consistency và git diff --check đạt. Không chạy lại business tests/sandbox/browser hoặc ghi DB nghiệp vụ.

Chi tiết từng file, bằng chứng và debt: [audit](docs/00-documentation-audit.md). Đọc hiện trạng tại [current-system](docs/current-system.md). Nhánh feature/docs-system-sync; không commit/push. Thay đổi code/tuning/deploy nằm ngoài lượt này.

Bổ sung theo yêu cầu tiếp theo: thêm sequence 08 compensation và state 04 inventory reservation, tổng 97 tài liệu/26 PlantUML; cập nhật audit §7–8 và các mô tả liên quan. Vẫn chỉ tài liệu; sơ đồ ghi đúng khoảng hở payment_status/coupon và consume stock tại DELIVERED thay vì tự sửa hành vi code.

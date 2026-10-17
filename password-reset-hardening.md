# Password Reset Hardening

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](docs/current-system.md) và [bảng coverage](docs/00-documentation-audit.md) trước khi sử dụng.


## Goal
Ngăn phát hành thư đặt lại mật khẩu lặp lại và hiển thị trạng thái liên kết hết hiệu lực thân thiện trên frontend.

## Tasks
- [x] Thêm kiểm thử Redis cooldown 5 phút và hạn mức 5 lần/ngày theo email đã băm.
- [x] Chặn tạo token/sự kiện mới khi cooldown hoặc hạn mức ngày không cho phép.
- [x] Vô hiệu toàn bộ token còn lại sau khi đặt lại mật khẩu thành công.
- [x] Giữ `status` và `error.code` trong lỗi API frontend.
- [x] Hiển thị trạng thái liên kết hết hiệu lực, yêu cầu liên kết mới và đăng nhập sau thành công.
- [x] Chạy toàn bộ kiểm thử backend, lint, build và audit frontend.

## Done When
- [x] Yêu cầu lặp không phát thêm sự kiện gửi thư và không làm hỏng liên kết đang còn hiệu lực.
- [x] Frontend không hiển thị lỗi kỹ thuật tiếng Anh cho mã hết hạn hoặc không hợp lệ.

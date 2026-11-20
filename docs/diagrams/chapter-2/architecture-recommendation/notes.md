# Kiến trúc, lưu trữ hành vi và gợi ý sản phẩm

Bộ này gồm 12 bản vẽ chỉnh sửa được bằng diagrams.net. Mỗi tệp tương ứng một mục trong chương 2; ánh xạ được ghi trong `catalog.json`. Mở tệp `.drawio` trên web để chỉnh kích thước trang và xuất SVG/PDF theo khổ trang báo cáo. Các tệp SVG trong `preview` dùng để xem nhanh; bản Draw.io là nguồn chỉnh sửa.

Các bản vẽ không đặt tên hình hoặc chú thích ngoài nội dung chính, sử dụng ba sắc xanh nhạt và chữ tối. Nên giữ chữ ở kích thước đọc được khi chèn vào báo cáo; bản quy trình gợi ý và RabbitMQ phù hợp trang ngang.

Các điểm cần giữ đúng khi thuyết minh:

- Hệ thống là ứng dụng nguyên khối phân mô-đun. Sơ đồ mô-đun trình bày trách nhiệm chức năng, không phải đồ thị phụ thuộc mã nguồn.
- Thông điệp được phát sau khi giao dịch dữ liệu đã commit. Phát thất bại sau hết số lần thử vẫn có thể mất thông điệp; chưa có outbox hoặc bảo đảm xử lý đúng một lần.
- Giá là hệ số điều chỉnh năm tiêu chí chính; không phải tiêu chí thứ sáu. Điểm dài hạn và tăng điểm theo phiên có công thức giảm ảnh hưởng theo thời gian riêng.
- Gợi ý được tính nền và phục vụ theo yêu cầu. Bật làm mới theo hành vi không đồng nghĩa giao diện được cập nhật bằng push.
- Dữ liệu hành vi phục vụ sở thích và dữ liệu đo lường chất lượng gợi ý có mục đích, nơi lưu trữ và chu trình xử lý riêng.
- Bộ nhớ đệm chưa sẵn sàng được phục vụ bằng xu hướng hoặc sản phẩm hợp lệ trong danh mục, đồng thời yêu cầu tính nền khi phù hợp.

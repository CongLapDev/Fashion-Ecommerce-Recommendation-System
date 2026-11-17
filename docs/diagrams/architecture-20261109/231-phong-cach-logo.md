# Trang kiến trúc tổng thể — bản duyệt phong cách 13/11/2026

Bản chỉnh tiếp theo: bốn nhóm giao diện/người dùng, ứng dụng, dịch vụ ngoài và dữ liệu/thông điệp được bao bằng **khung nét liền**. Thành phần là con của khung tương ứng để có thể di chuyển cùng nhóm. Giữ 17 quan hệ; ưu tiên đường thẳng/xiên, chỉ sử dụng một điểm bẻ khi cần tránh thành phần khác. Bỏ lối định tuyến nhiều góc chạy vòng giữa các biểu tượng.

Mở trang **2.3.1 Kiến trúc tổng thể** trong `00-kien-truc-he-thong.drawio`, hoặc mở riêng `231-overall.drawio`. Chỉ trang này được thiết kế lại; bảy trang còn lại giữ nguyên nội dung và hình học.

Logo công nghệ là SVG nhúng trực tiếp trong XML, không phụ thuộc kết nối mạng khi mở hình. Các logo là đối tượng ảnh riêng; tên, mô tả, khung và 17 đường trao đổi là đối tượng Draw.io chỉnh sửa được. Khung ứng dụng thể hiện cùng một tiến trình, không biểu diễn các module như microservice. Logo Spring đại diện ứng dụng Spring Boot; các biểu tượng người dùng, trình duyệt, module và bộ nhận sự kiện là ký hiệu chức năng tự dựng bằng SVG.

## Nguồn tài nguyên

- React, Spring, PostgreSQL, Redis, RabbitMQ, Google: [Devicon](https://github.com/devicons/devicon), giữ nguyên hình nhận diện của thư viện.
- Cloudinary và Brevo: [Simple Icons](https://github.com/simple-icons/simple-icons), sử dụng ký hiệu vector và màu nhận diện trong sơ đồ.
- ZaloPay: [Trang hướng dẫn sử dụng thương hiệu chính thức](https://zalopay.vn/huong-dan-su-dung-thuong-hieu), sử dụng [logo SVG trên website chính thức](https://simg.zalopay.com.vn/zlp-website/assets/new_logo_6c5db2d21b.svg).
- [Danh sách URL và file tài nguyên](assets/sources.json) ghi từng nguồn tải. Các thương hiệu thuộc chủ sở hữu tương ứng.

## Kiểm tra và phạm vi

Kiểm tra XML, ID, tham chiếu đầu nối, logo nhúng và đường không đi xuyên logo hoặc chữ của thành phần khác. So sánh bảy trang còn lại trong file tổng và bảy file riêng trước/sau. Bản trước chỉnh và ảnh kiểm tra nội bộ nằm trong `backups/architecture-logo-20261113/`; không xuất thêm bộ hình để chèn báo cáo trong lượt này, không sửa Word hoặc mã ứng dụng.

Đây là bản duyệt phong cách, chưa thử nhập/xuất trực tiếp bằng giao diện Draw.io. Bộ tạo cũ `tools/build_architecture_drawio.py` vẫn chứa phong cách cũ; không chạy lại toàn bộ để tránh ghi đè trang đang duyệt. Script riêng cho trang này là `tools/redesign_architecture_overview.py`.

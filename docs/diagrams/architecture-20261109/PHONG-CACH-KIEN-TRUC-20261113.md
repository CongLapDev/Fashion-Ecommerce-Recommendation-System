# Bộ kiến trúc — phong cách logo và đường nối trực tiếp

Mở `00-kien-truc-he-thong.drawio` từ thiết bị để nhập lại cả 8 trang. Tên trang và tên file riêng được giữ nguyên. Trang 2.3.1 giữ đúng bản đã duyệt; bảy trang còn lại được bố trí theo cùng phong cách.

- Công nghệ có logo nhận diện: Spring, React, PostgreSQL, Redis, RabbitMQ, Google, Cloudinary, ZaloPay và Brevo ở các vị trí phù hợp.
- Thành phần nghiệp vụ dùng biểu tượng chức năng như tài khoản, giỏ hàng, đơn hàng, kho, đánh giá, gợi ý, thông báo, exchange, queue, token và phân quyền; không gán nhầm logo công nghệ cho nghiệp vụ.
- Khung nhóm là nét liền; các thành phần con được nhóm bên trong để di chuyển cùng khung. Chữ, nhãn, đường và biểu tượng vẫn chỉnh sửa riêng được.
- Ưu tiên nối thẳng hoặc xiên; các đoạn bẻ chỉ tránh thành phần khác hoặc thể hiện vòng thử lại. Không dùng bộ định tuyến trực giao chạy vòng qua nhiều hành lang.
- Quan hệ đồng bộ, hợp đồng liên module và sự kiện bất đồng bộ được giữ theo thiết kế. Đường đứt ở trang phối hợp module biểu thị hợp đồng và không tự mang nghĩa bất đồng bộ; chú giải ghi riêng theo trang.
- Toàn bộ SVG được nhúng trong XML. Không cần tải logo từ mạng khi mở file. Nguồn logo ghi ở [tài liệu trang tổng thể](231-phong-cach-logo.md) và [danh sách tài nguyên](assets/sources.json); biểu tượng chức năng được dựng bằng SVG trong script.

## Danh mục

| Trang | Nội dung |
|---|---|
| 2.3.1 | Kiến trúc tổng thể |
| 2.3.2a | Bản đồ module |
| 2.3.2b | Phối hợp liên module |
| 2.3.3 | Cấu trúc và xử lý REST API |
| 2.3.4a | Định tuyến sự kiện RabbitMQ |
| 2.3.4b | Sau commit, retry và DLQ |
| 2.3.5a | Xác thực và vòng đời token |
| 2.3.5b | Các lớp kiểm soát truy cập |

## Kiểm tra và tái tạo

Script `tools/redesign_architecture_package.py` dựng lại bảy trang và giữ nguyên trang tổng thể hiện tại. Các file riêng khớp trang tương ứng trong file tổng hợp. Kiểm tra ID, đầu nối, logo nhúng, đường không xuyên thành phần khác, không chạy trùng đoạn; các sơ đồ ngoài bộ kiến trúc được bảo vệ bằng hash. Kết quả: `validation-logo-20261113.json`.

Bản trước chỉnh được lưu trong `backups/architecture-package-20261113/before-package.zip`. Ảnh rà soát nội bộ nằm cùng thư mục; không sinh bộ ảnh báo cáo mới. Không sửa Word, mã ứng dụng hay cấu hình triển khai trong lần chỉnh hình này. Chưa kiểm tra import/export bằng giao diện Draw.io trực tiếp.

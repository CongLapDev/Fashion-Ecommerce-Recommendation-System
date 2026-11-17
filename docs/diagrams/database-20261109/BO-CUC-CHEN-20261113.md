# ER Chen — bố cục cho báo cáo, ngày 13/11/2026

Mở lại `00-thiet-ke-co-so-du-lieu.drawio` từ thiết bị để nhận đủ 17 trang. Các trang thực thể dùng ký pháp Chen: thực thể hình chữ nhật, quan hệ hình thoi, thuộc tính hình elip với định danh gạch chân. Thuộc tính tỏa quanh thực thể; đường nối không mang mũi tên luồng xử lý. Chỉ bẻ ngắn khi cần tránh hình khác, không đi dây qua hành lang dài.

## Năm hình dùng trong báo cáo

| Phần | Trang trong file tổng hợp | File riêng |
|---|---|---|
| 2.4.2a — Tổng quan | Tổng quát · ER Chen | 240a-overall-chen.drawio |
| 2.4.2b — Sản phẩm và tồn kho | Sản phẩm và tồn kho | 242b-catalog.drawio |
| 2.4.2c — Giao dịch và sau mua | Đơn hàng, thanh toán và trả hàng · Báo cáo | 242g-order-payment-return.drawio |
| 2.4.2d — Hành vi và hồ sơ gợi ý | Hành vi và hồ sơ gợi ý | 242e-behavior.drawio |
| 2.4.4 — Lưu trữ hành vi | 2.4.4 Lưu trữ dữ liệu hành vi | 244-behavior-storage.drawio |

Mục 2.4.1 dùng bảng thực thể/quan hệ và phần diễn giải; không cần chèn lại hình tổng quan nếu đã đặt ở 2.4.2a. Mục 2.4.3 dùng từ điển bảng dữ liệu; không phải thu nhỏ toàn bộ cột lên hình Chen.

## Phạm vi và mức chi tiết

- Hình tổng quan chọn 12 thực thể cốt lõi, kèm 40 thuộc tính tiêu biểu dạng elip; mỗi thực thể có thuộc tính định danh gạch chân. Các trang phân hệ chọn các thuộc tính nghiệp vụ và quan hệ cần diễn giải; không tuyên bố thay thế lược đồ vật lý đầy đủ.
- Bản đồ đầy đủ 38 bảng, sáu trang bảng vật lý, từ điển dữ liệu, SQL/migration và hình lưu trữ hành vi không bị thay đổi. Các bảng hỗ trợ hoặc dữ liệu tương thích cũ không xuất hiện trên hình báo cáo vẫn còn trong các trang đầy đủ.
- Tám trang Chen cũ được bố trí lại và thêm một trang giao dịch kết hợp. Thuộc tính và thực thể cùng nằm trong nhóm native để có thể di chuyển cùng nhau trong Draw.io.
- Lực lượng được suy từ FK, tính bắt buộc và UNIQUE trong lược đồ. `N` là phía nhiều, không yêu cầu mọi bản ghi cha luôn có con. Quan hệ nhiều–nhiều ánh xạ về bảng nối, có thông tin đối chiếu trong XML.
- Đặc biệt, `payment_transactions.order_id` có UNIQUE trong lược đồ hiện tại: mỗi đơn có tối đa một bản ghi giao dịch thanh toán ở bảng này. Đoạn báo cáo trước ghi một–nhiều cần điều chỉnh thành **một–không hoặc một**; không đổi dữ liệu chỉ để khớp mô tả cũ.
- Trang hành vi thể hiện `user_events.user_id` có thể rỗng; Guest có thể được nhận diện bằng phiên. Bảng telemetry tự liên kết theo khóa ghép, không thêm khóa ngoại sản phẩm không có trong SQL.

## Kiểm tra

Kiểm tra tên bảng/cột, nguồn quan hệ, 24 hash migration, tham chiếu XML, hình không chồng, đường không xuyên hình và sự khớp giữa file tổng với file riêng. Các sơ đồ ngoài bộ cơ sở dữ liệu được bảo vệ bằng hash. Bản trước chỉnh lưu tại `backups/database-chen-20261113/before-database-package.zip`; ảnh QA nội bộ nằm cùng thư mục. Không sửa Word, Java hoặc database.

Script riêng là `tools/redesign_database_chen.py`. Không chạy bộ tạo cơ sở dữ liệu cũ để tránh ghi đè bố cục đang duyệt. Chưa kiểm tra nhập/xuất trên giao diện Draw.io trong lượt này.

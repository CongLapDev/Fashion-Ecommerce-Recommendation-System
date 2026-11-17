# Các biểu đồ nghiệp vụ của Chương 2

Thư mục này gồm 11 bản vẽ Draw.io có thể sửa từng hình và từng đường nối. Tệp SVG trong `preview/` phục vụ xem nhanh. Khi đưa vào báo cáo, nhập tệp `.drawio` trên diagrams.net rồi xuất SVG hoặc PDF; tên hình đặt bằng chú thích của Word bên ngoài bản vẽ.

| Mục báo cáo | Tệp | Nội dung |
|---|---|---|
| 2.2.3 | `223-usecase-overall.drawio` | Tác nhân và các nhóm mục tiêu sử dụng hệ thống |
| 2.2.4 | `224-usecase-account.drawio` | Đăng ký, xác thực, phiên và tài khoản |
| 2.2.4 | `224-usecase-shopping.drawio` | Tra cứu, giỏ hàng, yêu thích và gợi ý |
| 2.2.4 | `224-usecase-orders.drawio` | Đặt hàng, thanh toán, theo dõi và sau mua |
| 2.2.4 | `224-usecase-admin.drawio` | Các mục tiêu quản trị cửa hàng |
| 2.2.5 | `225-activity-checkout.drawio` | Đặt hàng; nhánh COD và khởi tạo thanh toán trực tuyến |
| 2.2.5 | `225-activity-fulfillment.drawio` | Xử lý, hủy và ghi nhận giao hàng |
| 2.2.5 | `225-activity-return.drawio` | Yêu cầu và xét duyệt trả toàn bộ đơn |
| 2.2.6 | `226-sequence-login.drawio` | Đăng nhập và hai kết quả kiểm soát truy cập |
| 2.2.6 | `226-sequence-checkout.drawio` | Luồng chính đặt hàng và thanh toán ZaloPay |
| 2.2.6 | `226-sequence-return.drawio` | Luồng chính chấp nhận trả hàng |

Mã UC01–UC35 theo danh mục ca sử dụng hiện hành. Các hình chi tiết ghi trực tiếp UC01–UC20 và UC23–UC33. UC21 (hành vi), UC22 (lượt hiển thị và nhấp), UC34 (thư và thông báo) và UC35 (tác vụ tự động) được trình bày như các cơ chế hỗ trợ ở phần kiến trúc và hệ thống gợi ý, tránh biến hoạt động nội bộ thành mục tiêu của khách hàng. Mục xem lại sản phẩm đã xem và thông báo công việc giữ tên nghiệp vụ, không tự cấp mã UC mới.

Quan hệ `include` chỉ dùng cho kiểm tra bắt buộc khi đặt hàng. Kiểm tra mã giảm giá là phần tùy chọn, dùng `extend` hướng vào cả hai ca đặt hàng. Liên kết tác nhân là đường không mũi tên. Quan hệ phụ thuộc là đường đứt và mũi tên mở. Các nhánh hoạt động có điều kiện và điểm hợp nhất trước khi đi tiếp.

Trình tự đăng nhập mô tả đường đăng nhập bằng mật khẩu; đăng nhập Google là lựa chọn của UC03 ở hình tài khoản. Trình tự đặt hàng và chấp nhận trả hàng tập trung vào luồng thành công; các nhánh khởi tạo thất bại, hủy, hồ sơ không hợp lệ và từ chối được thể hiện trong biểu đồ hoạt động. Nhánh `alt` ở kiểm soát truy cập tách rõ đủ điều kiện và bị từ chối.

Thanh toán, trạng thái đơn và trạng thái trả hàng được tách biệt. Luồng khởi tạo thanh toán diễn ra sau giao dịch tạo đơn; có giao dịch cục bộ riêng để ghi nhận thanh toán. Chấp nhận trả hàng cập nhật hồ sơ, đơn, kho và lượt dùng mã trong cùng giao dịch, giữ nguyên trạng thái đã thanh toán. Bản vẽ không mô tả một lệnh hoàn tiền ZaloPay tự động. Thao tác nhận hàng và kiểm tra thực tế ở biểu đồ trả hàng là công việc nghiệp vụ của quản trị viên.

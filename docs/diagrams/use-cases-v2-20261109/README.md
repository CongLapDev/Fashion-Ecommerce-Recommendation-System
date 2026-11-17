# Use Case HCL Fashion — rà soát 12/11/2026

[Mở file tổng hợp đã sửa](00-use-cases-v2.drawio). Tệp giữ nguyên đường dẫn, hiện có **15 trang**: tổng quát, hai phân hệ, 11 trang chi tiết đã rà soát và một trang gợi ý sản phẩm bổ sung. Chỉ xuất XML Draw.io; không tạo bộ ảnh mới. Các hình ellipse, actor, đường và nhãn quan hệ đều chỉnh sửa được.

## Danh mục

| Trang | Tệp | include | extend |
|---|---|---:|---:|
| Use Case tổng quát | [01-overall.drawio](01-overall.drawio) | 5 | 9 |
| Phân hệ Customer | [01a-customer-subsystem.drawio](01a-customer-subsystem.drawio) | 2 | 8 |
| Phân hệ Admin | [01b-admin-subsystem.drawio](01b-admin-subsystem.drawio) | 2 | 6 |
| Tra cứu và khám phá sản phẩm | [02-public.drawio](02-public.drawio) | 0 | 5 |
| Đăng ký, đăng nhập và khôi phục tài khoản | [03-authentication.drawio](03-authentication.drawio) | 11 | 2 |
| Hồ sơ, địa chỉ và bảo mật tài khoản | [04-account.drawio](04-account.drawio) | 5 | 6 |
| Giỏ hàng và sản phẩm yêu thích | [05-cart-wishlist.drawio](05-cart-wishlist.drawio) | 4 | 3 |
| Đặt hàng và thanh toán | [06-checkout.drawio](06-checkout.drawio) | 10 | 1 |
| Theo dõi đơn hàng và sau mua | [07-order-after-sale.drawio](07-order-after-sale.drawio) | 7 | 4 |
| Quản trị sản phẩm, biến thể và ảnh | [08-admin-catalog.drawio](08-admin-catalog.drawio) | 3 | 6 |
| Tồn kho và mã giảm giá | [09-admin-stock-coupon.drawio](09-admin-stock-coupon.drawio) | 3 | 5 |
| Xử lý đơn hàng và quyết định trả hàng | [10-admin-order-return.drawio](10-admin-order-return.drawio) | 9 | 9 |
| Người dùng, kiểm duyệt và thông báo | [11-admin-user-review.drawio](11-admin-user-review.drawio) | 5 | 8 |
| Báo cáo kinh doanh và quản trị gợi ý | [12-admin-reports.drawio](12-admin-reports.drawio) | 3 | 4 |
| Gợi ý sản phẩm theo người dùng và ngữ cảnh | [13-recommendation.drawio](13-recommendation.drawio) | 4 | 3 |

## Bố cục và đường nối

Các trang dùng bố cục tỏa từ tác nhân: ưu tiên nối thẳng hoặc chéo đến từng Use Case. Các hành vi liên quan được đặt gần nhau; chỉ uốn ngắn khi cần tránh hình. Đường có thể giao nhau nhưng không chạy trùng thành bó hoặc đi xuyên qua một Use Case khác. Nhãn include/extend gắn với đường tương ứng và có thể kéo riêng trong Draw.io. Nội dung nghiệp vụ, điều kiện và chiều quan hệ được giữ nguyên trong lần chỉnh bố cục này.

## Ký pháp và phạm vi

- Actor ngoài ranh giới; Use Case bên trong; association là nét liền không mũi tên. Bảy tác nhân tổng quát gồm Guest, Customer, Admin, Google, ZaloPay, dịch vụ email và dịch vụ lưu trữ ảnh. Không gộp thư/ảnh thành một tác nhân. PostgreSQL, Redis, RabbitMQ và thuật toán nội bộ không phải tác nhân ngoài của bộ Use Case này.
- «include»: mũi tên từ ca cơ sở đến hành vi bắt buộc trong luồng thành công. «extend»: mũi tên từ ca bổ sung về ca cơ sở; luôn ghi điều kiện, lưu extension point trong XML và bảng giải thích. Không nối CRUD bằng include với nghĩa mọi lần quản lý phải thêm/sửa/xóa đủ.
- Customer → Guest: kế thừa các khả năng truy cập công khai. Guest ở đây là vai trò truy cập cơ sở; đăng ký/đăng nhập vẫn có tiền điều kiện chưa có phiên phù hợp. Quan hệ này không phải chuyển trạng thái tài khoản và không buộc Customer đăng ký lại. Không thêm kế thừa Admin → Customer vì cohort telemetry loại Admin; Admin được nối riêng đến các chức năng dùng chung khi cần.
- Đăng nhập bằng mật khẩu/Google và đặt hàng COD/ZaloPay là chuyên biệt hóa. Luồng xác minh email không được include vào đăng ký vì diễn ra sau đó. Không nối mọi nghiệp vụ đến đăng nhập: phiên và quyền hợp lệ là tiền điều kiện.
- Quản trị dùng “ngừng hẳn/ngừng biến thể” theo ngữ nghĩa endpoint thực tế, không gọi là xóa cứng tùy ý. Chấp nhận trả hoàn hàng/lượt mã theo điều kiện, không có Use Case tự động hoàn tiền khi chưa triển khai.
- Yêu cầu email có thể được xử lý bất đồng bộ; include biểu diễn việc tạo yêu cầu trong luồng hợp lệ, không chứng nhận thư đã đến hộp thư. Hợp nhất Guest là nhánh sau xác thực theo khả năng, lỗi nhánh không làm đăng nhập trở thành thất bại.
- Các thao tác mở chi tiết/chỉnh sửa dùng extend theo extension point khi đang xem đối tượng, tương tự Report3. Chúng không mô tả mũi tên điều hướng bắt buộc và vẫn có thể có đường truy cập trực tiếp.
- Trên trang gợi ý, Guest/Customer dùng nguồn phù hợp dữ liệu; ghi telemetry chỉ liên kết Customer, có guard loại Admin. Không có dịch vụ AI ngoài hoặc mô hình học máy được huấn luyện trong bộ này.

## Đối chiếu mẫu và nguồn

Report3_Software Requirement Specification.pdf: mục 1.3.3, trang PDF 13–17 (Figure 6–10); học cách phân hệ, kế thừa và thể hiện hành vi bổ sung. Các đường nét/chiều mũi tên trong mẫu vẫn được đối chiếu với UML trước khi áp dụng; không sao chép chức năng hệ thống quản lý tài liệu.
[Visual Paradigm — UML Use Case Diagram Notations Guide](https://www.visual-paradigm.com/support/documents/vpuserguide/94/2575/84257_usecasediagr.html): khái niệm actor, include, extend và generalization.
[OMG — UML 2.5.1](https://www.omg.org/spec/UML/2.5.1): nguồn tiêu chuẩn. Các cấu trúc nghiệp vụ đối chiếu Java hiện tại, không suy từ sơ đồ cũ.

## Tệp đi kèm

[Rà soát từng trang và giải thích quan hệ](RA-SOAT-USE-CASE.md) · [Tác nhân cho báo cáo](2.1.2-tac-nhan-de-xuat.md) · [Quan hệ có điều kiện/lý do](relationships.json) · [Ánh xạ nguồn](use-case-mapping.csv) · [Kiểm tra](validation.json).

Không sửa Word để tránh ghi đè phần sinh viên đang biên tập. Không thay các bộ ngữ cảnh, phân rã, hoạt động/trình tự, kiến trúc, dữ liệu hoặc giao diện. Thư mục preview cũ và ZIP ngày 09/11 là bản cũ, không đại diện XML vừa sửa; xuất lại trực tiếp từ file tổng hợp hiện tại. Kiểm tra hình học không thay thao tác import/export thật trên web.

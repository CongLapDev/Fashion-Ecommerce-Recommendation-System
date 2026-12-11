# DFD mức đỉnh — bản import duyệt

File cần mở: **[2.2.1-dfd-muc-dinh.drawio](2.2.1-dfd-muc-dinh.drawio)**. Một trang, toàn bộ hình và chữ là đối tượng Draw.io chỉnh sửa được. Không dùng ảnh nền, logo hoặc nguồn ảnh bên ngoài.

## Nội dung hình

Bảy tiến trình: quản lý tài khoản; quản lý và tra cứu sản phẩm; quản lý giỏ hàng và đặt hàng; xử lý thanh toán; quản lý đơn hàng và sau mua; xử lý gợi ý sản phẩm; tư vấn mua sắm bằng hội thoại.

Chín kho logic:

| Mã | Nội dung |
|---|---|
| D1 | Tài khoản và quyền truy cập |
| D2 | Sản phẩm và tồn kho |
| D3 | Giỏ hàng và yêu thích |
| D4 | Đơn hàng và thanh toán |
| D5 | Lịch sử hành vi người dùng |
| D6 | Hồ sơ sở thích và đo lường gợi ý |
| D7 | Trả hàng và đánh giá, gồm dữ liệu biên nhận liên quan |
| D8 | Mã giảm giá |
| D9 | Phiên tư vấn có thời hạn |

Đây là các nhóm dữ liệu logic, không ánh xạ một-một với bảng hoặc máy chủ cơ sở dữ liệu. D3 có thể bao gồm dữ liệu giỏ cục bộ và dữ liệu tài khoản; không có nghĩa Guest được đọc kho tài khoản. Thông báo và báo cáo là các đầu ra tổng hợp ở mức đỉnh, chưa phân rã thành tiến trình con.

## Cách đọc và lựa chọn bố cục

- Tiến trình hình bầu dục; tác nhân hình chữ nhật; kho là hai đường song song. Mỗi mũi tên một chiều có tên dữ liệu riêng, không dùng nhãn thao tác màn hình làm luồng điều khiển.
- E1 là nhóm người mua ở khu công khai, gồm Guest/Customer; E2 giới hạn khách đã đăng nhập cho thanh toán và sau mua; E3 là Admin. E2 là phạm vi con của nhóm người mua, không phải vai trò mới bên cạnh Customer. Luồng đặt đơn trong 3.0 vẫn yêu cầu đăng nhập.
- Các bản vẽ lặp cùng mã E/D chỉ là một tác nhân/kho được đặt lại gần tiến trình. Cách này rút ngắn đường nối và tránh gom nhiều dây vào một đầu mối. Không được đếm các bản lặp thành nhiều kho độc lập.
- Những liên hệ chính giữa tiến trình vẫn nối trực tiếp: 1.0 → 3.0; 3.0 → 4.0 → 5.0 → 6.0; 2.0 → 6.0. Những liên hệ còn lại có thể thông qua kho chung đã được lặp ký hiệu.
- Tách luồng đọc/ghi, đầu vào/đầu ra thành hai đường thẳng song song với các cổng khác nhau. Không dùng đường bus gom dây, đường tự động orthogonal hoặc đường chạy xuyên khối.
- Không đưa REST API, JWT, RabbitMQ, Redis hoặc thuật toán cụ thể thành các tác nhân/tiến trình kỹ thuật trong hình nghiệp vụ này.
- Duyệt trả hàng dẫn đến dữ liệu hoàn kho/lượt mã; hình không ngụ ý đã có API hoàn tiền tự động.

Tên “DFD mức đỉnh” được giữ theo yêu cầu giảng viên. Cách đánh số level 0/level 1 khác nhau giữa các tài liệu; phần chú thích báo cáo nên nói đây là bước phân rã tiến trình hệ thống của biểu đồ ngữ cảnh thành bảy tiến trình chính.

## Nguồn tham khảo đã đọc ngày 19/11/2026

1. TTnguyen — **Sơ đồ luồng dữ liệu mức đỉnh DFD – Quản lý bán hàng**: https://ttnguyen.net/so-do-luong-du-lieu-dfd/
   - Tham khảo ký pháp tiến trình bầu dục, kho hai đường song song, tác nhân chữ nhật; quy tắc tên luồng và việc lặp tác nhân/kho để trình bày.
   - Không sao chép nghiệp vụ nhà cung cấp/trung tâm thương mại của bài mẫu vào dự án.
2. draw.io — **Data flow diagrams (DFDs)**: https://www.drawio.com/docs/diagram-types/data-flow-diagrams/
   - Đối chiếu thành phần của DFD và phân biệt luồng dữ liệu với luồng điều khiển; dùng các đối tượng native chỉnh sửa được.

## Đối chiếu trong mã nguồn

Các đường dẫn tính từ thư mục gốc dự án:

- `backend/src/main/java/com/conglapdev/fashionecommerce/auth/service/AuthService.java`: tài khoản và xác thực.
- `backend/src/main/java/com/conglapdev/fashionecommerce/shared/config/SecurityConfig.java`: phạm vi công khai/đăng nhập/quản trị.
- `backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderCheckoutTransaction.java`: dữ liệu giỏ, địa chỉ, snapshot, giá, giữ kho và mã giảm giá.
- `backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderService.java`: trạng thái đơn và kết quả thanh toán.
- `backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderReturnService.java`: trả hàng, hoàn kho và hoàn lượt mã.
- `backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/RecommendationServingService.java`: ngữ cảnh, nguồn gợi ý, sản phẩm và khả năng mua.
- `backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/consumer/RecommendationEventConsumer.java`: mua/đánh giá hợp lệ từ nghiệp vụ.

Biểu đồ ngữ cảnh đã có: `docs/diagrams/chapter-2/analysis/2.2.1-context.drawio`. DFD mới giữ các nhóm giao tiếp người mua, Admin, Google, ZaloPay, thư và Cloudinary; chỉ gom Guest/Customer thành nhóm người mua ở các phần dùng chung. Không sửa hoặc ghi đè hình ngữ cảnh cũ.

## Kiểm tra

- `validation.json`: số tiến trình, kho logic, các kiểm tra hình học; không có đường nối xuyên khối, nhãn đè khối hoặc nhãn chồng nhau.
- `data-flows.json`: danh sách có hướng của từng luồng để rà nội dung.
- Script tạo và kiểm tra: `tools/build_dfd_level_top.py`.
- Preview nội bộ nằm trong `backups/dfd-20261119/`; không cần dùng preview để import. File Draw.io mới là bản gốc chỉnh sửa được.

## Import

Trong diagrams.net: **File → Open From → Device**, chọn file `.drawio` ở trên. Nếu đưa vào tài liệu đang mở, dùng **File → Import From → Device**. Duyệt bố cục trước khi quyết định chèn vào báo cáo; các hình cũ và file Word chưa bị sửa.

## Bổ sung ngày 30/11/2026

Thêm 7.0 – Tư vấn mua sắm, E8 – Gemini và D9 – Phiên tư vấn. Người mua gửi nhu cầu và nhận kết quả; 7.0 đọc D2, đọc/ghi D9 và trao đổi với Gemini. Hai luồng 7.0 ↔ 6.0 phục vụ nhánh khám phá có sử dụng nguồn gợi ý. Không thêm luồng chatbot ghi hàng hóa, tạo đơn hoặc thanh toán. Sáu tiến trình cũ và 58 luồng cũ giữ nguyên. DFD dưới đỉnh chưa cập nhật ở lượt này.

# Bộ sơ đồ Draw.io — Chương 2

Mở [00-chuong-2-tat-ca.drawio](00-chuong-2-tat-ca.drawio) để có toàn bộ **34 trang sơ đồ chỉnh sửa được**, sắp theo mục lục báo cáo. Hoặc mở từng nhóm: [2.2 Phân tích](2.2-phan-tich.drawio), [2.3 Kiến trúc](2.3-kien-truc.drawio), [2.4 Dữ liệu](2.4-du-lieu.drawio), [2.5 Gợi ý](2.5-goi-y.drawio).

Trên app.diagrams.net, chọn **File → Open from → Device**, mở tệp `.drawio`, rồi chọn trang ở thanh dưới. Không cần dán mã XML và không cần plugin. Mỗi nút, chữ, bảng và đường nối là đối tượng Draw.io; không phải ảnh chụp đặt trên canvas.

Khi đưa vào Word: chọn **File → Export as → SVG**, chọn trang hiện tại, bật **Crop**, giữ nền trắng. Dùng PNG với độ phóng đại 3× nếu bản Word không hỗ trợ SVG. Đặt tên hình/chú thích trong Word. Các hình rộng như phân rã và ERD nên nằm trên trang ngang; giữ đúng ba sơ đồ phân rã, không tách thành nhiều trang A4 nhỏ. Tệp có khổ canvas theo nội dung; khung giấy A4 trong trình soạn thảo không phải ranh giới cắt hình.

Các sơ đồ dùng Arial, chữ tối trên ba mức xanh sáng. Không có tiêu đề toàn hình, bảng chú giải hay chân trang trong canvas; tên trang chỉ dùng điều hướng. Tên phân hệ, vùng xử lý và bảng là nội dung mô hình nên vẫn giữ.

## Đối chiếu mục lục

| Mục | Nội dung | Tệp nguồn / tài liệu |
|---|---|---|
| 2.1.1 | Mô tả bài toán | [Bảng yêu cầu và nguồn đối chiếu](requirements/README.md) |
| 2.1.2 | Tác nhân và chức năng | [Bảng yêu cầu và nguồn đối chiếu](requirements/README.md) |
| 2.1.3 | Yêu cầu chức năng | [Bảng yêu cầu và nguồn đối chiếu](requirements/README.md) |
| 2.1.4 | Yêu cầu phi chức năng | [Bảng yêu cầu và nguồn đối chiếu](requirements/README.md) |
| 2.2.1 | Ngữ cảnh hệ thống | [2.2.1 Ngữ cảnh hệ thống](analysis/2.2.1-context.drawio) |
| 2.2.2 | Phân rã chức năng | [2.2.2a Phân rã tổng quát](analysis/2.2.2a-functional-overview.drawio)<br>[2.2.2b Phân hệ người dùng](analysis/2.2.2b-functional-storefront.drawio)<br>[2.2.2c Phân hệ quản trị](analysis/2.2.2c-functional-admin.drawio) |
| 2.2.3 | Use Case tổng quát | [2.2.3. Ca sử dụng tổng quát](business/223-usecase-overall.drawio) |
| 2.2.4 | Use Case chi tiết | [2.2.4. Xác thực và tài khoản](business/224-usecase-account.drawio)<br>[2.2.4. Tra cứu và mua sắm](business/224-usecase-shopping.drawio)<br>[2.2.4. Đơn hàng và thanh toán](business/224-usecase-orders.drawio)<br>[2.2.4. Quản trị và vận hành](business/224-usecase-admin.drawio) |
| 2.2.5 | Hoạt động | [2.2.5. Đặt hàng và thanh toán](business/225-activity-checkout.drawio)<br>[2.2.5. Xử lý đơn hàng](business/225-activity-fulfillment.drawio)<br>[2.2.5. Yêu cầu và xét duyệt trả hàng](business/225-activity-return.drawio) |
| 2.2.6 | Trình tự | [2.2.6. Đăng nhập và kiểm soát truy cập](business/226-sequence-login.drawio)<br>[2.2.6. Đặt hàng và thanh toán ZaloPay](business/226-sequence-checkout.drawio)<br>[2.2.6. Chấp nhận yêu cầu trả hàng](business/226-sequence-return.drawio) |
| 2.3.1 | Kiến trúc tổng thể | [2.3.1 Kiến trúc tổng thể](architecture-recommendation/231-kien-truc-tong-the.drawio) |
| 2.3.2 | Module chức năng | [2.3.2 Các mô-đun chức năng](architecture-recommendation/232-cac-module.drawio) |
| 2.3.3 | RESTful API | [2.3.3 Thiết kế RESTful API](architecture-recommendation/233-restful-api.drawio) |
| 2.3.4 | Bất đồng bộ với RabbitMQ | [2.3.4 Xử lý bất đồng bộ với RabbitMQ](architecture-recommendation/234-rabbitmq.drawio) |
| 2.3.5 | Xác thực và phân quyền | [2.3.5 Xác thực và phân quyền](architecture-recommendation/235-xac-thuc-phan-quyen.drawio) |
| 2.4.1 | Thực thể và quan hệ | [Các thực thể nghiệp vụ chính](data/01-entity-overview.drawio) |
| 2.4.2 | ERD | [Tài khoản và quyền truy cập](data/02-erd-account.drawio)<br>[Sản phẩm và tồn kho](data/03-erd-catalog.drawio)<br>[Giỏ hàng, đơn hàng và thanh toán](data/04-erd-commerce.drawio)<br>[Giảm giá, trả hàng và đánh giá](data/05-erd-after-sales.drawio)<br>[Hành vi và hồ sơ gợi ý](data/06-erd-personalization.drawio)<br>[Thông báo nghiệp vụ](data/07-erd-notifications.drawio) |
| 2.4.3 | Thiết kế bảng dữ liệu | [Bảng thiết kế 38 bảng](data/table-design.csv), [từ điển dữ liệu](data/data_dictionary.json) |
| 2.4.4 | Lưu trữ hành vi | [2.4.4 Lưu trữ dữ liệu hành vi người dùng](architecture-recommendation/244-luu-tru-hanh-vi.drawio) |
| 2.5.1 | Dữ liệu đầu vào và hành vi | [2.5.1 Dữ liệu đầu vào và hành vi](architecture-recommendation/251-du-lieu-dau-vao.drawio) |
| 2.5.2 | Hồ sơ sở thích | [2.5.2 Hồ sơ sở thích người dùng](architecture-recommendation/252-ho-so-so-thich.drawio) |
| 2.5.3 | Tiêu chí và trọng số | [2.5.3 Tiêu chí và trọng số gợi ý](architecture-recommendation/253-tieu-chi-trong-so.drawio) |
| 2.5.4 | Công thức tính điểm | [2.5.4 Công thức tính điểm và xếp hạng](architecture-recommendation/254-cong-thuc-xep-hang.drawio) |
| 2.5.5 | Tạo danh sách gợi ý | [2.5.5 Quy trình tạo danh sách gợi ý](architecture-recommendation/255-quy-trinh-tao-goi-y.drawio) |
| 2.5.6 | Người dùng mới và khách chưa đăng nhập | [2.5.6 Gợi ý cho người dùng mới và khách](architecture-recommendation/256-nguoi-dung-moi-khach.drawio) |

## Phạm vi và cách đọc

- Phân rã gồm đúng **1 tổng quát + 2 phân hệ**. Use Case chi tiết gồm tài khoản, mua sắm, đặt hàng/sau mua và quản trị. Hoạt động/trình tự tập trung các luồng chính; không vẽ một hình cho mọi endpoint.
- Ngữ cảnh giữ một tiến trình trung tâm, tác nhân/hệ thống ngoài và luồng dữ liệu hai chiều. PostgreSQL, Redis, RabbitMQ là thành phần nội bộ, xuất hiện ở kiến trúc.
- Use Case giữ mã **UC01–UC35**. `include` là xử lý luôn có; `extend` là nhánh tùy điều kiện. Các sơ đồ không thay thế tiền điều kiện và ngoại lệ trong đặc tả.
- ERD vật lý có sáu góc nhìn để bao quát **38 bảng, 309 cột và 52 khóa ngoại**, không phải sáu cơ sở dữ liệu riêng. Bảng rút gọn chỉ có khóa là tham chiếu tới bảng đã mô tả đủ ở trang khác. Mô hình thực thể 2.4.1 thể hiện nghiệp vụ; quan hệ nghiệp vụ nét đứt không khẳng định có FK vật lý. Xem [quy ước dữ liệu](data/notes.md).
- Kiến trúc là ứng dụng nguyên khối theo module. RabbitMQ không được trình bày như cơ chế bảo đảm mọi sự kiện đều được lưu bền; không thêm outbox khi mã nguồn chưa có.
- Phần gợi ý tách năm tiêu chí có trọng số khỏi hệ số giá và điều chỉnh ngữ cảnh. Phân biệt hồ sơ dài hạn, phiên khách, dữ liệu hành vi và thống kê hiển thị/nhấp. Làm mới nền phản ánh cấu hình hiện có, không hàm ý cập nhật đẩy tức thời trên giao diện.
- Phê duyệt trả hàng xử lý trạng thái, tồn kho và lượt mã giảm giá; không thể hiện chuyển tiền hoàn tự động. Xác nhận thanh toán dựa trên dữ liệu được phía máy chủ kiểm tra.

## Nguồn và kiểm tra

Bộ hình đối chiếu mã nguồn trong kho tại ngày 08/11/2026: danh mục Use Case, luồng đơn/thanh toán/trả hàng, cấu hình RabbitMQ/xác thực, migration V1–V24 và các lớp gợi ý hiện hành. [Ghi chú kiến trúc/gợi ý](architecture-recommendation/notes.md), [bằng chứng dữ liệu](data/evidence.md), [kết quả kiểm tra tệp](validation.json).

Đã kiểm tra XML, liên kết nút/đường nối, kích thước canvas, nội dung nguồn nhúng trong SVG, số trang, mã UC và phạm vi bảng/khóa ngoại. Bố cục được kiểm tra qua bản xem trước SVG. Có thử một sơ đồ phân rã bằng công cụ Draw.io kết nối; chưa thao tác xuất toàn bộ 34 trang bằng giao diện web. Người dùng tự mở và xuất bản cuối trên web như yêu cầu.

`preview/` trong từng nhóm là ảnh xem trước, không thay thế nguồn `.drawio`. Các bản PlantUML, Draw.io cũ và những bản thử chia A4 được giữ nguyên ngoài bộ này. Không sửa mã ứng dụng hoặc dữ liệu trong lượt dựng hình.

# DFD mức dưới đỉnh — sáu trang phân rã

**File import:** [2.2.1-dfd-muc-duoi-dinh.drawio](2.2.1-dfd-muc-duoi-dinh.drawio).

File gồm sáu tab riêng, không gộp các nhóm chức năng vào một hình. Toàn bộ tiến trình, kho, tác nhân, chữ và mũi tên là đối tượng native có thể chỉnh sửa trong Draw.io. Không sử dụng hình nền hoặc ảnh bên ngoài.

## Danh sách các trang

| Trang | Các tiến trình con |
|---|---|
| 1. Tài khoản và quyền truy cập | 1.1 Tiếp nhận đăng ký, hồ sơ và khôi phục; 1.2 Xác minh danh tính và cấp phiên; 1.3 Xử lý thư xác minh và khôi phục; 1.4 Quản lý tài khoản và quyền |
| 2. Sản phẩm, hình ảnh và tồn kho | 2.1 Tra cứu sản phẩm; 2.2 Quản lý danh mục, sản phẩm và biến thể; 2.3 Quản lý hình ảnh; 2.4 Tra cứu và điều chỉnh tồn kho |
| 3. Giỏ hàng và đặt hàng | 3.1 Quản lý giỏ và yêu thích; 3.2 Kiểm tra điều kiện đặt hàng; 3.3 Giữ hàng và xác định ưu đãi; 3.4 Lập đơn và thông báo |
| 4. Thanh toán và xác minh kết quả | 4.1 Khởi tạo giao dịch; 4.2 Xác minh phản hồi; 4.3 Tiếp tục thanh toán và tra soát; 4.4 Ghi nhận và cung cấp kết quả |
| 5. Đơn hàng, trả hàng và đánh giá | 5.1 Tiếp nhận và tra cứu; 5.2 Xử lý trạng thái/hủy; 5.3 Tiếp nhận/xét duyệt trả; 5.4 Ghi nhận/kiểm duyệt đánh giá; 5.5 Tổng hợp kết quả, báo cáo và thông báo |
| 6. Hành vi, hồ sơ và danh sách gợi ý | 6.1 Kiểm tra hành vi; 6.2 Tổng hợp hồ sơ; 6.3 Chấm ứng viên; 6.4 Lọc và xếp hạng theo ngữ cảnh; 6.5 Ghi nhận hiển thị/nhấp; 6.6 Tổng hợp chỉ số |

## Quan hệ với hình mức đỉnh

- Hình mức đỉnh cũ được giữ nguyên tại `2.2.1-dfd-muc-dinh.drawio`.
- Trang số n phân rã tiến trình n.0 thành n.1, n.2,... Không gọi các trang này là sáu hình “mức đỉnh”.
- Một luồng tổng hợp ở hình cha có thể được tách thành các thành phần khi đi vào nhiều tiến trình con. Ví dụ, đầu vào của 6.0 gồm hành vi, ngữ cảnh và tương tác hiển thị: được tách tương ứng đến 6.1, 6.4 và 6.5. Đầu vào của 5.0 được tách theo tra cứu, hủy, trả và đánh giá.
- Luồng thanh toán phân biệt yêu cầu khởi tạo, callback và tra soát, thay vì coi mọi phản hồi bên ngoài đều là một callback.
- Mã E và D được kế thừa từ hình cha. Kho lặp cùng mã là cùng một kho logic; không phải cơ sở dữ liệu độc lập.
- Hình chữ nhật **nét đứt**, có số tiến trình như “4.0” và dòng “ngoài phạm vi trang”, là tiến trình còn lại của hệ thống nằm ngoài nhóm đang phân rã. Đây không phải tác nhân bên ngoài toàn hệ thống. Mũi tên dữ liệu vẫn là nét liền.
- DFD trình bày biến đổi và trao đổi dữ liệu, không biểu diễn điều kiện rẽ nhánh, thứ tự gọi API hay giao dịch bằng các hình điều khiển.

## Nội dung cần hiểu khi dùng trong báo cáo

- Giỏ Guest và giỏ tài khoản được biểu diễn trong nhóm kho logic D3; đặt đơn vẫn yêu cầu đăng nhập.
- Trả hàng hiện ở mức toàn bộ đơn đã thanh toán, trong bảy ngày từ lần đầu giao thành công. Duyệt trả cập nhật kho/lượt dùng mã và biên nhận; không thể hiện đã hoàn tiền qua ZaloPay.
- Tập ứng viên gợi ý được coi là dữ liệu dẫn xuất của tiến trình tính ứng viên, không thêm Redis thành tác nhân ngoài hoặc một bảng nghiệp vụ gốc.
- Guest có thể nhận nguồn nền và gợi ý theo ngữ cảnh, nhưng chưa có hồ sơ sở thích dài hạn riêng theo tài khoản.
- Đo lường hiển thị/nhấp được tách khỏi thu thập hành vi sở thích. Các đối tượng này có mục tiêu dữ liệu khác nhau.
- Bảng, trạng thái và luồng dữ liệu được trình bày ở mức logic, không phải sơ đồ ánh xạ từng lớp Java hoặc tất cả bảng vật lý.

## Nguồn và đối chiếu

Ký pháp kế thừa từ hai nguồn đã tham khảo khi tạo hình mức đỉnh:

1. TTnguyen: https://ttnguyen.net/so-do-luong-du-lieu-dfd/
2. draw.io: https://www.drawio.com/docs/diagram-types/data-flow-diagrams/

Các tài liệu dùng cách gọi level 0/level 1 không hoàn toàn giống nhau; file dùng tên “mức dưới đỉnh” và đánh số theo tiến trình cha để tránh nhầm.

Đối chiếu nghiệp vụ với `AuthService`, `SecurityConfig`, `OrderCheckoutTransaction`, `OrderService`, `OrderReturnService`, `RecommendationServingService`, `HybridScoring` và các thiết kế hiện hành trong dự án. Không bổ sung luồng hoàn tiền tự động, nhận hàng trả/kiểm định riêng hoặc job RabbitMQ không có trong phạm vi đã xác định.

## Kiểm tra file

- `validation-details.json`: số tiến trình con, số luồng, độ bao phủ giao tiếp cha và các kiểm tra hình học của từng trang.
- `data-flows-details.json`: từng luồng có mã liên hệ với luồng cha; luồng tổng hợp được tách có lưu cả tên luồng cha.
- Kiểm tra tự động xác nhận tất cả giao tiếp của tiến trình cha đều có vị trí tương ứng ở trang con; không thay thế việc rà soát ý nghĩa nghiệp vụ bằng người đọc.
- File mức đỉnh được kiểm tra hash trước/sau để bảo đảm không bị ghi đè. Script cũng đối chiếu tên và đầu nối thực tế trong XML của hình cha trước khi xây dựng.
- Có kiểm tra mỗi tiến trình con có đầu vào và đầu ra; không có đường nối trực tiếp tác nhân–kho hoặc kho–kho, đường xuyên khối, nhãn chồng khối hay nhãn chồng nhãn.
- Preview nội bộ nằm ở `backups/dfd-details-20261119/`; không cần dùng các ảnh preview để import.

## Cách mở

Trong Draw.io: **File → Open From → Device**, chọn `2.2.1-dfd-muc-duoi-dinh.drawio`. Sau khi mở, chọn các tab bên dưới để xem từng nhóm. Đây là file riêng; báo cáo Word và hình mức đỉnh cũ không bị thay đổi.

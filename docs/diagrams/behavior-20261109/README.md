# Biểu đồ hoạt động và trình tự — 2.2.5 / 2.2.6

Hai tệp XML Draw.io độc lập, mỗi tệp có 7 trang:

- [2.2.5 — Biểu đồ hoạt động](2.2.5-bieu-do-hoat-dong.drawio).
- [2.2.6 — Biểu đồ trình tự](2.2.6-bieu-do-trinh-tu.drawio).

Mở trên app.diagrams.net bằng File → Open from → Device. Chọn trang ở thanh bên dưới. Không cần dán mã hoặc chuyển từ PlantUML. Lượt này chỉ sinh mã, không tạo SVG, PNG hoặc PDF.

| Trang | Luồng nghiệp vụ | Mã UC đối chiếu |
|---|---|---|
| 01 | Đăng ký và xác minh email | UC01–UC02 |
| 02 | Đăng nhập và gộp giỏ Guest | UC03, UC10 |
| 03 | Đặt hàng COD hoặc ZaloPay | UC12–UC14 |
| 04 | Xác minh kết quả thanh toán | UC15 |
| 05 | Quản trị viên xử lý đơn hàng | UC27 |
| 06 | Yêu cầu và xét duyệt trả hàng | UC18, UC28 |
| 07 | Nhận danh sách sản phẩm gợi ý | UC20 và bổ sung ngữ cảnh giỏ |

## Phạm vi và quy ước

Các hoạt động đặt trong làn trách nhiệm; trình tự có đường sống đứt nét, thanh thực thi và khung alt/opt/break/ref. Đường tác động đồng bộ dùng mũi tên đặc; phản hồi dùng đường đứt; phát thông điệp bất đồng bộ dùng mũi tên mở. Tên hình đặt trong Word, không có tiêu đề toàn hình hoặc chú giải ngoài nội dung trên canvas. Tên trang dùng để điều hướng. Ba mức xanh sáng, chữ Arial tối. Một số luồng dài cần khổ trang phù hợp khi xuất; toàn bộ đối tượng và chữ đều sửa được.

Sơ đồ mô tả tương tác ở mức dịch vụ nghiệp vụ, không kê mọi lớp, câu SQL hoặc request phụ. Các bước được rút gọn vẫn phải đọc cùng tiền điều kiện/ngoại lệ trong đặc tả Use Case. Dịch vụ xác thực đại diện cả mật khẩu và kiểm tra Google; trang 02 tập trung phần chung và chuyển giỏ sau đăng nhập. Không vẽ kiểm soát quyền của mọi API vào luồng đăng nhập.

- Đăng ký không tự đăng nhập; gửi thư sau commit, qua RabbitMQ. Giao diện không chờ dịch vụ thư hoàn tất để trả thành công đăng ký. Trang hoạt động mô tả hành trình người dùng tiếp tục chờ/mở thư, không khẳng định HTTP đăng ký chặn tới lúc nhận thư. Thư chưa đến có luồng gửi lại ở đặc tả UC02; không thể coi yêu cầu gửi thư là bằng chứng thư đã giao.
- Gán hành vi Guest và gộp giỏ là hai bước khác nhau, độc lập giao dịch đăng nhập. Lỗi gộp không hủy phiên. Số lượng gộp lấy max, không cộng; dòng không hợp lệ có thể bị bỏ qua. Lịch sử xem cục bộ và đổi phiên khi đăng xuất không nằm hết trên hình này.
- Tạo đơn, giữ hàng, dùng mã và làm trống giỏ cùng giao dịch tạo đơn. Khởi tạo thanh toán xảy ra sau đó; lỗi có bù trừ với guard đơn còn PENDING. Hình hoạt động đặt hàng dừng khi có địa chỉ thanh toán; kết quả được mô tả riêng ở trang 04.
- Callback và yêu cầu từ trình duyệt là hai nguồn khác nhau. Callback hợp lệ báo thành công; FAILED/PENDING đến từ tra soát. Callback trả lời ZaloPay; giao diện đọc kết quả bằng yêu cầu riêng. PENDING không phải FAILED. Callback lặp không thực hiện lại tác động nghiệp vụ; SUCCESS không bị hạ thành FAILED.
- Thành công đến sau khi đơn bị hủy giữ đơn CANCELLED. Source hiện đánh dấu payment_status REFUNDED và ghi cảnh báo cần hoàn thủ công; trạng thái đó không chứng minh đã chuyển tiền hoàn. Trang 04 giữ cách diễn giải nghiệp vụ, không thêm lệnh gọi API hoàn tiền.
- Admin chỉ xử lý đơn ZaloPay sau PAID, trừ thao tác hủy được phép. Trạng thái chuyển theo chuỗi hợp lệ; hình hoạt động gộp các bước trung gian. Tiêu thụ tồn/giữ hàng và thu COD diễn ra khi DELIVERED. Lỗi DB hoặc cập nhật kho trong giao dịch phải rollback, không báo thành công.
- Trả toàn bộ đơn: sở hữu, PAID, DELIVERED/COMPLETED, trong 7 ngày từ DELIVERED đầu tiên; thời hạn xét tại lúc gửi, không loại hồ sơ chỉ vì Admin duyệt sau 7 ngày. Nhận/kiểm tra hàng là công việc ngoài hệ thống. Approve hoàn kho và lượt mã cùng giao dịch, giữ PAID; reject không đổi đơn/kho/mã. Cùng quyết định đã ghi được trả lại, không hoàn kho hai lần. Lỗi bất kỳ bước cập nhật phải rollback toàn bộ.
- Gợi ý phân biệt Guest/Customer, tập cá nhân, xu hướng và danh mục dự phòng. Chỉ đề nghị tính nền khi Customer đủ điều kiện; phục vụ không đợi tính xong. Ngữ cảnh PDP/giỏ được biểu diễn ở mức tổng quát: loại toàn bộ sản phẩm giỏ trước chọn top N, lọc đã mua nếu có, còn hàng và đa dạng hóa. Giá/trọng số/công thức, freshness, telemetry và RabbitMQ chi tiết tiếp tục nằm ở 2.3–2.5; không giả mọi lần lấy gợi ý đều tạo một VIEW bền.

## Nguồn đối chiếu và kiểm tra

Danh mục UC: `docs/requirements/07-use-case-catalog.md`; giỏ/gợi ý: `docs/requirements/10-cart-recommendation-upgrade.md`. Mã nguồn: AuthController/AuthService, CartService, OrderCheckoutService/OrderCheckoutTransaction/OrderCompensationService, OrderService/OrderStateMachine, OrderReturnService, PaymentService/PaymentCreationService, PaymentReturnPage và RecommendationServingService cùng nhánh phục vụ giỏ.

[Kết quả kiểm tra](validation.json) ghi XML, ID, đầu nối, kích thước, khả năng đi từ bắt đầu đến các bước và nhánh quyết định. Các tệp Chương 2, Use Case đã rà soát, ngữ cảnh và phân rã được so hash trước/sau và giữ nguyên. Không chạy lại trình xuất bộ Chương 2. Không render ảnh hoặc kiểm tra bằng giao diện web trong lượt này theo yêu cầu người dùng.

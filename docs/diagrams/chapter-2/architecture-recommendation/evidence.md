# Bằng chứng đối chiếu nội dung

Ngày đối chiếu: 08/11/2026. Kiểm tra tĩnh từ tài liệu và mã nguồn hiện tại; không xác nhận bằng chạy ứng dụng, broker hoặc cơ sở dữ liệu.

## Nguồn đối chiếu

- `docs/architecture/03-modular-monolith.md`: cấu trúc nguyên khối phân mô-đun và ranh giới trách nhiệm.
- `docs/architecture/06-security-flow.md`: xác thực, JWT, refresh token, trạng thái tài khoản và quyền.
- `docs/architecture/09-two-tier-recommendation-engine.md`: gợi ý hai tầng, dữ liệu đầu vào, điểm số và luồng phục vụ.
- `backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/PreferenceComputationService.java`: trọng số dài hạn, giảm ảnh hưởng theo ngày và giới hạn số lượng mua.
- `backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/CandidateScoringService.java`: năm tiêu chí và trọng số 30/20/20/15/15.
- `backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/HybridScoring.java`: điều chỉnh giá và ngữ cảnh gần đây.
- `backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/OnlineRanking.java`: trọng số phiên, giảm ảnh hưởng theo phút, mức tương đồng, tăng điểm phiên, phạt đa dạng và thứ tự phân xử.
- `backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/RecommendationServingService.java`: bộ ứng viên, phiên, giỏ hàng, dự phòng và lọc điều kiện.
- `backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/UserFreshnessTracker.java`: ngưỡng hành vi và quyết định làm mới.
- `docs/progress/2026-11-08-recommendation-freshness.md`: cập nhật mặc định làm mới theo hành vi ngày 08/11.
- `backend/src/main/java/com/conglapdev/fashionecommerce/shared/messaging/RabbitMQProducer.java`: phát sau commit và thử phát lại.
- `backend/src/main/java/com/conglapdev/fashionecommerce/shared/config/RabbitMQConfig.java`: exchange, queue, retry consumer và DLQ.
- `backend/src/main/java/com/conglapdev/fashionecommerce/shared/config/SecurityConfig.java`: chính sách truy cập API.
- `backend/src/main/java/com/conglapdev/fashionecommerce/cart/controller/CartController.java`: nhóm tài nguyên giỏ hàng.

## Giá trị được giữ trên sơ đồ

- Dài hạn: xem 1; giỏ 3; yêu thích 4; đánh giá 5; mua 6; số lượng mua giới hạn 3; `exp(-0.01 × ageDays)`.
- Phiên: xem 1; yêu thích 2; giỏ 3; `2^(-ageMinutes/30)`; mức tương đồng 0.5 danh mục + 0.3 thương hiệu + 0.2 giá; hệ số `1 + 0.5T/(T+1)`.
- Điểm nền: `0.30C + 0.20B + 0.20I + 0.15P + 0.15R`; nhân hệ số giá và hệ số ngữ cảnh trước bước phiên/đa dạng.
- Giá: 1.2 trong P25–P75; ngoài khoảng và lệch hơn 50% áp dụng 0.8; còn lại 1; không đủ ba quan sát thì trung tính.
- Đa dạng: 0.75 cho trùng danh mục của hai sản phẩm vừa chọn; 0.75 cho trùng thương hiệu sản phẩm liền trước; đồng thời là 0.5625.
- Bộ ứng viên cá nhân: tối đa 150, TTL 7 giờ; xu hướng TTL 15 phút; phiên tối đa 20 cặp hành vi/sản phẩm, TTL 2 giờ.
- Làm mới theo hành vi bật mặc định: 3 lượt xem mới hoặc 1 thêm giỏ/yêu thích; cooldown 60 giây, mỏng 10 giây; quét chờ 60 giây; ngữ cảnh cấu hình toàn cục trong RAM 5 phút. Lịch định kỳ 6 giờ là tùy chọn và mặc định tắt.
- JWT 15 phút, refresh token 7 ngày; quyền còn phụ thuộc trạng thái tài khoản, phiên bản bảo mật và quyền sở hữu dữ liệu.
- Producer thử tối đa 3 lần. Consumer tối đa 3 lần với backoff 1 giây nhân 2, tối đa 5 giây rồi DLQ. Có cấu hình queue trì hoãn 60 giây nhưng không vẽ thành nhánh bắt buộc cho mọi lỗi listener.

## Kiểm tra bản vẽ

- Sinh thành công 12 tệp `.drawio`, 12 SVG xem trước và danh mục JSON.
- Mỗi tệp được thư viện kiểm tra XML, ID duy nhất, kích thước vùng vẽ và nội dung chữ.
- SVG chứa bản XML Draw.io nhúng và các đối tượng vector để xem nhanh.
- Kiểm tra tất cả đoạn nối ngang/dọc: không có đường nối xuyên qua hộp không phải đầu/cuối của đường đó; bỏ qua khung nhóm và hộp nhãn.
- Xem trực quan ảnh tổng hợp đủ 12 bản: bố cục cân đối, không có tiêu đề hình/chân trang, chữ tối trên nền xanh nhạt.
- Chưa chạy kiểm tra nhập/xuất trong trình duyệt diagrams.net; người dùng sẽ tự nhập và xuất trên web theo yêu cầu.

# Trusted proxy và giới hạn Event API

Biến `TRUSTED_PROXIES` nằm trong [`.env.example`](../../.env.example) ở root,
được đọc tại `backend/src/main/resources/application.yml` (`app.security.trusted-proxies`).
Spring sử dụng file `.env` root; không tạo thêm bản cấu hình backend trùng nguồn.

- Mặc định rỗng: `ClientIpResolver` chỉ dùng IP của kết nối trực tiếp; bỏ qua `X-Forwarded-For`.
- Khi triển khai sau reverse proxy/load balancer, khai báo **IP cụ thể** mà backend nhìn thấy trong `remoteAddr`, phân cách bằng dấu phẩy, ví dụ `TRUSTED_PROXIES=10.0.0.10,10.0.0.11`.
- Implementation hiện tại so khớp IP chính xác, **không hỗ trợ CIDR**. Không dùng `0.0.0.0/0`, wildcard hoặc tin toàn bộ nguồn.
- Chỉ khi peer thuộc allow-list, resolver mới lấy phần tử đầu của `X-Forwarded-For`. Proxy biên phải ghi đè/xóa header do client tự gửi; cấu hình hiện tại không tự xác thực cả chuỗi proxy.
- Firewall phải chặn truy cập trực tiếp backend từ Internet, chỉ cho proxy đã khai báo kết nối. Nếu qua nhiều lớp proxy, cần bảo đảm lớp tin cậy tạo và giữ đúng IP gốc; không sao chép mù header từ client.

Event API có hai giới hạn Redis: identity 60/phút và IP 300/phút. Nếu chưa khai báo proxy,
mọi client phía sau proxy có thể dùng chung quota IP. Session UUID có thể bị bot xoay;
hai quota không thay thế lớp bảo vệ ở biên. Lỗi Redis fail-open là giới hạn đã chốt.

Kiểm tra triển khai: giữ trống allow-list, gửi header IP giả và xác nhận không đổi identity IP;
sau đó cấu hình đúng peer, kiểm tra IP gốc trong log an toàn và thử rate limit.
Không ghi JWT/password hay toàn bộ request payload vào log. `X-Session-Id` phải được phép
trong CORS (backend đã cấu hình), `CORS_ALLOWED_ORIGINS` phải trỏ origin frontend thực tế.

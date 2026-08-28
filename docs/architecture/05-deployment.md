# Kiến trúc Triển khai - Mục tiêu Docker Compose

Đây là mô hình triển khai mục tiêu cho môi trường demo/development trước khi có application code. Docker Compose chạy năm container trên một host và một private bridge network; Cloudinary, Google Identity, ZaloPay Sandbox và **Brevo SMTP** vẫn là các dịch vụ bên ngoài.

## Sơ đồ

Nguồn PlantUML: [`../diagrams/architecture/05-deployment.puml`](../diagrams/architecture/05-deployment.puml)

## Ánh xạ container và port

| Container | Port trong container | Mức công khai trên host | Trách nhiệm |
|-----------|---------------:|---------------|----------------|
| `frontend` | `80` | `80` | Phục vụ React static files và chuyển tiếp request `/api` đến backend |
| `backend` | `8080` | `8080` cho demo/dev | Spring Boot modular monolith và webhook endpoint |
| `postgres` | `5432` | Mặc định chỉ nội bộ | Database bền vững chính |
| `redis` | `6379` | Mặc định chỉ nội bộ | Sáu mẫu key cache/rate-limit có phạm vi giới hạn |
| `rabbitmq` | `5672`, `15672` | Chỉ mở `15672` để quản trị cục bộ | AMQP broker và management UI tùy chọn |

Chỉ `frontend` bắt buộc phải cho người dùng truy cập công khai. Port `8080` của backend và port quản trị RabbitMQ `15672` có thể được publish lên host khi demo cục bộ; port của database, Redis và AMQP chỉ được truy cập trong `fashion-net`. Môi trường tích hợp công khai phải định tuyến HTTPS đến webhook path của backend để ZaloPay có thể gửi signed callback.

## Lưu trữ bền vững và khởi động

- Named volume giữ dữ liệu PostgreSQL và RabbitMQ qua các lần restart container; Redis cache có thể được tái tạo.
- Backend chờ PostgreSQL sẵn sàng và dùng health check để kiểm tra PostgreSQL, Redis và RabbitMQ.
- Flyway migration chạy trong quá trình backend khởi động và áp dụng lên PostgreSQL.
- Secret và credential của dịch vụ ngoài được inject bằng biến môi trường, không nhúng vào image hoặc file được commit.
- Backend dùng `smtp-relay.brevo.com:587` với STARTTLS; `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM` và `FRONTEND_BASE_URL` được inject qua environment. Sender phải được xác minh trên Brevo trước buổi demo.
- Các lời gọi giữa container sử dụng service name của Compose trong `fashion-net`, không dùng host port.

## Ranh giới khi có lỗi

PostgreSQL là thành phần bắt buộc đối với core transaction. Khi Redis lỗi, hệ thống chuyển sang tính toán từ database; khi RabbitMQ hoặc Brevo lỗi, email nằm lại/retry trong luồng messaging mà không đảo ngược core state đã commit. Riêng account chưa nhận được verification mail vẫn ở trạng thái chưa xác minh và không thể login; người dùng có thể gọi resend khi hạ tầng phục hồi.

---

*Phiên bản tài liệu: 1.0 - 2026-08-27*

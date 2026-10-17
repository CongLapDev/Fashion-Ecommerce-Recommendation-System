# 05 — Hạ tầng hiện có và phần triển khai chưa làm

Baseline62a0c5a,17/10/2026. [Sơ đồ](../diagrams/architecture/05-deployment.puml), [root Compose](../../docker-compose.yml).

## Local thực tế

| Thành phần | Cách chạy | Port mặc định |
|---|---|---|
| React/Vite |npm run dev trong frontend, ngoài Compose|5173|
| Spring Boot |mvnw spring-boot:run trong backend, ngoài Compose|8080, context /api|
| PostgreSQL16 |postgres:16-alpine|5432|
| Redis7 |redis:7-alpine|6379|
| RabbitMQ3.13 |rabbitmq:3.13-management-alpine|5672, management15672|

Compose có đúng3 services infrastructure, network fashion_ecommerce_network; PostgreSQL/RabbitMQ có named volumes. Host ports của cả DB/Redis/AMQP hiện được publish theo biến .env, **không phải mặc định chỉ nội bộ network**. Đây là cấu hình local, không bảo đảm an toàn Internet.

Không có frontend/backend Dockerfile triển khai sẵn trong infrastructure. Năm-container/Nginx topology là mục tiêu cũ, chưa phải trạng thái đã triển khai. Không bổ sung Azure/production/CI trong lần đồng bộ này.

## Cấu hình

Backend import .env root hoặc ../.env theo cwd; frontend envDir='..'. VITE_API_URL là tên biến thực trong client.ts, mặc định http://localhost:8080/api. Vite hiện không có proxy /api; thay port backend phải cập nhật biến và CORS_ALLOWED_ORIGINS. FRONTEND_BASE_URL dùng dựng email links.

GOOGLE_OAUTH_CLIENT_ID/VITE_GOOGLE_CLIENT_ID và Google authorized origins phải khớp popup ID-token flow hiện có; không hướng dẫn một callback OAuth authorization-code chưa có. Cloudinary/Brevo/ZaloPay cần credential thực từ môi trường, không đưa vào docs/commit. Brevo SMTP host/port/STARTTLS xem application-dev.yml.

Scheduler recommendation và freshness mặc định false; backfill false. Expiration job mặc định true; ZaloPay/reconciliation false. [README](../../README.md) và .env.example nêu biến; không suy ra mọi cờ đã bật từ việc code tồn tại.

## Khởi động và lỗi

Flyway áp dụng migrations khi backend khởi động; không chạy DDL mẫu trong docs. Docker healthchecks kiểm tra infra; không có dependency wait orchestration cho app process ngoài Compose. Actuator health có sẵn, không thay business smoke.

Redis là projection/cache, có fallback/fail-open tùy code. RabbitMQ publish sau commit có retry/DLQ nhưng không outbox: không hứa không mất side effect trong mọi lỗi process/broker. Không xóa volume/reset DB để xử lý lỗi khởi động thông thường.

[Trusted proxy](../deployment/trusted-proxy.md) chỉ được khai báo khi proxy thực sự overwrite header và chặn direct access; mặc định không tin X-Forwarded-For. Chưa kiểm chứng một topology production hoặc benchmark tải trong lần audit docs.

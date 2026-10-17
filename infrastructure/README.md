# Infrastructure — hiện trạng 17/10/2026

Nguồn cấu hình local thực có là [docker-compose.yml](../docker-compose.yml): PostgreSQL16, Redis7, RabbitMQ3.13 management. Không chỉ PostgreSQL, cũng chưa có frontend/backend containers trong Compose.

Java/Vite chạy ngoài Compose; host ports cấu hình qua .env. Compose publish5432/6379/5672/15672 mặc định cho local; không coi đây là topology production kín Internet. Named volumes giữ PostgreSQL/RabbitMQ, Redis projection có thể tái tạo.

Các thư mục docker/backend/frontend từng được dự kiến, không phải Dockerfile đã thực thi. Nginx/app images, CI/deploy production, monitoring ngoài local chưa được kiểm chứng trong repository. Không thêm công nghệ hoặc triển khai các phần này trong task đồng bộ docs.

Xem [deployment hiện tại](../docs/architecture/05-deployment.md), [proxy](../docs/deployment/trusted-proxy.md), [.env.example](../.env.example). Không reset volume/DB để chạy hướng dẫn khởi động.

# Infrastructure — cập nhật 18/10/2026

Gói Azure VM + Vercel đã được bổ sung tại [`production/`](production/): Compose
riêng, Caddy, env template, script cài Docker Ubuntu và SQL đối chiếu dữ liệu.
Backend Dockerfile nằm tại [`backend/Dockerfile`](../backend/Dockerfile), FE dùng
[`frontend/vercel.json`](../frontend/vercel.json). Hướng dẫn từng bước và các gate
còn lại: [Azure/Vercel demo](../docs/deployment/azure-vercel-demo.md).
Việc chuẩn bị gói local không đồng nghĩa đã deploy hay restore dữ liệu lên Azure.

## Môi trường local (snapshot 17/10)

Nguồn cấu hình local thực có là [docker-compose.yml](../docker-compose.yml): PostgreSQL16, Redis7, RabbitMQ3.13 management. Không chỉ PostgreSQL, cũng chưa có frontend/backend containers trong Compose.

Java/Vite chạy ngoài Compose; host ports cấu hình qua .env. Compose publish5432/6379/5672/15672 mặc định cho local; không coi đây là topology production kín Internet. Named volumes giữ PostgreSQL/RabbitMQ, Redis projection có thể tái tạo.

Không dùng root Compose làm production overlay: file này publish cổng infra lên host.
Gói `production/compose.yml` chỉ publish 80/443 qua Caddy và dùng volumes riêng.
CI tự động và monitoring ngoài local chưa được triển khai trong gói này.

Xem [deployment hiện tại](../docs/architecture/05-deployment.md), [proxy](../docs/deployment/trusted-proxy.md), [.env.example](../.env.example). Không reset volume/DB để chạy hướng dẫn khởi động.

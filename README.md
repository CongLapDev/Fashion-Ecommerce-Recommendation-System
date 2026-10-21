# HCL Fashion E-Commerce

Website thương mại điện tử thời trang và gợi ý sản phẩm bằng thuật toán có thể giải thích, không ML/AI.

> Hiện trạng source **21/10/2026**, worktree `feature/phase-11-admin-dashboard`: Phase 1–11 đã triển khai. Gate tổng 11F và hướng dẫn bàn giao nằm trong [báo cáo nghiệm thu](docs/progress/2026-10-21-phase-11f-acceptance.md). Thay đổi Phase 11D–11F chưa commit/merge; production deployment và chất lượng trên khách thật chưa được nghiệm thu.

## Chức năng đã có

- Đăng ký/xác minh email, password/Google login, refresh/logout, forgot/reset password; profile, avatar, địa chỉ.
- Catalog tìm kiếm/lọc, PDP, variants và ảnh Cloudinary; Admin catalog.
- Cart Guest localStorage, cart Customer DB và merge sau login; wishlist authenticated.
- Admin inventory/coupon; checkout COD/ZaloPay, giữ chỗ stock, lịch sử đơn và hủy/đổi trạng thái.
- Review eligibility, tạo và kiểm duyệt; aggregate rating đồng bộ; RabbitMQ/Brevo email và notification API.
- Recommendation hai tầng, hybrid năm tín hiệu, session boost, hard filters và diversity. PDP thêm context candidates rồi trộn 1 ngữ cảnh : 2 nguồn gốc; Home giữ ranking cũ.
- Hoàn toàn bộ đơn trong 7 ngày sau giao/PAID; Admin duyệt/từ chối, hoàn kho/coupon có receipt, giữ PAID; chuyển tiền xử lý bên ngoài.
- Admin quản lý người dùng, khóa/mở khóa có lý do và thu hồi phiên cũ; recompute Tầng 1 tại chi tiết tài khoản.
- Dashboard tài chính/vận hành COD PENDING, CSV UTF-8 BOM; telemetry có chữ ký, impression/click và báo cáo CTR/coverage.

Xem [hiện trạng](docs/current-system.md), [API đã implement](docs/api/01-current-api.md) và [mục lục](docs/README.md).

## Công nghệ trong repository

| Phần | Implementation |
|---|---|
| Backend | Java 21, Spring Boot 3.5.16, Maven, Spring Security/JPA/JDBC/Validation, Flyway |
| Frontend | React 18.3, TypeScript 5.6, Vite 6.4, React Router 7, Tailwind 4 |
| Hạ tầng local | PostgreSQL 16, Redis 7, RabbitMQ 3.13 qua Docker Compose |
| Tích hợp | Google Identity Services, Cloudinary, ZaloPay sandbox, Brevo SMTP |
| Test | JUnit/Mockito, H2 và PostgreSQL/Redis Testcontainers; Vitest/Testing Library/Happy DOM |

Version nguồn là backend/pom.xml, frontend/package.json/lockfile và docker-compose.yml. Không Python service, vector database hoặc mô hình ML.

## Chạy local

Cần JDK 21, Node.js >=20.17, npm và Docker Desktop. Từ root (PowerShell):

~~~powershell
if (-not (Test-Path -LiteralPath .env)) { Copy-Item -LiteralPath .env.example -Destination .env }
# Điền cấu hình/secret local, không commit.
docker compose up -d
~~~

Compose hiện chỉ chạy **ba infrastructure service**, không build/chạy Java hoặc React. Mặc định PostgreSQL 5432, Redis 6379, RabbitMQ 5672 và management UI 15672; host port cấu hình được.

~~~powershell
# Terminal 1
cd backend
.\mvnw.cmd spring-boot:run
~~~

~~~powershell
# Terminal 2, từ root
cd frontend
npm ci
npm run dev
~~~

Frontend mặc định http://localhost:5173; backend http://localhost:8080/api. VITE_API_URL phải trỏ đúng backend; Vite hiện không có proxy /api. Frontend đọc .env root qua envDir. CORS_ALLOWED_ORIGINS, Google client ID/origin và credential dịch vụ ngoài phải khớp môi trường. Không ghi đè .env đang có.

### Cờ tính năng

| Biến | Mặc định trong code | Ý nghĩa |
|---|---|---|
| RECOMMENDATION_SCHEDULER_ENABLED | false | Batch 6 giờ và trending refresh 10 phút khi bật |
| RECOMMENDATION_FRESHNESS_ENABLED | false | Recompute theo hành vi/cooldown; session rerank online không cần bật cờ này |
| PURCHASE_BACKFILL_ENABLED | false | Backfill PURCHASE có chủ đích, phải backup trước |
| ZALOPAY_ENABLED | false | Gọi gateway khi cấu hình đủ |
| ZALOPAY_RECONCILIATION_ENABLED | false | Query đối soát dự phòng |
| ORDER_EXPIRATION_ENABLED | true | Job xử lý order pending quá hạn theo implementation |

Đây không khẳng định giá trị .env của máy đang chạy. Chi tiết engine: [spec 09](docs/architecture/09-two-tier-recommendation-engine.md).

## Kiểm thử

~~~powershell
cd backend
.\mvnw.cmd clean test -Ddebug=false -Dlogging.level.root=INFO
~~~

~~~powershell
cd frontend
npm run test
npm run lint
npm run build
~~~

Backend **không chỉ dùng H2**: PostgreSQL/Redis integration tests cần Docker/Testcontainers; một số Spring context còn cần RabbitMQ topology được khai báo. Xem [giới hạn test](docs/current-system.md#giới-hạn-và-việc-chưa-làm). Provider/browser smoke không được thay bằng unit tests.

Gate 11F ngày 21/10: kết quả backend/frontend, browser thật và đối soát database tại [acceptance report](docs/progress/2026-10-21-phase-11f-acceptance.md). Hai ZaloPay sandbox test và một benchmark là opt-in, được ghi riêng khi skip. Chạy lại: build backend thành công, rồi từ root `node scripts/acceptance/phase11.cjs`; audit `node scripts/acceptance/phase11-audit.cjs`. Harness dùng DB/Redis/RabbitMQ vhost riêng và tự dọn tài nguyên; không reset DB dev.

## Dữ liệu catalog

Script crawl/download/dry-run/seed trong scripts phục vụ chuẩn bị catalog. Đọc [phục hồi seed](restore-seed-data.md) trước khi ghi DB, backup và kiểm tra DB đích. Không tự reset/seed chỉ để chạy ứng dụng.

Ảnh raw không commit. CLOUDINARY_REUSE_EXISTING=true tái sử dụng asset đã có thay vì upload/overwrite lại. Catalog/seed snapshot không chứng minh recommendation tốt trên khách thật.

## Cấu trúc và quy trình

- backend: một Spring Boot modular monolith, migrations V1–V22; V1–V18 giữ nguyên.
- frontend: SPA storefront/account/admin.
- docs: mô tả hiện trạng, spec, UML và progress lịch sử.
- infrastructure: ghi chú; root Compose là cấu hình local thực có.
- .env.example: tham chiếu cấu hình, không phải credential production.

Làm việc trên feature/[task-slug] hoặc fix/[task-slug], mở PR vào dev; không tự force-push/merge. [Git workflow](docs/git-workflow.md).

Tác giả: **Hoàng Công Lập**. Đồ án tốt nghiệp.

# HCL Fashion E-Commerce

Tài liệu đồ án: [bộ hướng dẫn viết báo cáo và phản biện](docs/thesis/README.md), [82 sơ đồ PlantUML/SVG](docs/diagrams/README.md), [hướng dẫn Customer/Admin và demo](docs/user-guide/03-demo-and-troubleshooting.md), [báo cáo kiểm thử](docs/testing/01-comprehensive-testing-report.md). Cập nhật docs24/10 theo source `d123adf`, không phải nghiệm thu runtime mới.

Website thương mại điện tử thời trang và gợi ý sản phẩm bằng thuật toán có thể giải thích, không ML/AI.

> Hiện trạng source **23/10/2026**, hợp nhất trên `dev`: Phase 1–11 và cải tiến xử lý đơn hàng đã triển khai. [Order workbench](docs/progress/2026-10-23-admin-order-workbench.md) đạt backend461 passed/3 skipped, frontend128 tests và7/7 nhóm smoke Chrome thật. [Gate11F](docs/progress/2026-10-21-phase-11f-acceptance.md) lưu bằng chứng trước đó. Hợp nhất Git không đồng nghĩa deploy hoặc đóng nghiệm thu giao diện; production và chất lượng trên khách thật chưa được nghiệm thu.

## Chức năng đã có

**Admin Catalog trên nhánh `feature/admin-catalog-refactor` (23/10, chưa merge dev):** bốn màn hình danh sách/tạo DRAFT/chỉnh sửa/tham chiếu; GET chi tiết admin gồm variant inactive, quản lý ảnh/SKU, guard xuất bản ở UI và drawer giữ đầy đủ payload tham chiếu. [Báo cáo nghiệm thu](docs/progress/2026-10-23-admin-catalog-refactor.md), [thiết kế và phạm vi sơ đồ cập nhật](docs/progress/2026-10-23-admin-catalog-docs-sync.md). Nhánh có 112 API mappings/32 routes; không thêm schema/migration.

- Đăng ký/xác minh email, password/Google login, refresh/logout, forgot/reset password; profile, avatar, địa chỉ.
- Catalog tìm kiếm/lọc, PDP, variants và ảnh Cloudinary; Admin Catalog soạn thông tin/ảnh/SKU trên một trang và lưu nháp/mở bán, quản lý tham chiếu riêng. Thiết lập màu bằng ảnh+tên trước rồi chọn từng size; HEX là tùy chọn dự phòng. Ảnh đại diện màu dùng chung giữa các size, PDP đổi ảnh theo lựa chọn màu. [UX mới trên nhánh feature](docs/progress/2026-10-23-catalog-unified-create-color-images.md).
- Cart Guest localStorage, cart Customer DB và merge sau login; wishlist authenticated.
- Admin inventory/coupon; checkout COD/ZaloPay, giữ chỗ stock, lịch sử đơn và hủy/đổi trạng thái.
- Review eligibility, tạo và kiểm duyệt; aggregate rating đồng bộ; RabbitMQ/Brevo email và notification API.
- Recommendation hai tầng, hybrid năm tín hiệu, session boost, hard filters và diversity. PDP thêm context candidates rồi trộn 1 ngữ cảnh : 2 nguồn gốc; Home giữ ranking cũ.
- Hoàn toàn bộ đơn trong 7 ngày sau giao/PAID; Admin duyệt/từ chối, hoàn kho/coupon có receipt, giữ PAID; chuyển tiền xử lý bên ngoài.
- Admin quản lý người dùng, khóa/mở khóa có lý do và thu hồi phiên cũ; recompute Tầng 1 tại chi tiết tài khoản.
- Dashboard tài chính/vận hành COD PENDING, CSV UTF-8 BOM; telemetry có chữ ký, impression/click và báo cáo CTR/coverage.

Bộ sơ đồ phân tích/thiết kế đã đối chiếu source/V22 ngày22/10: [nguồn PlantUML và bản SVG](docs/diagrams/README.md), [báo cáo rà soát](docs/progress/2026-10-22-system-diagram-audit.md).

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
| RECOMMENDATION_FRESHNESS_ENABLED | true | Recompute bất đồng bộ theo hành vi/cooldown; đặt false để tắt; session rerank online độc lập |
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

## Chatbot tư vấn bán hàng

Thiết kế, quá trình triển khai, cấu hình provider, vận hành và nghiệm thu: [tài liệu chatbot](docs/ai-sales-chatbot.md).

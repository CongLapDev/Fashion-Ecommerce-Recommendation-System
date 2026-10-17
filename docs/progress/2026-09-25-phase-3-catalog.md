# Phase 3 — Catalog

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](../../docs/current-system.md) và [bảng coverage](../../docs/00-documentation-audit.md) trước khi sử dụng.


## Phạm vi đã triển khai

- Module Spring Boot `catalog` gồm Category, Brand, Tag, Product, Variant và ProductImage.
- Public API cho danh mục, thương hiệu, tag, browse, search, filter, sort và product detail.
- Admin API CRUD Catalog; `/api/v1/admin/**` chỉ chấp nhận `ROLE_ADMIN`.
- Public API luôn thêm điều kiện `products.status = ACTIVE`.
- Flyway V10 thêm `product_images.cloudinary_public_id` và unique partial index.
- Cloudinary upload lưu cả URL và `public_id`; nếu ghi DB thất bại thì asset vừa upload được xóa.
- Dev-only initializer đọc `APP_ADMIN_EMAIL` và gán `ROLE_ADMIN` cho tài khoản đã tồn tại; bean không tồn tại ngoài profile `dev`.
- Frontend chuyển sang Tailwind CSS v4 với token từ design system; có storefront, filter/sort/search, product detail và Admin Catalog.
- Mọi lỗi API ở frontend tiếp tục đi qua `getErrorMessage()`; không hiển thị `message` backend.

## Dữ liệu demo

- File crawl thực tế chứa **300 sản phẩm** và **1.247 ảnh**. Con số 73 trước đây là số assertion dry-run, không phải số sản phẩm.
- Database dev đã có 300 sản phẩm ACTIVE và 1.247 ảnh nên seed chạy idempotent, không upload trùng.
- Seed Phase 3 backfill thành công 1.247/1.247 `cloudinary_public_id` từ URL Cloudinary hiện có.
- Dry-run sau thay đổi: 75 passed, 0 failed (thêm hai kiểm tra parser `public_id`).

## Kiểm chứng

- Backend: `mvn verify` — 81 tests, 0 failure/error, JAR build thành công.
- Frontend: `npm run lint` và `npm run build` thành công.
- Docker: PostgreSQL, Redis và RabbitMQ healthy.
- Flyway: schema ở version 10; `/api/actuator/health` trả `UP` cho DB, Redis, RabbitMQ và mail.
- Cloudinary live smoke: upload ảnh 1×1 nhận đúng `public_id`, destroy trả `ok`; asset smoke đã được dọn.

## Việc local còn phải điền

`.env` phải có email của một tài khoản đã đăng ký:

```env
APP_ADMIN_EMAIL=admin@example.com
```

Khởi động lại backend profile `dev`, sau đó đăng nhập lại để access token mới chứa `ROLE_ADMIN`.

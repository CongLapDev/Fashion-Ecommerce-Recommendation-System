# Phase 3 Catalog

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](docs/current-system.md) và [bảng coverage](docs/00-documentation-audit.md) trước khi sử dụng.


## Goal
Xay dung Catalog day du cho storefront va quan tri, bao gom Cloudinary, seed demo va phan quyen dung dac ta.

## Tasks
- [x] Khoa API contract, bo sung Flyway V10 va cau hinh Cloudinary/admin dev -> Verify: migration va context test khoi dong.
- [x] Viet test RED cho public catalog service/controller -> Verify: test fail dung vi chua co implementation.
- [x] Hien thuc entity/repository/service/public API browse-search-filter-sort-detail -> Verify: public chi tra product ACTIVE.
- [x] Viet test RED va hien thuc Admin CRUD category/brand/product/variant/tag -> Verify: role CUSTOMER bi 403, ADMIN thao tac duoc.
- [x] Hien thuc upload/delete image co rollback Cloudinary bang public_id -> Verify: unit test DB failure va live upload/delete smoke.
- [x] Chuyen frontend sang Tailwind v4 va xay Storefront + Product Detail -> Verify: responsive, loading/empty/error bang tieng Viet.
- [x] Xay Admin Catalog cho category/brand/product/variant/image -> Verify: moi API catch dung getErrorMessage().
- [x] Cap nhat seed 300 san pham/1.247 anh va tai lieu kien truc -> Verify: dry-run 75/75 va so lieu DB/Cloudinary khop.
- [x] Gate close -> Verify: `mvn verify`, `npm run lint`, `npm run build`, API runtime va storefront.

## Done When
- [ ] Toan bo Definition of Done Phase 3 da dat; con can dien email tai khoan admin vao `APP_ADMIN_EMAIL` de xac nhan luong admin tren dev bang tai khoan that.

## Notes
- Du lieu crawl chi dung cho dev/demo hoc tap.
- Khong hien thi backend `message`; frontend map `errorCode` tap trung.
- Khong de lo product khac ACTIVE tren public API.

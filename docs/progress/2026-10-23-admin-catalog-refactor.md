# Nghiệm thu Admin Catalog — Phase 1 và Phase 2

> Mốc nghiệm thu refactor gốc. UX tạo sản phẩm hai bước trong báo cáo này đã được thay bằng [form một trang và ảnh theo màu](2026-10-23-catalog-unified-create-color-images.md) trong worktree sau aea8ea4; giữ nguyên kết quả test tại mốc cũ.

## Phạm vi

Nhánh `feature/admin-catalog-refactor`, tách từ `dev` tại `09904c1`.
Sử dụng AdminLayout, design tokens và API contract hiện có. Không thêm dependency, field entity/DTO hoặc migration.

## Kết quả triển khai

| Màn hình | Hành vi |
| --- | --- |
| `/admin/catalog` | Bảng ảnh, tên/slug, danh mục, badge tiếng Việt, số biến thể, giá gốc, Sửa/Ngừng bán; cảnh báo thiếu ảnh/SKU, nhấp dòng và phân trang |
| `/admin/catalog/products/new` | Form cơ bản, auto-slug khi rời ô tên; luôn POST DRAFT; chuyển tới `/:id/edit#images` và thông báo thành công |
| `/admin/catalog/products/:id/edit` | GET theo ID; header dính dưới topbar, neo phần nội dung; ảnh, SKU, xuất bản; bảo vệ thay đổi chưa lưu khi chuyển route, Back và đóng/refresh tab |
| `/admin/catalog/references?tab=categories\|brands\|tags` | Bảng tham chiếu không giới hạn chiều cao; thêm/sửa trong drawer bên phải, hỗ trợ bàn phím, trả focus khi đóng |

- Category prefill/gửi đủ tên, slug, mô tả, URL ảnh, sortOrder, parentId, active. Không ép `active=true` hoặc `sortOrder=0` khi sửa.
- Brand giữ mô tả, active và logoUrl hiện có dù form không sửa logo; Tag chỉ gửi tên/slug.
- Xóa cần `confirm()`. Danh mục/thương hiệu tiếp tục **ngừng hoạt động** theo backend hiện hành; tag xóa theo API hiện có. Lỗi ràng buộc/duplicate hiển thị tiếng Việt trong section hoặc drawer, không lộ message SQL/backend.
- Ảnh: preview bằng object URL và revoke khi thay/đóng, giới hạn 8 MB, multipart upload; ảnh đầu tiên mặc định là ảnh chính, đổi ảnh chính/thứ tự, xác nhận xóa.
- SKU: bảng gồm cả inactive, thêm SKU, ẩn/kích hoạt lại; không có ô tồn kho và không gọi Inventory API. Link sang Kho hàng để nhập tồn.
- Chuyển sang ACTIVE cần ít nhất một ảnh chính và một SKU active. Sản phẩm ACTIVE cũ thiếu tài nguyên được cảnh báo bằng màu earth hiện có, vẫn lưu thông tin cơ bản.
- Thay đổi ảnh/SKU không ghi đè nội dung cơ bản đang sửa dở.
- GET `/api/v1/admin/products/{id}` sử dụng `ProductResponse.forAdmin`, chỉ ROLE_ADMIN; không tìm thấy trả 404. Đổi tên private lookup thành `requireProduct` để không trùng signature với public method.

## Kiểm chứng

Phase 1 được kiểm tra trước khi triển khai Phase 2:

```powershell
cd backend
.\mvnw.cmd -Dtest=CatalogControllerIntegrationTest test
cd ../frontend
npm run test -- src/test/admin-catalog-references.test.tsx
npm run build
```

Kết quả gate Phase 1: 19 integration tests, 3 frontend tests và build đạt.
Sau Phase 2, CatalogControllerIntegrationTest có 21 tests: thêm detail gồm inactive variants/ảnh/tag, quyền 401/403, 404 và nháp ẩn khỏi public catalog.

Lệnh gate cuối:

```powershell
cd backend
.\mvnw.cmd test "-Dcatalog.browserSmoke=true"
cd ../frontend
npm run test
npm run lint
npm run build
```

Frontend: **149/149 tests, 24 files**, lint/build đạt.
Backend cuối: **BUILD SUCCESS — 469 tests, 466 pass, 0 failures, 0 errors, 3 skipped**, đã bao gồm Chrome smoke. Ba test opt-in hiện có được skip: hai test `ZaloPaySandboxSmokeTest` và một `RecommendationComputeBenchmarkTest`; không cần bật chúng cho thay đổi Catalog này.

Chrome smoke: **PASS**, 5 nhóm kiểm chứng, `errors: []`; không intercept/mock HTTP Catalog API. Ảnh chụp desktop/mobile đã lưu cùng `result.json`.

Browser smoke có thể chạy riêng:

```powershell
cd backend
.\mvnw.cmd "-Dtest=CatalogBrowserSmokeTest" "-Dcatalog.browserSmoke=true" test
```

Cần Node, root `npm ci` (puppeteer-core đã có trong repo), frontend `npm ci` và Chrome cài sẵn. Có thể chỉ định `CHROME_PATH`. Không cần thẻ thanh toán hay tài khoản thật. JWT tạo lúc chạy, chỉ truyền qua environment, không ghi vào báo cáo hoặc artifact.

| Checklist | Bằng chứng |
| --- | --- |
| Tạo → auto-slug → DRAFT → edit#images; không có trong public catalog | `admin-catalog-pages.test.tsx`; CatalogControllerIntegrationTest; Chrome `01-product-list.png`, `02-create-draft.png` |
| Preview → upload → ảnh chính → thêm SKU → mở bán ACTIVE | `admin-catalog-pages.test.tsx`; Chrome `03-image-and-sku.png`, đối soát GET admin/public |
| Refresh màn sửa, lấy đủ variant inactive | CatalogControllerIntegrationTest; component test; Chrome reload |
| Không mở bán khi thiếu ảnh chính/SKU active; ACTIVE cũ vẫn lưu được | `admin-catalog-pages.test.tsx` |
| Giữ dữ liệu chưa lưu khi thêm SKU; bảo vệ rời trang | Component tests; Chrome kiểm tra Link và browser Back |
| Giữ sortOrder=17, parentId, active=false; brand giữ logo; Tag đúng payload | `admin-catalog-references.test.tsx`; CatalogControllerIntegrationTest; Chrome `04-reference-drawer.png` |
| Drawer mobile, Escape, không gọi Inventory API, không có JS error | Chrome `05-reference-mobile.png`; `result.json` |
| Lỗi slug/SKU được dịch, lỗi đúng section; xóa có xác nhận | Hai file tests frontend mới |

Artifacts máy local nằm trong gitignored `backups/admin-catalog-refactor/` (screenshots, browser.log, result.json). Log gate: `backups/catalog-phase1-backend.log`, `catalog-phase1-build.log`, `catalog-final-backend.log`, `catalog-final-frontend.log`, `catalog-lint.log`, `catalog-final-build.log`.

**Giới hạn bằng chứng:** smoke chạy Chrome thật → HTTP Spring Boot/controllers/services/JPA thật → H2 riêng. ImageStorage, Redis/RabbitMQ/mail dùng test doubles. Chưa chứng nhận upload Cloudinary thật hoặc kiểm thử trực tiếp dữ liệu DB đang dùng. Backend suite có PostgreSQL Testcontainers riêng; không reset/reseed DB người dùng. Browser smoke được opt-in, không ép mọi máy chạy Maven phải cài Chrome.

Một test tìm kiếm cũ được sửa từ đọc đồng bộ sang `findByText` để đợi API. Lượt backend incremental đầu có class test cũ không khớp source (`SensitiveRequestToStringTest`); `clean test` đã loại bỏ và test này chạy đạt. Browser smoke phát hiện header dính che link quay lại; đã đo chiều cao topbar theo ResizeObserver để đặt header bên dưới, kể cả khi mobile xuống dòng.

## File thay đổi

- Backend: `catalog/service/CatalogAdminService.java`, `catalog/controller/AdminCatalogController.java`; tests `CatalogControllerIntegrationTest.java`, `CatalogBrowserSmokeTest.java`.
- Frontend routes/API/layout: `src/App.tsx`, `src/App.css`, `src/api/catalog.ts`, `src/components/AdminLayout.tsx`.
- Pages: `AdminCatalogPage.tsx`, `AdminProductCreatePage.tsx`, `AdminProductEditPage.tsx`, `AdminCatalogReferencesPage.tsx`.
- Components trong `src/components/catalog/`: `ReferenceManager.tsx`, `CatalogDrawer.tsx`, `CatalogTabs.tsx`, `ProductFields.tsx`, `ProductImagesEditor.tsx`, `ProductVariantsEditor.tsx`, `ProductStatusBadge.tsx`.
- Form helpers: `src/components/catalog/catalogForm.ts`, `src/components/catalog/productFormModel.ts`.
- Hooks: `src/hooks/useCatalogReferences.ts`, `src/hooks/useUnsavedCatalogChanges.ts`.
- Frontend tests: `admin-catalog-references.test.tsx`, `admin-catalog-pages.test.tsx`, cập nhật async assertion trong `navigation-search-avatar.test.tsx`.
- Smoke: `scripts/admin-catalog-browser-smoke.cjs`.
- Tài liệu: `admin-catalog-refactor.md`, `docs/api/01-current-api.md`, `docs/current-system.md`, `docs/design/sitemap.md`, báo cáo này.

Backend files tính tương đối từ `backend/src/main/java/com/conglapdev/fashionecommerce/`; backend tests trong `backend/src/test/java/.../catalog/controller/`. Frontend files tính từ `frontend/`.

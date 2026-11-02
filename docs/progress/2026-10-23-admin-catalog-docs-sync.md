# Đồng bộ tài liệu và source sơ đồ — Admin Catalog23/10/2026

Đối chiếu implementation `9f9725f` trên `feature/admin-catalog-refactor`, dựa trên `dev@09904c1`; chưa merge dev. Lượt này chỉ sửa Markdown/PlantUML, không sửa application code/config/migration, không ghi database và **không sinh ảnh**.

## Đối chiếu theo thay đổi thực tế

Nguồn kiểm tra: `frontend/src/App.tsx`, bốn Admin Catalog pages, các component/hook Catalog; `AdminCatalogController`, `CatalogAdminService`, `ProductResponse`, `ProductImageService`, `ProductSpecifications`, entity Product/Variant và V11 inventory trigger. [Gate implementation](2026-10-23-admin-catalog-refactor.md) giữ bằng chứng backend466 pass/3 skipped, frontend149/149 và Chrome HTTP/H2; không chạy lại regression ứng dụng trong lượt chỉ sửa tài liệu này.

| Nhóm tài liệu/sơ đồ | Kết quả | Lý do/nội dung |
|---|---|---|
| README root, docs/README, current-system | Cập nhật | Phân biệt feature với dev, 112 API mappings/32 routes cụ thể, liên kết luồng mới |
| API, sitemap | Cập nhật | GET admin detail, ba route thêm mới, fallback không tính vào32; đầy đủ payload, guard chỉ ở UI |
| detailed_design, project-overview, implementation-roadmap | Cập nhật | Bốn màn hình, create DRAFT → edit/assets/publish, ACTIVE cũ, ranh giới Inventory, test evidence và trạng thái Git |
| architecture/03-modular-monolith.md | Bổ sung giải thích | Java dependency graph không đổi; controller/service mới vẫn thuộc Catalog |
| use-case/04-admin-use-cases.puml và 06-text-review.md | Cập nhật | Tạo nháp, edit, references drawer, xuất bản và guard có điều kiện |
| sequence/14-admin-catalog-authoring-flow.puml | Thêm | GET direct detail/inactive; upload/compensation, SKU, refresh assets giữ dirty form, publishing UI |
| sequence/15-admin-catalog-reference-flow.puml | Thêm | Prefill/full PUT, slug, errors, confirm, Category/Brand deactivate và Tag FK |
| activity/05-admin-product-publishing.puml | Thêm | Nhánh tạo nháp, bổ sung ảnh/SKU, điều kiện mở bán và ACTIVE cũ |
| state/07-product-publication-state.puml | Thêm | Bốn trạng thái Product; DISCONTINUED không terminal trên form; không giả backend enforce transition matrix |
| class/04-catalog-admin-contracts.puml | Thêm | Public product(id)/private requireProduct, DTO projection, quan hệ Product/Category/Brand/Tag/Image/Variant |
| README sơ đồ toàn bộ và 5 thư mục liên quan | Cập nhật | 47 source, chỉ source cho sơ đồ mới; đánh dấu SVG Admin cũ trước refactor |
| docs/00-documentation-audit.md | Liên kết bổ sung | Giữ audit17/10 nguyên trạng lịch sử, dẫn tới ma trận mới này |
| Kiến trúc context/deployment/module `.puml`, DFD tổng quát | Giữ nguyên | Không đổi component, provider, topology, module import hoặc ownership dữ liệu; Catalog CRUD/read đã nằm trong abstraction hiện có |
| ERD toàn hệ thống/Phase11, database logical/physical/domain và dictionary schema | Giữ nguyên schema | Không có entity/DTO/Flyway thay đổi; không tạo bảng/quan hệ/cột mới, metadata vẫn snapshot22/10 |
| Sơ đồ Order/Return/Payment/Review/User/Recommendation | Giữ nguyên | Không đổi workflow/state/transaction tương ứng trong feature này |
| PLAN-fashion-ecommerce, implementation_plan, phase-3-catalog và progress cũ | Giữ lịch sử | Đã có banner lịch sử; không thay test/hash/snapshot hoặc ví dụ route dự kiến cũ bằng hiện trạng mới |
| 42 ảnh trong diagrams/rendered | Giữ nguyên | Theo yêu cầu chỉ sửa source, không render; SVG Admin chưa phản ánh source mới |

## Các điểm cần diễn giải chính xác

- Backend `product(UUID)` mới trả full `ProductResponse.forAdmin`, readOnly, gồm biến thể inactive; private lookup đổi thành `requireProduct(UUID)` do Java không overload chỉ bằng return type.
- Bốn màn hình dùng AdminRoute/AdminLayout. Form tạo luôn DRAFT nhưng backend ProductRequest vẫn cho status khác; đây là quyết định của frontend.
- Checklist ảnh chính + ít nhất1 SKU active được UI enforce khi **chuyển từ trạng thái khác sang ACTIVE**. ACTIVE cũ thiếu assets vẫn lưu được, có cảnh báo. Backend chưa có publishing guard/transition matrix; DISCONTINUED vẫn đổi được trên form. Không vẽ trạng thái terminal hoặc tự hạ status khi xóa ảnh/ẩn SKU.
- Public visibility cần product ACTIVE **và** category/brand active. Publishing không tự nhập tồn kho. Inventory mặc định0 là V11 PostgreSQL trigger, không phải mutation gọi từ frontend Catalog.
- Category PUT không reset parentId/sortOrder/active; Brand giữ logoUrl cũ. Category/Brand DELETE deactivate dù đang có product; Tag DELETE có thể gặp FK và UI hiển thị lỗi. Không vẽ cả ba loại đều hard delete hoặc đều bị chặn vì đang được dùng.
- ProductImageService hiện upload provider trong transaction; nếu lưu DB lỗi thì gọi delete(publicId) để bù. Không đổi thành after-commit upload/outbox hoặc thêm bảo đảm phân tán chưa có.

## Kiểm chứng tài liệu

- Đếm annotations controller: **112 method mappings** nghiệp vụ; App.tsx: **32 route cụ thể + 1 wildcard = 33 path declarations**, dev trước đó29 +1.
- Tổng source UML: **47** (42 baseline +5 mới), trong đó use case Admin được sửa.
- `java -jar backups/docs-sync-20261017/plantuml.jar -checkonly -charset UTF-8 <47 files>`: **exit0**, chỉ kiểm tra syntax.
- SHA-256 toàn bộ42 file trong `docs/diagrams/rendered` trước/sau checkonly giống nhau; không thêm ảnh cho source mới.
- Kiểm tra **541 local links/anchors trong18 Markdown đã sửa/thêm: 0 lỗi**. `git diff --check` đạt. Log/manifest máy local tại gitignored `backups/admin-catalog-docs-sync/`.

Đây là audit phần tài liệu bị ảnh hưởng bởi refactor Catalog, không phải tái nghiệm thu tất cả runtime/provider hay tái chụp schema. Sơ đồ là mô tả theo source, không thay kết quả test hoặc chứng nhận deployment.

# Báo Cáo Tiến Độ: Phase 9.5 — Stabilization & UX Hardening

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](../../docs/current-system.md) và [bảng coverage](../../docs/00-documentation-audit.md) trước khi sử dụng.


**Ngày thực hiện:** 2026-10-08; kiểm chứng và bàn giao ngày 2026-10-09
**Trạng thái nhánh:** `dev` (không tạo branch mới; commit/push theo yêu cầu bàn giao của người dùng)
**Phạm vi:** Ổn định phiên đăng nhập, hoàn thiện popup yêu cầu xác thực, tách route `/` và `/products`, nâng cấp tìm kiếm tiếng Việt không dấu & relevance scoring, thay đổi trường URL avatar sang upload/xóa an toàn trên Cloudinary, chuẩn hóa typography thuần sans-serif `Be Vietnam Pro`, và thiết kế lại hero/login/category visual theo phong cách thời trang Việt Nam đương đại.

---

## 1. Kết Quả Chính Đạt Được

1. **Khắc phục triệt để lỗi Session Expiration & Refresh Token Race Condition (P0):**
   - Triển khai cơ chế **Single-Flight Refresh** trong `client.ts`: Mọi request gặp lỗi 401 đồng thời chỉ kích hoạt duy nhất một refresh promise `/v1/auth/refresh`. Các request tiếp theo chờ đợi và retry đúng 1 lần sau khi có token mới.
   - Thêm Event Bus `subscribeAuthEvents` và `emitAuthEvent` đồng bộ trạng thái token lập tức tới `AuthContext`. Khi refresh token hết hạn, `tokens.clear('EXPIRED')` lập tức cập nhật `authenticated = false`, reset roles, và mở modal toàn cục "Phiên đăng nhập đã hết hạn" đúng 1 lần.
   - Giữ lại đường dẫn, search params và hash để người dùng đăng nhập lại mà không bị mất ngữ cảnh làm việc.
   - Phân biệt refresh token hết hạn thật (`400/401/403`) với lỗi mạng hoặc lỗi server tạm thời (`5xx`): chỉ trường hợp token vô hiệu mới xóa phiên; lỗi tạm thời giữ refresh token để người dùng không bị đăng xuất oan khi mở lại trang.

2. **Guest Auth Required Popup Dùng Chung (P0):**
   - Xây dựng dialog `AuthRequiredDialog` và hàm `requireAuth({ intent, returnTo, triggerElement })` trong `AuthContext`.
   - Áp dụng tại toàn bộ các điểm chạm quan trọng: Nút Yêu thích trên Navbar, nút Yêu thích trên trang chi tiết sản phẩm, nút Viết đánh giá, nút Tiến hành thanh toán tại giỏ hàng, và mục Tài khoản trên Navbar.
   - Khi Guest bấm vào, popup hiện ngay lập tức mà không gửi request protected xuống server để đợi lỗi 401. Hỗ trợ đầy đủ focus trap, đóng phím `Escape`, và trả lại focus cho nút kích hoạt.

3. **Phân Tách Rõ Ràng Route `/` (HomePage) và `/products` (ProductsPage) (P1):**
   - **Homepage `/`:**
     - Thiết kế lại Hero theo bố cục bất đối xứng (asymmetric split: 45% text, 55% editorial photo).
     - Loại bỏ hoàn toàn ô search trùng lặp trong hero (chỉ giữ 1 ô search duy nhất tại Navbar).
     - Hero copy tinh gọn: Eyebrow "Phong cách mỗi ngày", Headline "Thời trang hợp nhịp sống Việt", Description "Những thiết kế dễ mặc, dễ phối và phù hợp từ công sở đến phố thị."
     - Hai CTA nổi bật: "Khám phá sản phẩm mới" (`/products?sort=newest`) và "Xem sản phẩm bán chạy" (`/products?sort=popular`).
     - Chiều cao hero được tối ưu để thấy mấp mé hàng sản phẩm đầu tiên trên viewport desktop chuẩn (900–1000px).
     - Preview 8 sản phẩm mới nhất, không phân trang, loại bỏ tiêu đề trùng lặp, kèm liên kết "Xem tất cả sản phẩm" điều hướng sang `/products`.
     - Các section marketing: Thương hiệu/Cam kết marquee, 3 cột giá trị "Tại sao chọn HCL Fashion", Khám phá theo phong cách (8 danh mục tuyển chọn khớp với 8 editorial asset), và Đánh giá thực từ cộng đồng.
   - **ProductsPage `/products`:**
     - Hiển thị tiêu đề ngữ cảnh thông minh: "Thời trang nam", "Thời trang nữ", "Sản phẩm mới nhất", "Sản phẩm bán chạy", tên danh mục, hoặc "Kết quả tìm kiếm cho '...'".
     - Tích hợp thanh tìm kiếm đồng bộ với query URL, có nút xóa nhanh từ khóa (`✕`).
     - Bộ lọc danh mục, thương hiệu, giới tính, sắp xếp giá/mới/đánh giá/bán chạy và phân trang. Khi có từ khóa nhưng URL không chỉ định sort, UI và backend cùng hiển thị `relevance`; khi xóa từ khóa sẽ trở về `newest`.
     - Tự động cuộn mượt về đầu danh sách kết quả (`#products`) khi chuyển trang hoặc đổi bộ lọc; hỗ trợ `prefers-reduced-motion` và `aria-live` thông báo số lượng sản phẩm.

4. **Nâng Cấp Search Tiếng Việt Không Dấu & Relevance Scoring (P1):**
   - Backend sử dụng PostgreSQL extension `unaccent` (Flyway migration `V16__search_enhancement_and_user_avatar.sql`).
   - Hỗ trợ tìm kiếm trên 8 trường dữ liệu: Tên sản phẩm, Mô tả, Chất liệu (`material`), Phong cách (`style`), Danh mục, Thương hiệu, Thẻ (`tags`), và Mã SKU biến thể.
   - Chuẩn hóa từ khóa: xử lý khoảng trắng thừa, hỗ trợ cả từ có dấu lẫn không dấu (`vải` và `vai`, `áo` và `ao`, `cotton`, `Coolmax`).
   - Relevance ranking xếp hạng ưu tiên: Khớp chính xác tên (100) > Bắt đầu bằng từ khóa (80) > Chứa toàn bộ cụm từ (60) > Khớp danh mục/thương hiệu (40) > Khớp chất liệu/style/tag/SKU (20) > Khớp mô tả (10).

5. **Upload & Quản Lý Avatar Cá Nhân (P1):**
   - Loại bỏ hoàn toàn trường nhập text URL ảnh đại diện khỏi UI của `ProfilePage`.
   - Bổ sung cột `avatar_public_id` trong bảng `users` để theo dõi và quản lý asset trên Cloudinary.
   - Endpoint: `POST /api/v1/users/me/avatar` (multipart file) và `DELETE /api/v1/users/me/avatar`.
   - Kiểm tra an toàn: dung lượng tối đa 5 MB, định dạng JPEG, PNG, WebP dựa trên magic bytes và MIME type; từ chối SVG.
   - Cơ chế dọn dẹp asset cũ trên Cloudinary sau khi cập nhật thành công; rollback dọn asset mới nếu DB commit thất bại; bảo vệ avatar đăng nhập ngoài (Google OAuth2) không bị xóa nhầm trên Cloudinary.
   - UI có xem trước ảnh tức thì (local object URL preview), nút Lưu ảnh đại diện, Hủy, và Xóa ảnh đại diện (kèm trạng thái loading chống double-submit).

6. **Đồng Nhất Typography Thuần Sans-Serif & Visual Polish (P2):**
   - Thay thế toàn bộ serif Cormorant Garamond bằng font `Be Vietnam Pro` (các weight 400, 500, 600, 700), self-hosted cục bộ thông qua package `@fontsource/be-vietnam-pro`.
   - Cập nhật typography token và nguyên tắc trong `DESIGN.md` (v1.3, ngày 2026-10-08).
   - Thiết kế lại khung nhận diện `AuthShell` với ảnh nền fashion campaign, overlay màu xanh rừng đạt độ tương phản chuẩn WCAG AA cho dòng chữ "Thời trang có chủ đích, dịch vụ có trách nhiệm." và wordmark "HCL Fashion Shop" lớn, trang trọng.
   - Tạo bộ ảnh campaign chất lượng cao lấy cảm hứng từ các sản phẩm thực tế trong catalog (`home-hero-fashion.webp`, `home-hero-fashion-mobile.webp`, `auth-fashion-panel.webp`, và các ảnh danh mục), ghi nhận đầy đủ tại `docs/design/generated-fashion-assets.md`.

---

## 2. Chi Tiết Thay Đổi Kỹ Thuật

### Backend
- **Flyway Migration:** `backend/src/main/resources/db/migration/V16__search_enhancement_and_user_avatar.sql`
  - Kích hoạt extension `unaccent`.
  - Thêm cột `avatar_public_id VARCHAR(255)` vào bảng `users`.
- **User Module:**
  - `User.java`: Bổ sung `avatarPublicId`, phương thức `setAvatar(url, publicId)` và `clearAvatar()`.
  - `UserAvatarStorageService.java`: Xác thực dung lượng (<= 5 MB), mime type (JPEG, PNG, WebP), kiểm tra magic bytes, upload/delete Cloudinary.
  - `UserService.java`: Bổ sung `uploadAvatar(userId, file)` và `deleteAvatar(userId)`.
  - `UserController.java`: Thêm endpoint `POST /v1/users/me/avatar` và `DELETE /v1/users/me/avatar`.
- **Catalog Module:**
  - `ProductRepository.java`: Native query tìm kiếm đa trường kết hợp `unaccent` và thuật toán tính điểm độ liên quan (relevance score), giữ nguyên phân trang `Pageable`.
  - `CatalogQueryService.java` & `CatalogController.java`: Chuẩn hóa từ khóa tìm kiếm tiếng Việt, tích hợp ranking mặc định và fallback sort.
- **Testing:**
  - `H2Functions.java` & `application-test.yml`: Đăng ký hàm giả lập `unaccent` cho database H2 chạy unit test.
  - `UserAvatarIntegrationTest.java`: 6 integration test kiểm tra upload hợp lệ, thay thế avatar dọn asset cũ, xóa avatar idempotent, bảo vệ Google avatar, từ chối không có auth.
  - `SearchPostgresIntegrationTest.java`: 4 integration test chạy trên Testcontainers PostgreSQL thực kiểm tra tìm kiếm có dấu (`vải`), không dấu (`vai`), tìm theo material, brand, tag, SKU và relevance ranking.

### Frontend
- **Auth & Session Expiration (P0):**
  - `frontend/src/api/client.ts`: Single-flight refresh logic (`activeRefreshPromise`), auth event bus (`subscribeAuthEvents`, `emitAuthEvent`), xử lý 401 retry an toàn.
  - `frontend/src/auth/auth-context.ts` & `AuthContext.tsx`: Đồng bộ trạng thái từ event bus; cung cấp hàm `requireAuth()`.
  - `frontend/src/components/SessionExpiredModal.tsx`: Modal toàn cục thông báo hết phiên, giữ lại đường dẫn và query hiện tại.
  - `frontend/src/components/AuthRequiredDialog.tsx`: Dialog thông báo yêu cầu đăng nhập theo ngữ cảnh (Wishlist, Checkout, Review, Account).
  - Tích hợp `requireAuth` tại: `StoreLayout.tsx`, `ProductDetailPage.tsx`, `ProductReviewsSection.tsx`, `CartPage.tsx`.
- **Routing & Pages (P1):**
  - `frontend/src/pages/HomePage.tsx`: Trang chủ với hero asymmetric split, 8 sản phẩm mới nhất, marquee thương hiệu, 3 feature card, 8 danh mục phong cách.
  - `frontend/src/pages/ProductsPage.tsx`: Trang danh mục toàn diện với contextual header, search bar, filter bar, pagination, `aria-live` count.
  - `frontend/src/App.tsx`: Tách route `/` -> `HomePage` và `/products` -> `ProductsPage`.
- **Profile Avatar (P1):**
  - `frontend/src/pages/ProfilePage.tsx`: Xóa ô text URL avatar; thay bằng file input chọn ảnh, xem trước tức thì, nút Lưu, Hủy và Xóa ảnh đại diện.
- **Typography & Styling (P2):**
  - `frontend/src/index.css`: Cài đặt `@fontsource/be-vietnam-pro`, cấu hình `--font-display` và `--font-sans` sang "Be Vietnam Pro".
  - `frontend/src/App.css`: Loại bỏ `@import` Cormorant Garamond; cập nhật `.brand-panel` với hình nền thời trang và overlay xanh rừng WCAG AA.
- **Asset Manifest:** `docs/design/generated-fashion-assets.md` ghi lại chi tiết các ảnh tạo mới và product reference.

---

## 3. Bằng Chứng Kiểm Thử & Tự Động Hóa

### Frontend Automated Gates
- `npm run lint`: **0 lỗi** (ESLint pass sạch).
- `npm test -- --run`: **17/17 tests pass**
  - `auth-p0.test.tsx`: bao phủ single-flight refresh, retry 401, modal hết phiên đúng một lần, guest auth popup, return URL, và không xóa refresh token khi initial restore gặp lỗi mạng/5xx.
  - `navigation-search-avatar.test.tsx`: 4 nhóm kiểm tra HomePage không có duplicate search, CTA/sort đúng, đúng 8 danh mục editorial, ProductsPage contextual headings/relevance sort và ProfilePage upload/xóa avatar.
- `npm run build`: **Thành công** (`tsc -b && vite build` tạo bundle hoàn chỉnh trong ~4 giây, các file woff/woff2 của Be Vietnam Pro được đóng gói độc lập).

### Backend Automated Gates
- `UserAvatarIntegrationTest`: 6/6 tests pass.
- `SearchPostgresIntegrationTest`: 4/4 tests pass trên Testcontainers PostgreSQL 16.
- `mvn clean verify`: **274 tests**, 0 failures, 0 errors, 2 skipped; build JAR thành công.

### Runtime Smoke (2026-10-09)
- `GET /api/actuator/health`: HTTP 200.
- `GET /api/v1/products?size=8&sort=newest`, `/categories`, `/brands`: HTTP 200 trên instance dev hiện có.
- `GET /api/v1/products?q=vai&page=0&size=12&sort=relevance`: HTTP 200, trả 167 kết quả và các kết quả đầu chứa sản phẩm vải/Coolmax đúng ý định tìm kiếm.
- 8 category asset được xác minh magic bytes `RIFF/WEBP`, kích thước thật 900×1200 và checksum SHA-256 trong asset manifest.

---

## 4. Xác Nhận Ràng Buộc & Trạng Thái Git

- **Không tạo branch mới:** Toàn bộ công việc thực hiện trên nhánh `dev`.
- **Không tự ý commit hay push:** Không chạy lệnh `git commit` hay `git push`.
- **Bảo toàn thay đổi của người dùng:** File `frontend/src/components/AuthShell.tsx` giữ nguyên giá trị `"HCL Fashion Shop"`.
- **Không triển khai Phase 10:** Không có bất kỳ dòng code nào về Recommendation algorithm, User Event tracking hay Behavior logging thuộc Phase 10.

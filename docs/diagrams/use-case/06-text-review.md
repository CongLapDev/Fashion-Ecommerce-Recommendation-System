# Use Case Diagram — Text Review

> Review without rendering PlantUML.
> Source diagrams: `*.puml` trong cùng thư mục.

---

## 1. Actors

| Actor | Loại | Mô tả |
|-------|------|-------|
| **Guest** | Primary | Chưa đăng nhập — xem sản phẩm, tìm kiếm, nhận gợi ý fallback, đăng ký/đăng nhập |
| **Customer** | Primary | Đã đăng nhập — mua hàng, quản lý đơn, đánh giá, nhận gợi ý cá nhân hóa |
| **Admin** | Primary | Quản trị viên — quản lý toàn bộ hệ thống |
| **ZaloPay** | External System | Cổng thanh toán sandbox — tạo thanh toán, truy vấn trạng thái |
| **Cloudinary** | External System | Lưu trữ hình ảnh sản phẩm/avatar |
| **Google Identity** | External System | OAuth 2.0 cho login bằng Google |
| **Email Service (SMTP)** | External System | Gửi email bất đồng bộ (xác nhận đơn, thay đổi trạng thái, reset MK) |

> **Không** đưa PostgreSQL, Redis, RabbitMQ vào danh sách actor — đây là infrastructure.

---

## 2. Use Cases theo Actor

### Guest (11 use cases)

| # | Use Case | Ghi chú |
|---|----------|---------|
| G1 | Browse Products | — |
| G2 | Filter / Sort Products | `<<include>>` trong G1 |
| G3 | Search Products | — |
| G4 | View Product Detail | — |
| G5 | View Similar Products | `<<include>>` trong G4 |
| G6 | View Fallback Recommendations | `<<extend>>` homepage + PDP; trả trending/best-seller |
| G7 | Register Account | Khi thành công → merge session events |
| G8 | Login (email/password) | Khi thành công → merge session events |
| G9 | Login with Google | Khi thành công → merge session events |
| G10 | Track Page View Event | Guest gửi `sessionId`; lưu vào `user_events` |
| G11 | Generate Guest Session ID | `<<extend>>` trong G10 khi lần đầu visit (chưa có `sessionId` trong `localStorage`) |

### Customer (27 use cases)

| # | Use Case | Ghi chú |
|---|----------|---------|
| C1 | Manage Profile | — |
| C2 | Manage Addresses | — |
| C3 | Change Password | — |
| C4 | Forgot Password | — |
| C5 | Browse Products | — |
| C6 | Filter / Sort Products | `<<include>>` trong C5 |
| C7 | Search Products | — |
| C8 | View Product Detail | — |
| C9 | View Similar Products | `<<include>>` trong C8 |
| C10 | View Personalized Recommendations | `<<extend>>` trên C8 (PDP section) |
| C11 | Track Impression / Click | Ghi log gợi ý; `<<extend>>` merge session events sau login |
| C12 | Add to Cart | — |
| C13 | Update Cart Item | — |
| C14 | Remove from Cart | — |
| C15 | Add to Wishlist | — |
| C16 | Remove from Wishlist | — |
| C17 | Move Wishlist → Cart | `<<extend>>` trong C15 |
| C18 | **Checkout** _(composite)_ | Gồm C19–C25 bên dưới |
| C19 | Validate Cart | `<<include>>` trong C18 |
| C20 | Validate Inventory | `<<include>>` trong C18 |
| C21 | Select Shipping Method | `<<include>>` trong C18 — STANDARD / EXPRESS |
| C22 | Apply Coupon | `<<include>>` trong C18 _(optional)_ |
| C23 | Process Payment | `<<include>>` trong C18 — extends COD hoặc ZaloPay |
| C24 | Pay with COD | `<<extend>>` từ C23 khi `paymentMethod = COD` |
| C25 | Pay with ZaloPay | `<<extend>>` từ C23 khi `paymentMethod = ZALOPAY` — tương tác ZaloPay API |
| C26 | Create Order | `<<include>>` trong C18 — Atomic transaction + Pessimistic Locking |
| C27 | View Order History | — |
| C28 | View Order Detail | `<<extend>>` trong C27 |
| C29 | Cancel Order | `<<extend>>` trong C28 — chỉ khi `status ∈ {PENDING, CONFIRMED}` |
| C30 | Write Review | — |
| C31 | View Notifications | — |
| C32 | Query Payment Status | `<<include>>` trong C25 — polling / redirect callback |

> Customerke thua tu Guest nên cũng có thể truy cập các UC của Guest (Browse, Search, v.v.)
> Khách là Guest sau khi login → session events được merge (C merge events trên)

### Admin (22 use cases)

| # | Use Case | Ghi chú |
|---|----------|---------|
| A1 | CRUD Products | — |
| A2 | CRUD Variants | `<<include>>` trong A1 |
| A3 | Upload Product Image | `<<include>>` trong A1 — tương tác Cloudinary |
| A4 | Delete Product Image | `<<extend>>` trong A1 |
| A5 | CRUD Categories | — |
| A6 | CRUD Brands | — |
| A7 | View Inventory | — |
| A8 | Update Inventory | — |
| A9 | View Low Stock Alerts | `<<extend>>` trong A7 với filter `lowStock=true` |
| A10 | View All Orders | — |
| A11 | View Order Detail | `<<include>>` trong A10 |
| A12 | Update Order Status | Theo state machine: `PENDING→CONFIRMED→PROCESSING→SHIPPED→DELIVERED→COMPLETED`, nhánh `CANCELLED`/`RETURNED` |
| A13 | Process Return | `<<extend>>` từ A12 — `DELIVERED→RETURNED` |
| A14 | View User List | — |
| A15 | Ban / Activate User | — |
| A16 | CRUD Coupons | — |
| A17 | View Pending Reviews | — |
| A18 | Approve / Reject Review | — |
| A19 | View Dashboard | — |
| A20 | View Stats Overview | `<<include>>` trong A19 |
| A21 | View Revenue Report | `<<include>>` trong A19 |
| A22 | View Top Products | `<<include>>` trong A19 |

---

## 3. External System Interactions

| External Actor | Triggering UC | Direction | Mô tả |
|----------------|---------------|-----------|--------|
| **ZaloPay** | C25 Pay with ZaloPay | System → External | `POST /v1/create` (tạo thanh toán sandbox), `GET /v1/query` (kiểm tra trạng thái) |
| **Cloudinary** | A3 Upload Product Image | System → External | Upload/delete hình ảnh sản phẩm, avatar |
| **Google Identity** | G9 Login with Google | External → System | Verify Google ID token → trả user info |
| **Email Service (SMTP)** | C26 Create Order, A12 Update Order Status, C4 Forgot Password | System → External | Gửi email xác nhận đơn hàng, thay đổi trạng thái, reset password (bất đồng bộ qua RabbitMQ) |

---

## 4. Mối quan hệ <<include>> / <<extend>> tổng hợp

### Include (bắt buộc khi thực hiện UC cha)

| UC cha | Include | Ghi chú |
|--------|---------|---------|
| Browse Products | Filter / Sort | Luôn hiển thị options lọc |
| View Product Detail | View Similar Products | Luôn hiển thị section sản phẩm tương tự |
| Checkout | Validate Cart | Bắt buộc kiểm tra cart trước |
| Checkout | Validate Inventory | Kiểm tra tồn kho trước khi tạo đơn |
| Checkout | Select Shipping Method | Bắt buộc chọn STANDARD hoặc EXPRESS |
| Checkout | Apply Coupon | Optional — chỉ khi user nhập coupon |
| Checkout | Process Payment | Bắt buộc qua 1 trong 2 nhánh |
| Checkout | Create Order | Atomic transaction cuối cùng |
| Process Payment → ZaloPay | Query Payment Status | ZaloPay cần redirect + polling status |
| CRUD Products | Upload Product Image | Upload ảnh khi tạo/sửa sản phẩm |
| View All Orders | View Order Detail | Click vào đơn → xem chi tiết |
| View Dashboard | Stats, Revenue, Top Products | Dashboard gồm 3 phần |
| Login / Register | Merge Session Events | Merge Guest events → user profile |
| Process Payment → ZaloPay | tương tác ZaloPay API | External |

### Extend (chỉ thực hiện khi điều kiện thỏa)

| UC cha | Extend | Điều kiện |
|--------|--------|-----------|
| View Product Detail | View Personalized Recommendations | User đã đăng nhập |
| View Product Detail | View Fallback Recommendations | User là Guest |
| Orders | Cancel Order | `status ∈ {PENDING, CONFIRMED}` |
| Order Detail | Cancel Order | `status ∈ {PENDING, CONFIRMED}` |
| View Inventory | View Low Stock Alerts | Query param `lowStock=true` |
| Process Payment | Pay with COD | `paymentMethod = COD` |
| Process Payment | Pay with ZaloPay | `paymentMethod = ZALOPAY` |
| Move Wishlist → Cart | — | Từ Wishlist, chọn variant |
| Create Order (async) | Send Email | Sau khi transaction thành công |
| Update Order Status (async) | Send Email | Khi trạng thái thay đổi |

---

## 5. ⚠️ Cần xác nhận

Dưới đây là các điểm cần xác nhận trước khi sử dụng diagram trong báo cáo:

| # | Vấn đề | Chi tiết | Khuyến nghị |
|---|--------|----------|-------------|
| 1 | **Google Login — scope xác thực** | UC `Login with Google` cần verify ID token ở **backend** qua Google's tokeninfo endpoint (không chỉ decode JWT ở client). Backend nhận `idToken` từ frontend, gọi `https://oauth2.googleapis.com/tokeninfo?id_token=...` để xác minh, sau đó tạo JWT của hệ thống. | ✅ Đã xác nhận — backend verify server-side. |
| 2 | **Forgot Password — async email** | UC `Forgot Password` gửi email reset password qua RabbitMQ async — cùng pattern với order confirmation và status update emails. | ✅ Đã xác nhận — async qua RabbitMQ. |
| 3 | **Merge Session Events — timing** | `Merge Session Events to User` là `<<include>>` trong Login/Register — thực hiện **đồng bộ** trong cùng request, sau khi verify credentials, trong service layer. merge chạy TRƯỚC khi trả response login → hành vi Guest được gắn vào user profile ngay lập tức. Không phải async. | ✅ Đã xác nhận — synchronous, trong cùng transaction/request. |
| 4 | **Cancel Order — ai gửi email?** | UC `Cancel Order` extend `Send Email` — nhưng `Cancel Order` do Customer thực hiện, còn email send async. Actor thực tế: ai trigger email? | Rõ ràng: System trigger email sau khi cancel transaction thành công (không phải Customer gửi email trực tiếp). |
| 5 | **Review Status mặc định** | DB schema default đã sửa thành `'PENDING'` (sửa bug từ `'APPROVED'`). Admin cần approve/reject trước khi review hiển thị công khai. | ✅ Đã fix — default `'PENDING'` trong V6 SQL. |
| 6 | **Search page personalization** | Không. Personalized rec chỉ ở PDP và Homepage. Search dùng relevance cơ bản (text match + filter), không personalized scoring. | ✅ Đã xác nhận — thêm vào Out of Scope. |

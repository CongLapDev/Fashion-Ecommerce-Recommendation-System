# Sitemap — HCL Fashion E-Commerce

> Danh sách đầy đủ trang theo đúng use case đã chốt trong [`../diagrams/use-case/`](../diagrams/use-case/) (Guest 13 UC, Customer 33 UC, Admin 23 UC).
> Mỗi trang được truy vết về mã use case (G*/C*/A*) trong [`06-text-review.md`](../diagrams/use-case/06-text-review.md).

---

## 1. Quy ước route

| Ký hiệu | Ý nghĩa |
|---------|---------|
| 🌐 | Public — Guest và Customer đều truy cập |
| 🔒 | Yêu cầu đăng nhập (`ROLE_CUSTOMER`) |
| 🛡️ | Yêu cầu `ROLE_ADMIN` |
| `:param` | Route param |

SPA React + React Router. Route guard theo JWT role; Guest bị redirect `/login?redirect=...` khi truy cập route 🔒.

---

## 2. Guest / Public (🌐)

| # | Trang | Route | Use case |
|---|-------|-------|----------|
| 1 | **Trang chủ** | `/` | G1, G6 (pool `rec:trending` + session re-rank), C10 (personalized nếu đã login), G12/G13 (`X-Session-Id`) |
| 2 | **Danh sách sản phẩm** | `/products` | G1 Browse, G2 Filter/Sort |
| 3 | Danh sách theo danh mục | `/category/:slug` | G1, G2 |
| 4 | **Kết quả tìm kiếm** | `/search?q=` | G3 Search (relevance cơ bản, **không** personalized) |
| 5 | **Chi tiết sản phẩm** | `/products/:slug` | G4 PDP, G5 Similar Products (include), G6/C10 rec section |
| 6 | Giỏ hàng | `/cart` | Guest xem được cart local; checkout yêu cầu login |
| 7 | **Đăng nhập** | `/login` | G10 Login (email/password), G11 Login with Google |
| 8 | **Đăng ký** | `/register` | G7 Register Account (không auto-login) |
| 9 | **Xác minh email** | `/verify-email?token=` | G8 Verify Email — trang React chỉ mở, user bấm xác nhận mới POST token |
| 10 | Gửi lại email xác minh | `/resend-verification` | G9 Resend Verification (rate limit) |
| 11 | Quên mật khẩu | `/forgot-password` | C4 Forgot Password (entry public) |
| 12 | Đặt lại mật khẩu | `/reset-password?token=` | C4 (bước 2, token one-time) |
| 13 | Trang tĩnh | `/about`, `/policy/shipping`, `/policy/return`, `/contact` | — (hỗ trợ, không thuộc UC) |
| 14 | 404 / 403 | `/404`, `/403` | — |

---

## 3. Customer (🔒)

### 3.1 Mua sắm

| # | Trang | Route | Use case |
|---|-------|-------|----------|
| 15 | **Giỏ hàng** | `/cart` | C12 Add, C13 Update, C14 Remove from Cart |
| 16 | **Checkout** | `/checkout` | C18 Checkout — C19 Validate Cart, C20 Validate Inventory, C21 Shipping Method (STANDARD/EXPRESS), C22 Apply Coupon, C23 Process Payment (C24 COD / C25 ZaloPay), C26 Create Order |
| 17 | Đang chờ thanh toán ZaloPay | `/checkout/payment/:orderCode` | C25 — redirect sang ZaloPay, chờ webhook (C32) / reconciliation (C33) |
| 18 | Đặt hàng thành công | `/checkout/success/:orderCode` | C26 Create Order |
| 19 | Thanh toán thất bại | `/checkout/failed/:orderCode` | C25/C32 kết quả FAILED |
| 20 | **Wishlist** | `/wishlist` | C15 Add, C16 Remove, C17 Move Wishlist → Cart (phải chọn variant) |

### 3.2 Tài khoản

| # | Trang | Route | Use case |
|---|-------|-------|----------|
| 21 | Tổng quan tài khoản | `/account` | — (hub) |
| 22 | **Thông tin cá nhân** | `/account/profile` | C1 Manage Profile |
| 23 | **Địa chỉ giao hàng** | `/account/addresses` | C2 Manage Addresses |
| 24 | **Đổi mật khẩu** | `/account/password` | C3 Change Password |
| 25 | **Lịch sử đơn hàng** | `/account/orders` | C27 View Order History |
| 26 | **Chi tiết đơn hàng** | `/account/orders/:orderCode` | C28 View Order Detail, C29 Cancel Order (chỉ khi `status ∈ {PENDING, CONFIRMED}`) |
| 27 | **Đánh giá của tôi** | `/account/reviews` | C30 Write Review (sau khi mua; review khởi tạo `PENDING`) |
| 28 | **Thông báo** | `/account/notifications` | C31 View Notifications (fetch khi mở, không realtime) |

> C11 Track Impression/Click (Should Have) là **request nền**, không phải trang riêng — chạy trên Trang chủ và PDP sau khi rec section render.

---

## 4. Admin (🛡️) — prefix `/admin`

### 4.1 Dashboard

| # | Trang | Route | Use case |
|---|-------|-------|----------|
| 29 | **Dashboard** | `/admin` | A19 View Dashboard — include A20 Stats Overview, A21 Revenue Report, A22 Top Products |

### 4.2 Catalog

| # | Trang | Route | Use case |
|---|-------|-------|----------|
| 30 | Danh sách sản phẩm | `/admin/products` | A1 CRUD Products |
| 31 | Tạo / sửa sản phẩm | `/admin/products/new`, `/admin/products/:id/edit` | A1, A3 Upload Image (Cloudinary), A4 Delete Image |
| 32 | Quản lý biến thể | `/admin/products/:id/variants` | A2 CRUD Variants |
| 33 | Danh mục | `/admin/categories` | A5 CRUD Categories |
| 34 | Thương hiệu | `/admin/brands` | A6 CRUD Brands |

### 4.3 Inventory

| # | Trang | Route | Use case |
|---|-------|-------|----------|
| 35 | **Tồn kho** | `/admin/inventory` | A7 View Inventory, A8 Update Inventory (giữ `0 ≤ reserved ≤ quantity`) |
| 36 | Sắp hết hàng | `/admin/inventory?lowStock=true` | A9 View Low Stock Alerts (extend A7) |

### 4.4 Orders

| # | Trang | Route | Use case |
|---|-------|-------|----------|
| 37 | **Tất cả đơn hàng** | `/admin/orders` | A10 View All Orders |
| 38 | **Chi tiết đơn** | `/admin/orders/:orderCode` | A11 View Order Detail, A12 Update Order Status (chỉ hiện transition hợp lệ), A13 Process Return (`DELIVERED → RETURNED`, Should Have) |

### 4.5 Users & Recommendation

| # | Trang | Route | Use case |
|---|-------|-------|----------|
| 39 | **Người dùng** | `/admin/users` | A14 View User List, A15 Ban/Activate User |
| 40 | Chi tiết người dùng | `/admin/users/:id` | A15, **A23 Recompute User Preference** — nút "Chạy job ngay lập tức", đồng bộ, ghi đè candidate cache |

### 4.6 Promotions & Moderation

| # | Trang | Route | Use case |
|---|-------|-------|----------|
| 41 | **Mã giảm giá** | `/admin/coupons` | A16 CRUD Coupons |
| 42 | **Kiểm duyệt đánh giá** | `/admin/reviews` | A17 View Pending Reviews, A18 Approve/Reject Review (approve → cập nhật rating aggregate đồng bộ) |

---

## 5. Cây điều hướng

```
/                                  🌐 Trang chủ (hero + Recommendation)
├── /products                      🌐 Danh sách sản phẩm (filter sidebar)
├── /category/:slug                🌐
├── /search?q=                     🌐
├── /products/:slug                🌐 PDP (+ Similar + Rec)
├── /cart                          🌐/🔒
├── /checkout                      🔒
│   ├── /payment/:orderCode        🔒 (ZaloPay pending)
│   ├── /success/:orderCode        🔒
│   └── /failed/:orderCode         🔒
├── /wishlist                      🔒
├── /login  /register              🌐
├── /verify-email  /resend-verification   🌐
├── /forgot-password  /reset-password     🌐
├── /account                       🔒
│   ├── /profile   /addresses   /password
│   ├── /orders    /orders/:orderCode
│   ├── /reviews
│   └── /notifications
├── /admin                         🛡️ Dashboard
│   ├── /products (+/new, /:id/edit, /:id/variants)
│   ├── /categories  /brands
│   ├── /inventory (?lowStock=true)
│   ├── /orders  /orders/:orderCode
│   ├── /users   /users/:id
│   ├── /coupons
│   └── /reviews
└── /about  /policy/*  /contact  /404  /403
```

---

## 6. Tổng kết

| Nhóm | Số trang |
|------|---------:|
| Guest / Public | 14 |
| Customer | 14 |
| Admin | 14 |
| **Tổng** | **42** |

**Điểm bám use case cần chú ý khi code UI:**

- Trang chủ và PDP là **hai nơi duy nhất** có Recommendation section. Search **không** personalized (đã chốt Out of Scope).
- Guest/Customer cold-start dùng `rec:trending` TTL 15 phút làm pool và có thể session re-rank; Customer có snapshot dùng personalized candidate pool.
- Nút "Hủy đơn" chỉ render khi `status ∈ {PENDING, CONFIRMED}`.
- Admin Update Order Status chỉ hiện các transition hợp lệ theo state machine, không cho sửa tùy ý.
- Wishlist → Cart bắt buộc bước chọn size/color vì wishlist ở cấp Product, cart ở cấp Variant.

---

*Sitemap v1.0 — 2026-08-30*

# Sitemap thực tế — 17/10/2026

Nguồn duy nhất để xác định route đã chạy: [App.tsx](../../frontend/src/App.tsx). Không suy từ sitemap dự kiến rằng một trang đã có.

| Quyền | Route | Trang/chức năng |
|---|---|---|
| Public | / | Home + RecommendationSection |
| Public | /products | Catalog/search/filter bằng query params, không có route /search riêng |
| Public | /products/:slug | PDP, review, recommendation theo context |
| Public | /cart | Guest local / Customer server cart |
| Public | /login, /register | Auth |
| Public | /verify-email, /resend-verification | Xác minh có thao tác chủ động |
| Public | /forgot-password, /reset-password | Reset email/token |
| Public | /payment/return | ZaloPay browser return |
| Authenticated | /account/profile, /account/addresses, /account/password | Tài khoản |
| Authenticated | /wishlist, /checkout | Mua sắm |
| Authenticated | /account/orders, /account/orders/:id | Đơn theo UUID, không phải orderCode |
| Admin | /admin/catalog | Catalog/category/brand/tag/variant/ảnh trên cùng page |
| Admin | /admin/inventory | Kho |
| Admin | /admin/coupons | Coupon |
| Admin | /admin/orders | Đơn và thao tác quản trị |
| Admin | /admin/reviews | Moderation |
| Wildcard | * | Redirect Home, không render trang 404/403 riêng |

Tổng **23 route có path cụ thể**; không tính wrapper guards và wildcard. Public 11, authenticated 7, Admin 5.

Chưa có /admin/users, /admin dashboard, /account/reviews, /account/notifications, /category/:slug, /search, các route checkout success/failed/payment riêng hoặc trang policy/contact/about độc lập. Footer/marketing link không tạo ra chức năng backend hay route đã triển khai. Admin recompute là API-only.

Recommendation chỉ đặt tại Home/PDP; search không personalized. Hook đợi Auth ready, khóa request theo userId/session/context/exclusion; thay identity/route sẽ bỏ response cũ. Không polling/refetch mỗi event khi widget đang mount; request mới lấy thứ tự mới.

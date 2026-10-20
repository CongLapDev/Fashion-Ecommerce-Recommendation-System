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
| Admin | /admin/returns | Danh sách yêu cầu hoàn hàng, lọc/tìm kiếm/phân trang; badge pending trong layout |
| Admin | /admin/returns/:id | Chi tiết khách/đơn, approve/reject có expectedVersion (11B-2) |
| Admin | /admin/users | Danh sách tài khoản, tìm/lọc và phân trang (11C) |
| Admin | /admin/users/:id | Hồ sơ/đơn gần đây, ban/restore có lý do, lịch sử và recompute Tầng 1 (11C) |
| Wildcard | * | Redirect Home, không render trang 404/403 riêng |

Tổng **27 route có path cụ thể** sau 11C ngày 21/10/2026; không tính wrapper guards và wildcard. Public 11, authenticated 7, Admin 9. Chi tiết đơn Customer hiện có nút/trạng thái hoàn hàng, không thêm route riêng.

Chưa có /admin dashboard, /account/reviews, /account/notifications, /category/:slug, /search, các route checkout success/failed/payment riêng hoặc trang policy/contact/about độc lập. Footer/marketing link không tạo ra chức năng backend hay route đã triển khai. Admin recompute có UI tại chi tiết người dùng từ 11C, không có nút batch toàn hệ thống.

Recommendation chỉ đặt tại Home/PDP; search không personalized. Hook đợi Auth ready, khóa request theo userId/session/context/exclusion; thay identity/route sẽ bỏ response cũ. Không polling/refetch mỗi event khi widget đang mount; request mới lấy thứ tự mới.

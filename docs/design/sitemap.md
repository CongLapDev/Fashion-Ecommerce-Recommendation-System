# Sitemap thực tế — 23/10/2026

Nguồn duy nhất để xác định route đã chạy: [App.tsx](../../frontend/src/App.tsx). Không suy từ sitemap dự kiến rằng một trang đã có.

32 routes có path cụ thể trên `feature/admin-catalog-refactor`, chưa tính fallback `*` và wrapper guards; dev trước refactor có29. Ba route mới thuộc luồng Catalog đã được [Chrome HTTP smoke](../progress/2026-10-23-admin-catalog-refactor.md) kiểm chứng. Các trang Customer Return, Admin Returns/Users/Dashboard/Recommendations có bằng chứng lịch sử trong [smoke11F](../progress/2026-10-21-phase-11f-acceptance.md). Badge return là polling số REQUESTED, không phải push notification.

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
| Admin | /admin/catalog | Bảng sản phẩm, cảnh báo thiếu ảnh/biến thể và phân trang |
| Admin | /admin/catalog/products/new | Soạn thông tin/ảnh trên một trang; thiết lập thẻ ảnh+tên màu trước, thêm từng size/SKU; Lưu bản nháp hoặc Lưu và mở bán, hoàn tất mới chuyển sang edit |
| Admin | /admin/catalog/products/:id/edit | Thông tin cơ bản, ảnh, SKU và điều kiện xuất bản; tải trực tiếp theo ID |
| Admin | /admin/catalog/references | Danh mục/thương hiệu/tag; form thêm/sửa trong drawer |
| Admin | /admin | Dashboard kinh doanh, operations COD, báo cáo theo kỳ, CSV (11D) |
| Admin | /admin/recommendations | Exposure/click/CTR theo kỳ/placement/pool, Top samples và coverage hiện tại (11E) |
| Admin | /admin/inventory | Kho |
| Admin | /admin/coupons | Coupon |
| Admin | /admin/orders | Đơn và thao tác quản trị |
| Admin | /admin/reviews | Moderation |
| Admin | /admin/returns | Danh sách yêu cầu hoàn hàng, lọc/tìm kiếm/phân trang; badge pending trong layout |
| Admin | /admin/returns/:id | Chi tiết khách/đơn, approve/reject có expectedVersion (11B-2) |
| Admin | /admin/users | Danh sách tài khoản, tìm/lọc và phân trang (11C) |
| Admin | /admin/users/:id | Hồ sơ/đơn gần đây, ban/restore có lý do, lịch sử và recompute Tầng 1 (11C) |
| Wildcard | * | Redirect Home, không render trang 404/403 riêng |

Tổng **32 route có path cụ thể**: Public11, authenticated7, Admin14; cộng wildcard có33 khai báo `path` trong App.tsx. Tất cả4 route Catalog đều qua AdminRoute và AdminLayout; references dùng query `tab=categories|brands|tags`, không phải ba route riêng. Chi tiết đơn Customer có nút/trạng thái hoàn hàng, không thêm route riêng.

Chưa có /account/reviews, /account/notifications, /category/:slug, /search, các route checkout success/failed/payment riêng hoặc trang policy/contact/about độc lập. Footer/marketing link không tạo ra chức năng backend hay route đã triển khai. Admin recompute có UI tại chi tiết người dùng từ 11C, không có nút batch toàn hệ thống.

Đối chiếu5548359 ngày05/11: recommendation tại Home/PDP, popup ADD_TO_CART và /cart; search không personalized. Header vào /cart trực tiếp, không drawer. Card nhiều variant mở dialog chọn; thành công mở popup với4 gợi ý readonly. /cart theo banner → cart/tạm tính → đã xem → gợi ý theo giỏ → bán chạy → tiếp tục; không route mới cho popup/history. Hook đợi auth ready, loại response cũ khi identity/context đổi; cart membership đổi refresh, quantity-only giữ rail. [Navigation cập nhật](../diagrams/ui/01-storefront-navigation.puml), [contract](../requirements/10-cart-recommendation-upgrade.md).

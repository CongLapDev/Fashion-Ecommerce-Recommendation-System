# Danh mục màn hình và hành vi giao diện

Đối chiếu [App.tsx](../../frontend/src/App.tsx) và pages/components ngày24/10/2026. Có32 path cụ thể:11 public,7 authenticated,14 Admin; wildcard về Home. Đây là đặc tả màn hình từ source, không phải browser/accessibility audit mới. Thiết kế theo [DESIGN.md](../../DESIGN.md), [design system](design-system.md); xem thêm [sitemap](sitemap.md).

## 1. Public và tài khoản

| # | Route | Hành động chính | Trạng thái và giới hạn |
|---:|---|---|---|
| 01 | `/` | Xem Home và gợi ý | Đợi auth ready, cache/fallback; GET không tự ghi VIEW |
| 02 | `/products` | Search, category, brand, giá, sort, page | Query trong URL; loading/empty/error; không personalized search |
| 03 | `/products/:slug` | Gallery/zoom, ảnh màu, size, số lượng, cart/wishlist/review | Chọn variant hợp lệ trước mua; mô tả gập mở; gợi ý theo context |
| 04 | `/cart` | Đổi số lượng, xóa, login/checkout | Guest local và Customer API; giỏ không giữ kho; merge có thể lỗi |
| 05 | `/login` | Email/password hoặc Google | Invalid, banned, unverified, network error; không in raw token |
| 06 | `/register` | Tạo tài khoản | Validation/busy/email follow-up; chưa verified không mặc định ACTIVE |
| 07 | `/verify-email` | Thao tác xác minh token | Expired/used/invalid, hướng dẫn gửi lại; không lộ token |
| 08 | `/resend-verification` | Nhập email, yêu cầu gửi lại | Cooldown/rate limit và phản hồi theo contract |
| 09 | `/forgot-password` | Yêu cầu reset qua email | Không suy ra user có tồn tại từ phản hồi; cooldown/limit |
| 10 | `/reset-password` | Token và mật khẩu mới | One-time/expiry/validation; không tăng securityVersion hiện tại |
| 11 | `/payment/return` | Browser return, verify/reconcile | Query browser không tự xác nhận PAID; pending/resume/error |
| 12 | `/account/profile` | Tên, điện thoại, avatar | Auth, upload/validation/error; asset ngoài DB transaction |
| 13 | `/account/addresses` | Thêm/sửa/xóa/đặt mặc định | Ownership và field bắt buộc |
| 14 | `/account/password` | Mật khẩu hiện tại và mới | Revoke refresh; không tuyên bố access JWT bị chặn ngay |
| 15 | `/wishlist` | Lưu/bỏ sản phẩm, mở chi tiết | Auth, empty/error; không giữ kho |
| 16 | `/checkout` | Địa chỉ, ship, coupon, note, payment | Kiểm lại giá/kho/coupon; busy/provider/compensation |
| 17 | `/account/orders` | Xem danh sách và chi tiết | Ownership, loading/empty; order status khác payment status |
| 18 | `/account/orders/:id` | Snapshot/history, hủy/resume, review/return | Eligibility/reason; APPROVED không là REFUNDED |

## 2. Admin

Tất cả qua ProtectedRoute → AdminRoute → AdminLayout; backend tiếp tục kiểm ROLE_ADMIN. Không vẽ trang403/404 riêng vì wildcard hiện redirect Home.

| # | Route | Hành vi | Trạng thái và giới hạn |
|---:|---|---|---|
| 19 | `/admin` | Kỳ/asOf, KPI, Recharts, operations, CSV | Sales/return khác kỳ; stale/export guard; low-stock link có filter |
| 20 | `/admin/recommendations` | Kỳ/placement/pool, CTR/top/coverage | Zero/no data/error; CTR chưa chứng minh causal uplift |
| 21 | `/admin/users` | Search, role/status/verified/date, page | UTC filter, empty/error; quyền kiểm ở server |
| 22 | `/admin/users/:id` | Profile/orders/history, ban/restore/recompute | Reason/version, self/last-admin guard; busy/cold candidate |
| 23 | `/admin/returns` | Status/search/page | Badge REQUESTED polling, không push |
| 24 | `/admin/returns/:id` | Contact/snapshot, approve/reject | Xác nhận hàng đạt, reason/version409; không refund payment |
| 25 | `/admin/catalog` | Search/status/page, tạo/sửa | Cảnh báo thiếu assets, admin scope có inactive |
| 26 | `/admin/catalog/products/new` | Basic, staged images/colors/SKU, lưu | Một trang, nhiều request/checkpoint; partial failure/retry |
| 27 | `/admin/catalog/products/:id/edit` | Detail trực tiếp, basic/assets/SKU/publish | Dirty guard, asset API cập nhật trực tiếp, đổi ảnh màu có thể lỗi một phần |
| 28 | `/admin/catalog/references` | Query tab category/brand/tag, drawer | Giữ đầy đủ payload; phân biệt deactivate và FK delete |
| 29 | `/admin/inventory` | Search/availability filter, sửa quantity | Quantity≥reserved; expectedVersion409, cần readback |
| 30 | `/admin/coupons` | Form/active/điều kiện | Server validation, usedCount/quota/version |
| 31 | `/admin/orders` | Queues, thao tác trên dòng, drawer/history | Poll30s khi visible; COD xác nhận đã thu tiền;409 refresh |
| 32 | `/admin/reviews` | Pending/detail/moderation | Aggregate theo product, guard trạng thái terminal |

## 3. Mẫu tương tác chung và kiểm chứng

| Trạng thái | Hành vi cần giữ | Nguồn kiểm chứng |
|---|---|---|
| Loading | Feedback rõ, tránh submit lặp khi đang xử lý | Page/component tests |
| Empty | Giải thích filter/no data; không gọi là backend fail | List/search/dashboard tests |
| Validation | Message gần field, giữ input đã sửa | Form/dialog tests |
| Network/server error | Feedback và retry/readback phù hợp, không giả success | API/page failure tests |
|401 | Refresh một lần khi phù hợp; login lại khi invalid | Auth/client tests |
|403 | Không tự đổi role hoặc bypass UI | Backend security tests |
|409 | Reload state rồi quyết định; không blind write | Inventory/return/user/order tests |
| Lỗi chuỗi nhiều request | Giữ checkpoint đã xác nhận, chỉ rõ bước thất bại | Catalog create/color-image tests |
| Navigation | Dirty warning khi cần, ScrollToTop theo route | Catalog/UX tests và source |

Đây là danh mục review nhất quán, không suy mọi trang đã đạt cùng mức UX từ một dòng trong bảng. Xem [test report](../testing/01-comprehensive-testing-report.md) cho tên test và mức bằng chứng.

## 4. Bố cục để mô tả trong luận văn

- Storefront: header/navigation → nội dung → footer. PDP desktop có gallery và khối thông tin/giá/màu/size/action; responsive theo CSS. Thumbnail màu đổi ảnh chính, zoom riêng; phóng lớn không tạo thêm chi tiết của ảnh gốc.
- Admin: topbar → sidebar theo nhóm → workspace; filter/table/page kết hợp drawer/dialog. Workbench cho phép thao tác hợp lệ ngay trên dòng và vẫn giữ trang/lọc.
- Catalog create: basic/images/colors/variants/publishing cùng màn hình. Chọn thuộc tính trước SKU, HEX nâng cao, size chip/custom, có không phân màu/size.
- Báo cáo: legend có mẫu cột/đường, tiền và số đơn khác đơn vị; payment-method mix khác status mix. Tooltip/accessible label cần kiểm thực tế.

[Storefront navigation](../diagrams/rendered/ui/01-storefront-navigation.svg), [Admin navigation](../diagrams/rendered/ui/02-admin-navigation.svg), [Customer journey](../diagrams/rendered/activity/06-customer-purchase-journey.svg), [Admin workbench](../diagrams/rendered/activity/07-admin-order-workbench.svg), [frontend components](../diagrams/rendered/architecture/14-frontend-components.svg).

## 5. Ảnh giao diện và khả năng tiếp cận

Đợt này không tạo ảnh chụp UI giả. Dùng evidence đúng commit/profile trong progress; trước khi nộp Word, chụp các màn đại diện trên runtime và che PII/token. Kiểm keyboard/tab/focus/Escape, dialog label, contrast, zoom200%, mobile overflow và screen reader. Audit này chưa chạy đầy đủ, không tự ghi “WCAG compliant”.

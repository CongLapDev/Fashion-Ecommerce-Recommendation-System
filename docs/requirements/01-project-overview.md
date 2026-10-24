# 01 — Phạm vi chức năng hiện hành — 24/10/2026

Mốc source hiện hành `d123adf`, nhánh `feature/admin-catalog-refactor`; baseline Phase11 trước đó `614616f`. [Hiện trạng](../current-system.md), [API](../api/01-current-api.md), [sitemap](../design/sitemap.md), [bộ sơ đồ](../diagrams/README.md). Báo cáo11F là bằng chứng theo mốc, không tự xác nhận production. [35 đặc tả use case](07-use-case-catalog.md), [RTM](08-traceability-matrix.md), [NFR](09-nonfunctional-requirements.md) bổ sung cho phạm vi này.

Bổ sung hiện hành trên `feature/admin-catalog-refactor` (implementation9f9725f, chưa merge dev): Admin Catalog có bốn màn hình list/create DRAFT/edit/references; detail admin theo ID gồm variant inactive. Checklist ảnh chính/SKU active chỉ được enforce ở UI khi chuyển sang ACTIVE từ trạng thái khác; vẫn sửa được ACTIVE cũ thiếu tài nguyên. Tham chiếu giữ đầy đủ payload; quản lý tồn tại Inventory riêng. Không thêm schema, module dependency hay guard backend. [Thiết kế chi tiết](../detailed_design.md#admin-catalog--refactor-23102026), [nghiệm thu](../progress/2026-10-23-admin-catalog-refactor.md).

| Nhóm | Đã triển khai | Giới hạn |
|---|---|---|
| Auth/User | Register/verify/resend, password/Google ID-token login, refresh/logout/reset, profile/avatar/address; Admin users/list/detail/ban/restore/audit/securityVersion | Chưa có2FA, cấp role từ Admin hoặc notification center tổng quát |
| Catalog/Stock/Coupon | CRUD/search/filter/variants/images, stock/version, reserve/consume/release, coupon validate/usage/category restrictions | Không có search engine ngoài PostgreSQL hoặc personalized search ranking |
| Cart/Wishlist | Guest localStorage, Customer DB/merge, quantity/remove và wishlist | Không có backend mutation riêng wishlist→cart |
| Checkout/Order/Return | COD/ZaloPay, history/cancel/fulfill/expiry; toàn đơn delivered/completed+PAID gửi return trong7 ngày, admin quyết định, restock/coupon receipts | Không carrier thật, partial return, return shipping workflow hoặc tự chuyển tiền hoàn |
| Review | Purchase eligibility, PENDING→APPROVED/REJECTED, aggregate transaction | RETURNED không tạo review mới; giữ review đã viết; không tự mở lại moderation |
| Recommendation | Hai tầng/hybrid5 tín hiệu/session/diversity/PDP1:2; recompute UI, scheduler/freshness opt-in/RAM sweeper; signed telemetry/CTR/coverage | Không ML/A-B hoặc bằng chứng causal conversion uplift; telemetry không feed scoring |
| Admin dashboard | Finance SALE/RETURN, COD PENDING, review/return badges, low/out SKU links, CSV BOM, Recharts/day/growth/payment donut | Polling30s, không WebSocket; asOf không là time-travel mọi bảng mutable |
| Hạ tầng | FlywayV1–V22; local PG16/Redis7/RabbitMQ3.13; tests và integration harness | Deployment files hiện có không chứng minh production chạy; không tự migrate/reset |

UX tiếp theo ở `d123adf`: tạo sản phẩm trên một trang, ảnh staging/thẻ màu, size và SKU gợi ý; chuỗi lưu DRAFT→assets→variants→ACTIVE có checkpoint, không transaction xuyên HTTP. PDP chọn màu qua ảnh, có zoom/source ảnh lớn và mô tả gập mở. Xem [hướng dẫn Admin](../user-guide/02-admin-guide.md), [screen catalog](../design/01-screen-behavior-catalog.md).

## Quy tắc commerce cần giữ đúng trong sơ đồ

PENDING→CONFIRMED→PROCESSING→SHIPPED→DELIVERED→COMPLETED; Customer chỉ hủy PENDING/CONFIRMED. COMPLETED thủ công, chưa tự complete theo lịch. RETURNED chỉ qua OrderReturn.approve, không generic status update. Consume reserved tại DELIVERED, không tại payment SUCCESS.

Return request dùng firstDeliveredAt, 0..7×24h, owned/PAID/chưa có hồ sơ; một hồ sơ/toàn đơn. Approve atomic với khóa Order→Return→Inventory(UUID tăng)→Coupon; quantity cộng, reserved giữ nguyên, usedCount giảm một lần; paymentStatus vẫn PAID. Reject giữ Order/kho/coupon và bắt buộc lý do. Không xác nhận đã hoàn tiền.

Cancel/late success có thể ghi paymentStatus REFUNDED để xử lý thủ công, không gọi provider refund. Checkout DB core commit trước provider; lỗi create có compensation riêng. Shipping STANDARD30.000đ (miễn từ subtotal500.000đ), EXPRESS50.000đ; total=subtotal+shipping-discount.

## Gợi ý, báo cáo và bảo mật

Guest/cold dùng trending/catalog fallback; cache miss trả fallback ngay và enqueue async khi phù hợp. Admin recompute đồng bộ ở chi tiết tài khoản. Sweeper60s chỉ quét RAM dirty state; batch6h là job riêng; mặc định flags false. [Spec09](../architecture/09-two-tier-recommendation-engine.md) sở hữu công thức, không nhân bản công thức khác ở đây.

Signed telemetry chỉ Customer ACTIVE/verified không có ROLE_ADMIN; impression50%/1s với ảnh loaded/tab visible, fast-click có implicit impression; backend idempotent HMAC/JWT/TTL/Redis limiter. Admin CTR là clicked impressions/impressions theo LIVE cohort, coverage schema2; không fake legacy backfill.

Ban serialize ACTIVE admin set, chặn self/last admin, tăng securityVersion và xóa refresh. JWT mỗi request cần ACTIVE/version bằng DB; restore không phục hồi phiên cũ hoặc nâng INACTIVE thành ACTIVE. Không đồng nhất chữ ký JWT hợp lệ với phiên còn hợp lệ.

Stack giữ Java21/Spring Boot3.5, React18/TypeScript/Vite/Tailwind4, PostgreSQL/Redis/RabbitMQ và provider hiện có; không thêm Python/ML/vector DB. Cấu hình secrets ở môi trường/local ignored, không trong sơ đồ hoặc tài liệu.

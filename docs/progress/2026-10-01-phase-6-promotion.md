# Phase 6 — Promotion (Coupon)

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](../../docs/current-system.md) và [bảng coverage](../../docs/00-documentation-audit.md) trước khi sử dụng.


## Phạm vi triển khai

- Module `promotion` sở hữu Coupon entity/repository/service/controller; không sửa Cart, Order hoặc Payment.
- Admin API hỗ trợ danh sách/filter, xem chi tiết, tạo, cập nhật có `expectedVersion` và xóa coupon.
- Customer đã đăng nhập có thể gọi `POST /api/v1/coupons/validate` bằng `variantId` + `quantity`; giá, trạng thái và category luôn được đọc lại từ Catalog.
- Hỗ trợ `PERCENTAGE` và `FIXED_AMOUNT`, minimum order, maximum discount, validity period, active flag, global usage limit và category applicability.
- Flyway V12 thêm constraint dữ liệu, unique code không phân biệt hoa thường, `updated_at`, optimistic `version` và bảng `coupon_categories`.
- Frontend có màn `/admin/coupons` để tìm kiếm, lọc, tạo, sửa và xóa coupon.

## Contract và invariant

- Code được trim và chuẩn hóa uppercase; thời gian hợp lệ theo khoảng `[startsAt, expiresAt)` bằng UTC clock phía server.
- Không chọn category nghĩa là áp dụng toàn catalog. Khi có category, discount chỉ tính trên subtotal của item thuộc category được chọn; cart không có item phù hợp trả `COUPON_NOT_APPLICABLE`.
- `minOrderAmount` xét trên toàn subtotal. Percentage discount làm tròn `HALF_UP` ở 2 chữ số thập phân.
- Discount bị chặn bởi `maxDiscountAmount`, eligible subtotal và toàn subtotal; `totalAfterDiscount` không thể âm.
- `validate` không giữ lượt sử dụng. `consume` lấy pessimistic lock, validate lại rồi tăng `usedCount` atomically; Phase 8 phải gọi contract này trong checkout transaction, không tin kết quả từng hiển thị ở Cart.
- Admin không được sửa trực tiếp `usedCount` hoặc hạ `maxUses` thấp hơn số lượt đã dùng; cập nhật cấu hình cũ trả `409 COUPON_VERSION_CONFLICT`.

## Error contract

- Quản trị: `COUPON_NOT_FOUND`, `COUPON_CODE_EXISTS`, `COUPON_VERSION_REQUIRED`, `COUPON_VERSION_CONFLICT`, `COUPON_CATEGORY_NOT_FOUND`, `COUPON_INVALID_PERIOD`, `COUPON_INVALID_VALUE`, `COUPON_MAX_USES_BELOW_USED_COUNT`.
- Validate: `COUPON_INVALID`, `COUPON_INACTIVE`, `COUPON_NOT_STARTED`, `COUPON_EXPIRED`, `COUPON_USAGE_LIMIT_REACHED`, `COUPON_MIN_ORDER_NOT_MET`, `COUPON_NOT_APPLICABLE`, `COUPON_ITEM_UNAVAILABLE`.

## Kiểm chứng

- Unit test kiểm tra percentage/fixed calculation, eligible subtotal, rounding, duplicate line normalization, time boundary và các nhánh từ chối.
- Controller test kiểm tra authentication, Admin authorization và error envelope.
- PostgreSQL Testcontainers kiểm tra hai lượt consume đồng thời ở `maxUses=1` chỉ có đúng một lượt thành công.
- `mvn verify`: 117 test, 0 failure, 0 error, 0 skipped.
- Frontend `npm run lint` và `npm run build` thành công.
- Runtime local: Flyway V12 hợp lệ; health trả `200`; endpoint Admin/validate thiếu JWT trả `401`.
- Authenticated smoke đã tạo/list/update coupon thật (`version` tăng `0 → 1`), validate fixed discount với variant Catalog thật, xác nhận total không âm, rồi xóa coupon tạm thành công.

## Việc thuộc Phase sau

- Phase 8 revalidate và consume coupon trong checkout transaction, sau khi đã khóa/kiểm tra lại các dependency cần thiết.
- Order lưu `coupon_code` và số tiền giảm dạng snapshot; không tạo FK từ Order sang Coupon.
- Redis coupon cache không được thêm ở Phase 6 vì correctness của validate/usage limit ưu tiên dữ liệu PostgreSQL hiện thời; chỉ cân nhắc cache read model nếu có đo đạc thực tế.

# Use cases đối chiếu source — 23/10/2026

[Danh mục sơ đồ/SVG](../README.md), [5 sơ đồ use case](README.md), [phạm vi chức năng](../../requirements/01-project-overview.md), [API](../../api/01-current-api.md).

Guest có catalog/auth/giỏ local/gợi ý session; Customer có mua hàng/review/return và signed telemetry; Admin có CRUD/moderation/returns/users-ban-restore/recompute/dashboard/CSV/CTR. Notification center tổng quát và WebSocket chưa có; return inbox là polling hồ sơ REQUESTED.

Admin Catalog hiện chia bốn màn hình: danh sách, tạo DRAFT, chỉnh sửa theo ID và tham chiếu bằng drawer. Mở bán từ trạng thái khác yêu cầu ảnh chính + SKU active ở UI; không diễn giải thành invariant backend. ACTIVE cũ thiếu tài nguyên vẫn lưu được. Category/Brand DELETE ngừng hoạt động; Tag DELETE theo ràng buộc DB. Catalog không nhập tồn kho; liên kết sang Inventory. [Thiết kế](../../detailed_design.md#admin-catalog--refactor-23102026), [use case Admin cập nhật](04-admin-use-cases.puml).

Checkout kiểm giá/địa chỉ/stock/shipping/coupon phía server. COD không gọi gateway. Callback là async từ provider, không phải include bắt buộc trong thao tác Customer. Query/reconciliation mặc định opt-in. Return yêu cầu owned/DELIVERED hoặc COMPLETED/PAID, firstDelivery0..7 ngày và một hồ sơ/toàn đơn. Admin kiểm tra bên ngoài rồi approve/reject; APPROVED không xác nhận đã chuyển tiền hoàn.

Review cần purchase eligibility ngay cả khi client không truyền orderItemId; RETURNED mất quyền tạo review mới, giữ review đã viết. Recompute có UI trên chi tiết tài khoản; scheduler6h khác RAM sweeper60s, mặc định flags false. Ban không được self/last admin; phiên cũ bị từ chối kể cả sau restore.

Telemetry chỉ Customer-only ACTIVE/verified; Guest/Admin không token đo. Click/impression không feed scoring. Dashboard là báo cáo KPI/CSV theo SALE/RETURN, operations COD PENDING hiện tại; không có alert pending ZaloPay. CTR là phép đo, không chứng minh causal uplift.

Actor không gồm PostgreSQL/Redis/RabbitMQ. Include cho nghiệp vụ bắt buộc, extend cho nhánh tùy chọn; không biến mọi service thành use case. Danh sách use case không thay endpoint mapping hoặc runtime evidence.

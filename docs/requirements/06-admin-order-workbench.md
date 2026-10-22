# Admin order workbench — 23/10/2026

Trang `/admin/orders` ưu tiên công việc cần xử lý. Mặc định mở COD PENDING, cũ nhất trước; các tab Chờ chuẩn bị (CONFIRMED), Chờ bàn giao (PROCESSING), Đang giao (SHIPPED), Tất cả. Số trên tab là toàn hệ thống, độc lập tìm kiếm/bộ lọc; advanced filters vẫn truy cập DELIVERED/COMPLETED/CANCELLED/RETURNED và mọi phương thức/thanh toán. Bộ lọc/phân trang/sắp xếp lưu URL; các deep link dashboard cũ được giữ.

Bảng có người nhận/điện thoại, tổng số đơn vị sản phẩm, thời gian chờ COD, trạng thái đơn và thanh toán riêng, tổng tiền, nút hành động tiếp theo và Xem đơn. Hủy nằm trong Thao tác khác. Không xác nhận thủ công ZaloPay chưa PAID, không đưa pending ZaloPay vào hàng đợi COD.

Chi tiết mở drawer bên phải, không điều hướng mất trang. Có sản phẩm/biến thể/SL/giá, người nhận/địa chỉ/điện thoại bấm gọi, ghi chú khách, breakdown tiền và history. Footer cố định có ghi chú cập nhật, bước tiếp theo và hủy nếu hợp lệ; ghi chú cập nhật có thể hiển thị cho khách, không gọi là ghi chú nội bộ. Escape/focus trap/focus restoration; drawer full width trên mobile.

Xác nhận/chuẩn bị/bàn giao/hoàn tất dùng thao tác nhanh single-flight. Hủy mở dialog bắt buộc reason. Xác nhận đã giao mở dialog có checkbox khách đã nhận hàng; COD phải xác nhận thu đủ total. Delivery tiêu thụ reservation và COD thành PAID theo OrderService hiện có. Không chuyển RETURNED qua generic status; return vẫn ở luồng riêng. Hủy paid có manual refund marker, không provider refund.

## API và concurrency

- `GET /api/v1/admin/orders?oldestFirst=true`: AdminOrderSummaryResponse giữ các trường cũ và thêm recipientName/recipientPhone/itemQuantity. Chỉ trang hiện tại được batch aggregate quantity; không gọi chi tiết từng dòng. Default newest-first của API cũ được giữ, tie-break id ổn định.
- `GET /api/v1/admin/orders/work-queue`: aggregate counts theo status/paymentMethod + latest order marker trong read-only REPEATABLE_READ. Không đọc danh bạ/current user để thay snapshot người nhận.
- `PATCH /api/v1/admin/orders/{id}/status`: body `{status,note,expectedStatus}`. Field expectedStatus optional để tương thích client cũ; UI mới luôn gửi. Row lock Order → check expectedStatus → validate nghiệp vụ trước mọi side effect. Stale409 không tự retry mutation; reload list/detail và hướng dẫn kiểm tra. ZaloPay chưa PAID không được chuyển sang bước xử lý tiếp theo.

## Polling và lỗi

Mỗi30s khi tab visible, chỉ gọi work-queue; khi quay lại tab kiểm tra ngay. Không WebSocket, không tự chèn/sắp xếp lại bảng khi admin đang thao tác. LatestOrderId thay đổi báo có đơn mới; đây là latest-order marker, không phải event stream hoặc số đếm chính xác mọi đơn mới. Người dùng bấm Cập nhật danh sách/Làm mới để reload theo filter/page đang xem. Lỗi polling giữ counts cũ và báo kết nối; lỗi refresh giữ bảng và new-order notice. Không có cam kết exactly-once notification khi timestamp tie/delete hay mọi biến động được phản ánh giữa hai lần poll.

Không cần migration; giữ V1–V22 và flags scheduler/freshness mặc định false. Đợt này không đóng Phase11 hoặc merge/deploy. [Kiểm chứng](../progress/2026-10-23-admin-order-workbench.md).

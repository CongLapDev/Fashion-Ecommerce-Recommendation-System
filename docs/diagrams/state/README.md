# Sơ đồ máy trạng thái

Các sơ đồ trong thư mục này là nguồn chuẩn về transition của ba khái niệm nghiệp vụ có trạng thái. Constraint `CHECK` trong database giới hạn tập giá trị, còn application service thực thi transition hợp lệ, actor, guard và side effect.

## Order

Nguồn: [`01-order-state.puml`](01-order-state.puml)

Core fulfillment flow kết thúc tại `DELIVERED`. Customer chỉ có thể hủy khi Order đang ở `PENDING` hoặc `CONFIRMED`; thao tác hủy giải phóng tồn kho đã giữ chỗ, ghi status history và kích hoạt notification sau commit. Hai transition `DELIVERED -> COMPLETED` và `DELIVERED -> RETURNED` được thể hiện là Should Have để sơ đồ giữ đúng enum đã duyệt nhưng không mô tả chúng như core flow.

## Payment

Nguồn: [`02-payment-state.puml`](02-payment-state.puml)

Máy trạng thái này biểu diễn `payment_transactions.status` gồm `PENDING`, `SUCCESS` và `FAILED`. Signed webhook là cơ chế chính đưa transaction đang chờ đến trạng thái cuối; scheduled query reconciliation là fallback đi vào cùng idempotent result handler. Sau khi xác minh, Payment gọi đồng bộ sang Order qua `PaymentCallbackHandler`; tiếp đó Order publish `payment.completed` cho các side effect bất đồng bộ.

## Review

Nguồn: [`03-review-state.puml`](03-review-state.puml)

Người đã mua hàng được xác minh có thể tạo một Review cho mỗi cặp User/Product với trạng thái ban đầu `PENDING`. Admin duyệt thành `APPROVED` hoặc từ chối thành `REJECTED`; chỉ Review đã duyệt mới được tính vào rating aggregate công khai. Cả hai nhánh cuối đều giữ lại record để bảo toàn lịch sử kiểm duyệt thay vì xóa dữ liệu.

---

*Phiên bản tài liệu: 1.0 - 2026-08-27*

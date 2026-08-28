# Các luồng hoạt động quan trọng

Bảy sequence diagram hiện có đã bao phủ login, email verification, cart, checkout, hủy Order, recommendation và kiểm duyệt Review. Báo cáo cần thêm hai activity liên module: toàn bộ vòng đời Order và hai nhánh payment webhook/reconciliation bổ trợ nhau.

## Hoàn tất Order

Nguồn: [`01-order-fulfillment.puml`](01-order-fulfillment.puml)

Sơ đồ hoạt động này kết nối bước validation khi checkout, giữ chỗ tồn kho, lựa chọn payment, fulfillment và các trạng thái kết thúc hợp lệ mà không lặp từng API call. Sơ đồ nhấn mạnh transaction boundary quanh thao tác tạo Order và bảo đảm side effect chỉ xảy ra sau commit. `COMPLETED` và `RETURNED` vẫn được thể hiện nhưng được ghi rõ là nhánh Should Have sau khi luồng Must Have đạt `DELIVERED`.

## Xử lý kết quả ZaloPay

Nguồn: [`02-payment-webhook-reconciliation.puml`](02-payment-webhook-reconciliation.puml)

Webhook và scheduled query cùng hội tụ vào một bước xác minh signature/MAC và một idempotent result handler. Thiết kế này giữ webhook là luồng real-time chính, còn reconciliation xử lý các record `PENDING` quá hạn thay vì cạnh tranh với webhook. Sơ đồ cũng thể hiện rõ ranh giới sync/async: Order thay đổi đồng bộ, sau đó publish `payment.completed` cho side effect có thể retry.

Không cần thêm activity diagram cho recommendation vì data-flow diagram chuyên biệt và sequence diagram hiện có đã mô tả quy trình ở đúng các cấp độ cần thiết.

---

*Phiên bản tài liệu: 1.0 - 2026-08-27*

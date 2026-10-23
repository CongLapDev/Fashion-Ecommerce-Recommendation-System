# Hoàn hàng đơn giản — Phạm vi đã chốt ngày 20/10/2026

**Cập nhật 21/10/2026: backend 11B-1 và frontend 11B-2 đã có trong source nhánh feature/phase-11b-1-order-returns.** V19 bổ sung order_returns và hai bảng receipt. Customer có form/status trong chi tiết đơn; Admin có list/detail/approve/reject và pending badge polling 30s. Chưa migrate DB dev/production, chưa có thao tác chuyển/ghi nhận tiền hoàn. Tài liệu này thay thế luồng hoàn hàng nhiều bước trong kế hoạch ban đầu.

**11B ĐÃ HOÀN THÀNH VÀ NGHIỆM THU — 21/10/2026.** 11B-3 đã chạy backend/frontend thật với PostgreSQL/Redis cô lập và RabbitMQ vhost riêng: 10/10 scenario groups API/Chrome PASS, backend 423 tests (420 passed, 3 opt-in skipped), frontend 81/81 + lint/build. Đã kiểm chứng biên 7 ngày, duplicate, reject/approve, receipts, review, stale version 409 và rollback. V19 đã áp dụng trên DB nghiệm thu; chuyển tiền không thuộc phạm vi 11B. [Acceptance checklist và điều kiện chuyển 11C](../progress/2026-10-21-phase-11b-3-acceptance.md), [bằng chứng DB/HTTP](../progress/evidence/2026-10-21-phase-11b-3-live.json).

## 1. Luồng Customer → Admin

```mermaid
flowchart TD
    A[Đơn thuộc khách, DELIVERED hoặc COMPLETED và PAID] --> B{Chưa có hồ sơ và 0..7 ngày từ DELIVERED đầu tiên?}
    B -->|Không| C[Không cho gửi, hiện lý do]
    B -->|Có| D[Khách nhấn Yêu cầu hoàn hàng và xác nhận]
    D --> E[Lưu REQUESTED; inbox và badge Admin đọc qua polling]
    E --> F[Admin xem khách, đơn; liên hệ và kiểm tra bên ngoài]
    F --> G{Kết quả kiểm tra}
    G -->|Không đạt| H[REJECTED và lý do; khách xem tại chi tiết đơn]
    G -->|Đạt, đã nhận đủ hàng có thể nhập lại kho| I[Admin nhấn Chấp nhận hoàn]
    I --> J[Một transaction: APPROVED, Order RETURNED, kho và coupon receipts; lỗi rollback tất cả]
    J --> K[Payment giữ PAID; không xác nhận chuyển tiền hoàn]
    K --> L[Khách xem kết quả tại chi tiết đơn]
```

- Trả **toàn bộ đơn**, không chọn từng món/số lượng, không đổi hàng trong phiên bản này.
- Chỉ khách sở hữu đơn được gửi. Điều kiện server: Order DELIVERED/COMPLETED, PaymentStatus PAID, chưa có return request và `0 <= requestAt - firstDeliveredAt <= 7 × 24 giờ`.
- Mốc là DELIVERED đầu tiên trong order_status_history, không phải orderedAt/updatedAt/COMPLETED. Dùng Clock server; hiển thị thời hạn theo Asia/Ho_Chi_Minh. Thiếu mốc giao có bằng chứng thì chặn kèm hướng dẫn liên hệ.
- Khách gửi đúng hạn thì admin có thể xử lý sau 7 ngày; lúc duyệt không loại yêu cầu chỉ vì thời gian liên hệ bên ngoài kéo dài.
- Một hồ sơ trên mỗi đơn, unique orderId. Retry/double click trả hồ sơ đã có. Đơn bị từ chối không tạo thêm hồ sơ; khách liên hệ admin nếu muốn trao đổi lại.
- Form ngắn: mã đơn/thông tin liên hệ lấy sẵn; lý do/ghi chú ngắn và xác nhận gửi. Không bắt upload ảnh, điền vận đơn hoặc khai tài khoản ngân hàng trên website; admin trao đổi ngoài hệ thống.
- Khách nhìn thấy REQUESTED/APPROVED/REJECTED, thời gian và lý do từ chối. Request không đổi Order thành RETURNED ngay và không thay đổi kho/coupon.

## 2. Thông báo cho Admin

- AdminLayout có thông báo **Yêu cầu hoàn hàng**, badge là số REQUESTED chờ xử lý, danh sách mới nhất và link /admin/returns/{id}. Đây là số chờ xử lý chung, không phải số thông báo cá nhân chưa đọc.
- Danh sách /admin/returns lọc trạng thái/tìm mã đơn, phân trang; detail có mã đơn, userId, tên/email/điện thoại liên hệ, người nhận/địa chỉ giao theo snapshot đơn, sản phẩm/SKU/size/màu/SL, tổng hàng/giảm giá/phí giao/tổng đã trả, phương thức và trạng thái thanh toán, ngày giao, ngày yêu cầu, lý do/ghi chú.
- Thông tin tài khoản hiện tại và thông tin người nhận lúc đặt hàng có nhãn riêng. Chỉ Admin được xem; không đưa dữ liệu liên hệ vào public response/log.
- Hộp thông báo và badge đọc từ hồ sơ return đã commit, có refresh và polling 30 giây khi tab hiển thị. Không phụ thuộc duy nhất RabbitMQ/email để admin biết có yêu cầu; không cần WebSocket hoặc notification center tổng quát.
- Tạo request thành công đồng nghĩa lưu bền vững hồ sơ hiển thị được trong inbox Admin. Nếu bổ sung notification record/email thì chỉ là kênh bổ trợ sau commit, lỗi không xóa yêu cầu; không thực sự gửi email/tin nhắn trong lượt chốt tài liệu.
- Admin tự liên hệ, thỏa thuận, nhận và kiểm tra hàng bên ngoài. Website không có các nút duyệt sơ bộ, xác nhận vận chuyển hoặc kiểm định riêng.

## 3. State machine tối giản

| Hồ sơ | Hành động | Kết quả |
|---|---|---|
| REQUESTED | Admin Chấp nhận hoàn | APPROVED cuối cùng; Order RETURNED; hoàn kho/coupon và ghi lịch sử |
| REQUESTED | Admin Từ chối + lý do bắt buộc | REJECTED cuối cùng; Order/kho/coupon/tiền không thay đổi |
| APPROVED/REJECTED | Xem hoặc retry cùng action | Không tạo tác động lần hai; action trái kết quả đã chốt trả conflict |

Không có APPROVED → RECEIVED → COMPLETED, upload kiểm định hoặc Customer cancel riêng. APPROVED có nghĩa **đã chấp nhận hoàn sau khi kiểm tra ngoài hệ thống**, không phải mới cho phép khách gửi hàng.

Nút Chấp nhận có xác nhận rõ: admin đã nhận đủ hàng và xác định có thể nhập lại kho. Việc này là điều kiện để tự hoàn toàn bộ kho; không cộng quantity khi mới trao đổi qua điện thoại mà hàng chưa về. Hàng hỏng/thiếu cần xử lý thủ công ngoài luồng này; không tự nhập hàng không bán được. Nếu cần nhận cả hàng hỏng sau này phải mở rộng chính sách riêng.

## 4. Tác động nghiệp vụ khi chấp nhận

### Kho

- Order đã DELIVERED nên reservation đã được consume. **Tăng quantity bằng lượng order_items theo đúng variant**, không gọi releaseAll và không giảm reservedQuantity của những đơn khác.
- Mở rộng InventoryFacade bằng command hoàn hàng với returnId/idempotency receipt. Không dùng form PUT tồn kho của admin để mô phỏng hoàn hàng.
- Tổng hợp variant trùng, khóa theo ID tăng dần, kiểm tra số nguyên/overflow. SKU/variant không còn tham chiếu thì trả lỗi cần xử lý, không đoán ghép sang SKU mới hoặc đánh APPROVED khi chưa hoàn kho.

### Voucher/coupon

- Nếu đơn có coupon đã consume: **hoàn đúng một lượt sử dụng**, tức giảm usedCount đúng một lần, không âm. Không giảm tiền hoàn theo giá coupon hiện tại; dùng discount snapshot của đơn.
- Đây là hoàn lượt dùng mã cũ trong mô hình coupon dùng chung; không có ví voucher cá nhân để trả lại một voucher mới.
- Coupon giữ nguyên active/expiry/rule/maxUses. Không tự gia hạn, kích hoạt lại hoặc bảo đảm khách dùng lại được mã đã hết hạn. UI ghi “Đã hoàn lượt sử dụng mã”, không hứa “Đã cấp voucher mới”.
- Dùng Promotion-owned idempotent command gắn orderId/returnId; method revertUsage hiện tại chỉ giảm counter, chưa đủ chống replay. Không đụng coupon nếu đơn không sử dụng mã.
- Mã cũ đã bị xóa/thiếu dữ liệu phải báo conflict cần xử lý; không lặng lẽ trừ coupon khác hoặc hoàn hai lần ở luồng cancel + return.

### Review và recommendation

- Return REQUESTED không xóa review hoặc làm mất ngay quyền đánh giá của đơn đã giao.
- Sau APPROVED/RETURNED, order item trả lại không đủ điều kiện tạo review mới; kiểm tra qua PurchaseEligibilityReader. Nếu khách có đơn giao khác cùng sản phẩm thì chỉ căn cứ order item hợp lệ khác.
- Review đã tạo giữ nguyên nội dung/trạng thái, aggregate không tự trừ; pending tiếp tục moderation bình thường. Không dùng hoàn hàng để tự xóa đánh giá tiêu cực.
- Không xóa user_events PURCHASE/REVIEW và không đổi five-factor. Purchased exclusion giữ chính sách hiện tại; không tự tạo sự kiện mua âm.

### Tiền và thống kê

- **Chấp nhận hoàn hàng không đồng nghĩa đã chuyển tiền.** Việc liên hệ và hoàn tiền do admin xử lý ngoài hệ thống, không gọi refund API.
- Sau APPROVED, Order RETURNED và có thông tin **Cần hoàn tiền thủ công** nếu chưa ghi nhận đã chuyển. Không gán REFUNDED chỉ vì đã hoàn kho/coupon.
- Đề xuất kỹ thuật giữ REFUND_PENDING; ghi xác nhận tiền đã hoàn bằng một action nhỏ trong chi tiết đơn, có số tiền/mã tham chiếu/thời điểm/admin thực hiện. Action này không phải bước duyệt return, không hoàn kho/coupon lần nữa. Quy tắc số tiền vẫn là đề xuất ở kế hoạch Phase 11, chưa được coi là người dùng vừa duyệt.
- Dashboard ghi điều chỉnh hàng trả ở approvedAt; doanh thu giao hàng lịch sử giữ nguyên. Khi ghi hoàn tiền thực tế không trừ doanh thu lần hai. Tỷ lệ hoàn hàng dùng hồ sơ APPROVED, không dùng REQUESTED/REJECTED.

## 5. Transaction và contract dự kiến

- Order sở hữu request/state/history; Inventory sở hữu restock, Promotion sở hữu coupon release; gọi qua facade/typed command, không repository xuyên module.
- Chấp nhận là một transaction DB gồm **Order → Return → Inventory (variantId tăng dần) → Coupon**, ghi state/version, idempotency receipts và lịch sử. Phải đối chiếu thứ tự khóa với cancel/checkout hiện có trước code; không mở thứ tự khóa ngược.
- Một bước lỗi thì rollback tất cả: không có APPROVED nhưng thiếu hàng/lượt coupon hoặc coupon đã hoàn mà kho chưa cộng. Hai admin approve/reject đồng thời chỉ một kết quả thắng.
- Endpoint dự kiến: GET return-eligibility; POST/GET /api/v1/orders/{id}/return-request; GET /api/v1/admin/returns và /{id}, GET /pending-count; POST /{id}/approve hoặc /reject. Generic PATCH order/status không cho nhảy thẳng RETURNED.
- Client không gửi userId/quantity/discount tùy ý để hoàn hàng; server lấy order snapshot. Contract 11B-1 dùng expectedVersion bắt buộc và receipt/decision replay: cùng action/note đã quyết định trả bản cũ, khác action/note trả conflict. Không có trường idempotencyKey riêng trong API bản này.
- Error codes tối thiểu: RETURN_NOT_ELIGIBLE, RETURN_WINDOW_EXPIRED, RETURN_ALREADY_EXISTS, RETURN_ALREADY_DECIDED, RETURN_VERSION_CONFLICT, RETURN_STOCK_REFERENCE_MISSING, RETURN_COUPON_REFERENCE_MISSING.
- Migration triển khai là **V19__create_order_returns.sql**; đã kiểm chứng Flyway trên PostgreSQL cô lập. Không sửa V1–V18 hoặc reset DB. Việc áp dụng lên dev/production cần kiểm tra trạng thái môi trường đích riêng.

## 6. Kiểm thử nghiệm thu bắt buộc

1. Chưa giao/chưa PAID/khác chủ đơn/thiếu delivery history → không gửi được; đúng 7 ngày cho phép, hơn 7 ngày từ chối.
2. Yêu cầu đúng hạn, admin xử lý sau ngày thứ 7 vẫn hợp lệ; generic chuyển COMPLETED không vượt guard của request đang xử lý.
3. Gửi thành công → Admin inbox có đủ chi tiết, badge tăng; đổi bộ lọc báo cáo không làm mất request. Refresh/poll lỗi có feedback, không trả 0 giả.
4. REQUESTED/REJECTED không đổi kho/coupon; APPROVED tăng đúng quantity, reserved giữ nguyên; coupon trả đúng một usage, không gia hạn mã.
5. Không có coupon, coupon hết hạn, coupon bị thiếu, variant bị thiếu, nhiều dòng cùng variant, lỗi giữa transaction đều có kết quả rõ ràng.
6. Retry/double click/hai admin approve-reject/concurrent update kho và coupon không gây cộng/trừ hai lần; transaction rollback không để side effect lẻ.
7. Review mới từ returned order item bị chặn; review cũ không bị xóa; đơn giao khác cùng sản phẩm được kiểm tra độc lập.
8. APPROVED không bị hiển thị “Đã hoàn tiền” khi chưa có bằng chứng; ghi nhận tiền sau đó không hoàn kho/coupon/trừ doanh thu thêm lần nữa.
9. Browser smoke Customer gửi → Admin thấy notification → kiểm tra ngoài hệ thống theo fixture → approve/reject → Customer thấy kết quả; phân biệt fixture với việc nhận hàng/chuyển tiền thật.

## 7. Phân biệt chốt hướng và trạng thái hiện hành

Người dùng đã chốt: yêu cầu trong 7 ngày sau giao và PAID; admin nhận thông tin khách/đơn, liên hệ bên ngoài; một lần chấp nhận hoàn và sau đó hoàn kho/lượt voucher. Tài liệu diễn giải thêm các guard để triển khai nhất quán.

Backend hiện có eligibility/create/get return, Admin list/count/detail/approve/reject và facade hoàn kho/coupon idempotent. Các ID dùng **UUID**, nhất quán schema hiện tại; Long chỉ dùng expectedVersion, không dùng làm orderId/returnId. Admin gửi expectedVersion bắt buộc; retry cùng action/note trả kết quả cũ. Action trái kết quả hoặc note khác với version cũ trả **409 RETURN_VERSION_CONFLICT**; với version hiện tại nhưng cố đổi quyết định trả RETURN_ALREADY_DECIDED. REQUESTED có version không khớp cũng trả RETURN_VERSION_CONFLICT.

Approve giữ nguyên paymentStatus PAID và không đổi PaymentTransaction; Order RETURNED không có nghĩa đã chuyển tiền. Không thêm REFUND_PENDING hoặc sửa semantics refund legacy trong 11B-1. Contact phone trong Admin detail lấy từ shipping snapshot, customerName/email đọc qua UserReadPort. PurchaseEligibilityReader đã loại RETURNED vì chỉ nhận DELIVERED/COMPLETED; integration test kiểm chứng review cũ giữ nguyên.

Frontend 11B-2 có button/form và thông tin return cho Customer (kể cả Order RETURNED), /admin/returns và /admin/returns/:id, pending badge dừng poll khi tab ẩn/refresh khi hiện hoặc quyết định mới. Dialog dùng ref guard chống double submit, kiểm tra reason, gửi expectedVersion; 409 tự tải lại detail và giữ lỗi rõ ràng. Phân biệt tên/email tài khoản hiện tại với shipping snapshot; ghi chú approve có nhãn khách hàng có thể xem, không gọi đó là ghi chú nội bộ bí mật.

Chưa có notification push/email return, dashboard hoặc ghi nhận tiền hoàn. UI không hiển thị “Đã hoàn tiền” cho return approved; paymentStatus REFUNDED legacy cũng được diễn giải thận trọng là cần hoàn tiền thủ công. [Kế hoạch Phase 11](../../phase-11-admin-dashboard.md), [báo cáo 11B-1](../progress/2026-10-21-phase-11b-1-order-returns.md), [báo cáo UI 11B-2](../progress/2026-10-21-phase-11b-2-return-ui.md) chứa bằng chứng lịch sử riêng. Browser fixture 11B-2 đã được bổ sung bằng **live full-stack không intercept API ở 11B-3**; đây là nghiệm thu local, chưa phải triển khai dev/production.

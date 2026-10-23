# Bộ thẻ kiểm thử sandbox local

Người dùng cung cấp ngày 21/10/2026 để tái sử dụng khi kiểm thử tự động. Dữ liệu nằm tại **`.local/payment-sandbox-cards.json`** tính từ root repo và được Git ignore. File chỉ có trên máy này, không tự có trong clone/CI mới.

## Dùng trong lần kiểm thử sau

1. Đọc file local khi task yêu cầu kiểm thử payment sandbox; không yêu cầu người dùng nhập lại nếu file vẫn có.
2. Kiểm tra `sandboxOnly=true`, `source=user-provided` và provider/môi trường đích. Đây là dữ liệu người dùng cung cấp, chưa được xác minh còn được provider chấp nhận tại thời điểm lưu.
3. `creditCard` chứa bộ Visa/Master/JCB theo tiêu đề người dùng; `atm.bank=SBI`, các nhóm `valid` (6), `lostOrStolen` (6), `timeout` (3), `insufficientFunds` (3). Nhãn là kịch bản dự kiến của bộ test, không phải kết quả kiểm thử đã chạy.
4. Các số thẻ, CVV, hạn và ngày phát hành đều là **string**. Giữ nguyên expiry `01/25` và issueDate `1018`; kiểm tra tài liệu sandbox hiện hành khi chạy nếu provider báo không hợp lệ, không tự sửa hạn để làm test pass. Không giả định OTP/PIN vì người dùng chưa cung cấp.
5. Chỉ nhập trên trang sandbox được xác nhận. Không dùng trên production, không bật sandbox smoke flags mặc định hoặc tự thực hiện giao dịch trong task chỉ yêu cầu lưu dữ liệu.
6. Không log nội dung file/PAN/CVV, không chụp vùng form lộ thông tin, không đưa vào báo cáo/commit/memory. Báo cáo bằng tên nhóm fixture và kết quả thực tế.

Ví dụ đọc trong Node, chạy từ root repo (không in dữ liệu):

```js
const fs = require('node:fs')
const fixtures = JSON.parse(fs.readFileSync('.local/payment-sandbox-cards.json', 'utf8'))
if (fixtures.sandboxOnly !== true) throw new Error('Sandbox fixtures required')
const validAtmCard = fixtures.atm.valid[0]
// Fill the verified sandbox form with validAtmCard; do not console.log it.
```

Các backend ZaloPay API smoke tests hiện có kiểm tra create/query và không tự nhập thẻ trên hosted payment page. File này giúp agent/browser harness lấy fixture để bổ sung kiểm thử bước thanh toán khi được yêu cầu; việc lưu không đồng nghĩa đã kiểm thử các nhóm thẻ.

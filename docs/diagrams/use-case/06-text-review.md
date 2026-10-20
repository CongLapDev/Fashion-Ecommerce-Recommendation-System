# Use cases đối chiếu implementation — 17/10/2026

Mã G/C/A được đánh lại theo nhóm trong diagram hiện hành; không dùng số đếm 13/33/23 cũ để suy ra chức năng đã hoàn tất. [Yêu cầu hiện hành](../../requirements/01-project-overview.md) · [sitemap thực tế](../../design/sitemap.md) · [API](../../api/01-current-api.md).

| Sơ đồ | Actors và phạm vi |
|---|---|
| [01 tổng quan](01-system-overview.puml) | Guest, Customer, Admin; feature đang có |
| [02 Guest](02-guest-use-cases.puml) | Catalog/PDP, auth/verify/reset, local cart, session rec, event best effort |
| [03 Customer](03-customer-use-cases.puml) | Account, cart/wishlist, checkout, order/cancel/review, personalized/cold rec; notification API-only |
| [04 Admin](04-admin-use-cases.puml) | Catalog/stock/coupon/order/review UI; recompute API-only |
| [05 external](05-external-systems.puml) | ZaloPay create/query POST, signed callback; Google JWKS; Cloudinary; SMTP consumer |

## Luồng và điều kiện

Checkout bao gồm kiểm giỏ/giá/địa chỉ/stock/shipping. Coupon tùy chọn. COD không gọi ZaloPay. Callback không phải hành động đồng bộ bắt buộc của Customer; là kết quả bất đồng bộ đã verify. Query reconciliation đã có code, mặc định tắt.

Review bắt buộc mua/nhận hàng hợp lệ dù client không truyền orderItemId. Chỉ review APPROVED công khai. Customer không được tự approve.

VIEW sau PDP load thành công; CART/WISHLIST chỉ sau add thành công, không log remove/lỗi. Guest không thêm wishlist khi chưa login. Session merge là mở rộng login nếu có header, lỗi không làm login thất bại; đăng ký không tự login/merge.

Recommendation không bảo đảm mỗi lần đổi PDP đổi toàn bộ danh sách. PDP trộn nguồn theo context, không có endpoint “similar” riêng bắt buộc được gọi. Home giữ ranking cũ. Impression/click, dashboard, quản trị user và notification center tổng quát chưa triển khai. Bổ sung 21/10/2026: return backend core 11B-1 và Customer/Admin UI/badge 11B-2 đã có; returned order item không được tạo review mới, review cũ giữ nguyên. Return approved không phải xác nhận tiền đã chuyển.

## Cách diễn giải UML

Actor không gồm PostgreSQL/Redis/RabbitMQ. Include cho bước nghiệp vụ bắt buộc, extend cho nhánh tùy chọn; tránh biến mọi service nội bộ thành use case người dùng. Danh sách use case không thay thế endpoint mapping hay kiểm thử runtime.

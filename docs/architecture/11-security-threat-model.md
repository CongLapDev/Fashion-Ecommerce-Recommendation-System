# Mô hình đe dọa và ranh giới tin cậy

Mốc source `d123adf`,24/10/2026. Đây là phân tích thiết kế dựa code và test, **không phải chứng nhận pentest/WCAG/compliance**.

## Tài sản và boundary

Tài sản: mật khẩu/token, email/điện thoại/địa chỉ, snapshot đơn, giá/kho/coupon, quyền Admin, payment result, dữ liệu hành vi và chữ ký telemetry. Boundary: browser không tin cậy → API; API → DB/Redis/broker; API → provider; operator → môi trường triển khai. Client không được tự quyết định giá, trạng thái paid, role hoặc quyền sở hữu đơn.

## Ma trận đe dọa theo STRIDE (phân tích, không phải bộ công cụ đã chạy)

| Nhóm | Tình huống | Biện pháp hiện có | Khoảng trống cần giữ rõ |
|---|---|---|---|
| Spoofing | Dùng JWT/refresh bị lấy cắp, giả identity session | JWT signature/issuer/expiry, refresh hash, ACTIVE/securityVersion guard, ownership từ principal | Token trong JS storage vẫn có rủi ro XSS; không phải HttpOnly refresh cookie |
| Tampering | Sửa amount/variant/user/token metadata | Server revalidate catalog/stock, ZaloPay HMAC/amount, telemetry server-sign và FK/idempotency | UI publication/duplicate combination guard chưa là invariant backend |
| Repudiation | Admin phủ nhận ban/return/state decision | user_status_history/order history/return decidedBy, reason và audit | Chưa là audit log bất biến/chữ ký chống sửa bởi DB admin |
| Information disclosure | Lộ lỗi SQL, token/card, đơn người khác | Envelope lỗi, sensitive toString tests, ownership queries, local ignored secrets | Cần rà config log/Actuator khi deploy; chưa audit mọi logger/response |
| Denial of service | Brute force, flood behavior/telemetry, compute trùng | Rate limits, cooldown, bounded K/batch, single-flight, timeout provider | Không thay WAF/load test; một số limiter fail-open, tracker RAM chưa eviction |
| Elevation of privilege | Customer gọi Admin, ban hết Admin | Admin route + server ROLE_ADMIN; self/last-admin guard serialized | Role client không phải nguồn tin cậy; không có UI phân quyền động/2FA |

## Vòng đời credential

| Đường xử lý | Hành vi source | Hệ quả |
|---|---|---|
| Password login | Email verified + ACTIVE, BCrypt, khóa User trước cấp token | Không chỉ cần biết mật khẩu là đủ |
| Google | Verify ID token/JWKS/claims; tạo/liên kết theo email | Không phải luồng backend nhận authorization code để đổi token |
| Refresh | Tìm user từ hash → khóa User → đọc/check token → revoke token cũ → cấp cặp mới | Hai refresh cùng raw token không được coi như hai phiên mới độc lập |
| Ban | securityVersion tăng, xóa refresh, status BANNED | JWT cũ fail ngay khi validator đọc version/status; unban không hồi sinh |
| Đổi/reset password | User.changePassword chỉ đổi hash; revoke refresh, audit/event | **Không tăng securityVersion ở hai đường này**; không được hứa mọi access JWT cũ bị vô hiệu ngay. JWT hợp lệ có thể còn tới expiry nếu không ban |
| Logout | Revoke refresh raw được gửi, frontend xóa storage và rotate session | Không có denylist tổng quát cho mọi access JWT đã phát |

Điểm khác biệt reset/ban được xác nhận ở [AuthService](../../backend/src/main/java/com/conglapdev/fashionecommerce/auth/service/AuthService.java), [UserService](../../backend/src/main/java/com/conglapdev/fashionecommerce/user/service/UserService.java), [User entity](../../backend/src/main/java/com/conglapdev/fashionecommerce/user/entity/User.java). Đây là giới hạn hiện tại, không tự sửa code trong task docs.

## Browser, CORS và callback

[SecurityConfig](../../backend/src/main/java/com/conglapdev/fashionecommerce/shared/config/SecurityConfig.java) dùng stateless bearer, CSRF disabled, CORS allow-list. CORS không thay authentication/authorization và không chặn attacker gọi server từ ngoài browser. `JwtConfig`/validator kiểm tra token phía server. API auth public vẫn có validation/rate limits; payment callback public vẫn phải đúng MAC. Verify-return từ browser không phải bằng chứng thanh toán chỉ vì URL chứa thông báo thành công.

Frontend [client.ts](../../frontend/src/api/client.ts) giữ access trong memory/sessionStorage, refresh trong localStorage, single-flight refresh và chỉ retry protected request một lần. Refresh400/401/403 xóa phiên; network/5xx giữ token và báo lỗi tạm thời. Không mô tả lỗi mạng là tài khoản đã bị ban.

## Phân quyền theo dữ liệu

| Dữ liệu | Guest | Customer | Admin |
|---|---|---|---|
| Catalog public | GET sản phẩm active, category/brand phù hợp | Như Guest | Như Guest; admin detail riêng có draft/inactive |
| Địa chỉ/giỏ/wishlist/đơn | Giỏ local, không server-owned mutation | Dữ liệu của principal; ID không tự tạo quyền | Có API quản trị theo quyền; không bỏ ownership của endpoint customer |
| Review | Public approved list/summary | Tạo khi purchase eligible | Moderation riêng |
| Return | Không tạo | Đơn của mình, cửa sổ/paid/status hợp lệ | List/detail/decision/version |
| Telemetry đo CTR | Không token đo | ACTIVE/verified và không ROLE_ADMIN | Không đưa vào audience Customer-only |
| User/security/dashboard | Không | Không admin endpoints | ROLE_ADMIN + business guard |

Không khẳng định có full RBAC engine với quyền tới từng nút: repo có role và guard theo endpoint/nghiệp vụ. Customer endpoint vẫn có thể được tài khoản mang cả hai role sử dụng theo security rule, trừ pipeline telemetry có điều kiện loại Admin rõ ràng.

## Bảo vệ dữ liệu trong đồ án

Dùng fixture độc lập; che email/địa chỉ/JWT và thông tin thẻ trong screenshot. Không đưa `.env`, runtime.properties hoặc private key vào phụ lục. Không copy credential ví dụ từ test sang deploy. Rà published ports, HTTPS, trusted proxies, CORS, logging/Actuator ở profile đích trước demo ngoài máy.

Đề xuất tương lai: access invalidation nhất quán sau password change, CSP/XSS hardening, pentest/DAST, secret scanning CI và threat review theo deployment thật. Chưa thực hiện các thay đổi này trong docs task.

# Luồng Bảo mật - Xác minh Email, Login, JWT, Refresh và Google

Ranh giới bảo mật nằm tại Spring Security layer trong modular monolith. Cả login bằng email/password và Google đều kết thúc bằng việc cấp access token ngắn hạn cùng rotating refresh token của hệ thống; Google ID token không bao giờ được dùng trực tiếp làm session token của ứng dụng.

## Sơ đồ

Nguồn PlantUML: [`../diagrams/architecture/06-security-flow.puml`](../diagrams/architecture/06-security-flow.puml)

## Quy tắc luồng

- Register bằng email/password tạo User với `email_verified_at = NULL`, token xác minh ngẫu nhiên chỉ lưu SHA-256 hash và publish `auth.email.verification.requested` qua RabbitMQ đến Brevo SMTP.
- Link email mở trang frontend; người dùng phải bấm xác nhận để frontend `POST` token. Token dùng một lần, hiệu lực 24 giờ; resend vô hiệu token cũ.
- Login bằng password so sánh BCrypt, yêu cầu `status = ACTIVE` và `email_verified_at IS NOT NULL`, rồi ghi kết quả vào `security_audit_logs`. Tài khoản chưa xác minh nhận `403 EMAIL_NOT_VERIFIED` và không được cấp JWT.
- Khi login bằng Google, frontend gửi ID token đến backend. Backend xác minh signature, issuer, audience, expiry và claim `email_verified=true`; User cục bộ được đánh dấu đã xác minh ngay.
- Mọi request đến protected API đều phải xác minh signature và expiry của access token, định danh User cục bộ và thực thi RBAC.
- Refresh token là credential ngẫu nhiên; hệ thống lưu hash cùng trạng thái hết hạn/thu hồi. Refresh thành công sẽ rotate refresh token và vô hiệu token trước đó.
- Logout thu hồi refresh token hiện tại. Access token hết hạn không được tự động gia hạn; client phải gọi refresh flow.
- Password/Google login nhận optional `X-Session-Id` và gọi merge event best effort sau xác thực. Lỗi merge được log/metric nhưng không làm login thất bại. Frontend xoay session UUID mới khi logout; CORS phải cho phép header `X-Session-Id`.
- Auth endpoint sử dụng `ratelimit:auth:{ip}` với TTL một phút theo phạm vi Redis chuẩn.
- Scheduled cleanup hằng ngày xóa User có `email_verified_at IS NULL` và `created_at < NOW() - INTERVAL '7 days'`; các account này chưa thể tạo Order nên không xóa lịch sử giao dịch.

Sơ đồ này mô tả bảo mật ở cấp luồng, không phải threat model đầy đủ. Chi tiết endpoint và các trường lưu trữ nằm trong [`../detailed_design.md`](../detailed_design.md).

---

*Phiên bản tài liệu: 1.0 - 2026-08-27*

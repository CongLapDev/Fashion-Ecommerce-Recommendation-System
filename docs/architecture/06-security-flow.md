# Luồng Bảo mật - Login, JWT, Refresh và Xác minh Google

Ranh giới bảo mật nằm tại Spring Security layer trong modular monolith. Cả login bằng email/password và Google đều kết thúc bằng việc cấp access token ngắn hạn cùng rotating refresh token của hệ thống; Google ID token không bao giờ được dùng trực tiếp làm session token của ứng dụng.

## Sơ đồ

Nguồn PlantUML: [`../diagrams/architecture/06-security-flow.puml`](../diagrams/architecture/06-security-flow.puml)

## Quy tắc luồng

- Login bằng password so sánh secret được gửi lên với BCrypt hash và ghi kết quả thành công/thất bại vào `security_audit_logs`.
- Khi login bằng Google, frontend gửi ID token đến backend. Backend xác minh signature, issuer, audience và expiry qua Google Identity trước khi liên kết hoặc tạo Customer cục bộ.
- Mọi request đến protected API đều phải xác minh signature và expiry của access token, định danh User cục bộ và thực thi RBAC.
- Refresh token là credential ngẫu nhiên; hệ thống lưu hash cùng trạng thái hết hạn/thu hồi. Refresh thành công sẽ rotate refresh token và vô hiệu token trước đó.
- Logout thu hồi refresh token hiện tại. Access token hết hạn không được tự động gia hạn; client phải gọi refresh flow.
- Auth endpoint sử dụng `ratelimit:auth:{ip}` với TTL một phút theo phạm vi Redis chuẩn.

Sơ đồ này mô tả bảo mật ở cấp luồng, không phải threat model đầy đủ. Chi tiết endpoint và các trường lưu trữ nằm trong [`../detailed_design.md`](../detailed_design.md).

---

*Phiên bản tài liệu: 1.0 - 2026-08-27*

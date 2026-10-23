# 06 — Luồng bảo mật hiện hành

Đối chiếu source22/10/2026, HEAD614616f; [sơ đồ](../diagrams/architecture/06-security-flow.puml), [API](../api/01-current-api.md).

## Auth và token

Register lưu User chưa verified, verification/reset token ngẫu nhiên lưu SHA-256 hash. Email đi RabbitMQ/Brevo. Verify token one-time24h, reset15 phút mặc định; resend invalidates token cũ. Password login cần ACTIVE và email_verified_at; BCrypt cost12. Google ID token được backend verify signature/audience/issuer/expiry và email_verified, không thay access token ứng dụng.

Access JWT mặc định15 phút, rotating refresh credential7 ngày. Frontend access token giữ memory/sessionStorage, refresh token localStorage; **không có HttpOnly refresh-cookie implementation**. Có single-flight refresh khi401; transient network/5xx không được hiểu là logout chắc chắn. Logout revoke refresh token và xoay session UUID.

JWT roles claim chứa ROLE_CUSTOMER/ROLE_ADMIN, authority prefix giữ nguyên. Security stateless, HTTP Basic/CSRF disabled cho bearer API; CORS allow Authorization/Content-Type/X-Session-Id, origins cấu hình. Không claim đã có permission engine ngoài RBAC thực tế.

## Session và login merge

X-Session-Id UUID do frontend tạo/localStorage, không phải credential thay JWT. Password/Google controller merge guest events sau auth service transaction xong. GuestEventMergePort update idempotent; DB lỗi bị catch/log/metric, không làm rollback login. Frontend cart merge là một luồng riêng.

## Redis protection thực

- auth:rate:{ip}:1 phút, allowRequest<=5 tại usage trong auth.
- auth:fail:{email}:{ip}:15 phút, khóa tạm từ5 lần sai, success xóa counter.
- auth:password-reset:cooldown:{fingerprint}:5 phút; daily:1 ngày/mặc định5.
- Event identity60/phút + IP300/phút, INCR/EXPIRE Lua; Redis lỗi fail-open theo quyết định đã chốt. Password-reset cooldown SET NX lỗi thì trả false (fail-closed cho gửi mail), không áp chung fail-open cho mọi Auth protection.
- Không dùng tên ratelimit:auth:{ip} của docs cũ. Auth counters hiện không phải cùng script atomic của Event API.

Trusted proxy allow-list mặc định rỗng; [proxy doc](../deployment/trusted-proxy.md) nêu exact IP/overwrite header và giới hạn multi-hop.

## Quyền

Admin API chỉ ROLE_ADMIN; review eligibility authenticated trước public GET products. Auth/callback/verify-return permitAll nhưng service vẫn validate token/MAC. Các API customer kiểm ownership, không dùng userId do client cung cấp làm chủ dữ liệu.

Email/password account chưa verified không login; cleanup scheduled xóa account chưa verify quá7 ngày. Sender/recipient gate nằm code Notification/Auth; Ban có revoke tức thời qua securityVersion: JWT decoder gọi UserSecurityTokenValidator, đọc UserReadPort authoritative mỗi request; chỉ ACTIVE và version bằng DB mới hợp lệ. Missing legacy claim=0, lỗi đọc fail-closed401. Không có custom JwtAuthFilter trong implementation.

## Ban/restore và concurrency

AdminUserService khóa chung row ROLE_ADMIN rồi target User; kiểm self-ban, ACTIVE admin cuối cùng, actor còn quyền và expectedSecurityVersion/status. Ban tăng version, lưu status trước ban và xóa refresh token cùng transaction. Restore giữ version, phục hồi ACTIVE/INACTIVE; legacy không có status trước ban trở về INACTIVE. Login/Google/refresh lock User trước issue/rotate để serialize với ban. Unban không phục hồi phiên cũ.

[Sơ đồ sequence](../diagrams/sequence/10-admin-user-status-flow.puml), [state](../diagrams/state/06-user-account-state.puml), [class](../diagrams/class/02-user-session-security.puml). Signed telemetry có domain-separated HMAC/TTL/audience và rate limit fail-closed; khác public behavior ingestion best effort.

## Giới hạn

LocalStorage refresh token có exposure nếu XSS; không ghi token/secret vào logs/docs. Auth↔User còn vòng import như module graph. Đây là mô tả bảo mật đang implement, không phải penetration test, threat model đầy đủ hay chứng nhận production security.

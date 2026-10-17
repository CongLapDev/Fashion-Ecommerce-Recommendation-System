# Phase 2 — User & Auth: Đã làm gì? Luồng & Cơ chế

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](../../docs/current-system.md) và [bảng coverage](../../docs/00-documentation-audit.md) trước khi sử dụng.


> Hoàn thành: 2026-09-24. Đây là bản phân tích kỹ thuật toàn diện.

---

## 🗺️ Tổng quan — Những gì Phase 2 đã xây dựng

| Module | File chính | Mô tả |
|---|---|---|
| `auth/controller` | `AuthController.java` | 8 endpoint REST dưới `/v1/auth` |
| `auth/service` | `AuthService.java` | Business logic toàn bộ auth |
| `auth/service` | `JwtService.java` | Phát hành Access JWT (HS256) |
| `auth/service` | `SecureTokenService.java` | Sinh token 256-bit + SHA-256 hash |
| `auth/service` | `NimbusGoogleIdentityVerifier.java` | Xác thực Google ID Token qua JWK |
| `auth/service` | `SecurityAuditService.java` | Ghi log hành động bảo mật |
| `auth/service` | `UnverifiedAccountCleanup.java` | Scheduled job xóa tài khoản cũ |
| `shared/security` | `AuthProtectionService.java` | Redis rate limiting + login lockout |
| `shared/security` | `AuthRateLimitInterceptor.java` | Interceptor chặn request vượt rate |
| `user/controller` | `UserController.java` | Profile + Address CRUD (protected) |
| `auth/entity` | 4 entities | Token tables + Audit log |

---

## 🔑 Luồng 1: Đăng ký (Register)

```
Client → POST /v1/auth/register
    ↓
AuthService.register()
    ├─ Normalize email/username (lowercase)
    ├─ Check duplicate email → 409 CONFLICT nếu tồn tại
    ├─ Check duplicate username → 409 CONFLICT nếu tồn tại
    ├─ Tạo User với BCrypt(cost=12) password hash
    ├─ Gán Role ROLE_CUSTOMER
    └─ sendVerification(user)
           ├─ Sinh raw token = 256 random bits
           ├─ Lưu SHA-256(raw) vào EmailVerificationToken (expires 24h)
           └─ Publish event → RabbitMQ → EmailConsumer → Brevo SMTP
    ↓
Response 201: { userId, pendingVerification: true }
```

> [!IMPORTANT]
> Token thật (raw) KHÔNG bao giờ được lưu DB. Chỉ lưu hash SHA-256.
> DB bị dump cũng không thể dùng lại token.

---

## 📧 Luồng 2: Xác thực Email (Verify Email)

```
User click link email → POST /v1/auth/verify-email { token: "<raw>" }
    ↓
AuthService.verifyEmail(raw)
    ├─ Tính hash = SHA-256(raw)
    ├─ Tìm EmailVerificationToken theo hash
    ├─ Kiểm tra: chưa dùng + chưa hết hạn (24h)
    ├─ Đánh dấu token.used = true
    ├─ user.emailVerifiedAt = now()
    └─ Ghi audit: EMAIL_VERIFIED
    ↓
Response 200: "Email verified"
```

**Invariants:**
- Single-use: đã dùng rồi → reject
- Single-active: `resendVerification()` invalidate tất cả token cũ trước khi tạo mới
- **Không auto-login** sau verify → user phải login riêng

---

## 🔐 Luồng 3: Đăng nhập Password (Login)

```
Client → POST /v1/auth/login { email, password }
    ↓
AuthProtectionService.checkLogin(email, ip)
    └─ Redis key: "auth:fail:{email}:{ip}"
       Nếu count >= 5 → 429 TOO_MANY_REQUESTS (lockout 15 phút)
    ↓
AuthService.login()
    ├─ Tìm User theo email (case-insensitive)
    ├─ BCrypt.matches(password, hash)
    │   Fail → failedLogin() → tăng counter Redis + throw 401
    ├─ Check: emailVerifiedAt != null → 403 nếu chưa verify
    ├─ Check: status == ACTIVE → 403 nếu account bị khóa
    ├─ successfulLogin() → xóa fail counter Redis
    ├─ Ghi audit: LOGIN_SUCCESS
    └─ issueTokens(user, device)
           ├─ Access JWT (HS256, 15 phút, claims: sub=userId, email, roles)
           └─ Refresh Token (raw 256-bit, lưu hash SHA-256, expires 7 ngày)
    ↓
Response 200: { accessToken, refreshToken, tokenType: "Bearer", expiresIn: 900 }
```

**Enumeration-safe:** Cả "email sai" lẫn "password sai" đều trả cùng lỗi `INVALID_CREDENTIALS`.

---

## 🔄 Luồng 4: Refresh Token

```
Client → POST /v1/auth/refresh { refreshToken: "<raw>" }
    ↓
AuthService.refresh(raw, device)
    ├─ hash = SHA-256(raw)
    ├─ Tìm RefreshToken theo hash
    ├─ Check: chưa revoked + chưa hết hạn + user ACTIVE
    ├─ token.revoke() → vô hiệu hóa token CŨ
    └─ issueTokens() → tạo cặp token MỚI (rotation)
    ↓
Response 200: { accessToken mới, refreshToken mới }
```

> [!TIP]
> **Token Rotation:** Mỗi lần refresh → token cũ bị huỷ, token mới được cấp.
> Nếu refresh token bị đánh cắp và dùng 2 lần → lần 2 sẽ bị reject.

---

## 🚪 Luồng 5: Logout

```
Client → POST /v1/auth/logout { refreshToken: "<raw>" }
    ↓
AuthService.logout(raw)
    └─ Tìm RefreshToken theo hash SHA-256(raw)
       → revoke() nếu tìm thấy (idempotent, không throw nếu không tìm thấy)
    ↓
Response 200: "Logged out"
```

**Access token vẫn valid đến khi hết hạn 15 phút** — đây là trade-off của stateless JWT. Giảm thiểu rủi ro bằng TTL ngắn.

---

## 🔑 Luồng 6: Quên/Đặt lại mật khẩu

```
POST /v1/auth/forgot-password { email }
    ↓
AuthProtectionService.allowPasswordReset(email)
    ├─ Redis setIfAbsent "auth:password-reset:cooldown:{emailHash}" (TTL 5 phút)
    │   Fail → return false (silent, không lộ thông tin)
    └─ Tăng counter daily, tối đa 5 lần/ngày
    ↓
AuthService.forgotPassword()
    └─ Nếu user tồn tại + email đã verify:
         ├─ Invalidate tất cả reset token cũ
         ├─ Tạo PasswordResetToken (SHA-256 hash, expires 15 phút)
         └─ Publish event → RabbitMQ → Email reset link

---

POST /v1/auth/reset-password { token, newPassword }
    ↓
AuthService.resetPassword(raw, newPassword)
    ├─ Tìm theo hash, kiểm tra usable (single-use + TTL 15p)
    ├─ token.use()
    ├─ user.changePassword(BCrypt(newPassword))
    ├─ Invalidate tất cả reset token
    ├─ revokeAll refresh tokens của user → buộc re-login mọi thiết bị
    └─ Publish PasswordChangedMessage → email thông báo
```

**Enumeration-safe:** Response luôn là "If account exists, email sent" bất kể email có tồn tại không.

---

## 🟢 Luồng 7: Google Login (OAuth2 / OIDC)

```
Frontend (Google One Tap) → Google cấp credential (ID Token JWT)
    ↓
Client → POST /v1/auth/google { credential: "<google_id_token>" }
    ↓
NimbusGoogleIdentityVerifier.verify(credential)
    ├─ Tải Google JWK Set từ https://www.googleapis.com/oauth2/v3/certs
    ├─ Xác thực chữ ký RS256 của Google
    ├─ Validate: exp (chưa hết hạn)
    ├─ Validate: iss ∈ {"accounts.google.com", "https://accounts.google.com"}
    ├─ Validate: aud == GOOGLE_CLIENT_ID (của app)
    └─ Validate: email_verified == true
    ↓
AuthService.googleLogin()
    ├─ Tìm user theo email Google
    │   Không có → createGoogleUser() (tự động tạo, email đã verify)
    ├─ Nếu chưa verify email → verifyEmail() ngay
    ├─ Check status == ACTIVE
    ├─ Ghi audit: GOOGLE_LOGIN_SUCCESS
    └─ issueTokens() → trả về Access + Refresh JWT
```

> [!NOTE]
> Google user có password hash ngẫu nhiên (không thể đoán), họ không dùng
> password login được. Username tự sinh từ email prefix, tránh duplicate.

---

## 👤 Luồng 8: Profile & Address (Protected)

```
Client → GET/PUT /v1/users/me (Authorization: Bearer <accessToken>)
    ↓
Spring Security → JwtDecoder xác thực Access JWT
    → Inject Jwt object vào controller
    ↓
UserController → extract userId = UUID.fromString(jwt.getSubject())
    ↓
UserService → Tất cả queries đều filter by userId
    (ownership enforcement — không thể access data người khác)
```

**Địa chỉ (Address):**
- `GET /v1/users/me/addresses` — liệt kê
- `POST /v1/users/me/addresses` — thêm mới
- `PUT /v1/users/me/addresses/{id}` — cập nhật
- `DELETE /v1/users/me/addresses/{id}` — xóa
- Default address: chỉ 1 địa chỉ được đánh dấu là default/user

---

## 🛡️ Cơ chế Rate Limiting (Redis)

```
AuthRateLimitInterceptor → áp dụng cho tất cả /v1/auth/* endpoints

AuthProtectionService.allowRequest(ip)
    └─ Redis key: "auth:rate:{ip}"
       Increment counter, TTL 1 phút
       > 5 request/phút → 429 TOO_MANY_REQUESTS

Login lockout:
    └─ Redis key: "auth:fail:{email}:{ip}"
       ≥ 5 lần sai → 429, tự reset sau 15 phút
       Login thành công → xóa counter ngay
```

---

## 🔒 Security Architecture Tóm tắt

```
┌─────────────────────────────────────────────────────────┐
│                    SECURITY LAYERS                      │
├──────────────┬──────────────────────────────────────────┤
│  Token Store │ Chỉ lưu SHA-256 hash, KHÔNG lưu raw     │
│  BCrypt      │ Cost factor = 12 (computationally hard)  │
│  Access JWT  │ HS256, 15 phút, stateless               │
│  Refresh     │ 256-bit random, 7 ngày, rotated          │
│  Rate Limit  │ 5 req/min/IP (Redis, TTL-based)          │
│  Login Lock  │ 5 fails → locked 15 phút/email/IP        │
│  Enumeration │ Same response kể cả email không tồn tại  │
│  Cleanup     │ Scheduled job xóa unverified > 7 ngày    │
│  Audit Log   │ Ghi mọi sự kiện bảo mật vào DB          │
└──────────────┴──────────────────────────────────────────┘
```

---

## 📋 Entities mới trong Phase 2

| Entity | Mục đích | Quan trọng |
|---|---|---|
| `EmailVerificationToken` | Xác thực email, single-use, 24h | hash only |
| `RefreshToken` | Phiên đăng nhập, rotated, 7 ngày | hash only |
| `PasswordResetToken` | Reset mật khẩu, single-use, 15 phút | hash only |
| `SecurityAuditLog` | Log: LOGIN, VERIFY, RESET... | append-only |

---

## ✅ Còn lại trước Phase 3

> [!WARNING]
> Theo memory, Phase 2 COMPLETE nhưng còn 2 acceptance test thực tế:
> 1. **Click link Brevo thật** trong email trình duyệt thật (không phải test)
> 2. **Google login thật** với Google test-user trong trình duyệt

Sau khi xác nhận 2 điều trên → bắt đầu **Phase 3: Product Catalog**.

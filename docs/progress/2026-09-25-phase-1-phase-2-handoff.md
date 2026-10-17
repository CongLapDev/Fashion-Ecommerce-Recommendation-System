# Tổng kết triển khai Phase 1–2 ngày 25/09/2026

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](../../docs/current-system.md) và [bảng coverage](../../docs/00-documentation-audit.md) trước khi sử dụng.


## Mục đích tài liệu

Tài liệu này ghi lại trạng thái thực tế của dự án sau phiên làm việc ngày 25/09/2026. Đây là tài liệu bàn giao để lần làm việc sau có thể nắm nhanh những phần đã triển khai, các quyết định bảo mật, cấu hình cần thiết, bằng chứng kiểm thử và những việc vẫn còn mở.

Nguồn đặc tả chính vẫn là [implementation-roadmap.md](../implementation-roadmap.md). Không ghi giá trị secret thật vào tài liệu hoặc source control.

## Trạng thái tổng quan

- Phase 0 — Hạ tầng: đã hoàn thành trước phiên này.
- Phase 1 — Notification: đã đóng các gate P0 và xác nhận luồng gửi thư thật qua Brevo.
- Phase 2 — User & Auth: đã hoàn thành theo Definition of Done; các luồng xác thực, tài khoản, địa chỉ, JWT, Google Login, liên kết avatar và phục hồi mật khẩu đã có.
- Bộ kiểm thử backend hiện có **59 test**, tất cả đều xanh.
- Frontend vượt qua ESLint, TypeScript/Vite production build và `npm audit` không phát hiện lỗ hổng.

## 1. Phase 1 — Notification

### 1.1 Sửa xung đột component scan của SMTP smoke runner

- SMTP smoke runner là ứng dụng chạy độc lập, không phải JUnit test.
- Runner được đặt tại `backend/src/main/java/com/conglapdev/tools/SmtpSmokeApplication.java`.
- Chỉ được kích hoạt bằng profile `smoketest`, không tham gia application context thông thường hoặc production.
- Việc này loại bỏ xung đột component scan từng khiến các test cần `JdbcTemplate` thất bại.

### 1.2 Sửa topology retry RabbitMQ

- Retry queue không còn trả message về TopicExchange bằng tên queue như một routing key không tồn tại.
- Message hết TTL được trả về worker queue thông qua default exchange và tên queue đích.
- Luồng worker queue → retry queue → worker queue và worker queue → DLQ đã có kiểm thử cấu hình.
- Không thay đổi semantics của các event routing key đang hoạt động.

### 1.3 Khóa invariant địa chỉ nhận thư

Consumer chỉ gửi thư nghiệp vụ khi:

1. Người dùng hiện vẫn tồn tại.
2. Email hiện tại đã được xác minh.
3. Email trong event trùng email hiện tại trong database, không phân biệt hoa thường.

Ngoại lệ duy nhất là thư xác minh chính địa chỉ email trong quá trình đăng ký.

### 1.4 Xác nhận tích hợp hạ tầng

- PostgreSQL, Redis và RabbitMQ đã chạy healthy bằng Docker Compose.
- Flyway V1–V9 được áp dụng thành công.
- `/api/actuator/health` trả trạng thái `UP` cho các thành phần liên quan.
- Event xác minh đã đi qua RabbitMQ, được consumer xử lý và đến hộp thư thật qua Brevo.
- Các worker queue, retry queue và dead-letter queue đã thoát hết message sau smoke test.

## 2. Phase 2 — User & Auth

### 2.1 Các luồng backend đã triển khai

- Đăng ký tài khoản và phát event gửi thư xác minh.
- Xác minh email bằng token dùng một lần, thời hạn 24 giờ.
- Gửi lại thư xác minh và vô hiệu token xác minh cũ.
- Đăng nhập bằng email/mật khẩu; từ chối nếu email chưa xác minh.
- Access JWT thời hạn 15 phút.
- Refresh token ngẫu nhiên, lưu hash, thời hạn 7 ngày và rotate khi refresh.
- Logout bằng cách revoke refresh token.
- Quên mật khẩu, đặt lại mật khẩu và đổi mật khẩu khi đã đăng nhập.
- Thu hồi toàn bộ refresh token sau khi đổi hoặc đặt lại mật khẩu.
- Dọn tài khoản chưa xác minh quá 7 ngày.
- Security audit cho các hành vi bảo mật chính.
- Profile cá nhân và CRUD địa chỉ có kiểm tra ownership/default address.

Các endpoint auth chính nằm dưới `/api/v1/auth`:

- `POST /register`
- `POST /login`
- `POST /verify-email`
- `POST /resend-verification`
- `POST /refresh`
- `POST /logout`
- `POST /forgot-password`
- `POST /reset-password`
- `POST /google`

### 2.2 Các invariant bảo mật đang áp dụng

- Mật khẩu dùng BCrypt cost 12.
- Verification/reset/refresh token được tạo từ 256 bit ngẫu nhiên.
- Database chỉ lưu SHA-256 của các token nhạy cảm.
- Password login yêu cầu `status=ACTIVE` và `email_verified_at` khác `NULL`.
- Refresh token được rotate, token cũ không thể dùng lại.
- Token đặt lại mật khẩu dùng một lần và hết hạn sau 15 phút.
- Sau khi đặt lại thành công, toàn bộ token đặt lại còn lại của user bị vô hiệu.
- Phản hồi quên mật khẩu/gửi lại xác minh không tiết lộ tài khoản có tồn tại hay không.

### 2.3 Google Login

Frontend tải Google Identity Services, nhận Google credential rồi gửi credential về `POST /api/v1/auth/google`. Backend xác minh:

- Chữ ký từ Google JWK Set.
- Thời gian hiệu lực.
- Issuer hợp lệ của Google.
- Audience trùng `GOOGLE_OAUTH_CLIENT_ID`.
- Claim `email_verified=true`.

Nếu email Google trùng tài khoản đã đăng ký:

- Dùng chính bản ghi user hiện tại, không tạo user thứ hai.
- Nếu user chưa xác minh email thì đánh dấu đã xác minh.
- Chỉ nhận ảnh Google khi `avatar_url` hiện tại chưa có giá trị; không ghi đè avatar do user tự chọn hoặc ảnh Cloudinary.
- Giữ nguyên mật khẩu, các trường profile khác và roles hiện có.
- Kiểm tra trạng thái tài khoản rồi cấp JWT/refresh token mới.

Nếu email chưa tồn tại:

- Tạo user mới từ email/tên Google.
- Sinh username không trùng.
- Sinh password ngẫu nhiên nội bộ.
- Lưu claim `picture` hợp lệ vào `users.avatar_url` nếu Google cung cấp.
- Đánh dấu email đã xác minh và cấp token đăng nhập.

Frontend profile hiển thị ảnh từ `avatarUrl`. Nếu URL trống hoặc tải ảnh thất bại, giao diện tự động dùng chữ cái đầu của tên làm fallback.

Integration test bao phủ cả hai invariant avatar: user Google mới nhận ảnh Google và lần đăng nhập tiếp theo không ghi đè avatar tùy chỉnh.

### 2.4 Giới hạn Google không chặn việc đóng Phase 2

Hệ thống hiện ghép tài khoản bằng email đã được Google xác minh, chưa lưu `provider + Google sub`. Đây là hardening dài hạn, không nằm trong Definition of Done hiện tại. Khi cần hỗ trợ nhiều nhà cung cấp danh tính hoặc theo dõi việc đổi email phía nhà cung cấp, nên thêm bảng `user_identities` với unique key `(provider, provider_subject)`.

## 3. Frontend Phase 2

Frontend React hiện có:

- Đăng ký.
- Đăng nhập bằng mật khẩu.
- Nút đăng nhập Google.
- Ảnh đại diện Google trên profile, có fallback khi URL ảnh không tải được.
- Trang xác nhận email với thao tác bấm chủ động trước khi POST token.
- Gửi lại thư xác minh.
- Quên mật khẩu và đặt mật khẩu mới.
- Protected routes và khôi phục phiên.
- Profile, đổi mật khẩu và sổ địa chỉ.

### 3.1 Nguyên nhân nút Google từng không xuất hiện

`vite.config.ts` đặt `envDir = '..'`, do đó Vite đọc `.env` ở thư mục gốc dự án, không đọc `frontend/.env` làm nguồn chính. Frontend cần biến sau trong `.env` gốc:

```env
VITE_GOOGLE_CLIENT_ID=<cùng Web OAuth Client ID với GOOGLE_OAUTH_CLIENT_ID>
```

Sau khi thay đổi biến `VITE_*`, phải khởi động lại Vite.

### 3.2 Khóa thao tác gửi thư trên frontend

Biểu mẫu quên mật khẩu và gửi lại xác minh dùng chung cơ chế:

- Khóa nút trong lúc request đang chạy.
- Hiển thị `Đang gửi…`.
- Quên mật khẩu đếm ngược `05:00`, đồng bộ với backend cooldown 5 phút.
- Gửi lại xác minh đếm ngược `01:00`.
- Nếu request lỗi, nút được mở lại.
- Timer được dọn khi component unmount.

### 3.3 Trải nghiệm đặt lại mật khẩu

- Dùng khóa đồng bộ `useRef` để thao tác nhấn nhanh cũng chỉ tạo một request.
- Khóa ô mật khẩu và nút trong lúc đang xử lý.
- Liên kết thiếu token bị chặn ở trình duyệt, không gọi backend.
- Sau thành công, biểu mẫu được thay bằng thông báo và nút `Đăng nhập ngay`.
- API client giữ lại HTTP status và `error.code` qua lớp `ApiError`.
- Khi nhận `INVALID_OR_EXPIRED_TOKEN`, giao diện hiển thị thông báo tiếng Việt và nút `Gửi liên kết mới`, không hiển thị lỗi kỹ thuật tiếng Anh.
- Lỗi mạng hoặc lỗi tạm thời khác vẫn cho phép thử lại.

Lưu ý: liên kết đã dùng, đã hết 15 phút hoặc đã bị thay thế trước khi cơ chế cooldown được triển khai không thể khôi phục; phải yêu cầu một liên kết mới.

## 4. Chống spam quên mật khẩu

### 4.1 Giới hạn hiện có

- Auth endpoints nhạy cảm có giới hạn chung 5 request/phút/IP qua Redis.
- Login bị khóa 15 phút sau 5 lần thất bại theo cặp email/IP.

### 4.2 Giới hạn mới theo email

- Một thư đặt lại mật khẩu mỗi 5 phút/email.
- Tối đa 5 thư đặt lại mật khẩu trong 24 giờ/email.
- Redis key chỉ chứa SHA-256 fingerprint của normalized email, không chứa email thô.
- Cooldown được lấy nguyên tử bằng Redis `SET IF ABSENT` với TTL.
- Yêu cầu bị chặn trả phản hồi chung nhưng không query user, không tạo token và không publish RabbitMQ event.
- Token đang có không bị vô hiệu nếu yêu cầu mới bị cooldown chặn.
- Nếu Redis không hoạt động, luồng phát hành thư reset fail-closed để bảo vệ quota gửi thư; endpoint vẫn không tiết lộ tài khoản.

Các giá trị có thể cấu hình:

| Biến môi trường | Mặc định | Ý nghĩa |
|---|---:|---|
| `PASSWORD_RESET_TOKEN_EXPIRATION_MINUTES` | `15` | Thời hạn token đặt lại |
| `PASSWORD_RESET_COOLDOWN_MINUTES` | `5` | Thời gian chờ giữa hai lần phát hành thư |
| `PASSWORD_RESET_DAILY_LIMIT` | `5` | Số thư tối đa mỗi email trong 24 giờ |

## 5. Email và Brevo

### 5.1 Sender

- Địa chỉ gửi lấy từ `MAIL_FROM` và phải là sender đã xác minh trên Brevo.
- Tên hiển thị lấy từ `MAIL_FROM_NAME`, mặc định là `HCL Shop`.
- Cả email service và SMTP smoke runner đều gọi `setFrom(fromAddress, fromName)`.

### 5.2 Nội dung tiếng Việt

Toàn bộ subject và nội dung thư người dùng hiện đã được Việt hóa:

- Xác minh địa chỉ thư điện tử.
- Đặt lại mật khẩu.
- Mật khẩu đã được thay đổi.
- Xác nhận đơn hàng.
- Cập nhật trạng thái đơn hàng.
- Xác nhận thanh toán.
- Thư kiểm tra SMTP.

Trạng thái đơn hàng tiếng Anh trong event được ánh xạ sang nhãn tiếng Việt trước khi đưa vào thư. Thư đặt lại ghi đúng thời hạn 15 phút. MIME dùng UTF-8; ký tự lỗi trên một số terminal Windows chỉ là lỗi hiển thị console, không phải encoding của thư.

## 6. Cấu hình môi trường liên quan

Các biến cần có trong `.env` gốc; không commit giá trị thật:

```env
# Brevo
MAIL_HOST=smtp-relay.brevo.com
MAIL_PORT=587
MAIL_USERNAME=<brevo_smtp_key>
MAIL_PASSWORD=<brevo_smtp_key>
MAIL_FROM=<verified_sender_email>
MAIL_FROM_NAME=HCL Shop
FRONTEND_BASE_URL=http://localhost:5173

# Google Identity
GOOGLE_OAUTH_CLIENT_ID=<web_client_id>.apps.googleusercontent.com
GOOGLE_OAUTH_CLIENT_SECRET=<web_client_secret>
VITE_GOOGLE_CLIENT_ID=<web_client_id>.apps.googleusercontent.com

# Password reset
PASSWORD_RESET_TOKEN_EXPIRATION_MINUTES=15
PASSWORD_RESET_COOLDOWN_MINUTES=5
PASSWORD_RESET_DAILY_LIMIT=5

# Cloudinary — giữ secret ngoài source control
CLOUDINARY_CLOUD_NAME=<cloud_name>
CLOUDINARY_API_KEY=<api_key>
CLOUDINARY_API_SECRET=<api_secret>
CLOUDINARY_URL=cloudinary://<api_key>:<api_secret>@<cloud_name>
```

Google OAuth app hiện dùng chế độ Testing; tài khoản thử nghiệm phải nằm trong danh sách Test users. Authorized JavaScript origin local cần khớp URL Vite, thường là `http://localhost:5173`.

## 7. Các file quan trọng đã tác động

### Backend

- `backend/src/main/java/com/conglapdev/fashionecommerce/auth/`
- `backend/src/main/java/com/conglapdev/fashionecommerce/user/`
- `backend/src/main/java/com/conglapdev/fashionecommerce/shared/security/AuthProtectionService.java`
- `backend/src/main/java/com/conglapdev/fashionecommerce/shared/config/SecurityConfig.java`
- `backend/src/main/java/com/conglapdev/fashionecommerce/shared/config/WebConfig.java`
- `backend/src/main/java/com/conglapdev/fashionecommerce/notification/email/BrevoEmailService.java`
- `backend/src/main/resources/application.yml`

### Frontend

- `frontend/src/api/client.ts`
- `frontend/src/auth/`
- `frontend/src/pages/LoginPage.tsx`
- `frontend/src/pages/EmailActionPages.tsx`
- `frontend/src/pages/ProfilePage.tsx`
- `frontend/src/components/`
- `frontend/src/App.tsx`
- `frontend/src/App.css`

### Kiểm thử

- `backend/src/test/java/com/conglapdev/fashionecommerce/auth/controller/AuthFlowIntegrationTest.java`
- `backend/src/test/java/com/conglapdev/fashionecommerce/auth/service/AuthServiceTest.java`
- `backend/src/test/java/com/conglapdev/fashionecommerce/shared/security/AuthProtectionServiceTest.java`
- `backend/src/test/java/com/conglapdev/fashionecommerce/notification/email/BrevoEmailServiceTest.java`
- `backend/src/test/java/com/conglapdev/fashionecommerce/notification/consumer/EmailConsumerTest.java`

## 8. Bằng chứng kiểm thử cuối phiên

Backend:

```text
mvn test
Tests run: 59, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

Frontend:

```text
npm run lint
ESLint thành công

npm run build
TypeScript + Vite production build thành công
53 modules transformed

npm audit --audit-level=high
found 0 vulnerabilities
```

`git diff --check` không phát hiện lỗi whitespace; các cảnh báo LF/CRLF là thông báo line-ending trên Windows.

## 9. Cách kiểm tra thủ công sau khi khởi động lại

1. Bảo đảm PostgreSQL, Redis và RabbitMQ đang healthy.
2. Khởi động lại backend để nhận cấu hình rate limit mới.
3. Khởi động lại Vite để nhận các biến `VITE_*`.
4. Yêu cầu đặt lại mật khẩu đúng một lần.
5. Mở liên kết trong thư mới nhất và đặt mật khẩu mới.
6. Xác nhận màn hình thành công có nút `Đăng nhập ngay`.
7. Thử dùng lại cùng liên kết; giao diện phải báo liên kết không còn hiệu lực và hiện nút `Gửi liên kết mới`.
8. Thử yêu cầu lại trong 5 phút; không được có thêm event/thư mới dù API vẫn trả phản hồi chống dò tài khoản.
9. Kiểm tra Google Login bằng tài khoản nằm trong OAuth Test users; mở profile và xác nhận ảnh Google xuất hiện.
10. Đặt một URL avatar tùy chỉnh, đăng xuất rồi đăng nhập Google lại; avatar tùy chỉnh phải được giữ nguyên.

## 10. Việc nên làm tiếp theo

Phase 2 đã đáp ứng Definition of Done và được đóng về mặt triển khai/kiểm thử tự động. Trước khi bắt đầu Phase 3:

- Thực hiện acceptance test ngắn trên trình duyệt thật cho Google Login, ảnh đại diện và liên kết reset sau khi backend/frontend restart.
- Việc lưu Google `sub` là hardening dài hạn, không phải blocker của Phase 3.
- Bắt đầu Phase 3 — Catalog theo roadmap.
- Phase 3 sẽ dùng Cloudinary; cần xác nhận các biến Cloudinary vẫn tồn tại trong `.env` local trước khi chạy seed/upload, nhưng không ghi giá trị secret vào tài liệu.

## 11. Thứ tự đọc khi tiếp tục phiên sau

1. `docs/implementation-roadmap.md` — Phase 2 và Phase 3.
2. Tài liệu này.
3. `.agents/memory/fashion-ecommerce.md`.
4. `backend/src/main/java/com/conglapdev/fashionecommerce/auth/service/AuthService.java`.
5. `backend/src/main/java/com/conglapdev/fashionecommerce/shared/security/AuthProtectionService.java`.
6. `frontend/src/pages/LoginPage.tsx` và `frontend/src/pages/EmailActionPages.tsx`.

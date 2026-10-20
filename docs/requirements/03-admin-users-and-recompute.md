# Phase 11C — Quản lý người dùng và recompute

Phạm vi: Admin đọc tài khoản, thống kê mua hàng, snapshot Tầng 1; ban/restore có lý do; thu hồi phiên; recompute từng user; sweeper giải phóng sự kiện dirty trong RAM. Giữ nguyên thuật toán chấm điểm, endpoint recompute và cờ mặc định scheduler/freshness=false. UI dùng DESIGN.md.

## API

Tất cả endpoint yêu cầu ROLE_ADMIN, context path `/api`. Dùng ApiResponse/PageResponse hiện có; ID là UUID.

| Method | Path | Contract |
|---|---|---|
| GET | `/api/v1/admin/users` | `search` tên/email (literal, tối đa 150); `role`; `status`; `verified`; `from`/`to` ngày ISO, inclusive theo UTC; `page>=0`, `size=1..100` |
| GET | `/api/v1/admin/users/{id}` | user, phone, orders, recommendation, 20 statusHistory gần nhất |
| PATCH | `/api/v1/admin/users/{id}/status` | `{status: "BANNED" hoặc "RESTORE", reason: "...", expectedSecurityVersion: 0}`; reason bắt buộc, tối đa 1000 ký tự |
| POST | `/api/v1/admin/recommendations/users/{id}/recompute` | Endpoint hiện có; trả status, userId, candidateCount, computedAt |

Summary gồm id/email/fullName/avatarUrl/status/emailVerified/createdAt/securityVersion/roles; không trả password hash, token hay dữ liệu nhạy cảm khác. Danh sách phân trang tại DB, batch đọc roles theo các user trong trang.

Orders có totalOrders, deliveredOrders (DELIVERED/COMPLETED), returnedOrders, deliveredPaidAmount (chỉ DELIVERED/COMPLETED + PAID, loại RETURNED), tối đa 10 đơn gần đây. Đây là thống kê từng tài khoản, chưa phải dashboard doanh thu. Recommendation có lastComputedAt từ snapshot PostgreSQL, candidateCount từ projection Redis và cacheAvailable. Cache lỗi trả candidateCount=null/cacheAvailable=false, không giả thành số 0.

## Ban, restore và audit

- V20 thêm security_version NOT NULL DEFAULT 0, status_before_ban và user_status_history. Không sửa V1–V19.
- Transaction status khóa hàng ROLE_ADMIN → target User → actor User. Sau khóa kiểm tra lại tập Admin và actor. Mọi status decision đi qua đường này; không có endpoint sửa role trong phạm vi này.
- Ban chính mình trả 400 ADMIN_SELF_BAN. Ban Admin ACTIVE duy nhất trả 400 LAST_ACTIVE_ADMIN. Hai Admin khóa chéo đồng thời không thể cùng bị khóa.
- Actor phải còn ACTIVE/ROLE_ADMIN sau khi chờ khóa. Không tìm thấy target trả 404 USER_NOT_FOUND. expectedSecurityVersion cũ hoặc action không phù hợp trạng thái hiện tại trả 409 USER_STATUS_CONFLICT.
- Ban lưu trạng thái trước đó, tăng securityVersion đúng một lần, gọi Auth-owned UserSessionRevoker xóa mọi refresh token và ghi lịch sử cùng transaction. Bất kỳ lỗi nào đều rollback cả bốn phần.
- RESTORE chỉ dành cho BANNED, phục hồi ACTIVE hoặc INACTIVE đã lưu. Ban legacy thiếu trạng thái trước ban phục hồi INACTIVE. Không tự xác minh email. Mở khóa không giảm securityVersion và không khôi phục token cũ.
- UI ẩn self-ban, yêu cầu reason cho cả ban/restore, chặn double submit, hiển thị lỗi last-admin và tải lại khi version conflict. Server vẫn kiểm tra độc lập.

## JWT và login/refresh concurrency

- Access JWT mới có claim `securityVersion`. Nimbus decoder giữ signature/issuer/expiry validator và bổ sung UserSecurityTokenValidator.
- Validator đọc trạng thái/version hiện tại qua UserReadPort, không dùng cache có độ trễ. Chỉ ACTIVE và version bằng DB mới hợp lệ. Tài khoản không tồn tại, trạng thái khác ACTIVE, claim sai kiểu/âm/tương lai hoặc DB lỗi đều từ chối xác thực (401).
- Token cũ thiếu claim được coi là version 0, chỉ hợp lệ khi DB version vẫn 0. Sau lần ban đầu tiên, token trước ban tiếp tục bị chặn cả sau restore.
- Login/Google login khóa User trước khi đọc trạng thái và cấp token. Refresh dùng scalar user ID từ token hash → khóa User → đọc lại refresh token. Ban cũng khóa cùng User trước khi xóa token, nên refresh đang chạy không thể tạo lại phiên hợp lệ sau ban.
- User dùng DynamicUpdate để profile/email/password update không ghi đè các cột trạng thái/version từ entity đã đọc trước đó.

## Sweeper và ý nghĩa thời gian

- `UserFreshnessTracker.sweepPending()` có `@Scheduled(fixedDelay = 60000)`, return ngay nếu freshness disabled.
- Chỉ duyệt `states.values()` trong RAM; không gọi API lấy tất cả user và không scan bảng DB. State giữ userId để enqueue đúng người.
- Chỉ enqueue khi đủ viewThreshold hoặc có high-value pending, không computing và qua cooldown so với lastDirtyAt cùng mốc request/compute trước đó. Dùng monitor của state chung với markDirty để không enqueue trùng.
- Busy lock/worker failure không làm mất pending counters; sweeper thử lại khi đủ điều kiện. Không tự tạo personalized behavior cho cold user.
- **60 giây của sweeper là khoảng quét, 60 giây của freshness là cooldown, 6 giờ là batch scheduler.** Đây là ba cơ chế khác nhau; không phải cam kết thời gian chạy compute. Pending có thể chờ thêm một nhịp quét sau khi qua cooldown. Base config giữ hai flags false; test/demo được override riêng.

## Kiểm chứng

Xem báo cáo Phase 11C trong `docs/progress/` để lấy lệnh, kết quả thực chạy và giới hạn. PostgreSQL integration tests kiểm tra ban/unban, JWT/refresh thật, rollback và ban/refresh/cross-admin concurrency. Unit tests dùng clock kiểm soát cho sweeper; frontend tests kiểm tra filters/dialog/conflict/recompute. Harness `node scripts/acceptance/admin-users.cjs` khởi tạo môi trường local cô lập, chạy API/Chrome thật, chờ sweeper định kỳ và dọn tài nguyên riêng sau khi xong.

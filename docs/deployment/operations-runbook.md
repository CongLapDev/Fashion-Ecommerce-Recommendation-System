# Runbook vận hành, sự cố và khôi phục

Đối chiếu config/source ngày24/10/2026. Bổ sung cho [Azure/Vercel](azure-vercel-demo.md), [trusted proxy](trusted-proxy.md), [deployment design](../architecture/05-deployment.md). Đây là quy trình chuẩn bị; **chưa xác nhận deploy, restore hoặc đạt RPO/RTO mới**. Không thực thi lệnh phá dữ liệu trong đợt docs.

## 1. Vai trò và điều kiện thay đổi

- Operator quản lý hạ tầng/config/backup; Admin nghiệp vụ quản lý catalog/order/return/user trong UI. Admin không mặc nhiên được reset database.
- Trước release: chốt commit/image tag, test manifest, DB hiện tại/Flyway, backup, downtime và người chịu trách nhiệm. Giữ image/config trước đó.
- Không in `.env`, cấu hình Compose đầy đủ, connection URL hoặc JWT ra log chia sẻ. Dùng `config --quiet`; không đưa secret vào VITE_*.
- Local dùng root Compose; production dùng standalone `infrastructure/production/compose.yml`, không overlay mù hai môi trường.

## 2. Cấu hình trọng yếu

| Nhóm | Source/biến | Cần kiểm |
|---|---|---|
| Database | Profile dev/prod, POSTGRES_* / datasource | Đúng database, backup, Flyway; không dùng password mặc định khi public |
| Redis/AMQP | Profile/config Compose | Auth, network riêng, health/queue, version broker phù hợp volume |
| JWT | JWT_SECRET, issuer/access/refresh TTL | Secret đủ mạnh, role/status/version check |
| Origins/proxy | CORS_ALLOWED_ORIGINS, TRUSTED_PROXIES | Origin chính xác, không tin XFF từ mọi peer |
| Providers | SMTP/Cloudinary/Google/ZaloPay | Sender/audience/callback/redirect; health không thay integration |
| Batch | RECOMMENDATION_SCHEDULER_ENABLED=false trong base | Bật chủ đích; trending10min, batch6h mặc định |
| Freshness | RECOMMENDATION_FRESHNESS_ENABLED=true trong base/prod | Env=false để tắt; sweeper RAM60s, cooldown60s/thin user10s; global context RAM TTL5 phút; không DB scan trong sweep |
| Order expiry | ORDER_EXPIRATION_ENABLED=true trong base | Age15min, cron mỗi phút, đúng lifecycle payment |
| Backfill/reconcile | PURCHASE_BACKFILL_ENABLED và ZALOPAY_RECONCILIATION_ENABLED=false trong base | Chỉ bật sau đối soát |

Base config không được mô tả thành runtime đã bật. Production Compose có thể override; kiểm cấu hình hiệu lực bằng cách không lộ secrets.

## 3. Startup và smoke

1. Kiểm volume/network/port và identity DB hiện có; không tạo DB mới chỉ vì service chưa ready.
2. Khởi động PostgreSQL/Redis/RabbitMQ, đợi health.
3. Backend chạy Flyway; kiểm version/checksum/log startup, không tự repair.
4. Kiểm health/info, API public; login mới, protected GET và một thao tác demo có readback. Health một mình chưa đủ.
5. Kiểm frontend deep link, CORS, Google/payment redirect; không lẫn localhost/production.
6. Sau import mới cân nhắc warm cache/jobs; đối soát pending order/reservation/payment/coupon và queue trước bật writer định kỳ.

Lệnh local ở [demo](../user-guide/03-demo-and-troubleshooting.md); SSH và Azure Portal theo [Azure guide](azure-vercel-demo.md). Không sao chép credential mặc định local thành production public.

## 4. Quan sát và alert đề xuất

| Tín hiệu | Ý nghĩa | Hành động |
|---|---|---|
| HTTP5xx, latency, DB pool wait | Lỗi hoặc contention | Xem endpoint/log đã che dữ liệu, DB lock và provider latency |
| CPU/RAM/disk | Cạn tài nguyên VM/volume/log | Giảm tải, rotate có kiểm soát; không xóa DB volume |
| AMQP backlog/retry/DLQ | Consumer/provider chậm | Kiểm consumer/mail, dedup; không purge để che backlog |
| Pending payment/expired order | Callback/query/expiry gián đoạn | Đối soát provider trước kết luận chưa thu tiền |
| Quantity/reserved | Reservation kẹt hoặc sai dữ liệu | Tìm order/receipt/lifecycle; không set reserved=0 hàng loạt |
| Returns REQUESTED | Admin cần liên hệ khách | SLA nghiệp vụ, chưa có auto-refund |
| Snapshot age/compute errors | Gợi ý cũ | Đọc flags/worker/cache; recompute có chủ đích |
| Backup freshness | Nguy cơ mất dữ liệu | Kiểm manifest/restore test, cảnh báo quá hạn |

Đây là danh mục nên bổ sung, không khẳng định đã có Prometheus/Grafana/Sentry hoặc trực24/7. Actuator health/info không đồng nghĩa full observability.

## 5. Incident playbook

### Backend/DB không lên

Ghi thời điểm/release và mức ảnh hưởng; đọc startup log/container state. Kiểm quyền đọc secret file, port, disk, DB readiness và Flyway. Không bỏ checksum hoặc tắt Flyway để lên nhanh. Nếu migrate lỗi, xác định phần schema/transaction đã áp dụng trước xử lý; không lặp SQL phá dữ liệu.

### Redis/RabbitMQ gián đoạn

Tách DB core khỏi cache/projection/async side effects. Kiểm network/auth/memory/disk và consumer; khôi phục service rồi readback nghiệp vụ, không hứa mọi API vẫn200. Cache có thể dựng lại; pending freshness RAM không bền qua restart; Rabbit messages không nằm trong PG dump.

### Provider timeout hoặc mất callback

Giữ order/payment-attempt ID và mốc thời gian an toàn. Query/verify theo contract; tránh tạo payment lặp chỉ vì browser không nhận response. Phân biệt PENDING/PAID/manual-refund marker; không đánh REFUNDED khi chưa đối soát thực.

### Nghi lộ credential/token

Khoanh vùng, thu hồi/rotate theo quyền hệ thống và đánh giá phiên/provider bị ảnh hưởng. Ban tăng securityVersion có thể chặn phiên user target; đổi mật khẩu hiện không mặc nhiên thu hồi mọi access JWT. Không đưa secret mới vào ticket/log/chat.

## 6. Backup và đối soát

- PostgreSQL backup nhất quán gồm business tables và Flyway history. Quiesce writer khi cần manifest đồng bộ; ghi commit/schema/thời gian/table counts và hash file.
- Không ghi dump binary qua text pipeline PowerShell cũ. Theo Azure guide, tạo file trong container rồi copy/transfer binary và kiểm hash. Mã hóa/ACL backup; không commit dump.
- Cloudinary assets phải bảo toàn riêng; PG dump chỉ giữ URL/publicId. Redis session/cache local và Rabbit pending messages không tự được copy từ PG dump.
- Manifest cấu hình không chứa secret; backup secrets qua kênh riêng được phép. Chốt retention/RPO/RTO; chưa có số đo để cam kết trong đợt này.

## 7. Restore drill, migration và rollback

**Chỉ thử restore vào DB/volume cách ly đã xác minh.** Không overwrite DB đang phục vụ. Kiểm hash/format, Postgres version/extensions; restore → schema/checksum/counts → FK/uniqueness → login/ownership/order/history → inventory/receipt/coupon → asset/provider config. Ghi thời gian và dữ liệu thiếu để đo RTO/RPO; exit0 chưa đủ.

Rehearse migration trên bản sao trước release. Baseline V1–V22 không sửa; đánh giá schema forward/backward compatibility. Rollback image không tự rollback DB. Restore dump cũ sau khi writer chạy làm mất giao dịch mới, phải có đối soát và quy trình được chấp thuận.

Trước tắt VM/service: ngừng writer đúng cách, drain pending work theo kế hoạch, ghi identity volume. Khi chạy lại, health + business smoke và đối soát job. Không dùng `down -v`, reseed, re-upload Cloudinary hoặc xóa queue như recovery thường lệ.

[Sơ đồ restore drill đề xuất](../diagrams/rendered/activity/09-backup-restore-drill.svg), [dữ liệu gốc/dẫn xuất](../diagrams/rendered/data-flow/05-data-lifecycle.svg), [event delivery](../architecture/13-event-catalog-and-delivery.md).

## 8. Mẫu biên bản vận hành

| Mục | Giá trị cần ghi khi thực hiện |
|---|---|
| Incident/release ID, operator, thời gian | Chưa thực hiện trong đợt docs |
| Commit/image/config version | Không chứa secret |
| DB identity/schema/backup manifest | Lưu riêng an toàn, không dán business rows |
| Command/check/result | Exit/status thực tế, không chép kỳ vọng thành kết quả |
| Impact/data reconciliation | Order/payment/stock/queue/asset |
| Recovery duration/RPO | Đo thực tế |
| Follow-up/owner | Việc còn thiếu và hạn hoàn thành |

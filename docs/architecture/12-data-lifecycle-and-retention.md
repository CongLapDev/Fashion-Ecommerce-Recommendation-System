# Vòng đời dữ liệu, cache và retention

Đối chiếu source `d123adf`,24/10/2026. “TTL” của cache khác “retention” của dữ liệu bền vững; hết Redis TTL không có nghĩa xóa order/user_events trong PostgreSQL.

## Phân loại dữ liệu

| Loại | Source of truth | Dẫn xuất/hiển thị | Có thể tái tạo? |
|---|---|---|---|
| User/role/địa chỉ | PostgreSQL | Profile UI, JWT claims lúc cấp | Không được tự seed lại khi mất |
| Catalog/variants | PostgreSQL; ảnh nằm provider ngoài | Public DTO, image thumbnail | Không coi Cloudinary asset là phần có trong DB dump |
| Giỏ Guest | localStorage browser | Cart UI | Mất browser storage có thể mất giỏ |
| Giỏ Customer/wishlist | PostgreSQL | Cart/wishlist UI | Không lấy giỏ Guest làm trạng thái server sau merge |
| Đơn/items/history/return | PostgreSQL snapshots | Customer/Admin/reporting views | Cần backup, không thay bằng catalog hiện tại |
| user_events | PostgreSQL, owner User | Snapshot long-term và popularity/interaction | Không xóa để “làm sạch cache” |
| Snapshot/candidate | Snapshot PostgreSQL; candidate Redis | rec:user, rec:trending | Candidate có thể compute lại; mất state/TTL ảnh hưởng freshness |
| Session context | Redis recent pairs + session UUID browser | Online boost | Ngắn hạn, không thay history bền vững |
| Telemetry | PostgreSQL recommendation_telemetry | CTR/cohort/Top/coverage báo cáo | Không backfill impression giả từ view event |
| Notification | PostgreSQL; email provider ngoài | Unread Redis cache | Cache count có thể tái tạo; email đã gửi không rollback |

## Các mốc cấu hình mặc định

| Mốc | Giá trị trong source/config | Ý nghĩa và giới hạn |
|---|---|---|
| Access JWT | 15 phút theo900000ms mặc định | Ban còn kiểm version/status; không chỉ chờ expiry |
| Refresh | 7 ngày | DB giữ hash và revoked/expiry; mỗi refresh rotate |
| Verify email / reset token | 24 giờ /15 phút | One-use/usability check; không ghi raw vào DB |
| Unverified cleanup | 7 ngày retention mặc định | Job riêng; không áp dụng cho mọi tài khoản ACTIVE/history |
| Personalized candidates | 7 giờ | RedisCandidateCache; không bằng chu kỳ scheduler6h |
| Trending | 15 phút | Cache/persistent history khác nhau; fallback projection không được sống vô hạn do Redis lỗi |
| Session context | 2 giờ, tối đa20 pair | Replace pair/trim, refresh TTL khi cập nhật |
| Notification unread count | 5 phút | Invalidate khi đọc theo service; không realtime push |
| User compute lease | 60 giây | Compare-delete owner; chưa renewal/fencing đầy đủ |
| Freshness cooldown | 60s; thin/new-user10s | Điều kiện enqueue, không thời gian engine chạy |
| RAM sweeper | fixedDelay60000ms | Freshness mặc định bật; quét dirty states RAM, không full DB scan; cooldown từ enqueue/compute, không chờ thêm từ lastDirtyAt |
| Shared scoring context | RAM TTL5 phút | Job đơn lẻ/Admin dùng chung; batch xây riêng; mất khi restart, không persist |
| Batch / trending scheduler | cron6h /delay10 phút | Mặc định enabled=false |
| Order expiration | 15 phút, job theo cron mỗi phút mặc định | Chỉ order pending thuộc điều kiện expiration; không SLA đúng phút cho mọi đơn |
| Polling Admin | 30s khi visible | Badge/work queue/dashboard tùy hook; không event stream |

Mặc định có thể bị environment override; đọc config thật trước báo thời gian vận hành. Không mở `.env` vào báo cáo để chứng minh override.

## Những dữ liệu chưa có cleanup/retention policy đầy đủ

- Chưa có retention job tổng quát cho user_events/recommendation_telemetry hoặc toàn bộ audit/order history.
- DirtyState map RAM chưa có eviction và mất khi process restart; behavior DB bền vững vẫn còn nhưng pending counters không tự phục hồi nguyên vẹn.
- Không có quy trình xóa tài khoản/quyền riêng tư end-to-end hoặc SLA xóa dữ liệu đã audit trong task này.
- Dump PostgreSQL không chứa Redis projection, AMQP pending messages hoặc binary Cloudinary; rollback image không rollback schema/data tự động.

## Các bước phục hồi theo loại dữ liệu

1. Xác định mất cache hay mất dữ liệu bền vững, đọc health/log đã che secret; không reset DB để xử lý Redis lỗi.
2. Cache mất: phục vụ fallback, recompute có chủ đích; không tự bật batch/backfill toàn hệ thống.
3. Dữ liệu DB mất/hỏng: theo [runbook](../deployment/operations-runbook.md), backup trước, kiểm môi trường và restore riêng; cần bằng chứng row counts/Flyway.
4. Ảnh legacy mờ: frontend thử đúng asset lớn trên CDN; không sinh lại chi tiết ảnh nhỏ hoặc sửa mapping hàng loạt theo tên màu đoán.
5. Broker gián đoạn: đối soát DB/event cần gửi lại theo nghiệp vụ, không suy afterCommit là durable outbox.

## Source

[application.yml](../../backend/src/main/resources/application.yml), [RedisCandidateCache](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/RedisCandidateCache.java), [RedisSessionEventStore](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/RedisSessionEventStore.java), [UserFreshnessTracker](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/UserFreshnessTracker.java), [NotificationService](../../backend/src/main/java/com/conglapdev/fashionecommerce/notification/service/NotificationService.java), [database docs](../database/03-physical-data-design.md).

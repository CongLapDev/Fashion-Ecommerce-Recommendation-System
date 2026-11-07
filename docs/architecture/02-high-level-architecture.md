# 02 — Kiến trúc tổng thể hiện hành

Đối chiếu source và metadata READ ONLY ngày 22/10/2026, HEAD614616f. [Sơ đồ](../diagrams/architecture/02-high-level-architecture.puml), [module](03-modular-monolith.md), [hiện trạng](../current-system.md).

## Thành phần

- React18 SPA/Vite6, React Router, Tailwind4; browser gọi REST /api/v1, JWT + X-Session-Id. Không SSR, không server-side session của frontend.
- Spring Boot3.5.16/Java21: một process, 12 package nghiệp vụ, package admin tổng hợp read-only và shared. Package ownership khác với9 nhóm dữ liệu trình bày trong database docs.
- PostgreSQL16:36 bảng nghiệp vụ,295 cột,6 view qua22 migration; source of truth duy nhất cho durable commerce/behavior/snapshot.
- Redis7: cache/projection/counter/lock, không phải DB thứ hai hoặc nơi giữ cart Customer.
- RabbitMQ3.13: topic exchange fashionshop.events, direct DLX fashionshop.dlx; email/notification/recommendation workers, dead queue và2 retry queues.
- Cloudinary, Google Identity Services, ZaloPay sandbox, Brevo SMTP bên ngoài.
- Compose hiện chạy3 infrastructure services; app chạy bằng Java/Vite ngoài Compose. Worktree có Dockerfile/production Compose/proxy đang chuẩn bị; sự hiện diện file không chứng minh app containers/production đã chạy.

## Redis registry có writer trong code

| Key | TTL mặc định | Owner / hành vi |
|---|---|---|
| rec:{userId} |7 giờ| Recommendation top150 cache schemaVersion2; compute ghi đè |
| rec:trending |15 phút| Trending score, in-process last projection có hạn; Catalog fallback khi miss |
| sess:{sessionId}:recent |2 giờ| ZSET, max20 unique product/event pairs, Lua upsert/trim |
| rec:compute:{userId} |60 giây| SET NX token, compare-and-delete unlock |
| ratelimit:event:identity:{fingerprint} |60 giây| Event API60/phút, INCR/EXPIRE Lua atomic |
| ratelimit:event:ip:{fingerprint} |60 giây| Event API300/phút, trusted proxy mặc định rỗng |
| auth:rate:{ip} |1 phút| AuthProtectionService, max5 request theo usage trong Auth |
| auth:fail:{email}:{ip} |15 phút| Fail-login counter, khóa tạm khi >=5, xóa khi thành công |
| auth:password-reset:cooldown:{fingerprint} |5 phút, cấu hình| Cooldown reset email |
| auth:password-reset:daily:{fingerprint} |1 ngày| Reset quota mặc định5 |
| ratelimit:telemetry:{userId} |60 giây| Customer telemetry60 requests/phút, Lua atomic, fail-closed khi Redis lỗi |
| notif:unread:{userId} |5 phút| Cache unread count, đọc DB khi miss; invalidate ở NotificationService |

product:{slug}, coupon:active, ratelimit:auth:{ip} là tên trong thiết kế cũ, **không có writer tương ứng trong implementation**. Không trình bày chúng như cache đã chạy. Candidate/session projection mất không làm mất DB; không phải mọi request Redis lỗi đều tính lại toàn catalog. Trending single-flight hiện chỉ trong JVM.

## RabbitMQ catalog và consumers thực

| Routing key | Producer | Queues tiêu thụ |
|---|---|---|
| auth.email.verification.requested |Auth| email |
| auth.password.reset.requested |Auth| email |
| auth.password.changed |Auth| email |
| order.created |Order| email, notification |
| order.status.changed |Order| email, notification, recommendation (chỉ COD DELIVERED ghi PURCHASE) |
| payment.completed |Order sau callback đã verify| email, notification, recommendation (ZaloPay PURCHASE) |
| review.created |Review| notification, recommendation (REVIEW event) |

Queue names có prefix fashionshop và suffix .queue. Có6 durable queues gồm3 worker,1 dead,2 retry; đây là cấu hình broker, không phải6 business events. Public POST /api/v1/events ghi PostgreSQL trực tiếp; không đi RabbitMQ. Recommendation không còn binding order.created; migration runner gỡ binding cũ là chuyển tiếp.

PaymentCallbackHandler đồng bộ cập nhật Order; RabbitMQProducer đăng ký publish sau transaction commit. Publish/retry hiện chạy trên thread afterCommit (có backoff sleep), nên broker lỗi vẫn có thể kéo dài response dù email consumer bất đồng bộ. Retry/DLQ không thay transactional outbox; không được tuyên bố exactly-once hoặc không bao giờ block request.

## Ranh giới và trạng thái

Password login active/verified, Google ID token phải verified email. Session UUID không phải JWT; merge guest events best effort không chặn login. Mọi admin route cần ROLE_ADMIN. Xem [security](06-security-flow.md).

Batch6h/trending10m mặc định tắt; event freshness mặc định bật từ 08/11/2026, env=false để tắt. Admin/PURCHASE/REVIEW/cache-miss vẫn là các trigger đã implement. PDP bổ sung40 ứng viên, trộn1:2 như [spec09](09-two-tier-recommendation-engine.md). recommendation_logs legacy không có writer; pipeline hiện hành ghi recommendation_telemetry riêng, có signed HMAC và Admin CTR/coverage. Freshness sweeper60s chỉ quét dirty state trong RAM, không thay chu kỳ batch6h. Job đơn lẻ dùng chung global context RAM tối đa5 phút; batch xây riêng.

Không khẳng định compile-time DAG toàn hệ thống: Auth↔User còn import vòng. Xem [đồ thị và nợ kiến trúc](03-modular-monolith.md).

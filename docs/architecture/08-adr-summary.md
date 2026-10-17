# Tóm tắt Quyết định Kiến trúc

Đồng bộ as-built ngày 17/10/2026 (62a0c5a). Các ADR giữ ý định đã duyệt, nhưng phần triển khai/giới hạn phải đọc cùng [hiện trạng](../current-system.md). Không phát sinh công nghệ hoặc thay đổi code từ lượt đồng bộ này.

## ADR-001 - Chọn Modular Monolith

**Context:** Dự án có một developer, thời gian 15 tuần và các commerce transaction liên kết chặt chẽ; các điều kiện này không đủ để biện minh cho vận hành phân tán.

**Decision:** Triển khai một Spring Boot modular monolith với domain package và interface được phân định rõ.

**Rationale:** Cách này giữ transaction đơn giản, giảm chi phí vận hành và vẫn thể hiện rõ ranh giới sở hữu. Chỉ xem xét microservices khi phát sinh nhu cầu scale độc lập hoặc có nhiều team sở hữu các domain khác nhau.

## ADR-002 - PostgreSQL là Source of Truth

**Context:** Checkout, giữ chỗ tồn kho, audit history và recommendation cần relational join cùng đặc tính ACID.

**Decision:** Dùng PostgreSQL 16 cho toàn bộ dữ liệu nghiệp vụ bền vững, kết hợp Flyway migration và index theo đúng query pattern.

**Rationale:** Constraint, transaction, JSONB, full-text search, CTE và window function đáp ứng quy mô demo đã duyệt mà không cần bổ sung database khác.

## ADR-003 - Pessimistic Locking cho Inventory

**Context:** Các checkout đồng thời không được làm bán vượt số lượng tồn kho giới hạn.

**Decision:** Khóa các inventory row bằng `SELECT ... FOR UPDATE` trong checkout và kiểm tra `quantity - reserved_quantity`.

**Rationale:** Workload nhỏ và tính đúng đắn quan trọng hơn concurrency tối đa. Distributed lock và saga không mang lại giá trị tương xứng trong monolith dùng một database.

## ADR-004 - Ranh giới Sync/Async của Payment

**Context:** Order state phải phản ánh ngay kết quả thanh toán đã xác minh, nhưng email, notification và behavior logging không được kéo dài payment response path.

**Decision:** Payment gọi đồng bộ sang Order qua `PaymentCallbackHandler`; sau khi cập nhật thành công, Order publish `payment.completed` qua RabbitMQ.

**Rationale:** Ranh giới đồng bộ bảo đảm immediate consistency; ranh giới bất đồng bộ cô lập các side effect có thể retry mà không tạo circular dependency ở compile time.

## ADR-005 - Webhook kết hợp Reconciliation

**Context:** Kết quả ZaloPay cần được nhận theo thời gian thực, nhưng callback có thể đến trễ hoặc thất lạc.

**Decision:** Signed webhook là cơ chế nhận kết quả chính thuộc Must Have; scheduled Query Order polling là reconciliation fallback đã có code, opt-in/mặc định tắt, cho transaction PENDING theo cấu hình. Browser return verify/query cũng đã có.

**Rationale:** Webhook tránh polling liên tục, còn reconciliation bù đắp khoảng trống độ tin cậy. Đây là hai lớp bổ trợ, không phải hai phương án cạnh tranh.

## ADR-006 - Giới hạn Phạm vi Redis Cache

**Context:** Recommendation và một số read path có chi phí cao hoặc tần suất lớn, trong khi durable state đã thuộc về PostgreSQL.

**Decision:** Redis chỉ giữ cache/projection có thể tái tạo. Recommendation dùng `rec:{userId}` 7 giờ, `rec:trending` 15 phút, `sess:{sessionId}:recent` 2 giờ và computation lock 60 giây. Lua qua Spring Data Redis bảo đảm nguyên tử cho session upsert/trim và owner-safe unlock. Event API tái sử dụng counter+TTL pattern của Auth nhưng bắt buộc đồng thời identity bucket mặc định 60/phút và IP bucket 300/phút; chỉ tin forwarded IP từ trusted proxy.

**Rationale:** Cache-aside dựa trên TTL dễ khôi phục và ngăn Redis trở thành source of truth thứ hai; cart server và refresh token không lưu trong Redis; Auth vẫn dùng Redis cho rate-limit, failed-login và reset-password protection. Các key thực tế xem 02-high-level-architecture.md.

## ADR-007 - RabbitMQ sau khi Hoàn tất Core State

**Context:** Email, in-app notification và một số logging là các side effect có thể retry.

**Decision:** Event catalog gồm `auth.email.verification.requested`, `auth.password.reset.requested`, `auth.password.changed`, `order.created`, `order.status.changed`, `payment.completed` và `review.created`; behavior ingestion ghi trực tiếp vào PostgreSQL.

Recommendation queue chỉ nhận `payment.completed`, `order.status.changed` và `review.created`. Runner chuyển tiếp idempotent gỡ binding `order.created` cũ, no-op khi queue chưa tồn tại, và được xóa ở bản phát hành kế tiếp sau khi xác nhận toàn bộ môi trường đã qua một lần triển khai Phase 10B và broker không còn binding cũ.

**Rationale:** Event catalog đóng cho phép thể hiện xử lý bất đồng bộ bền vững mà không đặt core state transition sau eventual consistency.

## ADR-008 - Recommendation có thể Giải thích

**Context:** Báo cáo cần chứng minh khả năng cá nhân hóa với dữ liệu giới hạn và không có ML platform.

**Decision:** Dùng engine hai tầng theo [đặc tả chuẩn](09-two-tier-recommendation-engine.md). Tầng precompute tạo snapshot/candidate cache; online hard-filter, session boost và diversity. PDP bổ sung tối đa 40 ứng viên rồi interleave 1 context : 2 nguồn gốc; Home giữ greedy. Khởi tạo lần đầu từ history và freshness opt-in dùng coordinator/single-flight. Xem spec §16/decision log. Backfill idempotent có runner mặc định tắt; synthetic data có `synthetic`, `seedRunId` và `SEED:` key để benchmark không trộn dữ liệu. Guest/cold-start dùng trending pool và optional `X-Session-Id`; login merge best effort, không làm login thất bại.

**Rationale:** Cách tiếp cận này có thể giải thích, kiểm thử và phù hợp quy mô catalog; embedding, vector database và model training vẫn nằm ngoài phạm vi.

## ADR-009 - Snapshot Dữ liệu Giao dịch Lịch sử

**Context:** Dữ liệu Product, giá, địa chỉ và coupon có thể thay đổi sau checkout.

**Decision:** Lưu snapshot của order item, shipping address, giá và coupon code trong Order aggregate thay vì đọc lại giá trị hiện tại về sau.

**Rationale:** Order lịch sử vẫn audit được và hiển thị đúng dữ kiện thương mại tại thời điểm mua, ngay cả khi Catalog hoặc User record thay đổi.

## ADR-010 - Triển khai Docker Compose trên Một Host

**Context:** Mục tiêu là môi trường local/demo có thể tái lập, không phải production cluster.

**Decision ban đầu:** mục tiêu đóng gói frontend/backend/infra trên một host. **Hiện trạng:** docker-compose.yml chỉ có PostgreSQL, Redis, RabbitMQ trong fashion_ecommerce_network, publish port lên host. Backend chạy Java, frontend Vite ngoài Compose. Checkout hiện không có Dockerfile app/Nginx; các thư mục infrastructure chỉ thể hiện ý định chuẩn bị.

**Rationale:** Cách này tạo môi trường cài đặt lặp lại được và ranh giới network rõ ràng mà không cần Kubernetes, service mesh hoặc chi phí của distributed deployment.

## ADR-011 - Xác minh Email trước Login

**Context:** Kiểm tra định dạng hoặc MX không chứng minh mailbox tồn tại; gửi notification đến địa chỉ giả làm giảm độ tin cậy của demo và lãng phí quota email.

**Decision:** Dùng Brevo SMTP qua RabbitMQ để gửi link xác minh. Email/password account chỉ được login khi `email_verified_at IS NOT NULL`; token 256-bit chỉ lưu hash, dùng một lần trong 24 giờ. Link mở trang frontend và cần thao tác `POST` xác nhận để tránh email scanner tự kích hoạt. Google login yêu cầu claim `email_verified=true`. Scheduled job xóa account chưa xác minh sau 7 ngày.

**Rationale:** Click verification là bằng chứng sở hữu mailbox đáng tin cậy nhất trong phạm vi đồ án. Tách `email_verified_at` khỏi account `status` giữ rõ hai concern; cleanup ngăn dữ liệu giả chiếm email/username lâu dài, còn RabbitMQ giữ request đăng ký không phụ thuộc độ trễ SMTP.

---

*Đồng bộ hiện trạng: 2026-10-17. Debt: Auth ↔ User còn vòng import; Order đọc AddressRepository trực tiếp. Publish after-commit chưa có outbox, không bảo đảm delivery đúng một lần.*

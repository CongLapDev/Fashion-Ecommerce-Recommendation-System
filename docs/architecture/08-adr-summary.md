# Tóm tắt Quyết định Kiến trúc

Tất cả bản ghi dưới đây có trạng thái **Accepted** trong baseline trước triển khai. Mỗi bản ghi được viết ngắn gọn theo cấu trúc Context, Decision và Rationale mà không mở rộng phạm vi dự án.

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

**Decision:** Signed webhook là cơ chế nhận kết quả chính thuộc Must Have; scheduled Query Order polling là reconciliation fallback thuộc Should Have cho các transaction `PENDING` quá hạn.

**Rationale:** Webhook tránh polling liên tục, còn reconciliation bù đắp khoảng trống độ tin cậy. Đây là hai lớp bổ trợ, không phải hai phương án cạnh tranh.

## ADR-006 - Giới hạn Phạm vi Redis Cache

**Context:** Recommendation và một số read path có chi phí cao hoặc tần suất lớn, trong khi durable state đã thuộc về PostgreSQL.

**Decision:** Giới hạn Redis trong sáu key pattern có tên và TTL rõ ràng, gồm `rec:{userId}` với 30 phút và `rec:trending` với 15 phút.

**Rationale:** Cache-aside dựa trên TTL dễ khôi phục và ngăn Redis trở thành source of truth thứ hai; cart và authentication session không lưu trong Redis.

## ADR-007 - RabbitMQ sau khi Hoàn tất Core State

**Context:** Email, in-app notification và một số logging là các side effect có thể retry.

**Decision:** Event catalog gồm `auth.email.verification.requested`, `auth.password.reset.requested`, `auth.password.changed`, `order.created`, `order.status.changed`, `payment.completed` và `review.created`; behavior ingestion ghi trực tiếp vào PostgreSQL.

**Rationale:** Event catalog đóng cho phép thể hiện xử lý bất đồng bộ bền vững mà không đặt core state transition sau eventual consistency.

## ADR-008 - Recommendation có thể Giải thích

**Context:** Báo cáo cần chứng minh khả năng cá nhân hóa với dữ liệu giới hạn và không có ML platform.

**Decision:** Snapshot chỉ được tính từ `user_events`: tự động mỗi 6 giờ hoặc đồng bộ cho một User qua endpoint `ROLE_ADMIN`, cả hai dùng chung `PreferenceComputationService`. Manual recompute xóa `rec:{userId}` sau commit; behavior event bình thường không invalidate cache. Candidate bị hard filter theo trạng thái và tồn kho trước khi áp dụng `score = 0.30 × categoryMatch + 0.20 × brandMatch + 0.20 × interaction + 0.15 × popularity + 0.15 × rating`, sau đó tính `final_score = score × priceMatchMultiplier × recentContextBoost`; năm thành phần weighted được chuẩn hóa về `0..1`. Guest và Customer cold-start chỉ dùng `rec:trending`; `recommendation_logs` là nhánh đo CTR Customer thuộc Should Have, độc lập với pipeline.

**Rationale:** Cách tiếp cận này có thể giải thích, kiểm thử và phù hợp quy mô catalog; embedding, vector database và model training vẫn nằm ngoài phạm vi.

## ADR-009 - Snapshot Dữ liệu Giao dịch Lịch sử

**Context:** Dữ liệu Product, giá, địa chỉ và coupon có thể thay đổi sau checkout.

**Decision:** Lưu snapshot của order item, shipping address, giá và coupon code trong Order aggregate thay vì đọc lại giá trị hiện tại về sau.

**Rationale:** Order lịch sử vẫn audit được và hiển thị đúng dữ kiện thương mại tại thời điểm mua, ngay cả khi Catalog hoặc User record thay đổi.

## ADR-010 - Triển khai Docker Compose trên Một Host

**Context:** Mục tiêu là môi trường local/demo có thể tái lập, không phải production cluster.

**Decision:** Chạy frontend, backend, PostgreSQL, Redis và RabbitMQ dưới dạng container trong một private Compose network; dùng external service được quản lý cho identity, payment, image và email.

**Rationale:** Cách này tạo môi trường cài đặt lặp lại được và ranh giới network rõ ràng mà không cần Kubernetes, service mesh hoặc chi phí của distributed deployment.

## ADR-011 - Xác minh Email trước Login

**Context:** Kiểm tra định dạng hoặc MX không chứng minh mailbox tồn tại; gửi notification đến địa chỉ giả làm giảm độ tin cậy của demo và lãng phí quota email.

**Decision:** Dùng Brevo SMTP qua RabbitMQ để gửi link xác minh. Email/password account chỉ được login khi `email_verified_at IS NOT NULL`; token 256-bit chỉ lưu hash, dùng một lần trong 24 giờ. Link mở trang frontend và cần thao tác `POST` xác nhận để tránh email scanner tự kích hoạt. Google login yêu cầu claim `email_verified=true`. Scheduled job xóa account chưa xác minh sau 7 ngày.

**Rationale:** Click verification là bằng chứng sở hữu mailbox đáng tin cậy nhất trong phạm vi đồ án. Tách `email_verified_at` khỏi account `status` giữ rõ hai concern; cleanup ngăn dữ liệu giả chiếm email/username lâu dài, còn RabbitMQ giữ request đăng ký không phụ thuộc độ trễ SMTP.

---

*Phiên bản tài liệu: 1.0 - 2026-08-27*

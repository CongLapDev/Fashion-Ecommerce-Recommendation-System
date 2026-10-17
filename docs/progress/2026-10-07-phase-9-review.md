# Phase 9 — Review Module

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](../../docs/current-system.md) và [bảng coverage](../../docs/00-documentation-audit.md) trước khi sử dụng.


## Scope implemented

- **Database Migration:**
  - Tạo migration lũy kế `V15__add_product_id_to_order_items.sql` bổ sung cột `product_id` vào bảng `order_items`, backfill dữ liệu lịch sử từ `product_variants`, và đánh index `idx_order_items_product_id`.
  - Tuyệt đối giữ nguyên vẹn các migration lịch sử V1-V14.
  - Cập nhật `OrderItemSnapshot`, `OrderItem`, và `OrderCheckoutTransaction` để mọi order item mới luôn lưu snapshot `productId` từ variant.

- **Modular Boundaries & Contracts:**
  - **Order boundary:** Xây dựng Order-owned contract `PurchaseEligibilityReader` và `OrderPurchaseEligibilityAdapter` trong module Order. Review module chỉ tương tác qua contract này để kiểm tra điều kiện mua hàng (`isEligible`, `findEligibleOrderItemIds`), không query trực tiếp repository hoặc bảng của Order.
  - **Catalog boundary:** Xây dựng Catalog-owned write contract `CatalogRatingUpdater` và `CatalogRatingService` cùng method `@Lock(LockModeType.PESSIMISTIC_WRITE) findByIdForUpdate` trên `ProductRepository`. Moderation lấy lock theo thứ tự ổn định Product → Review trước khi đổi trạng thái và cập nhật aggregate, tránh lost update và race approve/reject trên cùng review.
  - **User boundary:** Mở rộng `UserReadPort` và `UserReadAdapter` với batch read `findByIds(...)`, `findAdminUserIds()`, họ tên `fullName`, và `avatarUrl`. Public review không trả `userId`; danh sách author được tải bằng một batch query thay vì N+1.

- **Backend Review Module:**
  - Entity `Review` và enum `ReviewStatus` (`PENDING`, `APPROVED`, `REJECTED`).
  - Strict State Machine: Chỉ cho phép chuyển đổi từ `PENDING → APPROVED` hoặc `PENDING → REJECTED`. Trạng thái `APPROVED` và `REJECTED` là terminal states; chuyển đổi ngược hoặc chéo (`APPROVED ↔ REJECTED`) bị từ chối với mã lỗi `400 INVALID_STATUS_TRANSITION`. Gửi lại trạng thái terminal hiện tại là idempotent (no-op, không tính toán lại aggregate).
  - Rating Aggregation: Chỉ review `APPROVED` được tính vào `avg_rating` và `review_count`. Làm tròn 2 chữ số thập phân (`RoundingMode.HALF_UP`). Khi không còn review approved nào, aggregate tự động reset về `0.00` và `0`.
  - Unique Constraints & Concurrency: DB unique constraints `uk_reviews_user_product` (1 user chỉ review 1 lần / product) và `uk_reviews_order_item` (1 order item chỉ gắn 1 review). Xung đột ghi đồng thời được `GlobalExceptionHandler` bắt và chuyển thành lỗi `409 ALREADY_REVIEWED` hoặc `409 ORDER_ITEM_ALREADY_REVIEWED` ổn định.
  - REST Endpoints (`/api/v1/...`):
    - `GET /v1/products/{productId}/reviews` (Public, phân trang, sort whitelist: `newest`, `rating_desc`, `rating_asc`, chỉ trả review APPROVED).
    - `GET /v1/products/{productId}/reviews/summary` (Public, trả `avgRating`, `reviewCount`, và `ratingBreakdown` 1–5 sao).
    - `GET /v1/products/{productId}/reviews/eligibility` (Customer JWT, nhận `orderItemId` optional và trả `eligible`, `orderItemId`, `reasonCode`).
    - `POST /v1/reviews` (Customer JWT, rating 1–5, content trim tối đa 1000 ký tự, trả 201 Created và trạng thái `PENDING`).
    - `GET /v1/admin/reviews` (ROLE_ADMIN, lọc trạng thái optional, phân trang).
    - `PUT /v1/admin/reviews/{id}/status` (ROLE_ADMIN, chỉ nhận `APPROVED` hoặc `REJECTED`).

- **Events & Notifications:**
  - `ReviewService` chỉ gọi `RabbitMQProducer.publish(...)` một lần. Producer tự hoãn publish tới `afterCommit`; transaction rollback không phát event và không còn đăng ký callback lồng nhau gây publish hai lần.
  - `NotificationConsumer` xử lý thông báo:
    - Gửi notification cho tất cả Admin (`findAdminUserIds`): tiêu đề "New Review Pending Moderation", nội dung review mới đang chờ duyệt.
    - Gửi acknowledgement cho Customer: tiêu đề "Review Submitted", nội dung ghi rõ đánh giá đã nộp và "đang chờ ban quản trị xét duyệt" (không tuyên bố đã công khai).

- **Frontend:**
  - `ProductReviewsSection` trên `ProductDetailPage`:
    - Khối tổng quan điểm đánh giá, số lượt nhận xét, thanh phần trăm phân bổ 1–5 sao.
    - Danh sách review đã duyệt kèm phân trang, chọn sắp xếp (mới nhất, điểm cao nhất, điểm thấp nhất), hiển thị avatar/tên/ngày/sao và nội dung (dùng text thuần túy, không dùng `dangerouslySetInnerHTML`).
    - Form gửi đánh giá cho Customer đủ điều kiện: bộ chọn 1–5 sao thân thiện bàn phím/chuột (`role="radiogroup"`), textarea giới hạn 1000 ký tự kèm bộ đếm, thông báo thành công sau khi gửi.
    - Xử lý các trạng thái rỗng, đang tải, và thông báo khi chưa mua hoặc đã đánh giá.
  - `OrderDetailPage`:
    - Hiển thị nút "Viết đánh giá sản phẩm" cho từng sản phẩm trong các đơn hàng có trạng thái `DELIVERED` hoặc `COMPLETED`.
    - Điều hướng an toàn sang trang chi tiết sản phẩm kèm tham số `orderItemId`.
  - `AdminReviewsPage`:
    - Tabs bộ lọc trạng thái: Tất cả, Chờ duyệt (`PENDING`), Đã duyệt (`APPROVED`), Từ chối (`REJECTED`).
    - Bảng danh sách review với email khách hàng, mã sản phẩm, số sao, nội dung trích đoạn, thời gian, và badge trạng thái.
    - Hộp thoại modal xác nhận Duyệt / Từ chối kèm cơ chế chống double-click (`actionBusy`).
    - Tự động nạp lại dữ liệu sau thao tác và phân trang chuẩn.
  - Menu Quản trị & Routing:
    - Bổ sung route `/admin/reviews` và liên kết "Đánh giá" trong sidebar của `AdminLayout`.

## Verification evidence

- **Backend Clean Verify:**
  - Lệnh: `mvn clean verify`
  - Kết quả: **245 tests run, 0 failures, 0 errors, 2 skipped** (2 bài test ZaloPay sandbox tùy chọn) tại full gate; targeted validation test bổ sung sau đó cũng pass.
- **Review Unit & State Machine Tests:**
  - `ReviewStateMachineTest`: 12/12 passed (kiểm thử chuyển đổi hợp lệ `PENDING → APPROVED/REJECTED`, idempotent re-approval/re-rejection, cấm chuyển chéo giữa terminal states).
  - `ReviewServiceTest`: 11/11 passed (kiểm thử eligibility theo product/order item, create review và batch author read chống N+1).
  - `AdminReviewServiceTest`: 5/5 passed (kiểm thử duyệt, từ chối, idempotent moderation, aggregate updates).
  - `ReviewControllerTest`: 8/8 passed (kiểm thử phân quyền endpoints Customer/Public, rating và content > 1000 ký tự trả validation lỗi 400).
  - `AdminReviewControllerTest`: 4/4 passed (kiểm thử phân quyền ROLE_ADMIN, 403 cho Customer, cập nhật status).
  - `NotificationConsumerTest`: 5/5 passed (kiểm thử sinh thông báo Admin & Customer khi nhận ReviewCreatedMessage).
- **PostgreSQL Testcontainers Integration Tests:**
  - `ReviewPostgresIntegrationTest`: 10/10 passed với PostgreSQL 16 thật:
    - Tạo review `PENDING` từ đơn hàng `DELIVERED`/`COMPLETED`.
    - Đơn hàng chưa giao (`PENDING`, `SHIPPED`) hoặc không thuộc user bị từ chối `403`.
    - Trùng (user, product) trả `409 ALREADY_REVIEWED`.
    - Trùng order item trả `409 ORDER_ITEM_ALREADY_REVIEWED`.
    - API public chỉ thấy review `APPROVED`.
    - Approve cập nhật aggregate `avg_rating` và `review_count`.
    - Reject không thay đổi aggregate.
    - Approve/Reject lặp cùng trạng thái không làm lệch aggregate.
    - Chuyển chéo trạng thái terminal bị từ chối `400`.
    - Hai Admin kiểm duyệt đồng thời trên cùng sản phẩm duy trì tính nhất quán aggregate nhờ Pessimistic Lock.
    - Hai thao tác approve/reject đồng thời trên cùng review chỉ có một transition thành công; thao tác còn lại nhận `INVALID_STATUS_TRANSITION`.
    - Hai thao tác tạo review đồng thời bị chặn bởi DB unique constraint.
- **Transaction Event Tests:**
  - `RabbitMQProducerTransactionIntegrationTest`: 2/2 passed; commit gọi `RabbitTemplate` đúng một lần, rollback không gọi lần nào.
- **Real Runtime Smoke Verification:**
  - Chạy `scripts/phase9-review-runtime-smoke.ps1` với backend dev thật trên cổng 18080 và Docker PostgreSQL/Redis/RabbitMQ đang healthy; script tạo dữ liệu UUID tạm và cleanup trong `finally`.
  - Kết quả: health `UP`; Customer/Admin login qua HTTP nhận JWT; eligibility xác minh đúng `orderItemId` của order `DELIVERED`; tạo review trả `PENDING`.
  - RabbitMQ listener thật tạo cả notification Customer và Admin. Backend log ghi đúng một dòng `Published event [routingKey=review.created] to RabbitMQ (attempt 1)` cho request thành công.
  - Admin JWT approve trả `APPROVED`; public summary trả `reviewCount: 1`, `avgRating: 5.00`; public review trả `authorName: Phase 9 Customer` và không có `userId`.
- **Frontend Verification:**
  - `npm run lint`: **0 errors, 0 warnings** (ESLint pass).
  - `npm run build`: **Build thành công** (`tsc -b && vite build` tạo bundle hoàn chỉnh, 86 modules transformed).
  - Chưa thực hiện browser-based visual/responsive smoke trong lần hardening này; lint, type-check và production build là evidence frontend hiện có.

## Deferred items

- Upload hình ảnh đính kèm trong review: không thuộc phạm vi Phase 9.
- Màn hình `/account/reviews` (danh sách các review đã viết của cá nhân khách hàng): không bắt buộc trong roadmap Phase 9, ghi nhận hoãn cho các phase sau nếu cần mở rộng sitemap.

## Phase 10 handoff — Recommendation & Behavior

- Phase 9 đã đóng hoàn chỉnh module Review với các rating aggregate chuẩn xác (`avg_rating`, `review_count` trên bảng `products`).
- Bảng `reviews` và các sự kiện đánh giá đã sẵn sàng làm dữ liệu đầu vào cho behavior tracking (`event_type = 'REVIEW'`) và scoring trong Phase 10.
- Khóa kiến trúc: Phase 10 cần tuân thủ boundary Inventory khi hard-filter stock cho Candidate Generation.

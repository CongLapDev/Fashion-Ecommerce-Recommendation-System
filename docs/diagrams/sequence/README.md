# Sequence Diagrams — Mô tả & Chú thích

> **Mục lục**: Mô tả ngắn cho từng sequence diagram, kèm ghi chú về module dependency.

---

## 01 — Luồng đăng nhập (`01-login-flow.puml`)

Luồng này giải quyết việc chuyển Guest thành Customer đã xác thực bằng email/password hoặc Google OAuth. Backend tự kiểm tra credentials hoặc verify Google ID token server-side rồi mới phát hành access/refresh token của hệ thống. Nếu request có `session_id`, behavior events của Guest được merge đồng bộ trước response để hồ sơ sở thích không mất ngữ cảnh. Thiết kế không merge giftcard, client coupon hay Guest cart vì các dữ liệu đó không nằm trong phạm vi đã chốt.

**Modules tham gia**: Auth, User, User Events
**Kiểu gọi**: SYNC (trong request scope)

---

## 02 — Luồng thêm vào giỏ hàng (`02-add-to-cart-flow.puml`)

Customer dùng luồng này để lưu variant và số lượng dự định mua trước checkout. Cart kiểm tra variant active và lượng hàng khả dụng theo kiểu optimistic, sau đó insert hoặc cộng số lượng cho cart item hiện có. Không có stock reservation ở bước này vì giữ hàng quá sớm sẽ làm giảm tồn kho khả dụng cho người khác. Pessimistic lock chỉ xuất hiện trong Checkout, nơi giao dịch thực sự được cam kết.

**Modules tham gia**: Cart, Catalog, Inventory  
**Kiểu gọi**: SYNC (all trong cùng request scope)  
**Ghi chú**: Không lock inventory ở bước này — lock chỉ diễn ra ở Checkout (pessimistic locking).

---

## 03 — Luồng checkout (`03-checkout-flow.puml`) ⭐

Đây là luồng giao dịch quan trọng nhất, biến Cart thành Order nhất quán về giá, địa chỉ và tồn kho. Customer khởi tạo luồng, còn Order phối hợp Cart, Catalog, Inventory, Promotion và Payment để xác nhận các business rule trước khi cam kết. Thiết kế chia thành ba phase nhằm giữ transaction khóa tồn kho ngắn và chỉ chạy notification sau commit. Trade-off là có nhiều lời gọi đồng bộ trong Order, nhưng điều này được chấp nhận vì checkout cần kết quả chính xác ngay trong một modular monolith.

Ba phase được thể hiện trong diagram:
1. **Validation** (trước transaction): kiểm tra Cart → Product/Price → Inventory → Coupon → Shipping Fee
2. **Transaction** (BEGIN → COMMIT): Pessimistic Lock inventory (`SELECT FOR UPDATE`) → tạo Order + OrderItems + StatusHistory → xóa Cart → cập nhật Coupon usage
3. **Post-Commit**: Xử lý thanh toán (COD hoặc ZaloPay redirect) → publish `order.created` event → async notification

**Modules tham gia**: Order, Cart, Inventory, Catalog, Promotion, Payment, Notification  
**Kiểu gọi**: SYNC (Order↔Cart, Catalog, Inventory, Promotion), SYNC (Payment — cần redirect URL)  
**ASYNC**: publish event → Notification Module  
**Ghi chú**: Transaction scope chỉ bao gồm Phase 2; Phase 3 nằm ngoài transaction để lỗi SMTP/RabbitMQ không rollback Order. Với ZaloPay, bước này chỉ tạo payment URL; kết quả cuối cùng đến qua webhook và được mô tả trong security/payment flow riêng.

---

## 04 — Luồng hủy đơn (`04-cancel-order-flow.puml`)

Customer dùng luồng này để dừng đơn trước khi bước xử lý hàng thực sự bắt đầu. State machine chỉ cho phép hủy ở `PENDING` hoặc `CONFIRMED`; transaction đồng thời cập nhật Order, ghi history và release reserved inventory. Nếu đơn đã thanh toán, hệ thống chỉ ghi trạng thái `REFUNDED`, còn gọi refund API tự động nằm ngoài phạm vi. Event `order.status.changed` được phát sau commit cho email và in-app notification.

**Modules tham gia**: Order, Inventory, Notification  
**Kiểu gọi**: SYNC (Transaction scope), ASYNC (event → Notification)

---

## 05 — Luồng recommendation (`05-recommendation-flow.puml`)

Luồng recommendation cung cấp danh sách khám phá phù hợp cho cả Guest và Customer mà không giả định mọi người đã có preference snapshot. Guest nhận fallback dùng chung, còn Customer được chạy pipeline cá nhân hóa khi cache miss. Thiết kế dùng scoring giải thích được và cache TTL thay vì ML hoặc stream processing để phù hợp dữ liệu, thời gian và phạm vi đồ án. Trade-off là kết quả có thể cũ trong thời gian TTL, nhưng Redis hỏng chỉ làm tăng độ trễ chứ không làm mất nguồn dữ liệu PostgreSQL.

Các nhánh trong diagram:
- **Guest**: Chỉ trả product `ACTIVE` còn hàng từ `rec:trending` với TTL 15 phút; không personalized scoring và không ghi `recommendation_logs`.
- **Customer**: Kiểm tra personalized cache với TTL 30 phút. Khi miss và đã có preference, hệ thống tạo khoảng 100-200 candidate, hard filter product không `ACTIVE` hoặc hết hàng trước scoring, áp dụng công thức chuẩn rồi diversity re-ranking và cache kết quả.
- **Customer Cold Start**: Khi chưa có behavior data hoặc preference snapshot, dùng cùng `rec:trending` như Guest; không onboarding preference và không partial personalization.

Công thức duy nhất là `score = 0.30×categoryMatch + 0.20×brandMatch + 0.20×interaction + 0.15×popularity + 0.15×rating`, sau đó `final_score = score × priceMatchMultiplier × recentContextBoost`. Năm thành phần cộng được chuẩn hóa về `0..1`; `recentContextBoost` là multiplier `1.3` khi category thuộc 5 lượt xem gần nhất trong 1 giờ, ngược lại là `1.0`. Inventory chỉ là hard filter, không nằm trong công thức.

**Modules tham gia**: Recommendation, Catalog, User (PreferenceSnapshot)  
**Kiểu gọi**: SYNC trong core pipeline. Impression/click là request Should Have độc lập sau response, chỉ dành cho Customer, ghi trực tiếp PostgreSQL và không làm input cho snapshot/scoring.
**Redis cache**: `rec:{userId}` TTL 30 phút, `rec:trending` TTL 15 phút

---

## 06 — Luồng kiểm duyệt review (`06-review-moderation-flow.puml`)

Customer dùng luồng này để gửi đánh giá cho sản phẩm đã mua, còn Admin bảo đảm nội dung chỉ công khai sau kiểm duyệt. Review luôn khởi tạo ở `PENDING`; khi approve, status và rating aggregate của Product được cập nhật đồng bộ trong cùng transaction để tránh số liệu lệch nhau. `review.created` được phát bất đồng bộ để tạo thông báo chờ duyệt cho Admin. Kết quả moderation không phát thêm event riêng trong phạm vi hiện tại.

**Modules tham gia**: Review, Catalog (Product rating update), Notification  
**Kiểu gọi**: SYNC (Review → DB), ASYNC (event → Notification)  
**Ghi chú**: Review tạo mới có status = `PENDING` (xem [detailed_design.md](../../detailed_design.md) §4.9).

---

# Đối chiếu đã xử lý

Dưới đây là các điểm từng mâu thuẫn với [03-modular-monolith.md](../../architecture/03-modular-monolith.md) và trạng thái sau khi đồng bộ:

| # | Vấn đề | Chi tiết | Trạng thái |
|---|--------|----------|------------|
| 1 | **Payment ↔ Order** | Order gọi Payment SYNC để tạo payment URL. Sau webhook được verify, Payment gọi `PaymentCallbackHandler` SYNC để Order cập nhật ngay; Order mới publish `payment.completed` ASYNC cho side effect. | ✅ Đã đồng bộ |
| 2 | **Order → Catalog SYNC trong Checkout** | Checkout flow gọi `ProductService.getActiveVariant()` SYNC. Ở modular-monolith, Order → Catalog là **SYNC**. | ✅ OK — thống nhất |
| 3 | **Review → Product** | Khi approve, Review cập nhật `avg_rating` và `review_count` SYNC trong cùng transaction. | ✅ Đã chốt |
| 4 | **Recommendation đọc user_events** | CandidateGenerator đọc qua `UserBehaviorReader` read port; không import repository của module khác. | ✅ Đã chốt |
| 5 | **Login merge scope** | Chỉ merge `user_events` khi có `sessionId`; không có Giftcard/client coupon/Guest cart trong scope. | ✅ Đã sửa |
| 6 | **Inventory trong Cart (optimistic)** | 02-add-to-cart-flow dùng optimistic check (không lock). Checkout dùng pessimistic lock (`SELECT FOR UPDATE`). Hai cơ chế khác nhau trong cùng Inventory Module. | ✅ OK — đúng thiết kế: optimistic ở read-time, pessimistic ở commit-time |

**Tóm tắt**: Sáu điểm trên đã có quyết định và không còn là cảnh báo mở.

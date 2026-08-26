# Sequence Diagrams — Mô tả & Chú thích

> **Mục lục**: Mô tả ngắn cho từng sequence diagram, kèm ghi chú về module dependency.

---

## 01 — Login Flow (`01-login-flow.puml`)

**Mô tả**: Luồng đăng nhập bằng Email/Password hoặc Google OAuth. Sau khi xác thực thành công, hệ thống tạo JWT (Access Token + Refresh Token). Nếu user đã có Guest session (`session_id`), thực hiện merge giftcard/clientcoupon/giỏ hàng **đồng bộ** trước khi trả response.

**Modules tham gia**: Auth, User, Cart, Giftcard, Promotion  
**Kiểu gọi**: SYNC (trong request scope)

---

## 02 — Add to Cart Flow (`02-add-to-cart-flow.puml`)

**Mô tả**: Customer thêm sản phẩm vào giỏ. Cart Module kiểm tra variant tồn tại và còn hàng (optimistic check — không dùng lock), sau đó thêm/sửa cart item.

**Modules tham gia**: Cart, Catalog, Inventory  
**Kiểu gọi**: SYNC (all trong cùng request scope)  
**Ghi chú**: Không lock inventory ở bước này — lock chỉ diễn ra ở Checkout (pessimistic locking).

---

## 03 — Checkout Flow (`03-checkout-flow.puml`) ⭐

**Mô tả**: Flow phức tạp nhất — **3 phase**:
1. **Validation** (trước transaction): kiểm tra Cart → Product/Price → Inventory → Coupon → Shipping Fee
2. **Transaction** (BEGIN → COMMIT): Pessimistic Lock inventory (`SELECT FOR UPDATE`) → tạo Order + OrderItems + StatusHistory → xóa Cart → cập nhật Coupon usage
3. **Post-Commit**: Xử lý thanh toán (COD hoặc ZaloPay redirect) → publish `order.created` event → async notification

**Modules tham gia**: Order, Cart, Inventory, Catalog, Promotion, Payment, Notification  
**Kiểu gọi**: SYNC (Order↔Cart, Catalog, Inventory, Promotion), SYNC (Payment — cần redirect URL)  
**ASYNC**: publish event → Notification Module  
**Ghi chú**: Transaction scope chỉ bao gồm Phase 2. Phase 3 nằm ngoài transaction.

---

## 04 — Cancel Order Flow (`04-cancel-order-flow.puml`)

**Mô tả**: Customer hủy đơn. Kiểm tra State Machine (chỉ cho phép hủy ở `PENDING` hoặc `CONFIRMED`) → hoàn lại reserved inventory → xử lý refund nếu đã thanh toán (out of scope) → publish `order.status.changed` event.

**Modules tham gia**: Order, Inventory, Notification  
**Kiểu gọi**: SYNC (Transaction scope), ASYNC (event → Notification)

---

## 05 — Recommendation Flow (`05-recommendation-flow.puml`)

**Mô tả**: Hai nhánh hoàn toàn khác nhau:
- **Guest**: Trả danh sách trending/best-seller từ cache (TTL 15 phút) — đơn giản, không personalized
- **Customer**: Kiểm tra cache personalized (TTL 30 phút) → nếu MISS: lấy preference snapshot → Candidate Generation (~100-200 candidates) → Weighted Scoring (6 yếu tố) → Diversity Re-ranking → cache kết quả
- **Cold Start**: Customer mới chưa có preference → fallback chain (Onboarding → Popular → Trending → Newest)

**Modules tham gia**: Recommendation, Catalog, User (PreferenceSnapshot)  
**Kiểu gọi**: SYNC (trong pipeline), TRACKING: async impression log  
**Redis cache**: `rec:{userId}` TTL 30 phút, `rec:trending` TTL 15 phút

---

## 06 — Review Moderation Flow (`06-review-moderation-flow.puml`)

**Mô tả**: Customer viết review (status mặc định = `PENDING`) → Admin duyệt (APPROVED hoặc REJECTED). Khi APPROVED → cập nhật rating aggregation trên Product (avg_rating, review_count). Publish `review.created` và `review.moderated` events để thông báo async.

**Modules tham gia**: Review, Catalog (Product rating update), Notification  
**Kiểu gọi**: SYNC (Review → DB), ASYNC (event → Notification)  
**Ghi chú**: Review tạo mới có status = `PENDING` (Không phải APPROVED — đã fix bug ở [detailed_design.md](../detailed_design.md) §4.9)

---

# ⚠️ Cần xác nhận

Dưới đây là các điểm cần kiểm tra / xác nhận vì có thể mâu thuẫn giữa Sequence Diagrams và Module Dependency đã chốt ở [03-modular-monolith.md](../architecture/03-modular-monolith.md):

| # | Vấn đề | Chi tiết | Trạng thái |
|---|--------|----------|------------|
| 1 | **Order → Payment SYNC trong Checkout** | 03-checkout-flow zeigt `ZaloPayService.createZaloPayOrder()` là SYNC call (cần `paymentUrl` trả về cho user redirect). Tuy nhiên ở [03-modular-monolith.md](../architecture/03-modular-monolith.md), Payment ↔ Order là **ASYNC** (qua RabbitMQ `PaymentCallbackHandler`). **Thực tế**: Checkout tạo payment link là SYNC (Order gọi Payment), còn callback khi ZaloPay trả về là ASYNC (Payment gọi PaymentCallbackHandler interface). Hai hướng khác nhau — không vi phạm DIP. | ✅ OK — hai chiều khác nhau, không circular |
| 2 | **Order → Catalog SYNC trong Checkout** | Checkout flow gọi `ProductService.getActiveVariant()` SYNC. Ở modular-monolith, Order → Catalog là **SYNC**. | ✅ OK — thống nhất |
| 3 | **Review → Product (Catalog) — SYNC hay ASYNC?** | 06-review-moderation-flow gọi `UPDATE products SET avg_rating, review_count` trực tiếp khi approve review. Nhưng ở modular-monolith, Review có thể chỉ nên **ASYNC** qua event để cập nhật Product (giảm coupling). | ⚠️ **Cần quyết định**: SYNC (như hiện tại, nhanh, avg_rating luôn mới nhất) hay ASYNC (qua event, eventual consistency)? |
| 4 | **Recommendation đọc user_events** | 05-recommendation-flow hiển thị `CandidateGenerator` đọc từ `user_events` (PostgreSQL). Ở modular-monolith, Recommendation → Analytics là **ASYNC** (RabbitMQ). Tuy nhiên, Recommendation Module có thể đọc `user_events` table trực tiếp vì đó là **read-only shared data** (analytics events được Analytics Module ghi, Recommendation Module đọc). | ⚠️ **Cần xác nhận**: Recommendation đọc trực tiếp `user_events` table có vi phạm module boundary không? Nếu có thể xem xét snapshot hoặc read model riêng. |
| 5 | **Login merge: Promotion + Giftcard** | 01-login-flow merge `clientCoupons` và `giftCards` khi Guest→Customer. Shopping Cart merge được xác nhận SYNC ở overview. Cần xác nhận: Giftcard merge cũng **bắt buộc SYNC** (trong cùng request)? hay có thể ASYNC? | ⚠️ **Cần xác nhận** scope SYNC của giftcard merge — hiện assumed SYNC nhưng chưa được xác nhận chính thức. |
| 6 | **Inventory trong Cart (optimistic)** | 02-add-to-cart-flow dùng optimistic check (không lock). Checkout dùng pessimistic lock (`SELECT FOR UPDATE`). Hai cơ chế khác nhau trong cùng Inventory Module. | ✅ OK — đúng thiết kế: optimistic ở read-time, pessimistic ở commit-time |

**Tóm tắt**: #3 và #4 cần được xác nhận trước khi bắt đầu code. #5 cần confirm scope. #1, #2, #6 đã OK.

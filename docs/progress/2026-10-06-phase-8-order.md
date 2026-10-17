# Phase 8 — Order & Checkout

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](../../docs/current-system.md) và [bảng coverage](../../docs/00-documentation-audit.md) trước khi sử dụng.


## Scope implemented

- Order aggregate with immutable product, variant, price, and shipping-address snapshots; append-only status history; centralized Customer/Admin state transitions.
- Atomic checkout using the locked server cart, Catalog-owned prices, deterministic inventory reservation order, coupon consumption, shipping calculation, and `FS-YYYYMMDD-NNNNN` daily counters in Vietnam time.
- COD and ZaloPay Orders both start at `PENDING`; COD waits for explicit Admin confirmation, while ZaloPay uses two-phase orchestration with a committed Order before provider creation, one payment transaction per Order, and compensation that restores stock, coupon usage, and cart contents after provider initialization failure.
- Signed ZaloPay callback and signed return verification with backend-owned reconciliation. Checkout passes the current frontend origin through the payment command into signed ZaloPay `embed_data`, preserving same-origin browser session state, with the configured redirect URL retained as fallback. A provider return with `status=-49` keeps the payment and Order pending without triggering reconciliation, and the saved provider URL remains available from Order detail during the 15-minute hold. Duplicate callbacks are idempotent; invalid MAC/checksum cannot mutate data; late success after cancellation never resurrects an Order.
- Customer cancellation, Admin cancellation, terminal ZaloPay failure, and 15-minute unpaid-order expiration release inventory and reverse coupon usage in the same transaction that cancels the Order.
- Configurable per-minute expiration job targets only `ZALOPAY + PENDING` Orders older than the configured age; COD Orders are not expired by this job.
- Customer checkout, order history, detail/timeline, and cancellation UI; Admin order list/detail/status management; verified ZaloPay return UI linking directly to the matching Order and allowing a pending payment to be resumed before expiration.
- Transaction-bound `order.created`, `order.status.changed`, and `payment.completed` messaging so rolled-back work does not emit notifications. Pending ZaloPay Orders do not send email; after a successful payment callback, `payment.completed` carries the immutable Order/item snapshot used for a responsive paid receipt with product images, totals, and an Order-detail link.

## Verification evidence

- Backend `clean verify`: 192 tests, 0 failures, 0 errors, 2 skipped opt-in ZaloPay Sandbox smoke tests.
- Focused regression: `SensitiveRequestToStringTest` passes after replacing inferred intersection typing with `List<Record>`.
- PostgreSQL Testcontainers coverage proves concurrent order-number allocation, checkout/callback/cancel behavior, expiration, payment reconciliation, inventory release, and coupon reversal for Customer/Admin/timeout/payment-failure cancellation paths.
- Frontend ESLint passes; TypeScript and Vite production build pass with 83 transformed modules. A runtime Vite smoke using a `trycloudflare.com` Host header returns HTTP 200.
- Flyway history remains immutable for V1-V13. Phase 8 uses the additive V14 order counter/history-index migration only.
- Prior runtime verification covers COD and ZaloPay Sandbox checkout, signed callback/return handling, Order detail routing, cancellation, and Admin order management.

## Known limitation — ZaloPay refund

`REFUNDED` is an internal state indicating that a paid but cancelled ZaloPay Order requires operational refund handling. Phase 8 does not call a ZaloPay Refund API. The backend logs the application transaction ID, order number, and amount so the payment can be reconciled and refunded manually; provider-side automated refund remains future work.

## Phase 9 handoff — Review Module

- Phase 9 may depend on Order for purchase eligibility but must not query Order-owned repositories or `order_items` directly.
- Define an Order-owned read contract that answers whether a Customer purchased a product in an eligible completed/delivered Order before implementing Review creation.
- Review owns creation, `PENDING -> APPROVED/REJECTED` moderation, public visibility, and rating aggregate updates; repeated moderation and invalid transitions must be idempotent/safe.
- Reuse the existing User, Catalog, Notification, authentication, error-response, and after-commit messaging conventions. No new external provider account is required.

## Delivery status

Phase 8 is gate-complete and ready to hand off to Phase 9. The only recorded payment limitation is the explicitly manual ZaloPay refund process above.

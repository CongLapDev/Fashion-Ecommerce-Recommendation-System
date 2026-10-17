# Phase 8 - Order & Checkout

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](docs/current-system.md) và [bảng coverage](docs/00-documentation-audit.md) trước khi sử dụng.


## Goal

Deliver an atomic Order checkout flow for COD and ZaloPay, immutable order snapshots, safe inventory/coupon/cart coordination, idempotent payment completion, cancellation, customer order UI, and executable PostgreSQL concurrency evidence.

## Implementation Status (2026-10-06)

Tasks 1-10 and all Done When criteria are complete. Automated verification is green (`192` backend tests with `0` failures/errors and `2` opt-in ZaloPay Sandbox skips, plus frontend lint/build). Runtime evidence covers COD and ZaloPay checkout, signed callback and return verification, reconciliation, cancellation, expiration, stock release, coupon usage reversal, Cloudflare-hosted Vite access, and Customer/Admin order screens.

## Locked Design Decisions

- Keep `V1`-`V13` immutable. Add only `V14__order_checkout_support.sql` for an atomic daily order-number counter and the customer history index required by `FS-YYYYMMDD-NNNNN` and `ORDER BY ordered_at DESC`.
- Use `READ_COMMITTED` plus explicit row locks: lock the customer's cart once, let `InventoryFacade.reserveAll/releaseAll` normalize and lock variants in UUID order, lock coupons through `consume`, and lock an Order for cancel/payment callbacks.
- Treat catalog prices as authoritative at checkout; no price or amount from the client is trusted. Snapshot the current product, variant, image, and price returned by the Catalog boundary.
- Commit the Order before `PaymentFacade.create(...)` so Phase 7's durable-attempt-before-provider guarantee remains valid. If provider initialization fails, run a compensating transaction that cancels the new order, releases stock, reverses coupon usage, and restores cart items.
- Serialize cancel and payment completion on the Order row. Callback first means `PAID + CONFIRMED`, after which cancel records `REFUNDED`; cancel first keeps the Order `CANCELLED`, and a late successful callback records `REFUNDED` without resurrecting it.
- Publish `order.created`, `order.status.changed`, and `payment.completed` only after the owning database transaction commits. RabbitMQ consumers remain side effects and never drive the Order state.
- Phase 8 implements Customer checkout/history/detail/cancel APIs, Admin order management, the full domain state machine, and automatic expiration of unpaid ZaloPay orders. Provider-side automatic refund remains outside this phase.

## Tasks

- [x] 1. Lock contracts and persistence support: define request/response DTOs, error codes, enums, Order aggregate boundaries, order-facing User/Cart/Catalog/Promotion ports, shipping properties, and additive Flyway V14 counter/index. -> Verify: context starts from V1-V14 on PostgreSQL; no diff exists under V1-V13; API and error contract tests fail first.
- [x] 2. Implement entities and repositories: map `Order`, immutable `OrderItem`, append-only `OrderStatusHistory`, ownership/history queries, `FOR UPDATE` Order/cart lookups, and atomic daily counter allocation in Vietnam time. -> Verify: entity/repository tests prove snapshots, `FS-YYYYMMDD-NNNNN`, five-digit overflow handling, ownership filtering, and concurrent uniqueness.
- [x] 3. Implement and test the state machine: centralize allowed transitions, create initial `PENDING` history, make payment completion idempotent, and allow Customer cancellation only from `PENDING|CONFIRMED`. -> Verify: every allowed/forbidden edge is parameterized; invalid edges return `INVALID_STATUS_TRANSITION`; duplicate callbacks do not duplicate history/events.
- [x] 4. Implement the transactional checkout core: lock and reload the server cart, reject empty/unavailable items, resolve the owned address, re-read Catalog snapshots/prices, reserve the normalized stock batch, consume/revalidate coupon, calculate shipping and totals, persist Order/items/history, clear the cart, and register `order.created` after commit. -> Verify: any validation/stock/coupon/persistence failure rolls back Order, reservations, coupon count, and cart clearing together.
- [x] 5. Integrate COD and ZaloPay orchestration: keep new COD Orders `PENDING` for explicit Admin confirmation; for ZaloPay build `PaymentLine` from snapshots, call `PaymentFacade` only after Order commit, pass the current frontend origin as the provider return URL with configured fallback, return the sandbox redirect URL, reuse the one-payment-per-order attempt, and compensate provider initialization failure. -> Verify: COD has only initial `PENDING` history; retries reuse the same payment attempt; amount is server-derived; return URL reaches signed `embed_data`; compensation restores cart/coupon/stock exactly once.
- [x] 6. Implement `PaymentCallbackHandler` and cancellation side effects: lock Order, verify payment amount/order, apply `PAID + CONFIRMED`, append history, publish `payment.completed`; cancellation releases the exact item batch, writes reason/history, and records manual `REFUNDED` when appropriate. -> Verify: callback/cancel race tests cover both lock winners with no negative/double-released reservation and no cancelled-order resurrection.
- [x] 7. Expose secured Order APIs: `POST /v1/orders/checkout`, paged `GET /v1/orders`, owned `GET /v1/orders/{id}`, and `POST /v1/orders/{id}/cancel`; validate enums, notes/reason lengths, page bounds, ownership, and HTTP status codes. -> Verify: MockMvc tests cover 201 COD/ZaloPay shapes, 401, cross-user 404, validation errors, filtering/paging, detail snapshots, and cancellation conflicts.
- [x] 8. Complete async notification integration: publish `OrderCreatedMessage`, `OrderStatusChangedMessage`, and `PaymentCompletedMessage` through existing routing keys; include business order number and immutable item summaries; suppress email for unpaid ZaloPay Orders and render the responsive receipt only after successful payment. -> Verify: events are absent on rollback, emitted once after commit, pending ZaloPay creates no email, and the paid email includes item snapshots, images, totals, and the Order-detail link.
- [x] 9. Build the Customer frontend: add typed Order API/models; protected `/checkout`, `/account/orders`, `/account/orders/:id`; connect Cart checkout actions; support address, shipping, coupon preview, COD completion, ZaloPay redirect, resumable payment during the 15-minute hold, history/detail/status timeline, and conditional cancellation. Map every Phase 8/backend dependency error code in `src/utils/errors.js` and never render backend messages. -> Verify: lint/build pass; manual responsive smoke covers loading, empty, validation, retry, redirect, history, detail, and cancel states.
- [x] 10. Run final verification and documentation gates: unit tests, controller tests, PostgreSQL Testcontainers transaction/concurrency tests, full `mvnw.cmd clean verify`, frontend lint/build, clean-DB Flyway V1-V14, authenticated COD/ZaloPay runtime smoke, signed/duplicate callback smoke, cancel-and-stock restoration, health check, secret scan, and documentation update. -> Verify: all automated gates pass; runtime mutations are restored or documented; remaining external/manual ZaloPay limits are explicit before commit/push.

## Required Test Matrix

- Checkout: COD success; ZaloPay URL success; empty cart; foreign/missing address; inactive/missing variant; current-price snapshot; insufficient stock; invalid/expired/exhausted/category-ineligible coupon; shipping rules and money rounding.
- Atomicity/concurrency: same-cart double submit; two carts competing for last stock; max-use-one coupon race; multi-variant rollback; daily order-number concurrency; provider-create compensation.
- Payment/cancel: valid callback; invalid MAC remains Payment-owned coverage; amount mismatch; duplicate callback; cancel PENDING/CONFIRMED; reject later states; cancel twice; paid cancel; callback-vs-cancel in both orders.
- Read/security: customer paging/filtering; immutable detail snapshot; cross-user list/detail/cancel isolation; anonymous 401; frontend error-code coverage.

## Error Contract To Map In Frontend

`VALIDATION_ERROR`, `ADDRESS_NOT_FOUND`, `CART_EMPTY`, `CART_CHANGED`, `CATALOG_VARIANT_NOT_FOUND`, `CART_VARIANT_UNAVAILABLE`, `INVENTORY_NOT_FOUND`, `INSUFFICIENT_STOCK`, `INVENTORY_LOCK_TIMEOUT`, `RESERVATION_CONFLICT`, all existing `COUPON_*` codes, `ORDER_NOT_FOUND`, `ORDER_NUMBER_EXHAUSTED`, `INVALID_STATUS_TRANSITION`, `PAYMENT_INVALID_REQUEST`, `PAYMENT_ORDER_NOT_FOUND`, `PAYMENT_ATTEMPT_NOT_FOUND`, `PAYMENT_AMOUNT_MISMATCH`, and `PAYMENT_PROVIDER_UNAVAILABLE`.

## Done When

- [x] COD and ZaloPay checkout work end to end using server-owned totals and immutable snapshots.
- [x] A valid ZaloPay result converges idempotently to `Order.status=CONFIRMED` and `payment_status=PAID`.
- [x] Cancellation is serialized, audited, releases reservations and coupon usage exactly once, and records `REFUNDED` for paid ZaloPay orders without calling a refund API.
- [x] Backend tests, PostgreSQL concurrency tests, frontend lint/build, migration/runtime/API checks, and error mapping all pass with no historical migration edits.

## Out Of Scope

- Automated ZaloPay refund, multiple payment attempts per Order, transactional outbox, returns workflow, and automatic `DELIVERED -> COMPLETED`.

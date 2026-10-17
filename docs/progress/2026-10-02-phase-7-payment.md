# Phase 7 — ZaloPay Payment

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](../../docs/current-system.md) và [bảng coverage](../../docs/00-documentation-audit.md) trước khi sử dụng.


## Scope implemented

- Internal `PaymentFacade` contract for Phase 8 Order; no standalone Customer create-payment endpoint is exposed.
- ZaloPay sandbox create-order and query adapters using form-encoded requests and HMAC-SHA256.
- Public callback at `POST /api/v1/payments/zalopay/callback`, with Key2 MAC verification before parsing or mutating data.
- `payment_transactions` persistence with positive-amount/method constraints, one transaction per Order, unique provider transaction ID, and a pending reconciliation index.
- Pessimistic row locking and idempotent completion shared by callbacks and query reconciliation.
- Payment creation locks the parent Order and flushes the local `PENDING` attempt before the outbound ZaloPay request. Concurrent calls reuse that attempt and cannot create orphaned provider orders.
- A provider/network failure preserves the same `PENDING` attempt and `app_trans_id` for a safe retry or reconciliation. `SUCCESS` and `FAILED` are terminal for `create()`; Phase 7 never opens a second attempt for the same Order.
- `PaymentCallbackHandler` shared contract; Phase 8 supplies the Order implementation.
- Scheduled reconciliation for old `PENDING` transactions, disabled by default until sandbox configuration is complete.

## Security and configuration

Real credentials must stay in the gitignored root `.env`; `.env.example` contains placeholders only. Required variables:

```properties
ZALOPAY_ENABLED=true
ZALOPAY_APP_ID=<sandbox_app_id>
ZALOPAY_KEY1=<sandbox_key1>
ZALOPAY_KEY2=<sandbox_key2>
ZALOPAY_CALLBACK_URL=https://<public-api-host>/api/v1/payments/zalopay/callback
ZALOPAY_REDIRECT_URL=https://<frontend-host>/payment/result
ZALOPAY_CONNECT_TIMEOUT=PT3S
ZALOPAY_READ_TIMEOUT=PT10S
```

Enable `ZALOPAY_RECONCILIATION_ENABLED=true` only after the credentials and endpoints have been verified. Neither request DTOs nor configuration `toString()` output raw callback data or keys.

## Verification evidence

- Backend `clean verify`: 142 tests, 0 failures/errors, 2 skipped opt-in sandbox tests.
- Focused PostgreSQL and unit tests prove one-attempt-per-Order concurrency, a committed local attempt before the provider call, and recovery after provider failure.
- Unit and Spring security tests cover MAC generation/verification, exact provider item field names, create/query mapping, validation, masking, idempotency, and the anonymous callback rule.
- PostgreSQL Testcontainers coverage applies all Flyway migrations and proves two simultaneous signed callbacks invoke the completion handler exactly once.
- Local runtime smoke: `/api/actuator/health` returned `UP`; an unsigned callback returned provider acknowledgement code `-1`; the local PostgreSQL Flyway history records V13 as successful.
- Public quick-tunnel smoke: the HTTPS health endpoint returned `UP` and an invalid signed callback reached the backend and returned provider acknowledgement code `-1`.
- Opt-in `ZaloPaySandboxSmokeTest` created a real sandbox order and returned a `qcgateway.zalopay.vn` payment URL. Add `-Dzalopay.sandbox.tests=true` plus `-Dzalopay.sandbox.smoke=true` for creation; the separate query method uses the class flag plus `-Dzalopay.sandbox.query-app-trans-id=<id>`. Both are skipped during the normal test suite.
- Frontend ESLint, TypeScript, and production Vite build pass unchanged.
- Manual sandbox payment completed successfully. The callback changed the local transaction to `SUCCESS`, stored a provider transaction ID, preserved the expected 10,000 VND amount, and the unique provider-ID check returned exactly one row. A live ZaloPay Query API call independently returned `SUCCESS` with the same amount.
- Delivery: commit `37c22a5` was pushed on `feature/phase-7-payment`; pull request #10 targets `dev`.

## Phase boundary

The database keeps `payment_transactions.order_id` mandatory and unique. Phase 8 must persist a real pending Order before calling `PaymentFacade.create()`, implement `PaymentCallbackHandler`, and add the frontend redirect/result flow. Retrying a terminal payment requires a new Order unless a future phase explicitly designs multi-attempt settlement rules. Test fixtures in Phase 7 create the minimum SQL Order parent only to validate persistence and concurrency.

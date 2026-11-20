# Internal verification references — excluded from academic report

Read-only evidence inspected on 2026-11-08:

- `order/domain/OrderStateMachine.java`: allowed admin/customer transitions; confirmation rule.
- `order/service/OrderService.java`: paymentCompleted/paymentFailed, COD delivered, manual refund marker, amount check.
- `order/service/OrderReturnService.java`: eligibility seven days, full-order request, approve/reject concurrency.
- `payment/service/PaymentCreationService.java`: ensureAttempt transaction, requestProvider separate local transaction holds order lock while gateway request.
- `payment/service/PaymentService.java`: callback signature validation, amount check, duplicate succeed no-op, reconcile branches.
- `docs/diagrams/sequence/08-checkout-compensation-flow.puml`: compensation and pending-status limitation; cross-checked selected service details.
- `docs/diagrams/sequence/01-login-flow.puml` and `17-refresh-token-rotation.puml`: authentication and access validation.
- `docs/progress/2026-11-08-recommendation-freshness.md`: current default enabled, 60s/10s cooldown, 60s RAM sweep, 5m shared context, no frontend push.

No database, app runtime, payment provider or sandbox tested by this workstream. No credentials read.

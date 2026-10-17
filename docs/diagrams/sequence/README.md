# Sequence diagrams hiện hành

Đồng bộ source 62a0c5a ngày 17/10/2026. Các diagram là mô hình tóm tắt, không phải stack trace hoặc bằng chứng runtime. [API thực tế](../../api/01-current-api.md) · [giới hạn](../../current-system.md).

| Sơ đồ | Phạm vi và điểm cần giữ đúng |
|---|---|
| [01 login](01-login-flow.puml) | Password/Google ID token; auth transaction hoàn tất trước merge best effort; guest event và cart merge riêng |
| [02 cart](02-add-to-cart-flow.puml) | Guest local/Customer server, kiểm stock nhưng không reserve; tracking chỉ sau thành công |
| [03 checkout](03-checkout-flow.puml) | Validation/reservation/snapshot trong core transaction; commit trước provider; Payment ensureAttempt và requestProvider có transaction riêng; lỗi có compensation |
| [04 cancel](04-cancel-order-flow.puml) | Lock Order, ownership/state guard, release reserved/revert coupon, manual refund state; event sau commit |
| [05 recommendation](05-recommendation-flow.puml) | Coordinator/snapshot/cache, async miss/first-init, opt-in freshness, bulk filter, PDP context + interleave, Home greedy |
| [06 review](06-review-moderation-flow.puml) | Eligibility bắt buộc, lock Product trước Review, aggregate cùng transaction; review.created lúc tạo PENDING |
| [07 verification](07-email-verification-flow.puml) | One-time hashed token, POST chủ động, resend đúng endpoint, cleanup 7 ngày |
| [08 checkout compensation](08-checkout-compensation-flow.puml) | Provider create lỗi/timeout sau core commit; REQUIRES_NEW hủy Order/nhả hold/hoàn coupon usage/restore cart; phân biệt cleanup FAILED bất đồng bộ và payment_status còn PENDING |

Nguồn chi tiết cho 08: [OrderCompensationService](../../../backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderCompensationService.java), [PaymentCreationService](../../../backend/src/main/java/com/conglapdev/fashionecommerce/payment/service/PaymentCreationService.java), [PaymentReconciler](../../../backend/src/main/java/com/conglapdev/fashionecommerce/payment/service/PaymentReconciler.java). Compensation hiện không đặt orders.payment_status=FAILED; coupon chỉ hoàn lượt, không reactivate is_active. Sơ đồ ghi đúng khoảng hở, không bổ sung code ngầm.

Không vẽ impression/click writer chưa có. Publish after-commit không đồng nghĩa transactional outbox hoặc exactly-once. HTTP provider vẫn có thể giữ lock trong Payment requestProvider; không tuyên bố mọi network call đều ngoài mọi transaction.

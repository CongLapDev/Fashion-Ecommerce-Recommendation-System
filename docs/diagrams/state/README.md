# State machines theo code hiện tại

Đối chiếu OrderStateMachine, PaymentTransaction, Review ngày 17/10/2026. CHECK enum giới hạn giá trị, không bảo đảm transition.

- [Order](01-order-state.puml): DELIVERED → COMPLETED thủ công đã có; tự complete chưa có. Bổ sung 21/10/2026: DELIVERED/COMPLETED → RETURNED chỉ qua OrderReturn.approve, không qua generic PATCH; hoàn kho/coupon một lần, payment giữ PAID. Customer cancel chỉ PENDING/CONFIRMED. COD delivery consume reserved và paid.
- [Payment](02-payment-state.puml): transaction PENDING/SUCCESS/FAILED khác Order payment_status. Callback/query idempotent; -49 không đánh FAILED. Reconciliation code mặc định tắt. payment.completed chỉ khi thành công.
- [Review](03-review-state.puml): PENDING → APPROVED/REJECTED, cùng terminal target no-op, không đổi chéo hai terminal. Purchase eligibility bắt buộc; Product→Review lock; aggregate trong cùng transaction.
- [Inventory reservation](04-inventory-reservation-state.puml): lifecycle logic của n đơn vị (không enum/row reservation). Reserve tăng R; release giảm R; consume giảm Q và R tại DELIVERED, không phải tại payment SUCCESS. Pessimistic row lock là cơ chế chính; @Version và Admin expectedVersion bảo vệ stale update.

Nguồn: [Inventory entity](../../../backend/src/main/java/com/conglapdev/fashionecommerce/inventory/entity/Inventory.java), [InventoryService](../../../backend/src/main/java/com/conglapdev/fashionecommerce/inventory/service/InventoryService.java), [OrderService](../../../backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderService.java). Payment transaction và orders.payment_status là hai cột độc lập; cleanup cancelled attempt vẫn chạy trước cờ bật/tắt provider query trong PaymentReconciler.

Return backend core đã có ở 11B-1, chưa có UI; provider refund tự động và scheduled completion chưa có. Xem [phạm vi](../../requirements/01-project-overview.md), [đặc tả return](../../requirements/02-simple-order-return.md).

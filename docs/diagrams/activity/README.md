# Activity diagrams hiện hành

- [Order fulfillment](01-order-fulfillment.puml): validation trong core transaction, commit Order trước provider, compensation nếu create thất bại, cancel/expiration/stock lifecycle; manual COMPLETED có, RETURNED chưa có.
- [Payment result](02-payment-webhook-reconciliation.puml): signed callback hoặc query POST có request MAC. Không tự nhận query response có MAC riêng; code parse status/amount từ provider. Failure không publish payment.completed. Query pending và browser return -49 giữ PENDING.

Đây là mô hình source ngày 17/10/2026, không phải kết quả sandbox mới. Shared PaymentCallbackHandler cập nhật Order đồng bộ; publish RabbitMQ sau commit, chưa có outbox.

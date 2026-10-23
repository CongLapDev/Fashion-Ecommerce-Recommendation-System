# Hoạt động — hiện hành23/10/2026

[Danh mục toàn bộ](../README.md) · [Báo cáo đối chiếu](../../progress/2026-10-22-system-diagram-audit.md)

| Nguồn | Ảnh SVG | Phạm vi |
|---|---|---|
| [01-order-fulfillment](01-order-fulfillment.puml) | [SVG](../rendered/activity/01-order-fulfillment.svg) | 01-order-fulfillment |
| [02-payment-webhook-reconciliation](02-payment-webhook-reconciliation.puml) | [SVG](../rendered/activity/02-payment-webhook-reconciliation.svg) | Payment result — late success và idempotency theo code |
| [03-simple-order-return](03-simple-order-return.puml) | [SVG](../rendered/activity/03-simple-order-return.svg) | Hoàn hàng đơn giản — Customer / kiểm tra ngoài hệ thống / Admin |
| [04-recommendation-exposure](04-recommendation-exposure.puml) | [SVG](../rendered/activity/04-recommendation-exposure.svg) | Vòng đời exposure trên UI — không log skeleton/Guest/Admin |
| [05-admin-product-publishing](05-admin-product-publishing.puml) | Chỉ source | Tạo nháp, ảnh/SKU, checklist UI; ACTIVE cũ vẫn lưu được |

Mô hình tóm tắt theo source, không phải runtime test mới. Không suy APPROVED thành đã chuyển tiền hoàn, hoặc sweeper60s thành SLA tính toán. Xem giới hạn và nguồn code trong báo cáo.

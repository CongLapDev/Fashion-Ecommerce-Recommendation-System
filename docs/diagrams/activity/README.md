# Hoạt động và quy trình — cập nhật24/10/2026

[Toàn bộ82 hình](../README.md) · [Bản đồ phản biện](../defense/README.md)

Nguồn PlantUML và SVG đồng bộ trong lượt docs. Xem index tổng để phân biệt hiện trạng, minh họa và đề xuất. Không phải runtime test mới.

| Nguồn | Hình | Nội dung |
|---|---|---|
| [01-order-fulfillment](01-order-fulfillment.puml) | [SVG](../rendered/activity/01-order-fulfillment.svg) | 01-order-fulfillment |
| [02-payment-webhook-reconciliation](02-payment-webhook-reconciliation.puml) | [SVG](../rendered/activity/02-payment-webhook-reconciliation.svg) | Payment result — late success và idempotency theo code |
| [03-simple-order-return](03-simple-order-return.puml) | [SVG](../rendered/activity/03-simple-order-return.svg) | Hoàn hàng đơn giản — Customer / kiểm tra ngoài hệ thống / Admin |
| [04-recommendation-exposure](04-recommendation-exposure.puml) | [SVG](../rendered/activity/04-recommendation-exposure.svg) | Vòng đời exposure trên UI — không log skeleton/Guest/Admin |
| [05-admin-product-publishing](05-admin-product-publishing.puml) | [SVG](../rendered/activity/05-admin-product-publishing.svg) | Admin Catalog — hoạt động tạo nháp và mở bán (guard UI) |
| [06-customer-purchase-journey](06-customer-purchase-journey.puml) | [SVG](../rendered/activity/06-customer-purchase-journey.svg) | Customer journey — đường chính và nơi có thể phục hồi |
| [07-admin-order-workbench](07-admin-order-workbench.puml) | [SVG](../rendered/activity/07-admin-order-workbench.svg) | Admin workbench — queue, drawer, confirmation và409 |
| [08-account-recovery](08-account-recovery.puml) | [SVG](../rendered/activity/08-account-recovery.svg) | Account recovery — reset và ban là hai nghiệp vụ khác |
| [09-backup-restore-drill](09-backup-restore-drill.puml) | [SVG](../rendered/activity/09-backup-restore-drill.svg) | Restore drill đề xuất — chưa là kết quả đã thực hiện |

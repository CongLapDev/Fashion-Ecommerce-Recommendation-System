# Trạng thái — hiện hành23/10/2026

[Danh mục toàn bộ](../README.md) · [Báo cáo đối chiếu](../../progress/2026-10-22-system-diagram-audit.md)

| Nguồn | Ảnh SVG | Phạm vi |
|---|---|---|
| [01-order-state](01-order-state.puml) | [SVG](../rendered/state/01-order-state.svg) | 01-order-state |
| [02-payment-state](02-payment-state.puml) | [SVG](../rendered/state/02-payment-state.svg) | 02-payment-state |
| [03-review-state](03-review-state.puml) | [SVG](../rendered/state/03-review-state.svg) | 03-review-state |
| [04-inventory-reservation-state](04-inventory-reservation-state.puml) | [SVG](../rendered/state/04-inventory-reservation-state.svg) | Inventory reservation — vòng đời logic của n đơn vị thuộc một checkout |
| [05-order-return-state](05-order-return-state.puml) | [SVG](../rendered/state/05-order-return-state.svg) | OrderReturn — một hồ sơ toàn bộ đơn |
| [06-user-account-state](06-user-account-state.puml) | [SVG](../rendered/state/06-user-account-state.svg) | User account — ban/restore và securityVersion |
| [07-product-publication-state](07-product-publication-state.puml) | Chỉ source | Product DRAFT/ACTIVE/INACTIVE/DISCONTINUED; chính sách UI, không phải transition matrix backend |

Mô hình tóm tắt theo source, không phải runtime test mới. Không suy APPROVED thành đã chuyển tiền hoàn, hoặc sweeper60s thành SLA tính toán. Xem giới hạn và nguồn code trong báo cáo.

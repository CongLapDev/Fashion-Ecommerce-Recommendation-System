# Trạng thái — cập nhật24/10/2026

[Toàn bộ85 hình](../README.md) · [Bản đồ phản biện](../defense/README.md)

Nguồn PlantUML và SVG đồng bộ trong lượt docs. Xem index tổng để phân biệt hiện trạng, minh họa và đề xuất. Không phải runtime test mới.

| Nguồn | Hình | Nội dung |
|---|---|---|
| [01-order-state](01-order-state.puml) | [SVG](../rendered/state/01-order-state.svg) | 01-order-state |
| [02-payment-state](02-payment-state.puml) | [SVG](../rendered/state/02-payment-state.svg) | 02-payment-state |
| [03-review-state](03-review-state.puml) | [SVG](../rendered/state/03-review-state.svg) | 03-review-state |
| [04-inventory-reservation-state](04-inventory-reservation-state.puml) | [SVG](../rendered/state/04-inventory-reservation-state.svg) | Inventory reservation — vòng đời logic của n đơn vị thuộc một checkout |
| [05-order-return-state](05-order-return-state.puml) | [SVG](../rendered/state/05-order-return-state.svg) | OrderReturn — một hồ sơ toàn bộ đơn |
| [06-user-account-state](06-user-account-state.puml) | [SVG](../rendered/state/06-user-account-state.svg) | User account — ban/restore và securityVersion |
| [07-product-publication-state](07-product-publication-state.puml) | [SVG](../rendered/state/07-product-publication-state.svg) | Product — trạng thái Catalog và chính sách UI xuất bản |
| [08-frontend-auth-session](08-frontend-auth-session.puml) | [SVG](../rendered/state/08-frontend-auth-session.svg) | State frontend auth — mô hình hành vi, không enum DB |
| [09-recommendation-freshness](09-recommendation-freshness.puml) | [SVG](../rendered/state/09-recommendation-freshness.svg) | DirtyState freshness — mô hình RAM, enabled=false mặc định |

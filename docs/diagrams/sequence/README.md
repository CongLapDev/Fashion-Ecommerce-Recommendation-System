# Sequence — hiện hành23/10/2026

[Danh mục toàn bộ](../README.md) · [Báo cáo đối chiếu](../../progress/2026-10-22-system-diagram-audit.md)

| Nguồn | Ảnh SVG | Phạm vi |
|---|---|---|
| [01-login-flow](01-login-flow.puml) | [SVG](../rendered/sequence/01-login-flow.svg) | 01-login-flow |
| [02-add-to-cart-flow](02-add-to-cart-flow.puml) | [SVG](../rendered/sequence/02-add-to-cart-flow.svg) | 02-add-to-cart-flow |
| [03-checkout-flow](03-checkout-flow.puml) | [SVG](../rendered/sequence/03-checkout-flow.svg) | 03-checkout-flow |
| [04-cancel-order-flow](04-cancel-order-flow.puml) | [SVG](../rendered/sequence/04-cancel-order-flow.svg) | 04-cancel-order-flow |
| [05-recommendation-flow](05-recommendation-flow.puml) | [SVG](../rendered/sequence/05-recommendation-flow.svg) | 05-recommendation-flow |
| [06-review-moderation-flow](06-review-moderation-flow.puml) | [SVG](../rendered/sequence/06-review-moderation-flow.svg) | 06-review-moderation-flow |
| [07-email-verification-flow](07-email-verification-flow.puml) | [SVG](../rendered/sequence/07-email-verification-flow.svg) | 07-email-verification-flow |
| [08-checkout-compensation-flow](08-checkout-compensation-flow.puml) | [SVG](../rendered/sequence/08-checkout-compensation-flow.svg) | Checkout — compensation sau lỗi/timeout khởi tạo provider (theo code) |
| [09-order-return-flow](09-order-return-flow.puml) | [SVG](../rendered/sequence/09-order-return-flow.svg) | Customer request -> Admin decision -> hoàn kho/coupon atomic |
| [10-admin-user-status-flow](10-admin-user-status-flow.puml) | [SVG](../rendered/sequence/10-admin-user-status-flow.svg) | Ban / restore — guard concurrency và phiên đăng nhập |
| [11-dashboard-reporting-flow](11-dashboard-reporting-flow.puml) | [SVG](../rendered/sequence/11-dashboard-reporting-flow.svg) | Dashboard / CSV — nguồn tiền, reporting asOf và operations |
| [12-telemetry-metrics-flow](12-telemetry-metrics-flow.puml) | [SVG](../rendered/sequence/12-telemetry-metrics-flow.svg) | Signed telemetry -> impression cohort -> Admin metrics |
| [13-freshness-recompute-flow](13-freshness-recompute-flow.puml) | [SVG](../rendered/sequence/13-freshness-recompute-flow.svg) | Tier1 recompute — event, sweeper60s, scheduler6h và Admin |
| [14-admin-catalog-authoring-flow](14-admin-catalog-authoring-flow.puml) | Chỉ source | Tạo DRAFT → edit theo ID → ảnh/SKU → xuất bản |
| [15-admin-catalog-reference-flow](15-admin-catalog-reference-flow.puml) | Chỉ source | Reference drawer; payload đầy đủ và deactivate/FK |
| [16-catalog-color-image-flow](16-catalog-color-image-flow.puml) | Chỉ source | Gán ảnh chung cho màu, hỗ trợ dữ liệu cũ và PDP đổi ảnh trước khi chọn size |

Ba source Catalog theo [refactor23/10](../../progress/2026-10-23-admin-catalog-docs-sync.md) và [UX một trang/ảnh màu](../../progress/2026-10-23-catalog-unified-create-color-images.md), không sinh ảnh. Guard ảnh/SKU là frontend, không phải validation backend.

Mô hình tóm tắt theo source, không phải runtime test mới. Không suy APPROVED thành đã chuyển tiền hoàn, hoặc sweeper60s thành SLA tính toán. Xem giới hạn và nguồn code trong báo cáo.

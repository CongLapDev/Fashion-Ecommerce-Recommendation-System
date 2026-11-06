# Trình tự tương tác — cập nhật05/11/2026,source5548359

[Toàn bộ85 hình](../README.md) · [Bản đồ phản biện](../defense/README.md)

Nguồn PlantUML và SVG đồng bộ trong lượt docs. Xem index tổng để phân biệt hiện trạng, minh họa và đề xuất. Không phải runtime test mới.

| Nguồn | Hình | Nội dung |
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
| [14-admin-catalog-authoring-flow](14-admin-catalog-authoring-flow.puml) | [SVG](../rendered/sequence/14-admin-catalog-authoring-flow.svg) | Catalog Admin — tạo DRAFT, đọc theo ID, ảnh/SKU và xuất bản |
| [15-admin-catalog-reference-flow](15-admin-catalog-reference-flow.puml) | [SVG](../rendered/sequence/15-admin-catalog-reference-flow.svg) | Catalog references — drawer và update payload đầy đủ |
| [16-catalog-color-image-flow](16-catalog-color-image-flow.puml) | [SVG](../rendered/sequence/16-catalog-color-image-flow.svg) | Catalog — ảnh đại diện màu dùng chung các size và lựa chọn PDP |
| [17-refresh-token-rotation](17-refresh-token-rotation.puml) | [SVG](../rendered/sequence/17-refresh-token-rotation.svg) | Refresh rotation và ban concurrency — hiện trạng |
| [18-password-reset](18-password-reset.puml) | [SVG](../rendered/sequence/18-password-reset.svg) | Forgot/reset — không revoke access JWT tức thì như ban |
| [19-avatar-asset-lifecycle](19-avatar-asset-lifecycle.puml) | [SVG](../rendered/sequence/19-avatar-asset-lifecycle.svg) | Avatar — bù trừ asset theo commit/rollback |
| [20-guest-identity-cart-merge](20-guest-identity-cart-merge.puml) | [SVG](../rendered/sequence/20-guest-identity-cart-merge.svg) | Login merge — identity, events và cart độc lập |
| [21-inventory-reservation-concurrency](21-inventory-reservation-concurrency.puml) | [SVG](../rendered/sequence/21-inventory-reservation-concurrency.svg) | Hai transaction tranh stock — validate sau lock |
| [22-coupon-consume-concurrency](22-coupon-consume-concurrency.puml) | [SVG](../rendered/sequence/22-coupon-consume-concurrency.svg) | Preview coupon không giữ quota |
| [23-admin-order-workbench](23-admin-order-workbench.puml) | [SVG](../rendered/sequence/23-admin-order-workbench.svg) | Workbench — quick action và stale conflict |
| [24-frontend-auth-refresh-single-flight](24-frontend-auth-refresh-single-flight.puml) | [SVG](../rendered/sequence/24-frontend-auth-refresh-single-flight.svg) | Browser refresh single-flight — retry tối đa một lần |
| [25-recommendation-cold-cache](25-recommendation-cold-cache.puml) | [SVG](../rendered/sequence/25-recommendation-cold-cache.svg) | Cold cache — fallback và worker tách rời |
| [26-async-event-delivery](26-async-event-delivery.puml) | [SVG](../rendered/sequence/26-async-event-delivery.svg) | Event sau commit — retry và giới hạn, không exactly-once |
| [27-cart-recommendation-serving](27-cart-recommendation-serving.puml) | [SVG](../rendered/sequence/27-cart-recommendation-serving.svg) | Cart-context/full exclusion, sales và signed final list |
| [28-recently-viewed-history](28-recently-viewed-history.puml) | [SVG](../rendered/sequence/28-recently-viewed-history.svg) | Local-first/server history và identity |
| [29-cart-mutation-locking](29-cart-mutation-locking.puml) | [SVG](../rendered/sequence/29-cart-mutation-locking.svg) | Parent row lock trước tải items |

Catalog create là một trang gồm nhiều request; guard publishing/ảnh thuộc UI. Return không chuyển tiền; sweeper60s không là SLA compute.

# Sơ đồ phân tích và thiết kế hiện hành

Baseline22–23/10/2026 trên `feature/phase-11-admin-dashboard`, HEAD `614616f`, có42 sơ đồ/SVG. Sau refactor Catalog và [UX một trang/ảnh màu](../progress/2026-10-23-catalog-unified-create-color-images.md), có **48 source PlantUML**, gồm6 source Catalog mới so với baseline, use case Admin sửa lại; worktree chưa commit/push phần UX, chưa merge dev. [Audit baseline](../progress/2026-10-22-system-diagram-audit.md), [audit Catalog gốc](../progress/2026-10-23-admin-catalog-docs-sync.md), [dictionary36 bảng/V22](../detailed_design.md).

**Lượt Catalog chỉ cập nhật mã nguồn, không sinh ảnh:** 6 sơ đồ mới chưa có SVG; SVG use case Admin là snapshot trước refactor và không phản ánh source mới. Các SVG khác giữ baseline cũ. Đọc `.puml` để xem thiết kế Catalog hiện hành.

Đọc nhanh: context → DFD → use case → module/lớp → sequence/state/activity. ERD đầy đủ36 bảng dùng tra cứu; ERD Phase11 tập trung các bảng mới. Nhấn SVG để zoom; PlantUML là nguồn chỉnh sửa.

Phase11 còn đang được người dùng nghiệm thu/tối ưu, đợt đồng bộ này không đóng task. Các sơ đồ nhúng trong PLAN/implementation_plan và báo cáo16/10 là lịch sử; không thay thế bộ hiện hành dưới đây.


## Kiến trúc và ERD

| Sơ đồ | Xem ảnh | Trạng thái |
|---|---|---|
| [01-system-context](architecture/01-system-context.puml) | [SVG](rendered/architecture/01-system-context.svg) | Cập nhật |
| [02-high-level-architecture](architecture/02-high-level-architecture.puml) | [SVG](rendered/architecture/02-high-level-architecture.svg) | Cập nhật |
| [03-modular-monolith](architecture/03-modular-monolith.puml) | [SVG](rendered/architecture/03-modular-monolith.svg) | Cập nhật |
| [04-erd](architecture/04-erd.puml) | [SVG](rendered/architecture/04-erd.svg) | Cập nhật |
| [05-deployment](architecture/05-deployment.puml) | [SVG](rendered/architecture/05-deployment.svg) | Cập nhật |
| [06-security-flow](architecture/06-security-flow.puml) | [SVG](rendered/architecture/06-security-flow.svg) | Cập nhật |
| [07-recommendation-data-flow](architecture/07-recommendation-data-flow.puml) | [SVG](rendered/architecture/07-recommendation-data-flow.svg) | Cập nhật |
| [08-admin-reporting-data-flow](architecture/08-admin-reporting-data-flow.puml) | [SVG](rendered/architecture/08-admin-reporting-data-flow.svg) | Bổ sung |
| [09-phase11-erd](architecture/09-phase11-erd.puml) | [SVG](rendered/architecture/09-phase11-erd.svg) | Bổ sung |

## Use case

| Sơ đồ | Xem ảnh | Trạng thái |
|---|---|---|
| [01-system-overview](use-case/01-system-overview.puml) | [SVG](rendered/use-case/01-system-overview.svg) | Cập nhật |
| [02-guest-use-cases](use-case/02-guest-use-cases.puml) | [SVG](rendered/use-case/02-guest-use-cases.svg) | Giữ: đã đối chiếu |
| [03-customer-use-cases](use-case/03-customer-use-cases.puml) | [SVG](rendered/use-case/03-customer-use-cases.svg) | Cập nhật |
| [04-admin-use-cases](use-case/04-admin-use-cases.puml) | [SVG cũ, trước refactor](rendered/use-case/04-admin-use-cases.svg) | Source cập nhật Catalog23/10 |
| [05-external-systems](use-case/05-external-systems.puml) | [SVG](rendered/use-case/05-external-systems.svg) | Giữ: đã đối chiếu |

## Sơ đồ lớp

| Sơ đồ | Xem ảnh | Trạng thái |
|---|---|---|
| [01-commerce-return-domain](class/01-commerce-return-domain.puml) | [SVG](rendered/class/01-commerce-return-domain.svg) | Bổ sung |
| [02-user-session-security](class/02-user-session-security.puml) | [SVG](rendered/class/02-user-session-security.svg) | Bổ sung |
| [03-recommendation-pipeline](class/03-recommendation-pipeline.puml) | [SVG](rendered/class/03-recommendation-pipeline.svg) | Bổ sung |
| [04-catalog-admin-contracts](class/04-catalog-admin-contracts.puml) | Chưa sinh ảnh | Catalog controller/service/DTO và quan hệ dữ liệu |

## Luồng dữ liệu DFD

| Sơ đồ | Xem ảnh | Trạng thái |
|---|---|---|
| [01-system-context-dfd](data-flow/01-system-context-dfd.puml) | [SVG](rendered/data-flow/01-system-context-dfd.svg) | Bổ sung |
| [02-system-level1-dfd](data-flow/02-system-level1-dfd.puml) | [SVG](rendered/data-flow/02-system-level1-dfd.svg) | Bổ sung |

## Sequence

| Sơ đồ | Xem ảnh | Trạng thái |
|---|---|---|
| [01-login-flow](sequence/01-login-flow.puml) | [SVG](rendered/sequence/01-login-flow.svg) | Cập nhật |
| [02-add-to-cart-flow](sequence/02-add-to-cart-flow.puml) | [SVG](rendered/sequence/02-add-to-cart-flow.svg) | Giữ: đã đối chiếu |
| [03-checkout-flow](sequence/03-checkout-flow.puml) | [SVG](rendered/sequence/03-checkout-flow.svg) | Cập nhật |
| [04-cancel-order-flow](sequence/04-cancel-order-flow.puml) | [SVG](rendered/sequence/04-cancel-order-flow.svg) | Giữ: đã đối chiếu |
| [05-recommendation-flow](sequence/05-recommendation-flow.puml) | [SVG](rendered/sequence/05-recommendation-flow.svg) | Cập nhật |
| [06-review-moderation-flow](sequence/06-review-moderation-flow.puml) | [SVG](rendered/sequence/06-review-moderation-flow.svg) | Cập nhật |
| [07-email-verification-flow](sequence/07-email-verification-flow.puml) | [SVG](rendered/sequence/07-email-verification-flow.svg) | Giữ: đã đối chiếu |
| [08-checkout-compensation-flow](sequence/08-checkout-compensation-flow.puml) | [SVG](rendered/sequence/08-checkout-compensation-flow.svg) | Giữ: đã đối chiếu |
| [09-order-return-flow](sequence/09-order-return-flow.puml) | [SVG](rendered/sequence/09-order-return-flow.svg) | Bổ sung |
| [10-admin-user-status-flow](sequence/10-admin-user-status-flow.puml) | [SVG](rendered/sequence/10-admin-user-status-flow.svg) | Bổ sung |
| [11-dashboard-reporting-flow](sequence/11-dashboard-reporting-flow.puml) | [SVG](rendered/sequence/11-dashboard-reporting-flow.svg) | Bổ sung |
| [12-telemetry-metrics-flow](sequence/12-telemetry-metrics-flow.puml) | [SVG](rendered/sequence/12-telemetry-metrics-flow.svg) | Bổ sung |
| [13-freshness-recompute-flow](sequence/13-freshness-recompute-flow.puml) | [SVG](rendered/sequence/13-freshness-recompute-flow.svg) | Bổ sung |
| [14-admin-catalog-authoring-flow](sequence/14-admin-catalog-authoring-flow.puml) | Chưa sinh ảnh | Tạo DRAFT, GET detail admin, ảnh/SKU và guard UI |
| [15-admin-catalog-reference-flow](sequence/15-admin-catalog-reference-flow.puml) | Chưa sinh ảnh | Drawer, full payload, deactivate/FK và lỗi |
| [16-catalog-color-image-flow](sequence/16-catalog-color-image-flow.puml) | Chưa sinh ảnh | Ảnh chung theo màu, cập nhật các size và PDP |

## Trạng thái

| Sơ đồ | Xem ảnh | Trạng thái |
|---|---|---|
| [01-order-state](state/01-order-state.puml) | [SVG](rendered/state/01-order-state.svg) | Cập nhật |
| [02-payment-state](state/02-payment-state.puml) | [SVG](rendered/state/02-payment-state.svg) | Giữ: đã đối chiếu |
| [03-review-state](state/03-review-state.puml) | [SVG](rendered/state/03-review-state.svg) | Cập nhật |
| [04-inventory-reservation-state](state/04-inventory-reservation-state.puml) | [SVG](rendered/state/04-inventory-reservation-state.svg) | Cập nhật |
| [05-order-return-state](state/05-order-return-state.puml) | [SVG](rendered/state/05-order-return-state.svg) | Bổ sung |
| [06-user-account-state](state/06-user-account-state.puml) | [SVG](rendered/state/06-user-account-state.svg) | Bổ sung |
| [07-product-publication-state](state/07-product-publication-state.puml) | Chưa sinh ảnh | Bốn trạng thái và giới hạn publishing guard UI |

## Hoạt động

| Sơ đồ | Xem ảnh | Trạng thái |
|---|---|---|
| [01-order-fulfillment](activity/01-order-fulfillment.puml) | [SVG](rendered/activity/01-order-fulfillment.svg) | Cập nhật |
| [02-payment-webhook-reconciliation](activity/02-payment-webhook-reconciliation.puml) | [SVG](rendered/activity/02-payment-webhook-reconciliation.svg) | Cập nhật |
| [03-simple-order-return](activity/03-simple-order-return.puml) | [SVG](rendered/activity/03-simple-order-return.svg) | Bổ sung |
| [04-recommendation-exposure](activity/04-recommendation-exposure.puml) | [SVG](rendered/activity/04-recommendation-exposure.svg) | Bổ sung |
| [05-admin-product-publishing](activity/05-admin-product-publishing.puml) | Chưa sinh ảnh | Tạo nháp, bổ sung assets và xuất bản |

## Một số hình xem nhanh

![Luồng hoàn hàng](rendered/activity/03-simple-order-return.svg)

![Account state và token invalidation](rendered/state/06-user-account-state.svg)

## Nguồn và giới hạn

Sơ đồ lớp chỉ thể hiện các lớp/hợp đồng chính, không phải toàn bộ getter/repository/DTO. ERD là schema vật lý; DFD là luồng dữ liệu, không phải đồ thị import. Auth↔User còn vòng import; Order vẫn đọc AddressRepository trực tiếp. afterCommit không thay outbox; Redis lease60s chưa có đầy đủ fencing/renewal.

Metadata được đọc READ ONLY, không chứa business rows; [schema](../progress/evidence/system-diagrams-20261022/schema.json), [source/coverage](../progress/evidence/system-diagrams-20261022/source-audit.json), [render manifest](../progress/evidence/system-diagrams-20261022/render-validation.json).

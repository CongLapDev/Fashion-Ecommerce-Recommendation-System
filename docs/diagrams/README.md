# Sơ đồ phân tích và thiết kế hiện hành

## Bộ Draw.io theo Chương 2 — 08/11/2026

[Mở bộ 34 trang Draw.io](chapter-2/00-chuong-2-tat-ca.drawio) · [Đối chiếu mục lục và hướng dẫn xuất](chapter-2/README.md). Bộ này dùng cho lượt chỉnh báo cáo hiện tại: ba sơ đồ phân rã, ngữ cảnh, Use Case, hoạt động, trình tự, kiến trúc, ERD và sáu góc nhìn gợi ý. Chỉnh sửa được từng đối tượng, không cần chuyển từ PlantUML. Các mục bên dưới ghi nhận các bộ nguồn và lần cập nhật trước.

## Hiệu chỉnh phân rã chức năng — 06/11/2026

[Sơ đồ phân rã chức năng](analysis/01-functional-decomposition.puml) được tổ chức lại thành 14 nhóm công việc và các chức năng con, dùng tên tiếng Việt theo nghiệp vụ. Bổ sung lịch sử xem, gợi ý theo giỏ, thông báo quản trị và chi tiết quản lý bán hàng; bỏ nhãn kỹ thuật và công việc phát triển phần mềm khỏi cây chức năng. [Phạm vi đối chiếu](../progress/2026-11-06-functional-decomposition-correction.md). Các hình khác giữ nguyên nội dung và thời điểm nguồn.

## Cart upgrade — source5548359,05/11/2026

Bộ hiện tại có **85 source PlantUML và85 SVG**. Lượt này thêm3 sequence (27 cart-context/sales,28 history,29 mutation locking), cập nhật14 hình hiện có và render lại17 hình tương ứng; các hình ngoài phạm vi giữ snapshot trước đó. [Biên bản đối chiếu/render/link](../progress/2026-11-05-cart-upgrade-docs-sync.md), [contract as built](../requirements/10-cart-recommendation-upgrade.md). Chỉ sửa docs/sơ đồ, không sửa Java/React/test/migration hoặc DB; kiểm cú pháp/render không là kiểm chứng runtime mới.

Đọc [add-to-cart](sequence/02-add-to-cart-flow.puml) → [khóa giỏ](sequence/29-cart-mutation-locking.puml) → [serving cart/sales](sequence/27-cart-recommendation-serving.puml) → [history](sequence/28-recently-viewed-history.puml) và [telemetry](sequence/12-telemetry-metrics-flow.puml). Sơ đồ frontend/navigation/actor/class/dwell đã cập nhật. ERD V22 giữ nhãn snapshot; V24 chỉ mở telemetry constraints, không suy metadata DB mới từ source.

## Snapshot bộ sơ đồ 24/10/2026

Cập nhật24/10/2026, source `d123adf`, nhánh `feature/admin-catalog-refactor`. Có **82 source PlantUML và82 SVG**, gồm48 source kế thừa và34 source bổ sung. Lượt này render toàn bộ để SVG khớp nguồn, bao gồm6 Catalog trước đây chỉ có source và use case Admin đã thay đổi. Không commit/push, không sửa ứng dụng/migration/DB.

Đây là bộ hình phục vụ luận văn và phản biện, không phải nghiệm thu runtime mới.48 source cũ kế thừa audit22–23/10;34 source mới được đối chiếu các đường code liên quan24/10. Render thành công không tự chứng minh đúng nghiệp vụ. Schema36 bảng/V22 là metadata22/10, không query lại DB trong lượt này.

- [Bản đồ34 hình bổ sung và câu hỏi phản biện](defense/README.md).
- [Bộ tài liệu luận văn](../thesis/README.md), [use case chi tiết](../requirements/07-use-case-catalog.md), [RTM](../requirements/08-traceability-matrix.md), [báo cáo kiểm chứng lượt này](../progress/2026-10-24-thesis-documentation-expansion.md).
- [Audit baseline](../progress/2026-10-22-system-diagram-audit.md), [Catalog](../progress/2026-10-23-admin-catalog-docs-sync.md), [UX một trang/ảnh màu](../progress/2026-10-23-catalog-unified-create-color-images.md).

Đọc context → phân rã/use case → DFD/module → lớp/ERD → sequence/state/activity; navigation và timing giải thích UI; object diagram là số liệu giả định để minh họa. Click SVG để zoom hoặc dùng cho Word. Không chèn tất cả hình vào thân bài; ERD lớn và chi tiết kỹ thuật nên để phụ lục.

**Nhãn:** deployment Azure/Vercel, restore drill và protocol đánh giá là đề xuất/chuẩn bị, chưa có kết quả thực thi tương ứng. Auth UI/freshness state là mô hình hành vi, không enum/bảng mới. Object money example không là dữ liệu thật.


## Hoạt động và quy trình (9)

| Nguồn | Hình | Nội dung |
|---|---|---|
| [01-order-fulfillment](activity/01-order-fulfillment.puml) | [SVG](rendered/activity/01-order-fulfillment.svg) | 01-order-fulfillment |
| [02-payment-webhook-reconciliation](activity/02-payment-webhook-reconciliation.puml) | [SVG](rendered/activity/02-payment-webhook-reconciliation.svg) | Payment result — late success và idempotency theo code |
| [03-simple-order-return](activity/03-simple-order-return.puml) | [SVG](rendered/activity/03-simple-order-return.svg) | Hoàn hàng đơn giản — Customer / kiểm tra ngoài hệ thống / Admin |
| [04-recommendation-exposure](activity/04-recommendation-exposure.puml) | [SVG](rendered/activity/04-recommendation-exposure.svg) | Vòng đời exposure trên UI — không log skeleton/Guest/Admin |
| [05-admin-product-publishing](activity/05-admin-product-publishing.puml) | [SVG](rendered/activity/05-admin-product-publishing.svg) | Admin Catalog — hoạt động tạo nháp và mở bán (guard UI) |
| [06-customer-purchase-journey](activity/06-customer-purchase-journey.puml) | [SVG](rendered/activity/06-customer-purchase-journey.svg) | Customer journey — đường chính và nơi có thể phục hồi |
| [07-admin-order-workbench](activity/07-admin-order-workbench.puml) | [SVG](rendered/activity/07-admin-order-workbench.svg) | Admin workbench — queue, drawer, confirmation và409 |
| [08-account-recovery](activity/08-account-recovery.puml) | [SVG](rendered/activity/08-account-recovery.svg) | Account recovery — reset và ban là hai nghiệp vụ khác |
| [09-backup-restore-drill](activity/09-backup-restore-drill.puml) | [SVG](rendered/activity/09-backup-restore-drill.svg) | Restore drill đề xuất — chưa là kết quả đã thực hiện |


## Phân rã và truy vết (2)

| Nguồn | Hình | Nội dung |
|---|---|---|
| [01-functional-decomposition](analysis/01-functional-decomposition.puml) | [SVG](rendered/analysis/01-functional-decomposition.svg) | Phân rã 14 nhóm chức năng bằng ngôn ngữ nghiệp vụ — 06/11/2026 |
| [02-requirements-test-traceability](analysis/02-requirements-test-traceability.puml) | [SVG](rendered/analysis/02-requirements-test-traceability.svg) | Truy vết — ví dụ hoàn hàng; không phải kết quả PASS mới |


## Kiến trúc, hạ tầng và ERD (14)

| Nguồn | Hình | Nội dung |
|---|---|---|
| [01-system-context.drawio](architecture/01-system-context.drawio) | [SVG](rendered/architecture/01-system-context.svg) | Ngữ cảnh hệ thống HCL Fashion — bản Draw.io bố trí thủ công, 08/11/2026 |
| [02-high-level-architecture](architecture/02-high-level-architecture.puml) | [SVG](rendered/architecture/02-high-level-architecture.svg) | Kiến trúc tổng thể — source Phase 11, 22/10/2026 |
| [03-modular-monolith](architecture/03-modular-monolith.puml) | [SVG](rendered/architecture/03-modular-monolith.svg) | 03-modular-monolith |
| [04-erd](architecture/04-erd.puml) | [SVG](rendered/architecture/04-erd.svg) | ERD vật lý V22 — 36 bảng (22/10/2026) |
| [05-deployment](architecture/05-deployment.puml) | [SVG](rendered/architecture/05-deployment.svg) | 05-deployment |
| [06-security-flow](architecture/06-security-flow.puml) | [SVG](rendered/architecture/06-security-flow.svg) | Authentication, phiên và ban — source 22/10/2026 |
| [07-recommendation-data-flow](architecture/07-recommendation-data-flow.puml) | [SVG](rendered/architecture/07-recommendation-data-flow.svg) | 07-recommendation-data-flow |
| [08-admin-reporting-data-flow](architecture/08-admin-reporting-data-flow.puml) | [SVG](rendered/architecture/08-admin-reporting-data-flow.svg) | Dashboard kinh doanh và recommendation metrics — ownership |
| [09-phase11-erd](architecture/09-phase11-erd.puml) | [SVG](rendered/architecture/09-phase11-erd.svg) | ERD vật lý V22 — 11 bảng (22/10/2026) |
| [10-demo-azure-vercel](architecture/10-demo-azure-vercel.puml) | [SVG](rendered/architecture/10-demo-azure-vercel.svg) | Topology demo dự kiến theo release files — chưa xác nhận deploy runtime |
| [11-security-trust-boundaries](architecture/11-security-trust-boundaries.puml) | [SVG](rendered/architecture/11-security-trust-boundaries.svg) | Ranh giới tin cậy và bảo vệ credential — source d123adf |
| [12-transaction-consistency](architecture/12-transaction-consistency.puml) | [SVG](rendered/architecture/12-transaction-consistency.svg) | Ranh giới atomic và side effects — không có XA/outbox |
| [13-test-environments](architecture/13-test-environments.puml) | [SVG](rendered/architecture/13-test-environments.svg) | Môi trường kiểm thử — không đánh đồng mock với hệ thống thật |
| [14-frontend-components](architecture/14-frontend-components.puml) | [SVG](rendered/architecture/14-frontend-components.svg) | Frontend React — ranh giới UI, auth, API và trạng thái |


## Lớp và hợp đồng (8)

| Nguồn | Hình | Nội dung |
|---|---|---|
| [01-commerce-return-domain](class/01-commerce-return-domain.puml) | [SVG](rendered/class/01-commerce-return-domain.svg) | Lớp nghiệp vụ Order / Return và hợp đồng hoàn kho, coupon |
| [02-user-session-security](class/02-user-session-security.puml) | [SVG](rendered/class/02-user-session-security.svg) | Lớp tài khoản / phiên đăng nhập — kiểm tra JWT authoritative |
| [03-recommendation-pipeline](class/03-recommendation-pipeline.puml) | [SVG](rendered/class/03-recommendation-pipeline.svg) | Các lớp gợi ý — tách tính toán, serving và đo lường |
| [04-catalog-admin-contracts](class/04-catalog-admin-contracts.puml) | [SVG](rendered/class/04-catalog-admin-contracts.svg) | Catalog Admin — controller/service/DTO và quan hệ dữ liệu |
| [05-auth-credentials](class/05-auth-credentials.puml) | [SVG](rendered/class/05-auth-credentials.svg) | Lớp credential — quan hệ chính, không mọi getter/DTO |
| [06-cart-promotion-contracts](class/06-cart-promotion-contracts.puml) | [SVG](rendered/class/06-cart-promotion-contracts.svg) | Cart / Promotion — owner và read boundaries |
| [07-payment-attempt-contracts](class/07-payment-attempt-contracts.puml) | [SVG](rendered/class/07-payment-attempt-contracts.svg) | Payment attempt và callback boundary |
| [08-review-moderation-contracts](class/08-review-moderation-contracts.puml) | [SVG](rendered/class/08-review-moderation-contracts.svg) | Review / eligibility / aggregate boundary |


## Luồng dữ liệu DFD và pipeline (5)

| Nguồn | Hình | Nội dung |
|---|---|---|
| [01-system-context-dfd](data-flow/01-system-context-dfd.puml) | [SVG](rendered/data-flow/01-system-context-dfd.svg) | DFD mức ngữ cảnh — HCL Fashion hiện hành |
| [02-system-level1-dfd](data-flow/02-system-level1-dfd.puml) | [SVG](rendered/data-flow/02-system-level1-dfd.svg) | DFD mức 1 — các xử lý và kho dữ liệu chính |
| [03-behavior-vs-telemetry](data-flow/03-behavior-vs-telemetry.puml) | [SVG](rendered/data-flow/03-behavior-vs-telemetry.svg) | Hai pipeline dữ liệu khác mục tiêu — không trộn click vào scoring |
| [04-recommendation-evaluation-protocol](data-flow/04-recommendation-evaluation-protocol.puml) | [SVG](rendered/data-flow/04-recommendation-evaluation-protocol.svg) | ĐỀ XUẤT đánh giá offline — protocol, chưa có kết quả relevance |
| [05-data-lifecycle](data-flow/05-data-lifecycle.puml) | [SVG](rendered/data-flow/05-data-lifecycle.svg) | Dữ liệu gốc, bản dẫn xuất và dịch vụ ngoài |


## Ví dụ đối tượng (1)

| Nguồn | Hình | Nội dung |
|---|---|---|
| [01-order-return-money-example](object/01-order-return-money-example.puml) | [SVG](rendered/object/01-order-return-money-example.svg) | Object snapshot MINH HỌA tiền/kho — không phải dữ liệu người dùng |


## Trình tự tương tác (29)

| Nguồn | Hình | Nội dung |
|---|---|---|
| [01-login-flow](sequence/01-login-flow.puml) | [SVG](rendered/sequence/01-login-flow.svg) | 01-login-flow |
| [02-add-to-cart-flow](sequence/02-add-to-cart-flow.puml) | [SVG](rendered/sequence/02-add-to-cart-flow.svg) | 02-add-to-cart-flow |
| [03-checkout-flow](sequence/03-checkout-flow.puml) | [SVG](rendered/sequence/03-checkout-flow.svg) | 03-checkout-flow |
| [04-cancel-order-flow](sequence/04-cancel-order-flow.puml) | [SVG](rendered/sequence/04-cancel-order-flow.svg) | 04-cancel-order-flow |
| [05-recommendation-flow](sequence/05-recommendation-flow.puml) | [SVG](rendered/sequence/05-recommendation-flow.svg) | 05-recommendation-flow |
| [06-review-moderation-flow](sequence/06-review-moderation-flow.puml) | [SVG](rendered/sequence/06-review-moderation-flow.svg) | 06-review-moderation-flow |
| [07-email-verification-flow](sequence/07-email-verification-flow.puml) | [SVG](rendered/sequence/07-email-verification-flow.svg) | 07-email-verification-flow |
| [08-checkout-compensation-flow](sequence/08-checkout-compensation-flow.puml) | [SVG](rendered/sequence/08-checkout-compensation-flow.svg) | Checkout — compensation sau lỗi/timeout khởi tạo provider (theo code) |
| [09-order-return-flow](sequence/09-order-return-flow.puml) | [SVG](rendered/sequence/09-order-return-flow.svg) | Customer request -> Admin decision -> hoàn kho/coupon atomic |
| [10-admin-user-status-flow](sequence/10-admin-user-status-flow.puml) | [SVG](rendered/sequence/10-admin-user-status-flow.svg) | Ban / restore — guard concurrency và phiên đăng nhập |
| [11-dashboard-reporting-flow](sequence/11-dashboard-reporting-flow.puml) | [SVG](rendered/sequence/11-dashboard-reporting-flow.svg) | Dashboard / CSV — nguồn tiền, reporting asOf và operations |
| [12-telemetry-metrics-flow](sequence/12-telemetry-metrics-flow.puml) | [SVG](rendered/sequence/12-telemetry-metrics-flow.svg) | Signed telemetry -> impression cohort -> Admin metrics |
| [13-freshness-recompute-flow](sequence/13-freshness-recompute-flow.puml) | [SVG](rendered/sequence/13-freshness-recompute-flow.svg) | Tier1 recompute — event, sweeper60s, scheduler6h và Admin |
| [14-admin-catalog-authoring-flow](sequence/14-admin-catalog-authoring-flow.puml) | [SVG](rendered/sequence/14-admin-catalog-authoring-flow.svg) | Catalog Admin — tạo DRAFT, đọc theo ID, ảnh/SKU và xuất bản |
| [15-admin-catalog-reference-flow](sequence/15-admin-catalog-reference-flow.puml) | [SVG](rendered/sequence/15-admin-catalog-reference-flow.svg) | Catalog references — drawer và update payload đầy đủ |
| [16-catalog-color-image-flow](sequence/16-catalog-color-image-flow.puml) | [SVG](rendered/sequence/16-catalog-color-image-flow.svg) | Catalog — ảnh đại diện màu dùng chung các size và lựa chọn PDP |
| [17-refresh-token-rotation](sequence/17-refresh-token-rotation.puml) | [SVG](rendered/sequence/17-refresh-token-rotation.svg) | Refresh rotation và ban concurrency — hiện trạng |
| [18-password-reset](sequence/18-password-reset.puml) | [SVG](rendered/sequence/18-password-reset.svg) | Forgot/reset — không revoke access JWT tức thì như ban |
| [19-avatar-asset-lifecycle](sequence/19-avatar-asset-lifecycle.puml) | [SVG](rendered/sequence/19-avatar-asset-lifecycle.svg) | Avatar — bù trừ asset theo commit/rollback |
| [20-guest-identity-cart-merge](sequence/20-guest-identity-cart-merge.puml) | [SVG](rendered/sequence/20-guest-identity-cart-merge.svg) | Login merge — identity, events và cart độc lập |
| [21-inventory-reservation-concurrency](sequence/21-inventory-reservation-concurrency.puml) | [SVG](rendered/sequence/21-inventory-reservation-concurrency.svg) | Hai transaction tranh stock — validate sau lock |
| [22-coupon-consume-concurrency](sequence/22-coupon-consume-concurrency.puml) | [SVG](rendered/sequence/22-coupon-consume-concurrency.svg) | Preview coupon không giữ quota |
| [23-admin-order-workbench](sequence/23-admin-order-workbench.puml) | [SVG](rendered/sequence/23-admin-order-workbench.svg) | Workbench — quick action và stale conflict |
| [24-frontend-auth-refresh-single-flight](sequence/24-frontend-auth-refresh-single-flight.puml) | [SVG](rendered/sequence/24-frontend-auth-refresh-single-flight.svg) | Browser refresh single-flight — retry tối đa một lần |
| [25-recommendation-cold-cache](sequence/25-recommendation-cold-cache.puml) | [SVG](rendered/sequence/25-recommendation-cold-cache.svg) | Cold cache — fallback và worker tách rời |
| [26-async-event-delivery](sequence/26-async-event-delivery.puml) | [SVG](rendered/sequence/26-async-event-delivery.svg) | Event sau commit — retry và giới hạn, không exactly-once |
| [27-cart-recommendation-serving](sequence/27-cart-recommendation-serving.puml) | [SVG](rendered/sequence/27-cart-recommendation-serving.svg) | Context100/full exclusion, augment40, sales độc lập và signed reconcile |
| [28-recently-viewed-history](sequence/28-recently-viewed-history.puml) | [SVG](rendered/sequence/28-recently-viewed-history.svg) | Local-first/JWT history, namespace, không replay VIEW |
| [29-cart-mutation-locking](sequence/29-cart-mutation-locking.puml) | [SVG](rendered/sequence/29-cart-mutation-locking.svg) | Parent lock trước items, lý do không thêm EntityGraph |


## Trạng thái (9)

| Nguồn | Hình | Nội dung |
|---|---|---|
| [01-order-state](state/01-order-state.puml) | [SVG](rendered/state/01-order-state.svg) | 01-order-state |
| [02-payment-state](state/02-payment-state.puml) | [SVG](rendered/state/02-payment-state.svg) | 02-payment-state |
| [03-review-state](state/03-review-state.puml) | [SVG](rendered/state/03-review-state.svg) | 03-review-state |
| [04-inventory-reservation-state](state/04-inventory-reservation-state.puml) | [SVG](rendered/state/04-inventory-reservation-state.svg) | Inventory reservation — vòng đời logic của n đơn vị thuộc một checkout |
| [05-order-return-state](state/05-order-return-state.puml) | [SVG](rendered/state/05-order-return-state.svg) | OrderReturn — một hồ sơ toàn bộ đơn |
| [06-user-account-state](state/06-user-account-state.puml) | [SVG](rendered/state/06-user-account-state.svg) | User account — ban/restore và securityVersion |
| [07-product-publication-state](state/07-product-publication-state.puml) | [SVG](rendered/state/07-product-publication-state.svg) | Product — trạng thái Catalog và chính sách UI xuất bản |
| [08-frontend-auth-session](state/08-frontend-auth-session.puml) | [SVG](rendered/state/08-frontend-auth-session.svg) | State frontend auth — mô hình hành vi, không enum DB |
| [09-recommendation-freshness](state/09-recommendation-freshness.puml) | [SVG](rendered/state/09-recommendation-freshness.svg) | DirtyState freshness — mô hình RAM, enabled=false mặc định |


## Thời gian và viewability (1)

| Nguồn | Hình | Nội dung |
|---|---|---|
| [01-impression-viewability](timing/01-impression-viewability.puml) | [SVG](rendered/timing/01-impression-viewability.svg) | Ví dụ dwell liên tục — không cộng thời gian rời rạc |


## Điều hướng giao diện (2)

| Nguồn | Hình | Nội dung |
|---|---|---|
| [01-storefront-navigation](ui/01-storefront-navigation.puml) | [SVG](rendered/ui/01-storefront-navigation.svg) | Navigation Customer — map màn hình, không thêm route giả |
| [02-admin-navigation](ui/02-admin-navigation.puml) | [SVG](rendered/ui/02-admin-navigation.svg) | Navigation Admin —14 route dưới AdminRoute |


## Actor và use case (5)

| Nguồn | Hình | Nội dung |
|---|---|---|
| [01-system-overview](use-case/01-system-overview.puml) | [SVG](rendered/use-case/01-system-overview.svg) | Use cases tổng quan — chức năng đã có 22/10/2026 |
| [02-guest-use-cases](use-case/02-guest-use-cases.puml) | [SVG](rendered/use-case/02-guest-use-cases.svg) | 02-guest-use-cases |
| [03-customer-use-cases](use-case/03-customer-use-cases.puml) | [SVG](rendered/use-case/03-customer-use-cases.svg) | Customer — mua hàng, hoàn hàng và gợi ý |
| [04-admin-use-cases](use-case/04-admin-use-cases.puml) | [SVG](rendered/use-case/04-admin-use-cases.svg) | Admin — Phase 11 và Catalog refactor 23/10/2026 |
| [05-external-systems](use-case/05-external-systems.puml) | [SVG](rendered/use-case/05-external-systems.svg) | 05-external-systems |


## Giới hạn kiến trúc cần giữ khi trình bày

Auth↔User còn vòng import, Order đọc AddressRepository; shared read ports khác direct module imports. afterCommit không phải outbox; lease Redis60s chưa fencing/renewal đầy đủ. Reset/change password chưa tăng securityVersion, khác ban. Chưa có causal uplift/ranking benchmark đầy đủ. Return APPROVED giữ payment PAID, không xác nhận chuyển tiền.

Metadata/bằng chứng cũ được bảo toàn theo ngày; xem [kết quả/giới hạn](../thesis/04-results-limitations-and-roadmap.md) và [event delivery](../architecture/13-event-catalog-and-delivery.md). Không dùng diagram để suy ra chức năng không có source.

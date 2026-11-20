# Tài liệu phân tích, thiết kế và báo cáo đồ án

**Đồng bộ Cart upgrade 05/11/2026 — source `5548359`:** [as built](requirements/10-cart-recommendation-upgrade.md), [API context/exclusion](api/01-current-api.md), [85 sơ đồ nguồn/SVG](diagrams/README.md), [biên bản kiểm tra docs](progress/2026-11-05-cart-upgrade-docs-sync.md). Cập nhật luồng giỏ/popup/gợi ý/sales/history/telemetry và quyết định không thêm EntityGraph vào mutation. Không sửa ứng dụng, migration, test hoặc DB; không coi render/đối chiếu source là test runtime. Các số source/schema/route và trạng thái Git ngày24/10 bên dưới là snapshot lịch sử; source hiện có V1–V24, không xác nhận deployment/migration môi trường thật.

## Snapshot bộ tài liệu 24/10/2026

**Bộ tài liệu đồ án và phản biện:** bắt đầu tại [docs/thesis/README.md](thesis/README.md). Bổ sung35 use case, RTM/NFR, hướng dẫn sử dụng/demo/vận hành, transaction/security/data/event, phương pháp đánh giá gợi ý và42 câu hỏi phản biện. [82 sơ đồ nguồn + SVG](diagrams/README.md), gồm34 sơ đồ bổ sung; [biên bản kiểm tra](progress/2026-10-24-thesis-documentation-expansion.md). Source `d123adf`; lượt này chỉ làm docs, chưa commit/push và không tái nghiệm thu runtime.

Source đối chiếu nhánh **feature/admin-catalog-refactor**, dựa trên dev@09904c1, có **112 mappings,32 routes,V22**. Refactor Catalog chưa merge dev; dev trước đó có111 mappings/29 routes, gồm [order workbench](progress/2026-10-23-admin-order-workbench.md), bộ sơ đồ và gói chuẩn bị deployment. [Nghiệm thu Catalog](progress/2026-10-23-admin-catalog-refactor.md), [đồng bộ tài liệu/source sơ đồ](progress/2026-10-23-admin-catalog-docs-sync.md). Các số liệu17/10 và11B–11F bên dưới là lịch sử theo mốc viết. Hợp nhất Git không xác nhận production deployment hoặc đóng nghiệm thu.

**Đồng bộ sơ đồ22/10:** [Danh mục nguồn + SVG](diagrams/README.md), [báo cáo đối chiếu/kiểm chứng](progress/2026-10-22-system-diagram-audit.md). Schema metadata local READ ONLY:36 bảng/295 cột/6 view/V22. Phase11 vẫn đang nghiệm thu giao diện, không tự đóng task.

## Thứ tự nguồn sự thật

**UX Catalog mới trên nhánh feature:** [form một trang, SKU trực quan và ảnh đại diện theo màu](progress/2026-10-23-catalog-unified-create-color-images.md) thay bước chuyển trang sớm. API/schema/route count giữ nguyên. Lượt23/10 chỉ sửa source sơ đồ; lượt docs24/10 đã render đồng bộ cả bộ SVG, gồm các hình Catalog.

1. Code/config hiện hành, DTO/controller và Flyway V1–V22 sau 11E; không sửa migration đã áp dụng để khớp docs.
2. [Hiện trạng](current-system.md), [API](api/01-current-api.md), [database](database/01-domain-model.md), [spec recommendation 09](architecture/09-two-tier-recommendation-engine.md) đã đối chiếu baseline trên.
3. Kiến trúc, requirement và UML trong mục lục.
4. Progress, superpowers và plan/đề cương cũ: bối cảnh/kết quả tại thời điểm viết, không phải contract vận hành hiện tại.

Khi code trái mục tiêu kiến trúc, ghi **nợ kỹ thuật**, không tự khẳng định đã tuân thủ. Ví dụ import Auth ↔ User hiện có dù thiết kế muốn một chiều; Recommendation vẫn không inject repository Catalog/Order/Inventory.

## Mục lục

**Bổ sung 11E ngày 21/10/2026:** source V1–V22, 110 API mappings và 29 routes; có telemetry Customer-only/server-signed metadata, viewport 50%/1s và `/admin/recommendations`. [Contract](requirements/05-recommendation-telemetry.md), [báo cáo kiểm chứng/file list/diff](progress/2026-10-21-phase-11e-recommendation-telemetry.md). Số liệu baseline cũ bên dưới giữ như lịch sử.

**Bổ sung 11D ngày 21/10/2026:** source V1–V21, 105 API mappings và 28 routes; `/admin` có dashboard tài chính, COD operations và CSV. [Contract](requirements/04-admin-business-dashboard.md), [báo cáo và evidence](progress/2026-10-21-phase-11d-business-dashboard.md). Các con số baseline phía dưới là lịch sử.

**Bổ sung 11C ngày 21/10/2026:** source V1–V20, 97 API mappings và 27 routes; có Admin Users/JWT invalidation/recompute UI/sweeper. Các số baseline 17/10 bên dưới là lịch sử. [Contract](requirements/03-admin-users-and-recompute.md), [báo cáo kiểm chứng và file list](progress/2026-10-21-phase-11c-users-security-recompute.md).

| Chủ đề | Nguồn |
|---|---|
| Tổng hợp kiểm thử phục vụ báo cáo đồ án | [Báo cáo đầy đủ: phương pháp, môi trường, danh mục test, kịch bản, lệnh chạy và bằng chứng](testing/01-comprehensive-testing-report.md) |
| Thẻ sandbox dùng lại khi test tự động | [Hướng dẫn fixture local](testing/payment-sandbox-fixtures.md); dữ liệu thẻ được Git ignore |
| Chức năng và giới hạn | [Hiện trạng](current-system.md) |
| Phạm vi/actor | [Requirement](requirements/01-project-overview.md) |
| API đã có | [Ma trận API](api/01-current-api.md) |
| Admin Catalog: bốn màn hình, payload tham chiếu và xuất bản | [Thiết kế chi tiết](detailed_design.md#admin-catalog--refactor-23102026), [nghiệm thu](progress/2026-10-23-admin-catalog-refactor.md), [source sơ đồ và phạm vi audit](progress/2026-10-23-admin-catalog-docs-sync.md) |
| Hoàn hàng/Phase 11 | [Đặc tả](requirements/02-simple-order-return.md), [backend 11B-1](progress/2026-10-21-phase-11b-1-order-returns.md), [UI 11B-2](progress/2026-10-21-phase-11b-2-return-ui.md), **[11B đã nghiệm thu và bàn giao 11C](progress/2026-10-21-phase-11b-3-acceptance.md)**, [kế hoạch phần còn lại](../phase-11-admin-dashboard.md) |
| Context/thành phần/module | [01](architecture/01-system-context.md), [02](architecture/02-high-level-architecture.md), [03](architecture/03-modular-monolith.md) |
| Hạ tầng và bảo mật | [05](architecture/05-deployment.md), [06](architecture/06-security-flow.md), [proxy](deployment/trusted-proxy.md) |
| Recommendation | [Tóm tắt luồng](architecture/07-recommendation-data-flow.md), [spec 09](architecture/09-two-tier-recommendation-engine.md) |
| Quyết định | [ADR](architecture/08-adr-summary.md), [decision log](architecture/decision-log.md) |
| Database | [Domain](database/01-domain-model.md), [logic](database/02-logical-data-model.md), [physical](database/03-physical-data-design.md) |
| Chi tiết tổng hợp | [Detailed design](detailed_design.md) |
| Use case và luồng | [Use case](diagrams/use-case/06-text-review.md), [sequence](diagrams/sequence/README.md), [state](diagrams/state/README.md), [activity](diagrams/activity/README.md) |
| UI | [DESIGN](../DESIGN.md), [design system](design/design-system.md), [sitemap](design/sitemap.md), [wireframe](design/wireframes/homepage.md) |
| Độ phủ từng tài liệu | [Audit](00-documentation-audit.md) |

## Invariant hiện tại

- **36 bảng nghiệp vụ,295 cột,6 view**, V1–V22 ở metadata local22/10; trình bày theo9 nhóm dữ liệu; cộng Flyway history là37 bảng. Không đồng nhất nhóm dữ liệu với số package backend.
- **12 package nghiệp vụ**: auth, user, catalog, cart, wishlist, inventory, promotion, order, payment, review, recommendation, notification; có thêm admin aggregation và shared; không coi package tổng hợp là service triển khai riêng.
- User có 0..1 Cart và 0..1 snapshot; Order có **0..1 PaymentTransaction** theo V13. Bảng liên kết/counter có ngoại lệ PK composite/date; không phải mọi bảng đều có UUID id.
- Payment callback đồng bộ qua shared port, side effects sau commit. Public behavior ingestion ghi DB trực tiếp, Redis best effort; không đi RabbitMQ.
- Cache cá nhân 7 giờ, trending15 phút; scheduler mặc định tắt. PDP bổ sung tối đa40 món và trộn1:2, không đổi năm trọng số hybrid.
- recommendation_logs là legacy không có writer; recommendation_telemetry là pipeline signed impression/click hiện hành, tách scoring và user_events.

## Lịch sử và sơ đồ

PLAN-fashion-ecommerce.md, implementation_plan.md, mo-ta-do-an.md, progress và superpowers không chứng minh endpoint/schema ví dụ cũ đang tồn tại. Banner/audit phân loại chúng; giữ nguyên số test/commit/smoke cũ.

PlantUML là nguồn; syntax/render và correctness nghiệp vụ là hai cổng khác nhau. Báo cáo audit nêu rõ phần đã kiểm chứng và giới hạn.

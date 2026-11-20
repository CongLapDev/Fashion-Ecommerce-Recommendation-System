# Kiến trúc, hạ tầng và ERD — cập nhật24/10/2026

[Bộ Chương 2 Draw.io mới](../chapter-2/README.md) có ngữ cảnh vẽ lại, kiến trúc, bảo mật, RabbitMQ, lưu trữ hành vi và ERD theo V1–V24. Các nguồn và mốc cập nhật bên dưới là bản trước của bộ tài liệu.

[Toàn bộ85 hình](../README.md) · [Bản đồ phản biện](../defense/README.md)

Nguồn PlantUML và SVG đồng bộ trong lượt docs. Xem index tổng để phân biệt hiện trạng, minh họa và đề xuất. Không phải runtime test mới.

Riêng sơ đồ ngữ cảnh dùng [bản vẽ diagrams.net](01-system-context.drawio) bố trí thủ công; SVG tương ứng có nhúng dữ liệu chỉnh sửa. Mở tệp `.drawio` bằng app.diagrams.net hoặc tiện ích Draw.io trong trình soạn thảo. [PlantUML cũ](01-system-context.puml) giữ làm tham khảo, không phải nguồn của SVG hiện hành. Định dạng mở/chỉnh sửa được mô tả trong [tài liệu draw.io](https://www.drawio.com/docs/manual/editor/save-file-formats/).

| Nguồn | Hình | Nội dung |
|---|---|---|
| [01-system-context.drawio](01-system-context.drawio) | [SVG](../rendered/architecture/01-system-context.svg) | Ngữ cảnh hệ thống HCL Fashion — bố cục thủ công, 08/11/2026 |
| [02-high-level-architecture](02-high-level-architecture.puml) | [SVG](../rendered/architecture/02-high-level-architecture.svg) | Kiến trúc tổng thể — source Phase 11, 22/10/2026 |
| [03-modular-monolith](03-modular-monolith.puml) | [SVG](../rendered/architecture/03-modular-monolith.svg) | 03-modular-monolith |
| [04-erd](04-erd.puml) | [SVG](../rendered/architecture/04-erd.svg) | ERD vật lý V22 — 36 bảng (22/10/2026) |
| [05-deployment](05-deployment.puml) | [SVG](../rendered/architecture/05-deployment.svg) | 05-deployment |
| [06-security-flow](06-security-flow.puml) | [SVG](../rendered/architecture/06-security-flow.svg) | Authentication, phiên và ban — source 22/10/2026 |
| [07-recommendation-data-flow](07-recommendation-data-flow.puml) | [SVG](../rendered/architecture/07-recommendation-data-flow.svg) | 07-recommendation-data-flow |
| [08-admin-reporting-data-flow](08-admin-reporting-data-flow.puml) | [SVG](../rendered/architecture/08-admin-reporting-data-flow.svg) | Dashboard kinh doanh và recommendation metrics — ownership |
| [09-phase11-erd](09-phase11-erd.puml) | [SVG](../rendered/architecture/09-phase11-erd.svg) | ERD vật lý V22 — 11 bảng (22/10/2026) |
| [10-demo-azure-vercel](10-demo-azure-vercel.puml) | [SVG](../rendered/architecture/10-demo-azure-vercel.svg) | Topology demo dự kiến theo release files — chưa xác nhận deploy runtime |
| [11-security-trust-boundaries](11-security-trust-boundaries.puml) | [SVG](../rendered/architecture/11-security-trust-boundaries.svg) | Ranh giới tin cậy và bảo vệ credential — source d123adf |
| [12-transaction-consistency](12-transaction-consistency.puml) | [SVG](../rendered/architecture/12-transaction-consistency.svg) | Ranh giới atomic và side effects — không có XA/outbox |
| [13-test-environments](13-test-environments.puml) | [SVG](../rendered/architecture/13-test-environments.svg) | Môi trường kiểm thử — không đánh đồng mock với hệ thống thật |
| [14-frontend-components](14-frontend-components.puml) | [SVG](../rendered/architecture/14-frontend-components.svg) | Frontend React — ranh giới UI, auth, API và trạng thái |

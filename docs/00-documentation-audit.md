# Audit toàn bộ tài liệu — đồng bộ 17/10/2026

> Bổ sung24/10: [bộ tài liệu luận văn](thesis/README.md), [82 sơ đồ nguồn/SVG](diagrams/README.md), [kiểm chứng mở rộng](progress/2026-10-24-thesis-documentation-expansion.md). Đợt này đã render cả các nguồn Catalog trước đây chưa sinh ảnh. Nội dung audit phía dưới giữ theo thời điểm gốc.

> Đây là audit lịch sử17/10. Bộ sơ đồ và schema hiện hành22/10 nằm tại [báo cáo mới](progress/2026-10-22-system-diagram-audit.md) và [danh mục sơ đồ](diagrams/README.md). Giữ số liệu/evidence bên dưới theo thời điểm gốc.

> Bổ sung theo nhánh Admin Catalog23/10: [ma trận tài liệu/sơ đồ bị ảnh hưởng](progress/2026-10-23-admin-catalog-docs-sync.md). Chỉ cập nhật source PlantUML; không thay/render lại SVG hoặc snapshot metadata cũ.

## 1. Kết quả và phạm vi

Baseline **dev@62a0c5aa79ef9c411398dc5e2bff4abf28da9966** (PR #16), nhánh làm việc **feature/docs-system-sync**. Chỉ sửa Markdown/PlantUML; không sửa source ứng dụng, migration/config, không ghi dữ liệu nghiệp vụ, không commit/push.

Inventory ban đầu: **92/92 tệp tài liệu dự án** (68 Markdown, 24 PlantUML), 949.549 byte. Phân loại 57 tài liệu hiện hành và 35 kế hoạch/bằng chứng lịch sử. Thêm 3 tệp Markdown (current-system, ma trận API, plan kiểm tra ở root) và 2 PlantUML (checkout compensation, inventory reservation); tổng sau bổ sung **97 tệp: 71 Markdown +26 PlantUML**. Bảng §6/§7 bao phủ từng file, không bỏ file chỉ vì nằm ngoài docs/.

Phạm vi inventory là tài liệu Git quản lý dạng .md/.puml/.mmd/.drawio của project, cộng tài liệu mới của lượt này. Không gồm .agents/.codex (skills/memory hướng dẫn agent), node_modules, target, backups, binary deliverables hoặc dữ liệu crawl/ảnh raw. Đây không phải lời hứa đã rà 100% mọi byte của mọi artifact trên ổ đĩa.

**Cách hiểu “100%”:** 100% file trong inventory đã được quét toàn văn, phân loại và xử lý theo vai trò. Tài liệu mô tả hiện tại được đối chiếu theo source/schema/route/config liên quan. 35 file lịch sử chỉ được chú thích trạng thái và bảo toàn nội dung, không biến đề xuất cũ thành hiện trạng. Không tuyên bố kiểm thử runtime 100% endpoint, line-by-line tái nghiệm thu mọi phase hay chứng nhận production.

## 2. Nguồn kiểm chứng

| Chủ đề | Căn cứ hiện tại |
|---|---|
| API/security | [Ma trận 86 method mappings](api/01-current-api.md) có source file:dòng; SecurityConfig + service ownership |
| Frontend | [App.tsx](../frontend/src/App.tsx), auth/client/session/hooks, Home/PDP/ProductCard; 23 route cụ thể |
| Schema | [Flyway V1–V18](../backend/src/main/resources/db/migration/), metadata PostgreSQL trong transaction READ ONLY; 31 bảng nghiệp vụ, 245 cột, 18 migration thành công |
| Module | [Import graph thực](architecture/03-modular-monolith.md); phân biệt Java import với runtime shared-port/event |
| Recommendation | [Spec 09](architecture/09-two-tier-recommendation-engine.md), scoring/serving/coordinator/cache/session/event services; không thay công thức |
| Commerce | OrderCheckoutTransaction/Service, PaymentCreationService/Service, Order state/compensation/expiration, Review/AdminReviewService |
| Hạ tầng | [Compose](../docker-compose.yml), application*.yml, Redis writers, RabbitMQConfig/Producer, .env.example |
| UI tokens/assets | index.css/App.css, HomePage/component; đối chiếu SHA-256/size 17 generated assets |
| Lịch sử | Git HEAD so với nội dung sau banner, chỉ sửa anchor/ảnh tương đối ở hai tài liệu; số liệu/hash nghiệm thu không viết lại |

Metadata probe chỉ đọc catalog hệ thống, không đọc/đổi row nghiệp vụ. Snapshot “31 bảng” không tính flyway_schema_history; có metadata table là 32. Không restore/reset/seed/backfill hoặc gọi mutation API trong lượt này.

## 3. Chênh lệch đã sửa

| Hạng mục | Mô tả cũ sai/lệch | Mô tả đã đồng bộ |
|---|---|---|
| Hiện trạng | README skeleton, phase10 còn chuẩn bị 10B | Đã có commerce + Phase10/improvement; Phase11/CTR/dashboard chưa triển khai |
| Schema | 29 bảng, tất cả PK UUID, Order–Payment 1:n | 31 bảng/245 cột; PK kép/date; Order–Payment 0..1 theo unique index; ERD có coupon_categories/counters/V15–V18 |
| Module | 11 module, Wishlist gộp Cart, mọi cạnh một chiều | 12 package nghiệp vụ; Auth↔User còn vòng import, Order còn AddressRepository trực tiếp |
| Checkout | Validation ngoài transaction; provider v1 trước payment insert; event sau provider | Core checkout commit, order.created afterCommit, payment attempt commit, provider create v2 trong Payment transaction riêng; lỗi có compensation |
| Async | Consumer async bị diễn giải thành producer không block | afterCommit publish/retry/backoff vẫn trên thread gọi; broker lỗi có thể tăng latency; chưa outbox |
| Order | Manual COMPLETED và RETURNED đều Should Have | Manual COMPLETED đã có; auto-complete/RETURNED workflow chưa có; pending expiration đã có |
| Review | Eligibility chỉ kiểm khi client có orderItemId | Luôn bắt buộc eligibility; lock Product→Review; aggregate APPROVED trong cùng transaction |
| Auth | Google tokeninfo/authorization-code/HttpOnly refresh theo dự kiến | Google ID-token + JWKS; access memory/sessionStorage, opaque refresh localStorage; merge sau auth transaction |
| Redis/Rabbit | product/coupon cache và auth key tưởng tượng; behavior qua MQ | Registry có writer; public behavior DB trực tiếp, system PURCHASE/REVIEW qua consumer |
| Recommendation | Chưa có enum/port, 6h mặc định chạy, chỉ greedy, GET limit | Enum/ports có; scheduler/freshness opt-in, k=12..20, first-init/fallback, PDP augmentation/interleave 1:2 |
| Baseline/replay | Đổi scalar 1.3 là tái lập v1; strict cutoff coi đã implemented | Scalar hiện nhân mọi candidate; replay cần harness/cutoff riêng (<b so với core <=evaluationTime) |
| Cart exclusion | Widget đang lọc cart | Chưa làm, chỉ dedup/exclude PDP; giữ hướng giảm thiểu như đề xuất chưa triển khai |
| Measurement | impression/click được vẽ đang ghi | recommendation_logs chỉ schema, chưa writer/API/widget tracking |
| Deploy/env | 5 Compose container, private ports, Dockerfile/Nginx sẵn; VITE_API_BASE_URL | 3 infra publish host ports, chưa app Dockerfile/Nginx; VITE_API_URL |
| UI/design | 42 route tưởng tượng, Inter/Cormorant và --hcl-* | 23 route thật, Be Vietnam Pro/--color-*, source-based Home; testimonial marketing tĩnh |
| Assets | Generated đều WebP, ưu tiên 8 category tự bù | 11 WebP +6 PNG cutout, Home chọn 6 slug; hash/size đối chiếu lại |
| History | Báo cáo cũ bị đọc như contract hiện tại | Banner lịch sử + link as-built; bảo toàn evidence và sửa link tương đối |

Không tuning, không mở lại contract commerce và không đưa demo/persona/replay code đã bỏ trở lại final tree.

## 4. Cổng kiểm tra của lượt docs

| Kiểm tra | Kết quả |
|---|---|
| Inventory/coverage | 92 baseline +5 mới =97; mỗi file có dòng §6/§7 |
| API mapping | 86/86 controller annotations có trong ma trận; không đồng nghĩa 86 HTTP smoke |
| Schema dictionary/ERD | 31/31 bảng, 245/245 cột theo metadata, FK từ constraint; 18 migrations thành công |
| Frontend route | 23/23 path cụ thể, không tính wildcard/guard |
| Lịch sử | 35/35 body giữ nội dung (bỏ qua banner/blank line; hai sửa link có allow-list) |
| Link/anchor | Checker nội bộ toàn bộ Markdown, không có missing target/anchor ở lần cuối; không kiểm link Internet |
| PlantUML | 26/26 checkonly; render thành 26 SVG +26 PNG bằng PlantUML 1.2025.2/Graphviz sau bổ sung hai sơ đồ |
| Quan sát hình | Đã xem ảnh checkout/recommendation/module graph và hai sơ đồ compensation/reservation mới; không tuyên bố đã duyệt thẩm mỹ mọi sơ đồ. Layout Smetana thử ban đầu cắt node, đã render lại Graphviz |
| Whitespace/scope | git diff --check sạch; chỉ .md/.puml trong diff ứng dụng; không staged/commit/push |
| Backend/frontend business gates | Không chạy lại trong lượt docs; 384 run/381 passed/3 skipped và63 frontend là evidence cũ, không kết quả mới |
| Sandbox/browser/load/production | Không chạy, không tự nhận đạt |

Lệnh kiểm tra đã dùng (helper/render chỉ trong backups/docs-sync-20261017 bị Git ignore):

~~~powershell
node backups/docs-sync-20261017/check-docs.mjs
node backups/docs-sync-20261017/verify-sync.mjs
$diagramPaths = @(Get-ChildItem -LiteralPath docs/diagrams -Recurse -Filter '*.puml' -File | ForEach-Object { $_.FullName })
java -jar backups/docs-sync-20261017/plantuml.jar -checkonly -charset UTF-8 $diagramPaths
java -jar backups/docs-sync-20261017/plantuml.jar -tsvg -charset UTF-8 -o D:/hcl-fashion-ecommerce/backups/docs-sync-20261017/rendered $diagramPaths
java -jar backups/docs-sync-20261017/plantuml.jar -tpng -charset UTF-8 -o D:/hcl-fashion-ecommerce/backups/docs-sync-20261017/rendered $diagramPaths
git diff --check
git status --short
~~~

Helper và JAR chỉ là công cụ kiểm tra local, không thêm dependency/công nghệ cho ứng dụng hoặc file code vào PR tài liệu. Bảng/guide vẫn tự đọc được nếu không có backups.

## 5. Tồn đọng hệ thống được ghi nhận, không tự sửa

- Auth↔User import cycle và Order truy cập User repository; shared chưa phải boundary sạch toàn hệ thống.
- Producer afterCommit chưa outbox, có thể block retry; Payment requestProvider giữ lock trong network call.
- Compensation lỗi khởi tạo provider chỉ hủy Order/nhả hold/hoàn coupon usage/restore cart, chưa đặt orders.payment_status=FAILED. Cleanup job đóng attempt sang FAILED nhưng không sửa cột Order đó. Timeout có thể có callback thành công muộn; compensation lỗi trước commit có thể rollback toàn bộ và che exception provider gốc. Xem §8, không tự sửa code.
- VIEW dedup read-before-write chưa unique chống race; bot xoay session/IP vẫn ảnh hưởng popularity.
- User lock lease 60s chưa renewal/fencing; freshness tracker in-process, chưa bound/eviction rõ, mất state khi restart; không cam kết refresh base trong đúng cooldown.
- Widget chưa cart-filter; hydrate product detail từng ID song song. Không bảo đảm mọi PDP khác sẽ đổi toàn bộ danh sách.
- Fresh-vhost full test topology từng lỗi missing queue; Docker/RabbitMQ là dependency thật của suite.
- Relevance khách thật, CTR/A-B/load/production chưa được chứng minh. Giao thức replay strict-cutoff cần harness riêng.
- Chưa notification center UI/admin user dashboard/recompute button/return-refund gateway/app-container deployment.

Đây là debt/backlog, không phải thay đổi thiết kế được phê duyệt trong lượt này. Xem [roadmap hiện hành](implementation-roadmap.md) và [hiện trạng](current-system.md).

## 6. Coverage 92 tệp baseline

UPDATED = đã đồng bộ nội dung hiện hành; HISTORY = banner/bảo toàn evidence; UNCHANGED = đã đối chiếu đúng và giữ nguyên. Tất cả đều có full-text scan; cách kiểm chứng semantic theo cột cuối, không suy HISTORY thành tái nghiệm thu runtime.

| Tệp | Xử lý | Đối chiếu / lý do |
|---|---|---|
| [DESIGN.md](../DESIGN.md) | UPDATED | index.css/App.css + component; Be Vietnam Pro/sage/token thực |
| [README.md](../README.md) | UPDATED | Controller/API/config/route/module hiện hành; link tới as-built/spec/dictionary |
| [backend/HELP.md](../backend/HELP.md) | UPDATED | pom.xml thật, bỏ scaffold Spring Boot 4.1.1 sai |
| [backend/src/main/resources/db/migration/README.md](../backend/src/main/resources/db/migration/README.md) | UPDATED | V1–V18 + metadata PostgreSQL READ ONLY; 31 bảng/245 cột |
| [docs/00-documentation-audit.md](00-documentation-audit.md) | UPDATED | Inventory 92 baseline +5 mới; kết quả cổng kiểm tra |
| [docs/PLAN-fashion-ecommerce.md](PLAN-fashion-ecommerce.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [docs/README.md](README.md) | UPDATED | Controller/API/config/route/module hiện hành; link tới as-built/spec/dictionary |
| [docs/architecture/01-system-context.md](architecture/01-system-context.md) | UPDATED | Controller/routes và external integration thực |
| [docs/architecture/02-high-level-architecture.md](architecture/02-high-level-architecture.md) | UPDATED | RabbitMQConfig/Redis writers, TTL, topology, source ownership |
| [docs/architecture/03-modular-monolith.md](architecture/03-modular-monolith.md) | UPDATED | Import graph toàn Java + shared ports; ghi Auth↔User/AddressRepository debt |
| [docs/architecture/05-deployment.md](architecture/05-deployment.md) | UPDATED | Compose thực 3 services, port/env; không có app Dockerfile/Nginx |
| [docs/architecture/06-security-flow.md](architecture/06-security-flow.md) | UPDATED | SecurityConfig/Auth/User/ClientIpResolver/token storage |
| [docs/architecture/07-recommendation-data-flow.md](architecture/07-recommendation-data-flow.md) | UPDATED | Ingestion → coordinator → scoring/cache → online/PDP; chưa có CTR writer |
| [docs/architecture/08-adr-summary.md](architecture/08-adr-summary.md) | UPDATED | ADR hiện có + triển khai/thỏa hiệp thực tế, không suy target thành delivered |
| [docs/architecture/09-two-tier-recommendation-engine.md](architecture/09-two-tier-recommendation-engine.md) | UPDATED | Scoring/serving/coordinator/cache/events; giữ nguyên công thức, phân biệt replay tương lai |
| [docs/architecture/decision-log.md](architecture/decision-log.md) | UPDATED | Scoring/serving/coordinator/cache/events; giữ nguyên công thức, phân biệt replay tương lai |
| [docs/database/01-domain-model.md](database/01-domain-model.md) | UPDATED | V1–V18 + metadata PostgreSQL READ ONLY; 31 bảng/245 cột |
| [docs/database/02-logical-data-model.md](database/02-logical-data-model.md) | UPDATED | V1–V18 + metadata PostgreSQL READ ONLY; 31 bảng/245 cột |
| [docs/database/03-physical-data-design.md](database/03-physical-data-design.md) | UPDATED | V1–V18 + metadata PostgreSQL READ ONLY; 31 bảng/245 cột |
| [docs/deployment/trusted-proxy.md](deployment/trusted-proxy.md) | UNCHANGED | ClientIpResolver + .env.example + CORS; đúng exact-IP/default-empty, giữ nguyên |
| [docs/design/design-system.md](design/design-system.md) | UPDATED | index.css/App.css + component; Be Vietnam Pro/sage/token thực |
| [docs/design/generated-fashion-assets.md](design/generated-fashion-assets.md) | UPDATED | 17 asset/hash/bytes + Home priority 6 cutout |
| [docs/design/sitemap.md](design/sitemap.md) | UPDATED | App.tsx: 23 path cụ thể, guard và wildcard |
| [docs/design/wireframes/homepage.md](design/wireframes/homepage.md) | UPDATED | HomePage/RecommendationSection/useRecommendations hiện hành |
| [docs/detailed_design.md](detailed_design.md) | UPDATED | V1–V18 + metadata PostgreSQL READ ONLY; 31 bảng/245 cột |
| [docs/diagrams/activity/01-order-fulfillment.puml](diagrams/activity/01-order-fulfillment.puml) | UPDATED | Luồng/service/state/import/route tương ứng; PlantUML syntax/render |
| [docs/diagrams/activity/02-payment-webhook-reconciliation.puml](diagrams/activity/02-payment-webhook-reconciliation.puml) | UPDATED | Luồng/service/state/import/route tương ứng; PlantUML syntax/render |
| [docs/diagrams/activity/README.md](diagrams/activity/README.md) | UPDATED | Đồng bộ diễn giải với UML/service hiện hành; bỏ use case chưa có |
| [docs/diagrams/architecture/01-system-context.puml](diagrams/architecture/01-system-context.puml) | UPDATED | Luồng/service/state/import/route tương ứng; PlantUML syntax/render |
| [docs/diagrams/architecture/02-high-level-architecture.puml](diagrams/architecture/02-high-level-architecture.puml) | UPDATED | Luồng/service/state/import/route tương ứng; PlantUML syntax/render |
| [docs/diagrams/architecture/03-modular-monolith.puml](diagrams/architecture/03-modular-monolith.puml) | UPDATED | Luồng/service/state/import/route tương ứng; PlantUML syntax/render |
| [docs/diagrams/architecture/04-erd.puml](diagrams/architecture/04-erd.puml) | UPDATED | Metadata 31 bảng/245 cột/FK V1–V18; PlantUML |
| [docs/diagrams/architecture/05-deployment.puml](diagrams/architecture/05-deployment.puml) | UPDATED | Luồng/service/state/import/route tương ứng; PlantUML syntax/render |
| [docs/diagrams/architecture/06-security-flow.puml](diagrams/architecture/06-security-flow.puml) | UPDATED | Luồng/service/state/import/route tương ứng; PlantUML syntax/render |
| [docs/diagrams/architecture/07-recommendation-data-flow.puml](diagrams/architecture/07-recommendation-data-flow.puml) | UPDATED | Luồng/service/state/import/route tương ứng; PlantUML syntax/render |
| [docs/diagrams/sequence/01-login-flow.puml](diagrams/sequence/01-login-flow.puml) | UPDATED | Luồng/service/state/import/route tương ứng; PlantUML syntax/render |
| [docs/diagrams/sequence/02-add-to-cart-flow.puml](diagrams/sequence/02-add-to-cart-flow.puml) | UPDATED | Luồng/service/state/import/route tương ứng; PlantUML syntax/render |
| [docs/diagrams/sequence/03-checkout-flow.puml](diagrams/sequence/03-checkout-flow.puml) | UPDATED | Luồng/service/state/import/route tương ứng; PlantUML syntax/render |
| [docs/diagrams/sequence/04-cancel-order-flow.puml](diagrams/sequence/04-cancel-order-flow.puml) | UPDATED | Luồng/service/state/import/route tương ứng; PlantUML syntax/render |
| [docs/diagrams/sequence/05-recommendation-flow.puml](diagrams/sequence/05-recommendation-flow.puml) | UPDATED | Luồng/service/state/import/route tương ứng; PlantUML syntax/render |
| [docs/diagrams/sequence/06-review-moderation-flow.puml](diagrams/sequence/06-review-moderation-flow.puml) | UPDATED | Luồng/service/state/import/route tương ứng; PlantUML syntax/render |
| [docs/diagrams/sequence/07-email-verification-flow.puml](diagrams/sequence/07-email-verification-flow.puml) | UPDATED | Luồng/service/state/import/route tương ứng; PlantUML syntax/render |
| [docs/diagrams/sequence/README.md](diagrams/sequence/README.md) | UPDATED | Đồng bộ diễn giải với UML/service hiện hành; bỏ use case chưa có |
| [docs/diagrams/state/01-order-state.puml](diagrams/state/01-order-state.puml) | UPDATED | Luồng/service/state/import/route tương ứng; PlantUML syntax/render |
| [docs/diagrams/state/02-payment-state.puml](diagrams/state/02-payment-state.puml) | UPDATED | Luồng/service/state/import/route tương ứng; PlantUML syntax/render |
| [docs/diagrams/state/03-review-state.puml](diagrams/state/03-review-state.puml) | UPDATED | Luồng/service/state/import/route tương ứng; PlantUML syntax/render |
| [docs/diagrams/state/README.md](diagrams/state/README.md) | UPDATED | Đồng bộ diễn giải với UML/service hiện hành; bỏ use case chưa có |
| [docs/diagrams/use-case/01-system-overview.puml](diagrams/use-case/01-system-overview.puml) | UPDATED | Luồng/service/state/import/route tương ứng; PlantUML syntax/render |
| [docs/diagrams/use-case/02-guest-use-cases.puml](diagrams/use-case/02-guest-use-cases.puml) | UPDATED | Luồng/service/state/import/route tương ứng; PlantUML syntax/render |
| [docs/diagrams/use-case/03-customer-use-cases.puml](diagrams/use-case/03-customer-use-cases.puml) | UPDATED | Luồng/service/state/import/route tương ứng; PlantUML syntax/render |
| [docs/diagrams/use-case/04-admin-use-cases.puml](diagrams/use-case/04-admin-use-cases.puml) | UPDATED | Luồng/service/state/import/route tương ứng; PlantUML syntax/render |
| [docs/diagrams/use-case/05-external-systems.puml](diagrams/use-case/05-external-systems.puml) | UPDATED | Luồng/service/state/import/route tương ứng; PlantUML syntax/render |
| [docs/diagrams/use-case/06-text-review.md](diagrams/use-case/06-text-review.md) | UPDATED | Đồng bộ diễn giải với UML/service hiện hành; bỏ use case chưa có |
| [docs/git-workflow.md](git-workflow.md) | UPDATED | project-conventions + nhánh dev/feature, bảo vệ dirty worktree |
| [docs/implementation-roadmap.md](implementation-roadmap.md) | UPDATED | Progress theo phase + final source; tách backlog Phase11/demo đã bỏ |
| [docs/implementation_plan.md](implementation_plan.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [docs/mo-ta-do-an.md](mo-ta-do-an.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [docs/phase-4-1-admin-inventory-ui.md](phase-4-1-admin-inventory-ui.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [docs/progress/2026-09-25-phase-1-phase-2-handoff.md](progress/2026-09-25-phase-1-phase-2-handoff.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [docs/progress/2026-09-25-phase-3-catalog.md](progress/2026-09-25-phase-3-catalog.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [docs/progress/2026-09-28-phase-4-inventory.md](progress/2026-09-28-phase-4-inventory.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [docs/progress/2026-10-01-phase-6-promotion.md](progress/2026-10-01-phase-6-promotion.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [docs/progress/2026-10-02-phase-7-payment.md](progress/2026-10-02-phase-7-payment.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [docs/progress/2026-10-06-phase-8-order.md](progress/2026-10-06-phase-8-order.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [docs/progress/2026-10-07-phase-9-review.md](progress/2026-10-07-phase-9-review.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [docs/progress/2026-10-08-phase-9-ux-stabilization.md](progress/2026-10-08-phase-9-ux-stabilization.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [docs/progress/2026-10-12-phase-10b-ingestion.md](progress/2026-10-12-phase-10b-ingestion.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [docs/progress/2026-10-13-phase-10c-batch-computation.md](progress/2026-10-13-phase-10c-batch-computation.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [docs/progress/2026-10-13-phase-10d-online-serving.md](progress/2026-10-13-phase-10d-online-serving.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [docs/progress/2026-10-14-phase-10e-frontend-smoke.md](progress/2026-10-14-phase-10e-frontend-smoke.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [docs/progress/2026-10-16-bao-cao-tien-do-do-an-lan-1.md](progress/2026-10-16-bao-cao-tien-do-do-an-lan-1.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [docs/progress/2026-10-16-rec-improvement.md](progress/2026-10-16-rec-improvement.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [docs/progress/phase2-analysis.md](progress/phase2-analysis.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [docs/requirements/01-project-overview.md](requirements/01-project-overview.md) | UPDATED | Controller/API/config/route/module hiện hành; link tới as-built/spec/dictionary |
| [docs/superpowers/plans/2026-09-03-database-and-backend-foundation.md](superpowers/plans/2026-09-03-database-and-backend-foundation.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [docs/superpowers/specs/2026-09-03-database-and-backend-foundation-design.md](superpowers/specs/2026-09-03-database-and-backend-foundation-design.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [frontend/README.md](../frontend/README.md) | UPDATED | package.json/App.tsx/client/auth/session/hook thật |
| [homepage-category-rating-ux.md](../homepage-category-rating-ux.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [infrastructure/README.md](../infrastructure/README.md) | UPDATED | Compose thực 3 services, port/env; không có app Dockerfile/Nginx |
| [password-reset-hardening.md](../password-reset-hardening.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [phase-2-user-auth.md](../phase-2-user-auth.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [phase-3-audit-fixes.md](../phase-3-audit-fixes.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [phase-3-catalog.md](../phase-3-catalog.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [phase-4-branch-admin-test.md](../phase-4-branch-admin-test.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [phase-4-inventory.md](../phase-4-inventory.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [phase-7-payment.md](../phase-7-payment.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [phase-8-order.md](../phase-8-order.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [phase-9-review-hardening.md](../phase-9-review-hardening.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [rec-improvement-plan.md](../rec-improvement-plan.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [restore-seed-data.md](../restore-seed-data.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [scripts/crawled_data/QA-REPORT.md](../scripts/crawled_data/QA-REPORT.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |
| [ux-bugfix-round-2.md](../ux-bugfix-round-2.md) | HISTORY | Banner lịch sử + so nội dung với HEAD; giữ test/hash/contract theo thời điểm |

## 7. Tài liệu mới

| Tệp | Mục đích |
|---|---|
| [current-system.md](current-system.md) | As-built chức năng/luồng/giới hạn dễ đọc, trỏ source |
| [api/01-current-api.md](api/01-current-api.md) | Ma trận 86 method/URL/security/source; thay danh mục dự kiến |
| [docs-system-sync.md](../docs-system-sync.md) | Plan kiểm tra 6 bước và kết quả đóng lượt docs |
| [08-checkout-compensation-flow.puml](diagrams/sequence/08-checkout-compensation-flow.puml) | NEW — source: OrderCheckoutService/OrderCompensationService/PaymentCreationService/PaymentReconciler; REQUIRES_NEW, release/revertUsage/restore, rollback và payment-status gap; syntax/render đạt |
| [04-inventory-reservation-state.puml](diagrams/state/04-inventory-reservation-state.puml) | NEW — source: Inventory/InventoryService/InventoryRepository + OrderService/Expiration; Q/R/A, reserve/release/consume tại DELIVERED, row lock/@Version/expectedVersion; syntax/render đạt |

## 8. Bổ sung compensation và inventory lifecycle — 17/10/2026

Hai sơ đồ mới là mô tả **as-built**, không phải thiết kế thay đổi code. Các giả định trong yêu cầu được đối chiếu lại:

| Điểm cần làm rõ | Code thực tế và nguồn |
|---|---|
| Trừ kho khi thanh toán? | Không. [OrderService:141](../backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderService.java#L141) gọi consumeReservedAll khi DELIVERED; paymentCompleted chỉ cập nhật payment/order, giữ hold |
| Compensation có FAILED ngay? | [OrderCompensationService:40](../backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderCompensationService.java#L40) REQUIRES_NEW, guard Order=PENDING, CANCELLED/release/revertUsage/restore cart; không gọi markPaymentFailed. Không vẽ thêm bước chưa tồn tại |
| Khi nào attempt FAILED? | [PaymentReconciler](../backend/src/main/java/com/conglapdev/fashionecommerce/payment/service/PaymentReconciler.java) cleanup PENDING attempt của CANCELLED order trước kiểm flag query/reconciliation; failCancelled không sửa orders.payment_status. Khác đường query FAILED -> OrderService.paymentFailed |
| Reactivate coupon? | [PromotionService.revertUsage](../backend/src/main/java/com/conglapdev/fashionecommerce/promotion/service/PromotionService.java) lock coupon và giảm used_count, không bật is_active/gia hạn/khôi phục coupon đã xóa |
| AVAILABLE/RESERVED/COMMITTED/RELEASED là enum? | Không, là mô hình logic của n đơn vị; [Inventory](../backend/src/main/java/com/conglapdev/fashionecommerce/inventory/entity/Inventory.java) chỉ lưu quantity/reserved_quantity/version; nhiều hold cùng tồn tại trên một variant |
| Optimistic là cơ chế chính? | Không. [InventoryService](../backend/src/main/java/com/conglapdev/fashionecommerce/inventory/service/InventoryService.java) dùng PESSIMISTIC_WRITE qua repository, gộp/sort và validate batch. @Version là lớp bổ sung; Admin so expectedVersion, mismatch trả409 INVENTORY_VERSION_CONFLICT |
| Payment FAILED là terminal tuyệt đối? | Không. PaymentTransaction.succeed chỉ no-op khi đã SUCCESS; callback thành công muộn có thể FAILED→SUCCESS. Sửa đồng bộ 02-payment-state và nhãn participant compensation trong 03-checkout-flow để không mâu thuẫn sơ đồ mới |

Đã cập nhật README sequence/state và phần commerce trong current-system. Chỉ bổ sung/sửa tài liệu; không chạy mutation API, không test failure bằng dữ liệu thật, không sửa code/migration và không commit/push.

Không chuyển trạng thái phase, không sửa memory agent và không tạo commit. Các thay đổi đang ở working tree nhánh feature/docs-system-sync để người dùng duyệt.

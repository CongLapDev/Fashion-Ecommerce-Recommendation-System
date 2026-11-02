# Rà soát và đồng bộ sơ đồ hệ thống — 22–23/10/2026

## Kết quả và phạm vi

Bắt đầu22/10, hoàn tất23/10/2026 (qua nửa đêm giờ Việt Nam), source `feature/phase-11-admin-dashboard` tại HEAD `614616f`. Quét mã Java/TypeScript, controllers/services/domain/config, migrations, tài liệu và toàn bộ sơ đồ nguồn dự án. Loại dependency/generated dirs, agent skills, local fixtures, backups và binary Word/ảnh khỏi kiểm kê sơ đồ. Không tuyên bố đọc từng byte asset hoặc tái nghiệm thu runtime toàn bộ phase.

**26 sơ đồ ban đầu → 42 sơ đồ nguồn/SVG hiện hành**, thêm16. Đối chiếu PostgreSQL local bằng transaction READ ONLY:36 bảng nghiệp vụ,295 cột,6 view,123 index; FlywayV1–V22 thành công. Không đọc/xuất dòng thông tin khách hàng, không sửa DB/migration/source ứng dụng. Phase11 vẫn đang nghiệm thu/tối ưu; không đóng task, merge hoặc deploy.

[Danh mục để xem hình](../diagrams/README.md), [dictionary và view/index](../detailed_design.md), [source manifest](evidence/system-diagrams-20261022/source-audit.json), [metadata](evidence/system-diagrams-20261022/schema.json).

## Sai lệch đã sửa

| Nhóm | Trước | Sau khi đối chiếu source |
|---|---|---|
| Context/use case | Admin dashboard/users/recompute UI/CTR bị ghi chưa có | Ghi đúng UI/API hiện hành; notification center/push vẫn chưa có |
| ERD/dictionary | V18,31 bảng/245 cột | V22,36 bảng/295 cột/6 view/123 index; ERD đầy đủ và Phase11 riêng; FK/cardinality từ metadata và unique indexes |
| Return | Thiếu hồ sơ/trạng thái/approval transaction/UI | Thêm sequence/activity/state/class; eligibility7 ngày, duplicate/version/receipt/rollback; quantity tăng, reserved giữ, coupon giảm một lần, PAID giữ nguyên |
| Security | Chưa mô tả revoke access tức thời và serialize Admin | Ban/restore/state/class/sequence theo decoder/validator/DB version, lock ROLE_ADMIN, không nâng INACTIVE; legacy restore INACTIVE |
| Recommendation | Chưa phân biệt freshness60s/batch6h; không có telemetry trong hình | RAM sweeper opt-in, compute/serving/class riêng; HMAC/audience/viewport/implicit click/cohort/coverage, telemetry không feed scoring |
| Reporting | Chưa có ownership/finance sequence | SALE/RETURN kỳ riêng, tiền hàng không ship, CSV/window/asOf, operations COD PENDING/stock links/growth; asOf không giả time-travel |
| Payment | Activity coi mọi terminal attempt là no-op | FAILED vẫn nhận late SUCCESS; không downgrade SUCCESS; CANCELLED có manual REFUNDED marker, không gọi refund gateway |
| Deployment | Ghi chắc chắn chưa có Dockerfile | Local topology tách draft production files; không biến draft thành bằng chứng deploy |
| Analysis coverage | Chưa có class và DFD | 3 sơ đồ lớp chính, DFD context + level1; không giả class diagram là toàn bộ entity hoặc DFD là import graph |

## Độ phủ từng sơ đồ

Các nhóm nguồn bên dưới trỏ vào file code/migration thật trong source manifest, có hash SHA-256 và đồ thị import. “Giữ” nghĩa đã đối chiếu và không cần thay nguồn; không có nghĩa bỏ qua.

| Sơ đồ | Xử lý | Nhóm nguồn đối chiếu |
|---|---|---|
| [activity/01-order-fulfillment.puml](../diagrams/activity/01-order-fulfillment.puml) | Cập nhật | order, return |
| [activity/02-payment-webhook-reconciliation.puml](../diagrams/activity/02-payment-webhook-reconciliation.puml) | Cập nhật | payment |
| [activity/03-simple-order-return.puml](../diagrams/activity/03-simple-order-return.puml) | Bổ sung | return |
| [activity/04-recommendation-exposure.puml](../diagrams/activity/04-recommendation-exposure.puml) | Bổ sung | telemetry |
| [architecture/01-system-context.puml](../diagrams/architecture/01-system-context.puml) | Cập nhật | context, return, dashboard, telemetry |
| [architecture/02-high-level-architecture.puml](../diagrams/architecture/02-high-level-architecture.puml) | Cập nhật | modules, context |
| [architecture/03-modular-monolith.puml](../diagrams/architecture/03-modular-monolith.puml) | Cập nhật | modules |
| [architecture/04-erd.puml](../diagrams/architecture/04-erd.puml) | Cập nhật | schema |
| [architecture/05-deployment.puml](../diagrams/architecture/05-deployment.puml) | Cập nhật | deployment |
| [architecture/06-security-flow.puml](../diagrams/architecture/06-security-flow.puml) | Cập nhật | auth |
| [architecture/07-recommendation-data-flow.puml](../diagrams/architecture/07-recommendation-data-flow.puml) | Cập nhật | recommendation, telemetry |
| [architecture/08-admin-reporting-data-flow.puml](../diagrams/architecture/08-admin-reporting-data-flow.puml) | Bổ sung | dashboard, telemetry |
| [architecture/09-phase11-erd.puml](../diagrams/architecture/09-phase11-erd.puml) | Bổ sung | schema |
| [class/01-commerce-return-domain.puml](../diagrams/class/01-commerce-return-domain.puml) | Bổ sung | return, order, inventory |
| [class/02-user-session-security.puml](../diagrams/class/02-user-session-security.puml) | Bổ sung | auth |
| [class/03-recommendation-pipeline.puml](../diagrams/class/03-recommendation-pipeline.puml) | Bổ sung | recommendation, telemetry |
| [data-flow/01-system-context-dfd.puml](../diagrams/data-flow/01-system-context-dfd.puml) | Bổ sung | context, auth, order, return, dashboard, telemetry |
| [data-flow/02-system-level1-dfd.puml](../diagrams/data-flow/02-system-level1-dfd.puml) | Bổ sung | context, auth, order, return, dashboard, telemetry |
| [sequence/01-login-flow.puml](../diagrams/sequence/01-login-flow.puml) | Cập nhật | auth |
| [sequence/02-add-to-cart-flow.puml](../diagrams/sequence/02-add-to-cart-flow.puml) | Giữ: đã đối chiếu | cart |
| [sequence/03-checkout-flow.puml](../diagrams/sequence/03-checkout-flow.puml) | Cập nhật | order, payment |
| [sequence/04-cancel-order-flow.puml](../diagrams/sequence/04-cancel-order-flow.puml) | Giữ: đã đối chiếu | order |
| [sequence/05-recommendation-flow.puml](../diagrams/sequence/05-recommendation-flow.puml) | Cập nhật | recommendation |
| [sequence/06-review-moderation-flow.puml](../diagrams/sequence/06-review-moderation-flow.puml) | Cập nhật | review |
| [sequence/07-email-verification-flow.puml](../diagrams/sequence/07-email-verification-flow.puml) | Giữ: đã đối chiếu | auth |
| [sequence/08-checkout-compensation-flow.puml](../diagrams/sequence/08-checkout-compensation-flow.puml) | Giữ: đã đối chiếu | order, payment |
| [sequence/09-order-return-flow.puml](../diagrams/sequence/09-order-return-flow.puml) | Bổ sung | return |
| [sequence/10-admin-user-status-flow.puml](../diagrams/sequence/10-admin-user-status-flow.puml) | Bổ sung | auth |
| [sequence/11-dashboard-reporting-flow.puml](../diagrams/sequence/11-dashboard-reporting-flow.puml) | Bổ sung | dashboard |
| [sequence/12-telemetry-metrics-flow.puml](../diagrams/sequence/12-telemetry-metrics-flow.puml) | Bổ sung | telemetry |
| [sequence/13-freshness-recompute-flow.puml](../diagrams/sequence/13-freshness-recompute-flow.puml) | Bổ sung | recommendation |
| [state/01-order-state.puml](../diagrams/state/01-order-state.puml) | Cập nhật | order, return |
| [state/02-payment-state.puml](../diagrams/state/02-payment-state.puml) | Giữ: đã đối chiếu | payment |
| [state/03-review-state.puml](../diagrams/state/03-review-state.puml) | Cập nhật | review |
| [state/04-inventory-reservation-state.puml](../diagrams/state/04-inventory-reservation-state.puml) | Cập nhật | inventory, return |
| [state/05-order-return-state.puml](../diagrams/state/05-order-return-state.puml) | Bổ sung | return |
| [state/06-user-account-state.puml](../diagrams/state/06-user-account-state.puml) | Bổ sung | auth |
| [use-case/01-system-overview.puml](../diagrams/use-case/01-system-overview.puml) | Cập nhật | context, auth, order, return, dashboard, telemetry |
| [use-case/02-guest-use-cases.puml](../diagrams/use-case/02-guest-use-cases.puml) | Giữ: đã đối chiếu | context, auth, order, return, dashboard, telemetry |
| [use-case/03-customer-use-cases.puml](../diagrams/use-case/03-customer-use-cases.puml) | Cập nhật | context, auth, order, return, dashboard, telemetry |
| [use-case/04-admin-use-cases.puml](../diagrams/use-case/04-admin-use-cases.puml) | Cập nhật | context, auth, order, return, dashboard, telemetry |
| [use-case/05-external-systems.puml](../diagrams/use-case/05-external-systems.puml) | Giữ: đã đối chiếu | context, auth, order, return, dashboard, telemetry |

Tổng xử lý: Cập nhật: 19, Bổ sung: 16, Giữ: đã đối chiếu: 7.

## Sơ đồ nhúng và tài liệu lịch sử

Quét tìm mọi fenced PlantUML/Mermaid ngoài thư mục generated/dependency/agent/local:12 block PlantUML trong PLAN-fashion-ecommerce/implementation_plan là kế hoạch cũ;3 Mermaid trong báo cáo tiến độ16/10 là bằng chứng lịch sử. Giữ nguyên nội dung lịch sử, gắn banner dẫn về canonical catalog ở hai plan. Mermaid trong requirement02 là contract hiện hành, đã sửa mô tả eligibility/polling/approval atomic/PAID và dẫn sang PlantUML activity tương ứng. Không tuyên bố các Mermaid lịch sử đã được render lại bằng PlantUML.

Đồng bộ docs README/root README, context/components/modules/security/recommendation, database domain/logical/physical, detailed design và phạm vi/use case. Audit17/10 được ghi rõ lịch sử; không sửa số test/commit trong acceptance cũ. Giữ nguyên application-prod.yml, deployment MD, infrastructure README và các file production/logo đã có trước lượt này.

## Kiểm chứng

**Kết quả cuối: PASS — 42/42 SVG render/XML hợp lệ, hash trùng nguồn; 499 liên kết local không hỏng; whitespace sạch; không có diff Java/TypeScript hoặc migration.** Source manifest ghi hash 381 file tham chiếu và phân loại 16 block sơ đồ nhúng. Các file triển khai có sẵn trước task được bảo toàn.

1. Render toàn bộ42 PlantUML bằng Java21 + PlantUML1.2025.2 + bundled Graphviz2.44.1, UTF-8 → SVG. [Manifest kết quả và source hashes](evidence/system-diagrams-20261022/render-validation.json). Có bản PNG kiểm tra bố cục cho return sequence, user class, Phase11 ERD và DFD mức1; SVG là artifact giao trong repo.
2. So schema:36 bảng/295 cột/6 view/123 index; kiểu có length/precision qua format_type; không dựng FK giả từ tên cột. Import scan xác nhận12 package nghiệp vụ + admin aggregation + shared, Auth↔User còn vòng, Order→User còn direct access.
3. Kiểm tra link tài liệu mới/sửa, source references và whitespace; kết quả lưu [document-validation](evidence/system-diagrams-20261022/document-validation.json). Không chạy Maven/npm regression vì thay đổi chỉ là tài liệu/sơ đồ; kết quả kinh doanh/runtime11F trước đây không được tính là test mới của lượt này.

Lệnh render có thể chạy lại từ PowerShell (JAR local nằm trong backups, không commit binary):

```powershell
$diagramFiles = @(Get-ChildItem docs/diagrams -Recurse -Filter *.puml)
foreach ($diagramFile in $diagramFiles) {
    $relativeDir = $diagramFile.DirectoryName.Substring((Resolve-Path docs/diagrams).Path.Length).TrimStart('\')
    $outputDir = Join-Path (Join-Path (Get-Location) 'docs/diagrams/rendered') $relativeDir
    New-Item -ItemType Directory -Force $outputDir | Out-Null
    java -DPLANTUML_LIMIT_SIZE=16384 -jar backups/docs-sync-20261017/plantuml.jar -charset UTF-8 -tsvg -o $outputDir $diagramFile.FullName
    if ($LASTEXITCODE -ne 0) { throw "Render failed: $($diagramFile.Name)" }
}
git diff --check
```

## Giới hạn được giữ trung thực

Sơ đồ mô hình hóa theo source, không chứng minh provider/browser/production chạy lại. Redis lease chưa có đầy đủ renewal/fencing; dirty RAM mất khi restart; afterCommit không có outbox. Compensation có khoảng hở orders.payment_status PENDING; coupon revert không reactivate. Return không tự chuyển tiền. Ban không có UI cấp role. Dashboard/CTR không phải đánh giá causal uplift. Không thay business code để làm hình có vẻ hoàn hảo hơn implementation.

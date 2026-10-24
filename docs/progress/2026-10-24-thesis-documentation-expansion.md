# Bổ sung tài liệu và sơ đồ phục vụ đồ án — 24/10/2026

Mốc ứng dụng `d123adf97a164bb2c01553a1813f64fce2bdf1c8`, nhánh `feature/admin-catalog-refactor`. Người dùng yêu cầu mở rộng docs/diagram dựa code, không commit/push. Không sửa source backend/frontend, config hoặc migration; không đọc/ghi dữ liệu nghiệp vụ hay dùng credentials/provider trong lượt này.

## 1. Phạm vi bàn giao

| Nhóm | Nội dung |
|---|---|
| Yêu cầu |35 use case có tiền/hậu điều kiện, luồng chính/ngoại lệ, nguồn/test; RTM35 FR;16 NFR có cơ chế và giới hạn |
| Kiến trúc | Transaction/lock/atomicity, STRIDE/security, lifecycle/TTL/retention, event bindings/retry/delivery |
| Sử dụng | Customer, Admin, demo/xử lý lỗi;32 route và screen behavior |
| Vận hành | Startup, incidents, backup/restore, migration/rollback; không có destructive action đã chạy |
| Luận văn | Bài toán/phương pháp, protocol đánh giá gợi ý,42 câu hỏi phản biện, kết quả/giới hạn/roadmap, references/glossary |
| Hình |34 source mới, tổng82 source và82 SVG; render lại cả nguồn Catalog trước đây chưa có SVG |
| Tra cứu | Root/docs/thesis/diagram indexes; bản đồ34 hình và cách chọn hình cho chương/phụ lục |

[Bắt đầu đọc](../thesis/README.md), [index hình](../diagrams/README.md), [bản đồ phản biện](../diagrams/defense/README.md).

## 2. Danh sách file theo nhóm

- `docs/requirements/07-use-case-catalog.md`, `08-traceability-matrix.md`, `09-nonfunctional-requirements.md`.
- `docs/architecture/10-transaction-consistency-and-locking.md`, `11-security-threat-model.md`, `12-data-lifecycle-and-retention.md`, `13-event-catalog-and-delivery.md`.
- `docs/thesis/README.md` và các mục01–05; `docs/user-guide/01-customer-guide.md`, `02-admin-guide.md`, `03-demo-and-troubleshooting.md`.
- `docs/design/01-screen-behavior-catalog.md`, `docs/deployment/operations-runbook.md`.
-34 `.puml` ở analysis/architecture/class/data-flow/sequence/activity/state/timing/ui/object; danh sách từng hình ở defense index.82 `.svg` có mapping và hash trong manifest bằng chứng.
- Đồng bộ `README.md`, `docs/README.md`, `docs/current-system.md`, `docs/requirements/01-project-overview.md`, banner audit lịch sử và diagram indexes.
- Plan làm việc `docs-completion-and-defense.md`; evidence tại `docs/progress/evidence/thesis-docs-20261024/`.

`docs/testing/01-comprehensive-testing-report.md` và thay đổi index tương ứng đã tồn tại từ yêu cầu trước khi bắt đầu lượt này; giữ nguyên báo cáo, dùng làm nguồn. Không tự coi file đó là kết quả chạy test mới24/10.

## 3. Đối chiếu quan trọng từ source

- Reset/change password chỉ revoke refresh, chưa tăng securityVersion; ban tăng version và revoke refresh. Không mô tả hai đường tương đương.
- Payment core và provider attempt chia transaction; một provider HTTP vẫn chạy khi giữ Order lock trong requestProvider transaction.
- afterCommit có retry nhưng chưa outbox; email/notification chưa có inbox/dedup cho mọi replay. Retry queue TTL có khai báo, không suy ra tự động được dùng.
- Return chỉ restock quantity, giữ reserved và payment PAID; coupon receipt giảm usage một lần. APPROVED không là xác nhận chuyển tiền.
- Sweeper chỉ duyệt dirty RAM và có lastDirtyAt/cooldown; có đọc snapshot ở khởi tạo/onComputed. Không nói toàn tracker không đọc DB.
- Cấu hình scheduler/freshness mặc địnhfalse;60s không thay batch6h hoặc là latency engine.
- Spec temporal cutoff và history query có khác biệt biên `<`/`<=`; đánh giá offline cần harness thống nhất, không bịa kết quả ranking.

## 4. Kiểm chứng tài liệu

Quy trình dùng PlantUML1.2025.2 với Java, `-checkonly -charset UTF-8`, sau đó `-tsvg` theo từng thư mục và đối soát một-một source/SVG. Mỗi file phải parse XML, có SVG và không là ảnh syntax-error. Kiểm đường dẫn nội bộ, explicit anchors, nguồn class/test trong các docs mới; kiểm số UC/FR/routes và phạm vi Git.

Kết quả chi tiết/hash nằm trong [validation.json](evidence/thesis-docs-20261024/validation.json). Các bản preview QA lưu local ignored, không là ảnh chụp runtime. File tool tạm ở backups ignored, không đóng gói credentials hoặc log ứng dụng.

| Kiểm tra cuối | Kết quả |
|---|---|
| PlantUML syntax và render |82/82 nguồn,11 nhóm, exit0 |
| Đối soát SVG/XML |82/82 hợp lệ, một nguồn/một hình, có SHA256 |
| Liên kết local trong docs thay đổi/mới | Không còn đường dẫn thiếu hoặc anchor không khớp; số link cụ thể trong manifest |
| Danh mục |35 UC anchor,35 FR,32 route cụ thể |
| QA trực quan | Xem5 PNG render từ nguồn: trust boundary, refresh, async delivery, timing, object money example; chữ tiếng Việt và bố cục đọc được |
| Whitespace và scope Git | `git diff --check` đạt; không đổi backend/frontend; index staging không có file |

Chrome preview thử riêng bị timeout nên chuyển sang PNG do PlantUML render để kiểm hình; không tính lần thử đó là browser business smoke. SVG là artifact bàn giao, PNG preview chỉ nằm trong backups ignored.

Command mẫu để kiểm/render lại khi có PlantUML JAR local (JAR/tool tạm không nằm trong gói docs):

```powershell
# Tại repo root; thay đường dẫn JAR theo máy
$diagramJar = 'backups/docs-sync-20261017/plantuml.jar'
java -jar $diagramJar -checkonly -charset UTF-8 docs/diagrams/sequence
java -jar $diagramJar -tsvg -charset UTF-8 -o D:/hcl-fashion-ecommerce/docs/diagrams/rendered/sequence docs/diagrams/sequence
git diff --check
```

Áp dụng tương tự cho11 nhóm trong index. Kiểm syntax và render riêng, kiểm exit code từng lệnh; không ghi đè bằng ảnh syntax-error. Manifest ghi hash source/SVG để kiểm đồng bộ; kết quả runtime không được suy ra từ các lệnh này.

Đợt này không chạy `mvn clean verify`, frontend suite, browser business smoke, query DB hoặc provider: không có thay đổi ứng dụng. Kết quả runtime trước đó giữ nguyên ngày/profile ở [test report](../testing/01-comprehensive-testing-report.md), không đổi thành PASS hiện tại.

## 5. Giới hạn và trạng thái

48 sơ đồ cũ kế thừa audit22–23/10,34 hình mới đối chiếu những đường source liên quan24/10; render toàn bộ không là tái audit từng entity/API của cả repo. Schema36 bảng/295 cột/6view/V22 dùng metadata22/10, không query DB mới.

Deployment Azure/Vercel, restore drill và protocol đánh giá có nhãn chuẩn bị/đề xuất. Auth/freshness state là mô hình hành vi; object tiền hàng là dữ liệu giả định. Chưa có causal uplift, benchmark production, audit accessibility toàn diện hoặc chứng cứ restore mới.

Đã đủ nhóm nội dung để viết báo cáo; không thêm hình trùng chỉ để tăng số trang. Nghiệm thu/đóng task sản phẩm vẫn do người dùng quyết định. **Không commit hoặc push trong lượt này.**

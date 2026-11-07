# Đồng bộ docs và sơ đồ Cart upgrade — 05/11/2026

Đối chiếu source commit `5548359` trên `feature/cart-recommendation-upgrade`. Working tree ban đầu sạch. Người dùng yêu cầu kiểm tra/cập nhật docs và sơ đồ sau review; lượt này không triển khai optional EntityGraph, không đổi code ứng dụng/test/schema/config, không chạy migration hoặc ghi DB. Chưa commit/push/merge/deploy.

## Các điểm đã chỉnh

- API request: guestVariantIds<=100 context; guestExclusionVariantIds<=1000 full membership, phải superset khi có dữ liệu. Absent/null/empty exclusion fallback về context. Account lấy JWT cart, không tin guest arrays; không cắt full exclusion theo context limit.
- Normalize: union các context candidates được dedup và normalize trong **tập augment**; putIfAbsent giữ pool score gốc. Session multiplier/diversity không bảo đảm calibration. Bỏ lập luận chưa có bằng chứng về “flatten phần lớn baseline” hoặc tránh một DB round-trip cụ thể. Không thay thuật toán.
- Lock: findForMutation cố ý không EntityGraph; parent lock trước items trong service @Transactional. Không dựa vào OSIV, không đồng nhất với query checkout. Giữ bằng chứng race lịch sử và không tuyên bố test mới.
- UI/state: shared CartProvider, explicit variants/quantity, actual accepted quantity, confirmation độc lập với rec, header đi /cart, Guest v2/v3 và merge max/skipped; không drawer/toast/flight.
- Serving: context100, augmentation40, full exclusions, interleave/diversity, sales totalSold riêng và reconcile signed response. Guest giữ fallback/context; legacy HOME/PDP không đổi.
- History/telemetry: local-first đúng namespace/TTL, JWT VIEW-only query trước group/limit, auth restore/logout, không replay VIEW; Customer-only signed exposure, mọi modal/overflow suspend/reset, history không vào CTR.

## Sơ đồ

Thêm3 sequence: [27 cart/sales](../diagrams/sequence/27-cart-recommendation-serving.puml), [28 history](../diagrams/sequence/28-recently-viewed-history.puml), [29 cart locking](../diagrams/sequence/29-cart-mutation-locking.puml), có SVG tương ứng tại [index](../diagrams/README.md).

Cập nhật14 hình: sequence02/12/20/24; architecture07/14; class03/06; activity04/06; use-case02/03; UI01; timing01. Các source còn lại giữ snapshot và nhãn lịch sử. Tổng85 source/85 SVG; ERD V22 không được đổi nhãn thành metadata V24 chưa query. Main docs/API/architecture/spec/use case/RTM/sitemap/customer guide/thesis evaluation được nối về contract mới; các báo cáo test và kế hoạch gốc giữ nguyên ngày/phạm vi.

## Kiểm chứng tài liệu

PlantUML jar có sẵn trong backups/docs-sync-20261017, version1.2025.2; Java/Graphviz local. Kiểm cú pháp toàn bộ85 nguồn và render17 hình thay đổi sang SVG; đối chiếu source/SVG, XML, index/link và phạm vi Git trước bàn giao. [Kết quả máy đọc](evidence/cart-upgrade-docs-sync/validation.json) chứa hash các source/render đã cập nhật. Render thành công chỉ chứng minh cú pháp/đầu ra, không chứng minh runtime hay chất lượng recommendation.

Lệnh từ repository root (PowerShell):

Kết quả cuối:85/85 source kiểm cú pháp exit0,17 SVG thay đổi render exit0,85/85 SVG parse XML hợp lệ và có source tương ứng;1.104 local link targets trong docs thay đổi không thiếu file, git diff --check exit0. Có61 file thay đổi đều trong docs (gồm source/SVG/index/báo cáo); backend/frontend/scripts/.env không thay đổi. Preview SVG27/29/architecture14 đã được mở kiểm tra; architecture14 đổi bố cục dọc để dễ đọc hơn. Chi tiết/hash tại JSON phía trên.

```powershell
$diagramPaths = @(Get-ChildItem docs/diagrams -Recurse -Filter *.puml -File | ForEach-Object FullName)
java -jar backups/docs-sync-20261017/plantuml.jar -checkonly -charset UTF-8 @diagramPaths
# Render source đã đổi; outputDirectory là đường dẫn tuyệt đối tới rendered/<category>
java '-DPLANTUML_LIMIT_SIZE=16384' -jar backups/docs-sync-20261017/plantuml.jar -tsvg -charset UTF-8 -o $outputDirectory $diagramPath
git diff --check
```

Không chạy lại Maven/npm/browser vì chỉ sửa docs và sơ đồ. Kết quả260 frontend, backend518 reported/7 skip và targeted13 của [bàn giao triển khai](2026-11-05-cart-recommendation-upgrade.md) là bằng chứng lịch sử, không gắn lại thành kết quả lượt docs. Không kiểm Azure/Vercel/provider hoặc DB hiện tại; không suy deployment từ commit hay source migration.

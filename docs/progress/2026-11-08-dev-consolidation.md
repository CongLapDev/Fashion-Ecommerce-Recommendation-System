# Kiểm chứng trước khi hợp nhất vào dev — 08/11/2026

Theo yêu cầu push/merge toàn bộ công việc hiện có vào dev, sau đó dọn nhánh để giữ dev và master. Nhánh nguồn feature/recommendation-freshness đã chứa cart upgrade tại cfd1935 và freshness tại79943c5; bổ sung các thay đổi logo và tài liệu đang có trong working tree bằng commit riêng. Không đưa .env, credential, log hoặc file khóa Word vào commit. Không hợp nhất thay đổi mới vào master trong lượt này.

## Các nhóm bàn giao

- Cart/recommendation upgrade và cập nhật freshness đã commit trước đó.
- BrandLogo, logo/favicon dùng chung ở storefront, auth, account và admin; cập nhật CSS/layout và DESIGN.md theo thay đổi có sẵn.
- Hiệu chỉnh phân rã chức năng, tài liệu đối chiếu06/11, hai bản Word tổng hợp85 hình và hai công cụ xuất/kiểm tra Word. Hai Word là snapshot tài liệu đã soạn trước đó; lượt này kiểm ZIP/XML và số SVG nhúng, không tái xuất hoặc cam kết đã đồng bộ các hình freshness mới vào Word.

## Kiểm tra mới trước khi commit phần còn lại

| Hạng mục | Kết quả |
|---|---|
| Frontend npm run test |39 test files,260 tests passed, exit0 |
| Frontend npm run lint | exit0 |
| Frontend npm run build | TypeScript/Vite build thành công, exit0 |
| Hai công cụ Python | AST parse thành công |
| Năm ảnh brand | Pillow verify thành công |
| Hai Word | ZIP integrity và XML/rels hợp lệ; mỗi file85 SVG nhúng |
| Phân rã chức năng | PlantUML checkonly exit0; SVG XML hợp lệ |
| Freshness backend |38 hash trong manifest vẫn khớp; không có thay đổi backend sau gate |

Kết quả backend được giữ từ lượt kiểm chứng ngay trước đó trong cùng phiên: full suite build cô lập529 tests,521 passed,8 skipped,0 failure/error; HTTP freshness và timing giỏ chạy riêng thành công. Không chạy lại backend chỉ để lặp gate khi source chưa đổi. Chi tiết và giới hạn tại [báo cáo freshness](2026-11-08-recommendation-freshness.md).

Không có browser smoke mới cho logo trong lượt Git này; kiểm tra frontend ở trên không được xem là bằng chứng nghiệm thu giao diện thực tế. Các thao tác triển khai Azure và kiểm tra tải VM không thuộc lượt này.

Trước khi xóa mỗi nhánh feature cần xác nhận tip đã nằm trong dev đã push. Cập nhật local master bằng fast-forward theo origin/master; giữ nguyên remote master. Bàn giao cuối ghi hash dev, trạng thái đồng bộ remote và các nhánh còn lại.

# Phân rã và truy vết — cập nhật 06/11/2026

Bộ dùng cho báo cáo hiện tại nằm ở [Chương 2 Draw.io](../chapter-2/README.md), gồm đúng một phân rã tổng quát và hai phân hệ, không chia A4. Các bản thử bên dưới được giữ để tham khảo.

## Bản thử Draw.io — 08/11/2026

[Mở bộ ba trang Draw.io](drawio/00-functional-decomposition.drawio): tổng quát, chi tiết khối người dùng và chi tiết khối quản trị. Các bản thử dùng cùng cây hai khối/12 nhóm nghiệp vụ; mỗi khối có 34 nút chức năng chi tiết. Đường nối biểu diễn quan hệ phân cấp, không có mũi tên chỉ trình tự. Chưa thay thế bộ PlantUML và bản Word trước đó.

| Bản thử | Tệp chỉnh sửa riêng | Hình xem trước |
|---|---|---|
| Phân rã tổng quát | [Draw.io](drawio/01-functional-overview.drawio) | [SVG](../rendered/analysis/drawio/01-functional-overview.svg) |
| Chi tiết khối người dùng | [Draw.io](drawio/02-functional-storefront.drawio) | [SVG](../rendered/analysis/drawio/02-functional-storefront.svg) |
| Chi tiết khối quản trị | [Draw.io](drawio/03-functional-admin.drawio) | [SVG](../rendered/analysis/drawio/03-functional-admin.svg) |

Mỗi SVG cũng nhúng dữ liệu Draw.io chỉnh sửa được. Mở tệp `.drawio` bằng app.diagrams.net hoặc tiện ích Draw.io; chọn trang ở thanh trang của trình biên tập.

### Bản dành cho báo cáo và in A4

[Mở bản A4 ngang, 5 trang](drawio/00-functional-decomposition-A4.drawio): tổng quát; người dùng 1.1–1.3; người dùng 1.4–1.6; quản trị viên 2.1–2.3; quản trị viên 2.4–2.6. Mỗi trang chi tiết chỉ có ba nhóm nghiệp vụ để giảm việc thu nhỏ chữ khi đưa vào báo cáo. Bộ ba trang phía trên giữ góc nhìn toàn cảnh.

Các bản vẽ đã bỏ tiêu đề, dòng phụ và chú thích trên hình; khối đầu chỉ giữ tên hệ thống, NGƯỜI DÙNG hoặc QUẢN TRỊ VIÊN. Nền khối đầu là xanh dương sáng, đậm hơn cấp dưới, tất cả chữ dùng màu tối. Đã thu gọn khoảng trắng và tăng độ rõ của nét hộp để hỗ trợ in đen trắng.

Quy trình bàn giao: chỉnh tệp `.drawio`, kiểm tra tại app.diagrams.net, rồi xuất SVG từng trang để chèn vào Word hoặc PDF để in. Các SVG trong thư mục là bản xem trước được tạo từ cùng dữ liệu hình học; bản xuất cuối ưu tiên lấy trực tiếp từ Draw.io. Xem [xuất SVG](https://www.drawio.com/docs/manual/export/export-to-svg/) và [xuất PDF](https://www.drawio.com/docs/manual/export/export-to-pdf/). Khi xuất PDF của bản A4, dùng All Pages, Page View, bỏ Grid và Shadow; đặt tên/chú thích hình trong báo cáo thay vì bên trong ảnh.

Hình xem trước A4: [người dùng 1.1–1.3](../rendered/analysis/drawio/04-functional-storefront-a4-1.svg), [người dùng 1.4–1.6](../rendered/analysis/drawio/05-functional-storefront-a4-2.svg), [quản trị viên 2.1–2.3](../rendered/analysis/drawio/06-functional-admin-a4-1.svg), [quản trị viên 2.4–2.6](../rendered/analysis/drawio/07-functional-admin-a4-2.svg).

## Bộ tài liệu hiện có

[Toàn bộ85 hình](../README.md) · [Bản đồ phản biện](../defense/README.md)

Nguồn PlantUML và SVG đồng bộ trong lượt docs. Xem index tổng để phân biệt hiện trạng, minh họa và đề xuất. Không phải runtime test mới.

Sơ đồ 01 phân rã theo chức năng, gồm 14 nhóm và các chức năng con được đánh số; nhãn dùng ngôn ngữ nghiệp vụ tiếng Việt. [Đối chiếu và giới hạn](../../progress/2026-11-06-functional-decomposition-correction.md). Sơ đồ 02 giữ nguyên snapshot trước đó.

| Nguồn | Hình | Nội dung |
|---|---|---|
| [01-functional-decomposition](01-functional-decomposition.puml) | [SVG](../rendered/analysis/01-functional-decomposition.svg) | Phân rã 14 nhóm chức năng bằng ngôn ngữ nghiệp vụ — 06/11/2026 |
| [02-requirements-test-traceability](02-requirements-test-traceability.puml) | [SVG](../rendered/analysis/02-requirements-test-traceability.svg) | Truy vết — ví dụ hoàn hàng; không phải kết quả PASS mới |

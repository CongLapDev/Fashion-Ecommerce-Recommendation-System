# Bộ báo cáo đặc tả và thiết kế hệ thống HCL Fashion

Ngày biên soạn: 08/11/2026. Báo cáo gồm 88 trang, 28 sơ đồ và 39 ca sử dụng.

## Tài liệu

- `Bao_cao_dac_ta_thiet_ke_HCL_Fashion_20261108.docx`: bản Word có mục lục, hình vector và mã sơ đồ đầy đủ.
- `Bao_cao_dac_ta_thiet_ke_HCL_Fashion.pdf`: bản đọc và in.
- `Bao_cao_dac_ta_va_thiet_ke_he_thong.md`: bản văn bản có thể biên tập.
- `so-do/`: 28 tệp PlantUML độc lập.
- `hinh-ve/`: 28 hình SVG có thể phóng to.
- `Tu_dien_du_lieu.md` và `.json`: danh mục 38 bảng và 309 thuộc tính.
- `Danh_muc_ca_su_dung.csv`: 39 ca sử dụng, mở được bằng ứng dụng bảng tính.

## Đối chiếu danh mục bắt buộc

| Nội dung | Vị trí |
|---|---|
| Ngữ cảnh hệ thống | Hình 01 |
| Phân rã chức năng hai khối | Hình 02–04 |
| Ca sử dụng tổng quan | Hình 05 |
| Danh mục ca sử dụng | Mục 1.4, tệp CSV |
| Ca sử dụng bốn phân hệ | Hình 06–09 |
| Hoạt động đặt hàng, thanh toán, xử lý đơn | Hình 10–12 |
| Tuần tự xác thực, đặt hàng, kết quả thanh toán | Hình 13–15 |
| Trạng thái đơn, thanh toán, trả hàng | Hình 16–18 |
| Cập nhật gợi ý theo hoạt động | Hình 19 |
| ERD có khóa và bội số | Hình 20–25 |
| Điều hướng hai khu vực | Hình 26–27 |
| Triển khai hệ thống | Hình 28 |

## Chỉnh sửa và kết xuất sơ đồ

Mở tệp `.puml` bằng công cụ hỗ trợ PlantUML. Có thể dùng tiện ích PlantUML trong Visual Studio Code hoặc chức năng PlantUML của công cụ vẽ tương thích. Cài Java và Graphviz nếu kết xuất cục bộ; bộ tài liệu được kiểm tra bằng PlantUML 1.2025.2. Tệp ngữ cảnh dùng khối `@startdot` để biểu diễn hình tròn và chữ nhật đúng quy ước, các cây chức năng dùng `@startwbs`; chúng đều được PlantUML kết xuất. Không cần tệp phụ thuộc ngoài. Mermaid Live Editor dành cho định dạng Mermaid, không dùng trực tiếp cho các tệp PlantUML này.

## Phạm vi trình bày

Nội dung học thuật sử dụng thuật ngữ nghiệp vụ, không có thông tin tài khoản hay dữ liệu vận hành thực tế. Thanh toán, đơn hàng và trả hàng được phân biệt. Các sơ đồ mô tả phạm vi chức năng và cấu trúc được khảo sát; trạng thái triển khai thực tế cần được kiểm tra riêng khi vận hành.

# Dựng bộ Draw.io cho Chương 2 — 08/11/2026

Đầu vào là mục lục Chương 2 do người dùng cung cấp và yêu cầu xuất bản cuối trực tiếp trên app.diagrams.net. Lượt này tạo bộ nguồn Draw.io mới, không cập nhật Word hoặc sửa ứng dụng.

## Đầu ra

- [Tệp tổng 34 trang](../diagrams/chapter-2/00-chuong-2-tat-ca.drawio).
- [Ma trận mục lục, tệp nguồn và hướng dẫn nhập/xuất](../diagrams/chapter-2/README.md).
- [Gói ZIP](../../deliverables/Chuong_2_Drawio_HCL_Fashion.zip).
- Bốn tệp theo nhóm 2.2–2.5, 34 tệp từng hình và 34 SVG có nhúng nguồn chỉnh sửa.

Phân bố: 1 ngữ cảnh + 3 phân rã + 5 Use Case + 3 hoạt động + 3 trình tự + 5 kiến trúc + 1 mô hình thực thể + 6 ERD + 1 lưu trữ hành vi + 6 gợi ý = 34. Các đề mục yêu cầu 2.1 dùng tài liệu/bảng; 2.4.3 dùng từ điển dữ liệu và CSV, không phát sinh hình cho nội dung mô tả bảng.

## Quyết định nội dung

- Cây phân rã gồm đúng tổng quát, phân hệ người dùng, phân hệ quản trị; không đưa các bản thử A4 vào bộ mới.
- Giữ mã UC theo `docs/requirements/07-use-case-catalog.md`; không kế thừa cách đánh 39 mã trong bộ báo cáo thử nghiệm. Bốn mục hỗ trợ UC21/22/34/35 nằm ở kiến trúc và gợi ý, không được biến thành mục tiêu người dùng mới.
- Kiến trúc nguyên khối theo module; không suy ra microservice từ các nhóm trách nhiệm. Luồng RabbitMQ thể hiện sau commit và retry/DLQ; không thêm outbox hoặc bảo đảm đúng một lần.
- Tách trạng thái thanh toán, đơn hàng và hồ sơ trả hàng; phê duyệt trả hàng không có bước chuyển tiền hoàn tự động.
- Dữ liệu bao quát 38 bảng, 309 cột, 52 FK theo V1–V24. Sáu góc nhìn ERD mô tả cùng cơ sở dữ liệu; các bảng tham chiếu rút gọn có trong góc nhìn sở hữu. Mỗi bảng Draw.io là nhóm chỉnh sửa được cùng các dòng thuộc tính.
- Gợi ý giữ năm trọng số 30/20/20/15/15, hệ số giá riêng; suy giảm dài hạn và phiên khác nhau. Tính nền/làm mới theo hành vi khác cập nhật đẩy trên giao diện.

## Kiểm tra

`python tools/build_chapter2_package.py` tích hợp và kiểm tra 891 đối tượng nút, 452 đường nối trong 34 bản nguồn: XML, ID, parent, đầu nối, kích thước nút/điểm nối trong canvas, nguồn nhúng SVG khớp Draw.io, mã ca sử dụng, liên kết tài liệu và ZIP. Kết quả [validation.json](../diagrams/chapter-2/validation.json) không có lỗi. Bộ mã nguồn từng nhóm nằm ở `backups/chapter2-drawio/`; thư viện đối tượng ở `tools/drawio_lib.py`.

Đã xem ảnh tổng hợp và các bản chi tiết; các nhóm kiến trúc/gợi ý, ERD và hoạt động có thêm kiểm tra đường nối không xuyên hộp khác. Đã thử một sơ đồ phân rã qua công cụ Draw.io kết nối. Chưa nhập/xuất cả 34 trang qua giao diện trình duyệt, nên không coi kiểm tra XML là bằng chứng xuất web thành công. Người dùng tự xuất bản cuối theo yêu cầu.

`git diff --check` đạt; đây là kiểm tra tài liệu, không phải lượt chạy kiểm thử ứng dụng, cơ sở dữ liệu hoặc nhà cung cấp thanh toán. Các thay đổi có sẵn và bộ nguồn cũ được giữ nguyên.

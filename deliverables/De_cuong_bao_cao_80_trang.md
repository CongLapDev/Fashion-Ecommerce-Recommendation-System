# Đề cương dự kiến báo cáo đồ án — 80 trang

**Đề tài:** Xây dựng nền tảng thương mại điện tử trên Web tích hợp cá nhân hóa người dùng và hệ thống gợi ý sản phẩm

> Phân bổ dưới đây tính cho khoảng 80 trang nội dung chính; bìa, lời cảm ơn, mục lục, danh mục hình/bảng, tài liệu tham khảo và phụ lục không tính vào 80 trang. Có thể điều chỉnh theo quy định chính thức của Khoa.

| Phần | Nội dung trọng tâm | Số trang dự kiến |
|---|---|---:|
| Chương 1. Tổng quan đề tài | Lý do chọn đề tài, bài toán, mục tiêu, đối tượng, phạm vi, phương pháp và bố cục báo cáo | 7 |
| Chương 2. Cơ sở lý thuyết và công nghệ | TMĐT và cá nhân hóa; REST; Modular Monolith; Spring Boot; React; PostgreSQL; Redis; RabbitMQ; JWT/OAuth2; Docker | 11 |
| Chương 3. Phân tích yêu cầu | Tác nhân, yêu cầu chức năng/phi chức năng, use case, quy tắc nghiệp vụ và các luồng chính | 12 |
| Chương 4. Thiết kế hệ thống | Kiến trúc, module, ERD và dữ liệu, API, bảo mật, sequence/state/activity diagram, sitemap, design system và wireframe | 18 |
| Chương 5. Xây dựng hệ thống | Môi trường, cấu trúc mã nguồn, các module chính, thuật toán gợi ý, cache/message queue, giao diện Customer/Admin và triển khai | 20 |
| Chương 6. Kiểm thử và đánh giá | Chiến lược kiểm thử, test case, kết quả unit/integration/E2E, bảo mật, hiệu năng, responsive/accessibility và hạn chế | 8 |
| Kết luận và hướng phát triển | Kết quả đạt được, đóng góp, hạn chế và hướng mở rộng | 4 |
| **Tổng nội dung chính** |  | **80** |

## Phương án cho phần thiết kế giao diện

Không mô tả sản phẩm là “clone” một website cụ thể. Báo cáo nên trình bày giao diện theo quy trình có căn cứ:

1. Khảo sát nhiều website thời trang để rút ra các mẫu tương tác phổ biến, không sao chép nguyên mẫu.
2. Xây dựng sitemap và user flow từ các use case đã chốt.
3. Xác lập design system riêng của HCL Fashion: màu sắc, kiểu chữ, khoảng cách, component và trạng thái.
4. Dựng wireframe/prototype cho các màn hình trọng tâm: trang chủ, danh sách sản phẩm, chi tiết sản phẩm, giỏ hàng, checkout, tài khoản và admin.
5. Hiện thực responsive trên desktop/mobile, bổ sung loading/empty/error states và kiểm tra accessibility.
6. Đưa vào báo cáo bảng đối chiếu “yêu cầu → quyết định thiết kế → màn hình minh họa” để chứng minh tính nhất quán.

Các ảnh chụp giao diện nên tập trung ở Chương 5; Chương 4 chỉ trình bày nguyên tắc, luồng, wireframe và quyết định thiết kế để tránh trùng lặp nội dung.

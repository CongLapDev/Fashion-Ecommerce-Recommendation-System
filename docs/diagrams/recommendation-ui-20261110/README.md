# 2.5–2.6. Gợi ý sản phẩm và phân luồng màn hình

[Bộ tổng hợp 4 trang](00-goi-y-va-phan-luong-man-hinh.drawio) · [Riêng mục 2.5](2.5-he-thong-goi-y.drawio) · [Một sơ đồ ba vai trò cho 2.6](2.6-phan-luong-man-hinh.drawio). Mở bằng File → Open from → Device trên Draw.io. Không xuất SVG/PNG/PDF.

| Mục | Trang | Nguồn |
|---|---|---|
| 2.5.2 | 2.5.2 · Xây dựng hồ sơ sở thích | [Draw.io](252-profile.drawio) |
| 2.5.5 | 2.5.5 · Quy trình gợi ý hai tầng | [Draw.io](255-pipeline.drawio) |
| 2.5.6 | 2.5.6 · Người dùng mới và khách | [Draw.io](256-cold-start.drawio) |
| 2.6 | 2.6 · Phân luồng màn hình thống nhất | [Draw.io](260-screen-overview.drawio) |

## Tài liệu đưa vào báo cáo

- [Thiết kế gợi ý 2.5.1–2.5.6, bảng và công thức](2.5-thiet-ke-he-thong-goi-y.md) · [CSV trọng số](2.5-trong-so.csv).
- [Thiết kế giao diện và hướng chọn ảnh thật](2.6-thiet-ke-giao-dien.md) · [CSV route](2.6-danh-muc-route.csv).

Phân luồng tổng thể tham khảo cách chia nhánh mua sắm/quản trị và tô màu theo ảnh người dùng cung cấp; nội dung màn hình đối chiếu App.tsx và component thực tế. Google là một phương thức đăng nhập; popup thêm giỏ, các trường checkout và lựa chọn COD/ZaloPay là thao tác/vùng UI, không phải route tự tạo. Nhóm điều hướng trung gian không có nghĩa có trang hoặc URL mới. Gợi ý Home/PDP/giỏ khác ngữ cảnh; bán chạy không bị đổi tên thành cá nhân hóa.

Canvas giữ nội dung và tên vùng; tên hình/caption đặt trong Word. Các file có đối tượng native và tuyến nối tách đoạn, có cầu vượt. Không sửa bộ 2.2–2.4 hoặc mã ứng dụng. Không chụp màn hình, không tạo giao diện giả và chưa kiểm tra import bằng giao diện web. Các kiểm tra hình học không thay đánh giá trực quan trên Draw.io.

[Kết quả](validation.json) · [Định tuyến XML](routing-validation.json) · [Nguồn và hash bảo vệ](source-evidence.json).

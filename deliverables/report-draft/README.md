# Nguồn bản nháp báo cáo Word

File bàn giao: [Bao_cao_do_an_HCL_Fashion_Ban_nhap.docx](../Bao_cao_do_an_HCL_Fashion_Ban_nhap.docx).

- `noi-dung-bao-cao.md`: nội dung ba chương, kết luận và tài liệu tham khảo.
- `report-diagrams.puml`: các sơ đồ rút gọn dành riêng cho bản Word; không thay bộ82 sơ đồ của hệ thống.
- `assets/`: hình đã render và ảnh giao diện nghiệm thu; đủ các ảnh được manuscript tham chiếu, không phụ thuộc thư mục backups local.
- `document-manifest.json`: nguồn/hashes ảnh, thông số định dạng và kết quả kiểm tra Word/PDF. Kết quả42 trang là của bản bàn giao hiện tại; thay nội dung hoặc phiên bản Word có thể làm đổi số trang.

Tạo lại từ repo root, cần Python với Pillow:

```powershell
python tools/generate_thesis_draft.py
```

Lệnh này ghi đè file Word đầu ra; sao lưu bản đã chỉnh tay trước khi chạy. Trên Windows đã cài Microsoft Word và pywin32, cập nhật mục lục, kiểm mở và lưu định dạng:

```powershell
python tools/finalize_thesis_draft_word.py
```

Tùy chọn `--pdf-preview` xuất bản xem trước vào backups local; không cần cho việc đọc/chỉnh Word. Bước generator đặt lại manifest ban đầu, bước Word ghi kết quả thực thi mới. Nội dung báo cáo dùng bằng chứng kiểm thử theo mốc, không tự chạy lại ứng dụng hay dùng payment credentials.

Ảnh giao diện là dữ liệu nghiệm thu có sẵn, không phải doanh thu kinh doanh thực. Thông tin trường/sinh viên/giảng viên để người dùng bổ sung trước khi nộp.

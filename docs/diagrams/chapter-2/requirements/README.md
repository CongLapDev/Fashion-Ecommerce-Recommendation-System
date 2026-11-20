# Đối chiếu yêu cầu

Mục 2.1 dùng mô tả và bảng yêu cầu; không thêm hình chỉ để lấp mỗi đề mục.

| Mục | Nội dung và tài liệu đối chiếu trong kho mã |
|---|---|
| 2.1.1 | Bài toán bán hàng thời trang và gợi ý sản phẩm: `docs/thesis/01-problem-scope-methodology.md`, `docs/requirements/01-project-overview.md` |
| 2.1.2 | Khách vãng lai, khách hàng thành viên, quản trị viên; Google, ZaloPay, dịch vụ thư và hình ảnh là hệ thống ngoài. Tác vụ nền là tự động hóa, không phải vai trò người dùng mới. |
| 2.1.3 | [Danh mục UC01–UC35](use-cases.csv); bổ sung giỏ hàng/gợi ý theo `docs/requirements/10-cart-recommendation-upgrade.md`. Mã ổn định theo `docs/requirements/07-use-case-catalog.md`. |
| 2.1.4 | `docs/requirements/09-nonfunctional-requirements.md`: toàn vẹn giao dịch, chống lặp, phân quyền, bảo vệ dữ liệu, chịu lỗi bộ nhớ đệm, hiệu năng, khả dụng và khả năng bảo trì. Chỉ ghi kết quả đo khi có bằng chứng; không tự thêm SLA. |

Tên tác vụ trên hình được rút gọn sang tiếng Việt; mã UC giữ nguyên. Các bước kiểm tra giá/tồn kho là hành vi dùng chung trong Use Case chi tiết, không được cấp thêm mã UC. UC21/UC22/UC35 thể hiện xử lý nền và thu thập dữ liệu, không hàm ý có màn hình tương ứng.

Danh mục 39 ca sử dụng trong bản báo cáo thử nghiệm cũ có cách đánh mã khác. Bộ Chương 2 này thống nhất UC01–UC35; không ghép hai hệ mã khi viết đặc tả.

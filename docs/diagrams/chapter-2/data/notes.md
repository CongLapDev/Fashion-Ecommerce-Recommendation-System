# Thiết kế dữ liệu — Chương 2

- Mục 2.4.1 dùng mô hình các thực thể nghiệp vụ chính. Quan hệ mã giảm giá–đơn hàng là quan hệ nghiệp vụ nét đứt; không có khóa ngoại vật lý tương ứng trên đơn.
- Mục 2.4.2 có sáu góc nhìn vật lý, bao quát 38 bảng, 309 thuộc tính và 52 ràng buộc khóa ngoại. Các bảng chỉ hiện khóa chính là tham chiếu tới bảng được mô tả đầy đủ ở góc nhìn khác.
- Mục 2.4.3 dùng `data_dictionary.json` và `table-design.csv`. PK/FK/nhóm UK cùng số được ghi trực tiếp trên trường; dấu * chỉ trường bắt buộc. Các nhóm UK có điều kiện hoặc biểu thức vẫn phải đối chiếu định nghĩa dữ liệu khi triển khai.
- Quan hệ tự tham chiếu của số liệu hiển thị/nhấp là khóa ngoại tổng hợp, không phải khóa ngoại trực tiếp tới danh mục sản phẩm.
- Từng bảng là một nhóm có tiêu đề và các dòng con, di chuyển cả bảng trong Draw.io sẽ mang theo các dòng. Các đầu nối bám vị trí dòng khóa ở viền bảng.
- Bộ mô hình phản ánh định nghĩa dữ liệu đã khảo sát, không thay thế xác nhận một cơ sở dữ liệu đang vận hành.

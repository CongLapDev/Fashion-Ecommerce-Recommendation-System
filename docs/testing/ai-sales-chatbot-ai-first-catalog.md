# Catalog thật làm căn cứ thiết kế chatbot AI-First

Trạng thái: khảo sát cho bản thiết kế, không sửa dữ liệu. Liên kết: [thiết kế chính](../../ai-sales-chatbot-ai-first-design.md).

## 1. Phương pháp và thời điểm

Khảo sát PostgreSQL local ngày **29/11/2026 lúc 16:35:11 +07** bằng `BEGIN READ ONLY ... ROLLBACK`, `transaction_read_only=on`, qua container `fashion_ecommerce_postgres`. Chỉ đọc dữ liệu sản phẩm/danh mục/biến thể/tồn kho và metadata schema; không đọc tài khoản/đơn hàng hoặc chạy application jobs.

Biên bản JSON local: `.local/chat-v5-catalog-survey.json`, gitignored. Số liệu là snapshot, không phải cam kết catalog sẽ giữ nguyên khi triển khai. Trước nghiệm thu thật phải khảo sát lại và lưu fingerprint.

“Đủ điều kiện bán” trong báo cáo: product ACTIVE, category active, brand active. “Có hàng”: tồn tại variant active có `inventory.quantity - reserved_quantity > 0`.

| Chỉ tiêu | Quan sát hiện tại | Ý nghĩa |
| --- | ---: | --- |
| Sản phẩm tổng | 303 | Không dùng toàn bộ làm danh sách đang bán |
| Sản phẩm đủ điều kiện bán | 300 | Các thống kê coverage phía dưới tính trên nhóm này |
| Sản phẩm đủ điều kiện và có hàng | 300 | Cần kiểm tra lại ở cấp biến thể khi có size/màu |
| Biến thể tổng | 2.341 | Không đồng nghĩa mọi biến thể đều hợp lệ |
| Biến thể active, thuộc sản phẩm đủ điều kiện, còn hàng | 2.339 | Thẻ cuối vẫn phải đọc lại stock/giá |
| Gender không null / 300 sản phẩm đủ điều kiện | 300 | Có dữ kiện để guard gender, nhưng có mâu thuẫn với tên |
| Style không rỗng / 300 | 0 | Không thể so sánh style như verified field hiện tại |
| Material không rỗng / 300 | 0 | Không được lấy chữ cotton/linen trong tên để lấp trường này |
| Description không rỗng / 300 | 300 | Có nguồn tham khảo cho AI, không phải thuộc tính đã kiểm chứng |
| Variant có size không rỗng / 2.341 tổng | 1.819 | Có nhãn size bẩn; chưa phải bảng số đo |
| Variant có color không rỗng / 2.341 tổng | 1.727 | Còn nhiều trường thiếu; không tự suy ra từ ảnh/tên |
| Giá variant khác base price / 2.341 tổng | 2.092 | Bắt buộc dùng `pv.price`, không dùng giá sản phẩm gốc |
| Khoảng giá variant trên toàn bộ dữ liệu | 60.200–3.965.000 ₫ | Chỉ thống kê; không phải khoảng giá của mọi nhóm đang có hàng |

Các lần khảo sát trước có thể đã thấy 3 bản ghi style/material không rỗng. Snapshot mới **không có** ở nhóm đang đủ điều kiện bán. Không dùng dữ liệu cũ để thiết kế các câu so sánh chất liệu hiện tại.

## 2. Cây danh mục và mapping loại đề xuất

Có 18 category active; 12 danh mục lá đang có sản phẩm đủ điều kiện và có hàng, mỗi lá 25 sản phẩm. Các danh mục cha không có product gắn trực tiếp vẫn phải mở rộng xuống con.

| Slug thật | Nhóm | Số đang có hàng | CatalogTypeRef đề xuất để owner review |
| --- | --- | ---: | --- |
| `ao-so-mi-nam` | Áo sơ mi nam | 25 | TOP.SHIRT |
| `ao-thun-nam` | Áo thun nam | 25 | TOP; không mặc định mọi mẫu là polo/ba lỗ |
| `ao-thun-nu` | Áo thun nữ | 25 | TOP; thực tế có tên áo len hai dây, nên không xác nhận mọi subtype bằng tên category |
| `quan-jeans-nam` | Quần jeans nam | 25 | BOTTOM.PANTS.JEANS |
| `quan-kaki-nam-dai` | Quần kaki nam dài | 25 | BOTTOM.PANTS.CHINO |
| `quan-nu` | Quần nữ | 25 | BOTTOM.PANTS |
| `chan-vay` | Chân váy | 25 | BOTTOM.SKIRT |
| `dam-nu` | Đầm nữ | 25 | ONE_PIECE.DRESS |
| `giay-the-thao-nam` | Giày thể thao nam | 25 | FOOTWEAR.ATHLETIC |
| `giay-the-thao-nu` | Giày thể thao nữ | 25 | FOOTWEAR.ATHLETIC |
| `giay-sandals-nu` | Giày sandals nữ | 25 | FOOTWEAR.SANDAL |
| `that-lung-day-nit-nam` | Thắt lưng/dây nịt | 25 | ACCESSORY.BELT |

Sáu nhóm cha: `thoi-trang-nam`, `thoi-trang-nu`, `giay-dep-nam`, `giay-dep-nu`, `quan-dai-nam`, `phu-kien-thoi-trang-nam` hiện không gắn sản phẩm trực tiếp. Không được kết luận shop không có giày nam vì query category cha không expand con.

Mapping trên là đề xuất cấu hình taxonomy thuộc module catalog để duyệt, không phải schema đã có và không phải AI tự tạo. Với subtype không có taxonomy/bằng chứng xác nhận, tìm reference candidates được nhưng không khẳng định chúng đạt hard type. Không ghi classification do AI đoán vào DB như thuộc tính verified.

Hệ quả quan trọng: **“tìm giày cho nam” phải có khả năng truy hồi nhóm 25 giày thể thao nam** nếu không có điều kiện khác loại chúng. API lỗi phải báo lỗi dịch vụ, không được biến thành “shop không bán”.

## 3. Các mâu thuẫn và thiếu hụt cần xử lý rõ

### 3.1 Unisex

Có **10** sản phẩm đủ điều kiện có “unisex” trong tên nhưng trường gender khác UNISEX. Không tự sửa DB hoặc coi tên là quyền vượt hard gender. Thiết kế mới trả `referenceAudience=unisex`, `verifiedGender=<DB>`, `audienceConflict=true` để AI biết vấn đề; chỉ các lựa chọn thỏa guard mới vào kết quả chính.

Nếu người dùng muốn xem cả nhóm chưa xác nhận giới tính thì ghi nhận điều chỉnh phạm vi rõ ràng; không âm thầm suy diễn sự đồng ý. Việc owner duyệt và sửa metadata là công việc dữ liệu riêng, ngoài phạm vi thiết kế này.

### 3.2 Mùa đông

Tìm các từ khóa tiêu biểu trong **tên** (`ao len`, `ao ni`, `ao khoac`, `giu nhiet`, `mua dong`, `hoodie`, `sweater`) thấy một mẫu đủ điều kiện: “Áo Len Nữ Áo Kiểu Nữ Hai Dây Cổ Gợn Sóng Dễ Thương ALN026 MayHomes - Đen”, gender FEMALE, category Áo thun nữ.

Đây là kiểm tra từ khóa tên, **không phải chứng minh cả shop không có áo dùng mùa đông**, cũng không chứng minh mẫu nữ đó giữ ấm. Mô tả có thể có thông tin tham khảo khác, AI được đọc nhưng không được nâng thành verified warmth. Với “áo mùa đông nam”, nếu không đủ bằng chứng phải nêu thiếu thông tin, không giới thiệu áo nữ hai dây hoặc áo nam bất kỳ như chắc chắn đáp ứng giữ ấm.

### 3.3 Size và màu

Nhãn thật quan sát được gồm `L`, `l`, `Size L`, `Size  L`, `2XL`, `2xl`, `XXL`, nhãn số 26–45, `Free Size`, `BigSize`; có cả `L/Trắng`, `L/Xám`, `L &lt;70kg`, và các giá trị rõ ràng giống màu trong cột size như `Hồng Đỗ`, `Nâu`, `Xám`, `Đen`, `xanh đen`.

Thiết kế phải phân biệt raw label và canonical label, lưu dấu vết alias, phát hiện dữ liệu không đủ để xác nhận size. Chuẩn hóa whitespace/case/prefix theo dictionary catalog không phải regex hiểu câu khách. Không tự tách `L/Trắng` thành tuple hợp lệ nếu chưa có quy tắc owner duyệt và kiểm tra trường color đi kèm. Không tự đổi `2XL` thành cam kết vừa người giống nhau giữa mọi brand.

Các nhãn cân nặng trong size không thay thế bảng số đo. Contract đọc hiện tại và các cột được khảo sát không cung cấp một bảng size đã xác nhận; không thể kết luận người 70kg mặc XL vừa.

### 3.4 Chất liệu, tính năng, tags

Đang thiếu toàn bộ verified material/style cho 300 sản phẩm đủ điều kiện. Chỉ có `style`, `material`, `size` trong nhóm cột thuộc tính được kiểm tra ở products/product_variants; không có trường chức năng chống nhăn/co giãn/chống nước/giữ ấm trong read contract hiện tại.

Tên/mô tả/tag có thể nêu cotton, linen, co giãn hay Coolmax. Giá trị đó giúp AI chọn thông tin cần xem, nhưng không cho phép renderer khẳng định tính năng. `TAG_EXISTS` chỉ chứng minh tồn tại tag; muốn tag chứng minh thuộc tính phải có taxonomy tag được owner xác nhận, không dùng mọi tag tự do làm chứng cứ.

## 4. Đối chiếu từng yêu cầu với dữ liệu

| Yêu cầu | Nguồn đủ để kiểm tra ngay | Phần cần UNKNOWN/thiết kế thêm |
| --- | --- | --- |
| Chỉ sản phẩm shop | Product/variant/category/brand IDs và trạng thái | Ledger theo turn/phiên, không nhận ID lạ từ model |
| Giá/tổng ngân sách | `pv.price`, quantity của dòng hàng | Comparator inclusive/exclusive, không dùng base price |
| Tồn kho | Inventory trừ reserved, variant active | Reverify trước result và replay |
| Giới tính | Gender DB + danh mục | 10 conflict với tên unisex; không tự sửa |
| Loại sản phẩm | Cây category thật | Mapping family/subtype owner-reviewed; category quá rộng không chứng minh subtype |
| Size/màu cụ thể | Tuple của variant | Nhãn bẩn, thiếu trường; alias không phải size chart |
| Không trắng | Màu đã phân giải, tuple | Thiếu màu/combination không rõ thì chưa chứng minh đạt |
| Không bó | Chưa có verified fit | Không hứa đạt từ title; hỏi về lựa chọn tham khảo nếu cần |
| Đi làm/mùa | Category + nội dung reference cho AI đánh giá | Không có thuộc tính xác nhận mọi hoàn cảnh/tính năng |
| So sánh | Giá, size/màu hợp lệ, category, brand | Không bịa material/style đang trống; nói thiếu thông tin có ích |
| Phối đồ | Các loại/biến thể thực, giá | Vai trò bổ sung do AI lập, guard anchor/tổng/tuple; không tự gợi ý hàng ngoài |
| “Shop bán gì” | Category descendants + counted stock | Không đọc mỗi category cha rồi bỏ qua 12 lá đang bán |

## 5. Điều kiện trước chạy nghiệm thu

Khảo sát lại snapshot; lưu counts cùng fingerprint metadata sản phẩm/biến thể trong harness. Không sửa/reset catalog thật để làm test xanh. Fixture chứa sold-out, fit/size chart giả lập và material có dữ kiện chỉ được tạo trong DB test riêng; phải ghi rõ đó không phải độ phủ của catalog thật.

Các gold expectation thực tế phụ thuộc snapshot. Nếu dữ liệu đổi, ghi drift và review lại gold; không tự đổi expected theo kết quả AI. Nếu owner muốn bổ sung fit/subtype/gender/material đã xác nhận, tách gói enrichment có review và đo lại sau; không trộn với việc thay kiến trúc chatbot.

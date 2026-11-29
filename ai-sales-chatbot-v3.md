# AI Sales Chatbot v3

## Khảo sát trước khi sửa (29/11/2026)

Khảo sát PostgreSQL local bằng transaction READ ONLY, không seed/reset dữ liệu ứng dụng:

| Dữ liệu | Kết quả |
|---|---|
| Sản phẩm | 303 |
| Có gender | 303/303 (100%) |
| Có style | 3/303 (0,99%) |
| Có material | 3/303 (0,99%) |
| Có tag | 212/303 (69,97%), 357 liên kết |
| Độ dài tên | Ngắn nhất 4, trung bình 69,8 ký tự, dài nhất 190 |
| Phân bố | 150 MALE, 151 FEMALE, 2 UNISEX |
| Biến thể | 2.341; 1.819 có size, 1.727 có màu |
| Tồn kho | 2.339 biến thể ACTIVE có quantity - reserved_quantity > 0, thuộc 300 sản phẩm ACTIVE (backend còn kiểm tra trạng thái danh mục/thương hiệu) |

Cây danh mục tách Nam/Nữ: `thoi-trang-nam` chứa `ao-so-mi-nam`, `ao-thun-nam`; `thoi-trang-nu` chứa `ao-thun-nu`, `chan-vay`, `dam-nu`, `quan-nu`. Các nhánh giày/phụ kiện/quần nam tách riêng. Không có một danh mục áo trung lập chứa toàn bộ hai giới.

Seed suy tag từ từ khóa trong tên; tên dài và mô tả marketing chỉ là dữ liệu tham khảo. Không coi tag/tên là chứng nhận chống nhăn, co giãn hay chống nước. Không ép `style` vào điều kiện tìm bắt buộc vì phần lớn dữ liệu thiếu trường này.

## Luồng triển khai

1. Gemini phân tích lượt nói thành delta có kiểu: loại sản phẩm, mục đích, các điều kiện khách nêu, số đo và ý định cập nhật.
2. Backend hợp nhất thành `UserNeed`. Redis giữ nhu cầu này; `criteria` tương thích chỉ chứa điều kiện khách, không giữ danh mục/style do AI suy ra. `ALL` khác `UNISEX`. Tìm nhu cầu mới xóa bộ lọc sản phẩm cũ, giữ giới tính/số đo đã biết.
3. Gemini chọn tool thực qua Function Calling. Mỗi lần nhận kết quả tool, Gemini quyết định tìm thêm, xem chi tiết hoặc hoàn tất. Tối đa 3 lần thực thi read tool; mỗi phản hồi model chỉ được chứa một lời gọi hợp lệ. Lần quyết định cuối chỉ cung cấp `finish_consultation`.
4. `search_shop_variants` nhận `SearchPlan` tạm. Backend tự gắn giới tính, size, màu, thương hiệu, ngân sách trên giá biến thể và danh sách đã xem; kiểm tra ACTIVE và tồn kho qua owner read ports. Model không có tham số để xóa các điều kiện này. Số lượng ứng viên tối đa 12/tool, 36/lượt.
5. Kết quả ít hơn 4 từ truy vấn hẹp khiến vòng lặp yêu cầu mở rộng. Nếu AI cố kết thúc sớm khi còn lượt tool, backend thực hiện truy vấn rộng theo cùng nhu cầu. Truy vấn rộng bỏ các điều kiện suy diễn, giữ điều kiện khách.
6. AI trả `ResponsePlan`: tối đa 5 lựa chọn, dữ kiện đối chiếu cho từng mẫu, điểm chưa rõ, outcome, mã hỏi tiếp và mã hành động. Backend đọc lại DB kiểm tra từng ID/giá/tồn kho và so khớp từng fact. Fact sai bị loại bỏ; sản phẩm đã xác thực vẫn có thể hiển thị bằng dữ kiện giá thật từ DB. ID ngoài tập ứng viên vẫn bị chặn. Lỗi DB/tool/provider vẫn trả lỗi, không giả thành hết hàng.
7. Backend dựng tiếng Việt từ mã và dữ liệu đã xác thực. Chỉ sau bước xác thực mới phát SSE `result`, tiếp theo `done`. Không stream token AI chưa kiểm duyệt.

## Tool và bằng chứng

- `inspect_catalog_facets`: cây active, styles thực có hàng, lựa chọn size/màu tồn kho theo danh mục/giới tính.
- `search_shop_variants`: kế hoạch tạm categorySlugs/styles/keywords; không chứa điều kiện hard của khách.
- `get_candidate_details`: chỉ ID đã xuất hiện trong ứng viên; mô tả tối đa 600 ký tự, gắn nhãn chưa kiểm chứng thuộc tính.
- `finish_consultation`: cấu trúc `ResponsePlan`, không phải thao tác DB và không tính vào 3 read tool.

Ưu tiên phù hợp với nhu cầu trước doanh số/rating; ALL cân bằng nhóm giới tính khi lấy ứng viên. Bộ chặn loại đồ tránh đầm có từ “áo” trong tên bị trả thành áo; loại áo ba lỗ/đồ ngủ/đồ lót khỏi nhu cầu đi làm. Model có quyền từ chối mọi ứng viên.

`EXHAUSTED` chỉ được backend cấp khi “Xem thêm” đã truy vấn toàn phạm vi nhu cầu, quét hết dữ liệu và không có ứng viên mua được chưa giới thiệu. Một truy vấn hẹp, giới hạn trang, hoặc model từ chối ứng viên không đủ bằng chứng; trả `NO_EXACT_MATCH`. Giới hạn quét 20.000 biến thể; chạm giới hạn không được báo hết toàn catalog.

Số đo không chuyển thành size. Thẻ ghi size khách chọn hoặc danh sách size có hàng; chưa có bảng số đo từng mẫu nên backend nói rõ chưa xác nhận độ vừa.

## Hạ tầng giữ nguyên

SSE POST, X-Chat-Token, Redis Lua commit nguyên tử, TTL 2 giờ, khóa phiên, replay idempotent và giới hạn IP giữ nguyên. Deadline toàn lượt 50 giây; Gemini HTTP timeout 18 giây, SDK attempts=1. Recommendation độc lập và chỉ cung cấp phạm vi ứng viên cho nhu cầu khám phá mở. Không Google Search, không URL ngoài shop, không render lời tự do từ model.

## Kiểm chứng

Bộ `ChatV3AcceptanceIntegrationTest` dùng HTTP/SSE thật, PostgreSQL chạy Flyway và Redis container riêng; chỉ mock Gemini và dịch vụ ngoài. Cây fixture tách Nam/Nữ với metadata thiếu giống catalog thật. Xem kết quả chạy và giới hạn kiểm thử tại `docs/testing/ai-sales-chatbot.md`.

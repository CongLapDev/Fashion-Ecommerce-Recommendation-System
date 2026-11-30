# Gemini tư vấn tự nhiên dựa trên dữ liệu shop

Ngày 30/11/2026. Thay đổi theo phê duyệt của người dùng: thay đầu ra Mức A thuần template bằng lời tư vấn Gemini có nguồn dẫn chứng. Các tài liệu thiết kế Mức A trước đây là lịch sử quyết định, không mô tả đầy đủ đầu ra mới.

## Luồng hiện tại

1. Gemini đọc hội thoại và đề xuất cập nhật nhu cầu có nguồn trích nguyên văn. Backend kiểm tra kiểu, giá trị, nguồn, ràng buộc và tham chiếu.
2. Gemini chủ động gọi các công cụ đọc catalog, tìm sản phẩm và xem chi tiết trong giới hạn lượt gọi. Không cấp SQL tùy ý, quyền ghi DB hoặc Search Internet.
3. Gemini chọn biến thể và viết `narrative.text` bằng tiếng Việt, kèm `productIds`, `factIds`, `referenceQuotes`. Lý do chọn và cách diễn đạt do Gemini quyết định; không bắt buộc so sánh giá.
4. Backend kiểm tra lại sản phẩm, biến thể, giá, tồn kho, ràng buộc, nguồn trích dẫn và các số tiền trong lời tư vấn. Chỉ sau bước này mới phát `result` qua SSE. Frontend nhận cùng hợp đồng result như trước.
5. Lỗi, ngoài phạm vi và các nhánh không tìm được hàng vẫn có phản hồi backend. Lời tư vấn không hợp lệ được yêu cầu sửa trong budget hiện có; nếu vẫn sai, chỉ giữ thẻ sản phẩm đã xác thực và lời dự phòng. Không có lần gọi AI kiểm duyệt bổ sung.

## Công cụ tìm kiếm và ngữ cảnh

- `textRequirements` biểu diễn đặc điểm trang phục theo cơ chế chung, không viết luật cho từng câu tiếng Việt. Gemini cung cấp key, các cụm từ đồng nghĩa/đối nghịch, mức REQUIRED/PREFERRED và nguồn yêu cầu. REQUIRED lọc theo bằng chứng văn bản shop; PREFERRED chỉ tăng thứ hạng. Thay cùng key là chỉnh đặc điểm; xóa cả tập bằng TEXT_REQUIREMENTS REMOVE.
- Đây là truy hồi cụm từ được Gemini mở rộng, **không phải vector search**. Tên/mô tả/tag là thông tin shop ghi, không được nâng thành thuộc tính vật lý đã xác minh. Các yêu cầu bắt buộc về chống nước, độ vừa, giữ ấm… vẫn cần bằng chứng có xác nhận.
- SORT=PRICE_ASC/PRICE_DESC là mục tiêu xếp hạng, tách khỏi min/max budget. Hệ thống tính trên toàn bộ tập đủ điều kiện trong phạm vi tìm, không chỉ 12 thẻ đầu. PRICE_ASC dùng biến thể còn hàng rẻ nhất mỗi sản phẩm; PRICE_DESC dùng biến thể còn hàng đắt nhất. Guard yêu cầu kết quả có cực trị của tập đó. Điều này không chứng minh sự phù hợp mềm với hoàn cảnh; Gemini vẫn phải đánh giá và nói rõ phạm vi.
- RESULT_SCOPE=CATALOG hoặc LAST_RESULTS tách tìm toàn shop khỏi chọn trong danh sách vừa xem. Chỉ thao tác EXPAND_MORE mới loại các mẫu đã hiển thị; tìm lại, kiểm tra còn hàng hoặc tinh chỉnh được phép dùng lại mẫu đó. EXPAND_MORE mở phạm vi danh sách vừa xem về catalog, giữ các điều kiện mua hàng.
- Bộ nhớ các thẻ đã hiển thị giữ ID, tên và danh mục để AI hiểu tham chiếu bằng tên ở lượt sau; chúng không thay thế bằng chứng giá/tồn kho mới.
- Khi các biến thể đủ điều kiện có giá khác nhau, thẻ chỉ rõ size/màu của biến thể được báo giá.
- Greeting, tư vấn chung và hỏi làm rõ cũng được Gemini diễn đạt. Tổng giá outfit và cảnh báo thiếu dữ liệu cần thiết vẫn do backend bổ sung. Replay kiểm tra lại bằng chứng, giữ lời cũ khi còn đúng và không gọi provider; bằng chứng đổi thì dùng thông báo an toàn.

## Giới hạn của kiểm tra lời tự nhiên

Kiểm tra citation chứng minh nguồn tồn tại và đúng sản phẩm; **không chứng minh mọi câu suy luận tự nhiên đúng về ngữ nghĩa**. Backend chặn ID/fact/quote không được cấp, link/HTML và số tiền sai; prompt yêu cầu phân biệt nhận định tư vấn với dữ kiện shop, không nhắc sản phẩm ngoài dữ liệu. Không tuyên bố lớp này ngăn được tuyệt đối mọi tên thương hiệu ngoài shop hoặc mọi thuộc tính AI bịa trong văn bản tự do.

Lượt triển khai này không chạy Gemini thật. Vì vậy chưa có bằng chứng nghiệm thu chất lượng ngữ nghĩa hoặc chống mọi dạng prompt injection. Người dùng tự kiểm thử và phản hồi; không chạy suite live hoặc dùng key khác nếu chưa có chỉ dẫn mới.

Phản hồi thủ công sau triển khai: câu “Tôi muốn tìm áo đi làm” hiện thông báo tương ứng `CHAT_INVALID_RESPONSE`. Chưa có log của lượt lỗi để xác định nguyên nhân; chưa xác nhận trạng thái quota. Bản này được commit để lưu triển khai và tiếp tục điều tra, không phải bản đã nghiệm thu Gemini thật.

## Quan sát và kiểm thử

Log theo turnId có nhu cầu, sort/scope, key đặc điểm, ID ứng viên, kết quả, lý do sửa và cờ `groundedNarrative`. Không log key hay toàn bộ lời khách. Cờ false giúp phân biệt lời dự phòng với lời model đã được chấp nhận.

Giữ 60 tình huống xác định và regression HTTP/SSE, native SDK fake server, PostgreSQL/Redis tạm, giá/tồn kho/negative/anchor/outfit. Bổ sung kiểm tra lời tư vấn đi hết native tool loop, HTTP và replay; đặc điểm trang phục bất kỳ; sở thích so với điều kiện bắt buộc; cực trị qua nhiều trang và nhiều giá biến thể; phạm vi danh sách; nguồn giả, link và giá bịa; fallback trong budget.

Receipt và hash nguồn/policy/schema được ghi ở [trạng thái hiện tại](chat-v5-current-development-status.json) sau khi kiểm thử hoàn tất. Không đóng băng và không mở hold-out trong lượt này.

Kết quả cuối: 168 tests, 167 qua, 1 live opt-in skip, 0 lỗi; 7/7 freeze-gate tests qua. Receipt: `backend/target/chat-grounded/20261130-164142/grounded-chat-suite-final.log`. Source candidate SHA-256: `6352cf392adecb5a0b4b71786e3ba725ba044360c3efca07ea125f4ef4b77beb` (không đóng băng).

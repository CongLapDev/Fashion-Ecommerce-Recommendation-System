# Chatbot tư vấn v4

Phạm vi đã được chấp thuận trong yêu cầu đính kèm ngày 29/11/2026: nâng cấp trải nghiệm toàn diện, giữ sản phẩm/giá/tồn kho từ shop, không internet trong chatbot, không hiển thị văn bản AI chưa kiểm chứng. Không merge/push/deploy hoặc sửa dữ liệu catalog gốc.

- [x] Khảo sát catalog READ ONLY, đóng băng nguồn v3 và lập 100 hội thoại chuẩn (80 phát triển / 20 nghiệm thu riêng).
- [x] Thêm hỏi shop bán gì / có bán mặt hàng không / ngoài ngành / yêu cầu cửa hàng khác, dùng dữ liệu có hàng thật.
- [x] Mở rộng nhu cầu: mùa/thời tiết, kiểu dáng, phủ định, người được mua và số đo theo người; xác định quy tắc giữ/thay/xóa, xem lại và so sánh.
- [x] Tách tín hiệu tên/tags/mô tả khỏi thuộc tính xác nhận; nâng cấp tìm kiếm, xếp hạng phù hợp và duyệt tiếp qua đủ ứng viên.
- [x] Viết lại lời tư vấn ngắn gọn; hỗ trợ so sánh/phối đồ có căn cứ, câu hỏi phù hợp và một trạng thái chờ đơn giản.
- [x] Phân biệt không bán / thiếu thông tin / hết biến thể / điều kiện mâu thuẫn / lỗi dịch vụ; xử lý đóng SSE không ghi JSON vào stream đã ngắt.
- [x] Chấm bộ hội thoại độc lập theo ngữ cảnh, kết quả, ràng buộc và diễn đạt; đối chiếu v3, chạy kiểm tra Gemini thật có giới hạn quota.
- [x] Chạy đầy đủ Maven, frontend tests/lint/build; cập nhật tài liệu với số đo và giới hạn thực tế.

Mốc v3 được giữ tại `backend/target/chat-v4-baseline-20261129` (src + pom, không sao chép khóa). Mọi test DB fixture dùng PostgreSQL/Flyway + Redis riêng; kiểm tra catalog local thật chỉ SELECT và chỉ gửi DTO sản phẩm đã được cho phép tới Gemini.

Nghiệm thu an toàn: không có ID ngoài tập DB xác thực, không phát sinh thuộc tính chưa được kiểm chứng, không tự bỏ điều kiện khách trong bộ kiểm thử. Chất lượng diễn đạt và độ phù hợp được chấm riêng; điểm tự động không được trình bày như đánh giá của người dùng thực.

Kết quả: toàn backend 637 bài không lỗi (12 bỏ qua theo cấu hình), nhóm chatbot cuối 123 bài không lỗi (4 opt-in bỏ qua); frontend 284 bài, lint/build và Chrome 3 kích thước đều qua. Bộ giả lập 100/100 hội thoại, 300/300 lượt đạt kiểm tra diễn đạt, không ghi nhận vi phạm trong tập kiểm thử. Gemini thật hoàn tất 12 lượt thuộc 4 hội thoại qua hai đợt nghiệm thu (6 + 6), vì Google trả 503 giữa lượt chạy liền. Biên bản ghép: `backend/target/chat-v4-live-20261129/target/chat-v4-live-combined.json`. Chi tiết và giới hạn: `docs/testing/ai-sales-chatbot.md`.

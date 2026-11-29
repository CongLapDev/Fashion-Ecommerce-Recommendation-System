# Rà soát và xóa code chatbot thừa

Ngày 30/11/2026. Giữ kiến trúc AI-First + Verified Rendering A.

## Thay đổi

- Xóa engine, renderer, regex state, DTO, bridge HTTP và harness v1–v4 trong `src/test`, corpus `chat-v4` và script sinh benchmark v4. Có thể xem bản lịch sử tại commit `790bf6cb24fbbafcb61db04ae7a91124d9e16402`.
- Gộp `AiChatEngine` vào `ChatService`, bỏ lớp service chỉ gọi chuyển tiếp. Model, reducer, tools và guard vẫn có trách nhiệm riêng.
- Session chỉ giữ lịch sử chat, actions và state AI hiện tại. StoredTurn bỏ bản sao criteria/body/need cũ. Bỏ qua field cũ khi đọc Redis; session thiếu state AI vẫn đi qua cơ chế yêu cầu bắt đầu lại. Lua/TTL/ownership/IP limit không đổi.
- Xóa `SearchSignals` và phép tính regex metadata không còn consumer. Giới tính có xác nhận vẫn được lọc theo catalog, không suy từ tên quảng cáo.
- Xóa `Patch.fittingQuestion` và `Update.inclusive` đã bị loại khỏi schema Gemini. Độ vừa phải có ASKED_ATTRIBUTE với source; khoảng giá dùng comparator rõ ràng.
- Bỏ bản sao facts/constructor thừa trong Verified, dùng chung diễn đạt thuộc tính, phân loại lỗi bằng exception có kiểu. Giữ đúng NOT_CARRIED cho yêu cầu ngoài ngành.
- Giữ 60 tình huống xác định v5 và các kiểm thử native SDK, HTTP, catalog, tồn kho, Redis, SSE. Chuyển kiểm tra phủ định màu và persistence từ đối tượng cũ sang tools/state v5. Thêm kiểm thử JSON input cũ bị từ chối và tương thích cache.

## Kiểm chứng

Build từ snapshot source mới để không có class cũ che lỗi: **140 tests, 139 qua, 0 failures/errors, 1 live opt-in skip**. Có PostgreSQL/Redis tạm, HTTP/SSE và native SDK fake server. **7/7 Python freeze-gate tests qua**. Không gọi Gemini thật.

Receipt: `backend/target/chat-v5-retire-legacy/20261130-031328/retirement-chat-suite.log`.

Kiểm tra classes: không còn AiChatEngine hoặc DTO session legacy; test-classes không còn engine Legacy. Tool schema, policy và generation config không đổi. Hợp đồng trả kết quả frontend được giữ; metadata searchSignals không có consumer đã bỏ.

Source candidate SHA-256: `399bf9c5a0ea87382dada37ec71a7d0005b01777ee9712cef940ee852a6141d0` (chưa đóng băng).

Đây là nghiệm thu cleanup offline. Chất lượng Gemini thật vẫn phải đánh giá lại đủ 24 hội thoại development trên source mới trước freeze; 4 hội thoại từng qua trên source trước chỉ là lịch sử. Không mở/chạy hold-out. Xem [trạng thái hiện tại](chat-v5-current-development-status.json).

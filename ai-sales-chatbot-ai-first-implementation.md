# Triển khai AI-First — nhật ký và phạm vi đã duyệt

Ngày 29/11/2026. Nhánh `feature/ai-sales-chatbot`. Người dùng đã duyệt thiết kế/hợp đồng và làm rõ phạm vi: **hoàn tất bước 1–7, đủ 60 tình huống xác định + 24 hội thoại development Gemini thật; đóng băng code/prompt/schema và báo hash. Người dùng cung cấp hold-out riêng để chạy bước 8 sau.** Không merge/deploy hoặc sửa catalog bình thường. Người dùng đã cho phép commit/push cleanup lên nhánh feature ngày 30/11/2026.

Cập nhật 30/11/2026: người dùng duyệt chuyển từ Mức A thuần template sang Gemini tư vấn tự nhiên có trích dẫn. [Thiết kế mới và giới hạn](docs/testing/ai-sales-chatbot-grounded-advisory.md). Chính sách kiểm thử hiện tại là offline; người dùng tự dùng Gemini thật và gửi feedback.

## Trạng thái công việc

- [x] Xóa engine/regex/harness v1–v4 sau rà soát; lịch sử nằm tại commit `790bf6c`. Giữ đủ 60 tình huống xác định và các regression của v5.
- [x] Native Content/FunctionResponse, giữ parts/signature/call ID, giới hạn tool/generation/deadline.
- [x] NeedPatch/reducer/provenance, recipient profiles, strict bounds, negative constraints và anchor scope.
- [x] Catalog owner taxonomy, ledger/facts, active/stock/variant checks, broad retrieval; không lọc hoàn cảnh bằng regex.
- [x] FactGuard cho dữ kiện + lời tư vấn tự nhiên của Gemini có nguồn; kiểm tra trích dẫn, link và số tiền. Không coi kiểm tra citation là chứng minh mọi câu văn đúng ngữ nghĩa.
- [x] Harness external-file và corpus development 24 × 3 lượt; pacing và phân loại API/application/quality riêng.
- [ ] Hoàn tất calibration và chạy đủ 24 hội thoại development; xử lý nguyên nhân chung, không vá từng câu bằng regex.
- [x] Regression sau grounded advisory: 168 tests, 167 qua, 0 lỗi, 1 live opt-in skip; 7 freeze-gate tests qua. Receipt: `backend/target/chat-grounded/20261130-164142/grounded-chat-suite-final.log`.
- [ ] Đủ development trên nguồn cuối, tạo manifest đóng băng SHA-256 rồi chờ hold-out của người dùng.

## Bằng chứng đã có (không phải chứng nhận bản cuối)

Rà soát cleanup đã hoàn tất và được kiểm chứng offline. [Biên bản cleanup](docs/testing/ai-sales-chatbot-cleanup-review.md) mô tả engine/DTO/regex legacy đã xóa, field model cũ bị xóa, phân loại lỗi theo kiểu exception, và sửa outcome ngoài danh mục. Source đã đổi; các kết quả live trước cleanup bên dưới chỉ còn là lịch sử. Trạng thái [development hiện tại](docs/testing/chat-v5-current-development-status.json) yêu cầu chạy lại đủ 24 dialogue, không coi 4 kết quả nguồn cũ là pass nguồn mới.

Mốc 30/11/2026, 01:26: nguồn `81688fb851f8cdcc04c39e2c45f35f38d3c95913106977d31c4177fa86b005cd` qua 124 backend tests + 7 freeze-gate tests. Bốn development dialogue DEV-01/02/08/19 qua trên cùng nguồn; còn 20 chưa đạt/chưa chạy do API 503 và quota 429 giới hạn ngày 500. Harness đã dừng, receipt đã kết thúc và catalog không đổi. Đã sửa discovery index, suy luận HIGH/HIGH, typed clarification, lịch sử dùng chung với Redis, correction cho parallel need patches và target bắt buộc cho availability. Chưa đóng băng hoặc mở hold-out. Các mốc 29/11 dưới đây là lịch sử; kết quả mới nhất ở [báo cáo kiểm thử](docs/testing/ai-sales-chatbot-ai-first-results.md) và [checkpoint development](docs/testing/chat-v5-current-development-status.json).

- Lượt native đầu: 60 dynamic deterministic scenarios + wire SDK test + actual HTTP/SSE/PostgreSQL/Flyway/Redis test qua, 62 tests, 0 lỗi. Sau đó bổ sung test anchor size/color scope và compare trong outfit; cần chạy lại trên nguồn cuối.
- Frontend: 284 tests, lint/build qua sau thêm mã lỗi phiên v5/provider. Chưa thay hạ tầng SSE/Redis/Caddy.
- Full backend snapshot: 714 tests, 0 failures, 1 error, 14 conditional skips. Error ở `OrderCheckoutPostgresIntegrationTest`: PostgreSQL test container chờ startup log quá hạn; chạy lại riêng 4 tests đã qua (`backend/target/chat-v5-full/checkout-rerun.log`). Không xóa assertion để làm xanh.
- Development/calibration là Gemini thật + PostgreSQL ép READ ONLY. Trace chỉ gồm synthetic dialogue/tool arguments/public catalog DTO, không thought/signature/key.

## Điều chỉnh kỹ thuật trong triển khai

- Model chỉ trả exact quote; backend tính UTF-16 span, tránh yêu cầu model đếm offset ký tự.
- Price update dùng comparator GT/GTE/LT/LTE trong schema; Bound inclusive là trạng thái nội bộ, không dựa vào boolean do model đoán nghĩa.
- Schema ép enum question/action/content sections và trường value/evidence bắt buộc; feedback công cụ chỉ dẫn sửa trong budget.
- Candidate JSON được flatten để productId và variantId dễ phân biệt; details chỉ chấp nhận product IDs thuộc ledger/view.
- Có yêu cầu REQUIRED_ATTRIBUTE/ASKED_ATTRIBUTE cho các thuộc tính vật lý chưa xác nhận; giữ yêu cầu hard qua lượt sau thay vì bỏ im lặng.
- Outfit lưu scope của size/color/brand/giá mỏ neo; không áp size áo sang quần. Compare/attribute question không được coi là một lời đề xuất bộ đồ hoàn chỉnh khác.

## Vị trí kiểm tra

- Nguồn build riêng: `backend/target/chat-v5-verification`.
- Calibration cũ: `target/ai-first-calibration*.json` và `v5-calibration*.log`; các lỗi cũ phải giữ, không tính thành pass.
- Attempt calibration: `v5-development-final-1.log`, `target/ai-first-development-final-1.json`. Đã kết thúc, 15/24 PASSED trên nguồn cũ; không phải chứng nhận nguồn cuối. Batch chạy lại trong `backend/target/chat-v5-evaluations/20261129-191321-962` đã dừng vì quota ngày, không còn chạy ngầm.
- Full regression: `.local/chat-v5-full.log`, snapshot `backend/target/chat-v5-full`.
- Bản thiết kế và chuẩn corpus: `docs/testing/ai-sales-chatbot-ai-first-*.md`.

Chưa tạo bộ hold-out, chưa tuyên bố hoàn tất bước 7 hoặc chất lượng nghiệm thu v5. Hash chỉ phát sau khi đã xử lý kết quả development và source/prompt/schema được đóng băng.

## Rà soát tiếp sau gián đoạn công cụ

- `v5-outfit-mode-check.log`: 63 deterministic + wire + development DEV-01/02, tổng 65 JUnit tests qua; hai dialogue đều hoàn thành ba lượt Gemini thật.
- `backend/target/chat-v5-full/v5-affected-final.log`: 87 tests qua, gồm taxonomy owner adapter, controller, Redis và phân loại lỗi. Đây là mốc trung gian, có sửa tiếp sau đó.
- `.local/chat-v5-browser.log`: trình duyệt thật qua ở 1440/390/320 px; HTTP giả lập, không dùng làm bằng chứng chất lượng AI.
- Sửa nguyên nhân `outfitPieces` phụ bị hiểu nhầm thành yêu cầu cả bộ: trạng thái có `outfitMode` rõ ràng, chỉ OUTFIT/total-budget kích hoạt kiểm tra bộ.
- Đọc số lượng bán được từ inventory owner khi có quantity > 1; không chỉ kiểm tra tồn > 0. Chuẩn hóa nhãn size 2XL/XXL, 3XL/XXXL; màu phủ định không nhận diện phải UNKNOWN.
- Renderer áp dụng contentOrder nhưng không cho che lưu ý/số tiền; bỏ giới hạn cắt 5 câu gây mất lưu ý. Không hiện nút xem thêm nếu không còn ứng viên được truy hồi; typed action đổi màu/size/ngân sách giữ state, không cần provider cho câu hỏi tiếp theo.
- Timeout và disconnect có mã khác nhau; lỗi bằng chứng có kiểu riêng, không gắn nhãn provider outage.
- DEV-08 lộ hai trường diễn đạt cùng một ý nhưng không nhất quán: ASKED_ATTRIBUTE=SIZE_CHART đúng, fittingQuestion=false. Bỏ boolean dư khỏi schema provider; backend suy ra cờ nội bộ từ thuộc tính có source. Không bắt câu tiếng Việt và không sửa intent của AI.
- Prompt phân biệt đánh giá phù hợp mềm từ thông tin tham khảo với bằng chứng tính năng; yêu cầu truy hồi từ khóa có ích cho hoàn cảnh thay vì chỉ lặp loại/giới tính. Không dùng category làm bằng chứng duy nhất cho mùa/dịp.
- Harness nhận external corpus, fingerprint catalog/corpus và đo latency từng lượt; script `tools/run_chat_v5_evaluation.ps1` tạo build mới, chỉ đọc catalog, bắt kiểm tra manifest trước hold-out. Manifest chưa phát hành khi development còn dang dở.

## Điểm bàn giao 19:38 +07, ngày 29/11/2026

Xem [kết quả, hash ứng viên và lệnh chạy tiếp](docs/testing/ai-sales-chatbot-ai-first-results.md). Nguồn cuối qua 102 backend tests (79 acceptance gồm D01–D60 + 19 hồi quy bổ sung), 6 tests freeze gate. Lệnh Maven riêng đã xác nhận exit 0 trong `backend/target/chat-v5-full/v5-offline-confirmed.log`. Candidate source `bc1be6f18bae98b6afa7ad29d41c5a771533f69039ffd3d2fae4912253ff8283`; đây **không phải** freeze đã được nghiệm thu.

Provider xác nhận đã chạm 500 request/ngày/project/model của `gemini-3.5-flash-lite`, retry delay 70456 giây. Dự kiến có quota lại khoảng 15:00 ngày 30/11/2026 giờ Việt Nam. Đã dừng gọi live; không đổi model/key/project hoặc tự bật billing. Cần chạy đủ 24 development trên nguồn cuối trước khi hoàn tất bước 7. Không mở hold-out hoặc tạo manifest khi còn thiếu bằng chứng; công cụ freeze đã được kiểm tra là từ chối trạng thái này.

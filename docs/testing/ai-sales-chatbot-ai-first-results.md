# AI-First v5 — kết quả kiểm tra và điểm tiếp tục

## Gemini tư vấn tự nhiên — 30/11/2026

Theo phê duyệt mới, đầu ra chính chuyển sang lời tư vấn Gemini có trích dẫn. Xem [thiết kế và giới hạn](ai-sales-chatbot-grounded-advisory.md). Backend giữ kiểm tra dữ kiện và lời dự phòng; không dùng câu mẫu làm đầu ra mặc định cho tư vấn thành công.

Kiểm chứng offline: **168 tests, 167 qua, 0 failures/errors, 1 test live bỏ qua**; trong đó 28 kiểm thử grounded consultation mới và 60 tình huống xác định đã giữ lại. 7/7 freeze-gate tests qua. Receipt: `backend/target/chat-grounded/20261130-164142/grounded-chat-suite-final.log`. Snapshot Java khớp source hiện tại.

**Không gọi Gemini thật, chưa nghiệm thu chất lượng ngữ nghĩa, chưa freeze và chưa mở hold-out.** Người dùng tự test; không chạy suite live khi chưa có chỉ dẫn mới. Các kết quả cleanup/Mức A bên dưới là lịch sử, không đại diện đầu ra mới.

## Sau rà soát cleanup ngày 30/11/2026

Đã xóa engine/harness v1–v4, gộp service chuyển tiếp, bỏ state/metadata/field đầu vào thừa và giữ luồng AI-First. Xem [biên bản cleanup](ai-sales-chatbot-cleanup-review.md).

Kiểm chứng cuối: **140 tests, 139 qua, 0 failures/errors, 1 test Gemini live opt-in được bỏ qua**; 7 tests Python freeze gate qua. Snapshot sạch xác nhận không còn engine/DTO legacy; schema tool Gemini không đổi. Receipt: `backend/target/chat-v5-retire-legacy/20261130-031328/retirement-chat-suite.log`.

**Cleanup đã được kiểm chứng offline; nghiệm thu AI thật vẫn chưa hoàn tất.** Source đã đổi nên 4 dialogue từng qua trước cleanup chỉ còn là bằng chứng lịch sử. Không gọi Gemini hoặc mở hold-out trong lượt cleanup. Cần chạy lại đủ 24 dialogue trên source mới trước khi freeze; [trạng thái hiện tại](chat-v5-current-development-status.json) lưu hash mới và giữ nguyên bằng chứng cũ trong mục lịch sử. Các mốc phía dưới không phải chứng nhận source sau cleanup.

## Trạng thái bàn giao 30/11/2026, 01:26 +07

**Chưa hoàn tất bước 7, chưa đóng băng, chưa mở hold-out.** Key mới đã được dùng từ cấu hình local bị Git bỏ qua; provider hiện trả 429 với giới hạn 500 request/ngày cho `gemini-3.5-flash-lite`. Đã dừng gọi live; không có suite đang chạy ngầm. Các mốc bên dưới phần này là lịch sử triển khai/calibration, không phải chứng nhận nguồn hiện tại.

Nguồn hiện tại `81688fb851f8cdcc04c39e2c45f35f38d3c95913106977d31c4177fa86b005cd`: **124 backend tests + 7 freeze-gate tests qua**, không lỗi hoặc skip trong receipt backend `backend/target/chat-v5-full/v5-complete-capture-gates.log`. Có **4/24 dialogue development đạt** trên cùng nguồn/config/catalog: DEV-01/02/08/19. Hai ca sửa NLU đã qua đầy đủ ba lượt; batch đầy đủ dừng do quota sau hai ca qua, một lỗi API 503 và hai lỗi quota 429. Hai receipt hoàn tất, catalog đầu/cuối không đổi, tổng 48 generation requests trên nguồn hiện tại.

Chi tiết có thể đọc bằng máy: [trạng thái development hiện tại](chat-v5-current-development-status.json), gồm hash, receipt digests, kết quả từng ca, 20 ID còn lại và lệnh resume. Không dùng 15 ca qua trên nguồn trước để chứng nhận nguồn này. Cổng freeze đã được chạy với hai receipt đúng nguồn và từ chối vì còn 20 dialogue chưa đạt; chưa phát hành hash đóng băng hoặc manifest. Hash nêu ở đây chỉ là checkpoint ứng viên.

Khi có quota, tiếp tục 20 ca trong `resumeCommand` của JSON. Chỉ ghép kết quả nếu source/config và catalog fingerprint không đổi; nếu catalog đổi, chạy lại đủ 24 trên snapshot mới. Sau khi đủ bằng chứng mới tổng hợp transcript/latency cho review, xét freeze và nhận 24 hold-out riêng. Chấm A–E độc lập và kiểm tra nondeterminism trong nghiệm thu cuối vẫn pending, không được thay bằng số tests mock.

## Tiếp tục ngày 30/11/2026

**Mốc 01:18 — hiện hành:** nguồn `81688fb851f8cdcc04c39e2c45f35f38d3c95913106977d31c4177fa86b005cd` qua **124 tests offline, 0 failures/errors/skips** (`backend/target/chat-v5-full/v5-complete-capture-gates.log`, kết thúc 01:17:34 +07); 7 tests Python freeze gate qua. Hiểu nhu cầu và chọn mẫu đều HIGH trên cùng model. Không bật Search Internet, không thay model để né lỗi/quota.

Lượt đủ 24 trước đó đã kết thúc, catalog không đổi: **15 PASSED, 7 API_FAILURE do 503, 2 QUALITY_FAILURE**, 183 generation requests. Receipt `backend/target/chat-v5-full/target/evaluation-protocol-current24.json`. Hai lỗi hiểu nhu cầu là DEV-08 bỏ số đo và DEV-19 dùng ANY khi hỏi đồ lót rồi chọn sản phẩm không đúng loại yêu cầu. Không coi assertion type/gender hoặc ID hợp lệ là bằng chứng đủ về mức phù hợp.

Bổ sung kiểm tra intent AVAILABILITY_CHECK phải có productType, brand hoặc tham chiếu sản phẩm; nếu chưa có phải hỏi lại. Không chọn sản phẩm ANY để trả lời câu hỏi còn thiếu đối tượng. Cấu hình hiểu nhu cầu được tăng HIGH và policy nhấn mạnh ghi nhận toàn bộ dữ kiện được nêu, kể cả số đo (không suy ra size). Không thêm regex theo câu tiếng Việt. Đang chạy DEV-08/19 tại `backend/target/chat-v5-full/target/evaluation-capture-focus.json`; chỉ nếu hai dialogue qua mới chạy đủ 24 tại `evaluation-capture-current24.json`. Chưa đóng băng hoặc mở hold-out.

**Mốc 00:56 — hiện hành:** nguồn `2e139ee77e78cd7dcc2097feb771764c1a4131bedf81929e8dec01d69bc88eb5` qua **123 tests offline, 0 failures/errors/skips**, receipt `backend/target/chat-v5-full/v5-protocol-gates.log`, kết thúc 00:55:54 +07. Lượt đủ 24 đang chạy tại `backend/target/chat-v5-full/target/evaluation-protocol-current24.json`; chưa đóng băng.

DEV-08 trong batch lịch sử gặp **hai `understand_turn` trong một model Content**, không phải sai câu hỏi bảng số đo. Engine trước đó từ chối trước nhánh correction nên không phát FunctionResponse cho cả hai call. Đã sửa: trả lỗi hợp đồng cho từng call, không áp dụng bất kỳ patch nào trong batch, cho tối đa một lần sửa; mọi generation vẫn tính trong giới hạn 5. Hồi quy kiểm tra sửa thành công, revision chỉ tăng một lần và ngừng sau lần sửa không thành công. Không chọn đại patch đầu tiên. Đồng thời loại receipt `lastResponse` khỏi context gửi model (backend giữ nguyên để replay), và đặt diagnostic rõ cho ID chưa được đọc trong lượt hiện tại.

Batch trước được dừng sau 9 hội thoại để sửa lỗi hợp đồng; 6 qua, 2 lỗi API 503, 1 lỗi application do batch cập nhật trùng. Kết quả không được dùng để chứng nhận nguồn mới. Việc sửa này không thay đổi Lua/TTL/SSE hoặc điều kiện kiểm tra sản phẩm.

**Mốc 00:45 — hiện hành:** nguồn `22c3de1c97e8ee07a1671471b434a93c2e22ccd0a6d241f3e501c6c615d822a8` qua **121 tests offline, 0 failures/errors/skips**, receipt `backend/target/chat-v5-full/v5-history-gates.log`, kết thúc 00:41:57 +07; 7 tests Python freeze gate cũng qua.

Khi review lượt `evaluation-current24.json`, DEV-07 tuy qua gold cũ nhưng câu “mình tự chọn size L” bị trả lời lạc sang phối màu. Đã chủ động dừng batch sau 8 hội thoại. Phát hiện harness trực tiếp chưa ghi lịch sử cặp tin nhắn như Redis production; đã tách thao tác thuần `Session.recordExchange` dùng chung cho Redis và harness, giữ nguyên Lua/TTL/ownership. Bổ sung hồi quy ghi lịch sử và kiểm tra actual HTTP/Redis có đúng hai tin nhắn sau lượt đầu. Gold DEV-07 được **siết chặt**, yêu cầu SEARCH và sản phẩm theo size đã chọn; không nới expectation để làm xanh. Policy làm rõ quay lại tìm hàng sau câu hỏi thuộc tính.

DEV-07 trên nguồn mới: attempt đầu bị API 503, attempt chạy lại qua đủ ba lượt/10 generation requests, catalog không đổi (`backend/target/chat-v5-full/target/evaluation-history-07-retry.json`). Lượt cuối trở lại SEARCH và trả đúng sản phẩm còn size L. Hai attempt đều giữ làm bằng chứng, không coi lỗi API là lỗi hết hàng.

Đang chạy đủ 24 trên nguồn này: `backend/target/chat-v5-full/target/evaluation-history-current24.json`. Các mốc 00:34 trở về trước bên dưới là lịch sử calibration; không được trộn nguồn để mở hold-out. Chưa có manifest đóng băng.

**Mốc 00:34:** nguồn `7f48cde9620150305e5127b9d0f3f2e0e929296969e55b378d97a65a880aecd4` qua **120 tests offline, 0 failures/errors/skips** (`backend/target/chat-v5-full/v5-high-gates.log`, kết thúc 00:29:53 +07). Cấu hình hiểu nhu cầu MEDIUM, chọn/tư vấn HIGH, cùng model `gemini-3.5-flash-lite`; có thêm hướng dẫn ngắn ở function response để phân biệt đánh giá hoàn cảnh mềm với tính năng cần xác nhận.

Tool trả thêm index tối đa 60 tên/ID từ những sản phẩm đã qua điều kiện cứng nhưng ngoài trang chi tiết 12 mẫu; AI có thể đọc chi tiết qua ID đã được cấp. Index không cấp variant ID/fact để chọn trực tiếp. Tests kiểm tra không thể dùng index để vượt điều kiện cứng hoặc hiển thị thẻ khi chưa đọc chi tiết. Nhánh `questionCode` hợp lệ được trả ngay bằng renderer thay vì gọi model tiếp rồi dùng lại ID cũ.

DEV-03 chạy riêng trên nguồn này qua cả ba lượt, 11 generation requests, catalog đầu/cuối không đổi. Lượt đầu chọn đúng polo nữ; hai lượt đổi/bỏ ngân sách giữ nhu cầu công sở, không chọn áo ba lỗ. Receipt: `backend/target/chat-v5-full/target/evaluation-high-03.json`. Đây là calibration, không thay cho đủ 24 development hoặc chấm độc lập.

Đang chạy đủ 24 tại `backend/target/chat-v5-full/target/evaluation-current24.json`. Build cache đã đối chiếu hash từng file backend thuộc phạm vi freeze với nguồn hiện tại trước khi chạy. Lượt calibration trước đó có ba lỗi API 503 do provider quá tải; các lỗi này giữ nguyên trong receipt, không đổi thành no-match. Chưa đóng băng hoặc mở hold-out.

Người dùng đã cung cấp key mới và cho phép tiếp tục. Đã thay ở hai cấu hình local được Git bỏ qua; không lưu giá trị key trong tài liệu. Lượt chạy `backend/target/chat-v5-evaluations/20261130-000910-997`, nguồn `33749eeb68d693c7a18a36d259cf03fc22a97834effda5977d8c525d9f92c8ca`, đã chủ động dừng sau khi review DEV-03 phát hiện lựa chọn áo ba lỗ trong câu hỏi áo mặc văn phòng. Dù các assertion type/gender/state qua, kết quả này không được coi là đạt chất lượng. Receipt bị ngắt không được dùng để freeze.

Nguyên nhân tìm thấy: search chấm `contains` trên chuỗi nên từ ngắn có thể khớp giữa từ khác (ví dụ `so` trong `oversize`); từ chung và từ lặp được cộng điểm như dấu hiệu phân biệt. Đã thay bằng khớp từ/cụm từ đầy đủ, loại từ khóa lặp, trọng số inverse document frequency trên tập sản phẩm đủ điều kiện. Không loại sản phẩm khỏi catalog bằng luật hoàn cảnh; AI vẫn đánh giá mức phù hợp. Policy nêu đúng khả năng tìm kiếm từ khóa, yêu cầu dấu hiệu trang phục cụ thể và cho phép chỉ chọn một mẫu tốt. Renderer ghi rõ cả hai mẫu được so giá thay vì “mẫu còn lại” khi có ba thẻ.

Nguồn tiếp theo `01768fefa09e46a3d919331dd8b71bca0d7a8d7560c009b5a21b4b2492d0512d` đang chạy regression và năm hội thoại calibration tại `backend/target/chat-v5-evaluations/20261130-001618-093`. Chưa có manifest đóng băng; không xem assertion tự động thay cho review chất lượng hoặc hold-out.

## Cập nhật 23:51 ngày 29/11/2026

**Chưa nghiệm thu bước 7, chưa đóng băng và chưa mở hold-out.** Các mục phía dưới phần này là lịch sử kiểm thử, không phải chứng nhận nguồn hiện tại.

Nguồn `7d0e5fdfddf539044f3fc076a23975a96c4f28ea87408902236f3097219d691b`: DEV-10 qua riêng; batch 23 hội thoại còn lại có 15 qua, 5 lỗi application/quality và 3 lỗi API (deadline/429). Catalog đầu/cuối không đổi. Receipt: `backend/target/chat-v5-evaluations/20261129-200750-384/target/evaluation.json` và `evaluation-case10-final.json`. Lượt dài này có khoảng gián đoạn thời gian lớn; chưa kết luận nguyên nhân timeout chỉ từ elapsed time.

Các sửa tiếp theo đang được kiểm chứng: trích dẫn nguồn giữ nguyên Unicode và báo rõ trường sai; schema bắt buộc khai báo mảng phủ định; chặn refinement không có thay đổi hoặc câu hỏi; kiểm tra màu/fit phủ định; backend đọc shop trước kết luận thiếu bằng chứng; phản hồi sửa lỗi theo ngữ cảnh phối đồ. Cả hiểu nhu cầu và chọn sản phẩm dùng MEDIUM; cấu hình sinh được lưu/hash riêng. Không sửa gold hoặc nới điều kiện cứng.

Kết quả kiểm tra offline trên nguồn mới: **114 tests, 0 failures, 0 errors, 0 skips, BUILD SUCCESS**, receipt `backend/target/chat-v5-full/v5-latest-gates.log`, kết thúc 23:50:05 +07. Gồm 91 acceptance tests (D01–D60 + 31 hồi quy), 4 native wire, 1 xuất hợp đồng runtime, 1 HTTP/PostgreSQL/Flyway/Redis thật, 6 catalog adapter, 5 controller, 2 phân loại lỗi, 4 Redis store. Bảy tests Python bảo vệ freeze gate cũng qua. Frontend không sửa thêm trong lượt này; kết quả 284 tests/lint/build trước đó chỉ được giữ như bằng chứng cho phần frontend không đổi.

Batch Gemini sửa lỗi `backend/target/chat-v5-evaluations/20261129-234429-056/target/evaluation.json`: DEV-11/13/17/19 qua đủ ba lượt, DEV-22 bị API_FAILURE HTTP 429 ở lượt đầu. Tổng 37 generation requests. Provider báo giới hạn **500 request/ngày Free Tier cho model gemini-3.5-flash-lite** với key mới. Đã dừng gọi live; không đổi model/project, không tự bật billing và không đánh dấu lỗi quota là lỗi không tìm thấy hàng.

Key mới chỉ lưu ở cấu hình local được Git bỏ qua; hai cấu hình khớp nhau. Harness giữ pacing 6 giây, một lần thử ở SDK, tách lỗi API/application/quality. Batch sửa lỗi có source `94f76cb5b5c8c74938864dff049fa33672d8ddac0cd9d23cd4998ca26696eed2`; nguồn mới nhất `33749eeb68d693c7a18a36d259cf03fc22a97834effda5977d8c525d9f92c8ca` có thêm kiểm tra patch null và hồi quy không tự chọn hàng khi AI kết luận sớm. Không trộn hai nguồn để đạt cổng nghiệm thu.

**Còn phải làm khi có quota:** chạy đủ 24 development trên cùng nguồn mới nhất, xử lý mọi lỗi application/quality/API còn lại, tổng hợp transcript/điểm và mới xét freeze. Lệnh: `powershell -NoProfile -File tools/run_chat_v5_evaluation.ps1 -Split development -MaxRequests 400`. Không nạp hold-out ở bước này. Cấu hình/schema/model đã xuất ở `backend/target/chat-v5-full/target/ai-first-contracts`; chưa có manifest đóng băng.

## Lịch sử trước 23:48

**Cập nhật sau bàn giao:** người dùng đã cung cấp khóa mới và cho phép tiếp tục. Đã thay ở hai cấu hình local được Git bỏ qua, không ghi giá trị khóa vào tài liệu. Đang chạy lại development; các kết quả và hash ứng viên ở phần 19:38 bên dưới là lịch sử, chưa phải bản đóng băng hiện tại.

Các sửa sau đó gồm giới hạn reasonCodes được nêu trong schema và feedback có tên trường; sửa nhánh renderer làm mất câu mở đầu; tách suy luận MINIMAL cho extraction và MEDIUM cho tool/selection; rút payload xuống 12 ứng viên với bằng chứng gọn; ghi token usage và kiểm tra catalog đầu/cuối theo JSON có thứ tự khóa ổn định. Không quy riêng các thay đổi chất lượng cho thinking vì schema/renderer cũng đã được sửa trong cùng calibration.

Cấu hình thinking được đối chiếu với [tài liệu Gemini 3.5 Flash-Lite](https://docs.cloud.google.com/gemini-enterprise-agent-platform/models/gemini/3-5-flash-lite?hl=en): MINIMAL hướng đến extraction/routing, mức suy luận cao hơn dùng cho nhiều bước; model này bỏ qua custom temperature. Bản mới dùng nhiệt độ mặc định của provider và lưu riêng hash generation config, không tuyên bố lời AI là deterministic.

Thời điểm cập nhật: 29/11/2026, khoảng 19:38 +07. Nhánh `feature/ai-sales-chatbot`.

**Chưa hoàn tất bước 7, chưa đóng băng và chưa mở hold-out.** Code và kiểm tra offline đã được hoàn thiện; development Gemini trên nguồn cuối còn pending do quota ngày. Không dùng các lượt calibration của nguồn cũ để chứng nhận nguồn mới.

## Kiểm tra offline trên nguồn ứng viên

`backend/target/chat-v5-full/v5-offline-confirmed.log`: **102 tests, 0 failures, 0 errors, 0 skips, BUILD SUCCESS**, Maven exit code 0 (kết thúc 19:37:43 +07). Receipt trước đó ở `v5-offline-final.log` cũng có 102 tests qua; đã chạy riêng Maven để tách exit code khỏi một lệnh Python trước đó gọi sai working directory. Sáu tests Python đã được chạy lại đúng đường dẫn và qua.

| Nhóm | Số tests | Bằng chứng |
| --- | ---: | --- |
| D01–D60 và hồi quy bổ sung | 79 | Ràng buộc, giá/tồn kho, phủ định, profile, nhiều ordinal, mỏ neo/khôi phục/phạm vi size, tổng bộ, budget/cancel |
| Native SDK wire | 4 | Parts/signature/call ID; nhiều FunctionResponse; timeout; HTTP 429 chỉ một request |
| HTTP/SSE + PostgreSQL/Flyway + Redis thật trong container | 1 | Thẻ dùng giá variant, state v5, TTL 2h, tách owner, quantity trừ reserved, replay không gọi provider |
| Owner catalog/inventory adapter | 6 | Category/brand/product/variant inactive, gender thật, giá variant, reserved stock |
| Controller | 5 | Result/done đúng thứ tự; commit lỗi không phát thành công; validation/rate limit |
| Redis session | 4 | Lease, fingerprint, rate, atomic commit bị từ chối |
| Phân loại lỗi | 2 | Tách lỗi model/provider/hạ tầng, không lộ nội dung riêng |
| Export policy/schema đang chạy | 1 | Hợp đồng lấy từ chính class đã biên dịch |

`python tools/test_freeze_chatbot_v5.py -v`: **6 tests qua**. Các trường hợp thiếu case/lượt, khác source/policy/schema/corpus/model/split/catalog và attempt mới lỗi đều không được đóng băng.

Frontend không đổi sau lượt kiểm tra đã ghi: **284 tests, lint và build qua** (`frontend/chatbot-v5-*.log`). Browser thật ở 1440/390/320 px qua (`.local/chat-v5-browser.log`), dùng HTTP giả lập; không phải bằng chứng tư vấn AI.

Full backend trước đó: 714 tests, 0 failures, 1 lỗi khởi động PostgreSQL container, 14 conditional skips; riêng 4 tests checkout đã chạy lại qua. Lượt regression 102 ở trên kiểm tra các thành phần đã thay đổi trên nguồn cuối, không biến lượt full cũ thành một lệnh xanh chưa từng chạy.

## Development thực tế và quota

- Calibration đủ 24 dialogue: **209 generation requests; 15 PASSED, 8 lỗi application/quality, 1 API_FAILURE**. Receipt: `backend/target/chat-v5-verification/target/ai-first-development-final-1.json`. Tên file có chữ `final` không phải chứng nhận đạt.
- Batch sửa lỗi kế tiếp: **64 generation requests; 4 PASSED, 1 QUALITY_FAILURE, 4 API_FAILURE do 429**. Receipt: `backend/target/chat-v5-evaluations/20261129-191321-962/target/evaluation.json`. Các case qua là DEV-08/12/13/14. Sau batch này còn sửa contract tham chiếu nhiều mẫu và schema; do đó cả batch cũng không chứng nhận nguồn cuối.
- Chẩn đoán một request tối thiểu trả HTTP 429, quota ID **`GenerateRequestsPerDayPerProjectPerModel-FreeTier`**, limit **500**, model `gemini-3.5-flash-lite`, `retryDelay=70456s`. Receipt không chứa key: `.local/chat-v5-quota-status.json`.
- Thời điểm quota dự kiến hồi phục: **khoảng 15:00 ngày 30/11/2026, giờ Việt Nam**, suy từ retry delay của provider; không phải bảo đảm dịch vụ.
- Đã dừng gọi live. Không đổi model/project/key, không bật billing và không đánh dấu lỗi API thành no-match. Harness mới dừng sau hai dialogue liên tiếp bị 429 và ghi các ID chưa chạy.

## Sửa nguyên nhân chung sau calibration

- Bỏ boolean fit trùng ý khỏi schema; cờ nội bộ suy từ thuộc tính có dẫn chứng. Không parse lại câu khách bằng regex.
- Required fields được khai báo theo từng DTO. Cách cũ lấy theo tên trường đã vô tình bắt Reference phải có một variantId ngay khi muốn so sánh nhiều mẫu.
- Reference hỗ trợ danh sách ordinal; view lưu các cặp product/variant đã hiển thị. Pin variant chỉ hợp lệ với đúng một sản phẩm đã cấp.
- Tách danh sách tham chiếu khỏi owner của variant và của điều kiện size/màu mỏ neo; đổi sang outfit hoặc restore không áp size áo lên quần.
- Đọc chi tiết là một lần đọc catalog thật, không bắt search lại vô ích. Search ưu tiên cấp bằng chứng của mỏ neo; không làm mất nó do thứ tự từ khóa.
- Giới hạn generation dành chỗ cho quyết định cuối, kể cả sau correction; nhiều function responses được gộp trong một user Content và giữ ID/parts/signature.
- Renderer bỏ lặp tên nhóm hàng; dùng giá/khoảng giá/chênh lệch đã xác thực, giữ lưu ý cần thiết và hiển thị quantity khi tổng bộ tính nhiều đơn vị.

## Hash ứng viên — không phải hash đóng băng

`status=NOT_FROZEN_DEVELOPMENT_PENDING_QUOTA`, lưu tại `.local/chat-v5-offline-candidate.json`:

```text
source  bc1be6f18bae98b6afa7ad29d41c5a771533f69039ffd3d2fae4912253ff8283
policy  c0e79b102ce7da2d06c19c7d69f133ff9065413bf871df63f1e75117b4f74074
schema  d97b965a931f047ae2db0250fc6c9f0df9644f692160ab15ae785681cc8de98d
```

Source hash khớp dấu nguồn của lượt 102 tests. **Chưa có `docs/testing/chat-v5-freeze.json`.** Chạy công cụ freeze hiện bị từ chối vì chưa có receipt development đủ 24 case trên hash này; `--verify` cũng không mở hold-out.

## Tiếp tục sau khi quota phục hồi

1. Xác nhận source bằng `python tools/freeze_chatbot_v5.py --fingerprint`; nếu có sửa code/prompt/schema, chạy kiểm tra phù hợp trên nguồn mới.
2. Chạy **toàn bộ 24** dialogue trên nguồn cuối: `./tools/run_chat_v5_evaluation.ps1`. Không dùng các lượt nguồn cũ để bù case. Đọc gold tự động và review sự phù hợp của kết quả; mọi lỗi cần xử lý trước khi đóng băng.
3. Sau khi đủ: dùng export hợp đồng cùng nguồn, chạy freeze và verify như [định dạng corpus](ai-sales-chatbot-ai-first-corpus-format.md). Công cụ yêu cầu đúng source/policy/schema/model/corpus/catalog và attempt mới nhất của mọi ID đều qua.
4. Khi bước 7 thật sự xong mới báo hash đóng băng và nhận file 24 hold-out của người dùng. Chấm rubric A–E và các lượt lặp rủi ro ở bước 8 theo [hợp đồng](ai-sales-chatbot-ai-first-acceptance.md).

Không merge/push/deploy, không thay catalog bình thường, không sửa file báo cáo Word đang có và không chủ động restart backend của IDE. Khả năng trả lời với Gemini của nguồn cuối vẫn cần kiểm tra live; số tests offline không thay thế phần đó.

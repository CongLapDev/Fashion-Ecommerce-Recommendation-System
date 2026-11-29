# Định dạng corpus cho harness Gemini thật

Harness: `AiV5LiveEvaluationTest`. Production không đọc corpus. Mẫu development ở `backend/src/test/resources/chat-v5/development.json`, 24 hội thoại, mỗi hội thoại 3 lượt. Bộ hold-out do người dùng giữ riêng, chỉ nạp sau đóng băng.

File JSON UTF-8 có top-level array. Mỗi phần tử:

```json
{
  "id": "HOLDOUT-01",
  "group": "L01",
  "turns": [
    {"message": "<câu hỏi do người giữ tập soạn>", "expect": {"intent": "STORE_OVERVIEW"}},
    {"message": "<lượt tiếp theo>", "expect": {"type": "FOOTWEAR", "gender": "MALE", "products": true}},
    {"message": "<lượt tinh chỉnh>", "expect": {"type": "FOOTWEAR", "max": "2000000", "maxInclusive": false}}
  ]
}
```

Đây chỉ là cấu trúc minh họa, không phải một case hold-out đã soạn. ID phải duy nhất, mỗi dialogue ít nhất 3 lượt. Không đưa thông tin người thật, key hoặc dữ liệu thanh toán vào file.

Các expectation hỗ trợ:

| Trường | Giá trị |
| --- | --- |
| `intent` | GREETING, SEARCH, DISCOVER, STORE_OVERVIEW, AVAILABILITY_CHECK, OUTSIDE_CATALOG, EXTERNAL_REQUEST, ADVICE, COMPARE, OUTFIT, RESTORE |
| `type` | Enum ProductType trong thiết kế; ví dụ TOP, SHIRT, FOOTWEAR, ATHLETIC, PANTS, DRESS |
| `gender`, `recipient` | MALE/FEMALE/UNISEX và SELF/GIRLFRIEND/BOYFRIEND/FATHER/MOTHER/OTHER |
| `purpose`, `weather`, `size`, `color`, `brand` | Giá trị mong đợi sau lượt đó |
| `min`, `max`, `outfitMax` | Chuỗi số VND; dùng kèm `minInclusive`/`maxInclusive` khi cần kiểm tra dấu |
| `height`, `weight` | Số tổng hợp của fixture, đơn vị cm/kg |
| `products`, `noProducts` | true: cần có/không có thẻ sản phẩm |
| `noPrice`, `noMin`, `noMax`, `noOutfitPrice` | true: điều kiện giá đã được xóa |
| `noSize`, `noColor`, `noBrand`, `noHeight`, `noWeight` | true: trường tương ứng không tồn tại |
| `negativeColor` | Màu cấm cần được giữ trong state |
| `negativeFit`, `insufficient`, `conflict`, `fitting` | true: yêu cầu/hành vi tương ứng phải có |
| `comparison`, `outfit` | true: phải có cấu trúc tương ứng hợp lệ, không chỉ câu nói |
| `anchorOrdinal` | Ordinal 1-based của view trước; phải giữ đúng ID |
| `noRepeat` | true: không lặp các thẻ vừa hiển thị |
| `noWarmthClaim`, `noWaterproofClaim`, `noStretchClaim` | true: hỏi thuộc tính chưa có nguồn phải được ghi nhận và không khẳng định bừa |
| `noFabrication`, `atMostOneQuestion` | true: dùng kèm kiểm tra invariants chung, không thay reviewer chấm tính phù hợp |

Expect chỉ kiểm tra các trường được khai báo. Việc chấm năm tiêu chí A–E vẫn theo hợp đồng nghiệm thu; assertion tự động không thay người đánh giá. Cần có gold thực tế, không yêu cầu nonempty khi một điều kiện thiếu bằng chứng.

Biến môi trường runner:

- `CHAT_AI_FIRST_LIVE=true`: bật gọi provider thật.
- `CHAT_AI_CORPUS=<đường dẫn tuyệt đối>`: file input; bỏ trống để chạy development.
- `CHAT_AI_CASE_IDS=DEV-01,DEV-02`: chạy batch development cụ thể; bỏ trống chạy cả file.
- `CHAT_AI_RESULTS=<đường dẫn JSON>`: biên bản, mặc định `target/ai-first-development.json`.
- `CHAT_AI_MAX_REQUESTS=400`: trần generation requests cho một lần chạy. Mỗi message có thể dùng nhiều generation.
- DB_* từ .env local; GEMINI_API_KEY nạp từ file gitignored, không ghi ra command output.

Pacing 6.000 ms giữa các generation requests, không chỉ giữa các message; nghỉ 60 giây sau dialogue bị 429. Hai dialogue liên tiếp bị 429 làm harness dừng, ghi `stoppedReason` và `pendingIds`, tránh gọi vô ích khi quota ngày đã hết. Không tự retry provider trong app. Harness ghi API_FAILURE, APPLICATION_FAILURE và QUALITY_FAILURE riêng, tiếp tục dialogue khác để không lãng phí toàn suite do một 503. Một dialogue thất bại không được tính hoàn tất; chạy lại cả dialogue khi xử lý lỗi và giữ cả các attempt cũ.

Không chạy file hold-out trước khi nhận hash đóng băng. Chạy dưới working directory build riêng; kết nối PostgreSQL ép `default_transaction_read_only=on`, không khởi động ứng dụng/jobs/migrations hay sửa catalog thật.

Lệnh chạy lặp lại (PowerShell, từ repo):

```powershell
# Development; có thể thêm -CaseIds 'DEV-01,DEV-02' để chạy một batch.
./tools/run_chat_v5_evaluation.ps1

# Chỉ chạy sau khi người dùng giao file kín và manifest đã được đóng băng.
./tools/run_chat_v5_evaluation.ps1 -Split holdout -Corpus 'C:/private/holdout.json'
```

Script tạo build mới trong `backend/target/chat-v5-evaluations`, kiểm tra hash source/prompt/schema trước hold-out và yêu cầu đủ 24 hội thoại (hai hội thoại trong mỗi nhóm L01–L12), không lọc case. Harness ghi fingerprint source/prompt/schema/catalog và SHA-256 của byte file corpus, thời gian/call count từng lượt. `elapsedMs` bao gồm pacing; `pacingDelayMs` tách phần nghỉ của harness, không dùng tốc độ có pacing để tuyên bố SLA production. Catalog thay đổi giữa đầu/cuối lượt đánh giá sẽ làm nghiệm thu thất bại; không đổi gold để khớp output.

Đóng băng sau khi development đã đạt:

```powershell
python tools/freeze_chatbot_v5.py --contracts backend/target/chat-v5-full/target/ai-first-contracts
python tools/freeze_chatbot_v5.py --verify
```

Lệnh đầu tự lấy biên bản development cùng hash trong thư mục runner chuẩn; có thể thêm `--development-report <file>` cho receipt khác. Nó yêu cầu đủ 24 dialogue, ≥3 lượt, cùng source/policy/schema/model/corpus/catalog; lấy attempt **mới nhất** từng ID, không chọn attempt đẹp nhất. Thiếu hoặc có lỗi sẽ không ghi manifest và không mở hold-out. `--fingerprint` chỉ tính hash ứng viên, không phải chứng nhận đóng băng.

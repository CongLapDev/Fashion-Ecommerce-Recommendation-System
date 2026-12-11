# Chatbot tư vấn bán hàng: thiết kế, triển khai và vận hành

Cập nhật ngày 11/12/2026. Đây là tài liệu đọc chính thức duy nhất của chức năng chatbot, tổng hợp các bản thiết kế, kế hoạch và báo cáo từ khi bắt đầu đến khi người dùng xác nhận **test thủ công trên UI đạt**. JSON schema, corpus và biên nhận máy đọc được giữ riêng để kiểm chứng; các báo cáo Markdown từng đợt đã được thay bằng tài liệu này.

## 1. Mục tiêu và phạm vi

Khách diễn đạt tự nhiên; chatbot hiểu nhu cầu, tìm sản phẩm thật của cửa hàng, giải thích ngắn gọn và tiếp tục hỏi khi cần. Bot chỉ giới thiệu hàng trong shop, không tìm Google hay dẫn sang sản phẩm bên ngoài. Dữ liệu thiếu phải được nói rõ, không đoán thuộc tính hoặc size vừa người.

Các khả năng hiện có: giới thiệu nhóm hàng, tìm theo nhu cầu, tinh chỉnh màu/size/giá/giới tính/thương hiệu, xem thêm không lặp, tham chiếu mẫu đã xem, so sánh, hỗ trợ phối đồ trong ngân sách, hướng dẫn size và liên hệ quản trị viên. Giá/tồn kho được đọc lại trước khi trả thẻ. Chat không giữ hàng.

Người dùng đã xác nhận trải nghiệm UI đạt ngày 11/12/2026. Đây là nghiệm thu thủ công của người dùng; không đồng nghĩa đã đạt mọi câu tiếng Việt, SLA production hoặc bài hold-out độc lập.

## 2. Quá trình hình thành và những quyết định quan trọng

| Giai đoạn | Vấn đề gặp phải | Quyết định và bài học |
| --- | --- | --- |
| Khởi đầu: Gemini + SSE | Lo bot gợi ý hàng ngoài cửa hàng khi dùng Internet | Tắt Search Internet. Việc tắt search không đủ chống bịa; mọi sản phẩm/giá/stock phải có bằng chứng DB |
| Các bản đầu | Tìm theo tên/từ khóa và state chắp vá khiến sai nhóm hàng, giữ màu/size ngầm | Tách hiểu ngôn ngữ khỏi thực thi điều kiện; dữ liệu hội thoại thuộc backend, không dùng regex tiếng Việt để ghi đè AI |
| v2–v4 | Chọn biến thể tùy ý, lặp mẫu, gợi ý không hợp dịp mặc; lời thoại đều đều | Hiển thị size còn hàng, chưa khẳng định vừa người; phân biệt nhu cầu mới/tinh chỉnh/xem thêm và điều kiện bắt buộc/sở thích |
| AI-First | Quy tắc cứng và mẫu câu làm AI không thể tư vấn thực sự | Native multi-turn function calling; AI đề xuất patch và lựa chọn, backend xác thực. Engine/DTO/harness cũ v1–v4 đã được loại bỏ |
| Tự nhiên hóa đầu ra | Chỉ ghép mẫu câu không thể hiện được lý do chọn và khác biệt | Ban đầu chọn Verified Rendering mức A. Sau phê duyệt tiếp theo, cho phép narrative có dẫn chứng, kiểm tra bằng AiNarrativeGuard; thẻ và câu dự phòng vẫn do backend dựng |
| Nhiều provider | Gemini free bị 429/503; gọi thêm provider vẫn chậm hoặc bị chặn | Thêm adapter Groq/OpenRouter, FREE_ONLY, quota/circuit. Không xoay key hay tăng quota giả để ép chạy |
| Checkpoint và phục hồi | Fallback hiểu lại từ đầu, đổi nhu cầu; FINISH lỗi dù DB đã có hàng | Giữ state đã xác thực trong turn; mở native history mới khi đổi provider, đọc DB mới. Hết AI khả dụng ở bước cuối thì trả kết quả DB an toàn |
| Tìm toàn catalog, Pha 1 | Enum ProductType/mapping bỏ sót ba lỗ, short và danh mục mới | PostgreSQL 16 + unaccent, nhóm cụm đồng nghĩa và bộ lọc độc lập. Chưa thêm pgvector/ONNX; không sửa storefront search/recommendation |
| Hoàn thiện hội thoại | Nhóm từ rỗng, phạm vi không nhất quán, hỏi lại điều vừa nói, payload lịch sử phình | Lỗi chỉ đúng field, bằng chứng danh mục trước search, funnel loại ứng viên, phản hồi trống có ngữ cảnh, projection lịch sử gọn |

Các lỗi không được khắc phục bằng danh sách từ khóa riêng cho từng câu demo. Ví dụ mô tả quần dài có thể nhắc “quần short” để phối đồ: đó không chứng minh sản phẩm là short. Quy tắc xác định mặt hàng phải dùng bằng chứng tên/danh mục, áp dụng toàn catalog.

## 3. Kiến trúc hiện tại

```mermaid
flowchart TD
    UI[ChatWidget và useChatbot] -->|POST /v1/chat/stream| C[ChatController: token, IP limit, Redis lease]
    C --> S[ChatService: điều phối và checkpoint]
    S --> R[ChatProviderRegistry]
    R --> G[GuardedChatModel: FREE_ONLY, quota, circuit, usage]
    G --> A[Gemini native / OpenAI-compatible Groq và OpenRouter]
    A --> U[understand_turn]
    U --> N[AiNeedReducer: nguồn, revision, state hợp lệ]
    N --> T[AiCatalogTools qua shared/read]
    T --> DB[Catalog, biến thể và inventory PostgreSQL]
    T --> F[finish_consultation]
    F --> FG[AiFactGuard và AiNarrativeGuard]
    FG --> V[AiVerifiedRenderer: thẻ thật và lời dự phòng]
    V -->|SSE result/done| UI
    S -. lỗi provider sau hiểu nhu cầu .-> CP[Giữ checkpoint, native turn mới, đọc DB mới]
    CP --> FG
```

`recommendation` vẫn độc lập. Chat gọi read port cho gợi ý mở; tìm tiêu chí cụ thể dùng catalog/inventory. Không inject repository xuyên module vào chatbot.

Một lượt phổ biến có hai generation: **UNDERSTAND → backend đọc DB → FINISH**. Câu chào, ngoài phạm vi hoặc thao tác được server xác thực có thể kết thúc sớm. So sánh/phối đồ có thể cần thêm tool read trong giới hạn số bước/deadline. SSE không làm model nhanh hơn; nó báo tiến trình thật để khách không thấy giao diện đứng yên.

### Các thành phần cần đọc trong source

Đường dẫn Java bắt đầu bằng `backend/src/main/java/com/conglapdev/fashionecommerce/`:

| Thành phần | Trách nhiệm |
| --- | --- |
| `chat/ChatController`, `RedisChatSessionStore` | SSE, xác thực phiên, idempotency, lease/commit atomic, TTL và IP rate limit |
| `chat/ChatService` | Quy trình, patch, checkpoint, deadline, fallback, phục hồi và replay |
| `chat/AiChatTypes`, `AiNeedReducer` | Need/Patch/State/View, profiles người nhận, revision và nguồn điều kiện |
| `chat/ChatPolicy`, `AiSchemas`, `ChatToolDefinitions`, `ChatArgumentsValidator` | Chỉ dẫn theo pha, wire schema riêng provider, kiểm tra JSON đầy đủ tại backend |
| `chat/AiCatalogTools`, `shared/read/ChatCatalogReader`, `catalog/service/ChatCatalogAdapter` | Tìm toàn catalog, bằng chứng, thứ tự giá, cursor, loại mẫu đã xem và funnel |
| `inventory/service/ChatInventoryAdapter` | Stock ở cấp biến thể và số lượng thực dùng |
| `chat/AiFactGuard`, `AiNarrativeGuard`, `AiVerifiedRenderer`, `ChatDegradedPlan` | Xác thực và dựng kết quả an toàn |
| `chat/ChatModel`, `GeminiChatModel`, `OpenAiCompatibleChatModel` | Ranh giới provider và native tool history |
| `chat/ChatProviderConfiguration`, `ChatProviderRegistry`, `GuardedChatModel`, `ProviderQuotaGuard`, `ChatFreeOnlyPolicy`, `ChatUsageRecorder` | Cấu hình, fail-closed, quota/circuit, chuyển provider, log usage |
| `frontend/src/components/ChatWidget.tsx`, `hooks/useChatbot.ts`, `api/chatbot.ts`, `utils/sse.ts` | Giao diện, phiên tạm và đọc stream |

## 4. Hợp đồng hiểu nhu cầu và tìm kiếm

State là snapshot server sở hữu, không phải transcript tùy ý của model. Patch dùng revision và nguồn của tin nhắn hiện tại; sourceId không được dùng lại từ lịch sử. Giá trị được kiểm tra type/enum/range, không tự suy size từ chiều cao/cân nặng.

- NEW_SEARCH tạo nhu cầu mới; REFINE giữ phần không thay đổi; CLEAR_FILTER chỉ bỏ điều kiện được yêu cầu.
- CHANGE_RECIPIENT tách hồ sơ người nhận; tránh mang size/số đo của người trước sang người sau.
- EXPAND_MORE giữ query, loại các sản phẩm đã hiển thị; đổi điều kiện phải dùng refine.
- COMPARE/OUTFIT/RESTORE dùng View, ordinal và ID do server đã lưu. Backend giữ nguyên dữ liệu đầy đủ để khôi phục/kiểm tra dù model chỉ thấy projection gọn.

Giới tính, size, màu, thương hiệu, loại hàng bằng cụm từ, khoảng giá có/không gồm biên, phủ định, anchor và ngân sách cả bộ là điều kiện phải giữ. “Đi làm/lịch sự/trẻ trung” thường là sở thích đánh giá trên bằng chứng, không phải điều kiện literal tự loại hết hàng. Yêu cầu bắt buộc vẫn không được tự nới.

### CatalogQuery

```json
{
  "text": "nhu cầu đã hiểu",
  "requiredGroups": [["áo ba lỗ", "áo sát nách", "tank top"]],
  "excludedPhrases": [],
  "preferredPhrases": [],
  "sourceId": "<ID nguồn trong tin nhắn hiện tại>"
}
```

AND giữa các nhóm, OR giữa các cụm đồng nghĩa trong một nhóm. Nhóm đầu xác định mặt hàng trong tên/danh mục; nhóm sau xét đặc điểm ở tên/danh mục/style/material/tags. Mô tả là tham khảo cho sở thích và lời tư vấn, không xác nhận mặt hàng hay tính năng vật lý.

Tìm rộng dùng `requiredGroups: []`; **`[[]]` là lỗi**. Backend báo đúng field, yêu cầu sửa tối đa một lần; không âm thầm xóa nhóm bắt buộc. Query mới có `searchPlan.categorySlugs` là bằng chứng phạm vi từ danh mục thật, không trở thành filter SQL. `ProductType` còn cho phiên cũ/vai trò phối đồ, không là cổng loại sản phẩm cho truy vấn mới.

SQL dùng bind parameters, unaccent và cụm literal, không thực thi SQL/regex do model viết. Gender/brand/giá được đẩy xuống SQL; backend vẫn kiểm tra alias size/màu, biên giá, phủ định, anchor và stock. Giá trên thẻ lấy từ **biến thể**, không suy từ giá product.

### Phạm vi và câu trả lời trống

- OUTSIDE_CATALOG: mặt hàng ngoài ngành kinh doanh; câu chuẩn nói rõ không kinh doanh, không hỏi kiểu dáng.
- NO_EXACT_MATCH: thuộc ngành nhưng chưa tìm được mẫu đủ điều kiện; giải thích phần chưa đáp ứng và tiếp tục tư vấn.
- VARIANT_UNAVAILABLE: lựa chọn yêu cầu không còn hàng; không mời mua biến thể khác như thể đã đúng size/màu.
- INSUFFICIENT_EVIDENCE: thiếu bằng chứng cho một thuộc tính, không đồng nghĩa mọi tư vấn đều bất khả thi.
- Lỗi provider/tool không được biến thành kết luận shop không có sản phẩm.

Nếu DB có ứng viên hợp lệ, bot có thể giới thiệu kèm giới hạn phù hợp; nếu ý nghĩa mơ hồ, hỏi một câu tập trung. Câu dự phòng bám giá/màu/size/stock/đặc điểm đã chốt, không quay lại hỏi khách cần loại trang phục gì khi đã rõ.

## 5. Bằng chứng và bảo vệ đầu ra

`AiFactGuard` kiểm tra ID trong ledger của turn, facts thuộc đúng variant, giá/stock mới nhất, hard constraints, giá cực trị theo phạm vi và tổng outfit theo số lượng. Một NativeTurn chỉ dùng một provider. Không stream raw token chưa xác thực ra khách.

Tên, giá, ảnh, size/màu và link chi tiết của thẻ do backend lấy từ DB. Narrative phải gắn với sản phẩm/fact/referenceQuote đã cấp; `AiNarrativeGuard` chặn cấu trúc/dữ kiện/giá/link và khẳng định ngoài bằng chứng theo các kiểm tra hiện có. **Không tuyên bố đã chứng minh toàn bộ ngữ nghĩa của mọi câu AI tự viết.**

Chất liệu/co giãn/chống nước/giữ ấm/vừa người không được tự khẳng định từ kiến thức huấn luyện. Mô tả quảng cáo không tự trở thành thuộc tính xác nhận. So sánh giá phải dùng dữ liệu hiện tại; không gọi mẫu là đắt nhất toàn shop nếu chỉ đọc một phần.

Schema wire gửi Gemini đơn giản hơn schema backend để tránh HTTP 400 do grammar lồng ghép: bỏ các nhánh/ràng buộc gây phình grammar, giữ type/enum/properties/required/items. Backend vẫn kiểm tra đầy đủ. Ở FINISH, optional root field có null được chuẩn hóa thành vắng mặt; trường bắt buộc null/thiếu và ID/fact sai vẫn bị từ chối. Native Gemini giữ nguyên Content/parts/thought signatures, không ghép tool result thành prompt văn bản mới.

## 6. Fallback, checkpoint và tính liên tục

Khi UNDERSTAND hợp lệ, ChatService giữ checkpoint trong turn hiện tại. Nếu provider sau đó lỗi recoverable, đóng native turn cũ, chọn provider tiếp theo, mở native history mới với state đã chốt và **đọc DB mới**. Không hiểu lại từ đầu, không chuyển history/tool call đang dở giữa hai provider, không commit state dở dang.

Nếu mọi AI khả dụng lỗi ở bước cuối nhưng DB đã có dữ liệu, chọn tối đa 2–3 sản phẩm qua cùng fact guard và trả câu trung tính. Không dùng dữ liệu cũ để bù cho một lượt chưa hiểu được nhu cầu. Cancellation, deadline, auth và lỗi logic không được retry vô hạn. Request có deadline chung 50 giây, chừa thời gian kiểm tra DB/phục hồi; fallback không nhân deadline.

Phiên Redis TTL hai giờ; Lua bảo vệ lease/atomic commit và replay. X-Chat-Token/ownership/IP rate limit giữ nguyên. Transcript mới trên frontend phải đi với session mới, tránh giao diện trống nhưng điều kiện cũ còn chạy ngầm. Phiên cũ thiếu field mới được đọc tương thích; phiên không thể nâng cấp an toàn phải yêu cầu bắt đầu lại rõ ràng, không reset toàn bộ Redis.

Projection gửi model chỉ giữ hai message gần nhất, tối đa 240 UTF-16 units/message; không cắt message và nguồn hiện tại. View lịch sử giữ ID/thứ tự nhưng bỏ bản sao need/query/searchPlan/variants; tên cũ được rút gọn, tham chiếu mơ hồ phải hỏi lại. State/Views/Transcript đầy đủ vẫn ở server.

## 7. Cấu hình provider và vận hành

Key chỉ ở backend: biến môi trường hoặc `.env`/`.local/chatbot-secrets.properties` được gitignore. Spring import hỗ trợ chạy từ repo hoặc thư mục backend; biến môi trường có thể ghi đè. Không ghi key trong frontend, Docker build args, tài liệu, log hoặc biên nhận.

```properties
CHAT_PROVIDER=gemini
CHAT_FALLBACK_PROVIDERS=groq,openrouter
FREE_ONLY=true
GEMINI_API_KEY=<nạp riêng, không commit>
GEMINI_MODEL=gemini-3.5-flash-lite
GEMINI_FREE_PLAN_CONFIRMED=true
GEMINI_FREE_VERIFIED_ON=YYYY-MM-DD
```

Giá trị confirmation chỉ được đặt sau khi thật sự kiểm tra account; ngày xác minh không quá bảy ngày. Mỗi fallback phải tự đủ key, official endpoint, exact model allowlist và điều kiện FREE_ONLY; key không chứng minh tài khoản miễn phí. OpenRouter còn yêu cầu xác nhận không BYOK, paid preset/plugin/override hay tự nạp tiền; app kiểm tra metadata zero-price, gửi giới hạn giá bằng 0 và không bật paid routing. Không dùng auto router để né chính sách.

| Provider | Cấu hình/giới hạn đáng chú ý |
| --- | --- |
| Gemini | Mặc định ứng dụng; quota phải đối chiếu đúng project/model trên AI Studio. Ví dụ `.env.example` 15 RPM/250.000 TPM/500 RPD là mức chủ dự án xác nhận ngày 10/12, không phải quota Free chung. Fallback mặc định trong code vẫn bảo thủ; TPD là trần an toàn nội bộ |
| Groq | `openai/gpt-oss-120b`, reserve output mặc định 896; cấu hình đã kiểm tra có 8.000 TPM. Một lượt có nhiều request, không lấy quota request làm số lượt chat |
| OpenRouter | Exact model `:free` thuộc allowlist, ví dụ `nvidia/nemotron-3.5-super-vl:free`; timeout 28 giây, dùng chung deadline; output mặc định 2.048. Free request bucket chia sẻ theo account |

Các model là cấu hình đã triển khai, không phải khuyến nghị rằng quota/availability sẽ giữ nguyên trong tương lai. Các override reasoning chỉ được bật trên profile đã xem xét. Cấu hình đầy đủ ở `.env.example`, `application.yml` và `ChatProviderConfiguration`.

Quota guard Redis reserve RPM/TPM/RPD/TPD trước generation, reconcile theo actual usage sau khi có kết quả; usage thiếu không được coi bằng 0. Ước lượng OpenAI-compatible là `ceil(UTF-8 payload bytes / 3) + 128`, cộng output reserve. Nó **không phải tokenizer/usage thực tế**. Các key chung account phải giữ cùng QUOTA_ACCOUNT_GROUP, không xoay nhóm/key để né hạn mức.

Circuit phân biệt RATE_LIMITED, QUOTA_EXHAUSTED, AUTH_FAILED, TEMPORARILY_UNAVAILABLE, DISABLED. 429/Retry-After, cooldown 503 và chờ ngắn có deadline/cancellation được xử lý có giới hạn. Không xóa consumption counters hoặc phiên khách để làm hết lỗi. Auth/cấu hình phải sửa nguyên nhân trước khi vận hành lại.

### Đọc log

| Log/lỗi | Cách hiểu và hành động |
| --- | --- |
| `Chat AI usage` | Theo turnId/provider/phase/requestSequence; phân biệt actual tokens với reservationEstimate |
| `requests=0`, `PROVIDER_TOKEN_RESERVATION_TOO_LARGE` | Payload dự kiến vượt trần; không kết luận provider đã hết quota, và chờ sang phút mới không làm payload nhỏ lại |
| `PROVIDER_QUOTA_BLOCKED` | Counter/circuit chặn admission; xem limit và retryAfter trước khi tăng cấu hình |
| 503/504/timeout | Provider không sẵn sàng/chậm, không phải hết hàng và không luôn là quota |
| `ARGUMENTS_*_<FIELD>` | Đầu ra model sai hợp đồng; xem field và feedback, không vô hiệu hóa validator |
| `Chat provider fallback` | Provider cũ/mới và lý do; kiểm tra bước sau có giữ checkpoint hay không |
| `Chat catalog search` | Query đã làm sạch và funnel loại ứng viên theo từng tầng |

Funnel đếm **biến thể bị loại lần đầu**, gồm nhóm mặt hàng, đặc điểm, loại trừ, gender, brand, giá, size, màu, stock, textRequirements, context và thiếu bằng chứng. Không cộng chúng như các nguyên nhân độc lập hoặc gọi số biến thể là số sản phẩm. Chỉ log từ vựng catalog đã chuẩn hóa; token lạ, số/email/link được che `[redacted]`, không log raw message/source quote/body profile/key.

## 8. Giao diện và liên hệ quản trị viên

Tiêu đề là “Tư vấn”. SSE hiển thị trạng thái ngắn, tự nhiên và gắn với thao tác thật: đọc yêu cầu, tìm mẫu, xem thông tin; không hiển thị bước kỹ thuật x/3, schema hoặc tên tool. Bấm thử lại là gửi lại lượt thất bại có kiểm soát, không thay thế việc chữa nguyên nhân backend.

Phần liên hệ quản trị viên cung cấp gọi điện/Zalo **0967317150**, Telegram **https://t.me/Lapdzvll**, với icon và điều khiển đóng/menu rõ ràng. Đây là liên hệ để khách tự mở ứng dụng, không phải hệ thống tự gửi tin cho quản trị viên. Không nhầm link liên hệ này với link mua sản phẩm ngoài shop.

## 9. Kiểm thử và bằng chứng

Ba mức bằng chứng được tách riêng:

1. Test xác định/mock và PostgreSQL/Redis test cô lập: hard constraints, ID/facts/stock/giá, ngân sách outfit, state, MORE, scope, schema, SSE, fallback, token accounting và cancellation.
2. API thật có budget được duyệt: xác nhận SDK/schema/usage và chấm chất lượng trên nguồn/catalog đã ghi fingerprint; không tự bật khi chạy Maven.
3. UI: người dùng xác nhận test thủ công đạt ngày 11/12/2026; khi sửa sau này cần kiểm tra hội thoại mới, không chỉ các câu từng lỗi.

Mốc trước cleanup bàn giao: **953 backend test tổng, 941 pass, 12 opt-in skipped; 295 frontend test pass; lint/build pass**. Catalog READ ONLY kiểm tra 20 nhóm trên 300 sản phẩm/2.340 biến thể, dữ liệu không đổi trong lượt chạy. Biên nhận: `docs/testing/evidence/chat-continuity-20261211/acceptance.json` và `catalog-read-only.json`. Đây là snapshot, không là số lượng hàng cố định.

Gate Gemini Pha 1 chạy thật UNDERSTAND→FINISH bằng **2/4 request được phép**, trả hai sản phẩm, không degradation, catalog không đổi. Biên nhận `docs/testing/evidence/chat-phase1/gemini-gate1-20261210.json`; không dùng smoke test này để tuyên bố đã pass mọi hội thoại.

Test 8 lượt trên mỗi adapter Groq/OpenRouter với 25 danh mục và view lịch sử qua HTTP localhost xác nhận giữ điều kiện/tham chiếu và FINISH `narrative:null`. Groq input reservation estimate ở tám lượt là **5.681, 5.534, 5.427, 5.320, 5.213, 5.106, 4.999, 4.999**. Đây là ước lượng theo byte trên mock wire, không phải usage API thật, và không chứng minh cả tám lượt nằm dưới 8.000 TPM trong cùng một phút. Test hai bước cùng Redis minute dùng actual fixture lịch sử 2.650 + reserve FINISH 5.190 = 7.840; không thay số fixture bằng lời khẳng định về model hiện tại.

### Chạy lại kiểm tra

```powershell
# Từ backend: các test live/opt-in mặc định không chạy.
mvn -o -B test

# Từ frontend:
npm test
npm run lint
npm run build

# Từ repo: kiểm tra công cụ freeze và catalog chỉ đọc, không inference.
python -m unittest discover -s tools -p test_freeze_chatbot_v5.py
./tools/run_chat_phase1_catalog_check.ps1
```

Nếu backend IDE đang dùng target, build từ snapshot độc lập và ghi log; không xóa target/DB/Redis đang phục vụ để làm test pass. Live provider, browser, sandbox payment và benchmark/load là opt-in riêng; công khai số skip.

### Development và hold-out

Production không đọc corpus. `backend/src/test/resources/chat-v5/development.json` có 24 hội thoại development; các tập regression nhỏ hơn phục vụ lỗi đặc thù. Một dialogue là JSON UTF-8 `{id,group,turns:[{message,expect},...]}`, ID duy nhất, tối thiểu ba lượt. `expect` hỗ trợ intent/type/gender/recipient, bounds, size/màu, body metrics, products/noProducts, comparison/outfit, anchorOrdinal/noRepeat và các điều kiện không bịa. Các mã/type cũ là hint; không lấy assertion type làm bằng chứng đủ về độ phù hợp sản phẩm.

Đánh giá riêng: hiểu nhu cầu mới, giữ/đổi ngữ cảnh, chọn/so sánh/phối đồ, giải thích hữu ích, giữ ràng buộc và phân biệt lỗi API với lỗi chất lượng. Tập hold-out do người khác giữ, 24 dialogue với hai dialogue trong mỗi nhóm L01–L12. Không mở để chỉnh prompt. Lịch sử từng có nhiều ca development đạt rồi source đổi hoặc quota làm dừng; **không cộng các kết quả khác nguồn thành chứng nhận source hiện hành**. Chưa có biên nhận formal hold-out hoàn tất cho bản bàn giao này.

```powershell
# Chỉ chạy sau khi được duyệt budget API thật và xác minh Free Plan:
./tools/run_chat_v5_evaluation.ps1 -Provider gemini -AllowLive -MaxRequests 4 -CaseIds DEV-01 -FirstTurnOnly

# Khi đủ bằng chứng development và contract exports:
python tools/freeze_chatbot_v5.py --contracts <thu-muc-contract-export>

# Chỉ sau freeze đúng source/policy/schema/provider/model/config:
./tools/run_chat_v5_evaluation.ps1 -Provider gemini -Split holdout -Corpus <file-kin> -AllowLive -MaxRequests <budget>
```

Runner có budget/pacing hữu hạn, catalog READ ONLY, fingerprint trước/sau và phục hồi biến môi trường process. `DEGRADED` không được tính như một dialogue chất lượng pass để mở freeze. Harness/contract JSON cần giữ dù các báo cáo Markdown cũ đã được hợp nhất.

## 10. Bảo trì sau nghiệm thu

- Khi gặp lỗi mới, đối chiếu turnId ở usage, scope/query, funnel, fallback và kết quả; xác định lỗi ngôn ngữ, protocol, dữ liệu hay provider trước khi sửa.
- Dùng test replay/mock cho cấu trúc đã bắt được; bổ sung hội thoại nhiều lượt và cách diễn đạt mới. Không thêm regex ghi đè ý định để chữa từng câu.
- Đọc lại DB trước thẻ/replay; không đổi schema catalog hoặc suy thuộc tính từ mô tả chỉ để tạo kết quả.
- Chỉ nâng SDK/model/thêm embedding khi có lỗi hoặc thiếu recall đo được. Pha 2 pgvector/embedding chưa triển khai; nếu làm cần đánh giá thêm index, đồng bộ, tài nguyên và chất lượng tiếng Việt.
- Quota free vẫn có thể hết hoặc provider lỗi. Ba provider giảm ảnh hưởng nhưng không tạo hạn mức vô hạn. Không cam kết “hiểu mọi câu” hoặc ổn định production chỉ từ UI/manual và mock.
- Bản cleanup giữ tương thích phiên và guard; bỏ nhánh không thể chạy, import thừa và tài liệu lỗi thời, không xóa lớp đang bảo vệ dữ kiện hoặc bài test hồi quy.

### Kiểm chứng bản cleanup chuẩn bị bàn giao

Kiểm thử trên bản sao xuất từ **Git index**, không lấy các thay đổi ngoài chatbot đang còn ở worktree: **951 backend test tổng, 940 pass, 11 opt-in skipped; 295 frontend test pass; lint/build pass; 12 test công cụ freeze pass**. Các test hiệu năng luận văn chưa thuộc Git không được đưa vào đợt bàn giao, nên số tổng khác mốc worktree 953 ở trên. Không gọi API AI thật thêm sau khi người dùng nghiệm thu UI.

[Biên nhận cleanup và danh sách skip](testing/evidence/chatbot-delivery-20261211.json) ghi tree/fingerprint đã kiểm tra, phạm vi và kết quả. Các nhánh không thể chạy và import thừa đã bỏ; renderer được làm phẳng mà không đổi hành vi. Các guard, read port và lớp tương thích phiên vẫn có consumer nên được giữ. SHA bàn giao được đối chiếu với remote trong bước Git delivery; không lấy commit local làm bằng chứng đã push.

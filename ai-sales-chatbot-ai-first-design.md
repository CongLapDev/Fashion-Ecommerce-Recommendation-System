# Thiết kế AI Sales Chatbot: AI-First Reasoning + Mức A Verified Rendering

Trạng thái: **ĐÃ ĐƯỢC NGƯỜI DÙNG DUYỆT — đang triển khai bước 1–7**. Ngày 29/11/2026. Nhánh hiện tại: `feature/ai-sales-chatbot`. Tiến độ và bằng chứng nằm trong [nhật ký triển khai](ai-sales-chatbot-ai-first-implementation.md).

Yêu cầu này thay thế hướng mở rộng regex của v4. Giai đoạn thiết kế đã kết thúc sau khi được duyệt; các mô tả “chưa chạy/chưa triển khai” bên dưới là bằng chứng tại thời điểm thiết kế, không phải trạng thái kiểm thử hiện tại. Phạm vi duyệt gồm 60 tình huống xác định và 24 hội thoại development Gemini thật, sau đó đóng băng và báo hash. Bước 8 chờ 24 hội thoại hold-out riêng do người dùng cung cấp. Không sửa dữ liệu catalog bình thường; không merge/push/deploy.

Tài liệu đi kèm:

- [Khảo sát catalog thật và ảnh hưởng đến thiết kế](docs/testing/ai-sales-chatbot-ai-first-catalog.md).
- [Hợp đồng nghiệm thu hai tầng](docs/testing/ai-sales-chatbot-ai-first-acceptance.md).

## 1. Quyết định và giới hạn cam kết

AI hiểu hội thoại, đề xuất cập nhật nhu cầu, chọn công cụ, đánh giá độ phù hợp, so sánh và lập bộ đồ. Backend kiểm tra cập nhật trạng thái, thực thi điều kiện đã ghi nhận, xác thực bằng chứng, đọc lại giá/tồn kho và dựng toàn bộ chữ/nút/thẻ khách nhìn thấy.

**Không có `replyText`, `generalAdvice` tự do hoặc lý do do AI viết được đưa vào UI.** Lập luận công khai là các lựa chọn, quan hệ và mã lý do có bằng chứng; không yêu cầu hay lưu chuỗi suy nghĩ nội bộ của mô hình.

Hai bảo đảm phải phân biệt:

1. Có thể kiểm soát bằng chương trình: ID thuộc shop, giá biến thể, tồn kho, phép so sánh/tổng giá, giới hạn dữ liệu và không render văn bản AI.
2. Không thể chứng minh tuyệt đối bằng schema: AI hiểu đúng mọi câu tiếng Việt, ánh xạ đúng ý khách sang điều kiện, hay đánh giá đúng mọi hoàn cảnh. Phần này phải được đo bằng hội thoại Gemini thật; không tái tạo một bộ hiểu tiếng Việt bằng regex để che lỗi AI.

Không tuyên bố “100% hiểu đúng” từ kết quả mock hoặc từ một lần gọi thật thành công.

## 2. Hạ tầng giữ nguyên

| Thành phần | Ranh giới giữ nguyên |
| --- | --- |
| HTTP/SSE | `POST /api/v1/chat/stream`, `SseEmitter`, `readSse`; một status thân thiện, result đã kiểm chứng, done; lỗi là event error |
| Commit/replay | Chỉ phát result sau khi commit Redis thành công; giữ `turnId`/fingerprint, lease, Lua atomic, replay không gọi model lại |
| Phiên/bảo mật | TTL 2 giờ, `X-Chat-Token`, guest/user ownership, IP rate limit hiện tại; không thay chính sách truy cập |
| Proxy | Giữ `Caddyfile` và hành vi flush SSE hiện tại |
| Module | Chat chỉ gọi `shared/read/`; catalog/inventory/recommendation sở hữu adapter của mình |
| Recommendation | Giữ `RecommendationServingService` độc lập; ID gợi ý mở chỉ là ưu tiên xếp hạng, không giới hạn toàn bộ tìm kiếm |
| Nguồn dữ liệu | Chỉ dữ liệu shop. Không Google Search, URL fetch, web tool, SQL do model viết hoặc công cụ ghi dữ liệu |

Tối ưu số lần gọi AI không được thay cơ chế commit, chống trùng hoặc kiểm tra quyền sở hữu phiên.

## 3. Phát hiện từ nguồn hiện tại và catalog

`GeminiChatModel` đang có function declarations nhưng mỗi bước `next` gửi lại một JSON prompt mới. `ChatConversationState`, `ChatV4State`, `ChatTurnRouter`, `ChatProductRelevance` còn quyết định ý nghĩa bằng regex và lọc hoàn cảnh trước khi AI đánh giá. `ControlledChatRenderer` chưa sử dụng đủ nội dung lập luận để giải thích sự khác nhau.

Khảo sát mới dùng transaction PostgreSQL **READ ONLY**, không dựa vào số liệu cũ: 303 sản phẩm tổng; 300 đủ điều kiện bán và có hàng; 2.341 biến thể tổng; 2.339 biến thể active, thuộc sản phẩm đủ điều kiện và còn hàng. Trong 300 sản phẩm đủ điều kiện: `style=0`, `material=0` giá trị không rỗng. Có 25 sản phẩm đang bán thuộc nhóm giày thể thao nam, nên câu “tìm giày cho nam” không được coi là ngoài ngành/không có hàng chỉ từ suy luận.

Chi tiết 10 mâu thuẫn unisex, danh mục, giá và size bẩn ở tài liệu catalog. Không dùng tên gọi/mô tả để tự lấp `material`, `style`, khả năng giữ ấm hay bảng size còn thiếu.

## 4. Quyền hạn giữa AI và backend

| Quyết định | AI | Backend |
| --- | --- | --- |
| Hiểu câu, ý định, người mua, tham chiếu | Đề xuất có nguồn từ lượt khách | Kiểm tra schema, phạm vi tham chiếu, giới hạn; không viết lại ý định bằng regex |
| Giữ/thay/xóa điều kiện | Đề xuất thao tác rõ ràng | Áp dụng reducer thuần theo bảng chuyển trạng thái; mặc định KEEP |
| Chọn mẫu hợp đi làm/đi biển/mùa | Đánh giá trên dữ liệu công cụ, có thể từ chối tất cả | Kiểm tra nguồn bằng chứng và mức độ diễn đạt; không áp luật “đi làm = vài từ khóa” |
| Loại, size, màu, giá, brand, phủ định | Nêu điều kiện/đề xuất ứng viên | Bắt buộc kiểm chứng trên dữ kiện hoặc trả thiếu bằng chứng; không tự nới |
| Tổng giá, chênh lệch, còn hàng | Chọn món/cặp cần so sánh | Tính bằng `BigDecimal`, đọc lại DB; AI không cung cấp số để hiển thị |
| Lời tư vấn cuối | Chọn nội dung và thứ tự các ý có cấu trúc | Dựng câu từ registry ý nghĩa đã duyệt, dữ kiện thật và phép tính thật |

Regex kỹ thuật vẫn có thể dùng để kiểm tra UUID/định dạng dữ liệu hoặc chuẩn hóa nhãn catalog. Cấm regex đọc câu khách để đổi `turnIntent`, `purpose`, `productType`, `clearFields`, người mua, mỏ neo hoặc ngân sách đã được AI phân tích.

## 5. Nhu cầu, phép cập nhật và nguồn của điều kiện

### 5.1 Trạng thái do server sở hữu

Hợp đồng đề xuất, chưa phải class/code triển khai:

```text
ConversationStateV5 {
  schemaVersion, revision,
  currentNeed: {
    recipientId, productType: CatalogTypeRef?,
    gender?, size?, color?, brand?,
    unitPrice: {lower?: MoneyBound, upper?: MoneyBound},
    negativeConstraints[], anchoredProductIds[],
    outfitBudget?: {lower?, upper?, currency: VND},
    usageNeeds[], bodyProfileRef?, exclusions[]
  },
  recipientProfiles[], pendingQuestion?, displayedViews[],
  lastSuccessfulTurn, searchCoverage
}
MoneyBound {amount: decimalString, inclusive: boolean}
```

Một bộ đồ có `outfitBudget` riêng; không biến tổng ngân sách thành giá của từng món. Mỗi mỏ neo chứa `productId` và nếu có, `variantId`/size/màu khách đã chọn. Không thay biến thể đã được chỉ định để đạt giá rẻ hơn.

Điều kiện và phủ định phải có dạng typed predicate, không phải một câu tự do backend phải tự hiểu:

```text
Constraint {
  constraintId, subject: NEED | OUTFIT | ANCHOR,
  field: PRODUCT_TYPE | GENDER | SIZE | COLOR | BRAND | PRICE | FIT,
  operator: EQ | IN | NOT_IN | GT | GTE | LT | LTE,
  value: CatalogTypeRef | EntityRef | CanonicalLabel | Money | ApprovedFitCode,
  evidencePolicy: VERIFIED_REQUIRED,
  provenance
}
```

Backend chỉ thực thi các tổ hợp field/operator/value hợp lệ trong registry. `FIT` có thể được nhận như yêu cầu của khách nhưng chưa có nguồn xác nhận trong catalog hiện tại, nên kết quả là UNKNOWN; không tạo `ApprovedFitCode` cho sản phẩm từ văn bản mô tả. Ràng buộc mới ngoài registry phải báo chưa hỗ trợ xác nhận/hỏi lại, không âm thầm bỏ. Trường body profile dùng unit cm/kg và range hữu hạn; không phải predicate chọn garment size.

`bodyProfile` gắn với `recipientId`, không gắn vào một biến toàn phiên. Số đo không trở thành điều kiện size khi shop chưa có bảng số đo đã xác nhận.

### 5.2 `NeedPatch` từ AI

```text
NeedPatch {
  expectedRevision, operation,
  recipientChange?, fieldUpdates[], referenceRequest?,
  usageNeedUpdates[], clarification?
}
FieldUpdate {
  field, op: SET | REMOVE,
  typedValue?, source: {turnId, quotedText, startUtf16, endUtf16},
  reason: EXPLICIT_REQUEST | EXPLICIT_REMOVAL | CORRECTION
}
ReferenceRequest {viewId, ordinal? | productId?, purpose}
```

Trường bị bỏ khỏi patch nghĩa là **KEEP**, không phải null/xóa. REMOVE là thao tác riêng. Giá có đơn vị/comparator rõ ràng; backend chỉ làm phép đổi đơn vị/so sánh số trên cấu trúc, không phân tích lại câu tiếng Việt. `LT/LTE/GT/GTE` chuyển thành bound inclusive/exclusive, không cộng/trừ 0,01 để mã hóa dấu so sánh.

Backend kiểm tra `expectedRevision`, field allowlist, UUID, số hữu hạn/range, số phần tử, tham chiếu nguồn là substring thật của lượt khách. Nguồn trích dẫn chứng minh xuất xứ, **không chứng minh AI đã hiểu đúng nghĩa**. Khi mâu thuẫn rõ trong trạng thái đã chuẩn hóa, không commit cập nhật mâu thuẫn thành nhu cầu hợp lệ; hỏi một câu làm rõ.

ProductType được ánh xạ vào cây loại do module catalog sở hữu, không do model tạo slug. Nếu ý khách chi tiết hơn khả năng xác nhận của taxonomy hiện có, lưu requested subtype với trạng thái chưa xác nhận và báo thiếu dữ kiện; không đổi thành loại rộng hơn để lấp kết quả.

### 5.3 Bảng chuyển trạng thái

| Thao tác | Quy tắc reducer không đọc câu tự nhiên |
| --- | --- |
| REFINE | Giữ mọi điều kiện không có SET/REMOVE; thay đúng trường được cập nhật; reset phân trang nếu fingerprint nhu cầu thay đổi |
| NEW_SEARCH | Tạo phạm vi nhu cầu mới; xóa điều kiện sản phẩm/giá/phủ định/mỏ neo/hoàn cảnh cũ không được nêu lại; giữ hồ sơ cùng người mua nhưng không tự chọn size |
| CLEAR_FILTER | Chỉ REMOVE các trường được liệt kê; không xóa toàn bộ nhu cầu |
| EXPAND_MORE | Giữ nguyên toàn bộ nhu cầu; bỏ các ID đã hiển thị trong cùng phạm vi tìm kiếm, không bỏ ứng viên chỉ mới được AI đọc |
| CHANGE_RECIPIENT | Chuyển hồ sơ theo người; không copy giới tính/số đo/size/mỏ neo của người trước; điều kiện được nêu rõ trong lượt mới được áp vào người mới |
| REFERENCE/COMPARE | Backend giải ordinal dựa vào thứ tự `displayedView` của chính phiên; ordinal mơ hồ/ngoài phạm vi thì hỏi lại, không tự chọn |
| RESTORE | Khôi phục need + thứ tự ID của view, sau đó đọc lại DB; không replay giá/tồn kho cũ |
| OUTFIT | Giữ mỏ neo, scope giới tính/người mua/phủ định và tổng ngân sách; tạo yêu cầu thành phần bổ sung, không buộc quần phải thỏa productType áo của mỏ neo |

Chỉ AI phân loại thao tác từ câu khách. Nút đã phát từ backend có action ID/payload hợp lệ được chuyển trực tiếp thành typed command; đây không phải nhận diện ngôn ngữ bằng regex.

## 6. Hợp đồng bằng chứng và các điều kiện cứng

### 6.1 Ba nguồn thông tin và phép suy ra

| Loại | Ví dụ | Được phép dùng |
| --- | --- | --- |
| VERIFIED_FIELD | Giá `pv.price`, giới tính DB, danh mục thật, tuple size/màu, material/style nếu không rỗng | Khẳng định chính giá trị trường; phải đọc lại trước trả khách |
| REFERENCE_TEXT | Tên, mô tả, tag tự do, từ “unisex”, “co giãn” trong nội dung | Tìm kiếm và đánh giá có điều kiện; không biến thành thuộc tính chức năng đã xác nhận |
| DERIVED_PROOF | Tổng/chênh giá, thuộc cây danh mục, còn biến thể đáp ứng cả size và màu | Backend tự tính theo operator đã duyệt |
| UNKNOWN/CONFLICT | Thiếu bảng size, màu lẫn vào size, tên unisex trái giới tính DB | Nêu thiếu/mâu thuẫn, hỏi lại hoặc loại khỏi tập đủ điều kiện tương ứng |

Một tag có thật chứng minh sản phẩm có nhãn đó; không tự chứng minh chống nước/co giãn/giữ ấm. Không dùng mô hình thứ hai làm “nguồn xác nhận” thay DB.

`EvidenceFact {factId, productId, variantId?, fieldCode, typedValue, sourceKind, sourceRevision, observedAt}` do backend cấp. Model trả `factId` và operator, không trả giá trị tùy ý để backend đưa ra UI.

### 6.2 Quy tắc chứng minh điều kiện

- Gender: mặc định MALE/FEMALE khớp trường DB hoặc DB UNISEX. Tên ghi unisex nhưng DB đối nghịch là conflict; không lách điều kiện giới tính bằng `LIKE '%unisex%'`. Có thể thông báo mâu thuẫn/hỏi mở rộng sau, không đưa vào kết quả chính như đã đạt điều kiện.
- Size/color: kiểm tra trên **cùng một biến thể** còn hàng; `availableSizes` phải được tính trong đúng màu/giá/ngữ cảnh đã yêu cầu. Không nối hai danh sách độc lập rồi suy ra mọi tổ hợp đều có.
- Brand: identity từ brand catalog; không chặn tên thương hiệu chỉ vì là tên đối thủ. Brand ngoài shop có thể cho kết quả rỗng nhưng không được đổi sang brand khác.
- ProductType: mapping category → family/subtype thuộc catalog và được review; “giày” không bao giờ thỏa bởi áo. Không dùng AI tự gán subtype làm sự thật xác nhận.
- Negative color: chỉ chấp nhận ứng viên có dữ liệu màu đủ để loại trừ màu cấm; màu combo chứa trắng không thỏa “tránh trắng”. Dữ liệu màu thiếu/không phân giải được là UNKNOWN, không tự coi là không trắng.
- Negative type: loại khỏi kết quả nếu loại đã xác nhận bị cấm; subtype chưa đủ dữ liệu xác nhận thì không tuyên bố đã thỏa.
- “Không bó”: không có fit đã xác nhận thì không bảo đảm đạt. Tên/mô tả “form rộng” có thể là lựa chọn tham khảo **sau khi khách đồng ý xem thông tin chưa xác nhận**, không âm thầm chuyển thành đã thỏa hard constraint.
- Anchor: giữ đúng ID và các biến thể đã chọn; nếu hết hàng hoặc không còn thỏa điều kiện, trả xung đột/không còn lựa chọn, không tráo mỏ neo.
- Outfit: kiểm tra từng món, vai trò bổ sung, quantity mặc định 1, tổng `sum(quantity * pv.price)` theo bound; combo bán theo một SKU được tính như một dòng hàng, không tự tách số áo trong tên thành hai SKU.
- “Dưới 1 triệu” dùng `< 1000000`, “không quá 1 triệu” dùng `<= 1000000`. Quy định này áp dụng cả item và outfit; ví dụ dấu `≤` trong yêu cầu được hiểu là tổng phải nằm trong bound, không đồng nhất hai cách nói.

Mọi điều kiện đã ghi nhận cần kết quả TRUE/FALSE/UNKNOWN. UNKNOWN không trở thành TRUE để đủ số thẻ. Trả thiếu bằng chứng không phải kết luận shop không bán.

## 7. Bộ công cụ đọc shop và tìm kiếm

Ba công cụ nghiệp vụ công khai với model:

| Công cụ | Input được phép | Output có kiểm soát |
| --- | --- | --- |
| `browse_catalog_overview()` | Không nhận SQL/URL/filter tự do | Cây danh mục, loại hỗ trợ, đếm có hàng theo phạm vi, style/material thật, độ phủ/thiếu dữ liệu |
| `search_products(searchPlan)` | Từ khóa/synonym để xếp hạng, category scope hợp lệ, cursor do server cấp, mục đích đọc | Hard constraints do server chèn; tối đa 24 product groups, biến thể hợp lệ, availableSizes/Colors theo tuple, facts, reference snippets, coverage/cursor, unknowns |
| `get_product_details(productIds)` | Tối đa 6 ID trong ledger ứng viên hoặc view hợp lệ của chính phiên | Verified fields, các tuple biến thể có giá/tồn kho, evidence facts, reference text đánh dấu riêng, completeness/unknowns |

So sánh và phối đồ dùng dữ liệu các công cụ trên; không cần tool mới tạo câu trả lời. ID từ recommendation đi qua cùng read/verify pipeline; recommendation không quyết định hard constraints.

`searchPlan` không có quyền sửa need, tự bỏ phủ định hoặc nới giá. Mỗi lần gọi nhận lại `appliedNeedRevision`/fingerprint để model biết server thực sự áp gì.

Tìm kiếm đề xuất cho quy mô hiện tại:

1. Lọc active product/category/brand/variant, type đã xác nhận, giới tính, giá và các điều kiện xác nhận được; inventory qua port của inventory.
2. Truy hồi rộng theo taxonomy và ranking lexical trên tên/tags/mô tả; synonym do AI chọn chỉ ảnh hưởng truy hồi/xếp hạng. Không AND mọi từ trong câu khách; không hardcode công sở/mùa đông thành danh sách loại trừ trước AI.
3. AI xem bằng chứng để chọn, có thể đọc trang tiếp hoặc lấy chi tiết. Không ưu tiên bán chạy lên trước nhu cầu sử dụng.
4. Khi shortlist không có mẫu phù hợp, không suy ra toàn shop hết hàng. Tool trả cursor, tổng phạm vi và `complete/truncated`; có thể tìm rộng thêm trong budget.

Không hứa có tìm kiếm embedding khi chưa xây/chấm nó. Chưa thêm vector DB hay migration trong thiết kế bắt buộc này. Nếu lexical + model rerank không đạt recall đo được, mở ADR riêng cho embedding/index sau bằng số đo.

Cursor gắn fingerprint hard constraints, phạm vi loại, sort và revision catalog. Không dùng offset thay đổi tùy ý từ model. Tối đa 72 product groups được cấp trong một lượt; model chọn tối đa 5. Pagination không dùng danh sách “AI đã xem” làm blacklist toàn phiên.

Phân biệt chẩn đoán vắng hàng với kết quả bán hàng: owner adapter có thể trả counts trước/sau stock hoặc trước filter giá để giải thích, nhưng không trả mẫu vi phạm như đề xuất. NOT_CARRIED cần bằng chứng phủ đủ loại hàng trong catalog đang kinh doanh; một trang rỗng hoặc một truy vấn keywords hẹp không đủ.

## 8. Native multi-turn trên SDK đang cài

Repo đang pin `com.google.genai:google-genai:2.6.0`. Đã đọc chữ ký lớp trong JAR local: `Models.generateContent(String,List<Content>,...)`, `Candidate.content()`, `Part.thoughtSignature()`, `Part.functionResponse()`, `FunctionResponse.Builder.id/name/response`, `Content.Builder.role/parts` đều có.

Chọn manual native loop trên GenerateContent để kiểm soát whitelist/deadline, không nâng SDK hoặc chuyển sang Interactions API chỉ vì tài liệu web hiện ưu tiên ví dụ mới. Cần smoke wire/live trước khi triển khai toàn luồng; kiểm tra API tồn tại không chứng minh compatibility runtime của mọi cấu hình.

### 8.1 Chuỗi gọi

```text
User turn + state đã commit + views + schema version
  → Gemini gọi internal function understand_turn(NeedPatch, intent, ...)
  → Backend validate/apply patch vào working state, trả FunctionResponse
  → Gemini gọi 0–3 read tools thuộc whitelist
  → Backend execute, cấp facts/cursor/ledger, trả FunctionResponse từng lần
  → Gemini gọi terminal function finish_consultation(ResponsePlan), không prose
  → FactGuard đọc lại DB, kiểm chứng → VerifiedResponsePlan
  → Renderer dựng Result → Lua commit state + turn → SSE result/done
```

`understand_turn` là function nội bộ đề xuất trạng thái, không phải công cụ ghi DB. Vòng SDK phải append **nguyên `Content` candidate của model**, gồm mọi `Part` và signature opaque, rồi append `Content` role user chứa `FunctionResponse` đúng name và call ID nếu SDK/model cấp. Không dựng lại model turn từ riêng name/args, không serialize kết quả thành một user-text prompt mới.

Một turn dùng một transcript native trong RAM; không log thought parts/signature hay gửi chúng ra client. Qua các lượt khách, Redis lưu state/views và message đã được renderer duyệt; không cần lưu lịch sử suy nghĩ. Sang turn mới mở transcript từ trạng thái đã commit, không tiếp tục một tool call dang dở. Không tóm tắt/truncate giữa FunctionCall và FunctionResponse của cùng lượt.

Function responses ghép đúng call ID/name và giữ thứ tự. Thiết kế ban đầu dùng gọi công cụ tuần tự; không bật parallel execution. Nếu model trả nhiều calls trong một response, kiểm tra toàn batch trước khi chạy: chỉ thực hiện tuần tự nếu tất cả hợp lệ và nằm trong budget; nếu không, trả protocol error cho từng call. Không bỏ mất call/part hoặc thực hiện một phần rồi giả như batch đã hoàn tất.

Terminal function dùng schema `ResponsePlan` trong function arguments. Đây là structured output qua native function schema; không yêu cầu vừa ép `functionCallingMode=ANY` vừa chờ model trả JSON text cuối. `finish_consultation` không đọc/ghi DB, chỉ yêu cầu backend xác minh plan. Nếu cần sửa, trả FunctionResponse lỗi xác thực và cho một cơ hội sửa còn trong budget; nếu hợp lệ, backend tự render/commit, không gọi AI thêm để viết văn. Nhánh greeting/clarification không cần dữ liệu sản phẩm có thể mang terminal plan ngay trong understand result, vẫn qua cùng allowlist và renderer.

### 8.2 Budget và lỗi protocol

- Tối đa **4 bước công cụ thực thi/lượt**: 1 understand + tối đa 3 shop reads; `finish_consultation` là terminal decision. Tối đa 5 request Gemini tính cả terminal structured decision; mọi protocol repair cũng nằm trong trần request này. Trường hợp không cần tìm hàng có thể kết thúc với response structure đã duyệt ngay sau understand, không bắt thêm call vô ích.
- Deadline turn giữ 50 giây; mỗi request có timeout không vượt phần thời gian còn lại, trần hiện tại 18 giây. Không coi tổng các timeout riêng là deadline chung. Cancel ngăn DB/model calls tiếp theo.
- Chỉ gọi công cụ cho phép trong phase hiện tại. Không chấp nhận product advice trước một read có bằng chứng; nếu model kết luận sớm, trả protocol feedback `SEARCH_REQUIRED` khi còn budget, không đoán kết quả và không bỏ qua DB.
- Một cơ hội sửa plan/invalid evidence trong budget/deadline đã có; không tạo thêm vòng retry không giới hạn. Mọi correction request đều tính vào quota/call budget.
- Khi hết budget mà chưa đủ bằng chứng, trả hạn chế phạm vi hoặc lỗi phản hồi phù hợp; không nói “shop không có” để kết thúc.
- Không đổi thinking level chỉ để chữa một case; đánh giá cấu hình hiện tại với cấu hình suy luận phù hợp cùng model bằng quality/latency/cost. Không dùng tăng thinking để che lỗi API.

## 9. ResponsePlan và Verified Rendering mức A

### 9.1 Hợp đồng đầu ra

```text
ResponsePlan {
  selectedChoices: [{variantId, reasonCodes[], matchedFactIds[], usageAssessmentRefs[]}],
  matchedFacts: [{factId}],
  comparisonPoints: [{leftVariantId,rightVariantId,operator,factIds[]}],
  outfitPlan?: {items:[{variantId,quantity,role}],anchorProductIds[],budgetRef},
  usageAssessments: [{needId,decision: SUITABLE|UNCERTAIN|UNSUITABLE,
                     rationaleCode,evidenceIds[],referenceIds[],caveatCode?}],
  unknowns: [{code,subjectId?,field?}],
  outcome, nextQuestionCode,
  suggestedActions: [{actionCode,productRefs?,optionRefs?}],
  contentOrder: [INTRO,REASONS,COMPARISON,OUTFIT,UNKNOWN,QUESTION]
}
```

Không có trường cho câu khách nhìn thấy. Không nhận giá trị priceDifference/total từ AI. `rationaleCode` chọn ý nghĩa; backend lấy giá trị từ evidence catalog. Giới hạn 5 choices, 3 comparison points, 5 outfit items, 3 reason points, 1 câu hỏi, 4 actions. Chọn 2–4 ý hữu ích, không đổ mọi fact vào reply.

UsageAssessment là đánh giá của AI, không được nâng thành verified attribute. Ví dụ reason “đáng cân nhắc để đi làm” có thể dựa vào category áo sơ mi; không từ đó khẳng định chất vải chống nhăn hay mức độ giữ ấm. Assessment phù hợp nhưng không có nguồn được chấp nhận sẽ không tạo câu lý do.

### 9.2 FactGuard

Kiểm tra theo thứ tự:

1. Schema/limits/enum; mọi product/variant/fact thuộc ledger và cùng phiên/phạm vi.
2. Đọc lại owner adapters: active, brand/category, stock `quantity-reserved_quantity>0`, giá của đúng biến thể; bảo toàn thứ tự lựa chọn của AI nếu hợp lệ.
3. Tất cả hard predicates TRUE; UNKNOWN không render như đã đạt. So sánh cần đủ hai mẫu còn hợp lệ; anchor bắt buộc còn trong bộ.
4. Mọi operator có cặp fact đúng subject/type/unit; tính lại chênh lệch/tổng bằng số thật, so bound inclusive/exclusive, không so `base_price`.
5. Outcome có certificate: còn hàng, hết biến thể, thiếu evidence, no more, không có loại đều cần đúng phạm vi; API error không phải outcome hàng hóa.
6. Nếu tồn kho/giá đổi khiến bộ hay cặp không còn đúng, không trả một phần như bộ hoàn chỉnh; có thể báo đã đổi và đề nghị chọn lại. Không tự thay sản phẩm khác.

Không render phần sai rồi mới sửa sau. Nếu plan không có lý do được xác nhận, không bịa lý do để làm mượt; dùng câu giới thiệu tối thiểu từ dữ kiện thật và ghi metric `missing_verified_reason`.

### 9.3 Bộ diễn đạt

Renderer là grammar theo **ý nghĩa**, không phải danh sách câu khách:

| Nội dung đã kiểm chứng | Cách diễn đạt đề xuất |
| --- | --- |
| CATEGORY_MATCH + purpose WORK + AI assessment có nguồn | “Bạn có thể cân nhắc các mẫu sơ mi này để đi làm.” |
| PRICE_LESS_THAN | “Mẫu thứ hai rẻ hơn mẫu đầu {backend tính}.” |
| SIZE_SET_DIFFERENCE | “Mẫu đầu còn {size}; mẫu thứ hai còn {size}.” Chỉ đối chiếu nhãn, không khẳng định vừa người |
| MATERIAL_DIFFERENT | “Hai mẫu khác nhau ở chất liệu: …” Chỉ khi hai trường material thật đều có |
| OUTFIT_COMPLEMENT + tổng hợp lệ | “Bạn có thể phối {vai trò/loại đã xác nhận} với {vai trò/loại}. Tổng giá là …” |
| ATTRIBUTE_UNKNOWN | “Shop chưa có thông tin xác nhận {thuộc tính} cho mẫu này.” |
| SIZE_CHART_MISSING khi có câu hỏi độ vừa | “Shop chưa có bảng số đo của mẫu này nên mình chưa xác nhận được size vừa bạn.” |

Tên gọi hiển thị, giá, size/màu, ảnh và link luôn từ DB. Văn bản sản phẩm được escape như dữ liệu, không được coi là lệnh. Không chép reference snippet tùy ý vào câu tư vấn vì snippet có thể chứa URL/tính năng chưa xác nhận. Knowledge advice dùng một thư viện nguyên tắc thời trang đã duyệt, không chứa sản phẩm/brand ngoài shop.

Giao diện không nhận chuỗi question/action của model. Backend dựng câu từ `nextQuestionCode` và lựa chọn thực tế đang có. Không lặp disclaimer tồn kho/cân nặng ở mọi lượt; không nói bộ lọc, tool, danh mục đã query hay bước x/3.

## 10. Outcome, lỗi và dữ liệu phiên

| Nhóm | Bằng chứng | Cách trả |
| --- | --- | --- |
| FOUND | Mọi lựa chọn đã qua guard | Lý do/phân biệt hữu ích + thẻ thật |
| NEED_CLARIFICATION | Tham chiếu/điều kiện chưa xác định | Tối đa 1 câu, không bắt nhập đủ ngân sách/size/màu |
| NOT_CARRIED | Phủ đủ loại hàng theo taxonomy và catalog đang kinh doanh | Báo chưa có loại đó; không dẫn ra ngoài |
| VARIANT_UNAVAILABLE | Có mẫu/loại phù hợp nhưng không còn tuple đã yêu cầu | Nêu đúng size/màu nếu có, không thay ngầm |
| INSUFFICIENT_EVIDENCE | Không đủ fit/thuộc tính/subtype xác nhận | Nêu giới hạn; lựa chọn tham khảo khác chỉ sau đồng ý hoặc ghi rõ khác biệt |
| NO_EXACT_MATCH/CONFLICT | Không thỏa tổ hợp / các bound xung đột | Hỏi khách muốn điều chỉnh gì; chưa nới điều kiện |
| NO_MORE | Coverage hoàn tất phạm vi đủ rộng | Báo hết lựa chọn phù hợp, không dựa vào shortlist 24 mẫu |
| OUTSIDE_CATALOG/EXTERNAL_REQUEST | Ý định AI + policy hợp lệ | Câu chuẩn phân biệt không bán mặt hàng và không tìm cửa hàng ngoài |
| SERVICE_ERROR | Provider/Redis/DB/timeout | Event error, không diễn giải thành hết hàng |

Provider log chỉ gồm turn ID, phase, model ID, status code, latency, call count, safe exception type. Không log API key, full request, số đo hoặc thought/signature. Phân biệt 400/schema, 401/403, 429, 5xx, timeout trong chẩn đoán backend; lời khách không lộ chi tiết kỹ thuật. Không tự đổi model hoặc tự retry 503/429 trong bản thiết kế này; giữ thao tác thử lại hiện tại.

Redis lưu `schemaVersion=5`, need với provenance, profiles, view, scope/coverage, verified result metadata để replay. Giữ Lua/TTL/lock keys và owner như cũ. Phiên v4 thiếu provenance không được âm thầm chuyển thành nhu cầu v5 đã xác nhận: đề xuất trả trạng thái cần bắt đầu phiên mới; không sửa/xóa toàn bộ Redis. Replay của phiên đã hoàn tất không gọi Gemini; đọc lại và áp guard, không replay bộ đồ quá ngân sách khi giá đổi.

## 11. Ánh xạ thành phần sẽ sửa sau khi duyệt

| Hiện tại | Hướng thay đổi |
| --- | --- |
| `ChatConversationState`, `ChatV4State` | Thay parsing regex bằng typed `NeedPatchReducer`; giữ validation số/range/bounds, tách recipient profiles |
| `ChatTurnRouter` | Bỏ routing free-text bằng regex; typed actions giữ kiểm tra quyền/cặp ID-label |
| `GeminiChatModel`, `ChatToolLoop`, `ChatModel` | Adapter native transcript theo SDK 2.6.0; lưu nguyên model Content; function results gắn name/ID; phase/budget rõ |
| `ChatProductRelevance`, workwear SQL | Bỏ hard filtering theo occasion/weather từ từ khóa; chuyển sang taxonomy hard-type + evidence eligibility và AI suitability |
| `ChatQueryService`, `ChatCatalogAdapter` | Structured read DTO/facts/reference tách biệt; rộng candidate search, cursor/coverage; không tự lấp dữ liệu thiếu |
| `ControlledChatRenderer`, `ChatContracts` | `ResponsePlan` phong phú + `FactGuard` → `VerifiedResponsePlan` → grammar theo ý nghĩa |
| `RedisChatSessionStore` | Thêm schema/state DTO, bảo toàn cơ chế Lua, replay, TTL và ownership |
| Controller/frontend/Caddy | Giữ giao thức; chỉ thay DTO additive/hiển thị nếu cần, không rebuild hạ tầng |

Không phải bỏ validation backend. Loại bỏ **bộ hiểu câu khách viết bằng luật**, giữ bộ kiểm chứng dữ kiện.

## 12. Các lựa chọn kiến trúc và trade-off

| ADR | Chọn | Trade-off / khi xem lại |
| --- | --- | --- |
| A1: Native loop | Manual GenerateContent + Content/FunctionResponse trên SDK pin | Chủ động kiểm soát safety/deadline; phải có wire tests. Chỉ nâng SDK khi thiếu API/bug đã chứng minh |
| A2: Hiểu ngôn ngữ | AI patch + reducer xác định | Phụ thuộc chất lượng hiểu của model; giảm luật theo câu, đo bằng live hold-out |
| A3: Rendering | Mức A với reason/compare/outfit có bằng chứng | Không tự do như NLG; đổi lại kiểm soát mọi assertion. Không tự chuyển sang B |
| A4: Sparse catalog | UNKNOWN/conflict có hành vi rõ, chưa tự enrich DB | Có nhu cầu chưa thể khẳng định dù AI hiểu đúng. Enrichment owner-reviewed là công việc riêng cần duyệt |
| A5: Retrieval | Taxonomy + broad lexical + AI rerank | Chưa bảo đảm semantic recall; chỉ thêm embedding nếu benchmark chỉ ra thiếu hụt |
| A6: Thử nghiệm | Deterministic + Gemini thật tách biệt | Tốn quota/đánh giá thủ công; không coi mock pass là năng lực tư vấn |

## 13. Trình tự triển khai đề xuất sau khi được duyệt

1. Đóng băng catalog contract, bảng taxonomy, dữ kiện được phép khẳng định và manifest nghiệm thu; giữ baseline v4.
2. Smoke native SDK bằng HTTP giả lập: giữ nguyên parts/signature, nối FunctionResponse; xác minh provider nhỏ có giới hạn quota. Chưa đổi luồng đang chạy.
3. Xây typed state reducer/provenance/recipient và bộ test điều kiện cứng; xóa regex hiểu ngôn ngữ khỏi luồng mới.
4. Xây read DTO/facts/coverage, taxonomy mapping và variant eligibility qua owner ports; chốt dữ liệu conflict/unknown.
5. Nối native tool loop, policy/budget/cancellation và recommendation hint; không thêm network tools.
6. Xây FactGuard, compare/outfit operators, grammar theo ý nghĩa; kiểm tra lời khách không có raw model text.
7. Chạy deterministic/integration, development Gemini; đóng băng source/prompt/schema/cấu hình rồi mới mở hold-out.
8. Chấm hold-out theo hợp đồng nghiệm thu, chạy full Maven + frontend tests/lint/build/browser; bàn giao báo cáo có số liệu và giới hạn, chưa merge/push/deploy.

Không bắt đầu mục 2–8 trước khi người dùng duyệt thiết kế và hợp đồng nghiệm thu. Nếu test thất bại, điều tra lỗi ở understanding/retrieval/evidence/rendering/provider; không tự thêm regex cho câu vừa thất bại.

## 14. Nguồn và mức xác minh

- Nguồn repo: `backend/pom.xml`, `ChatContracts.java`, `GeminiChatModel.java`, `ChatConversationState.java`, `ChatToolLoop.java`, `ControlledChatRenderer.java`, các owner adapters và migration V2/V3.
- Nguồn runtime: khảo sát SELECT trong transaction READ ONLY ngày 29/11/2026, lưu local `.local/chat-v5-catalog-survey.json`; không gọi Gemini để viết bản thiết kế này.
- SDK: chữ ký API kiểm tra trực tiếp bằng `javap` trên JAR 2.6.0. Chưa chạy native-conversation spike, chưa xác nhận latency/chất lượng của kiến trúc mới.
- [Java SDK README đúng tag v2.6.0](https://github.com/googleapis/java-genai/blob/v2.6.0/README.md).
- [Function calling của Google](https://ai.google.dev/gemini-api/docs/function-calling), [thought signatures](https://ai.google.dev/gemini-api/docs/thought-signatures), [structured output và kiểm tra giá trị](https://ai.google.dev/gemini-api/docs/structured-output). Tài liệu web hiện có ví dụ Interactions mới; không sao chép API mới vào SDK pin khi chưa kiểm tra.

Các ngưỡng nghiệm thu và giới hạn candidate/call trong tài liệu là đề xuất thiết kế cần duyệt, không phải kết quả đã đo.

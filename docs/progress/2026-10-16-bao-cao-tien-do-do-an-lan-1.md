# BÁO CÁO TIẾN ĐỘ ĐỒ ÁN TỐT NGHIỆP — LẦN 1

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](../../docs/current-system.md) và [bảng coverage](../../docs/00-documentation-audit.md) trước khi sử dụng.


## Thông tin báo cáo

| Nội dung | Thông tin |
|---|---|
| Đề tài | Xây dựng website thương mại điện tử thời trang tích hợp gợi ý sản phẩm cá nhân hóa |
| Sinh viên | Hoàng Công Lập |
| Lớp — Mã sinh viên | 22CN2 — 2255010122 |
| Giảng viên hướng dẫn | [Bổ sung họ tên giảng viên] |
| Ngày tổng hợp | 15/10/2026 |
| Buổi báo cáo dự kiến | 16/10/2026 |
| Phạm vi đối chiếu | Mã nguồn và tài liệu trong nhánh `feature/phase-10-recommendation` tại thời điểm tổng hợp |

> Đây là báo cáo tiến độ và thuyết minh phục vụ trao đổi với giảng viên, không thay thế đặc tả kỹ thuật. Công thức và quy tắc gợi ý lấy [Đặc tả 09](../architecture/09-two-tier-recommendation-engine.md) làm nguồn chuẩn. Các phần đề xuất trong báo cáo chưa phải chức năng đã triển khai. Không sử dụng kết quả thử nghiệm synthetic trước đây để tuyên bố hiệu quả trên khách hàng thật.

**Cách đọc nhanh trước buổi báo cáo:** §1–4 để nắm tiến độ/chức năng; §5–10 để giải thích thuật toán; §11–15 để trao đổi vấn đề và bằng chứng; §16–18 để chốt hướng tiếp theo và chuẩn bị trình bày. Có thể xem sơ đồ Mermaid bằng trình xem Markdown hỗ trợ Mermaid; phần mô tả và công thức vẫn đọc được khi không render sơ đồ.

## 1. Tóm tắt tiến độ

Đồ án đã xây dựng được luồng thương mại điện tử cốt lõi: tài khoản, duyệt sản phẩm, tìm kiếm, giỏ hàng, yêu thích, checkout, COD/ZaloPay, theo dõi đơn, quản trị tồn kho, mã giảm giá và đánh giá sản phẩm. Các phân hệ đã được tích hợp trên cùng backend và frontend.

Phần trọng tâm là hệ thống gợi ý sản phẩm. Hiện đã có nền tảng thu thập hành vi, tổng hợp sở thích dài hạn, tính điểm ứng viên, lưu cache và xếp hạng theo ngữ cảnh phiên. Widget đã được tích hợp trên trang chủ và trang chi tiết sản phẩm.

Tuy nhiên, cần phân biệt ba mức tiến độ:

1. **Triển khai chức năng:** phần lớn nghiệp vụ mua sắm và engine gợi ý hai tầng đã có mã nguồn.
2. **Tính đúng kỹ thuật:** đã có kiểm thử công thức, transaction, phân quyền, concurrency và các mốc runtime smoke được lưu trong tài liệu tiến độ.
3. **Hiệu quả gợi ý với người dùng:** chưa đủ bằng chứng để khẳng định chất lượng cao; đang tiếp tục chẩn đoán trên hành vi và trải nghiệm thật.

Vấn đề thực tế mới ghi nhận: khi mở một sản phẩm rồi tiếp tục bấm các sản phẩm trong khối “Có thể bạn cũng thích”, danh sách thường gần giống nhau. Đối chiếu code cho thấy khối này hiện dùng gợi ý theo người dùng/phiên, chỉ loại sản phẩm đang xem; chưa phải một thuật toán gợi ý theo sản phẩm hiện tại độc lập. Ngoài ra, có rủi ro request lấy gợi ý đến trước khi VIEW mới được cập nhật xong; cần tái hiện để xác nhận.

Không quy đổi tiến độ thành một tỷ lệ phần trăm duy nhất vì chưa có cách tính khối lượng thống nhất. Đánh giá phù hợp hiện tại là: **nền tảng nghiệp vụ đã hình thành, engine gợi ý đã tích hợp, còn thiếu đánh giá hiệu quả, cải thiện trải nghiệm và hoàn thiện đo lường vận hành.**

### Tiến độ theo roadmap

| Phase | Nội dung | Trạng thái để báo cáo |
|---|---|---|
| 0–1 | Hạ tầng, schema, notification/email | Đã có nền tảng triển khai và bằng chứng ở các mốc trước |
| 2 | Auth/User | Đã triển khai các luồng tài khoản chính |
| 3–4 | Catalog/Inventory | Đã triển khai nghiệp vụ và các màn quản trị tương ứng |
| 5–6 | Cart/Wishlist/Promotion | Đã tích hợp vào hành trình mua sắm |
| 7–8 | Payment/Order/Checkout | Đã triển khai COD và ZaloPay sandbox; còn giới hạn refund tự động |
| 9 | Review | Đã triển khai đánh giá, moderation và aggregate |
| 10A | Khóa thiết kế Recommendation | Có đặc tả và decision log |
| 10B | Behavior/session | Đã có mốc nghiệm thu kỹ thuật |
| 10C | Batch/candidate scoring | Đã có mốc nghiệm thu kỹ thuật |
| 10D | Online serving/filter/diversity | Đã có triển khai và mốc kiểm thử |
| 10E | Widget/runtime/deployment docs | Đã tích hợp Home/PDP; có smoke lịch sử |
| 10F | Chẩn đoán và cải thiện chất lượng thực | Đang thực hiện; chưa kết luận đạt hiệu quả cao |
| 11 | Dashboard và CTR | Chưa tính là đã hoàn thành |

## 2. Mục tiêu, đối tượng và phạm vi

### 2.1. Mục tiêu

- Xây dựng website thời trang có quy trình mua hàng hoàn chỉnh và dữ liệu nghiệp vụ nhất quán.
- Cá nhân hóa danh sách sản phẩm bằng các quy tắc tính điểm có thể giải thích và kiểm thử.
- Kết hợp sở thích dài hạn với ý định ngắn hạn trong phiên mua sắm.
- Không gợi ý sản phẩm ngừng bán, hết tồn khả dụng hoặc đã mua theo quy tắc hiện tại.
- Có cơ sở đánh giá ưu, nhược điểm và giới hạn của phương pháp thay vì chỉ trình diễn giao diện.

### 2.2. Đối tượng sử dụng

| Vai trò | Nhu cầu chính |
|---|---|
| Khách chưa đăng nhập — Guest | Duyệt, tìm kiếm, xem chi tiết, giỏ hàng tạm, xem xu hướng; phát sinh hành vi theo session |
| Khách hàng — Customer | Mua hàng, quản lý tài khoản/địa chỉ/đơn hàng, wishlist, đánh giá và nhận gợi ý cá nhân hóa |
| Quản trị viên — Admin | Quản lý catalog, tồn kho, coupon, đơn hàng và kiểm duyệt đánh giá |

### 2.3. Giới hạn đã chốt

- Gợi ý dùng thuật toán tính điểm và tái xếp hạng viết bằng Java; không dùng Machine Learning, mô hình AI, Python service hoặc thư viện ML.
- Giữ năm tín hiệu trong công thức nền; không tự bổ sung màu/style/novelty thành tín hiệu thứ sáu.
- Không thay đổi contract nghiệp vụ đã đóng của Cart, Inventory, Order để phục vụ riêng Recommendation.
- Không sửa điểm sản phẩm hay hard-code kết quả cho một người dùng nhằm làm đẹp trình diễn.
- Mọi thử nghiệm ghi dữ liệu phải được kiểm soát; không tạo dữ liệu giả lẫn vào lịch sử thật rồi dùng làm bằng chứng hiệu quả.

## 3. Kiến trúc và công nghệ đang sử dụng

### 3.1. Mô hình tổng thể

Hệ thống sử dụng **modular monolith**: một ứng dụng backend được chia module theo nghiệp vụ, không tách thành nhiều microservice. Frontend là React SPA giao tiếp qua REST API.

```mermaid
flowchart TD
    Browser[Trình duyệt: React + TypeScript] --> API[REST API: Spring Boot]
    API --> Auth[Auth và User]
    API --> Catalog[Catalog và Inventory]
    API --> Commerce[Cart, Wishlist, Promotion, Order, Payment]
    API --> Review[Review]
    API --> Recommendation[Recommendation]
    Auth --> DB[(PostgreSQL)]
    Catalog --> DB
    Commerce --> DB
    Review --> DB
    Recommendation --> DB
    API --> Redis[(Redis: cache, session, rate limit, lock)]
    Commerce --> MQ[RabbitMQ]
    Review --> MQ
    MQ --> Notification[Consumer thông báo/email]
    MQ --> Behavior[Consumer hành vi PURCHASE/REVIEW]
    Behavior --> DB
```

Sơ đồ trên mô tả thành phần triển khai và dòng dữ liệu tổng quan, không có nghĩa module được phép truy cập repository của nhau. Các lần đọc chéo module phải đi qua boundary/read port do module sở hữu cung cấp.

### 3.2. Vai trò các công nghệ

| Công nghệ | Vai trò thực tế |
|---|---|
| Java 21, Spring Boot 3.5, Spring Security | Backend REST, nghiệp vụ, transaction, xác thực và phân quyền |
| Spring Data JPA/JDBC, Flyway | Truy cập dữ liệu và quản lý migration; migration hiện có tới V18 |
| PostgreSQL | Nguồn dữ liệu bền vững cho tài khoản, catalog, đơn hàng, review, hành vi và snapshot |
| Redis | Cache ứng viên, ngữ cảnh phiên, rate limit và khóa tính toán |
| RabbitMQ | Xử lý sự kiện nghiệp vụ và tác vụ bất đồng bộ |
| React 18, TypeScript, Vite, Tailwind CSS | Giao diện SPA và các luồng mua sắm/quản trị |
| Cloudinary | Lưu trữ và phục vụ ảnh sản phẩm/avatar |
| Brevo SMTP | Email xác minh, khôi phục tài khoản và email giao dịch |
| Google Identity | Đăng nhập Google, kiểm tra token ở backend |
| ZaloPay sandbox | Tích hợp thanh toán, callback và đối soát |
| Docker Compose, JUnit, Testcontainers, Vitest | Hạ tầng local và kiểm thử |

Lựa chọn modular monolith giúp giữ triển khai vừa sức đồ án nhưng vẫn thể hiện ownership dữ liệu, boundary và khả năng phát triển module độc lập. Redis không thay thế PostgreSQL làm nguồn dữ liệu gốc.

## 4. Các chức năng đã triển khai

### 4.1. Tài khoản, xác thực và hồ sơ

| Chức năng | Luồng và xử lý chính |
|---|---|
| Đăng ký | Tạo tài khoản, gửi link xác minh email; chưa xác minh thì chưa được password login |
| Xác minh/gửi lại email | Token dùng một lần, có hạn; gửi lại vô hiệu token cũ |
| Đăng nhập mật khẩu | Kiểm tra trạng thái tài khoản, mật khẩu, email verified; cấp access/refresh token |
| Đăng nhập Google | Backend kiểm tra token Google trước khi phát token của hệ thống |
| Refresh/logout | Refresh token rotation và thu hồi phiên; logout xoay session hành vi |
| Quên/đặt lại/đổi mật khẩu | Link email có thời hạn; đổi mật khẩu có kiểm tra điều kiện nghiệp vụ |
| Hồ sơ và avatar | Xem/sửa thông tin, upload/xóa avatar |
| Địa chỉ giao hàng | Thêm, sửa, xóa; kiểm tra ownership, phục vụ checkout |
| Bảo vệ API | JWT, role Customer/Admin, rate limit và security audit |

Đối với gợi ý, cả password login và Google login nhận session ID để gộp lịch sử Guest. Merge là best effort: lỗi merge được ghi nhận nhưng không được làm đăng nhập thất bại.

### 4.2. Catalog và tìm kiếm sản phẩm

- Trang chủ, trang danh sách, trang chi tiết sản phẩm.
- Danh mục, thương hiệu, sản phẩm, variant/SKU, ảnh, tag và thuộc tính mô tả.
- Tìm kiếm từ khóa; lọc theo category, brand, giới tính, style và khoảng giá theo API hiện có.
- Sắp xếp mới nhất, liên quan, phổ biến, rating và giá tăng/giảm; phân trang.
- Trang chi tiết có chọn biến thể, ảnh, giá, đánh giá, giỏ hàng, wishlist và gợi ý.
- Admin tạo/sửa/xóa theo quy tắc hệ thống, quản lý variant và ảnh, quản lý category/brand/tag qua backend tương ứng.

Lưu ý: có trường/API style hoặc tag không đồng nghĩa dữ liệu hiện tại đã đủ phong phú. Engine gợi ý hiện không dùng màu/style/tag để tính similarity.

### 4.3. Tồn kho

- Admin tìm kiếm/lọc/phân trang theo sản phẩm và SKU, xem tồn và trạng thái sắp hết.
- Cập nhật quantity/reorder threshold với kiểm soát phiên bản, phát hiện xung đột cập nhật.
- Tách số lượng tồn và số lượng đã giữ cho đơn; tồn khả dụng bằng `quantity - reserved_quantity`.
- Giữ/nhả hàng theo transaction đặt/hủy đơn, dùng locking để bảo vệ thao tác đồng thời.
- Recommendation đọc bulk danh sách sản phẩm còn khả dụng; kết quả này không thay thế bước kiểm tra tồn tại checkout.

### 4.4. Giỏ hàng và wishlist

- Thêm sản phẩm theo variant, sửa số lượng, xóa và hiển thị tổng tiền.
- Guest có giỏ hàng phía client; người đăng nhập có giỏ hàng backend và luồng merge khi đăng nhập.
- Wishlist cho người đăng nhập: thêm, bỏ, xem danh sách và thao tác mua từ sản phẩm đã thích.
- Ghi ADD_TO_CART/ADD_TO_WISHLIST tại các điểm UI đã nối tracking, sau khi thao tác tương ứng thành công.
- Contract giỏ hàng không bị thay đổi để phục vụ thuật toán gợi ý.

Không tuyên bố mọi hành động ở mọi màn hình đã có tracking chỉ vì nghiệp vụ commerce tồn tại; vị trí ghi event đang áp dụng được liệt kê riêng tại §6.2.

### 4.5. Khuyến mãi và coupon

- Admin quản lý mã giảm giá, điều kiện hiệu lực và giới hạn sử dụng theo quy tắc module.
- Khách hàng nhập/kiểm tra coupon khi checkout.
- Backend là nơi xác định giá và tính hợp lệ; không tin tổng tiền do client gửi.
- Consume/reverse quyền sử dụng coupon gắn với transaction đặt/hủy đơn.

### 4.6. Checkout, đơn hàng và thanh toán

Luồng chính:

```text
Giỏ hàng → Địa chỉ giao hàng → Kiểm tra tồn/giá/coupon
→ Tạo đơn và giữ hàng → COD hoặc ZaloPay → Theo dõi trạng thái
```

- Lưu snapshot tên sản phẩm, variant, giá và địa chỉ giao hàng để đơn cũ không phụ thuộc catalog hiện tại.
- Luồng chính của đơn: `PENDING → CONFIRMED → PROCESSING → SHIPPED → DELIVERED`.
- Customer xem lịch sử/chi tiết/timeline và hủy theo điều kiện; Admin quản lý trạng thái theo state machine.
- Checkout có transaction và thứ tự khóa để tránh sai lệch tồn kho, coupon hoặc ghi trùng nghiệp vụ.
- COD và ZaloPay có ngữ nghĩa xác nhận mua khác nhau; không ghi PURCHASE chỉ vì đơn vừa được tạo.
- ZaloPay có callback kiểm tra chữ ký, xử lý lặp an toàn và xác minh return ở backend.
- Đơn ZaloPay chưa thanh toán có thời hạn giữ; có luồng tiếp tục thanh toán và tác vụ hết hạn theo cấu hình.
- Hủy/thanh toán thất bại giải phóng tồn và hoàn quyền coupon theo quy tắc đã triển khai.
- Hoàn tiền ZaloPay tự động chưa được triển khai; trạng thái hoàn tiền nội bộ không có nghĩa đã gọi thành công API refund của nhà cung cấp.

### 4.7. Đánh giá sản phẩm

- Customer đủ điều kiện mua/giao hàng mới được tạo review.
- Rating 1–5 và nội dung nhận xét; chống review trùng theo ràng buộc dữ liệu.
- Review mới ở `PENDING`; Admin duyệt `APPROVED` hoặc từ chối `REJECTED`.
- Chỉ review được duyệt được hiển thị công khai và tham gia aggregate nội bộ.
- PDP hiển thị tổng quan sao, phân bố sao, danh sách có phân trang/sắp xếp và form khi đủ điều kiện.
- Tạo review phát event để ghi nhận hành vi REVIEW và gửi thông báo.

### 4.8. Thông báo và quản trị

- Có API danh sách thông báo, số chưa đọc, đánh dấu từng thông báo/tất cả đã đọc.
- Email giao dịch qua consumer RabbitMQ; lỗi nghiệp vụ phụ không được đảo ngược transaction chính đã commit.
- UI Admin hiện có các nhóm catalog, inventory, coupons, orders và reviews.
- Dashboard tổng hợp KPI, đo impression/click/CTR và quản trị người dùng đầy đủ chưa được xác nhận là deliverable đã hoàn thành. Không tính những mục chỉ có trong requirements thành chức năng đã triển khai.

## 5. Tổng quan hệ thống gợi ý

### 5.1. Bài toán và tên phương pháp

Đầu vào là lịch sử hành vi của người dùng, ngữ cảnh phiên và thuộc tính sản phẩm; đầu ra là danh sách sản phẩm được sắp xếp để hiển thị trên UI.

Phương pháp hiện dùng có thể mô tả là **gợi ý lai dựa trên tính điểm đa yếu tố, kết hợp hồ sơ nội dung, tương tác cá nhân, tín hiệu toàn cục và tái xếp hạng theo phiên**.

Từ “hybrid” ở đây không có nghĩa kết hợp hai mô hình ML. Hệ thống không học latent embedding, không tìm hàng xóm người dùng, không collaborative filtering và không dự đoán xác suất mua bằng mô hình được huấn luyện. Các trọng số là tham số thiết kế đang khóa, chưa phải hệ số tối ưu được học từ dữ liệu.

### 5.2. Hai mô hình dữ liệu phục vụ gợi ý

| Mô hình | Nội dung | Vai trò |
|---|---|---|
| Hồ sơ dài hạn — preference snapshot | Tổng điểm category/brand; phân bố giá quan sát; số tương tác; thời điểm tính | Đại diện lịch sử người dùng tại một mốc batch |
| Ngữ cảnh phiên — recent session events | Tối đa 20 cặp sản phẩm/loại hành vi gần nhất, thuộc tính và timestamp | Điều chỉnh thứ hạng theo ý định ngắn hạn |

Ngoài ra có **candidate pool** gồm tối đa 150 sản phẩm đã tính base score. Đây là dữ liệu dẫn xuất, không phải danh sách 150 sản phẩm chắc chắn được hiển thị.

### 5.3. Kiến trúc hai tầng

```mermaid
flowchart TD
    Events[(user_events)] --> Batch[PreferenceComputationService]
    Batch --> Snapshot[(user_preference_snapshots)]
    Snapshot --> Scoring[CandidateScoringService: 5 tín hiệu + price multiplier]
    Catalog[Catalog qua read boundary] --> Scoring
    Events --> Scoring
    Scoring --> Cache[(Redis: top 150 candidate)]
    Request[Request Home/PDP] --> Read[Lấy personalized hoặc trending]
    Cache --> Read
    Read --> Filter[Hard filter: ACTIVE, tồn, đã mua, PDP exclusion]
    Session[(Redis: 20 pair phiên)] --> Boost[Session boost]
    Filter --> Boost
    Boost --> Diversity[Greedy diversity]
    Diversity --> Top[Top K: 12..20]
    Top --> UI[Widget sản phẩm]
```

Tầng 1 làm việc tốn tài nguyên hơn ở nền. Tầng 2 chỉ lọc và xếp hạng một pool nhỏ trên mỗi request, không tính lại snapshot hoặc chấm toàn catalog.

## 6. Dữ liệu hành vi và luồng tiếp nhận

### 6.1. Các bảng và dữ liệu dẫn xuất

| Thành phần | Nội dung đang sử dụng |
|---|---|
| `user_events` | ID, user/session, event type, product/category, metadata JSONB, created_at |
| `user_preference_snapshots` | Category/brand scores, price preference, interaction count và thời điểm tính |
| Catalog | Category, brand, giá, ACTIVE, aggregate rating, review count và total sold |
| Inventory | Variant active và lượng tồn khả dụng |
| Order snapshot | User, phương thức thanh toán, thời điểm hiệu lực, product, quantity và unit price |
| `recommendation_logs` | Schema cho IMPRESSION/CLICK; chưa coi là luồng đo CTR hoàn chỉnh đang chạy |

V17 bổ sung unique index cho idempotency key trong metadata. V18 bổ sung biểu diễn price preference và thông tin tính snapshot. Các cột giá/thời gian legacy hiện được đồng bộ khi UPSERT; không phải hai mô hình sở thích được tính độc lập. Việc giảm trùng biểu diễn dữ liệu là một điểm cần tiếp tục rà soát.

### 6.2. Sự kiện và điểm phát sinh thực tế

| Event | Nguồn ghi nhận |
|---|---|
| `VIEW_PRODUCT` | Load chi tiết sản phẩm thành công trên PDP |
| `ADD_TO_CART` | Thêm giỏ thành công tại PDP và quick-add ProductCard; có variant đã resolve |
| `ADD_TO_WISHLIST` | Nhánh thêm thành công trên PDP; không ghi khi remove hoặc bị yêu cầu login |
| `PURCHASE` | Consumer nhận ZaloPay `payment.completed`, hoặc COD lần đầu tới `DELIVERED` |
| `REVIEW` | Consumer nhận `review.created`; phản ánh hành vi viết review, không chờ duyệt |

API public chỉ nhận ba loại đầu. Client không được tự gửi PURCHASE/REVIEW, tự chọn user ID, điểm, giá hoặc metadata synthetic. Backend resolve identity từ JWT/session và bổ sung category/brand/price từ Catalog boundary.

Hiện chưa có event SEARCH trong enum hành vi; nhập từ khóa hoặc mở danh sách category không tự trở thành tín hiệu riêng. Không dùng thời gian xem trang hay scroll depth trong công thức.

### 6.3. Luồng ghi nhận hành vi UI

```text
Người dùng thao tác thành công
→ Frontend gửi POST /api/v1/events + JWT/session
→ Kiểm tra identity, metadata, rate limit
→ Catalog cung cấp snapshot thuộc tính
→ Ghi PostgreSQL nếu không bị dedup
→ Cập nhật Redis session best effort
→ Request gợi ý kế tiếp sử dụng session mới
```

- Thời gian do server xác định; không tin timestamp client.
- VIEW cùng identity/product trong 5 phút không tạo row mới nhưng vẫn có thể refresh session.
- Popularity có daily cap riêng; không nhầm dedup 5 phút với cap theo ngày.
- Rate limit mặc định đồng thời 60 event/phút/identity và 300 event/phút/IP.
- Chỉ tin `X-Forwarded-For` từ proxy được khai báo; Redis lỗi thì rate limiter fail-open theo thiết kế.
- Lỗi Event API không được chặn thao tác mua sắm, gây toast telemetry hoặc retry vô hạn.
- DB và Redis không phải một transaction phân tán nguyên tử: DB có thể ghi thành công trong khi session update thất bại. Response có `sessionContextUpdated` để phản ánh tình huống này.

### 6.4. Phiên Guest và login merge

Frontend sinh UUID, lưu trong `localStorage` với key `behaviorSessionId` và gửi header `X-Session-Id`. Khi login, event Guest cùng session chưa thuộc user nào được gộp vào user hiện tại; thao tác idempotent. Lỗi merge không được làm hỏng login. Logout xoay UUID mới để tránh mang nguyên ngữ cảnh ngắn hạn sang người dùng kế tiếp.

Session UUID chỉ là định danh hành vi do client giữ, không phải bằng chứng xác thực hoặc căn cứ phân quyền.

### 6.5. Sự kiện mua hàng và tính lặp an toàn

- Mỗi cặp order/product có một logical PURCHASE, kể cả mua nhiều variant cùng product.
- Idempotency key: `PURCHASE:{orderId}:{productId}`; REVIEW dùng `REVIEW:{reviewId}`.
- Thời gian PURCHASE là thời điểm hiệu lực giao dịch: paidAt hoặc first DELIVERED, không phải lúc consumer chạy.
- Ghi mới PURCHASE xong và transaction commit mới kích hoạt recompute bất đồng bộ; không recompute theo từng item của cùng lần xử lý order.
- Redelivery không tạo thêm event và không trigger lại khi không insert được dòng mới.
- Code hiện cũng yêu cầu refresh sau một REVIEW được ghi mới; đây là trigger bổ sung cần được nhắc khi đối chiếu chính sách freshness, không phải event làm mới session.

## 7. Tầng 1 — Xây hồ sơ và tính điểm nền

### 7.1. Trọng số hành vi dài hạn và suy giảm thời gian

| Hành vi | Trọng số dài hạn | Trọng số ngắn hạn trong session |
|---|---:|---:|
| VIEW_PRODUCT | 1 | 1 |
| ADD_TO_CART | 3 | 3 |
| ADD_TO_WISHLIST | 4 | 2 |
| REVIEW | 5 | Không sử dụng |
| PURCHASE | `6 × min(quantity,3)` | Không sử dụng |

```text
decay(e) = exp(-0.01 × ageDays(e))
contribution(e) = weight(e) × decay(e)
```

Mọi phép tính một lượt dùng chung `evaluationTime` theo UTC. Với hệ số 0.01/ngày, contribution còn khoảng 50% sau 69.3 ngày. Hành vi mới được ưu tiên hơn nhưng lịch sử cũ không bị cắt đột ngột.

Quantity PURCHASE được chặn tối đa 3 để một lần mua số lượng lớn không áp đảo toàn hồ sơ. REVIEW hiện là tín hiệu quan tâm dương bất kể số sao; chưa có cơ chế giảm sở thích vì review thấp.

### 7.2. Category và brand

Tổng hợp contribution theo category và brand, sau đó chuẩn hóa bằng giá trị lớn nhất tương ứng của chính user:

```text
categoryMatch(u,p) = categoryScore(u,category(p)) / maxCategoryScore(u)
brandMatch(u,p) = brandScore(u,brand(p)) / maxBrandScore(u)
```

Nếu mẫu số bằng 0 thì signal bằng 0. Đây là chuẩn hóa theo max, không phải phân bố xác suất có tổng bằng 1. Một lịch sử rất ít vẫn có thể cho một category đạt 1; hiện chưa có hệ số confidence theo độ dày lịch sử.

### 7.3. Interaction — quan tâm đối với chính sản phẩm

```text
I(u,p) = tổng contribution của user u trên product p
ImaxEligible = max I(u,q), với q có tương tác và chưa mua
interaction(u,p) = clamp(I(u,p)/ImaxEligible, 0, 1)
```

Sản phẩm đã mua hoặc mẫu số bằng 0 có interaction bằng 0. Sản phẩm đã mua được loại khỏi mẫu số để PURCHASE có trọng số lớn không làm giảm tương đối mọi món chưa mua. Mẫu số được xác định từ lịch sử user, không phụ thuộc candidate pool.

Hệ quả: sản phẩm đã xem/thêm giỏ có lợi thế so với sản phẩm chưa từng tương tác. Điều này hỗ trợ tiếp tục cân nhắc nhưng cũng có thể làm danh sách lặp và giảm khám phá.

### 7.4. Popularity — mức quan tâm toàn cục

```text
P(p) = tổng contribution hợp lệ của toàn hệ thống trên p
popularity(p) = ln(1+P(p)) / ln(1+Pmax)
```

Nếu Pmax bằng 0 thì signal bằng 0. Logarithm giảm mức áp đảo của sản phẩm có quá nhiều tương tác.

Riêng VIEW, mỗi cặp `(canonicalIdentity,productId)` đóng góp tối đa một VIEW mỗi ngày UTC; chọn bản mới nhất trong ngày. Identity ưu tiên user ID, nếu chưa login dùng session ID. Event sau evaluationTime bị loại trước khi aggregation.

Popularity có time decay, **không dùng Bayesian** và không cộng total_sold vào hybrid cá nhân. Total_sold chỉ dùng bootstrap trending khi chưa có tín hiệu hành vi phù hợp.

### 7.5. Rating — Bayesian Weighted Rating

```text
C = Σ(reviewCount × avgRating) / Σ(reviewCount)
WR(p) = v/(v+5) × R + 5/(v+5) × C
rating(p) = clamp(WR(p)/5, 0, 1)
```

Trong đó R là avgRating, v là reviewCount của sản phẩm; C là trung bình catalog có trọng số theo số review. Catalog không có review thì C bằng 0; sản phẩm chưa có review nhận WR bằng C.

Mục đích là tránh một sản phẩm có rất ít review nhưng điểm tuyệt đối được đánh giá quá cao. Cần lưu ý aggregate catalog ban đầu có nguồn crawl/seed, không đồng nghĩa toàn bộ review đó tồn tại trong bảng review nội bộ. Đây là giới hạn về provenance dữ liệu phải công khai.

### 7.6. Sở thích giá

Chỉ lấy price snapshot dương từ CART, WISHLIST và PURCHASE. Không lấy VIEW vì có thể chỉ xem thử; không lấy REVIEW để tránh tính đôi giao dịch hoặc dùng giá đã thay đổi. Quantity không nhân bản số quan sát giá.

- Center là trung bình cộng các giá quan sát.
- P25/P75 dùng nội suy tuyến tính tại vị trí zero-based `p × (n−1)`, tương đương `percentile_cont`.
- Ví dụ `[100,200,300,400]` cho P25=175, P75=325; `[100,200,300,400,500]` cho P25=200, P75=400.

| Điều kiện | Price multiplier |
|---|---:|
| Dưới 3 quan sát hoặc center không dương | 1.0 |
| Giá thuộc [P25,P75] | 1.2 |
| Ngoài khoảng trên, lệch center không quá 50% | 1.0 |
| Lệch center trên 50% | 0.8 |

Các quan sát giá hiện không được nội suy percentile theo trọng số decay; không nên mô tả thành weighted percentile.

### 7.7. Công thức kết hợp và ứng viên

```text
score = 0.30 × categoryMatch
      + 0.20 × brandMatch
      + 0.20 × interaction
      + 0.15 × popularity
      + 0.15 × rating

baseScore = score × priceMatchMultiplier × recentContextBoost
```

Năm signal được đưa về [0,1]. Core v2 giữ `recentContextBoost=1.0`: không dùng boost batch cũ để đại diện cho ý định hiện tại khi cache sống nhiều giờ.

Ví dụ minh họa, không phải số đo user thật:

```text
category=1; brand=0.5; interaction=0.4; popularity=0.6; rating=0.8
score = 0.30 + 0.10 + 0.08 + 0.09 + 0.12 = 0.69
price multiplier=1.2 → baseScore=0.828
```

Chấm sản phẩm active, lấy tối đa 150 ứng viên theo `baseScore DESC → ratingScore DESC → productId ASC`. Rating tie-break không phải tín hiệu thứ sáu. Score làm tròn 8 chữ số thập phân; productId giúp kết quả xác định khi hòa điểm.

Với cấu hình mặc định, base có thể tới 1.2; đây là điểm xếp hạng, không phải xác suất và không bắt buộc nằm trong [0,1].

## 8. Tầng 2 — Phục vụ online và tái xếp hạng

### 8.1. Lấy nguồn và lọc cứng

API `GET /api/v1/recommendations` nhận k trong [12,20] và optional `excludeProductId`. User có cache dùng personalized; còn lại dùng trending theo cơ chế fallback.

Loại khỏi danh sách:

1. Product không ACTIVE.
2. Không có ít nhất một variant active với `quantity - reserved_quantity > 0`.
3. Product đã có PURCHASE hợp lệ của user.
4. Product hiện tại khi PDP truyền exclusion.

Inventory được đọc bằng một bulk query theo danh sách product ID qua `InventoryAvailabilityReader`, không query từng candidate. Nếu sau lọc còn ít sản phẩm thì có thể trả ít hơn k, không bù bằng sản phẩm không hợp lệ.

### 8.2. Session similarity và boost

Session giữ tối đa 20 **cặp** `(productId,eventType)` gần nhất; một sản phẩm có VIEW và CART có thể chiếm hai pair. Gửi lại cùng pair chỉ cập nhật bản mới nhất, không cộng vô hạn bản ghi giống nhau.

```text
PriceSim(a,b) = max(0, 1 - abs(ln(priceA/priceB))/ln(3))

sim(p,v) = 0.5 × [cùng category]
         + 0.3 × [cùng brand]
         + 0.2 × PriceSim(p,v)

S(p) = Σ(weightSession(e) × 2^(-ageMinutes(e)/30) × sim(p,eventProduct))
sessionSim(p) = S(p)/(S(p)+1)
finalScore(p) = baseScore(p) × (1 + 0.5 × sessionSim(p))
```

- Đây là phép similarity theo thuộc tính do hệ thống định nghĩa, không phải cosine similarity hay embedding.
- Half-life phiên là 30 phút; PriceSim bằng 0 khi dữ liệu giá không hợp lệ.
- Không có session event thì final bằng base.
- Hệ số boost nằm từ 1 tới sát 1.5; không đảo thứ tự tùy ý.
- Base bằng 0 thì final vẫn bằng 0; món ngoài pool không thể tự xuất hiện chỉ nhờ session boost.
- Với ví dụ base=0.828, S=1 thì final=1.035. Điểm vượt 1 không phải lỗi.

### 8.3. Diversity — đa dạng hóa bằng greedy

Tại từng vị trí, tính lại adjusted score cho mọi ứng viên còn lại:

```text
adjusted = finalScore
Nếu category trùng cả hai sản phẩm vừa chọn: adjusted ×= 0.75
Nếu brand trùng sản phẩm liền trước:          adjusted ×= 0.75
```

Nếu vi phạm cả hai, hệ số là 0.5625. Chọn món có adjusted lớn nhất, thêm vào kết quả rồi xét lại vị trí tiếp theo.

Thứ tự hòa điểm: `adjusted DESC → finalScore DESC → baseScore DESC → ratingScore DESC → productId ASC`.

Đây là **phạt mềm**, không phải ràng buộc mỗi category/brand chỉ được xuất hiện một lần. Sản phẩm vượt trội vẫn có thể được chọn dù bị phạt. API trả finalScore trước diversity; không được hiểu thứ tự cuối luôn là finalScore giảm dần hoặc nhầm finalScore là adjusted score.

Với N≤150, E≤20, K≤20, session scoring khoảng O(N×E), greedy khoảng O(N×K) do chỉ nhìn tối đa hai món vừa chọn. Pool giới hạn giúp phần ranking online gọn; con số này không bao gồm thời gian DB/Redis/network và không thay thế đo tải thực tế.

## 9. Cache, điều phối và khả năng chịu lỗi

| Key/tác vụ | Cấu trúc hoặc chính sách |
|---|---|
| `rec:{userId}` | JSON danh sách tối đa 150 CandidateRecord; TTL 7 giờ |
| `rec:trending` | Cùng shape; TTL 15 phút; global popularity hoặc bootstrap total_sold |
| `sess:{sessionId}:recent` | Redis ZSET, tối đa 20 pair; TTL 2 giờ, refresh khi ghi hợp lệ |
| `rec:compute:{userId}` | Khóa owner token NX, TTL 60 giây |
| Batch cá nhân hóa | Khi bật scheduler: mỗi 6 giờ UTC, cùng evaluationTime cho một lượt |
| Refresh trending | Khi bật scheduler: mặc định 10 phút, cấu hình được |
| Admin recompute | Đồng bộ; trả tóm tắt candidateCount/computedAt hoặc 409 khi đang tính |

CandidateRecord schema v2 có productId, baseScore, ratingScore, categoryId, brandId, price, computedAt và schemaVersion. Record cũ không tương thích được coi như cache miss.

Các cơ chế quan trọng:

- Các trigger sử dụng cùng đường tính snapshot → scoring → ghi đè cache, không chỉ xóa key.
- Cache miss của user có snapshot hoặc lịch sử sẵn có enqueue tính bất đồng bộ; request hiện tại vẫn fallback. Guest/user không có event không tự tạo snapshot.
- Khởi tạo lần đầu từ lịch sử vừa được bổ sung trong working tree; cần phân biệt code/test với việc backend đang chạy đã được restart bằng phiên bản này hay chưa.
- Single-flight hạn chế tính trùng cùng user khi lock còn hiệu lực; Lua compare-and-delete chỉ owner đúng mới được nhả khóa.
- Worker lỗi để lock hết TTL; lỗi một user trong batch không được làm dừng mọi user khác.
- Lock có TTL cố định 60 giây, không phải bảo đảm tính toán kéo dài tùy ý vẫn độc quyền; thời gian batch/lock là rủi ro cần đo khi dữ liệu tăng.
- Redis session lỗi không làm mất event đã ghi PostgreSQL. Redis cache lỗi có thể dùng trending projection trong bộ nhớ còn thời hạn; đây không phải phục hồi vô hạn hoặc fallback snapshot cho mọi user.
- Khi không có trending khả dụng và hệ thống đã có behavior, serving có thể enqueue rebuild rồi trả rỗng; widget hiện ẩn ở trạng thái rỗng/lỗi.
- Scheduler mặc định **tắt** ở cấu hình hiện tại; có code scheduler không có nghĩa môi trường đang tự refresh mỗi 6 giờ.

## 10. Ranh giới module và luồng end-to-end

### 10.1. Read ports

| Boundary | Chủ sở hữu và trách nhiệm |
|---|---|
| `EventCatalogReader` | Catalog: snapshot sản phẩm và thông tin scoring/ACTIVE |
| `UserBehaviorReader` | User: lịch sử hành vi, danh sách user có history, tập đã mua |
| `InventoryAvailabilityReader` | Inventory: bulk product còn ít nhất một variant khả dụng |
| `OrderPurchaseReader` | Order: giao dịch mua hợp lệ và item snapshot |
| `GuestEventMergePort` | User: gộp event Guest; Auth gọi qua contract |

Order/Review phát sự kiện qua RabbitMQ, không gọi repository hay service tính điểm của Recommendation theo chiều ngược. Read boundary giúp không mở lại contract mutation của phase đã đóng.

### 10.2. Luồng xem sản phẩm đến nhận gợi ý

```mermaid
sequenceDiagram
    participant U as Người dùng
    participant UI as React PDP
    participant EV as Event API
    participant DB as PostgreSQL
    participant R as Redis
    participant REC as Recommendation API
    U->>UI: Mở sản phẩm A
    UI->>EV: VIEW_PRODUCT(A), best effort
    EV->>DB: Ghi event hoặc dedup
    EV->>R: Upsert session
    UI->>REC: GET recommendations, excludeProductId=A
    REC->>R: Đọc candidate và recent session
    REC->>REC: Filter, boost, greedy diversity
    REC-->>UI: productId, baseScore, finalScore, source
    UI-->>U: Hiển thị cards theo thứ tự trả về
```

Sơ đồ thể hiện các bước nghiệp vụ; frontend hiện **không await Event API trước khi lấy recommendation**, nên thứ tự hoàn tất hai request không được bảo đảm như thứ tự trình bày. Đây là khoảng hở cần kiểm thử trình duyệt, không được coi đã có read-your-writes cho session.

### 10.3. Luồng mua hàng

```text
COD lần đầu DELIVERED / ZaloPay payment.completed
→ RabbitMQ consumer
→ OrderPurchaseReader resolve order/item/effectiveAt
→ Insert PURCHASE idempotent trong PostgreSQL
→ After commit enqueue recompute
→ Snapshot + candidate cache được ghi lại
→ Request sau lọc tập đã mua và phục vụ danh sách mới
```

Có độ trễ consumer: ngay sau thao tác thanh toán/trạng thái, PURCHASE có thể chưa tới durable event store. Không tuyên bố mọi thay đổi hiển thị đồng bộ tức thì.

## 11. UI/UX đang áp dụng và vấn đề quan sát được

### 11.1. Cách hiển thị hiện tại

- Home: tiêu đề “Xu hướng” khi source trending, “Gợi ý cho bạn” khi personalized.
- PDP: “Có thể bạn cũng thích”, truyền product ID hiện tại để loại khỏi danh sách.
- Dùng lại ProductCard, giữ thứ tự serving, loại ID trùng; tải detail để dựng card.
- Có skeleton lúc tải; grid 4 cột desktop, 3 cột ở breakpoint trung gian, 2 cột trên màn hình nhỏ.
- Widget ẩn khi lỗi/rỗng, không chặn phần mua sắm còn lại.
- Không polling hoặc tự refetch khi một event mới được gửi trong cùng lần mount. Muốn nhận thứ hạng mới cần request mới qua reload/remount.
- Chuyển PDP có `key={product.id}` và exclusion mới, nên code dự kiến lấy lại gợi ý; không có cơ sở kết luận toàn bộ hiện tượng lặp là do React luôn giữ nguyên request cũ.

### 11.2. Hiện tượng A → B → C vẫn thấy gần cùng danh sách

| Nguyên nhân/khả năng | Mức xác nhận | Diễn giải |
|---|---|---|
| PDP dùng cùng pool người dùng, chỉ thêm exclusion | Đã xác nhận từ code | Chưa có anchor similarity riêng theo sản phẩm hiện tại |
| Bấm chính sản phẩm được đề xuất tiếp tục củng cố nhóm đang được ưu tiên | Hệ quả có thể xảy ra của công thức | Điểm có thể tăng mà thứ tự hoặc thành viên top K vẫn ít đổi |
| Request recommendation đi trước khi VIEW cập nhật Redis | Rủi ro từ luồng bất đồng bộ | Chưa tái hiện trực tiếp trong phiên của người dùng |
| Pool giới hạn/base thấp làm ý định mới khó vào top K | Giới hạn toán học đã xác định | Boost không quá gần 1.5 và không đưa món ngoài pool vào |

Đánh giá: danh sách gần giống có thể đúng với quy tắc hiện tại nhưng **chưa chứng minh UX gợi ý theo ngữ cảnh tốt**. Nếu chính sản phẩm đang xem vẫn xuất hiện thì là sai exclusion; nếu chỉ gần giống thì cần so sánh ID/điểm/thứ tự trước khi gọi đó là bug.

Không chọn giải pháp “xáo trộn ngẫu nhiên để nhìn khác”. Mục tiêu là thay đổi có lý do, đúng ngữ cảnh và có thể đo lường.

## 12. Kiểm thử và bằng chứng tiến độ

### 12.1. Các mốc đã có tài liệu

| Mốc | Kết quả được ghi nhận tại thời điểm đóng mốc |
|---|---|
| Phase 9 — Review | Backend 245 tests run, 0 failures/errors, 2 sandbox skips; có PostgreSQL và runtime Review smoke |
| Phase 10B — Hành vi/session | Backend 305 tests run, 0 failures/errors, 2 skips; frontend 28/28, lint/build đạt; backfill lần 1 thêm 5, lần 2 thêm 0 |
| Phase 10C — Batch/scoring | Backend 316 tests run, 0 failures/errors, 2 skips; có test công thức, percentile, UPSERT/cache integration |
| Phase 10E — Widget/runtime | Backend 340 tests run, 0 failures/errors, 2 skips; frontend 46/46, lint/build đạt; có browser smoke Home/PDP và API runtime cô lập |

Đây là **kết quả lịch sử theo từng mốc**, không cộng dồn số test và không diễn đạt “340 passed” khi trong 340 có 2 skipped. Các thay đổi sau mốc 10E đang có trong working tree; báo cáo này không chạy lại full gate và không dùng tổng XML của các lượt targeted trong `target/` làm số liệu full suite mới.

### 12.2. Nhóm tính đúng được kiểm thử

- Mẫu số bằng 0, cold-start và catalog không review.
- Interaction loại sản phẩm đã mua khỏi ImaxEligible; quantity PURCHASE cap 3.
- Price observations đúng loại event và percentile nội suy.
- Popularity daily cap UTC, decay và xử lý event tương lai.
- Bayesian rating, price multiplier và fixture tính điểm.
- Session boost, decay, pair dedup, trim 20 và refresh TTL bằng Lua.
- Greedy diversity và tie-break xác định.
- PURCHASE/REVIEW redelivery, partial duplicate, unique idempotency và sau commit.
- Login vẫn thành công khi merge DB lỗi; rate limit và trusted proxy.
- Bulk inventory/PDP exclusion; quyền ADMIN và single-flight.
- Khởi tạo cá nhân hóa từ lịch sử khi chưa có snapshot; cold-start không bị tính thừa.

### 12.3. Điều chưa được chứng minh

- Chưa có benchmark người dùng thật đủ lớn để kết luận tăng Precision/Recall/CTR hoặc chuyển đổi.
- Chưa có online A/B test và chưa có CTR pipeline hoàn chỉnh làm bằng chứng hiệu quả.
- Chưa xác nhận nguyên nhân timing của hiện tượng lặp trong đúng phiên trình duyệt được phản ánh.
- Chưa đo tải catalog/user lớn; runtime một fixture không phải cam kết latency production.
- Hai sandbox tests bỏ qua là bài test ngoài cần opt-in, không có nghĩa provider thành công trong mọi điều kiện thực tế.
- Smoke lịch sử trên dữ liệu cô lập chứng minh luồng kỹ thuật, không chứng minh dữ liệu dev hiện tại đã được làm sạch mọi thay đổi smoke cũ.

## 13. Ưu điểm và giá trị của cách làm hiện tại

| Ưu điểm | Giá trị đối với đồ án |
|---|---|
| Giải thích được | Mỗi sản phẩm có lý do điểm từ category, brand, interaction, popularity, rating và giá |
| Không cần tập huấn luyện lớn | Có thể triển khai khi chưa có nhiều giao dịch; vẫn có trending fallback |
| Tách dài hạn/ngắn hạn | Không cần recompute toàn catalog để phản ứng với session |
| Gắn với thương mại thực | Lọc ACTIVE/tồn/đã mua, đọc giá và đơn qua boundary |
| Có cơ chế ổn định vận hành | Idempotency, after-commit, single-flight, TTL và fallback |
| Kiểm thử tái lập được | Công thức, thời điểm tính và tie-break xác định |
| Giới hạn chi phí online | Xử lý trên pool tối đa 150 thay vì toàn bộ lịch sử/catalog |
| Không phụ thuộc hạ tầng ML | Tập trung vào thiết kế thuật toán, dữ liệu, nghiệp vụ và đánh giá |

Giá trị kỹ thuật không chỉ nằm ở tổng có trọng số mà còn ở pipeline thu thập đáng tin cậy, xử lý thời gian, chống ghi lặp, chuẩn hóa, phân tầng tính toán và khả năng giải thích.

## 14. Nhược điểm, giới hạn và rủi ro

| Hạn chế | Ảnh hưởng và việc cần làm rõ |
|---|---|
| Trọng số do thiết kế, chưa được thực nghiệm xác nhận tối ưu | Chưa thể nói 0.30/0.20/0.20/0.15/0.15 là bộ tốt nhất |
| Dữ liệu hành vi ít hoặc thiên lệch | Hồ sơ mỏng, hai user có thể giống nhau; cần công khai quy mô dữ liệu khi đánh giá |
| Chuẩn hóa theo max trên lịch sử mỏng | Một VIEW có thể cho category/interaction đạt 1, dù confidence thấp |
| Interaction ưu tiên món đã tương tác | Dễ lặp, khả năng khám phá bị hạn chế |
| Snapshot/cache chậm cập nhật | Hành vi mới không tự cập nhật base trên mỗi click; scheduler phải được bật đúng môi trường |
| Session boost có trần và chỉ trong pool | Không bảo đảm đổi hẳn danh sách khi chuyển nhu cầu |
| PDP chưa có anchor context riêng | Trải nghiệm “có thể bạn thích” chưa tương đương “tương tự món đang xem” |
| Không có phản hồi âm | Bỏ wishlist, chán một nhóm hàng hoặc review thấp chưa trực tiếp làm giảm sở thích |
| Category equality còn thô | Hai danh mục gần nhau không được coi tương đồng theo taxonomy nếu ID khác |
| Thuộc tính thời trang chưa khai thác | Màu, size, style, phối đồ không tham gia ranking; không phải stylist/complete-the-look |
| Rating catalog có nguồn seed/crawl | Cần phân biệt aggregate ngoài với review nội bộ và thời điểm cập nhật aggregate |
| Feedback loop từ exposure | Sản phẩm xuất hiện nhiều dễ có thêm VIEW và popularity; daily cap chỉ giảm, không loại hết bias |
| Session/IP có thể bị thao túng | Rate limit không giải quyết hoàn toàn bot xoay session/IP; fail-open đánh đổi availability và chống spam |
| Hard filter đã mua mang tính tuyệt đối | COD chưa giao/đơn chưa trả tiền chưa bị loại; sản phẩm mua lặp lại cũng có thể bị loại lâu dài |
| Hàng trong giỏ vẫn được đề xuất | Có thể gây cảm giác lặp; chưa có cart exclusion contract mới |
| Diversity mềm, không đo semantic diversity | Có thể còn nhiều món gần giống hoặc giảm relevance khi phạt; cần đo thay vì chỉ nhìn |
| Chưa có novelty/exploration | Sản phẩm mới, ít event khó được khám phá; không dùng created_at đồng nhất để tự nhận biết hàng mới |
| Đọc lịch sử/global events khi batch | Chi phí tăng theo event/user; hiện chưa chứng minh khả năng mở rộng lớn |
| UI gọi detail theo từng ID để dựng card | Có nhiều request frontend dù inventory backend đã bulk; cần đo latency riêng |
| Race Event API và Recommendation API | Có thể session mới chưa kịp phản ánh trong danh sách vừa tải |
| Ẩn widget khi lỗi | Bảo vệ luồng mua sắm nhưng khó nhận biết nguyên nhân; cần quan sát/log khi chẩn đoán |

Theo bối cảnh catalog đã ghi nhận trước đó có khoảng 300 sản phẩm, 12 category, 66 brand, style trống và created_at tương đối đồng nhất. **Buổi tổng hợp này không query lại DB**, vì vậy các con số đó chỉ là bối cảnh trước đây, không phải thống kê trực tiếp mới; cần xác nhận lại trước khi dùng làm bảng số liệu chính thức.

## 15. Kế hoạch đánh giá hiệu quả cần hoàn thiện

### 15.1. Đánh giá đúng thuật toán và hiệu quả là hai việc khác nhau

Test vector trả đúng điểm chứng minh implementation bám công thức; không chứng minh sản phẩm hữu ích với người dùng. Đánh giá chất lượng cần có lịch sử/target độc lập và baseline.

### 15.2. Thiết kế đánh giá đề nghị trao đổi

1. Chốt tập dữ liệu, số user, số event, nguồn dữ liệu và tiêu chí đủ lịch sử.
2. Chia theo thời gian: prediction tại t dùng batch boundary b≤t; training chỉ chứa event trước b, session chỉ trước t.
3. Không đưa held-out hoặc sự kiện tương lai vào popularity, snapshot, candidate hay session. Với đánh giá lịch sử, phải công khai nếu không có snapshot rating/tồn kho đúng thời điểm để tránh tuyên bố replay hoàn toàn point-in-time.
4. So sánh hệ thống hiện tại với popularity/trending; bổ sung content-only và random seed cố định nếu phù hợp. Baseline phải dùng cùng catalog khả dụng và quy tắc loại trừ tại thời điểm so sánh.
5. Chốt chỉ số chính trước khi nhìn kết quả; không tự thay trọng số vì muốn số đẹp.
6. Báo cả relevance và diversity, số user có kết quả, số target và cold-start; không chỉ chọn vài tài khoản thuận lợi.
7. Nếu dùng synthetic cho kiểm thử thuật toán thì tách marker/seedRunId, công khai giả định, không suy ra hiệu quả khách thật. Hướng công việc hiện tại ưu tiên hành vi thực, không mở rộng bộ demo persona.

### 15.3. Chỉ số dự kiến

| Chỉ số | Câu hỏi trả lời |
|---|---|
| Precision@K | Bao nhiêu món trong top K trùng target liên quan đã định nghĩa? |
| Recall@K | Top K thu hồi được bao nhiêu target của user? |
| HitRate@K | Bao nhiêu user/lượt dự đoán có ít nhất một target xuất hiện? |
| NDCG@K/MRR@K | Target có nằm đủ cao trong thứ hạng không? |
| Category/brand coverage | Danh sách có bị tập trung vào một vài nhóm không? |
| Overlap giữa user | Các hồ sơ thực sự khác nhau có nhận danh sách quá giống nhau không? |
| Thay đổi theo phiên | Với base giữ nguyên, hành vi mới có tăng điểm/đổi hạng các ứng viên liên quan không? |
| Latency/error/fallback rate | Gợi ý có đủ ổn định và nhanh để sử dụng thực tế không? |
| CTR về sau | Bao nhiêu gợi ý thực sự hiển thị được bấm? Cần impression/click pipeline đúng trước khi đo |

Overlap thấp không tự chứng minh relevance cao; danh sách khác nhau ngẫu nhiên cũng có overlap thấp. CTR cao cũng không tự chứng minh tăng hài lòng hoặc chuyển đổi. Nếu lift không dương, báo cáo nguyên trạng và phân tích thay vì chọn bỏ baseline.

## 16. Công việc tiếp theo theo mức ưu tiên

| Ưu tiên | Công việc | Tiêu chí hoàn thành |
|---|---|---|
| P0 | Tái hiện luồng PDP A→B→C | Lưu request/event timing, product ID, điểm và thứ tự; phân biệt lỗi với giới hạn thiết kế |
| P0 | Kiểm chứng freshness trên app đang chạy | Backend đúng phiên bản; event ghi thành công; source và snapshot/cache thay đổi đúng trigger |
| P0 | Rà soát tracking tại các điểm mua sắm thực | Hành động thành công được ghi một cách phù hợp; lỗi commerce không tạo tín hiệu sai |
| P1 | Đánh giá chất lượng trên dữ liệu được phép sử dụng | Có protocol, baseline và số liệu tái lập; không tuning trên tập test |
| P1 | Xin ý kiến về ngữ cảnh PDP | Chốt giữ user-centric, đổi cách gọi UI hay thiết kế thêm context; chưa tự đổi công thức/contract |
| P1 | Rà soát dữ liệu và provenance rating | Phân biệt seed/crawl/nội bộ, dữ liệu thật/thử, xác nhận quy mô trước khi báo cáo định lượng |
| P2 | Dashboard và impression/click/CTR theo Phase 11 | Có định nghĩa impression, chống ghi lặp, không làm thay đổi scoring hoặc chặn UI |
| P2 | Hoàn thiện báo cáo và triển khai | Sơ đồ, test evidence, hướng dẫn vận hành, giới hạn và kiểm tra môi trường triển khai |

Đề xuất sửa lỗi hoặc điều chỉnh thiết kế chỉ được thực hiện sau khi xác định nguyên nhân, có test tái hiện và được chốt phạm vi. Không bổ sung công nghệ ngoài stack hiện có.

## 17. Câu hỏi xin ý kiến giảng viên hướng dẫn

### 17.1. Câu hỏi ưu tiên trong buổi trao đổi

| Câu hỏi | Lý do xin góp ý | Hướng hiện tại để giảng viên phản biện |
|---|---|---|
| Với phạm vi đồ án, hệ gợi ý tính điểm không ML như hiện tại đã đủ chiều sâu chưa? | Cần tập trung đóng góp đúng trọng tâm, tránh thêm chức năng hình thức | Chứng minh chiều sâu qua thiết kế hai tầng, temporal processing, đánh giá và giải thích |
| Nên coi Home và PDP là cùng bài toán gợi ý hay hai mục tiêu khác nhau? | Hiện PDP lặp danh sách do vẫn user-centric | Ưu tiên xác định đúng ngữ cảnh, không xáo ngẫu nhiên để tạo cảm giác khác |
| PDP nên ưu tiên sản phẩm tương tự hay sản phẩm bổ trợ/phối đồ? | Hai mục tiêu cần tiêu chí dữ liệu và đánh giá khác nhau | Similar-item khả thi hơn khi chưa có nhãn phối đồ; chưa tự triển khai |
| Chỉ số chất lượng chính nên chọn gì nếu dữ liệu khách thật còn ít? | Cần protocol phù hợp mức dữ liệu và thời gian đồ án | Chọn một chỉ số relevance chính, thêm diversity và kiểm thử session; công khai giới hạn |
| Nếu chưa chứng minh lift dương so với popularity, cần trình bày mức độ hoàn thành thế nào? | Tránh đồng nhất code đúng với nghiên cứu thành công | Báo kết quả âm trung thực và lý giải bằng dữ liệu |

### 17.2. Câu hỏi chuyên sâu về thuật toán

1. Năm trọng số cố định hiện tại nên được xem là baseline thiết kế, hay cần ablation để bảo vệ từng lựa chọn? Mức thực nghiệm tối thiểu nào phù hợp đồ án?
2. Chuẩn hóa theo max khiến lịch sử một event có thể đạt signal 1; có cần confidence theo độ dày lịch sử, hay giữ nguyên và trình bày hạn chế?
3. Interaction nên ưu tiên tiếp tục cân nhắc món đã xem đến mức nào để không giảm khám phá sản phẩm mới?
4. Review ít sao có nên là phản hồi âm về sản phẩm/category/brand không? Cách nào tránh suy luận sai từ một trải nghiệm cá biệt?
5. Trọng số WISHLIST dài hạn 4 nhưng CART 3 có hợp lý về ý định mua trong bối cảnh thời trang không? Cần dữ liệu nào để xác nhận?
6. Bayesian prior m=5 và catalog mean hiện tại có đủ cơ sở khi aggregate rating có nguồn crawl/seed? Nên phân tách hoặc diễn giải nguồn như thế nào?
7. Half-life dài hạn khoảng 69 ngày, session 30 phút và pool 150 có phù hợp quy mô catalog hiện tại không? Cần đo sensitivity tới mức nào trước khi cân nhắc đổi?
8. Có nên phân biệt similarity của category cha/con hoặc nhóm giới tính thay vì chỉ cùng ID? Nếu có, làm sao tránh biến đổi ngoài phạm vi năm yếu tố đã khóa?
9. Lọc mọi sản phẩm đã mua có phù hợp thời trang mua lặp không, hay cần cửa sổ thời gian? Hiện quy tắc đơn giản có chấp nhận được nếu nêu rõ giới hạn?
10. Greedy diversity nên được đánh giá bằng coverage hay thêm thước đo intra-list similarity? Mức trade-off relevance/diversity nào nên ưu tiên?

### 17.3. Câu hỏi về đánh giá và phạm vi còn lại

1. Có nên tổ chức một nhóm người dùng trải nghiệm có hướng dẫn để lấy phản hồi định tính, và cần mẫu khảo sát/đồng thuận tối thiểu nào?
2. Leave-last-out theo thời gian có đủ phù hợp với quy mô hiện tại không? Nên ưu tiên CART/WISHLIST hay PURCHASE làm target?
3. Nếu chưa có lịch sử tồn kho/rating theo thời điểm, có thể chấp nhận benchmark temporal ở mức nào và phải ghi hạn chế ra sao?
4. Nên dành thời gian còn lại cho đánh giá thuật toán/PDP trước hay Dashboard/CTR trước? Tiêu chí chấm trọng tâm của đề tài nằm ở đâu?
5. Có nên hiển thị lý do gợi ý ngắn trên UI để tăng khả năng giải thích? Làm sao tránh giải thích quá mức so với dữ liệu thực sự dùng?

## 18. Dàn ý trình bày trực tiếp khoảng 10–15 phút

| Thời lượng dự kiến | Nội dung |
|---|---|
| 1–2 phút | Bài toán, mục tiêu, stack, phạm vi không ML |
| 2–3 phút | Các luồng mua sắm và quản trị đã tích hợp |
| 4–5 phút | Sơ đồ hai tầng, năm tín hiệu, session boost, hard filter, diversity |
| 2 phút | Bằng chứng kiểm thử và phân biệt tính đúng/hiệu quả |
| 2–3 phút | Hiện tượng lặp trên PDP, giới hạn và câu hỏi xin góp ý |

Gợi ý phát biểu kết luận:

> “Đến thời điểm hiện tại, em đã tích hợp được luồng thương mại điện tử chính và engine gợi ý hai tầng có thể giải thích, không sử dụng ML. Các mốc kiểm thử đã chứng minh nhiều quy tắc kỹ thuật, nhưng em chưa kết luận chất lượng gợi ý cao chỉ từ việc widget hiển thị đúng. Khi trải nghiệm thật, em nhận thấy khối gợi ý trên trang chi tiết còn lặp và chưa thể hiện rõ ngữ cảnh sản phẩm. Em mong thầy/cô góp ý giúp em ưu tiên hướng cải thiện, cách đánh giá và mức độ thực nghiệm phù hợp trước khi hoàn thiện đồ án.”

## 19. Tài liệu và mã nguồn đối chiếu

Các đường dẫn bên dưới tương đối từ tài liệu này; không chứa thông tin đăng nhập hoặc secret.

### 19.1. Tài liệu nền và bằng chứng

- [Tổng quan và phạm vi dự án](../requirements/01-project-overview.md).
- [Roadmap triển khai](../implementation-roadmap.md).
- [Kiến trúc modular monolith](../architecture/03-modular-monolith.md).
- [Nguồn chuẩn Recommendation — Spec 09](../architecture/09-two-tier-recommendation-engine.md).
- [Decision log](../architecture/decision-log.md).
- [Phase 8 — Order](2026-10-06-phase-8-order.md), [Phase 9 — Review](2026-10-07-phase-9-review.md).
- [Phase 10B — Event/session](2026-10-12-phase-10b-ingestion.md).
- [Phase 10C — Batch](2026-10-13-phase-10c-batch-computation.md).
- [Phase 10D — Online](2026-10-13-phase-10d-online-serving.md).
- [Phase 10E — Widget/runtime](2026-10-14-phase-10e-frontend-smoke.md).
- [Trusted proxy](../deployment/trusted-proxy.md).

### 19.2. Mã nguồn trọng tâm

Backend nằm tại `backend/src/main/java/com/conglapdev/fashionecommerce/`:

| Nội dung | File tương đối dưới thư mục backend nêu trên |
|---|---|
| Ingestion, validation, session write | `recommendation/service/BehaviorEventService.java` |
| PURCHASE/REVIEW, idempotency và refresh | `recommendation/service/SystemBehaviorEventService.java` |
| Snapshot và price observations | `recommendation/service/PreferenceComputationService.java` |
| Lưu snapshot và đồng bộ legacy | `recommendation/service/PreferenceSnapshotStore.java` |
| Decay, popularity, rating, interaction, price | `recommendation/service/HybridScoring.java` |
| Chấm và chọn candidate/trending | `recommendation/service/CandidateScoringService.java` |
| Session similarity, boost và greedy diversity | `recommendation/service/OnlineRanking.java` |
| Online filter/fallback/bootstrap | `recommendation/service/RecommendationServingService.java` |
| Coordinator và single-flight | `recommendation/service/RecommendationPrecomputeCoordinator.java` |
| Lịch batch/trending | `recommendation/service/RecommendationScheduler.java` |
| Redis cache và TTL projection | `recommendation/service/RedisCandidateCache.java` |

Frontend:

- [Routing và màn hình hiện có](../../frontend/src/App.tsx).
- [PDP và các điểm ghi event](../../frontend/src/pages/ProductDetailPage.tsx).
- [Quick-add ProductCard](../../frontend/src/components/ProductCard.tsx).
- [Widget gợi ý](../../frontend/src/components/RecommendationSection.tsx).
- [Hook lấy gợi ý](../../frontend/src/hooks/useRecommendations.ts).
- [Event client](../../frontend/src/api/events.ts) và [session ID](../../frontend/src/api/session.ts).

### 19.3. Phạm vi kiểm chứng của chính báo cáo này

Báo cáo được tổng hợp bằng đọc code, schema, routes, cấu hình và các tài liệu tiến độ hiện có. Không sửa thuật toán, không ghi DB, không tạo dữ liệu persona, không chạy giao dịch thanh toán, không chạy lại toàn bộ test suite và không commit/push trong nhiệm vụ viết báo cáo. Các thay đổi sẵn có trong working tree được giữ nguyên; không mặc định mọi sửa đổi local đã được triển khai lên app đang chạy.

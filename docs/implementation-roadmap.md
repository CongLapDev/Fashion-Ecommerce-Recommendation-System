# Implementation Roadmap

## Mục đích và nguyên tắc

Roadmap này chuyển thiết kế đã chốt trong `docs/` thành thứ tự triển khai cho **một người phát triển có AI hỗ trợ**. Thứ tự Phase bám theo [Module Dependency Graph](architecture/03-modular-monolith.md): module lá và hạ tầng dùng chung được hoàn thành trước, còn Order và Admin được tích hợp sau khi các dependency đã sẵn sàng.

- Kế hoạch ở cấp Phase/module, không chia thành task Controller/Service/Repository.
- Các Phase được thực hiện tuần tự; mốc tuần lẻ thể hiện phần tuần, không phải làm song song.
- Tổng thời gian cơ sở là **15 tuần**, chưa gồm thời gian chờ duyệt tài khoản dịch vụ bên ngoài.
- Trong mỗi Phase, Must Have được hoàn thành trước Should Have. Chất lượng, bảo mật, migration và kiểm thử luồng chính là một phần của Definition of Done, không tách thành Phase riêng.
- Nguồn tham chiếu chính: [Project Overview](requirements/01-project-overview.md), [Modular Monolith](architecture/03-modular-monolith.md), [Detailed Design](detailed_design.md), [Implementation Plan](implementation_plan.md) và các [sequence diagram](diagrams/sequence/README.md).

## Phase 0 — Hạ tầng

### Mục tiêu

Tạo nền chạy thống nhất cho toàn bộ hệ thống và cố định schema từ đầu. Một máy mới phải có thể khởi động các dependency, chạy migration và mở được ứng dụng Spring Boot cơ bản.

### Phạm vi chính

- Docker Compose: PostgreSQL, Redis, RabbitMQ
- Flyway migrations theo ERD 29 bảng
- Spring Boot skeleton
- Shared module
- Security configuration cơ bản
- Cấu hình environment và health check

### Definition of Done

Docker Compose khởi động ổn định; Flyway tạo đúng toàn bộ schema trên database rỗng; backend kết nối được PostgreSQL, Redis và RabbitMQ; health check và security baseline hoạt động; không có secret thật trong source control.

### Thời lượng

**1,25 tuần — Tuần 1 đến đầu Tuần 2.**

### Rủi ro và lưu ý

Migration sai thứ tự hoặc lệch ERD sẽ gây chi phí sửa lớn ở các Phase sau. Cần khóa phiên bản Java, Spring Boot, PostgreSQL, Redis và RabbitMQ ngay trong Phase này; không đưa Brevo, Cloudinary, Google Identity hoặc ZaloPay vào container vì đó là dịch vụ ngoài.

### Bạn cần chuẩn bị

- Cài và xác nhận Docker Desktop chạy được trên máy demo.
- Kiểm tra các cổng local không bị ứng dụng khác chiếm dụng.
- Tạo file environment local từ danh sách biến trong Project Overview; chỉ điền secret thật khi có tài khoản tương ứng.

## Phase 1 — Notification

### Mục tiêu

Xây nền gửi email bất đồng bộ trước Auth để Phase 2 có thể gửi link xác minh thật. Notification không được làm chậm hoặc đảo ngược transaction nghiệp vụ của module phát event.

### Phạm vi chính

- RabbitMQ topology và event contracts
- RabbitMQ consumer
- Brevo SMTP integration
- Email verification notification
- Transactional email notification
- In-app Notification

### Definition of Done

Một event kiểm thử đi qua RabbitMQ, được consumer xử lý và email đến hộp thư thật qua Brevo; lỗi gửi có trạng thái quan sát được và có retry cơ bản; producer không bị block bởi thời gian gửi SMTP. Email nghiệp vụ có cơ chế chỉ gửi tới địa chỉ đã xác minh, ngoại trừ chính email verification.

### Thời lượng

**0,75 tuần — phần còn lại của Tuần 2.**

### Rủi ro và lưu ý

Brevo có thể giới hạn quota, chậm duyệt sender hoặc đưa mail vào spam. Retry/DLQ nâng cao là Should Have; không để phần nâng cao trì hoãn đường gửi email verification tối thiểu nhưng bền vững.

### Bạn cần chuẩn bị

- Tạo tài khoản Brevo và xác minh sender hoặc domain gửi.
- Tạo SMTP key, cung cấp `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM` qua secret local.
- Cấu hình SPF/DKIM nếu dùng domain riêng và chuẩn bị ít nhất một hộp thư thật để kiểm tra nhận mail.

## Phase 2 — User & Auth

### Mục tiêu

Hoàn thiện định danh, tài khoản và vòng đời phiên đăng nhập. Password login chỉ thành công sau khi user chủ động xác minh email; Google Login dùng email đã được Google xác minh.

### Phạm vi chính

- User, Role, Profile, Address
- Register và Login
- Email Verification và Resend Verification
- Google Login
- JWT Access Token và Refresh Token
- Logout, Forgot/Reset Password, Change Password
- Cleanup account chưa verify sau 7 ngày
- Security audit

### Definition of Done

Luồng register → nhận link Brevo → bấm xác nhận trên frontend → verify → login chạy end-to-end; login trước verify bị từ chối; resend vô hiệu token cũ; token verification dùng một lần và hết hạn sau 24 giờ. Google Login, refresh, logout, phục hồi mật khẩu và cleanup account chưa verify quá 7 ngày đều có kiểm thử luồng thành công và lỗi chính.

### Thời lượng

**1,5 tuần — Tuần 3 đến giữa Tuần 4.**

### Rủi ro và lưu ý

Link email phải mở trang xác nhận và chờ user bấm trước khi frontend POST token để tránh mail scanner kích hoạt nhầm. Rate limit, response chống account enumeration và quản lý refresh token phải được giữ nhất quán giữa password login và Google Login.

### Bạn cần chuẩn bị

- Tạo Google Cloud project và OAuth Web Client.
- Khai báo authorized origin/redirect URI cho môi trường local và demo.
- Cung cấp Google client ID/secret bằng environment và chuẩn bị một tài khoản Google thật để thử.

## Phase 3 — Catalog

### Mục tiêu

Tạo nguồn dữ liệu sản phẩm hoàn chỉnh để các module Inventory, Cart, Promotion, Review và Recommendation có thể sử dụng. Catalog phải hỗ trợ cả quản trị nội dung và trải nghiệm duyệt sản phẩm công khai.

### Phạm vi chính

- Category
- Brand
- Product
- Product Variant
- Product Image
- Tag
- Browse, Search, Filter, Sort và Product Detail
- Cloudinary integration

### Definition of Done

Admin quản lý được catalog bán hàng đầy đủ, gồm variant và ảnh Cloudinary; Guest/Customer duyệt, tìm kiếm, lọc, sắp xếp và xem chi tiết sản phẩm được; soft delete/status không làm lộ sản phẩm không còn bán trên API công khai.

### Thời lượng

**1,5 tuần — giữa Tuần 4 đến hết Tuần 5.**

### Rủi ro và lưu ý

Upload thất bại giữa Cloudinary và database có thể để lại asset mồ côi. Cần giữ định dạng variant/SKU và dữ liệu category/brand ổn định vì chúng được dùng lại trong coupon, order snapshot và recommendation scoring.

### Bạn cần chuẩn bị

- Tạo tài khoản Cloudinary, lấy cloud name, API key và API secret.
- Chọn folder/preset dùng cho môi trường demo.
- Chuẩn bị ảnh sản phẩm có quyền sử dụng và bộ dữ liệu catalog đủ đa dạng để demo tìm kiếm và recommendation.

## Phase 4 — Inventory

### Mục tiêu

Thiết lập tồn kho làm nguồn quyết định duy nhất về khả năng bán. Kiểm tra lạc quan phục vụ thao tác sớm; pessimistic lock bảo vệ transaction giữ hàng và ngăn overselling.

### Phạm vi chính

- Inventory management
- Available stock
- Optimistic stock check
- Pessimistic lock
- Reserve và release stock
- Low-stock administration

### Definition of Done

- [x] Backend Inventory quản lý tồn, optimistic check, pessimistic lock, reserve/release và kiểm thử đồng thời không bán vượt tồn.
- [x] Phase 4.1 cung cấp giao diện Admin xem, tìm kiếm, lọc, phân trang và cập nhật tồn kho; xử lý optimistic version conflict bằng cách tải lại dữ liệu mới nhất.

### Thời lượng

**0,75 tuần — đầu Tuần 6.**

### Rủi ro và lưu ý

Deadlock, lock quá lâu và sai công thức `quantity - reserved_quantity` là rủi ro chính. Pessimistic lock được hoàn thiện ở Inventory trong Phase này nhưng chỉ được chứng minh end-to-end trong checkout ở Phase 8.

### Bạn cần chuẩn bị

Không cần tài khoản dịch vụ mới; cần thống nhất dữ liệu stock ban đầu và các kịch bản cạnh tranh sẽ dùng khi demo/test.

### Phase 4.1 — Admin Inventory UI

Giao diện `/admin/inventory` là deliverable của Phase 4, không phải Phase 11. Trang dùng AdminRoute/AdminLayout hiện có, gọi các endpoint Admin Inventory hiện có để tìm theo SKU/tên sản phẩm, lọc sắp hết hàng, phân trang và cập nhật `quantity`/`reorderThreshold` kèm version. Contract response Admin Inventory bổ sung `size` và `color` nullable để hiển thị biến thể; `availableQuantity` và `lowStock` luôn lấy từ backend.

## Phase 5 — Cart & Wishlist

### Mục tiêu

Hoàn thiện lưu trữ lựa chọn mua hàng cho Customer và trải nghiệm Guest Cart phía trình duyệt. Khi login thành công, Guest Cart phải được merge an toàn vào cart của Customer.

### Phạm vi chính

- Customer Cart
- Guest Cart trong `localStorage` theo schema versioned `{version: 2, items: [{variantId, quantity, addedAt, productName, thumbnailUrl, price}]}`; metadata chỉ để hiển thị, merge vẫn gửi contract version 1 không kèm metadata
- Tự động merge Guest Cart sau password/Google login thành công và trước điều hướng
- Wishlist chỉ dành cho Customer đã đăng nhập
- Cart price và stock revalidation
- Cart chỉ đọc `availableQuantity` qua `InventoryFacade.getAvailability()`, không reserve

### Definition of Done

Customer thêm, sửa, xóa và xem cart/wishlist được; Guest Cart tồn tại qua refresh. Sau password login của email đã verify hoặc Google Login thành công, frontend tự động gọi `POST /v1/cart/merge` trước khi điều hướng, không có màn hình xác nhận. Variant trùng lấy `max(serverQuantity, guestQuantity)` rồi áp dụng `min(MAX_QUANTITY_PER_VARIANT = 10, availableQuantity, requestedQuantity)`; variant đã xóa, ngừng bán hoặc hết hàng được bỏ qua và trả trong `skippedItems`. Frontend chỉ xóa local Guest Cart sau response `2xx`, lỗi thì giữ lại để thử lại. Merge có known limitation: không đảm bảo idempotent tuyệt đối nếu server cart bị sửa đồng thời ở nơi khác trong lúc merge.

Wishlist không hỗ trợ Guest, xác nhận đúng ràng buộc `wishlist_items.user_id NOT NULL` hiện có. Phase 5 không ghi `user_events`; `VIEW_PRODUCT`, `ADD_TO_CART`, `ADD_TO_WISHLIST` và merge `session_id → user_id` được thực hiện thống nhất ở Phase 10.

### Thời lượng

**1 tuần — cuối Tuần 6 đến giữa Tuần 7.**

### Rủi ro và lưu ý

Contract Guest Cart đã được chốt: dữ liệu Guest chỉ nằm trong `localStorage`, server cart vẫn giữ `carts.user_id NOT NULL`. Merge bỏ qua item không hợp lệ thay vì rollback toàn request; việc kiểm tra tồn kho chỉ là read qua Inventory facade và chưa reserve cho tới checkout.

### Bạn cần chuẩn bị

Chuẩn bị kịch bản demo có cart server sẵn và Guest Cart chứa variant trùng/khác, variant hết hàng/ngừng bán, quantity vượt cap và lỗi mạng để kiểm chứng merge/cleanup.

## Phase 6 — Promotion (Coupon)

### Mục tiêu

Hoàn thiện coupon như một dependency độc lập trước Order. Kết quả validate và discount phải xác định được, không phụ thuộc dữ liệu tạm trên frontend.

### Phạm vi chính

- Coupon administration
- Percentage coupon
- Fixed-amount coupon
- Coupon validation
- Usage limits và validity period
- Category applicability

### Definition of Done

Admin quản lý coupon được; coupon hợp lệ tính đúng discount; coupon sai mã, hết hạn, chưa đến hạn, vượt giới hạn hoặc không áp dụng cho catalog bị từ chối nhất quán; tổng tiền không thể âm.

### Thời lượng

**0,5 tuần — cuối Tuần 7 đến đầu Tuần 8.**

### Rủi ro và lưu ý

Ranh giới thời gian, làm tròn tiền và cạnh tranh ở usage limit dễ tạo sai lệch giữa validate và checkout. Phase 8 phải revalidate coupon trong transaction, không tin kết quả đã hiển thị ở cart.

### Bạn cần chuẩn bị

Chốt bộ coupon demo gồm ít nhất trường hợp hợp lệ, hết hạn, sai category và chạm usage limit; không cần tài khoản dịch vụ ngoài.

## Phase 7 — Payment

### Mục tiêu

Tích hợp ZaloPay sandbox trước khi Order phụ thuộc vào Payment. Signed webhook là kênh kết quả chính; polling/query chỉ làm fallback đối soát và phải đi qua cùng cơ chế xử lý idempotent.

### Phạm vi chính

- ZaloPay create payment
- Signed webhook và MAC verification
- Payment transaction
- Payment status query
- Polling reconciliation fallback
- `PaymentCallbackHandler` contract

### Definition of Done

Luồng sandbox tạo được payment URL; webhook hợp lệ được xác minh, webhook sai chữ ký bị từ chối; callback trùng là idempotent; reconciliation cho transaction `PENDING` dùng cùng result handler. Contract `PaymentCallbackHandler` được chứng minh độc lập, còn implementation cập nhật Order thật và checkout hoàn chỉnh thuộc Phase 8.

### Thời lượng

**1,25 tuần — Tuần 8 đến đầu Tuần 9.**

### Rủi ro và lưu ý

ZaloPay cần gọi được webhook qua public HTTPS; đây thường là điểm chặn tích hợp lớn nhất. Theo scope gốc, signed webhook là Must Have còn scheduled reconciliation là Should Have; do roadmap yêu cầu cả hai, vẫn ưu tiên hoàn tất webhook trước nếu thời gian bị ép.

### Bạn cần chuẩn bị

- Đăng ký hoặc xin bộ credential ZaloPay sandbox: App ID, Key1, Key2 và endpoint tương ứng.
- Chuẩn bị public HTTPS URL bằng tunnel hoặc domain để ZaloPay gọi webhook.
- Tự thực hiện thao tác thanh toán trên trang sandbox và xác nhận callback thực sự tới máy demo.

## Phase 8 — Order

### Mục tiêu

Tích hợp các module commerce thành checkout transaction hoàn chỉnh. Order là module có nhiều dependency nhất nên chỉ được xây sau User, Catalog, Inventory, Cart, Promotion, Payment và Notification.

### Phạm vi chính

- Checkout flow: validate → lock → payment → create order → event
- Inventory reservation và release
- COD và ZaloPay checkout
- Order và Order Item snapshots
- Order state machine và status history
- `PaymentCallbackHandler` implementation
- Cancel order, release stock và refund status record
- Order events và notifications

### Definition of Done

Checkout thành công end-to-end với cả COD và ZaloPay; giá, địa chỉ, coupon và stock được revalidate; order snapshot bất biến được tạo đúng; cart được xử lý đúng sau commit; webhook cập nhật payment/order qua callback. State machine chặn transition sai; cancel ở trạng thái cho phép trả stock và, với đơn đã thanh toán, ghi `REFUNDED` theo thiết kế.

### Thời lượng

**2 tuần — đầu Tuần 9 đến đầu Tuần 11.**

### Rủi ro và lưu ý

Đây là Phase có transaction và blast radius lớn nhất. `REFUNDED` chỉ là **ghi nhận hoàn tiền thủ công**; tự động gọi Refund API của ZaloPay vẫn ngoài phạm vi, không được diễn giải DoD thành hoàn tiền tiền thật.

### Bạn cần chuẩn bị

Chuẩn bị địa chỉ, coupon, tồn kho và hai tài khoản demo cho các kịch bản COD, ZaloPay thành công/thất bại, callback lặp và cancel sau thanh toán. Việc xác nhận tiền sandbox trên giao diện ZaloPay cần bạn thao tác trực tiếp.

#### Giới hạn đã biết — ZaloPay refund

`orders.payment_status = REFUNDED` chỉ là cờ đánh dấu nội bộ rằng một khoản tiền đã thu cần được
hoàn thủ công. Hệ thống chưa gọi ZaloPay Refund API, do đó trạng thái này không chứng minh tiền đã
được chuyển trả cho khách. Khi hủy đơn ZaloPay đã `PAID`, hoặc khi callback thành công đến sau lúc
đơn đã `CANCELLED`, backend ghi WARN kèm `app_trans_id`, `order_number` và số tiền để vận hành xử lý
hoàn thủ công. Refund API và quy trình đối soát refund tự động được để lại cho phase sau.

## Phase 9 — Review

### Mục tiêu

Cho Customer gửi đánh giá và buộc nội dung đi qua moderation trước khi công khai. Rating aggregate chỉ thay đổi theo review đã được duyệt.

### Phạm vi chính

- Create Review
- Purchase eligibility
- Review moderation
- `PENDING → APPROVED/REJECTED`
- Rating aggregation
- Review notification

### Definition of Done

Customer đủ điều kiện tạo review ở trạng thái `PENDING`; Admin approve/reject được; chỉ review `APPROVED` xuất hiện công khai và tác động `avg_rating`/`review_count`; thao tác lặp hoặc transition sai không làm lệch aggregate.

### Thời lượng

**0,75 tuần — phần còn lại của Tuần 11 đến đầu Tuần 12.**

### Rủi ro và lưu ý

Đặc tả hiện kiểm tra `order_items` để xác nhận đã mua nhưng Module Dependency Graph chưa khai báo boundary Review → Order. Trước Phase 9 cần chốt read contract do Order cung cấp để Review không query trực tiếp dữ liệu thuộc module khác; đây là hoàn thiện ranh giới hiện có, không tạo module mới.

### Bạn cần chuẩn bị

Chuẩn bị order đã mua hàng và bộ nội dung review hợp lệ/không hợp lệ để demo moderation; không cần tài khoản dịch vụ mới.

## Phase 10 — Recommendation & Behavior

### Mục tiêu

Hoàn thiện behavior tracking và pipeline recommendation có thể giải thích, cache được và chạy nhất quán giữa scheduler với Admin recompute. Demo phải cập nhật snapshot theo yêu cầu mà không chờ lịch 6 giờ.

### Phạm vi chính

- Guest/Customer behavior events và session merge
- Event logging nhất quán cho Catalog/Cart/Wishlist (`VIEW_PRODUCT`, `ADD_TO_CART`, `ADD_TO_WISHLIST`) — không triển khai rải rác ở Phase 5
- `UserBehaviorReader`
- Preference snapshot computation
- Candidate generation
- Inventory hard filter
- Weighted Scoring và diversity reranking
- Personalized cache và trending fallback cache
- Scheduler 6 giờ
- Admin recompute endpoint và nút “Chạy job ngay lập tức”

### Definition of Done

User mẫu nhận kết quả đúng theo pipeline Candidate → Hard Filter → Score → Cache; mọi input scoring được chuẩn hóa `0..1`; công thức duy nhất là:

```text
score = 0.30 × categoryMatch
      + 0.20 × brandMatch
      + 0.20 × interaction
      + 0.15 × popularity
      + 0.15 × rating

final_score = score × priceMatchMultiplier × recentContextBoost
```

Inventory chỉ là hard filter trước scoring; `recentContextBoost` là multiplier. Guest và Customer cold-start chỉ nhận `rec:trending` TTL 15 phút; personalized dùng `rec:{userId}` TTL 30 phút. Scheduler 6 giờ và endpoint `POST /api/v1/admin/recommendations/users/{userId}/recompute` dùng chung `PreferenceComputationService`; recompute xóa cache sau commit và kết quả mới xuất hiện ngay. Phase 10 phải hoàn thiện cả ghi event cho mọi module liên quan, merge `session_id → user_id`, và sinh dữ liệu tương tác giả lập (synthetic interaction seed) để recommendation có dữ liệu tính toán trong demo/báo cáo khi môi trường dev chưa có lịch sử hành vi thật.

### Thời lượng

**2,25 tuần — Tuần 12 đến giữa Tuần 14.**

### Rủi ro và lưu ý

Dữ liệu demo quá ít sẽ làm kết quả khó thuyết phục dù thuật toán đúng. Dependency graph chỉ ghi Recommendation → Catalog/User trong khi hard filter cần available stock thuộc Inventory; trước Phase 10 phải chốt read contract hoặc facade hợp lệ để không cho Recommendation/Catalog query xuyên ownership bảng inventory.

### Bạn cần chuẩn bị

- Phê duyệt bộ seed cố định gồm user, catalog, stock và các chuỗi `view/cart/purchase` có kết quả mong đợi.
- Đảm bảo catalog có đủ sản phẩm còn hàng ở nhiều category/brand/rating/price range.
- Chuẩn bị một User có behavior rõ và một User cold-start để demo nút recompute và fallback.

## Phase 11 — Admin Dashboard & CTR

### Mục tiêu

Hoàn thiện góc nhìn vận hành cho Admin sau khi toàn bộ nguồn dữ liệu đã tồn tại. CTR là nhánh đo lường độc lập, không được làm thay đổi snapshot, candidate hoặc scoring của core recommendation.

### Phạm vi chính

- Admin Dashboard
- Order, revenue, user và product statistics
- Top products
- Recommendation impression logging
- Recommendation click logging
- Customer CTR dashboard

Phase 11 chỉ gồm Dashboard, thống kê vận hành và đo lường CTR; các màn hình quản trị nghiệp vụ như Inventory thuộc Phase sở hữu tương ứng và không được dời sang Phase 11.

### Definition of Done

Admin xem được các KPI đã thiết kế theo khoảng thời gian; impression/click chỉ được ghi cho Customer có `user_id`; Guest không tạo `recommendation_logs`. Dashboard tính được CTR từ log đo lường và kiểm thử chứng minh việc ghi hoặc lỗi ghi log không block response recommendation, không làm input cho `user_preference_snapshots` và không đổi kết quả scoring.

### Thời lượng

**1,5 tuần — giữa Tuần 14 đến hết Tuần 15.**

### Rủi ro và lưu ý

CTR là Should Have trong scope gốc, nhưng được giữ trong Phase 11 theo roadmap này. Cần định nghĩa nhất quán impression được tính ở thời điểm danh sách thực sự hiển thị và chống việc frontend gửi lặp ngoài ý muốn; không mở rộng schema cho Guest CTR.

### Bạn cần chuẩn bị

Chọn KPI và khoảng ngày sẽ trình bày trước hội đồng; chuẩn bị Customer demo có impression/click biết trước để số liệu không rỗng. Kiểm tra quota Brevo, Cloudinary và ZaloPay sandbox trước buổi demo, đồng thời có video hoặc ảnh chụp dự phòng cho các dịch vụ ngoài.

## Đánh giá mức sẵn sàng triển khai

### Kết luận

**Có thể bắt đầu Phase 0 ngay.** Thiết kế hiện đã đủ nền cho việc triển khai: phạm vi Must/Should Have rõ, dependency graph đã chốt, ERD/Flyway blueprint có 29 bảng, danh mục API có khoảng 80 dòng endpoint, các state machine và critical sequence đã được mô tả. Email verification, Brevo + RabbitMQ, payment callback, recommendation scoring, cache TTL, scheduler 6 giờ và Admin recompute đều có contract tương đối cụ thể.

Tuy nhiên, chưa nên coi toàn bộ đặc tả là “đóng 100%” cho đến Phase 11. Ba ranh giới dưới đây cần được quyết định trước Phase tương ứng:

| Mức độ | Khoảng trống | Cần chốt trước |
|---|---|---|
| **Đã đóng cho Phase 5** | Guest Cart không lưu DB khi chưa đăng nhập | Contract `localStorage` version 2 (metadata chỉ để hiển thị), merge request version 1, auto merge sau login, max rule, cap 10, skip invalid và cleanup sau `2xx` đã chốt tại Phase 5 |
| **Đã giải quyết Phase 9** | Purchase eligibility & boundary Review → Order & Catalog | Đã triển khai contract `PurchaseEligibilityReader` (Order module) và `CatalogRatingUpdater` (Catalog module), migration V15 backfill `product_id` vào `order_items` |
| **Blocker Phase 10** | Recommendation hard-filter theo stock nhưng dependency graph chỉ khai báo Recommendation → Catalog/User | Read contract lấy available stock mà không query xuyên ownership Inventory |

Các điểm sau không chặn Phase 0 nhưng phải được hoàn thiện dần trong Phase sở hữu:

- Endpoint inventory đã có, nhưng request/response/error schema chưa đầy đủ như một OpenAPI contract. Cần khóa contract trước khi nối frontend với backend của từng Phase.
- Email template/copy, dữ liệu seed và acceptance fixture chưa chi tiết; đây là đầu vào triển khai và demo, không phải thay đổi kiến trúc.
- Signed webhook ZaloPay là Must Have; polling reconciliation, advanced RabbitMQ retry/DLQ và CTR là Should Have. Roadmap vẫn đặt chúng đúng Phase, nhưng phải hoàn thành core Must Have trước.
- `REFUNDED` chỉ ghi nhận hoàn tiền thủ công. Refund API tự động và quy trình return chi tiết vẫn ngoài phạm vi.
- Credential, sender/domain verification, OAuth consent, Cloudinary assets, ZaloPay sandbox và public HTTPS callback phụ thuộc thao tác/tài khoản của bạn; AI không thể tự đăng ký, duyệt điều khoản hoặc hoàn tất xác minh danh tính thay bạn.

Vì vậy, trạng thái thực tế là: **đủ để triển khai Phase 5 với contract Guest Cart đã chốt; còn cần đóng hai read contract trước Phase 9/10 để không phát sinh dependency sai kiến trúc.**

## Bảng tổng hợp

| Phase | Module chính | Phụ thuộc vào Phase nào trước đó | Thời gian ước lượng |
|---|---|---|---:|
| Phase 0 | Hạ tầng | Không | 1,25 tuần |
| Phase 1 | Notification | Phase 0 | 0,75 tuần |
| Phase 2 | User & Auth | Phase 0, 1 | 1,5 tuần |
| Phase 3 | Catalog | Phase 0 | 1,5 tuần |
| Phase 4 | Inventory | Phase 0, 3 | 0,75 tuần |
| Phase 5 | Cart & Wishlist | Phase 0, 2, 3, 4 | 1 tuần |
| Phase 6 | Promotion | Phase 0, 3 | 0,5 tuần |
| Phase 7 | Payment | Phase 0; Shared contract từ Phase 0 | 1,25 tuần |
| Phase 8 | Order | Phase 1, 2, 3, 4, 5, 6, 7 | 2 tuần |
| Phase 9 | Review | Phase 1, 2, 3, 8 | 0,75 tuần |
| Phase 10 | Recommendation & Behavior | Phase 2, 3, 4, 8 | 2,25 tuần |
| Phase 11 | Admin Dashboard & CTR | Phase 2, 3, 8, 9, 10 | 1,5 tuần |
| **Tổng** | **12 Phase** | **Triển khai tuần tự** | **15 tuần** |

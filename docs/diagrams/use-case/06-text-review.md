# Rà soát use case diagram bằng văn bản

> Review without rendering PlantUML.
> Sơ đồ nguồn: các file `*.puml` trong cùng thư mục.

---

## 1. Actors

| Actor | Loại | Mô tả |
|-------|------|-------|
| **Guest** | Primary | Chưa đăng nhập — xem sản phẩm, nhận fallback, đăng ký/xác minh/đăng nhập |
| **Customer** | Primary | Đã đăng nhập — mua hàng, quản lý đơn, đánh giá, nhận gợi ý cá nhân hóa |
| **Admin** | Primary | Quản trị viên — quản lý toàn bộ hệ thống |
| **ZaloPay** | External System | Cổng thanh toán sandbox — tạo thanh toán, gửi webhook kết quả; query chỉ dùng đối soát dự phòng |
| **Cloudinary** | External System | Lưu trữ hình ảnh sản phẩm/avatar |
| **Google Identity** | External System | OAuth 2.0; backend bắt buộc claim `email_verified=true` |
| **Brevo SMTP** | External System | Gửi verification link và email nghiệp vụ bất đồng bộ qua STARTTLS :587 |

> **Không** đưa PostgreSQL, Redis, RabbitMQ vào danh sách actor — đây là infrastructure.

---

## 2. Use case theo actor

### Guest (13 use cases)

| # | Use Case | Ghi chú |
|---|----------|---------|
| G1 | Browse Products | — |
| G2 | Filter / Sort Products | `<<extend>>` G1 khi Guest chọn điều kiện lọc/sắp xếp |
| G3 | Search Products | — |
| G4 | View Product Detail | — |
| G5 | View Similar Products | `<<include>>` trong G4 |
| G6 | View Fallback Recommendations | `<<extend>>` homepage + PDP; chỉ trả `rec:trending` với TTL 15 phút |
| G7 | Register Account | Tạo user chưa verify, phát verification event; không auto-login và chưa merge session |
| G8 | Verify Email | User mở link rồi bấm xác nhận; token hash one-time, TTL 24 giờ |
| G9 | Resend Verification | Rate limit; vô hiệu token cũ và gửi link mới |
| G10 | Login (email/password) | Chỉ thành công khi `email_verified_at` có giá trị; có `sessionId` thì merge |
| G11 | Login with Google | Backend verify token + `email_verified=true`; có `sessionId` thì merge |
| G12 | Track Page View Event | Guest gửi `sessionId`; lưu vào `user_events` |
| G13 | Generate Guest Session ID | `<<extend>>` trong G12 khi lần đầu visit (chưa có `sessionId` trong `localStorage`) |

#### Diễn giải các use case chính của Guest

**Browse và Filter/Sort Products.** Guest dùng luồng này để khám phá catalog mà không cần tài khoản. Browse luôn có thể hoạt động độc lập; Filter/Sort chỉ mở rộng khi người dùng chủ động chọn điều kiện, vì vậy mô hình `extend` phản ánh đúng tính tùy chọn. Thiết kế giữ search/filter ở PostgreSQL thay vì thêm search engine riêng để phù hợp quy mô đồ án.

**Search Products.** Guest nhập từ khóa để tìm nhanh sản phẩm phù hợp thay vì duyệt toàn bộ danh mục. Kết quả ưu tiên text relevance kết hợp các bộ lọc cơ bản và không cá nhân hóa theo hành vi, đúng ranh giới phạm vi đã chốt. Cách này giữ kết quả dễ giải thích và tránh ghép recommendation scoring vào search.

**View Product Detail và Similar Products.** Guest xem biến thể, hình ảnh, giá, tồn kho khả dụng và đánh giá của một sản phẩm. Similar Products được xem là phần bắt buộc của trang chi tiết nên dùng `include`, nhưng chỉ dựa trên metadata sản phẩm chứ không dựa trên hồ sơ người dùng. Thiết kế này vẫn tạo khả năng khám phá liên quan mà không giả định Guest đã có preference snapshot.

**View Fallback Recommendations.** Luồng này giải quyết cold start cho Guest bằng danh sách `rec:trending` dùng chung với TTL 15 phút. Nó mở rộng homepage hoặc trang chi tiết, không chạy weighted scoring, không tạo hồ sơ sở thích riêng và không ghi impression/click vào `recommendation_logs`. Customer chưa có behavior data hoặc preference snapshot cũng dùng đúng fallback trending này.

**Register Account, Verify Email và Resend Verification.** Registration tạo user với `email_verified_at = NULL`, sinh token random 256-bit nhưng chỉ lưu SHA-256 hash, rồi publish `auth.email.verification.requested` để Brevo SMTP gửi link. Link TTL 24 giờ mở trang React; chỉ khi user bấm xác nhận frontend mới POST token, tránh mail scanner tự xác minh. Resend vô hiệu token cũ trước khi tạo token mới. Verify thành công không auto-login, còn account chưa verify quá 7 ngày bị scheduler xóa.

**Login bằng email/password.** Guest cung cấp thông tin xác thực để nhận access token và refresh token của hệ thống. Backend kiểm tra account status và `email_verified_at`; user chưa verify nhận `403 EMAIL_NOT_VERIFIED` và không được cấp token. Session events chỉ merge sau login đã xác minh thành công.

**Login with Google.** Guest dùng Google Sign-In nhưng backend vẫn verify ID token server-side, gồm signature, issuer, audience, expiry và `email_verified=true`. User local được đánh dấu `email_verified_at=NOW()` rồi mới phát hành JWT riêng. Session events chỉ merge sau bước này.

**Track Page View Event và Generate Guest Session ID.** Luồng này ghi nhận hành vi khám phá để phục vụ thống kê và merge về sau, với `sessionId` thay cho `userId`. Session ID chỉ được tạo khi browser chưa có nên Generate Session ID là extension của tracking. Event được ghi trực tiếp vào PostgreSQL; RabbitMQ không được dùng cho hot path này để tránh tăng độ phức tạp không cần thiết.

### Customer (33 use cases)

| # | Use Case | Ghi chú |
|---|----------|---------|
| C1 | Manage Profile | — |
| C2 | Manage Addresses | — |
| C3 | Change Password | — |
| C4 | Forgot Password | — |
| C5 | Browse Products | — |
| C6 | Filter / Sort Products | `<<extend>>` C5 khi Customer chọn điều kiện |
| C7 | Search Products | — |
| C8 | View Product Detail | — |
| C9 | View Similar Products | `<<include>>` trong C8 |
| C10 | View Personalized Recommendations | `<<extend>>` trên C8 khi hiển thị recommendation section ở homepage/PDP |
| C11 | Track Impression / Click | Should Have; request độc lập chỉ cho Customer, không block core response và không làm input cho snapshot/scoring |
| C12 | Add to Cart | — |
| C13 | Update Cart Item | — |
| C14 | Remove from Cart | — |
| C15 | Add to Wishlist | — |
| C16 | Remove from Wishlist | — |
| C17 | Move Wishlist → Cart | Use case độc lập, yêu cầu chọn variant trước khi thêm cart |
| C18 | **Checkout** _(composite)_ | Gồm C19–C25 bên dưới |
| C19 | Validate Cart | `<<include>>` trong C18 |
| C20 | Validate Inventory | `<<include>>` trong C18 |
| C21 | Select Shipping Method | `<<include>>` trong C18 — STANDARD / EXPRESS |
| C22 | Apply Coupon | `<<extend>>` C18 khi Customer cung cấp coupon |
| C23 | Process Payment | `<<include>>` trong C18 — extends COD hoặc ZaloPay |
| C24 | Pay with COD | `<<extend>>` từ C23 khi `paymentMethod = COD` |
| C25 | Pay with ZaloPay | `<<extend>>` từ C23 khi `paymentMethod = ZALOPAY` — tương tác ZaloPay API |
| C26 | Create Order | `<<include>>` trong C18 — Atomic transaction + Pessimistic Locking |
| C27 | View Order History | — |
| C28 | View Order Detail | `<<extend>>` trong C27 |
| C29 | Cancel Order | `<<extend>>` trong C28 — chỉ khi `status ∈ {PENDING, CONFIRMED}` |
| C30 | Write Review | — |
| C31 | View Notifications | — |
| C32 | Handle ZaloPay Webhook | `<<include>>` trong vòng đời C25; cơ chế kết quả chính (Must Have) |
| C33 | Reconcile Payment Status | `<<extend>>` C25 khi webhook trễ/không tới; polling Should Have |

> Customer kế thừa khả năng truy cập công khai của Guest như Browse, Search và xem chi tiết sản phẩm.
> Session events chỉ được merge khi password login đã verify hoặc Google login thành công và request có `sessionId`; registration chưa merge.

#### Diễn giải các use case chính của Customer

**Manage Profile và Manage Addresses.** Customer quản lý thông tin nhận diện và các địa chỉ giao hàng dùng khi checkout. Order không giữ FK đến Address đã chọn mà tạo address snapshot để lịch sử đơn không đổi khi Customer sửa địa chỉ về sau. Việc tách profile và address giúp mỗi phần có vòng đời, validation và quyền sở hữu rõ ràng.

**Change Password và Forgot Password.** Thao tác thay đổi state xác thực diễn ra đồng bộ, còn email thông báo/reset được đẩy qua RabbitMQ tới Brevo. Forgot Password chỉ phát event cho account đã verify nhưng luôn trả response chung để tránh lộ email tồn tại. Token reset là one-time, có thời hạn và chỉ lưu dạng hash.

**Browse, Filter/Sort và Search Products.** Customer dùng cùng catalog công khai như Guest, với filter/sort là hành vi tùy chọn và search không bị recommendation can thiệp. Giữ discovery cơ bản ổn định giúp người dùng kiểm soát kết quả thay vì mọi danh sách đều bị cá nhân hóa. Recommendation được đặt ở các vùng riêng trên homepage/PDP để ranh giới này dễ giải thích trong báo cáo.

**View Product Detail và Similar Products.** Customer xem dữ liệu sản phẩm, biến thể và trạng thái có thể mua trước khi thêm vào cart. Similar Products luôn đi kèm PDP như một nhánh content-based, nên không phụ thuộc preference snapshot. Giá và tồn kho vẫn được kiểm tra lại ở checkout vì dữ liệu trên PDP chỉ phản ánh thời điểm đọc.

**View Personalized Recommendations và Track Impression/Click.** Core use case tạo danh sách từ preference snapshot và hành vi gần đây, hard filter product không hợp lệ hoặc hết hàng trước khi scoring, sau đó weighted scoring và diversity re-ranking. Track Impression/Click là nhánh Should Have riêng sau response, chỉ dành cho Customer và chỉ phục vụ CTR; `recommendation_logs` không tham gia tính snapshot hoặc xếp hạng. Redis giảm chi phí tính lặp lại bằng TTL, còn khi cache lỗi hệ thống tính lại từ PostgreSQL với độ trễ cao hơn.

**Manage Cart.** Customer thêm, cập nhật hoặc xóa variant và số lượng dự định mua. Cart chỉ kiểm tra tồn kho theo kiểu optimistic để phản hồi nhanh, không giữ chỗ và không đảm bảo hàng còn đến thời điểm checkout. Pessimistic lock chỉ được dùng khi tạo Order, nơi tính đúng đắn quan trọng hơn độ trễ.

**Manage Wishlist và Move Wishlist to Cart.** Wishlist lưu ý định quan tâm ở cấp Product, trong khi Cart cần variant cụ thể. Vì vậy chuyển sang Cart là use case độc lập và phải chọn size/color trước khi thêm. Thiết kế tránh tạo một bảng Wishlist thừa nhưng vẫn giữ được quy tắc khác nhau giữa quan tâm sản phẩm và mua biến thể.

**Checkout.** Customer xác nhận địa chỉ, shipping method, coupon tùy chọn và payment method để tạo Order từ Cart. Luồng tách validation, transaction giữ chỗ tồn kho và post-commit side effects; transaction dùng `SELECT FOR UPDATE` để ngăn overselling. Email/notification chỉ phát sau commit, còn lỗi ở side effect không được làm đảo ngược Order đã tạo.

**Pay with COD.** COD cho phép tạo Order mà không cần xác nhận gateway ngay tại checkout. Payment status giữ `PENDING` cho đến khi nghiệp vụ giao hàng xác nhận đã thu tiền, trong khi order status vẫn tiến triển độc lập. Tách hai state machine tránh đồng nhất nhầm trạng thái vận chuyển với trạng thái thanh toán.

**Pay with ZaloPay, Handle Webhook và Reconcile Payment Status.** Hệ thống tạo payment và redirect Customer sang ZaloPay, sau đó signed webhook là cơ chế chính để nhận kết quả real-time. Payment verify kết quả rồi gọi `PaymentCallbackHandler` đồng bộ để Order cập nhật ngay; Order chỉ phát `payment.completed` sau update cho các side effect bất đồng bộ. Polling/query là reconciliation Should Have khi webhook trễ hoặc thất lạc, không phải một phương án thay thế webhook.

**View Order History và View Order Detail.** Customer xem danh sách đơn và chỉ tải chi tiết khi chọn một order cụ thể, nên View Detail mở rộng danh sách thay vì được include bắt buộc. Dữ liệu hiển thị dùng product/address/price snapshot để phản ánh đúng thời điểm đặt hàng. Quyền truy cập luôn giới hạn theo `user_id` sở hữu Order.

**Cancel Order.** Customer hủy đơn chỉ khi status là `PENDING` hoặc `CONFIRMED`, trước khi quy trình xử lý hàng thực sự bắt đầu. Hủy phải release reserved inventory và ghi status history trong cùng transaction; email/notification là side effect sau commit. Nếu payment đã `PAID`, hệ thống chỉ ghi `REFUNDED` cho quy trình hoàn tiền thủ công vì refund API nằm ngoài phạm vi.

**Write Review.** Customer đánh giá sản phẩm đã mua, review khởi tạo ở `PENDING` để Admin kiểm duyệt trước khi công khai. Liên kết order item hỗ trợ xác minh mua hàng, còn ràng buộc một review trên user/product giữ mô hình đơn giản. Rating aggregate chỉ cập nhật đồng bộ khi review được approve để số liệu sản phẩm luôn nhất quán.

**View Notifications.** Customer đọc thông báo in-app liên quan đến đơn hàng, thanh toán và hệ thống. RabbitMQ tách việc tạo thông báo và gửi email khỏi core transaction. Verification mail là email duy nhất được gửi tới địa chỉ chưa xác minh; mọi email nghiệp vụ khác phải kiểm tra `email_verified_at IS NOT NULL` trước khi gọi Brevo.

### Admin (23 use cases)

| # | Use Case | Ghi chú |
|---|----------|---------|
| A1 | CRUD Products | — |
| A2 | CRUD Variants | Use case quản trị độc lập trong Catalog |
| A3 | Upload Product Image | Use case quản trị độc lập — tương tác Cloudinary |
| A4 | Delete Product Image | Use case quản trị độc lập — xóa asset liên quan |
| A5 | CRUD Categories | — |
| A6 | CRUD Brands | — |
| A7 | View Inventory | — |
| A8 | Update Inventory | — |
| A9 | View Low Stock Alerts | `<<extend>>` trong A7 với filter `lowStock=true` |
| A10 | View All Orders | — |
| A11 | View Order Detail | `<<extend>>` A10 khi Admin chọn một đơn |
| A12 | Update Order Status | Core flow: `PENDING→CONFIRMED→PROCESSING→SHIPPED→DELIVERED`; `CANCELLED` theo điều kiện |
| A13 | Process Return | `<<extend>>` A12 — `DELIVERED→RETURNED`, Should Have |
| A14 | View User List | — |
| A15 | Ban / Activate User | — |
| A16 | CRUD Coupons | — |
| A17 | View Pending Reviews | — |
| A18 | Approve / Reject Review | — |
| A19 | View Dashboard | — |
| A20 | View Stats Overview | `<<include>>` trong A19 |
| A21 | View Revenue Report | `<<include>>` trong A19 |
| A22 | View Top Products | `<<include>>` trong A19 |
| A23 | Recompute User Preference | `<<extend>>` A14 khi Admin chọn User; chạy đồng bộ và xóa `rec:{userId}` sau commit |

#### Diễn giải các use case chính của Admin

**Manage Catalog.** Admin quản lý Product, Variant, Category, Brand và image asset để duy trì dữ liệu bán hàng. CRUD Variant và upload/delete image là các hành động độc lập vì không phải lần cập nhật Product nào cũng thay đổi biến thể hoặc ảnh. Cloudinary chỉ giữ asset, còn PostgreSQL giữ URL và metadata để Catalog vẫn là nguồn dữ liệu nghiệp vụ.

**Manage Inventory.** Admin xem và điều chỉnh số lượng tồn kho theo variant, đồng thời có thể lọc các mặt hàng dưới reorder threshold. Update inventory phải bảo toàn `0 <= reserved_quantity <= quantity`, vì reserved stock đang gắn với các Order chưa hoàn tất. Low-stock là một view có điều kiện trên danh sách tồn kho chứ không phải bước bắt buộc của mọi lần xem.

**Manage Orders và Update Order Status.** Admin theo dõi đơn, mở chi tiết khi cần và chuyển trạng thái theo state machine đã chốt. Core flow dừng ở `DELIVERED`; mọi transition không hợp lệ phải bị từ chối thay vì cho phép sửa status tùy ý. Mỗi thay đổi được ghi history đồng bộ, còn email/notification được phát bất đồng bộ sau commit.

**Process Return.** Admin xử lý `DELIVERED → RETURNED` như một extension Should Have của Update Order Status. Luồng phải hoàn kho và ghi nhận `REFUNDED`, nhưng không gọi refund API tự động vì phần đó ngoài phạm vi. Việc giữ enum trong mô hình cho phép trình bày state machine đầy đủ mà không biến return thành core delivery flow.

**Manage Users.** Admin xem danh sách tài khoản và khóa/kích hoạt khi có rủi ro hoặc vi phạm. Quyền này chỉ thay đổi account status, không xóa lịch sử Order, Review hay security audit. RBAC giới hạn use case cho `ROLE_ADMIN`, trong khi audit log giúp giải thích các thay đổi nhạy cảm.

**Recompute User Preference.** Từ danh sách User, Admin chọn một tài khoản và bấm **“Chạy job ngay lập tức”**. Endpoint `POST /api/v1/admin/recommendations/users/{userId}/recompute` chạy đồng bộ cùng `PreferenceComputationService` mà scheduler 6 giờ sử dụng, chỉ đọc `user_events`, rồi UPSERT snapshot và xóa `rec:{userId}` sau commit. Nếu không có event hợp lệ, hệ thống giữ đúng cold-start bằng cách không lưu snapshot rỗng và trả `COLD_START_NO_EVENTS`; thao tác là idempotent và được audit.

**Manage Coupons.** Admin tạo, cập nhật hoặc vô hiệu hóa coupon với thời hạn, giới hạn sử dụng và điều kiện giá trị đơn. Order chỉ lưu `coupon_code` snapshot để lịch sử không phụ thuộc coupon còn tồn tại hay active. Coupon validation vẫn chạy đồng bộ trong checkout vì discount ảnh hưởng trực tiếp tổng tiền phải trả.

**Moderate Reviews.** Admin xem các review `PENDING` và approve hoặc reject theo nội dung. Khi approve, Review cập nhật rating aggregate của Product đồng bộ trong cùng transaction để tránh hiển thị count/average lệch nhau. Notification về kết quả kiểm duyệt là side effect bất đồng bộ và không quyết định transaction chính.

**View Dashboard.** Dashboard tổng hợp số liệu đơn hàng, doanh thu, người dùng, top products và low stock để hỗ trợ vận hành demo. Các phần Stats, Revenue và Top Products được include vì chúng tạo thành nội dung chuẩn của dashboard. Đây là read-only reporting trên dữ liệu giao dịch hiện có, không mở thêm data warehouse hay analytics service.

---

## 3. Tương tác với hệ thống bên ngoài

| External Actor | Triggering UC | Direction | Mô tả |
|----------------|---------------|-----------|--------|
| **ZaloPay** | C25/C32/C33 | Hai chiều | System tạo payment; ZaloPay gửi signed webhook (primary); System query reconciliation khi webhook trễ (Should Have) |
| **Cloudinary** | A3 Upload Product Image | System → External | Upload/delete hình ảnh sản phẩm, avatar |
| **Google Identity** | G11 Login with Google | External → System | Verify Google ID token và claim `email_verified` → trả user info |
| **Brevo SMTP** | G7/G9 verification, C26 Create Order, A12 Update Order Status, C4 Forgot Password | System → External | Gửi mail thật qua RabbitMQ consumer và STARTTLS :587 |

---

## 4. Mối quan hệ <<include>> / <<extend>> tổng hợp

### Include (bắt buộc khi thực hiện UC cha)

| UC cha | Include | Ghi chú |
|--------|---------|---------|
| View Product Detail | View Similar Products | Luôn hiển thị section sản phẩm tương tự |
| Checkout | Validate Cart | Bắt buộc kiểm tra cart trước |
| Checkout | Validate Inventory | Kiểm tra tồn kho trước khi tạo đơn |
| Checkout | Select Shipping Method | Bắt buộc chọn STANDARD hoặc EXPRESS |
| Checkout | Process Payment | Bắt buộc qua 1 trong 2 nhánh |
| Checkout | Create Order | Atomic transaction cuối cùng |
| Pay with ZaloPay | Handle ZaloPay Webhook | Webhook là cơ chế kết quả chính |
| View Dashboard | Stats, Revenue, Top Products | Dashboard gồm 3 phần |
| Process Payment → ZaloPay | tương tác ZaloPay API | External |

### Extend (chỉ thực hiện khi điều kiện thỏa)

| UC cha | Extend | Điều kiện |
|--------|--------|-----------|
| Browse Products | Filter / Sort | User chọn filter/sort |
| View Product Detail | View Personalized Recommendations | User đã đăng nhập |
| View Product Detail | View Fallback Recommendations | User là Guest |
| Order Detail | Cancel Order | `status ∈ {PENDING, CONFIRMED}` |
| View Order History/List | View Order Detail | User chọn một đơn |
| View Inventory | View Low Stock Alerts | Query param `lowStock=true` |
| Checkout | Apply Coupon | Có coupon code |
| Process Payment | Pay with COD | `paymentMethod = COD` |
| Process Payment | Pay with ZaloPay | `paymentMethod = ZALOPAY` |
| Pay with ZaloPay | Reconcile Payment Status | Webhook trễ/không tới; Should Have |
| Login / Google Login | Merge Session Events | Login thành công và request có `sessionId`; registration không merge |
| Register / Resend Verification | Send Verification Link | User chưa verify; async qua RabbitMQ + Brevo |
| Update Order Status | Process Return | Đơn đang `DELIVERED`; Should Have |
| Create Order (async) | Send Email | Sau khi transaction thành công |
| Update Order Status (async) | Send Email | Khi trạng thái thay đổi |

---

## 5. Quyết định đã chốt

Dưới đây là các điểm đã được chốt và đã phản ánh trong diagram:

| # | Vấn đề | Chi tiết | Trạng thái |
|---|--------|----------|-------------|
| 1 | **Google Login — scope xác thực** | Backend verify Google ID token và bắt buộc `email_verified=true`, sau đó set local `email_verified_at` trước khi cấp JWT hệ thống. | ✅ Đã xác nhận — backend verify server-side. |
| 2 | **Forgot Password — async email** | UC `Forgot Password` gửi email reset password qua RabbitMQ async — cùng pattern với order confirmation và status update emails. | ✅ Đã xác nhận — async qua RabbitMQ. |
| 3 | **Merge Session Events — timing** | Chỉ merge đồng bộ sau password login đã verify hoặc Google login thành công; registration chưa merge. | ✅ Đã xác nhận. |
| 4 | **Cancel Order — ai gửi email?** | UC `Cancel Order` extend `Send Email` — nhưng `Cancel Order` do Customer thực hiện, còn email send async. Actor thực tế: ai trigger email? | Rõ ràng: System trigger email sau khi cancel transaction thành công (không phải Customer gửi email trực tiếp). |
| 5 | **Review Status mặc định** | DB schema default đã sửa thành `'PENDING'` (sửa bug từ `'APPROVED'`). Admin cần approve/reject trước khi review hiển thị công khai. | ✅ Đã fix — default `'PENDING'` trong V6 SQL. |
| 6 | **Search page personalization** | Không. Personalized rec chỉ ở PDP và Homepage. Search dùng relevance cơ bản (text match + filter), không personalized scoring. | ✅ Đã xác nhận — thêm vào Out of Scope. |
| 7 | **Kết quả ZaloPay** | Signed webhook là Must Have; query/polling chỉ reconciliation fallback khi webhook trễ/không tới. | ✅ Đã xác nhận. |
| 8 | **Email verification** | Link qua RabbitMQ + Brevo; token 256-bit lưu hash, TTL 24 giờ, resend invalidates old token, cleanup sau 7 ngày, không auto-login. | ✅ Đã chốt. |

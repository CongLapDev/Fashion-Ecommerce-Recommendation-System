# Danh mục và đặc tả use case hiện hành

Source `d123adf`,24/10/2026. Use case mô tả mục tiêu của actor; endpoint/helper/scheduler không mặc nhiên là một use case người dùng. UC35 ghi rõ automation. Notification UC34 là **API-only**, chưa có trung tâm thông báo tổng quát trên UI.

Đường dẫn API đầy đủ lấy từ [ma trận endpoint](../api/01-current-api.md), không nhân bản hợp đồng DTO ở đây. UI routes lấy từ [App.tsx](../../frontend/src/App.tsx). Các test được tra tại [báo cáo kiểm thử](../testing/01-comprehensive-testing-report.md).

**Bổ sung 05/11/2026, source5548359:** UC10/UC20/UC21/UC22 bao gồm [cart upgrade](10-cart-recommendation-upgrade.md): shared cart, variant/confirmation, guest fallback + context giỏ, sales và lịch sử local/JWT. Sơ đồ actor mở rộng mục tiêu có sẵn, không biến endpoint thành use case mới. Snapshot source24/10 bên trên và số test lịch sử không thay bằng chứng runtime mới.

## Actor và quy tắc chung

| Actor | Phạm vi |
|---|---|
| Guest | Catalog, auth, giỏ browser và gợi ý session |
| Customer | Account và các tài nguyên của principal; có thể mang nhiều role, tùy guard |
| Admin | Server ROLE_ADMIN; vẫn cần business guard/version cho mutation |
| Provider | Google/ZaloPay/mail/image storage theo từng luồng, không tin browser tự nhận thanh toán |
| System | Job/consumer chạy theo cấu hình, không phải màn hình quản trị tự có |

Tiền điều kiện chung cho protected API: credential hợp lệ, ACTIVE và securityVersion phù hợp. Quyền sở hữu kiểm server, không căn cứ chỉ nút UI. Server lỗi không được diễn giải thành danh sách rỗng hoặc thao tác thành công. Mỗi mutation xung đột cần đọc lại; không auto replay vô hạn.

## Danh mục

| UC | Mục tiêu | Actor |
|---|---|---|
| [UC01](#uc01) | Đăng ký tài khoản | Guest |
| [UC02](#uc02) | Xác minh và gửi lại email | Guest/Customer chưa xác minh |
| [UC03](#uc03) | Đăng nhập password hoặc Google | Guest |
| [UC04](#uc04) | Duy trì phiên và đăng xuất | Customer/Admin |
| [UC05](#uc05) | Quên và đặt lại mật khẩu | Guest/Customer |
| [UC06](#uc06) | Cập nhật hồ sơ và avatar | Customer/Admin trên hồ sơ mình |
| [UC07](#uc07) | Quản lý địa chỉ và đổi mật khẩu | Customer/Admin trên dữ liệu mình |
| [UC08](#uc08) | Duyệt, tìm và lọc catalog | Guest/Customer/Admin public view |
| [UC09](#uc09) | Xem PDP, chọn màu/size và ảnh | Guest/Customer |
| [UC10](#uc10) | Giỏ hàng và merge Guest | Guest/Customer |
| [UC11](#uc11) | Wishlist | Customer |
| [UC12](#uc12) | Kiểm tra coupon | Customer |
| [UC13](#uc13) | Checkout COD | Customer |
| [UC14](#uc14) | Checkout ZaloPay | Customer + gateway sandbox |
| [UC15](#uc15) | Xác minh kết quả và tiếp tục thanh toán | Customer/Provider/System |
| [UC16](#uc16) | Xem danh sách và lịch sử đơn | Customer |
| [UC17](#uc17) | Hủy đơn Customer | Customer |
| [UC18](#uc18) | Yêu cầu trả toàn bộ đơn | Customer |
| [UC19](#uc19) | Tạo review sản phẩm đã mua | Customer |
| [UC20](#uc20) | Nhận gợi ý Home/PDP | Guest/Customer |
| [UC21](#uc21) | Ghi hành vi phục vụ scoring | Guest/Customer + System event producers |
| [UC22](#uc22) | Ghi impression/click gợi ý | Customer đủ audience |
| [UC23](#uc23) | Soạn và xuất bản sản phẩm | Admin |
| [UC24](#uc24) | Quản lý reference catalog | Admin |
| [UC25](#uc25) | Quản lý tồn kho | Admin; Inventory operations từ Order |
| [UC26](#uc26) | Quản lý coupon | Admin |
| [UC27](#uc27) | Xử lý đơn bằng workbench | Admin |
| [UC28](#uc28) | Duyệt hoặc từ chối return | Admin |
| [UC29](#uc29) | Kiểm duyệt review | Admin |
| [UC30](#uc30) | Quản lý và khóa/mở khóa tài khoản | Admin |
| [UC31](#uc31) | Recompute gợi ý một người dùng | Admin |
| [UC32](#uc32) | Dashboard kinh doanh và CSV | Admin |
| [UC33](#uc33) | Báo cáo hiệu quả hiển thị gợi ý | Admin |
| [UC34](#uc34) | Notification API và gửi email | Customer/API client; System consumer |
| [UC35](#uc35) | Tác vụ nền và freshness | System/operator qua cấu hình |

## Đặc tả

Mỗi UC có mục tiêu/actor, trigger, tiền điều kiện, luồng chính, ngoại lệ, hậu điều kiện và nguồn. Luồng diễn giải từ source; không phải biên bản vừa chạy UI. Mã UC/FR dùng ổn định trong [truy vết](08-traceability-matrix.md).

<a id="uc01"></a>

### UC01 — Đăng ký tài khoản

- **Actor:** Guest.
- **Trigger/mục tiêu:** Đăng ký tài khoản.
- **Tiền điều kiện:** Email/username chưa đăng ký; body hợp lệ.

**Luồng chính**

1. Nhập form /register và gửi request.
2. Server chuẩn hóa email/username, hash BCrypt, tạo User/role Customer và verification token hash.
3. Publish yêu cầu email sau commit; UI hướng dẫn xác minh.

**Ngoại lệ/luồng thay thế**

- Trùng email/username trả conflict; validation sai không tạo user.
- Email/broker lỗi không được giả rằng khách đã nhận thư.

**Hậu điều kiện:** User được tạo, email chưa xác minh; chưa có phiên password login hợp lệ chỉ vì đăng ký.

**Source:** [AuthService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/auth/service/AuthService.java), [RegisterPage.tsx](../../frontend/src/pages/RegisterPage.tsx).

**Test đại diện:** [AuthFlowIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/auth/controller/AuthFlowIntegrationTest.java), [SensitiveRequestToStringTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/auth/dto/SensitiveRequestToStringTest.java).

<a id="uc02"></a>

### UC02 — Xác minh và gửi lại email

- **Actor:** Guest/Customer chưa xác minh.
- **Trigger/mục tiêu:** Xác minh và gửi lại email.
- **Tiền điều kiện:** Có user/token hoặc email cần resend.

**Luồng chính**

1. Mở link /verify-email hoặc form /resend-verification.
2. Verify tra token hash, kiểm usability và đánh dấu dùng; cập nhật emailVerifiedAt.
3. Resend vô hiệu token xác minh trước và gửi token mới khi user phù hợp.

**Ngoại lệ/luồng thay thế**

- Token hết hạn/đã dùng/không tồn tại bị từ chối.
- Resend không biến tài khoản không tồn tại thành user mới.

**Hậu điều kiện:** Email đã verified khi verify thành công; status/ban vẫn cần guard khi login.

**Source:** [AuthService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/auth/service/AuthService.java), [EmailActionPages.tsx](../../frontend/src/pages/EmailActionPages.tsx).

**Test đại diện:** [AuthFlowIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/auth/controller/AuthFlowIntegrationTest.java).

<a id="uc03"></a>

### UC03 — Đăng nhập password hoặc Google

- **Actor:** Guest.
- **Trigger/mục tiêu:** Đăng nhập password hoặc Google.
- **Tiền điều kiện:** Tài khoản/password hoặc ID token hợp lệ; cấu hình Google nếu sử dụng.

**Luồng chính**

1. Gửi password login hoặc Google credential; session header có thể kèm để merge guest events.
2. Server kiểm credential, verified/ACTIVE và cấp access JWT + refresh opaque/hash trong transaction.
3. Event merge độc lập transaction auth; frontend nhận identity, merge giỏ guest nếu có.

**Ngoại lệ/luồng thay thế**

- Sai password/rate-limit/unverified/banned không cấp phiên.
- Google verify thất bại không tin thông tin do browser tự khai.
- Merge event/cart lỗi không được rollback login đã thành công; UI cần phản hồi phù hợp.

**Hậu điều kiện:** Có phiên và identity; không bắt buộc merge mọi dữ liệu guest thành công để login thành công.

**Source:** [AuthController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/auth/controller/AuthController.java), [AuthService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/auth/service/AuthService.java), [AuthContext.tsx](../../frontend/src/auth/AuthContext.tsx).

**Test đại diện:** [AuthFlowIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/auth/controller/AuthFlowIntegrationTest.java), [AuthMergePostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/auth/controller/AuthMergePostgresIntegrationTest.java), [auth-p0.test.tsx](../../frontend/src/test/auth-p0.test.tsx).

<a id="uc04"></a>

### UC04 — Duy trì phiên và đăng xuất

- **Actor:** Customer/Admin.
- **Trigger/mục tiêu:** Duy trì phiên và đăng xuất.
- **Tiền điều kiện:** Có refresh token còn usable hoặc phiên cần logout.

**Luồng chính**

1. Protected request401 kích hoạt một refresh promise dùng chung trong browser context.
2. Server khóa User, kiểm token/hash/status, revoke refresh cũ và cấp cặp mới.
3. Request retry tối đa một lần; logout revoke refresh gửi lên và xóa token browser/rotate session.

**Ngoại lệ/luồng thay thế**

- Refresh400/401/403 xóa phiên và yêu cầu login.
- Network/5xx giữ token và báo tạm không sẵn; không retry vô hạn.
- Ban khiến version/status không còn hợp lệ dù JWT signature đúng.

**Hậu điều kiện:** Phiên được rotate hoặc kết thúc; logout không phải denylist toàn bộ access JWT.

**Source:** [AuthService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/auth/service/AuthService.java), [client.ts](../../frontend/src/api/client.ts).

**Test đại diện:** [AuthFlowIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/auth/controller/AuthFlowIntegrationTest.java), [auth-p0.test.tsx](../../frontend/src/test/auth-p0.test.tsx), [UserSecurityTokenValidatorTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/shared/security/UserSecurityTokenValidatorTest.java).

<a id="uc05"></a>

### UC05 — Quên và đặt lại mật khẩu

- **Actor:** Guest/Customer.
- **Trigger/mục tiêu:** Quên và đặt lại mật khẩu.
- **Tiền điều kiện:** Email verified, reset limiter cho phép; token còn usable để reset.

**Luồng chính**

1. Gửi forgot; server tạo token hash và phát email khi user đủ điều kiện.
2. Khách mở reset link, nhập password mới.
3. Server dùng token, đổi password hash, invalidate reset tokens và revoke refresh, audit/password-changed event.

**Ngoại lệ/luồng thay thế**

- Email không tồn tại hoặc limiter chặn có phản hồi không tiết lộ account tùy service.
- Token hết hạn/đã dùng không đổi password.

**Hậu điều kiện:** Password đổi và refresh bị thu hồi. Không tăng securityVersion ở đường reset hiện tại, nên không hứa access JWT cũ chết ngay.

**Source:** [AuthService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/auth/service/AuthService.java), [User.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/user/entity/User.java), [EmailActionPages.tsx](../../frontend/src/pages/EmailActionPages.tsx).

**Test đại diện:** [AuthServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/auth/service/AuthServiceTest.java), [AuthProtectionServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/shared/security/AuthProtectionServiceTest.java), [AuthFlowIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/auth/controller/AuthFlowIntegrationTest.java).

<a id="uc06"></a>

### UC06 — Cập nhật hồ sơ và avatar

- **Actor:** Customer/Admin trên hồ sơ mình.
- **Trigger/mục tiêu:** Cập nhật hồ sơ và avatar.
- **Tiền điều kiện:** Authenticated, file/body hợp lệ.

**Luồng chính**

1. Mở /account/profile, sửa thông tin hoặc upload/delete avatar.
2. Server validation, lưu DB và xử lý Cloudinary lifecycle theo transaction.
3. Commit mới xóa asset cũ; rollback upload dọn asset mới.

**Ngoại lệ/luồng thay thế**

- Ảnh giả MIME/oversize hoặc lỗi storage bị chặn.
- External avatar không có publicId không gọi xóa Cloudinary tùy ý.

**Hậu điều kiện:** Profile/avatar mới được trả; asset ngoài DB vẫn có giới hạn best-effort.

**Source:** [UserService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/user/service/UserService.java), [UserAvatarStorageService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/user/service/UserAvatarStorageService.java), [ProfilePage.tsx](../../frontend/src/pages/ProfilePage.tsx).

**Test đại diện:** [UserAvatarIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/user/controller/UserAvatarIntegrationTest.java), [UserAvatarStorageServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/user/service/UserAvatarStorageServiceTest.java), [UserServiceAvatarTransactionTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/user/service/UserServiceAvatarTransactionTest.java).

<a id="uc07"></a>

### UC07 — Quản lý địa chỉ và đổi mật khẩu

- **Actor:** Customer/Admin trên dữ liệu mình.
- **Trigger/mục tiêu:** Quản lý địa chỉ và đổi mật khẩu.
- **Tiền điều kiện:** Authenticated; địa chỉ thuộc principal; current password đúng khi đổi.

**Luồng chính**

1. Thêm/sửa/xóa địa chỉ, chọn mặc định; service giữ default phù hợp khi cần.
2. Đổi password ở /account/password, server hash và revoke refresh.
3. Audit và email password changed theo cấu hình.

**Ngoại lệ/luồng thay thế**

- ID địa chỉ người khác không cho thao tác.
- Current password sai không thay đổi dữ liệu.

**Hậu điều kiện:** Dữ liệu account cập nhật; snapshot địa chỉ của đơn cũ không bị thay bằng địa chỉ mới.

**Source:** [UserService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/user/service/UserService.java), [AddressesPage.tsx](../../frontend/src/pages/AddressesPage.tsx), [PasswordPage.tsx](../../frontend/src/pages/PasswordPage.tsx).

**Test đại diện:** [UserFlowIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/user/controller/UserFlowIntegrationTest.java).

<a id="uc08"></a>

### UC08 — Duyệt, tìm và lọc catalog

- **Actor:** Guest/Customer/Admin public view.
- **Trigger/mục tiêu:** Duyệt, tìm và lọc catalog.
- **Tiền điều kiện:** Có public catalog active.

**Luồng chính**

1. Mở Home hoặc /products, tìm keyword và chọn filters/sort/page.
2. Server tìm trên PostgreSQL theo fields/parent-category và phân trang.
3. UI render kết quả hoặc empty state đúng khi request thành công.

**Ngoại lệ/luồng thay thế**

- Network/server lỗi phải phân biệt empty.
- Product/category/brand inactive không được suy từ public list thành vẫn mở bán.

**Hậu điều kiện:** Không mutation đơn/kho; search không personalized ranking.

**Source:** [CatalogQueryService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/service/CatalogQueryService.java), [ProductsPage.tsx](../../frontend/src/pages/ProductsPage.tsx), [HomePage.tsx](../../frontend/src/pages/HomePage.tsx).

**Test đại diện:** [SearchPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/catalog/service/SearchPostgresIntegrationTest.java), [CatalogQueryServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/catalog/service/CatalogQueryServiceTest.java), [navigation-search-avatar.test.tsx](../../frontend/src/test/navigation-search-avatar.test.tsx).

<a id="uc09"></a>

### UC09 — Xem PDP, chọn màu/size và ảnh

- **Actor:** Guest/Customer.
- **Trigger/mục tiêu:** Xem PDP, chọn màu/size và ảnh.
- **Tiền điều kiện:** Product slug truy cập được ở public.

**Luồng chính**

1. Xem mô tả/rating, chọn thẻ màu để đổi ảnh, chọn size để resolve variant.
2. Bấm ảnh mở viewer, vừa màn hình/1:1 và chuyển ảnh.
3. Đúng host/path legacy được thử cùng asset1200px khi xem lớn.

**Ngoại lệ/luồng thay thế**

- Size không thuộc màu không được dùng làm variant cũ.
- Ảnh lớn lỗi về URL gốc; nguồn nhỏ có cảnh báo, không tạo chi tiết giả.
- Product không public hoặc detail lỗi có recovery/không gọi là hết hàng giả.

**Hậu điều kiện:** Có lựa chọn variant hoặc chưa đủ điều kiện mua; xem ảnh không đổi DB mapping.

**Source:** [ProductDetailPage.tsx](../../frontend/src/pages/ProductDetailPage.tsx), [ProductGallery.tsx](../../frontend/src/components/ProductGallery.tsx), [productImageSource.ts](../../frontend/src/utils/productImageSource.ts).

**Test đại diện:** [product-gallery.test.tsx](../../frontend/src/test/product-gallery.test.tsx), [behavior-tracking-ui.test.tsx](../../frontend/src/test/behavior-tracking-ui.test.tsx), [product-presentation.test.tsx](../../frontend/src/test/product-presentation.test.tsx).

<a id="uc10"></a>

### UC10 — Giỏ hàng và merge Guest

- **Actor:** Guest/Customer.
- **Trigger/mục tiêu:** Giỏ hàng và merge Guest.
- **Tiền điều kiện:** Variant active/availability và quantity hợp lệ theo server.

**Luồng chính**

1. Guest thêm/sửa giỏ browser; Customer dùng server cart.
2. Login xong merge guest theo max quantity, cap và stock, bỏ dòng không hợp lệ.
3. Card resolve detail nếu summary thiếu variants; nhiều variant mở bộ chọn màu/size/quantity tường minh, một active variant có thể thêm trực tiếp. PDP dùng cùng bộ chọn và quantity1–10.
4. Mutation success cập nhật shared snapshot/badge/tổng, phát một ADD_TO_CART và mở popup xác nhận; gợi ý4 món tải độc lập, không quick-add trong popup. Guest cap/storage lỗi không có success giả; account quantityAdded theo request được chấp nhận.
5. Header đi thẳng /cart; banner → cart/tạm tính → đã xem → gợi ý theo giỏ → bán chạy → tiếp tục. Khi pending/unavailable/empty không checkout. History readonly, không replay VIEW hoặc tính CTR; namespace account không lộ sang Guest khi logout.

**Ngoại lệ/luồng thay thế**

- Quantity/body/stock sai không coi là thành công.
- Merge lỗi không hủy phiên login; giỏ cần retry/kiểm tra lại.

**Hậu điều kiện:** Giỏ thống nhất theo rule merge, chưa reserve stock chỉ vì đặt trong giỏ.

**Source:** [CartService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/cart/service/CartService.java), [CartPage.tsx](../../frontend/src/pages/CartPage.tsx), [guestCart.ts](../../frontend/src/utils/guestCart.ts).

**Test đại diện:** [CartServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/cart/service/CartServiceTest.java), [CartControllerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/cart/controller/CartControllerTest.java), [product-card-rating.test.tsx](../../frontend/src/test/product-card-rating.test.tsx).

<a id="uc11"></a>

### UC11 — Wishlist

- **Actor:** Customer.
- **Trigger/mục tiêu:** Wishlist.
- **Tiền điều kiện:** Authenticated; product hợp lệ.

**Luồng chính**

1. Thêm/bỏ yêu thích từ PDP/card hoặc xem /wishlist.
2. Server kiểm dữ liệu và lưu theo user/product.
3. UI chỉ báo thành công/gửi behavior sau mutation thành công.

**Ngoại lệ/luồng thay thế**

- Guest mở dialog login trước mutation.
- Duplicate/error được trả theo contract, không ghi event thành công giả.

**Hậu điều kiện:** Wishlist cập nhật, không tự giữ tồn kho.

**Source:** [WishlistController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/wishlist/controller/WishlistController.java), [WishlistPage.tsx](../../frontend/src/pages/WishlistPage.tsx).

**Test đại diện:** [WishlistControllerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/wishlist/controller/WishlistControllerTest.java), [behavior-tracking-ui.test.tsx](../../frontend/src/test/behavior-tracking-ui.test.tsx).

<a id="uc12"></a>

### UC12 — Kiểm tra coupon

- **Actor:** Customer.
- **Trigger/mục tiêu:** Kiểm tra coupon.
- **Tiền điều kiện:** Authenticated, có lines và code.

**Luồng chính**

1. Nhập code ở checkout, server chuẩn hóa và tính eligible subtotal/category/stock/time/quota.
2. Trả discount và tổng preview theo HALF_UP/cap.
3. Khi checkout phải validate/consume lại dưới lock.

**Ngoại lệ/luồng thay thế**

- Expired/not-started/inactive/minimum/quota/category sai trả reason.
- Preview thành công không đảm bảo quota còn ở lần submit cuối.

**Hậu điều kiện:** Preview không tăng usedCount hoặc reserve coupon.

**Source:** [PromotionService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/promotion/service/PromotionService.java), [CheckoutPage.tsx](../../frontend/src/pages/CheckoutPage.tsx).

**Test đại diện:** [PromotionServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/promotion/service/PromotionServiceTest.java), [CouponControllerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/promotion/controller/CouponControllerTest.java).

<a id="uc13"></a>

### UC13 — Checkout COD

- **Actor:** Customer.
- **Trigger/mục tiêu:** Checkout COD.
- **Tiền điều kiện:** Giỏ, địa chỉ sở hữu, giá/stock/coupon hợp lệ.

**Luồng chính**

1. Server core transaction tạo order/item/address/category/net snapshots.
2. Reserve inventory, consume coupon và xử lý giỏ theo transaction.
3. Trả order PENDING chờ Admin, không gọi gateway.

**Ngoại lệ/luồng thay thế**

- Một phần stock/coupon/validation lỗi rollback core.
- Không tin subtotal hoặc paid do client khai.

**Hậu điều kiện:** Đơn tồn tại và giữ chỗ; COD chỉ PAID theo luồng giao/thu tiền server.

**Source:** [OrderCheckoutTransaction.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderCheckoutTransaction.java), [OrderCheckoutService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderCheckoutService.java).

**Test đại diện:** [OrderCheckoutPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/service/OrderCheckoutPostgresIntegrationTest.java), [OrderControllerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/controller/OrderControllerTest.java).

<a id="uc14"></a>

### UC14 — Checkout ZaloPay

- **Actor:** Customer + gateway sandbox.
- **Trigger/mục tiêu:** Checkout ZaloPay.
- **Tiền điều kiện:** Như COD và provider được bật/cấu hình hợp lệ.

**Luồng chính**

1. Commit core order trước gọi PaymentFacade.
2. Lưu/reuse attempt, requestProvider và trả paymentUrl.
3. Browser tới provider; thanh toán được xác minh độc lập qua callback/query.

**Ngoại lệ/luồng thay thế**

- Provider create lỗi gọi compensation riêng sau core commit.
- Mất response provider không đồng nghĩa gateway chưa tạo giao dịch; cần reconcile.

**Hậu điều kiện:** Order/attempt và URL hoặc compensation theo lỗi; không coi browser redirect là paid.

**Source:** [OrderCheckoutService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderCheckoutService.java), [PaymentCreationService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/payment/service/PaymentCreationService.java), [PaymentService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/payment/service/PaymentService.java).

**Test đại diện:** [OrderCheckoutPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/service/OrderCheckoutPostgresIntegrationTest.java), [PaymentPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/payment/service/PaymentPostgresIntegrationTest.java).

<a id="uc15"></a>

### UC15 — Xác minh kết quả và tiếp tục thanh toán

- **Actor:** Customer/Provider/System.
- **Trigger/mục tiêu:** Xác minh kết quả và tiếp tục thanh toán.
- **Tiền điều kiện:** Có transaction; callback/return/query phải đúng contract.

**Luồng chính**

1. Provider callback có MAC/amount hợp lệ hoặc query được reconcile server-side.
2. Completion idempotent cập nhật payment và gọi Order handler.
3. Browser-return xác minh checksum và hiển thị trạng thái server; pending còn payable có thể continue URL lưu.

**Ngoại lệ/luồng thay thế**

- MAC/amount/checksum sai không update paid.
- Browser cancel có thể giữ pending; late success sau cancel xử lý marker thủ công, không hồi sinh order.

**Hậu điều kiện:** Kết quả payment phản ánh bằng chứng server; không có provider refund tự động.

**Source:** [PaymentService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/payment/service/PaymentService.java), [ZaloPayReturnService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/payment/service/ZaloPayReturnService.java), [PaymentReturnPage.tsx](../../frontend/src/pages/PaymentReturnPage.tsx).

**Test đại diện:** [PaymentServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/payment/service/PaymentServiceTest.java), [ZaloPayReturnServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/payment/service/ZaloPayReturnServiceTest.java), [OrderPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/service/OrderPostgresIntegrationTest.java).

<a id="uc16"></a>

### UC16 — Xem danh sách và lịch sử đơn

- **Actor:** Customer.
- **Trigger/mục tiêu:** Xem danh sách và lịch sử đơn.
- **Tiền điều kiện:** Authenticated, order thuộc principal.

**Luồng chính**

1. Mở /account/orders và chọn UUID chi tiết.
2. Server trả snapshots, status/payment riêng và history.
3. UI hiển thị số tiền/phương thức và thao tác khả dụng.

**Ngoại lệ/luồng thay thế**

- Order người khác/not-found không cấp dữ liệu.
- Lỗi tải không giả empty hoặc tạo quyền cancel/return sai.

**Hậu điều kiện:** Chỉ đọc; catalog/profile thay đổi không sửa snapshot lịch sử.

**Source:** [OrderController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/controller/OrderController.java), [OrdersPage.tsx](../../frontend/src/pages/OrdersPage.tsx), [OrderDetailPage.tsx](../../frontend/src/pages/OrderDetailPage.tsx).

**Test đại diện:** [OrderControllerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/controller/OrderControllerTest.java), [ux-round2.test.tsx](../../frontend/src/test/ux-round2.test.tsx).

<a id="uc17"></a>

### UC17 — Hủy đơn Customer

- **Actor:** Customer.
- **Trigger/mục tiêu:** Hủy đơn Customer.
- **Tiền điều kiện:** Order sở hữu và PENDING/CONFIRMED theo state machine.

**Luồng chính**

1. Khách gửi cancel, server khóa order và recheck state.
2. Release reservation/coupon khi áp dụng, lưu history và event sau commit.
3. Trả trạng thái mới cho UI.

**Ngoại lệ/luồng thay thế**

- Từ PROCESSING bị chặn.
- Race callback không được resurrect hoặc release hai lần; paid cancellation có marker xử lý tiền thủ công.

**Hậu điều kiện:** Đơn hủy nhất quán theo transaction; không tuyên bố chuyển tiền đã xảy ra.

**Source:** [OrderService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderService.java), [OrderStateMachine.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/domain/OrderStateMachine.java).

**Test đại diện:** [OrderStateMachineTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/domain/OrderStateMachineTest.java), [OrderPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/service/OrderPostgresIntegrationTest.java).

<a id="uc18"></a>

### UC18 — Yêu cầu trả toàn bộ đơn

- **Actor:** Customer.
- **Trigger/mục tiêu:** Yêu cầu trả toàn bộ đơn.
- **Tiền điều kiện:** Owned DELIVERED/COMPLETED, PAID, chưa return, now trong0..7×24h từ firstDeliveredAt.

**Luồng chính**

1. Đọc eligibility, nhập reason và POST request.
2. Server chống duplicate theo order và lưu REQUESTED.
3. Khách xem trạng thái/reason; Admin đọc chung inbox.

**Ngoại lệ/luồng thay thế**

- Quá biên/unpaid/chưa giao/không sở hữu bị chặn.
- Double click/parallel trả cùng hồ sơ; REJECTED không tạo request thứ hai.

**Hậu điều kiện:** Một hồ sơ toàn đơn; chưa đổi kho/coupon/order chỉ vì requested.

**Source:** [OrderReturnService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderReturnService.java), [OrderDetailPage.tsx](../../frontend/src/pages/OrderDetailPage.tsx).

**Test đại diện:** [OrderReturnServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/service/OrderReturnServiceTest.java), [OrderReturnPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/service/OrderReturnPostgresIntegrationTest.java), [returns-ui.test.tsx](../../frontend/src/test/returns-ui.test.tsx).

<a id="uc19"></a>

### UC19 — Tạo review sản phẩm đã mua

- **Actor:** Customer.
- **Trigger/mục tiêu:** Tạo review sản phẩm đã mua.
- **Tiền điều kiện:** Purchase eligibility, chưa review trùng, rating1–5/content hợp lệ.

**Luồng chính**

1. Đọc eligibility và submit review có/không orderItemId.
2. Server luôn kiểm quyền mua, lưu PENDING.
3. Public aggregate chỉ cập nhật khi được approve.

**Ngoại lệ/luồng thay thế**

- Chưa giao/RETURNED hoặc order item không hợp lệ không cấp quyền.
- Duplicate/concurrent create chỉ một thành công; review cũ không bị xóa vì return.

**Hậu điều kiện:** Review pending, chưa trở thành rating công khai.

**Source:** [ReviewService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/review/service/ReviewService.java), [ProductReviewsSection.tsx](../../frontend/src/components/ProductReviewsSection.tsx).

**Test đại diện:** [ReviewServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/review/service/ReviewServiceTest.java), [ReviewPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/review/service/ReviewPostgresIntegrationTest.java).

<a id="uc20"></a>

### UC20 — Nhận gợi ý Home/PDP

- **Actor:** Guest/Customer.
- **Trigger/mục tiêu:** Nhận gợi ý Home/PDP.
- **Tiền điều kiện:** K hợp lệ; context/exclusion/session/identity theo contract.

**Luồng chính**

1. Serving lấy personal candidates hoặc trending/catalog fallback.
2. Bulk filter active/stock/purchased/PDP, session boost và diversify; PDP bổ sung context/interleave1:2.
3. Trả topK; widget hydrate card, giữ serving order và bỏ response cũ theo identity/context.

**Ngoại lệ/luồng thay thế**

- Cache miss không chặn HTTP chờ full batch; enqueue khi phù hợp.
- Redis/context/card lỗi có fallback/ẩn phần widget theo boundary, không làm hỏng PDP.

**Hậu điều kiện:** Không ghi VIEW chỉ vì GET; không thay giá/kho/commerce.

**Source:** [RecommendationServingService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/RecommendationServingService.java), [useRecommendations.ts](../../frontend/src/hooks/useRecommendations.ts).

**Test đại diện:** [RecommendationOnlineIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/RecommendationOnlineIntegrationTest.java), [PdpInterleavingTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/PdpInterleavingTest.java), [recommendation-widget.test.tsx](../../frontend/src/test/recommendation-widget.test.tsx).

<a id="uc21"></a>

### UC21 — Ghi hành vi phục vụ scoring

- **Actor:** Guest/Customer + System event producers.
- **Trigger/mục tiêu:** Ghi hành vi phục vụ scoring.
- **Tiền điều kiện:** Public chỉ VIEW/CART/WISHLIST hợp lệ; PURCHASE/REVIEW từ server.

**Luồng chính**

1. UI ghi sau hành động thành công, gửi session ID và metadata được chấp nhận.
2. Server validate/limit, ghi user_events rồi session Redis best effort.
3. Freshness khi enabled và event mới đã commit; system consumer dedup PURCHASE/REVIEW.

**Ngoại lệ/luồng thay thế**

- Sai type/identity/session bị chặn; VIEW dedup và daily cap có phạm vi khác nhau.
- Client không phát PURCHASE để tự tăng điểm; lỗi event không chặn mua hàng.

**Hậu điều kiện:** History bền vững theo owner User; không trộn exposure/click vào enum5 loại.

**Source:** [BehaviorEventService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/BehaviorEventService.java), [SystemBehaviorEventService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/SystemBehaviorEventService.java), [events.ts](../../frontend/src/api/events.ts).

**Test đại diện:** [BehaviorEventServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/BehaviorEventServiceTest.java), [UserEventIndexPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/user/repository/UserEventIndexPostgresIntegrationTest.java), [events-fire-and-forget.test.ts](../../frontend/src/test/events-fire-and-forget.test.ts).

<a id="uc22"></a>

### UC22 — Ghi impression/click gợi ý

- **Actor:** Customer đủ audience.
- **Trigger/mục tiêu:** Ghi impression/click gợi ý.
- **Tiền điều kiện:** ACTIVE/verified, không ROLE_ADMIN; metadata server-signed hợp lệ, ảnh load/tab visible.

**Luồng chính**

1. Card vào≥50% liên tục≥1s thì queue impression.
2. Fast click có implicit impression, batch gửi cùng idempotency keys.
3. Server verify JWT/HMAC/user/render/product/expiry, ghi telemetry atomic.

**Ngoại lệ/luồng thay thế**

- Guest/Admin không đo; đổi identity loại queue cũ.
- Chữ ký sai/expired/replay khác identity bị từ chối; retry transient không tạo bản ghi đôi.

**Hậu điều kiện:** Có exposure/click dùng metrics, không feed scoring5 tín hiệu.

**Source:** [TelemetryIngestionService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/TelemetryIngestionService.java), [useRecommendationTelemetry.ts](../../frontend/src/hooks/useRecommendationTelemetry.ts).

**Test đại diện:** [TelemetryPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/TelemetryPostgresIntegrationTest.java), [recommendation-telemetry.test.tsx](../../frontend/src/test/recommendation-telemetry.test.tsx), [telemetry-transport.test.ts](../../frontend/src/test/telemetry-transport.test.ts).

<a id="uc23"></a>

### UC23 — Soạn và xuất bản sản phẩm

- **Actor:** Admin.
- **Trigger/mục tiêu:** Soạn và xuất bản sản phẩm.
- **Tiền điều kiện:** ROLE_ADMIN; category/brand/reference hợp lệ.

**Luồng chính**

1. Soạn basic/ảnh/màu/size/SKU trên create page; chưa API asset trước Save.
2. Lưu DRAFT, upload, lưu SKU, readback, ACTIVE nếu yêu cầu và đủ checklist UI.
3. Edit tải direct ID; assets live update giữ basic dirty; color image dùng chung các size.

**Ngoại lệ/luồng thay thế**

- Duplicate/validation/partial upload giữ draft và checkpoint đã xác nhận.
- Rời trang cảnh báo; ảnh referenced chặn xóa ở UI; version/generic server constraints không tự được thêm.

**Hậu điều kiện:** Product/assets được lưu từng API; không atomic xuyên provider, không nhập tồn trong Catalog.

**Source:** [AdminProductCreatePage.tsx](../../frontend/src/pages/AdminProductCreatePage.tsx), [useProductCreation.ts](../../frontend/src/hooks/useProductCreation.ts), [ProductVariantsEditor.tsx](../../frontend/src/components/catalog/ProductVariantsEditor.tsx), [CatalogAdminService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/service/CatalogAdminService.java).

**Test đại diện:** [CatalogControllerIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/catalog/controller/CatalogControllerIntegrationTest.java), [admin-catalog-pages.test.tsx](../../frontend/src/test/admin-catalog-pages.test.tsx), [catalog-unified-create.test.tsx](../../frontend/src/test/catalog-unified-create.test.tsx), [CatalogBrowserSmokeTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/catalog/controller/CatalogBrowserSmokeTest.java).

<a id="uc24"></a>

### UC24 — Quản lý reference catalog

- **Actor:** Admin.
- **Trigger/mục tiêu:** Quản lý reference catalog.
- **Tiền điều kiện:** ROLE_ADMIN; uniqueness và quan hệ hợp lệ.

**Luồng chính**

1. Drawer category/brand/tag prefill đủ fields.
2. Save giữ parent/sort/active/logo khi field không đổi.
3. Delete xác nhận và xử lý theo loại reference.

**Ngoại lệ/luồng thay thế**

- Category/Brand ngừng hoạt động; Tag delete có thể bị FK chặn.
- Duplicate/error ở drawer, không ép active=true.

**Hậu điều kiện:** Reference cập nhật, không mất field ngoài form sửa.

**Source:** [ReferenceManager.tsx](../../frontend/src/components/catalog/ReferenceManager.tsx), [CatalogAdminService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/service/CatalogAdminService.java).

**Test đại diện:** [admin-catalog-references.test.tsx](../../frontend/src/test/admin-catalog-references.test.tsx), [CatalogControllerIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/catalog/controller/CatalogControllerIntegrationTest.java).

<a id="uc25"></a>

### UC25 — Quản lý tồn kho

- **Actor:** Admin; Inventory operations từ Order.
- **Trigger/mục tiêu:** Quản lý tồn kho.
- **Tiền điều kiện:** Admin update có expectedVersion; quantity≥reserved.

**Luồng chính**

1. List/filter SKU/stock state, xem quantity/reserved/available.
2. Sửa số tuyệt đối dưới lock/version; batch reserve/release/consume gộp và sort UUID.
3. Stock changes thuộc Inventory, không form Catalog.

**Ngoại lệ/luồng thay thế**

- Stale/lock timeout/thiếu stock trả conflict; sai một dòng rollback batch.
- Không chỉnh DB để vượt reserved hoặc cố thử lại mutation khi chưa reload.

**Hậu điều kiện:** Bất biến kho giữ, reservation chỉ consume khi DELIVERED.

**Source:** [InventoryService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/inventory/service/InventoryService.java), [AdminInventoryPage.tsx](../../frontend/src/pages/AdminInventoryPage.tsx).

**Test đại diện:** [InventoryPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/inventory/service/InventoryPostgresIntegrationTest.java), [AdminInventoryControllerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/inventory/controller/AdminInventoryControllerTest.java), [InventoryTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/inventory/entity/InventoryTest.java).

<a id="uc26"></a>

### UC26 — Quản lý coupon

- **Actor:** Admin.
- **Trigger/mục tiêu:** Quản lý coupon.
- **Tiền điều kiện:** ROLE_ADMIN, cấu hình/time/quota/expectedVersion hợp lệ.

**Luồng chính**

1. List/create/update coupon với loại/value/cap/minimum/category/time/active.
2. Server validate uniqueness và maxUses không thấp hơn usedCount.
3. Delete theo API và ràng buộc hiện có.

**Ngoại lệ/luồng thay thế**

- Version/validation/duplicate bị từ chối.
- Không tự cấp mã mới/gia hạn khi return hoàn lượt dùng.

**Hậu điều kiện:** Rule promotion cập nhật; checkout vẫn validate lại tại consume.

**Source:** [PromotionService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/promotion/service/PromotionService.java), [AdminCouponsPage.tsx](../../frontend/src/pages/AdminCouponsPage.tsx).

**Test đại diện:** [PromotionServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/promotion/service/PromotionServiceTest.java), [PromotionPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/promotion/service/PromotionPostgresIntegrationTest.java), [CouponControllerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/promotion/controller/CouponControllerTest.java).

<a id="uc27"></a>

### UC27 — Xử lý đơn bằng workbench

- **Actor:** Admin.
- **Trigger/mục tiêu:** Xử lý đơn bằng workbench.
- **Tiền điều kiện:** ROLE_ADMIN, expectedStatus hiện tại và transition hợp lệ.

**Luồng chính**

1. Mở COD queue oldest-first, filter/search và quick action hoặc drawer.
2. Chuyển từng bước; delivery xác nhận khách nhận, COD đã thu đủ tiền.
3. Server khóa/recheck state rồi mutate reservation/history; queue poll30s khi visible.

**Ngoại lệ/luồng thay thế**

- Online chưa PAID không manual confirm.
- Stale409 reload thay vì auto replay; cancel reason bắt buộc.
- Có đơn mới báo marker, không chèn/sắp lại bảng đang thao tác.

**Hậu điều kiện:** Order/payment/history/stock theo transition; generic RETURNED không được dùng.

**Source:** [OrderService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderService.java), [AdminOrdersPage.tsx](../../frontend/src/pages/AdminOrdersPage.tsx), [AdminOrderDrawer.tsx](../../frontend/src/components/AdminOrderDrawer.tsx).

**Test đại diện:** [OrderPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/service/OrderPostgresIntegrationTest.java), [AdminOrderControllerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/controller/AdminOrderControllerTest.java), [admin-orders-workbench.test.tsx](../../frontend/src/test/admin-orders-workbench.test.tsx).

<a id="uc28"></a>

### UC28 — Duyệt hoặc từ chối return

- **Actor:** Admin.
- **Trigger/mục tiêu:** Duyệt hoặc từ chối return.
- **Tiền điều kiện:** Hồ sơ REQUESTED; kiểm tra/liên hệ/nhận hàng ngoài hệ thống; version hợp lệ.

**Luồng chính**

1. Inbox/detail đọc customer và shipping snapshot; Admin kiểm thực tế.
2. Approve khóa Order→Return→Inventory(UUID tăng)→Coupon, ghi receipts.
3. Reject cần reason, chỉ thay quyết định hồ sơ; UI reload badge/detail.

**Ngoại lệ/luồng thay thế**

- Hai admin đối nghịch có conflict; cùng kết quả/note có thể idempotent.
- Lỗi stock/coupon rollback toàn transaction; không partial approve.

**Hậu điều kiện:** Approve: APPROVED/RETURNED, PAID giữ; reject không đổi order/kho/coupon. Không chuyển tiền.

**Source:** [OrderReturnService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderReturnService.java), [AdminReturnDetailPage.tsx](../../frontend/src/pages/AdminReturnDetailPage.tsx).

**Test đại diện:** [OrderReturnPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/service/OrderReturnPostgresIntegrationTest.java), [OrderReturnControllerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/controller/OrderReturnControllerTest.java), [returns-ui.test.tsx](../../frontend/src/test/returns-ui.test.tsx).

<a id="uc29"></a>

### UC29 — Kiểm duyệt review

- **Actor:** Admin.
- **Trigger/mục tiêu:** Kiểm duyệt review.
- **Tiền điều kiện:** ROLE_ADMIN và review theo state machine.

**Luồng chính**

1. List/filter review pending và chọn approve/reject.
2. Khóa Product→Review; approve cập nhật aggregate cùng transaction.
3. Public chỉ thấy review đã được duyệt.

**Ngoại lệ/luồng thay thế**

- Cùng terminal lặp idempotent; đổi qua lại hai terminal bị cấm.
- Race không làm aggregate sai hoặc hai quyết định thắng.

**Hậu điều kiện:** Review/aggregate nhất quán; không xóa review cũ chỉ vì đơn được trả.

**Source:** [AdminReviewService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/review/service/AdminReviewService.java), [AdminReviewsPage.tsx](../../frontend/src/pages/AdminReviewsPage.tsx).

**Test đại diện:** [ReviewStateMachineTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/review/entity/ReviewStateMachineTest.java), [ReviewPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/review/service/ReviewPostgresIntegrationTest.java).

<a id="uc30"></a>

### UC30 — Quản lý và khóa/mở khóa tài khoản

- **Actor:** Admin.
- **Trigger/mục tiêu:** Quản lý và khóa/mở khóa tài khoản.
- **Tiền điều kiện:** ROLE_ADMIN, target tồn tại, reason/version hợp lệ; không self/last-admin ban.

**Luồng chính**

1. List/filter users, mở detail/orders/history.
2. Khóa ROLE_ADMIN row rồi target/actor, recheck guards.
3. Ban tăng securityVersion, revoke sessions, ghi history; restore trạng thái trước ban.

**Ngoại lệ/luồng thay thế**

- Cross-ban serialized, stale conflict, INACTIVE không được nâng nhầm ACTIVE.
- Refresh race hoặc revoke lỗi không để trạng thái nửa vời.

**Hậu điều kiện:** Token cũ fail sau ban và cả sau unban; phải login mới.

**Source:** [AdminUserService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/user/service/AdminUserService.java), [UserSecurityTokenValidator.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/shared/security/UserSecurityTokenValidator.java), [AdminUserDetailPage.tsx](../../frontend/src/pages/AdminUserDetailPage.tsx).

**Test đại diện:** [AdminUserPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/user/service/AdminUserPostgresIntegrationTest.java), [UserSecurityTokenValidatorTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/shared/security/UserSecurityTokenValidatorTest.java), [admin-users.test.tsx](../../frontend/src/test/admin-users.test.tsx).

<a id="uc31"></a>

### UC31 — Recompute gợi ý một người dùng

- **Actor:** Admin.
- **Trigger/mục tiêu:** Recompute gợi ý một người dùng.
- **Tiền điều kiện:** ROLE_ADMIN, user hợp lệ, compute lock sẵn.

**Luồng chính**

1. Bấm Tính lại gợi ý trên detail user.
2. Coordinator tính Tầng1, lưu snapshot/candidates, trả timestamp/count/cache feedback.
3. UI cập nhật hồ sơ gợi ý và chặn bấm lặp khi chạy.

**Ngoại lệ/luồng thay thế**

- Busy409 không tự báo success; cold user có thể0 candidate.
- Cache lỗi không được hứa personal cache đã có; DB snapshot và Redis không atomic.

**Hậu điều kiện:** Một lần recompute có kết quả hoặc lỗi rõ; không có nút batch toàn bộ tự động.

**Source:** [RecommendationPrecomputeCoordinator.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/RecommendationPrecomputeCoordinator.java), [AdminUserDetailPage.tsx](../../frontend/src/pages/AdminUserDetailPage.tsx).

**Test đại diện:** [RecommendationOnlineIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/RecommendationOnlineIntegrationTest.java), [RecommendationPrecomputeCoordinatorTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/RecommendationPrecomputeCoordinatorTest.java), [admin-users.test.tsx](../../frontend/src/test/admin-users.test.tsx).

<a id="uc32"></a>

### UC32 — Dashboard kinh doanh và CSV

- **Actor:** Admin.
- **Trigger/mục tiêu:** Dashboard kinh doanh và CSV.
- **Tiền điều kiện:** ROLE_ADMIN, kỳ hợp lệ, dữ liệu snapshot/reporting.

**Luồng chính**

1. Lấy overview/window/asOf và aggregate charts theo cùng điều kiện.
2. Đọc SALE/RETURN riêng kỳ, COD operations, stock/review/catalog counts.
3. Export CSV cùng kỳ/asOf với BOM và text formula defense.

**Ngoại lệ/luồng thay thế**

- Range quá lớn/sai bị chặn; undefined denominator không bịa0 có nghĩa.
- Refresh lỗi giữ stale data và không export sai window.

**Hậu điều kiện:** Chỉ báo cáo, không thay order/payment/kho; điều chỉnh doanh thu không là chuyển tiền.

**Source:** [DashboardService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/admin/service/DashboardService.java), [AdminDashboardPage.tsx](../../frontend/src/pages/AdminDashboardPage.tsx).

**Test đại diện:** [DashboardPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/admin/DashboardPostgresIntegrationTest.java), [dashboard-api.test.ts](../../frontend/src/test/dashboard-api.test.ts), [dashboard-ui.test.tsx](../../frontend/src/test/dashboard-ui.test.tsx).

<a id="uc33"></a>

### UC33 — Báo cáo hiệu quả hiển thị gợi ý

- **Actor:** Admin.
- **Trigger/mục tiêu:** Báo cáo hiệu quả hiển thị gợi ý.
- **Tiền điều kiện:** ROLE_ADMIN, period/placement/pool/min sample hợp lệ.

**Luồng chính**

1. Đọc live impression cohort và clicked impressions theo asOf.
2. Tính weighted CTR, placement/Top và coverage audience/version snapshot.
3. UI giữ samples và phân biệt không dữ liệu với lỗi.

**Ngoại lệ/luồng thay thế**

- Test/legacy/guest/admin không được trộn vào số live.
- CTR từ vài mẫu không chứng minh causal uplift hoặc đổi scoring weights.

**Hậu điều kiện:** Metrics chỉ đọc, không ghi event scoring để làm đẹp kết quả.

**Source:** [AdminRecommendationsPage.tsx](../../frontend/src/pages/AdminRecommendationsPage.tsx), [RecommendationMetricsService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/RecommendationMetricsService.java).

**Test đại diện:** [TelemetryPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/TelemetryPostgresIntegrationTest.java), [admin-recommendations.test.tsx](../../frontend/src/test/admin-recommendations.test.tsx).

<a id="uc34"></a>

### UC34 — Notification API và gửi email

- **Actor:** Customer/API client; System consumer.
- **Trigger/mục tiêu:** Notification API và gửi email.
- **Tiền điều kiện:** API authenticated/owned; consumer event theo contract.

**Luồng chính**

1. API lấy danh sách/unread hoặc mark read; service có cache unread.
2. Consumer chuyển event order/payment/review thành notification/email đúng điều kiện.
3. Producer sau commit và worker retry/DLX theo cấu hình.

**Ngoại lệ/luồng thay thế**

- Không đọc notification người khác.
- Mail/broker lỗi có giới hạn retry; không có outbox tổng quát hoặc notification center UI mới.

**Hậu điều kiện:** Notification/email theo event; API-only không được vẽ thành màn hình đã triển khai.

**Source:** [NotificationController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/notification/controller/NotificationController.java), [NotificationService.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/notification/service/NotificationService.java), [EmailConsumer.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/notification/consumer/EmailConsumer.java).

**Test đại diện:** [NotificationControllerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/notification/controller/NotificationControllerTest.java), [NotificationServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/notification/service/NotificationServiceTest.java), [EmailConsumerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/notification/consumer/EmailConsumerTest.java).

<a id="uc35"></a>

### UC35 — Tác vụ nền và freshness

- **Actor:** System/operator qua cấu hình.
- **Trigger/mục tiêu:** Tác vụ nền và freshness.
- **Tiền điều kiện:** Cờ tương ứng bật; state/time/lease đủ điều kiện.

**Luồng chính**

1. Batch6h/trending10phút khi scheduler enabled; freshness theo behavior khi flag riêng enabled.
2. RAM sweeper60s giải phóng pending khi threshold/cooldown/lastDirtyAt hợp lệ.
3. Order expiration và cleanup unverified chạy theo job riêng; system PURCHASE/REVIEW after-commit idempotent.

**Ngoại lệ/luồng thay thế**

- Computing/lock busy giữ pending; worker lỗi phục hồi counters.
- Restart mất RAM state; không scan toàn DB từ sweeper; default scheduler/freshness false.

**Hậu điều kiện:** Dữ liệu/cache cập nhật theo từng job, không SLA đúng60s hoặc workflow UI tự có.

**Source:** [UserFreshnessTracker.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/UserFreshnessTracker.java), [RecommendationPrecomputeCoordinator.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/RecommendationPrecomputeCoordinator.java), [application.yml](../../backend/src/main/resources/application.yml).

**Test đại diện:** [UserFreshnessTrackerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/UserFreshnessTrackerTest.java), [OrderExpirationPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/service/OrderExpirationPostgresIntegrationTest.java), [UnverifiedAccountCleanupTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/auth/service/UnverifiedAccountCleanupTest.java).


## Giới hạn toàn danh mục

Không có partial return, provider refund tự động, carrier thật, admin cấp role động,2FA, realtime push hay ML/A-B test. Return APPROVED không đồng nghĩa đã chuyển tiền. Notification/badge REQUESTED không phải unread cá nhân. Các sơ đồ actor được giữ ở [use-case](../diagrams/use-case/README.md); các UC này bổ sung mô tả chứ không tạo màn hình/API mới.

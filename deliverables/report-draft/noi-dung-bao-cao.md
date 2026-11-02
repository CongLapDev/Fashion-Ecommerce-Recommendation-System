# CHƯƠNG 1: CƠ SỞ LÝ THUYẾT

## 1.1. Tổng quan đề tài

### 1.1.1. Lý do chọn đề tài

Hoạt động kinh doanh thời trang trực tuyến đòi hỏi sự phối hợp giữa trưng bày sản phẩm, quản lý biến thể, tồn kho, tiếp nhận đơn hàng và chăm sóc sau bán. Cùng một sản phẩm có thể có nhiều màu sắc và kích cỡ, mỗi biến thể có mã SKU, giá bán và số lượng khả dụng riêng. Vì vậy, một website bán hàng cần bảo đảm rằng lựa chọn khách hàng nhìn thấy trên giao diện tương ứng với dữ liệu được kiểm tra khi đặt đơn, thay vì chỉ cung cấp một danh mục sản phẩm tĩnh.

Bên cạnh nghiệp vụ mua hàng, số lượng sản phẩm và khác biệt về sở thích có thể làm tăng thời gian tìm kiếm. Danh sách bán chạy chung hỗ trợ người mới truy cập nhưng chưa phản ánh đầy đủ mối quan tâm của từng khách hàng. Việc khai thác lịch sử xem, thêm giỏ, yêu thích, mua hàng và đánh giá để gợi ý sản phẩm là một hướng bổ sung phù hợp với bài toán này. Tuy nhiên, gợi ý cần gắn với tính hợp lệ của hàng hóa: sản phẩm phải còn được kinh doanh và thỏa điều kiện phục vụ, chứ không chỉ có điểm xếp hạng cao.

Từ các yêu cầu trên, đề tài xây dựng website HCL Fashion E-Commerce với chức năng thương mại điện tử và module cá nhân hóa sản phẩm có thể giải thích. Hệ thống đồng thời cung cấp công cụ quản trị đơn hàng, hoàn hàng, người dùng và báo cáo. Đề tài tạo điều kiện vận dụng kiến thức phát triển web, thiết kế cơ sở dữ liệu, giao dịch đồng thời, bảo mật và kiểm thử vào một sản phẩm có luồng nghiệp vụ xuyên suốt.

Việc lựa chọn đề tài xuất phát từ yêu cầu kỹ thuật và quá trình xây dựng sản phẩm. Báo cáo không sử dụng các số liệu khảo sát thị trường hoặc mức tăng doanh thu chưa được thu thập để làm căn cứ cho kết luận.

### 1.1.2. Mục tiêu nghiên cứu

Mục tiêu tổng quát là xây dựng website thương mại điện tử thời trang có thể vận hành một quy trình mua hàng và quản trị cơ bản, đồng thời cung cấp gợi ý dựa trên hành vi và ngữ cảnh truy cập. Các mục tiêu cụ thể gồm:

- Xây dựng chức năng đăng ký, xác minh email, đăng nhập, khôi phục mật khẩu và quản lý thông tin khách hàng.
- Tổ chức danh mục sản phẩm theo thương hiệu, danh mục, biến thể, hình ảnh, giá bán và tồn kho; hỗ trợ tìm kiếm, lọc và xem chi tiết.
- Thực hiện giỏ hàng, mã giảm giá, checkout, thanh toán COD hoặc ZaloPay, theo dõi đơn và xử lý trạng thái hợp lệ.
- Bổ sung đánh giá sản phẩm, yêu cầu hoàn toàn đơn trong thời hạn quy định, hoàn kho và hoàn lượt sử dụng coupon đúng nghiệp vụ.
- Xây dựng module gợi ý hai tầng theo trọng số nhiều tín hiệu, kết hợp sở thích dài hạn với ngữ cảnh phiên mà không yêu cầu huấn luyện mô hình học máy.
- Cung cấp giao diện quản trị và báo cáo; kiểm thử các trường hợp bình thường, biên, lỗi, đồng thời và rollback.

Kết quả được đánh giá theo mức độ hiện thực chức năng, tính nhất quán dữ liệu, hành vi giao diện và bằng chứng kiểm thử. Hiệu quả kinh doanh của gợi ý là hướng cần thực nghiệm riêng, không suy ra trực tiếp từ việc hệ thống hoạt động đúng.

### 1.1.3. Phạm vi nghiên cứu

Phạm vi nghiệp vụ là một cửa hàng thời trang trực tuyến với ba nhóm sử dụng: khách vãng lai, khách hàng đã có tài khoản và quản trị viên. Sản phẩm gồm thông tin chung và các biến thể bán được. Hoàn hàng được thực hiện cho toàn bộ đơn đã giao và đã thanh toán, khách gửi yêu cầu trong bảy ngày kể từ lần giao đầu tiên; admin liên hệ và kiểm tra ngoài hệ thống trước khi quyết định.

Phạm vi kỹ thuật gồm backend Java21/Spring Boot, frontend React/TypeScript/Vite, PostgreSQL, Redis, RabbitMQ và các tích hợp Google Identity Services, Cloudinary, SMTP, ZaloPay sandbox. Kiến trúc backend là modular monolith, tức một ứng dụng triển khai chung nhưng tổ chức theo module nghiệp vụ.

Đề tài không xây dựng sàn nhiều nhà bán, tích hợp hãng vận chuyển thực tế, hoàn hàng từng phần, chuyển tiền hoàn tự động, mô hình học sâu, vector database hoặc thử nghiệm A/B trên người dùng thực. Các tệp cấu hình triển khai được chuẩn bị không đồng nghĩa môi trường production đã được nghiệm thu.

### 1.1.4. Đối tượng nghiên cứu

Đối tượng nghiên cứu gồm quy trình mua bán thời trang trực tuyến; mô hình dữ liệu tài khoản, sản phẩm, biến thể, tồn kho, đơn hàng và thanh toán; phương pháp kiểm soát đồng thời; cơ chế xác thực và phân quyền; thuật toán chấm điểm sản phẩm; phương pháp đo tương tác và kiểm thử phần mềm.

Đối tượng sử dụng là khách hàng có nhu cầu tìm và mua sản phẩm, cùng người quản trị cần xử lý danh mục, đơn hàng, tài khoản và báo cáo. Mô tả này xác định vai trò nghiệp vụ của phần mềm, không thay cho một nghiên cứu người dùng có mẫu khảo sát đại diện.

### 1.1.5. Bố cục đề tài

Báo cáo gồm ba chương. Chương1 trình bày tổng quan, mục tiêu, phạm vi và cơ sở công nghệ, thuật toán. Chương2 phân tích yêu cầu, xác định tác nhân, xây dựng các biểu đồ nghiệp vụ, thiết kế cơ sở dữ liệu và module cá nhân hóa. Chương3 trình bày môi trường cài đặt, cấu trúc dự án, giao diện và kiểm thử. Phần cuối nêu kết quả, hạn chế, hướng phát triển và tài liệu tham khảo.

## 1.2. Cơ sở lý thuyết

### 1.2.1. Kiến trúc web và modular monolith

Ứng dụng sử dụng mô hình frontend gọi REST API của backend. Frontend đảm nhiệm hiển thị và tương tác; backend kiểm tra quyền, điều kiện nghiệp vụ và truy cập dữ liệu. Trong modular monolith, các nhóm chức năng được chia module nhưng vẫn đóng gói trong một ứng dụng. Cách tổ chức này giảm chi phí vận hành so với tách nhiều dịch vụ, đồng thời thuận lợi khi cần giao dịch chung giữa đơn hàng, kho và coupon. Ranh giới module được thể hiện qua facade và read port; một số phụ thuộc hiện tại vẫn cần tiếp tục chuẩn hóa.

### 1.2.2. Công nghệ phát triển

Spring Boot hỗ trợ cấu hình và chạy ứng dụng Java độc lập, kết hợp Spring MVC cho API, Spring Security cho xác thực/phân quyền và Spring Data JPA cho truy cập dữ liệu [1]. Trong dự án, backend là nơi kiểm tra cuối cùng đối với giá, tồn kho, trạng thái đơn và quyền sở hữu tài nguyên.

React tổ chức giao diện thành các component có dữ liệu và trạng thái [2]. Dự án dùng React18, TypeScript để mô tả kiểu dữ liệu, Vite để phát triển và build, Tailwind/CSS cho thiết kế, Recharts để thể hiện báo cáo. Phiên bản công nghệ của dự án lấy từ pom.xml và lockfile, không lấy theo phiên bản mới nhất của trang tài liệu.

PostgreSQL lưu trữ dữ liệu bền vững và hỗ trợ transaction, khóa dòng, ràng buộc khóa ngoại, duy nhất [3]. Redis giữ cache và ngữ cảnh ngắn hạn có TTL; RabbitMQ chuyển một số sự kiện sau commit. Flyway quản lý thay đổi schema theo phiên bản. Docker Compose phục vụ tổ chức các thành phần hạ tầng trong môi trường phát triển.

### 1.2.3. Xác thực, phân quyền và tính nhất quán

JWT là định dạng biểu diễn các claim dùng trong trao đổi thông tin xác thực [4]. Hệ thống sử dụng access JWT và refresh token riêng; refresh token được lưu dạng hash ở server. Phân quyền và ownership phải được kiểm tại backend. Khi ban tài khoản, securityVersion tăng để phiên cũ bị từ chối; việc unban không phục hồi phiên đó.

Transaction bảo đảm các thay đổi liên quan trong cùng cơ sở dữ liệu được commit hoặc rollback theo đơn vị đã xác định. Khóa bi quan được dùng khi cần đọc và cập nhật tài nguyên cạnh tranh; version hỗ trợ phát hiện dữ liệu đã thay đổi. Idempotency và receipt giúp tránh lặp tác động khi request được gửi lại. Những cơ chế này không tự tạo giao dịch nguyên tử xuyên qua dịch vụ HTTP, SMTP hoặc Cloudinary.

### 1.2.4. Gợi ý theo trọng số và kiến trúc hai tầng

Module cá nhân hóa dùng tổng có trọng số của năm tín hiệu: danh mục, thương hiệu, tương tác, độ phổ biến và đánh giá. Tín hiệu hành vi được giảm ảnh hưởng theo thời gian; mức giá phù hợp là hệ số điều chỉnh. Tầng tính trước tạo hồ sơ và tập ứng viên; tầng trực tuyến lọc, bổ sung ngữ cảnh phiên và chọn danh sách cuối. Đây là thuật toán dựa trên quy tắc và dữ liệu hành vi có thể giải thích, không phải mô hình lọc cộng tác hoặc học sâu đã huấn luyện.

Chất lượng chức năng, tốc độ phục vụ, chất lượng thứ tự và hiệu quả kinh doanh là các khía cạnh khác nhau. Precision/Recall/NDCG cần dữ liệu đánh giá và baseline; CTR mô tả tương tác quan sát. Báo cáo chỉ khẳng định những phần có bằng chứng, đồng thời trình bày hướng đánh giá bổ sung ở Chương3.

## 1.3. Tổng kết chương

Chương1 xác định bài toán website thời trang có module cá nhân hóa, phạm vi chức năng và nền tảng kỹ thuật. Kiến trúc modular monolith phù hợp với quy mô phát triển và yêu cầu transaction của đồ án. Các khái niệm xác thực, kiểm soát đồng thời, cache và chấm điểm gợi ý là cơ sở cho phần phân tích thiết kế tiếp theo.

# CHƯƠNG 2: PHÂN TÍCH THIẾT KẾ HỆ THỐNG

## 2.1. Phân tích yêu cầu của hệ thống

### 2.1.1. Yêu cầu về chức năng

Hệ thống cần hỗ trợ đầy đủ chuỗi khám phá sản phẩm, lựa chọn biến thể, thêm giỏ, đặt đơn, thanh toán, theo dõi và xử lý sau bán. Yêu cầu được nhóm theo mục tiêu người sử dụng để tránh đồng nhất một endpoint kỹ thuật với một chức năng nghiệp vụ độc lập. Danh mục chi tiết trong tài liệu dự án có35 use case và ma trận truy vết tương ứng [10].

| Nhóm chức năng | Nội dung chính | Quy tắc cần bảo đảm |
|---|---|---|
| Tài khoản | Đăng ký, email, đăng nhập thường/Google, refresh, reset, hồ sơ, địa chỉ | Không tin role do client tự khai; tài nguyên phải thuộc principal |
| Danh mục | Tìm/lọc, PDP, ảnh, màu/size, thương hiệu và tag | Biến thể, giá và trạng thái hợp lệ khi mua |
| Giỏ và yêu thích | Giỏ Guest local, giỏ Customer, merge, wishlist | Giỏ không giữ kho; merge lỗi không được rollback đăng nhập đã thành công |
| Đặt đơn và thanh toán | Địa chỉ, ship, coupon, COD/ZaloPay, lịch sử và hủy | Snapshot giao dịch; kiểm lại giá/kho/quota tại checkout |
| Kho và khuyến mãi | Quantity/reserved, giữ/nhả/consume, coupon usage | Không oversell; quota an toàn khi nhiều request đồng thời |
| Sau bán | Review moderation, request return, approve/reject | Return không đồng nghĩa hoàn tiền tự động |
| Gợi ý | Hồ sơ sở thích, candidate, session, fallback, recompute | Không đề xuất hàng không hợp lệ; telemetry tách scoring |
| Quản trị | Catalog, workbench đơn, user ban/restore, KPI/CSV/CTR | Role, business guard, reason/version và feedback lỗi |

Một sản phẩm có thể có nhiều biến thể; mỗi biến thể là đơn vị quản lý bán hàng và tồn kho. Việc thêm vào giỏ không tạo reservation. Ở checkout, backend đọc lại dữ liệu hiện tại, xác nhận địa chỉ thuộc khách, kiểm coupon, khóa các dòng kho liên quan và tạo snapshot cho đơn. Số lượng khả dụng được tính bằng quantity trừ reservedQuantity.

Với đơn COD, thanh toán được ghi nhận khi admin xác nhận giao hàng và thu tiền theo luồng. Với ZaloPay, browser return không tự quyết định đơn đã thanh toán; backend kiểm tra kết quả theo contract và trạng thái hiện hành. Thanh toán thành công không phải thời điểm consume tồn vật lý của luồng này; bước DELIVERED mới consume quantity và reservation.

Hoàn hàng áp dụng cho toàn bộ đơn DELIVERED hoặc COMPLETED, paymentStatus=PAID, thuộc khách và chưa có yêu cầu hoàn. Thời gian từ lần DELIVERED đầu tiên đến lúc gửi không vượt7×24giờ. Admin liên hệ, nhận và kiểm hàng ngoài hệ thống; approve chuyển Return sang APPROVED, Order sang RETURNED, cộng quantity, giữ reservedQuantity và hoàn một lượt coupon nếu có. PaymentStatus vẫn PAID. Reject bắt buộc lý do và không đổi đơn/kho/coupon.

Ngoài chức năng, hệ thống cần có phân trang, thông báo lỗi rõ ràng, bảo vệ dữ liệu nhạy cảm, khả năng kiểm thử và khả năng theo dõi lỗi. Đây là yêu cầu thiết kế; việc đáp ứng tải production hoặc chuẩn tiếp cận toàn diện còn cần phép đo riêng.

### 2.1.2. Yêu cầu về giao diện

Giao diện khách hàng hướng đến việc tìm sản phẩm, hiểu lựa chọn và hoàn tất thao tác với ít bước không cần thiết. Thông tin màu được thể hiện bằng ảnh đại diện kết hợp tên; kích cỡ có thứ tự và trạng thái chọn rõ. Ảnh chính có chức năng xem lớn; mô tả dài được thu gọn, cho phép mở rộng theo nhu cầu. Giá, số lượng và phản hồi thêm giỏ phải dễ nhận biết.

Giao diện quản trị tổ chức theo sidebar và nhóm nghiệp vụ. Danh sách có tìm kiếm, lọc, phân trang, trạng thái loading/empty/error. Workbench đơn hàng hỗ trợ hành động tiếp theo ngay trên dòng và drawer chi tiết để hạn chế chuyển trang. Các thao tác quan trọng như giao COD, ban hoặc approve return cần xác nhận hoặc lý do phù hợp.

| Thành phần | Yêu cầu giao diện | Hành vi khi có lỗi |
|---|---|---|
| Form | Label, field bắt buộc, thông báo gần input | Giữ dữ liệu đã nhập, không giả thành công |
| Bảng | Cột rõ nghĩa, filter và phân trang | Phân biệt không có dữ liệu với API thất bại |
| Hành động nhạy cảm | Dialog có ngữ cảnh và xác nhận |409 yêu cầu đọc lại, không ghi đè mù |
| Tạo sản phẩm | Basic, ảnh, màu, size/SKU trên cùng trang | Giữ checkpoint đã xác nhận nếu lưu nhiều bước lỗi |
| Báo cáo | Legend có mẫu cột/đường, đơn vị rõ, tooltip | Dữ liệu cũ phải được báo; export theo window/asOf hợp lệ |
| Responsive | Bố cục co giãn, bảng có vùng cuộn phù hợp | Không làm mất action quan trọng trên màn nhỏ |

Ẩn nút trên giao diện không thay kiểm tra quyền backend. Tương tự, việc client chặn trùng màu/size hoặc thiếu ảnh chỉ cải thiện trải nghiệm; không được mô tả thành ràng buộc cơ sở dữ liệu mới nếu backend chưa có chính sách tương ứng.

## 2.2. Thiết kế hệ thống

### 2.2.1. Xác định tác nhân và chức năng tác nhân

| Tác nhân | Vai trò | Chức năng tiêu biểu |
|---|---|---|
| Guest | Khách chưa đăng nhập | Xem/tìm sản phẩm, PDP, giỏ local, đăng ký/đăng nhập, gợi ý fallback/ngữ cảnh |
| Customer | Tài khoản sử dụng dịch vụ mua hàng | Hồ sơ, địa chỉ, wishlist, checkout, đơn, review và request return |
| Admin | Người quản trị cửa hàng | Catalog, kho, coupon, đơn, hoàn hàng, review, user và báo cáo |
| Provider | Hệ thống bên ngoài | Google xác minh danh tính; ZaloPay thanh toán; Cloudinary ảnh; SMTP gửi thư |
| System | Tác vụ tự động theo cấu hình | Expiry, consumer sự kiện, batch/freshness và cleanup theo phạm vi |

PostgreSQL, Redis và RabbitMQ là thành phần hạ tầng, không phải người sử dụng nghiệp vụ. Admin là vai trò vận hành một cửa hàng; hệ thống hiện không có tài khoản nhà bán độc lập hay chức năng marketplace nhiều người bán.

![Hình 2.1. Bối cảnh hệ thống và các tích hợp ngoài](assets/01-system-context.png)

Frontend React giao tiếp với một backend Spring Boot. Backend phân chia thành các module Auth, User, Catalog, Cart, Wishlist, Inventory, Promotion, Order, Payment, Review, Recommendation và Notification; có thêm lớp tổng hợp Admin và phần Shared. PostgreSQL là nguồn dữ liệu bền vững; Redis và RabbitMQ không được dùng để thay thế transaction của đơn hàng.

Mục tiêu kiến trúc là trao đổi qua contract, facade/read port. Hiện source vẫn có nợ phụ thuộc Auth↔User và Order đọc AddressRepository. Báo cáo ghi nhận giới hạn này thay vì mô tả kiến trúc lý tưởng như thể đã hoàn toàn đạt.

### 2.2.2. Biểu đồ Use case

Biểu đồ use case thể hiện các mục tiêu tương tác giữa tác nhân và hệ thống. Ba nhóm hình dưới đây phân tách Guest, Customer và Admin để giảm chồng chéo. Những thao tác nền hoặc helper API không tự được xem là một màn hình người dùng.

![Hình 2.2. Các use case của khách vãng lai](assets/02-guest-use-cases.png)

Guest có thể xem danh mục, tìm kiếm và thêm giỏ local. Khi chuyển sang wishlist hoặc checkout, hệ thống yêu cầu đăng nhập. Dữ liệu giỏ và sự kiện Guest có cơ chế merge riêng; lỗi merge không được làm khách hiểu sai rằng thông tin đăng nhập đã bị từ chối.

![Hình 2.3. Các use case của khách hàng](assets/03-customer-use-cases.png)

Customer thao tác trên dữ liệu thuộc tài khoản mình. Các điều kiện tạo review, hủy đơn và hoàn hàng được quyết định ở backend theo đơn và trạng thái thực tế. Không sử dụng việc biết UUID làm bằng chứng có quyền truy cập.

![Hình 2.4. Các use case quản trị cửa hàng, bản rút gọn](assets/report-admin-usecases.png)

Admin sử dụng danh sách và chi tiết để xử lý nghiệp vụ. Recompute hiện áp dụng cho một user ở trang chi tiết; không có nút batch toàn bộ tự suy ra từ sơ đồ. Notification đã có API nhưng chưa có trang trung tâm thông báo Customer riêng trong route hiện hành.

Đặc tả tiêu biểu: Checkout có tiền điều kiện Customer đăng nhập và giỏ hợp lệ. Luồng chính gồm chọn địa chỉ, phương thức, ship/coupon; backend khóa và kiểm lại, tạo đơn/snapshot/reservation; sau đó tạo payment nếu cần. Các ngoại lệ gồm hết hàng, coupon không hợp lệ, địa chỉ sai ownership và provider lỗi. Hậu điều kiện là đơn hợp lệ hoặc các thay đổi được rollback/bù theo đúng ranh giới transaction, không tồn tại giả định một transaction ACID xuyên provider.

Đặc tả return có tiền điều kiện sở hữu đơn đã giao/đã trả tiền và trong hạn. Khách gửi lý do, hệ thống tạo một hồ sơ REQUESTED. Admin quyết định approve/reject sau kiểm tra thực tế; approve thực hiện cùng transaction với kho/coupon. Request trùng trả cùng hồ sơ theo guard, còn hai quyết định đối nghịch phải xử lý conflict.

### 2.2.3. Biểu đồ hoạt động

Biểu đồ hoạt động dùng để mô tả các nhánh quyết định theo nghiệp vụ. Trong khôi phục tài khoản, token hết hạn hoặc không dùng được phải dẫn tới hướng xử lý rõ ràng. Giao diện phản hồi không được tiết lộ tùy tiện tài khoản có tồn tại.

![Hình 2.5. Hoạt động khôi phục tài khoản](assets/08-account-recovery.png)

Đối với đơn hàng, các trạng thái chính theo thứ tự PENDING→CONFIRMED→PROCESSING→SHIPPED→DELIVERED→COMPLETED. Khách chỉ hủy trong các trạng thái được phép. RETURNED đi qua workflow return, không qua generic status update. COMPLETED hiện là thao tác theo contract, chưa tự hoàn thành theo lịch.

![Hình 2.6. Hoạt động gửi và xử lý yêu cầu hoàn hàng](assets/03-simple-order-return.png)

Ở nhánh approve, toàn bộ cập nhật phải cùng thành công. Nếu bước hoàn coupon lỗi sau khi kho đã được cập nhật trong transaction, thay đổi kho cũng rollback. Ở nhánh reject, chỉ hồ sơ return thay đổi, lý do phải được lưu để Customer đọc lại.

Thời hạn bảy ngày được kiểm tại lúc khách gửi request, không bắt admin phải quyết định xong trong cùng thời hạn đó. Hệ thống dùng lần DELIVERED đầu tiên trong history để tránh việc updatedAt hoặc một lần chỉnh trạng thái làm sai mốc tính.

### 2.2.4. Biểu đồ trình tự

Biểu đồ trình tự mô tả sự trao đổi giữa frontend, service, dữ liệu và provider theo thời gian. Hình đăng nhập/refresh tập trung vào việc khóa user, đọc lại refresh token, thu hồi token cũ và phát hành cặp token mới.

![Hình 2.7. Trình tự refresh token và kiểm tra phiên](assets/17-refresh-token-rotation.png)

Refresh token được hash để tra cứu, sau đó User bị khóa và token được đọc lại nhằm tránh sử dụng dữ liệu trước khóa. JWT mới mang securityVersion hiện tại. Ban tài khoản vừa tăng version vừa thu hồi refresh; restore không giảm version. Riêng reset/change password hiện chỉ thu hồi refresh, nên access JWT cũ có thể còn dùng đến hết hạn nếu không có điều kiện khác chặn.

![Hình 2.8. Trình tự checkout và khởi tạo thanh toán, bản rút gọn](assets/report-checkout-sequence.png)

OrderCheckoutTransaction tạo core order cùng snapshot, reserve và consume coupon, rồi commit trước bước khởi tạo provider. PaymentCreationService có các transaction attempt riêng; một đoạn requestProvider vẫn gọi gateway khi đang giữ Order lock. Khi lỗi tạo payment, compensation là transaction bù, không phải rollback transaction core đã commit.

![Hình 2.9. Trình tự approve/reject yêu cầu hoàn hàng, bản rút gọn](assets/report-return-sequence.png)

Thứ tự khóa của approve là Order→Return→Inventory theo variantId tăng dần→Coupon. Receipt của inventory và coupon được ghi trong transaction để chống hoàn lặp. Version giúp phát hiện quyết định cũ; cùng thao tác terminal có thể idempotent theo payload, còn thao tác đối nghịch hoặc phiên bản không phù hợp trả409.

Sự kiện RabbitMQ được đăng ký gửi sau commit nhằm tránh phát sự kiện của transaction rollback. Tuy nhiên, afterCommit chưa là outbox bền vững; process có thể lỗi hoặc publish hết retry mà DB đã commit. Email và notification cũng chưa có inbox chống mọi duplicate. Đây là giới hạn độ tin cậy cần phân biệt với receipt return.

### 2.2.5. Thiết kế cơ sở dữ liệu

Theo metadata schema đã đối chiếu ngày22/10/2026, hệ thống có36 bảng nghiệp vụ,295 cột và6 view ở mốc V22, không tính flyway_schema_history. Đợt soạn báo cáo này không query lại DB. PostgreSQL lưu dữ liệu gốc; view là projection báo cáo, Redis giữ bản dẫn xuất hoặc ngữ cảnh ngắn hạn.

| Nhóm dữ liệu | Các bảng |
|---|---|
| User/Auth | users; roles; user_roles; refresh_tokens; email_verification_tokens; password_reset_tokens; addresses; security_audit_logs; user_status_history |
| Catalog | categories; brands; products; product_variants; product_images; tags; product_tags |
| Inventory | inventory; inventory_return_receipts |
| Cart/Wishlist | carts; cart_items; wishlist_items |
| Promotion | coupons; coupon_categories; coupon_return_receipts |
| Order/Payment | orders; order_items; order_status_history; order_daily_counters; order_returns; payment_transactions |
| Review | reviews |
| Behavior/Recommendation | user_events; user_preference_snapshots; recommendation_logs; recommendation_telemetry |
| Notification | notifications |

![Hình 2.10. Quan hệ dữ liệu commerce cốt lõi, rút gọn từ schema V22](assets/report-core-erd.png)

Hình2.10 chỉ thể hiện quan hệ và thuộc tính tiêu biểu để đọc trong phần chính. Một User có nhiều Order; một Order có nhiều OrderItem; một Product có nhiều ProductVariant. Inventory gắn với variant; Order có tối đa một OrderReturn và tối đa một PaymentTransaction theo ràng buộc hiện hành. Các quan hệ có điều kiện nghiệp vụ được kiểm thêm ở service, không chỉ dựa trên cardinality.

| Bảng/nhóm | Thuộc tính hoặc ràng buộc đáng chú ý | Ý nghĩa thiết kế |
|---|---|---|
| users | status, security_version, status_before_ban | Phân biệt kích hoạt/ban; unban giữ trạng thái trước ban và không khôi phục phiên cũ |
| product_variants | product_id, sku, color, size, color_hex, image_id | Đơn vị bán và kho; frontend nhóm theo màu nhưng chưa có bảng Color độc lập |
| orders/order_items | Trạng thái đơn/thanh toán, giá và địa chỉ/category/net snapshot | Bảo toàn lịch sử dù dữ liệu Catalog hoặc địa chỉ hiện tại thay đổi |
| inventory | variant_id duy nhất; quantity, reserved_quantity, version | Available=quantity−reserved; update không được làm quantity thấp hơn reserved |
| order_returns | order_id duy nhất; status, reason, version, thời điểm/người quyết định | Một hồ sơ cho toàn đơn, quyết định có dấu vết |
| Return receipts | return_id và thông tin owner tương ứng | Chống cộng kho/hoàn coupon hai lần khi retry |
| coupons | Quota, used_count, thời hạn, active và điều kiện | Consume trong khóa, preview không giữ lượt dùng |
| recommendation_telemetry | Context render/product/user/placement và impression/click | Đo hiển thị hợp lệ, tách khỏi event dùng scoring |

Flyway quản lý schema V1–V22; migration đã áp dụng không được sửa để làm khớp bản báo cáo. Các cột mới hoặc chính sách mới trong tương lai phải có migration tiếp theo. Dictionary đầy đủ và ERD vật lý được giữ trong tài liệu dự án, có thể đưa vào phụ lục khi hoàn thiện luận văn.

Snapshot đơn hàng là lựa chọn quan trọng: đơn phải phản ánh giá, tên biến thể và địa chỉ tại checkout. Nếu hiển thị bằng dữ liệu hiện tại của Catalog rồi gọi đó là lịch sử, việc sửa sản phẩm có thể thay đổi nghĩa giao dịch cũ. Đối với báo cáo, khoản hàng trả được phân kỳ theo lúc approve, trong khi sale gốc giữ ở kỳ giao tương ứng.

### 2.2.6. Xây dựng module cá nhân hóa

Module cá nhân hóa được thiết kế thành hai tầng để hạn chế lượng tính toán trong mỗi request. Tầng1 tổng hợp lịch sử, tạo hồ sơ sở thích và chấm tập ứng viên. Tầng2 đọc candidate/cache, áp dụng điều kiện hợp lệ, ngữ cảnh phiên và đa dạng để trả danh sách cuối. Module đọc dữ liệu liên module qua read port thay vì inject repository Catalog/Order/Inventory trực tiếp.

![Hình 2.11. Pipeline cá nhân hóa hai tầng, tóm tắt từ source](assets/report-recommendation-two-tier.png)

Tầng1 sử dụng năm loại event. VIEW_PRODUCT có trọng số1, ADD_TO_CART3, ADD_TO_WISHLIST4, REVIEW5 và PURCHASE6. Trọng số dài hạn được nhân với exp(−0,01×ageDays). PURCHASE có lượng đóng góp theo số lượng được chặn ởmin(quantity,3). Cùng một lần tính sử dụng cùng evaluationTime để kết quả không thay đổi do đọc đồng hồ nhiều lần.

Snapshot lưu điểm theo danh mục/thương hiệu và thông tin mức giá từ các hành vi phù hợp. Giá quan sát lấy từ ADD_TO_CART, ADD_TO_WISHLIST và PURCHASE, không dùng VIEW để suy trực tiếp khả năng chi trả. Khi chưa đủ ba quan sát giá, hệ số giá trung tính. P25/P75 được dùng để xác định khoảng giá ưu tiên.

Điểm cơ sở trước điều chỉnh được tính:

Score(u,p) = 0,30×CategoryMatch + 0,20×BrandMatch + 0,20×Interaction + 0,15×Popularity + 0,15×Rating.

BaseScore = Score × PriceMatchMultiplier × RecentContextBoost.

Năm tín hiệu được chuẩn hóa trong[0,1]. Category/brand dựa trên mức sở thích tương đối; interaction dựa lịch sử hợp lệ và mẫu số không phụ thuộc pool; popularity dùng biến đổi log để giảm chênh lệch quá lớn. Rating dùng weighted rating với m=5 để giảm việc vài đánh giá tạo ưu thế không ổn định. Price multiplier có thể1,2 trong khoảng giá ưu tiên,1,0 trung tính hoặc0,8 khi lệch nhiều theo quy tắc.

Ví dụ minh họa, không phải số đo thực nghiệm: với năm tín hiệu lần lượt0,8;0,5;0,6;0,4;0,9, tổng có trọng số bằng0,655. Nếu hệ số giá1,2 và recentContextBoost1,0 thì BaseScore=0,786. Giá trị này dùng so sánh theo pipeline, không phải xác suất khách mua hàng.

Candidate cache cá nhân chứa tối đa150 phần tử, TTL7giờ; trending có TTL15phút. Tầng trực tuyến lọc hàng không ACTIVE, không thỏa tồn và các điều kiện loại trừ, rồi bổ sung session context. Redis giữ tối đa20 cặp product/event của phiên trong2giờ. Gợi ý tại PDP có thể lấy thêm tối đa40 món context, merge không ghi đè record cũ và trộn nhóm bổ sung theo tỷ lệ1:2; không biến phần retrieval bổ sung thành tín hiệu thứ sáu của hybrid.

Khi cache miss, serving trả trending/fallback phù hợp thay vì đồng bộ tính toàn bộ hồ sơ. Coordinator có cơ chế single-flight và lease60giây để giảm compute trùng; lease này chưa có fencing/renewal đầy đủ. Admin có nút tính lại cho từng user. Scheduler batch mặc định6giờ nhưng disabled trong base; freshness cũng disabled. Khi bật, cooldown và sweeper RAM60giây coalesce pending signal, không scan toàn bộ DB trong sweeper và không bảo đảm job hoàn tất trong60giây.

Module đo lường được tách khỏi scoring. Impression cần ảnh sẵn sàng, tab visible và card nằm ít nhất50% trong viewport liên tục1giây; fast-click tạo implicit impression. Server ký context telemetry và kiểm user/render/product/expiry, kết hợp idempotency. Impression/click không tự ghi thêm user_events để làm tăng điểm sở thích.

Đối với cold start hoặc ít lịch sử, hệ thống dùng trending và context thay vì gán hồ sơ giả. Khi trả kết quả, API vẫn phải áp dụng điều kiện Catalog/Inventory. Cá nhân hóa không được ưu tiên hơn tính đúng nghiệp vụ mua hàng.

## 2.3. Tổng kết chương

Chương2 đã phân nhóm yêu cầu, xác định tác nhân và trình bày các mô hình tương tác, hoạt động, trình tự, dữ liệu và cá nhân hóa. Những quyết định chính gồm lưu snapshot giao dịch, reserve/consume đúng thời điểm, kiểm soát retry bằng guard/receipt, tách return khỏi chuyển tiền và tách compute gợi ý khỏi phục vụ trực tuyến. Các giới hạn kiến trúc được ghi rõ làm cơ sở triển khai và đánh giá.

# CHƯƠNG 3: TRIỂN KHAI VÀ KIỂM THỬ

## 3.1. Môi trường cài đặt

Hệ thống phát triển trên Windows/PowerShell, backend chạy bằng Java và Maven, frontend bằng Node.js và Vite. Docker Compose cung cấp PostgreSQL, Redis, RabbitMQ; backend và frontend chạy riêng trong môi trường local. Các phiên bản dưới đây lấy theo source/config hiện hành, không phải kết quả đo lại cấu hình máy trong lần soạn báo cáo.

| Thành phần | Công nghệ/phiên bản trong dự án | Vai trò |
|---|---|---|
| Backend | Java21; Spring Boot3.5.16; Maven Wrapper | REST API, security, transaction và nghiệp vụ |
| Frontend | React18; TypeScript5.6; Vite6; Tailwind4; Recharts3 | SPA, form, điều hướng và biểu đồ |
| Cơ sở dữ liệu | PostgreSQL16; Flyway V1–V22 | Dữ liệu giao dịch, schema và report views |
| Cache | Redis7 | Candidate/session/limiter/coordination và cache đếm |
| Broker local | RabbitMQ3.13 theo root Compose | Email/notification/recommendation events |
| Kiểm thử backend | JUnit, Spring Boot Test, Testcontainers và phụ thuộc test trong pom | Unit, controller, DB/concurrency và integration |
| Kiểm thử frontend | Vitest, Testing Library, Happy DOM | Component, hook, API client và tương tác |
| Tích hợp ngoài | Google, Cloudinary, SMTP, ZaloPay sandbox | Danh tính, ảnh, email và payment |
| Triển khai chuẩn bị | Azure VM + Caddy + Vercel | Gói triển khai demo, chưa là chứng cứ deploy thành công |

![Hình 3.1. Mô hình triển khai và các thành phần hạ tầng](assets/05-deployment.png)

Trình tự khởi động local gồm kiểm cấu hình môi trường riêng, chạy ba dịch vụ hạ tầng, khởi động backend để Flyway kiểm schema, sau đó chạy frontend. Backend mặc định cổng8080 với context/api; frontend Vite thường dùng5173. Health endpoint là/api/actuator/health. Một health xanh không chứng minh việc gửi mail, upload ảnh hoặc thanh toán thật đã thành công.

Các lệnh chính: tại repo root dùng docker compose config --quiet và docker compose up -d postgres redis rabbitmq; tại backend dùng .\mvnw.cmd spring-boot:run; tại frontend dùng npm ci khi cài phụ thuộc và npm run dev. Khi kiểm thử, chạy từ đúng thư mục backend/frontend. Các lệnh được ghi để tái lập, không được hiểu là đã chạy lại toàn bộ trong đợt soạn Word.

Secrets được cấp qua environment hoặc file local ignored; không đưa vào frontend VITE_* nếu là bí mật backend. Không sử dụng reset/seed hoặc xóa volume như cách sửa lỗi khởi động thường ngày. Với triển khai demo, cần giữ dữ liệu PostgreSQL, Cloudinary và identity volume, đồng thời xác nhận callback/origin/proxy phù hợp.

## 3.2. Cấu trúc dự án

| Thư mục | Nội dung và trách nhiệm |
|---|---|
| backend/src/main/java | Module nghiệp vụ, controller/service/repository/entity, Shared và Admin aggregation |
| backend/src/main/resources | Profile cấu hình và migration Flyway |
| backend/src/test/java | Unit/controller/integration/concurrency tests |
| frontend/src/pages | Màn hình khách hàng và Admin |
| frontend/src/components | Layout, catalog editor, UI dùng lại, gallery và report |
| frontend/src/api, auth, hooks | API client, token/identity, guards và logic tái sử dụng |
| frontend/src/test | Test UI, hook, auth client và các trang |
| scripts | Acceptance/browser smoke và công cụ hỗ trợ |
| docs | Requirement, kiến trúc, database, API, UML, guides và evidence |
| infrastructure/production | Compose/Caddy và chuẩn bị triển khai demo |

Luồng xử lý backend thông thường đi từ controller nhận request/validation tới service quyết định nghiệp vụ, sau đó repository truy cập dữ liệu. Cross-module capability được gọi qua facade hoặc shared port theo phạm vi đã thiết kế. Không có backend Python hay service học máy độc lập trong cấu trúc này.

Frontend tách page, component, API và auth. API client gắn Bearer token và có single-flight refresh trong cùng browser context. Guards hỗ trợ điều hướng nhưng server tiếp tục kiểm quyền. Các form Catalog có helper sinh SKU, state staging và checkpoint để quản lý chuỗi request; chúng không làm DB transaction kéo dài qua toàn bộ form.

Mốc source sử dụng để soạn báo cáo là d123adf97a164bb2c01553a1813f64fce2bdf1c8 trên feature/admin-catalog-refactor. Bản nháp tổng hợp từ source và báo cáo hiện có; không tự xác nhận nhánh đã merge dev, đã deploy hoặc đã đóng nghiệm thu sản phẩm.

## 3.3. Xây dựng giao diện

### 3.3.1. Giao diện ứng dụng khách hàng

Ứng dụng khách hàng là website SPA, không phải ứng dụng mobile native riêng. Home dẫn tới danh mục, tìm kiếm và vùng gợi ý. Trang danh sách dùng query để lưu điều kiện lọc/sort/page. PDP trình bày ảnh, giá, đánh giá, màu, size và các action mua hàng; các lựa chọn không hợp lệ không được coi là variant đã chọn hoàn chỉnh.

![Hình 3.2. PDP với ảnh đại diện màu và kích cỡ; ảnh nghiệm thu Catalog](assets/ui-product-gallery.png)

Hình3.2 là ảnh chụp có sẵn từ nghiệm thu Catalog với dữ liệu kiểm thử, không phải ảnh mới chụp trong lần viết báo cáo. Tên sản phẩm và ảnh trong fixture có thể không phản ánh một mặt hàng kinh doanh thật. Mục đích hình là thể hiện bố cục gallery, chọn màu và kích cỡ; không sử dụng làm bằng chứng chất lượng dữ liệu thương mại.

Khách có thể chọn màu bằng thumbnail để thay ảnh chính, sau đó chọn size. Ảnh lớn có cơ chế xem/zoom và ưu tiên source phù hợp khi đã có; không giả định phóng lớn có thể phục hồi chi tiết của ảnh gốc nhỏ. Mô tả sản phẩm dài được gập mở để tránh đẩy toàn bộ nội dung mua hàng xuống quá xa.

Giỏ Guest được lưu trên browser; sau đăng nhập có merge sang giỏ Customer và xử lý phản hồi. Checkout yêu cầu tài khoản, địa chỉ và phương thức phù hợp. UI có trạng thái đang gửi để giảm thao tác lặp, nhưng chống lặp nghiệp vụ vẫn cần backend. Khi lỗi giá/kho/coupon, người dùng cần được giải thích và giữ dữ liệu có thể sửa, thay vì chuyển sang thành công giả.

Trang đơn hàng hiển thị riêng trạng thái đơn và thanh toán. Nếu pending ZaloPay phù hợp, có thể mở lại đường thanh toán theo dữ liệu backend; nếu đã đủ điều kiện hoàn hàng, Customer gửi lý do tại chi tiết đơn. Sau approve, màn hình hiển thị yêu cầu được chấp nhận/đơn đã trả, không ghi “đã hoàn tiền” chỉ từ Return.APPROVED.

### 3.3.2. Giao diện cửa hàng và quản trị

Giao diện cửa hàng trong báo cáo này là khu vực Admin của một cửa hàng. Sidebar chia theo tổng quan, người dùng, danh mục và thương mại; workspace dùng bảng, form, badge và dialog nhất quán với design tokens. Không có dashboard nhà bán đa cửa hàng.

![Hình 3.3. Danh sách sản phẩm trong khu vực quản trị; dữ liệu nghiệm thu](assets/ui-product-list.png)

Tạo sản phẩm dùng một trang để nhập thông tin, chuẩn bị ảnh, thẻ màu và các size/SKU trước khi lưu. Admin chọn ảnh và tên màu thay vì phải nhớ mã HEX. Hệ thống gợi ý SKU dựa tên rút gọn, ID, màu và size; khi admin sửa tay thì dừng ghi đè tự động, có nút tạo lại gợi ý. Màu và giá có thể được giữ để thêm size tiếp theo. Tồn kho được quản lý riêng, mặc định variant mới không tự có hàng bán.

Ở edit mode, ảnh và biến thể có thể gọi API trực tiếp; ở create mode, dữ liệu được staging cho đến lúc lưu. Chuỗi DRAFT→upload→variants→readback→ACTIVE có thể lỗi một phần, nên giao diện giữ checkpoint đã xác nhận và thông báo bước cần retry. Không mô tả đây là một transaction nguyên tử xuyên nhiều HTTP.

![Hình 3.4. Biểu đồ doanh thu và đơn giao theo ngày; dữ liệu nghiệm thu tổng hợp](assets/ui-revenue-chart.png)

Dashboard dùng Recharts để trình bày doanh thu/đơn theo ngày, cơ cấu phương thức thanh toán và tăng trưởng tài khoản. Trục tiền và số đơn khác nhau, legend có mẫu cột/đường; giá trị âm do điều chỉnh hàng trả phải được thể hiện đúng. Số liệu trên ảnh là dữ liệu nghiệm thu, không phải báo cáo doanh thu kinh doanh thực tế.

![Hình 3.5. Cơ cấu phương thức thanh toán dạng donut](assets/ui-payment-donut.png)

Workbench đơn hàng ưu tiên COD PENDING chờ xác nhận, có action tiếp theo trên dòng và drawer chi tiết. Polling30giây khi tab visible báo có dữ liệu mới; đây không phải WebSocket hoặc realtime tuyệt đối. Khi admin xác nhận DELIVERED cho COD, dialog yêu cầu xác nhận đã giao và thu đủ tiền theo tổng đơn.

Trang Return có badge REQUESTED, danh sách và chi tiết; approve/reject gửi expectedVersion để xử lý xung đột. Trang User hỗ trợ tìm/lọc, xem đơn gần đây, ban/restore có lý do và recompute Tầng1. Không tự khóa mình hoặc Admin ACTIVE cuối cùng; restore không kích hoạt nhầm INACTIVE và không phục hồi token cũ.

## 3.4. Kiểm thử

Kiểm thử được tổ chức theo nhiều cấp độ: unit, controller/component, integration với hạ tầng và browser smoke. Đồng thời sử dụng góc nhìn hộp trắng khi kiểm nhánh/tính toán nội bộ, hộp đen khi kiểm đầu vào–đầu ra API/UI, và hộp xám khi đối soát thêm DB hoặc cache. Hai hệ phân loại này khác nhau: integration không tự đồng nghĩa hộp đen, unit không tự chứng minh đủ mọi nhánh.

Chiến lược tập trung vào đường bình thường, phân lớp đầu vào, giá trị biên, state transition, ownership, đồng thời, replay và rollback. Mock/test double được dùng khi cần cô lập phụ thuộc; các phép thử khóa PostgreSQL không được thay bằng H2 rồi khẳng định hành vi cạnh tranh tương đương. Browser dùng API mock hoặc provider double cũng phải được ghi đúng phạm vi.

### 3.4.1. Kiểm thử chức năng đăng nhập và xác thực

Mục tiêu là bảo đảm cấp/duy trì phiên cho tài khoản hợp lệ, từ chối sai quyền và bảo vệ các mutation nhạy cảm. Bảng dưới mô tả ca tiêu biểu có test/source liên quan, không ghi mỗi dòng thành PASS mới trong lần soạn báo cáo.

| Mã | Đầu vào hoặc tình huống | Kết quả mong đợi |
|---|---|---|
| AUTH01 | Đăng ký thông tin hợp lệ, email chưa xác minh | User được tạo, chưa mặc định có phiên login ACTIVE |
| AUTH02 | Verify token hợp lệ rồi dùng lại hoặc dùng token hết hạn | Lần hợp lệ được xử lý; token không dùng được bị từ chối |
| AUTH03 | Email/password hợp lệ và tài khoản ACTIVE | Cấp token phù hợp role và securityVersion |
| AUTH04 | Sai mật khẩu, INACTIVE hoặc BANNED | Không cấp phiên hợp lệ; thông báo theo contract |
| AUTH05 | Refresh token hợp lệ rồi replay token cũ | Rotate/revoke đúng; token cũ không tiếp tục cấp phiên |
| AUTH06 | Hai thao tác refresh/ban cạnh tranh | Khóa user và đọc lại; không cấp phiên dựa dữ liệu cũ trước khóa |
| AUTH07 | Token Customer gọi API Admin hoặc đọc đơn người khác | Server từ chối quyền/ownership, không phụ thuộc việc UI có nút |
| AUTH08 | Ban→dùng token cũ→unban→dùng token cũ | Token cũ vẫn bị chặn; phải login mới sau restore |
| AUTH09 | Tự ban hoặc khóa Admin ACTIVE cuối cùng | Lỗi nghiệp vụ; không làm mất toàn bộ quản trị |
| AUTH10 | Reset/change password thành công | Revoke refresh theo implementation; không khẳng định access JWT bị vô hiệu ngay |

Nguồn đại diện gồm AuthFlowIntegrationTest, AuthMergePostgresIntegrationTest, AdminUserPostgresIntegrationTest, UserSecurityTokenValidatorTest và auth-p0.test.tsx. Test UI kiểm dialog/feedback/refresh; test backend kiểm credential/ownership/version/transaction. Kiểm tra secret không xuất hiện trong toString/log là một phần riêng của việc bảo vệ dữ liệu.

Giới hạn cần nêu là access token lưu trong JavaScript storage có rủi ro XSS; logout/reset/change password chưa là denylist mọi access JWT. Tính đúng của ban không được suy rộng sang mọi cơ chế đổi thông tin bảo mật. Đây là hạng mục ưu tiên cải thiện khi mở rộng vận hành.

### 3.4.2. Kiểm thử chức năng tạo đơn hàng và thanh toán

Mục tiêu là đơn, kho, coupon, payment attempt và lịch sử có trạng thái nhất quán khi thành công hoặc lỗi. Các phép thử cần đối chiếu quantity/reserved, order/payment status và receipt thay vì chỉ nhìn HTTP200.

| Mã | Đầu vào hoặc tình huống | Kết quả mong đợi |
|---|---|---|
| ORD01 | Checkout COD với giỏ/địa chỉ/kho/coupon hợp lệ | Tạo snapshot/đơn PENDING, giữ reservation và quota đúng |
| ORD02 | Giá/active/kho thay đổi sau khi khách thêm giỏ | Backend đọc và kiểm lại; không tin giá/số lượng từ browser |
| ORD03 | Hai checkout tranh lượng hàng cuối | Không oversell hoặc reserved âm; kết quả theo transaction/lock |
| ORD04 | Hai đơn dùng lượt coupon cuối | Consume kiểm trong khóa, không vượt quota |
| ORD05 | Tạo ZaloPay thành công | Core commit trước provider, attempt và URL theo contract |
| ORD06 | Provider timeout/lỗi khởi tạo | Compensation theo chính sách; không giả định core chưa commit |
| ORD07 | Callback lặp, sai MAC hoặc sai amount | Chỉ callback hợp lệ làm transition; không lặp side effect |
| ORD08 | Hủy/expiry cạnh tranh callback thành công | Guard trạng thái và khóa giữ dữ liệu nhất quán |
| ORD09 | DELIVERED của COD | Consume quantity/reserved và mark PAID sau xác nhận thu tiền |
| ORD10 | Yêu cầu hoàn đúng7ngày và vượt hạn | Đúng biên được gửi; vượt hạn bị chặn, không tạo hồ sơ sai |
| ORD11 | Double-click request hoặc hai admin approve/reject | Một hồ sơ/quyết định; conflict phù hợp, không hoàn lặp |
| ORD12 | Coupon revert lỗi sau restock trong approve | Order/Return/kho/history/receipt rollback cùng transaction |

Các lớp đại diện gồm OrderCheckoutPostgresIntegrationTest, OrderPostgresIntegrationTest, InventoryPostgresIntegrationTest và OrderReturnPostgresIntegrationTest. Trong return suite có phép thử biên chính xác7ngày, lặp request, approve/reject race, receipt, giữ PAID và rollback khi coupon lỗi. Đơn RETURNED không cấp quyền review mới; review đã tồn tại không tự bị xóa.

Chấp nhận return phải làm quantity tăng đúng item quantity, reservedQuantity giữ nguyên, coupon usedCount giảm đúng một lần và không âm. Cần kiểm receipt gắn returnId để phân biệt side effect đã xảy ra với trạng thái hiển thị. Việc admin chấp nhận không chứng minh đã chuyển tiền trả khách.

Integration sandbox và thao tác nhập thẻ trên trang hosted là hai phép kiểm khác nhau. Một test create/query dùng ZaloPay thật không đồng nghĩa đã tự động điền thẻ trên browser. Dữ liệu sandbox local không đưa vào báo cáo, ảnh, source hoặc log. Báo cáo này không tái chạy thanh toán và không sao chép fixture nhạy cảm.

### 3.4.3. Kiểm thử chức năng cá nhân hóa

Mục tiêu thứ nhất là kiểm thuật toán và contract phục vụ đúng; mục tiêu thứ hai là kiểm cơ chế đo tương tác không làm sai cohort/mẫu số. Đánh giá xếp hạng trên người dùng hoặc mức tăng doanh thu cần thí nghiệm riêng, không được suy từ hai mục tiêu trên.

| Mã | Đầu vào hoặc tình huống | Kết quả mong đợi |
|---|---|---|
| REC01 | Bộ tín hiệu đã biết và cùng evaluationTime | Điểm năm yếu tố/decay/price đúng, deterministic theo input |
| REC02 | Không có event, mẫu số0 hoặc ít quan sát giá | Không chia0/NaN; fallback/hệ số trung tính theo contract |
| REC03 | Rating ít review hoặc candidate tie | Bayesian/tie-break đúng, không cộng rating hai lần |
| REC04 | Cache miss hoặc user chưa có snapshot nhưng có event | Trả fallback ngay và enqueue phù hợp, không compute toàn catalog trên request |
| REC05 | Hai enqueue hoặc worker lỗi/lock busy | Single-flight/guard hoạt động; pending được xử lý theo trạng thái |
| REC06 | Pending qua cooldown, sweeper bật/tắt | Chỉ quét states RAM khi enabled; đủ điều kiện mới enqueue |
| REC07 | Sản phẩm inactive/hết khả dụng/thuộc loại trừ | Hard filter trước trả danh sách |
| REC08 | Đổi context PDP hoặc identity trong lúc request | Không áp dụng response cũ cho ngữ cảnh/user mới |
| REC09 | Card nhìn dưới1giây hoặc ra/vào viewport | Dwell liên tục, reset phù hợp; không cộng thời gian rời rạc |
| REC10 | Fast-click và batch lặp | Implicit impression và dedup theo render/product |
| REC11 | Chữ ký sai/đổi user/product/render/hết hạn | Telemetry bị từ chối, không làm sai metrics |
| REC12 | Redis lỗi khi ghi candidate hoặc serving | Snapshot không rollback theo cache; fallback theo implementation |

Nguồn đại diện gồm HybridScoringTest, CandidateScoringServiceTest, PreferenceSnapshotPostgresIntegrationTest, RecommendationOnlineIntegrationTest, RecommendationPrecomputeCoordinatorTest, UserFreshnessTrackerTest, TelemetryPostgresIntegrationTest và các test hook/UI recommendation. Unit dùng fake clock để kiểm biên/cooldown; integration kiểm lưu trữ, idempotency và SQL; UI kiểm exposure/feedback.

Đánh giá offline đề xuất dùng chia thời gian: lịch sử trước mốc b, positive trong cửa sổ sau b; tránh dùng thông tin tương lai. So sánh hybrid với trending/content baseline trên cùng cohort, báo Precision@K, Recall@K, NDCG@K và coverage. Cần thống nhất biên < hoặc ≤ giữa replay harness và query hiện tại. Chưa có bảng kết quả ranking toàn tập dữ liệu để công bố trong bản nháp.

CTR được tính bằng clicked impressions chia impressions trong cùng bộ lọc. Tỷ lệ tổng phải theo tổng tử/tổng mẫu, không tự lấy trung bình các tỷ lệ ngày. CTR là chỉ báo tương tác quan sát; chưa có random A/B để kết luận gợi ý làm tăng doanh thu theo một tỷ lệ xác định.

### 3.4.4. Tổng hợp bằng chứng và giới hạn kiểm thử

| Mốc bằng chứng | Kết quả ghi nhận trong tài liệu dự án | Cách diễn giải |
|---|---|---|
| Gate11F,21/10/2026 | Backend458:455 pass/3 skip; frontend111 test/18file; acceptance7 nhóm | Kết quả theo commit/profile tại thời điểm đó |
| Catalog refactor,23/10/2026 | Backend469:466 pass/3 skip; frontend149/24file; browser smoke | Không thay cho regression của mọi thay đổi về sau |
| Catalog UX tiếp theo | Frontend178/26file; sau chỉnh design có20 test mục tiêu, lint/build và Chrome8 nhóm | Không cộng các lượt thành198 test độc lập |
| Kiểm kê source23/10 |95 class Java/455 method khai báo;26 file frontend/163 khai báo | Parameterized có thể mở rộng thành số execution khác |
| Soạn bản Word | Kiểm tài liệu, hình và định dạng DOCX | Không chạy lại business regression trong lần soạn báo cáo |

Các số trên được dẫn từ báo cáo kiểm thử tổng hợp và progress [10]–[12]. Test pass chỉ áp dụng cho môi trường và phạm vi đã ghi. Test opt-in có thể bị skip; H2, provider mock và PostgreSQL/broker thật không được ghi lẫn. Build frontend vẫn có cảnh báo bundle chính vượt500KB ở mốc liên quan; không tuyên bố “không lỗi/cảnh báo” nếu bằng chứng không hỗ trợ.

Các lệnh tái lập chính là .\mvnw.cmd clean verify từ backend; npm run test, npm run lint, npm run build từ frontend. Những bài integration/provider đặc biệt cần cấu hình và điều kiện chạy riêng. Mỗi lần nghiệm thu tiếp theo cần ghi commit, cấu hình, dataset, command, pass/fail/skip và evidence đã che dữ liệu nhạy cảm.

Những giới hạn còn lại gồm chưa có kiểm thử tải production, audit accessibility/cross-browser toàn diện, restore drill mới, outbox crash/replay đầy đủ và đánh giá causal uplift. Bộ test hiện có cung cấp nền tảng kiểm chứng chức năng, không phải chứng nhận phần mềm không còn lỗi.

## 3.5. Tổng kết chương

Chương3 trình bày môi trường triển khai, tổ chức source, các giao diện đại diện và chiến lược kiểm thử theo ba nhóm đăng nhập/xác thực, đơn hàng/thanh toán và cá nhân hóa. Bằng chứng được phân loại theo thời điểm và phụ thuộc thật/giả lập. Hệ thống đã có các chức năng và test quan trọng, đồng thời cần tiếp tục kiểm chứng tải, độ tin cậy sự kiện, bảo mật phiên và chất lượng gợi ý trước khi mở rộng vận hành.

# KẾT LUẬN

Đề tài đã xây dựng một website thương mại điện tử thời trang có backend modular monolith và frontend React, hỗ trợ chuỗi nghiệp vụ từ duyệt sản phẩm, chọn biến thể, giỏ, checkout, thanh toán tới đơn hàng, review và hoàn hàng. Khu vực quản trị bổ sung catalog, tồn kho, coupon, workbench đơn, quản lý người dùng và báo cáo. Module cá nhân hóa hai tầng giúp tách chi phí tính hồ sơ/candidate khỏi bước phục vụ, kết hợp dữ liệu hành vi với ngữ cảnh phiên và fallback.

Các kết quả kỹ thuật đáng chú ý là bảo toàn snapshot giao dịch, kiểm soát reservation/consume, khóa có thứ tự, version/receipt chống lặp, invalidation khi ban, và telemetry có chữ ký tách khỏi scoring. Tài liệu, sơ đồ và test tạo khả năng truy vết từ yêu cầu tới hiện thực và bằng chứng. Đây là các đóng góp về thiết kế và triển khai hệ thống, không phải công bố thuật toán học máy mới hoặc kết quả tăng trưởng kinh doanh.

Đề tài còn hạn chế. Sau reset/change password, access JWT chưa được vô hiệu ngay theo cơ chế tăng securityVersion; afterCommit chưa có outbox nên còn cửa sổ mất event; email/notification chưa chống mọi duplicate; dirty state và lease compute chưa bền vững đầy đủ. Ranh giới một số module còn cần chuẩn hóa. Hoàn tiền ngoài hệ thống, chưa có kết quả ranking/A-B đầy đủ, kiểm thử tải production và restore drill toàn diện.

Hướng phát triển ưu tiên là thống nhất chính sách thu hồi access token, nâng độ tin cậy event bằng outbox/inbox khi phù hợp, cải thiện durable coordination, đo contention/payment timeout và thực hiện temporal evaluation với baseline. Sau đó tiến hành load/fault testing, tối ưu bundle/giao diện tiếp cận, bổ sung monitoring, backup/restore rehearsal và nghiệm thu deploy bằng evidence riêng.

Bản báo cáo hiện tại là bản nháp theo mốc source đã nêu. Trước khi nộp chính thức cần bổ sung thông tin trường/sinh viên/giảng viên, rà lại mẫu khoa, chụp ảnh giao diện dữ liệu demo thống nhất, chốt gate kiểm thử ở commit cuối và thay các nội dung đề xuất bằng kết quả thực nghiệm nếu đã thực hiện.

# TÀI LIỆU THAM KHẢO

[1] Spring Team. Spring Boot3.5 Reference Documentation. https://docs.spring.io/spring-boot/3.5/index.html. Truy cập ngày24/10/2026. Dự án dùng3.5.16 theo pom.xml.

[2] Meta và cộng đồng React. React Documentation: Quick Start. https://react.dev/learn. Truy cập ngày24/10/2026. Nội dung khái niệm; phiên bản React của dự án là18 theo package.json/lockfile.

[3] PostgreSQL Global Development Group. PostgreSQL16 Documentation,13.3 Explicit Locking. https://www.postgresql.org/docs/16/explicit-locking.html. Truy cập ngày24/10/2026.

[4] M. Jones, J. Bradley, N. Sakimura. RFC7519: JSON Web Token (JWT),2015. https://www.rfc-editor.org/info/rfc7519/. Truy cập ngày24/10/2026.

[5] H. Krawczyk, M. Bellare, R. Canetti. RFC2104: HMAC: Keyed-Hashing for Message Authentication,1997. https://www.rfc-editor.org/rfc/rfc2104.html. Truy cập ngày24/10/2026.

[6] Redis. EXPIRE command reference. https://redis.io/docs/latest/commands/expire/. Truy cập ngày24/10/2026.

[7] W3C. Intersection Observer, Working Draft18/10/2023. https://www.w3.org/TR/intersection-observer/. Truy cập ngày24/10/2026. Ngưỡng50%/1giây là policy của dự án, không gán thành quy định bắt buộc của đặc tả.

[8] Google. Verify the Google ID token on your server side. https://developers.google.com/identity/gsi/web/guides/verify-google-id-token. Truy cập ngày24/10/2026.

[9] Testing Library. Guiding Principles. https://testing-library.com/docs/guiding-principles/. Truy cập ngày24/10/2026.

[10] HCL Fashion E-Commerce. Mã nguồn d123adf và tài liệu dự án: docs/current-system.md; docs/requirements/07-use-case-catalog.md; docs/requirements/08-traceability-matrix.md; docs/detailed_design.md; docs/architecture/09-two-tier-recommendation-engine.md. Đối chiếu ngày24/10/2026.

[11] HCL Fashion E-Commerce. Báo cáo tổng hợp kiểm thử, docs/testing/01-comprehensive-testing-report.md; báo cáo Gate11F21/10/2026 và Catalog23/10/2026 trong docs/progress/. Các kết quả có giá trị theo commit, profile và phạm vi ghi trong báo cáo gốc.

[12] HCL Fashion E-Commerce. Bộ tài liệu luận văn, hướng dẫn, giới hạn và sơ đồ, docs/thesis/, docs/user-guide/, docs/diagrams/. Phiên bản tài liệu24/10/2026; source hình PlantUML kèm SVG trong repository.

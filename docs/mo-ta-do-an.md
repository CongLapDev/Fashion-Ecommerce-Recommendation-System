**BẢN MÔ TẢ ĐỀ TÀI ĐỒ ÁN TỐT NGHIỆP**

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](../docs/current-system.md) và [bảng coverage](../docs/00-documentation-audit.md) trước khi sử dụng.


**Họ và tên: Hoàng Công Lập, Lớp: 22CN2, MSV:2255010122**

**1\. Tên đề tài**

**Xây dựng nền tảng thương mại điện tử trên Web tích hợp cá nhân hóa người dùng và hệ thống gợi ý sản phẩm**

**Tên tiếng Anh:** _Development of a Personalized E-Commerce Web Platform with Product Recommendation System_

**2\. Mô tả tổng quan**

Đề tài xây dựng một nền tảng thương mại điện tử trên nền tảng Web, cung cấp các chức năng hỗ trợ người dùng tìm kiếm, xem, lựa chọn và mua sản phẩm trực tuyến. Hệ thống được xây dựng với quy mô gồm nhiều nhóm chức năng nghiệp vụ dành cho khách hàng và quản trị viên.

Ngoài các chức năng thương mại điện tử cơ bản, đề tài tập trung vào việc cá nhân hóa trải nghiệm người dùng và xây dựng hệ thống gợi ý sản phẩm. Hệ thống sẽ ghi nhận một số hành vi tương tác của người dùng như xem sản phẩm, tìm kiếm, thêm vào giỏ hàng, thêm vào danh sách yêu thích và lịch sử mua hàng. Trên cơ sở dữ liệu hành vi này, hệ thống xây dựng hồ sơ sở thích và áp dụng thuật toán tính điểm đa yếu tố để đề xuất các sản phẩm phù hợp với từng người dùng.

Đề tài cũng nghiên cứu và áp dụng các giải pháp bảo mật ở nhiều mức, bao gồm bảo mật tài khoản người dùng, xác thực và phân quyền, bảo vệ API, kiểm soát dữ liệu đầu vào, quản lý token, giới hạn tần suất truy cập đối với các chức năng nhạy cảm và bảo vệ dữ liệu trong quá trình triển khai, vận hành.

Về mặt kỹ thuật, hệ thống được phát triển theo kiến trúc backend API, sử dụng Java Spring Boot và PostgreSQL. Redis hỗ trợ caching và tối ưu hiệu năng. RabbitMQ xử lý bất đồng bộ bảy sự kiện đã chốt; email thật được gửi qua Brevo SMTP (`smtp-relay.brevo.com:587`, STARTTLS), giúp tách tác vụ gửi mail khỏi luồng nghiệp vụ chính.

Hệ thống được thiết kế theo hướng có khả năng mở rộng, dễ bảo trì và có thể được container hóa để thuận tiện cho việc triển khai và vận hành.

**3\. Đối tượng sử dụng**

**3.1. Khách chưa đăng nhập**

Người dùng có thể:

- Xem danh sách sản phẩm.
- Xem thông tin chi tiết sản phẩm.
- Tìm kiếm sản phẩm theo từ khóa.
- Lọc và sắp xếp sản phẩm.
- Xem danh mục và các sản phẩm phổ biến.
- Đăng ký, xác minh email qua link và đăng nhập hệ thống.

**3.2. Khách hàng**

Sau khi đăng nhập, người dùng có thể:

- Quản lý thông tin cá nhân.
- Quản lý địa chỉ giao hàng.
- Tìm kiếm, lọc và xem sản phẩm.
- Thêm, cập nhật và xóa sản phẩm trong giỏ hàng.
- Quản lý danh sách sản phẩm yêu thích.
- Áp dụng mã giảm giá khi đặt hàng.
- Đặt hàng và theo dõi trạng thái đơn hàng.
- Hủy đơn hàng theo điều kiện nghiệp vụ.
- Xem lịch sử mua hàng.
- Đánh giá sản phẩm sau khi mua.
- Nhận thông báo về đơn hàng và các hoạt động liên quan đến tài khoản.
- Nhận danh sách sản phẩm được cá nhân hóa và gợi ý dựa trên hành vi sử dụng.

**3.3. Quản trị viên**

Quản trị viên có thể:

- Quản lý tài khoản người dùng.
- Quản lý vai trò và quyền truy cập.
- Quản lý danh mục và thương hiệu.
- Quản lý sản phẩm và biến thể sản phẩm.
- Quản lý giá và số lượng tồn kho.
- Quản lý đơn hàng.
- Quản lý mã giảm giá và chương trình khuyến mãi.
- Quản lý hoặc kiểm duyệt đánh giá sản phẩm.
- Theo dõi các hoạt động quan trọng của hệ thống.
- Xem các báo cáo, thống kê cơ bản về sản phẩm, đơn hàng và doanh thu.

**4\. Các chức năng chính của hệ thống**

**4.1. Quản lý tài khoản và xác thực**

- Đăng ký tài khoản.
- Xác minh email qua link trước khi đăng nhập; resend verification khi cần.
- Đăng nhập và đăng xuất.
- Xác thực người dùng bằng JWT.
- Quản lý Access Token và Refresh Token.
- Đặt lại mật khẩu thông qua email.
- Thay đổi mật khẩu.
- Quản lý thông tin cá nhân.
- Quản lý địa chỉ giao hàng.
- Phân quyền truy cập dựa trên Role và Permission.
- Ghi nhận một số sự kiện bảo mật quan trọng.
- Tự động xóa tài khoản chưa xác minh sau 7 ngày.

Khi đăng ký bằng email/password, hệ thống sinh token random 256-bit, chỉ lưu SHA-256 hash và đặt hạn 24 giờ. Link mở trang React, user phải bấm xác nhận rồi frontend mới POST token để tránh email scanner tự xác minh. Resend vô hiệu token cũ. Google login chỉ được chấp nhận khi backend xác minh claim `email_verified=true`; xác minh thành công không tự động đăng nhập.

Có thể mở rộng thêm xác thực hai lớp đối với các tài khoản có quyền quản trị nếu phù hợp với tiến độ thực hiện.

**4.2. Quản lý sản phẩm**

Hệ thống hỗ trợ:

- Quản lý danh mục sản phẩm.
- Quản lý thương hiệu.
- Thêm, sửa, xóa và cập nhật trạng thái sản phẩm.
- Quản lý nhiều biến thể sản phẩm như kích thước, màu sắc hoặc phiên bản.
- Quản lý giá sản phẩm.
- Quản lý số lượng tồn kho.
- Quản lý hình ảnh sản phẩm.
- Quản lý thông tin mô tả và thuộc tính sản phẩm.
- Hiển thị sản phẩm theo danh mục.
- Hiển thị sản phẩm mới, phổ biến hoặc bán chạy.

**4.3. Tìm kiếm và khám phá sản phẩm**

Người dùng có thể:

- Tìm kiếm sản phẩm theo tên hoặc từ khóa.
- Lọc theo danh mục.
- Lọc theo khoảng giá.
- Lọc theo thương hiệu.
- Lọc theo một số thuộc tính phù hợp với từng loại sản phẩm.
- Sắp xếp theo giá, thời gian, mức độ phổ biến hoặc doanh số.
- Phân trang kết quả.

Các truy vấn tìm kiếm và hiển thị dữ liệu sẽ được nghiên cứu để thiết kế Index và tối ưu hiệu năng phù hợp trên PostgreSQL.

**4.4. Giỏ hàng và danh sách yêu thích**

- Thêm sản phẩm vào giỏ hàng.
- Cập nhật số lượng sản phẩm.
- Xóa sản phẩm khỏi giỏ hàng.
- Kiểm tra số lượng tồn kho khi thực hiện các thao tác liên quan.
- Thêm hoặc xóa sản phẩm khỏi danh sách yêu thích.
- Hỗ trợ chuyển sản phẩm từ danh sách yêu thích sang giỏ hàng.

**4.5. Quản lý đơn hàng và tồn kho**

Hệ thống hỗ trợ:

- Tạo đơn hàng từ giỏ hàng.
- Kiểm tra tính hợp lệ của dữ liệu đặt hàng.
- Kiểm tra số lượng tồn kho.
- Áp dụng mã giảm giá.
- Lưu thông tin sản phẩm và giá tại thời điểm đặt hàng.
- Cập nhật trạng thái đơn hàng.
- Theo dõi lịch sử thay đổi trạng thái.
- Hủy đơn hàng theo điều kiện nghiệp vụ.
- Cập nhật số lượng tồn kho tương ứng.

Luồng trạng thái đơn hàng dự kiến:

PENDING → CONFIRMED → PROCESSING → SHIPPED → DELIVERED

PENDING/CONFIRMED → CANCELLED

Các nghiệp vụ quan trọng như tạo đơn hàng và cập nhật tồn kho được xử lý trong phạm vi Transaction nhằm đảm bảo tính nhất quán dữ liệu.

Hệ thống cũng nghiên cứu trường hợp nhiều người dùng đồng thời đặt sản phẩm có số lượng tồn kho thấp. Các kỹ thuật như Transaction, Concurrency Control và Locking sẽ được áp dụng để hạn chế tình trạng bán vượt số lượng tồn kho.

**5\. Cá nhân hóa người dùng và hệ thống gợi ý sản phẩm**

Đây là một trong những chức năng trọng tâm của đề tài cô góp ý thêm giúp em ạ, hiện tại em đang có hướng làm thuật toán để gợi ý chứ làm bằng học máy hoặc data lakehouse chia thêm module riêng để phân tích hành vi em sợ không đủ thời gian ạ.

**5.1. Thu thập và phân tích hành vi người dùng**

Hệ thống ghi nhận một số hành vi tương tác của người dùng, bao gồm:

- Xem sản phẩm.
- Tìm kiếm sản phẩm.
- Xem danh mục sản phẩm.
- Thêm sản phẩm vào giỏ hàng.
- Thêm sản phẩm vào danh sách yêu thích.
- Mua sản phẩm.
- Đánh giá sản phẩm.

Dựa trên các hành vi trên, hệ thống xây dựng hồ sơ sở thích của từng người dùng, ví dụ:

- Các danh mục thường xuyên quan tâm.
- Các thương hiệu thường xem hoặc mua.
- Khoảng giá thường lựa chọn.
- Sản phẩm đã xem gần đây.
- Tần suất và lịch sử mua hàng.

**5.2. Thuật toán gợi ý sản phẩm**

Hệ thống dùng engine hai tầng thuần Java: tầng batch 6 giờ tạo hồ sơ sở thích và candidate cache bằng weighted scoring năm yếu tố; tầng online lọc tồn kho/sản phẩm đã mua, phản ứng với hành vi phiên và tăng đa dạng trước khi trả kết quả. Guest và Customer cold-start dùng trending làm pool ứng viên nhưng vẫn có thể được re-rank theo phiên. Công thức, normalization, TTL và giao thức đánh giá được quản lý duy nhất tại [đặc tả kiến trúc Phase 10A](architecture/09-two-tier-recommendation-engine.md), tránh nhiều phiên bản thuật toán trong báo cáo.

Giải pháp này giúp hệ thống đáp ứng yêu cầu về cá nhân hóa và thuật toán gợi ý mà không phụ thuộc hoàn toàn vào các mô hình AI bên ngoài.

Phần này em cũng tham khảo thôi cô thấy có ổn không ạ.

**6\. Xử lý bất đồng bộ với RabbitMQ**

Hệ thống dự kiến sử dụng RabbitMQ để xử lý bất đồng bộ một số tác vụ không cần nằm trong luồng xử lý chính.

Ví dụ, sau khi người dùng đặt hàng thành công:

Tạo đơn hàng

↓

Transaction thành công

↓

Phát sinh OrderCreated Event

↓

RabbitMQ

├── Gửi email xác nhận đơn hàng

├── Tạo thông báo cho người dùng

└── Ghi nhận side effect hành vi khi thanh toán hoàn tất

Một số sự kiện dự kiến:

- `auth.email.verification.requested`
- `auth.password.reset.requested`
- `auth.password.changed`
- `order.created`
- `order.status.changed`
- `payment.completed`
- `review.created`

Behavior event ingestion và security audit log được ghi trực tiếp vào PostgreSQL, không đi qua RabbitMQ.

Việc sử dụng RabbitMQ giúp:

- Giảm thời gian chờ của người dùng đối với các tác vụ như gửi email.
- Tách luồng nghiệp vụ chính khỏi các tác vụ phụ.
- Tăng khả năng xử lý lại khi tác vụ thất bại.
- Tạo khả năng mở rộng thêm các Consumer trong tương lai.

Nếu thời gian cho phép, có thể nghiên cứu thêm cơ chế Retry và Dead Letter Queue cho các message xử lý thất bại.

**7\. Các giải pháp bảo mật**

Hệ thống dự kiến áp dụng các giải pháp bảo mật ở nhiều mức.

**7.1. Bảo mật người dùng**

- Mật khẩu được lưu dưới dạng mã hóa một chiều bằng thuật toán băm phù hợp.
- Xác thực người dùng bằng JWT.
- Sử dụng Access Token và Refresh Token.
- Token có thời gian hết hạn.
- Kiểm soát và phân quyền người dùng theo Role và Permission.
- Giới hạn số lần đăng nhập thất bại hoặc tần suất truy cập vào các API nhạy cảm.
- Gửi thông báo qua email khi xảy ra một số sự kiện quan trọng như thay đổi mật khẩu.
- Chặn password login khi email chưa xác minh; chỉ verification mail được gửi tới địa chỉ chưa xác minh.
- Không để lộ thông tin nhạy cảm trong phản hồi API.

**7.2. Bảo mật ứng dụng**

- Sử dụng Spring Security.
- Authentication và Authorization.
- Role-Based Access Control kết hợp Permission.
- Kiểm tra và xác thực dữ liệu đầu vào.
- Sử dụng DTO để kiểm soát dữ liệu trao đổi giữa Client và Server.
- Xử lý lỗi tập trung.
- Kiểm soát CORS.
- Rate Limiting đối với các API cần bảo vệ.
- Ghi nhận các sự kiện quan trọng phục vụ kiểm tra và audit.
- Áp dụng các nguyên tắc phòng chống một số rủi ro phổ biến theo OWASP.

**7.3. Bảo mật đầu cuối và dữ liệu**

Khi triển khai thực tế, hệ thống dự kiến:

- Sử dụng HTTPS/TLS để bảo vệ dữ liệu trong quá trình truyền tải.
- Cấu hình các HTTP Security Headers phù hợp.
- Không truyền hoặc ghi log mật khẩu và thông tin nhạy cảm dưới dạng văn bản rõ.
- Tách các thông tin cấu hình bí mật khỏi mã nguồn.
- Sử dụng Environment Variables hoặc cơ chế quản lý Secret khi triển khai.
- Kiểm soát quyền truy cập vào các tài nguyên lưu trữ tệp.

**8\. Công nghệ dự kiến sử dụng**

**Frontend**

React + TypeScript + Vite

**Backend**

- Java 21.
- Spring Boot 3.
- Spring Web.
- Spring Security.
- Spring Data JPA.
- Hibernate.
- Spring Validation.
- Spring Cache.
- Spring Scheduling.
- Maven.
- MapStruct.
- Lombok.

**Cơ sở dữ liệu**

**PostgreSQL** được sử dụng làm cơ sở dữ liệu giao dịch chính.

Các nội dung dự kiến nghiên cứu và áp dụng:

- Thiết kế cơ sở dữ liệu quan hệ.
- Chuẩn hóa dữ liệu.
- Primary Key, Foreign Key và Constraint.
- Index và Composite Index.
- Transaction và ACID.
- Transaction Isolation.
- Optimistic Locking hoặc Pessimistic Locking.
- Pagination.
- Window Function.
- CTE.
- Phân tích và tối ưu truy vấn bằng EXPLAIN ANALYZE.

**Caching**

**Redis** được sử dụng cho:

- Cache các dữ liệu thường xuyên truy cập.
- Cache một số kết quả gợi ý phù hợp.
- Hỗ trợ Rate Limiting nếu phù hợp.

**Xử lý bất đồng bộ**

- RabbitMQ.
- Producer và Consumer.
- Event-driven asynchronous processing.
- Brevo SMTP cho email verification và notification thật.
- Retry và Dead Letter Queue nếu tiến độ cho phép.

**Lưu trữ tệp**

Dự kiến sử dụng MinIO hoặc Cloudinary để lưu trữ:

- Hình ảnh sản phẩm.
- Hình ảnh người dùng.

**Kiểm thử**

- JUnit 5.
- Mockito.
- Spring Boot Test.
- Integration Test.

Có thể nghiên cứu thêm Testcontainers nếu phù hợp với tiến độ.

**Tài liệu API**

- OpenAPI.
- Swagger UI.

**Logging và Monitoring**

- SLF4J.
- Logback.
- Spring Boot Actuator.

Có thể mở rộng Prometheus và Grafana nếu còn thời gian.

**Quản lý phiên bản cơ sở dữ liệu**

- Flyway hoặc Liquibase.

Dùng để quản lý và tự động hóa quá trình thay đổi Database Schema giữa các môi trường phát triển và triển khai.

**9\. Kiến trúc dự kiến của hệ thống**

Hệ thống được phát triển theo định hướng **Modular Monolith** nhằm đảm bảo phạm vi phù hợp với thời gian thực hiện đồ án nhưng vẫn có sự phân tách rõ ràng giữa các nhóm nghiệp vụ.

Các module chính dự kiến gồm:

Authentication Module

User Module

Product Module

Category Module

Cart Module

Order Module

Inventory Module

Promotion Module

Review Module

Recommendation Module

Notification Module

Admin Module

Kiến trúc tổng quan:

![](data:image/png;base64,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)
*Hình: Kiến trúc tổng quan của hệ thống.*
Hệ thống được thiết kế theo hướng **API-first**, giúp các nghiệp vụ và API backend có thể được tái sử dụng nếu sau này mở rộng thêm các nền tảng client khác.

**10\. Nền tảng phát triển**

Các công cụ dự kiến sử dụng trong quá trình phát triển:

- IntelliJ IDEA.
- Visual Studio Code.
- Git và GitHub.
- Maven.
- Postman hoặc Bruno.
- DBeaver hoặc DataGrip.
- Docker Desktop.
- PostgreSQL.
- Redis.
- RabbitMQ.

**11\. Nền tảng triển khai và vận hành**

Hệ thống được container hóa bằng Docker và quản lý các thành phần bằng Docker Compose.

Các dịch vụ dự kiến gồm:

Docker Compose

│

├── Web Frontend

├── Spring Boot Backend

├── PostgreSQL

├── Redis

├── RabbitMQ

└── MinIO (nếu sử dụng)

Brevo SMTP là dịch vụ bên ngoài, backend kết nối qua STARTTLS cổng 587 bằng credential lấy từ biến môi trường; không chạy Brevo trong Docker Compose.

Việc sử dụng Docker giúp:

- Đồng nhất môi trường phát triển và triển khai.
- Dễ dàng khởi tạo lại hệ thống.
- Giảm khác biệt giữa các môi trường.
- Thuận tiện trong việc mở rộng thêm các dịch vụ.
- Hỗ trợ quá trình vận hành và bảo trì.

Quy trình triển khai dự kiến:

Source Code

↓

Git/GitHub

↓

Build

↓

Testing

↓

Docker Image

↓

Docker Compose / Server

↓

Monitoring và Logging

Nếu còn thời gian, hệ thống có thể mở rộng CI/CD bằng GitHub Actions để tự động hóa quá trình Build, Test và triển khai.

**12\. Điểm nổi bật và giá trị kỹ thuật của đề tài**

Đề tài không chỉ tập trung vào việc xây dựng các chức năng CRUD mà hướng đến nghiên cứu và áp dụng một số kỹ thuật thường gặp trong hệ thống Backend thực tế:

**12.1 Cá nhân hóa trải nghiệm người dùng**

Phân tích lịch sử và hành vi tương tác để xây dựng hồ sơ sở thích và đưa ra nội dung phù hợp với từng người dùng.

**12.2 Thuật toán gợi ý**

Áp dụng thuật toán tính điểm dựa trên nhiều yếu tố để xếp hạng và đề xuất sản phẩm.

**12.3. Xử lý giao dịch và đồng thời**

Áp dụng Transaction và các cơ chế Locking để đảm bảo tính chính xác dữ liệu trong các nghiệp vụ như đặt hàng và quản lý tồn kho.

**12.4. Tối ưu cơ sở dữ liệu**

Nghiên cứu thiết kế Database, Index và phân tích Execution Plan nhằm cải thiện hiệu năng các truy vấn quan trọng.

**12.5. Xử lý bất đồng bộ**

Sử dụng RabbitMQ để xử lý các sự kiện nghiệp vụ như thông báo, gửi email và audit mà không làm ảnh hưởng đến luồng xử lý chính.

**12.6. Bảo mật nhiều lớp**

Áp dụng các giải pháp từ xác thực tài khoản, phân quyền API, kiểm soát dữ liệu đầu vào đến bảo vệ dữ liệu và môi trường triển khai.

**12.7. Tối ưu hiệu năng**

Sử dụng Redis Cache nhằm giảm tải cho cơ sở dữ liệu và cải thiện thời gian phản hồi đối với các dữ liệu được truy cập thường xuyên.

**12.8. Kiến trúc có khả năng mở rộng**

Áp dụng Modular Monolith và API-first để hệ thống có cấu trúc rõ ràng, dễ bảo trì và có khả năng mở rộng trong tương lai.

**13\. Kết quả dự kiến**

Sau khi hoàn thành, đề tài dự kiến tạo ra một nền tảng thương mại điện tử trên Web với các kết quả chính:

- Hệ thống Web thương mại điện tử có đầy đủ các chức năng nghiệp vụ chính.
- Backend RESTful API xây dựng bằng Java Spring Boot.
- Hệ thống cơ sở dữ liệu PostgreSQL được thiết kế có cấu trúc và tối ưu cho các nghiệp vụ chính.
- Cơ chế xác thực, phân quyền và bảo mật API.
- Cơ chế xử lý giao dịch và đồng thời đối với nghiệp vụ đặt hàng, tồn kho.
- Hệ thống thu thập hành vi người dùng.
- Chức năng cá nhân hóa và thuật toán gợi ý sản phẩm.
- Redis Cache hỗ trợ tối ưu hiệu năng.
- RabbitMQ xử lý bảy event đã chốt; Notification module gửi email thật qua Brevo và chỉ gửi email nghiệp vụ tới địa chỉ đã xác minh.
- Kiểm thử các chức năng và API quan trọng.
- Container hóa và triển khai hệ thống bằng Docker.
- Tài liệu API và tài liệu hướng dẫn triển khai, vận hành hệ thống.

**14\. Hướng phát triển**

Sau khi hoàn thành phạm vi chính, hệ thống có thể được nghiên cứu và mở rộng thêm:

- Tích hợp các cổng thanh toán trực tuyến.
- Xác thực hai lớp hoặc OAuth2.
- Notification realtime.
- Transactional Outbox Pattern cho các sự kiện nghiệp vụ quan trọng.
- Retry và Dead Letter Queue nâng cao.
- Machine Learning cho hệ thống gợi ý.
- Ứng dụng Mobile sử dụng lại Backend API hiện tại.
- Phân tích dữ liệu lớn và kiến trúc Lakehouse.
- Monitoring nâng cao với Prometheus và Grafana.
- CI/CD tự động hóa hoàn chỉnh.

**15\. Lĩnh vực mặt hang trên nền tảng**

Sau khi research em tính làm E-commerce về thời trang quần áo + giày + phụ kiện. Vì em xây dựng hồ sơ theo sở thích nhàn hơn chút ạ.

User A

├── Thường xem: Áo thun

├── Style: Streetwear

├── Màu: Đen

├── Brand: Nike

└── Khoảng giá: 300k - 1 triệu

Sau đó:

Recommendation Engine

↓

Gợi ý:

\- Áo Nike màu đen

\- Áo streetwear tương tự

\- Sản phẩm cùng khoảng giá

\- Sản phẩm phù hợp hành vi gần đây

Về phần dữ liệu sản phẩm để test dataset sẵn rất nhiều em có thể tìm và làm thêm 1 module import dữ liệu vào ạ

Phần demo dùng `user_events` seed theo các mẫu hành vi rõ ràng để tạo snapshot; không có màn hình onboarding chọn sở thích. Customer đã có snapshot nhận candidate cá nhân hóa; Guest và Customer cold-start dùng `rec:trending` làm pool và có session re-ranking ngắn hạn. Báo cáo phải tách kết quả synthetic khỏi bằng chứng chất lượng trên hành vi thật.

Cô xem giúp em khối lượng như thế đã ổn chưa ạ

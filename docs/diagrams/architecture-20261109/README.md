# 2.3 — Thiết kế kiến trúc hệ thống

**Cập nhật 13/11/2026:** toàn bộ **8 trang** đã được đồng bộ theo phong cách được duyệt: logo/biểu tượng SVG nhúng, nền trắng, khung nhóm nét liền, ưu tiên đường thẳng hoặc xiên. Trang tổng thể đã duyệt được giữ nguyên. [Hướng dẫn bản mới](PHONG-CACH-KIEN-TRUC-20261113.md) · [Kiểm tra bản mới](validation-logo-20261113.json). Các ghi chú về ngày rà soát phía dưới mô tả nội dung kỹ thuật của bộ kiến trúc ban đầu.

[Mở bộ 8 trang Draw.io](00-kien-truc-he-thong.drawio) bằng File → Open from → Device trên app.diagrams.net. Mỗi hình cũng có nguồn riêng bên dưới. Tất cả là đối tượng native, có thể chỉnh chữ, khung thành phần và đường nối. Lượt này không xuất SVG/PNG/PDF và không thay các tệp đã rà soát đến 2.2.6.

| Mục | Hình thiết kế | Nguồn |
|---|---|---|
| 2.3.1 | 2.3.1 Kiến trúc tổng thể | [Draw.io](231-overall.drawio) |
| 2.3.2 | 2.3.2a Bản đồ module | [Draw.io](232a-module-map.drawio) |
| 2.3.2 | 2.3.2b Phối hợp liên module | [Draw.io](232b-module-links.drawio) |
| 2.3.3 | 2.3.3 Cấu trúc và xử lý REST API | [Draw.io](233-rest-api.drawio) |
| 2.3.4 | 2.3.4a Định tuyến sự kiện RabbitMQ | [Draw.io](234a-rabbit-topology.drawio) |
| 2.3.4 | 2.3.4b Sau commit, retry và DLQ | [Draw.io](234b-rabbit-delivery.drawio) |
| 2.3.5 | 2.3.5a Xác thực và vòng đời token | [Draw.io](235a-token-lifecycle.drawio) |
| 2.3.5 | 2.3.5b Các lớp kiểm soát truy cập | [Draw.io](235b-authorization.drawio) |

## Bảng dùng trong báo cáo

- [Thiết kế REST API chính](2.3.3-thiet-ke-api.md) · [CSV](2.3.3-api-chinh.csv).
- [Ma trận phân quyền API](2.3.5-phan-quyen.md) · [CSV](2.3.5-ma-tran-quyen.csv).

## Cách đọc và giới hạn thiết kế

- Hình 2.3.1 tham khảo cách phân biệt ứng dụng, kho dữ liệu và hệ thống ngoài của C4 Container. Là góc nhìn logic; không chứng nhận sơ đồ triển khai cloud/production. Không thêm API Gateway, load balancer, replica hoặc service riêng khi source chưa có. Khung Spring Boot là một tiến trình; producer và consumer thuộc cùng ứng dụng, không mặc định là các worker deployment tách biệt.
- Hình 2.3.2a là bản đồ 12 module nghiệp vụ, admin tổng hợp và shared. Mỗi ô là module Java, không phải microservice hoặc database riêng. Thư mục support/demo không có Java nghiệp vụ nên không tạo module giả. Shared chứa hợp đồng lẫn hạ tầng cấu hình/security/messaging, không chỉ DTO.
- Hình 2.3.2b chọn các tương tác quan trọng. Order gọi PaymentFacade khi khởi tạo; Payment gọi hợp đồng callback đồng bộ do Order triển khai để cập nhật kết quả. Sự kiện RabbitMQ được phát sau commit, không thay callback giao dịch. Recommendation đọc qua các cổng theo lô, không truy cập trực tiếp repository của chủ dữ liệu.
- Có phụ thuộc Auth ↔ User trong source hiện hành; không tuyên bố kiến trúc không vòng. OrderCheckoutTransaction còn dùng AddressRepository trực tiếp. Những điểm này được giữ trong thuyết minh, không đổi ứng dụng để làm sơ đồ đẹp hơn. Đồ thị import tĩnh trong source-evidence.json khác đồ thị tương tác runtime; hình phối hợp không vẽ mọi import. Không khẳng định mọi module đều thực thi Clean/Hexagonal Architecture đầy đủ hoặc dự án cài Spring Modulith.
- Hình REST phân biệt nhóm tài nguyên với đường xử lý Security → Controller/DTO → Service → Persistence. Tiền tố URL công khai là /api/v1. POST không chỉ có nghĩa tạo tài nguyên; một số endpoint nhận bộ tiêu chí có giới hạn. Phản hồi chuẩn, phân trang, lỗi MVC và ngoại lệ callback/SSE/204 được mô tả trong bảng API.
- RabbitMQ dùng topic exchange fashionshop.events, bốn queue nghiệp vụ độc lập và các listener tương ứng. Thư điện tử/notification nhận sự kiện theo binding thực tế, không có nghĩa mọi queue đều nhận mọi sự kiện. PURCHASE/REVIEW từ giao dịch có thể đi qua MQ; ingestion VIEW/CART/WISHLIST trực tiếp không mặc nhiên đi qua MQ.
- Nhánh gợi ý từ consumer ghi nhận hành vi hệ thống và phối hợp yêu cầu làm mới. Không có bảo đảm mỗi thông điệp sẽ lập tức tính lại gợi ý hoặc đẩy gợi ý trực tiếp lên UI. SSE ở hình tổng thể chỉ dành thông báo Admin hiện có.
- Producer phát sau commit và thử tối đa 3 lần. Hết lượt gửi có thể mất sự kiện; chưa có outbox. Không vẽ publisher confirms như cơ chế đã được cấu hình trong source. Retry listener là stateless interceptor, tối đa 3 lần với backoff 1 giây nhân 2 (trần cấu hình 5 giây), rồi RejectAndDontRequeueRecoverer → DLX direct fashionshop.dlx → fashionshop.dead.queue. Không gọi đây là exactly-once hoặc bảo đảm không mất dữ liệu trong mọi sự cố.
- Có email/notification .retry queue TTL 60 giây được khai báo nhưng không có đường ứng dụng tự gửi mọi lỗi listener vào đó. Vì vậy sơ đồ không trình bày delayed retry là nhánh đang chạy mặc định. Bảng binding dưới đây ghi queue/routing key từ RabbitMQConfig, không suy từ tên gợi ý.
- Xác thực và phân quyền là hai góc nhìn khác nhau: cấp/refresh/revoke token và kiểm soát từng request. JWT mặc định 15 phút, refresh 7 ngày; giá trị có thể được override. Refresh lưu dạng băm tại PostgreSQL, không đồng nhất với dữ liệu hành vi phiên trong Redis. Logout không bảo đảm access JWT mất hiệu lực ngay. Ban/securityVersion được kiểm tra theo DB ở validator.
- Public endpoint không có nghĩa tin dữ liệu trình duyệt. ZaloPay vẫn xác minh chữ ký/đối chiếu giao dịch; có Bearer không hợp lệ có thể bị chặn ngay cả với URL permitAll. Role/ownership được kiểm tra phía máy chủ; CORS và việc ẩn nút UI không thay quyền.

## Binding sự kiện hiện hành

| Queue | Routing keys |
|---|---|
| fashionshop.email.queue | auth.email.verification.requested; auth.password.reset.requested; auth.password.changed; order.created; order.status.changed; payment.completed |
| fashionshop.notification.queue | order.created; order.status.changed; payment.completed; review.created |
| fashionshop.admin.notification.queue | order.created; payment.completed; order.return.requested; review.created; inventory.low-stock |
| fashionshop.recommendation.queue | review.created; payment.completed; order.status.changed |

## Mẫu trình bày đã tham khảo

- [C4 Container](https://c4model.com/diagrams/container) và [thư viện C4 của Draw.io](https://www.drawio.com/docs/diagram-types/c4-modelling/): ranh giới ứng dụng, thành phần và nhãn kết nối. Mượn cách tổ chức, không nhận toàn bộ ký pháp C4 hoặc thêm thành phần từ mẫu.
- [Spring Modulith — Fundamentals](https://docs.spring.io/spring-modulith/reference/fundamentals.html): module có giao diện công khai, phần nội bộ và quan hệ yêu cầu/cung cấp; không phải tuyên bố có dependency thư viện này trong pom.
- [Microsoft Web API design](https://learn.microsoft.com/en-us/azure/architecture/best-practices/api-design): thiết kế tài nguyên và hợp đồng HTTP.
- [RabbitMQ Topics](https://www.rabbitmq.com/tutorials/tutorial-five-spring-amqp), [acknowledgements/confirms](https://www.rabbitmq.com/docs/confirms), [DLX](https://www.rabbitmq.com/docs/dlx): phân biệt định tuyến, xử lý và dead-lettering. Các tính năng của phiên bản tài liệu mới không tự trở thành cấu hình hiện có của dự án.
- [Spring Security Architecture](https://docs.spring.io/spring-security/reference/servlet/architecture.html): vị trí filter chain và kiểm soát yêu cầu; đối chiếu SecurityConfig/JwtConfig/UserSecurityTokenValidator thực tế.

## Kiểm tra

Đối chiếu tĩnh mã nguồn ngày 09/11/2026. Bộ tạo kiểm tra 14 package có mã Java, từng route được chọn với annotation controller, số trang, XML, ID, parent, đầu nối, font tối thiểu 16, kích thước, hộp không đè nhau và đường nối không xuyên hộp khác. Các thành phần có tiêu đề/nội dung là nhóm native có thể di chuyển cùng nhau. [Kết quả](validation.json) · [Bằng chứng source và hash bảo vệ](source-evidence.json).

Chỉ sinh XML và bảng Markdown/CSV; không render hình, không chạy ứng dụng và chưa thử import/export bằng giao diện web. Những kiểm tra trên không thay bằng chứng runtime. Không sửa Java/React/cấu hình/DB hoặc các sơ đồ cũ. Tên hình/chú thích đặt trong Word; canvas chỉ giữ tên vùng và nội dung thành phần.

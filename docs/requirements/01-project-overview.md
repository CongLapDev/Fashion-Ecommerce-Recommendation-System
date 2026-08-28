# 01 — Tổng quan dự án

**Fashion E-Commerce System tích hợp Personalization & Recommendation**

> **Tác giả:** Hoàng Công Lập (22CN2 — 2255010122)
> **Ngày:** 2026-08-26
> **Phiên bản:** 2.1 (final — đồng bộ kiến trúc report-ready)
> **Tham chiếu:** [mo-ta-do-an.md](../mo-ta-do-an.md) · [detailed_design.md](../detailed_design.md)

---

## 1. Hệ thống là gì?

Fashion E-Commerce là nền tảng TMĐT trên Web chuyên về thời trang (quần áo, giày, phụ kiện), cung cấp các chức năng mua sắm trực tuyến từ tìm kiếm, xem sản phẩm, đặt hàng đến thanh toán. Điểm nhấn là **cá nhân hóa trải nghiệm** và **hệ thống gợi ý sản phẩm** dựa trên thu thập hành vi người dùng và thuật toán tính điểm đa yếu tố.

---

## 2. Ai sử dụng?

| Actor                    | Vai trò                                                                            |
| ------------------------ | ---------------------------------------------------------------------------------- |
| **Guest**                | Chưa đăng nhập — xem sản phẩm, tìm kiếm, lọc, đăng ký tài khoản, nhận danh sách trending dùng chung |
| **Customer**             | Đã đăng nhập — mua hàng, quản lý đơn, đánh giá, nhận gợi ý cá nhân hóa             |
| **Admin**                | Quản trị viên — quản lý toàn bộ hệ thống (sản phẩm, đơn hàng, người dùng, báo cáo) |
| **ZaloPay** _(External)_ | Cổng thanh toán bên thứ ba — tạo thanh toán, gửi webhook kết quả; query dùng để đối soát dự phòng |

---

## 3. Giải quyết vấn đề gì?

- **Pain point:** Trải nghiệm mua sắm trên TMĐT phổ biến thiếu cá nhân hóa — người dùng phải tự tìm kiếm giữa hàng ngàn sản phẩm, không có gợi ý phù hợp sở thích cá nhân.
- **Mục tiêu chính:**
  - Xây dựng hệ thống TMĐT đầy đủ chức năng với kiến trúc chuẩn, bảo mật nhiều lớp.
  - Thu thập hành vi người dùng (xem, tìm kiếm, thêm giỏ hàng, mua, đánh giá) để xây dựng hồ sơ sở thích.
  - Áp dụng thuật toán tính điểm đa yếu tố theo category, brand, interaction, popularity và rating; price và recent context là multiplier, còn inventory là hard filter trước scoring.
  - Xử lý bất đồng bộ với RabbitMQ để giảm thời gian chờ và tách nghiệp vụ phụ.

---

## 4. Phạm vi đồ án

Xây dựng hệ thống TMĐT thời trang trên Web gồm **Backend RESTful API** (Java Spring Boot) và **Frontend SPA** (React + TypeScript). Phạm vi bao gồm:

- Chức năng TMĐT cơ bản: sản phẩm, giỏ hàng, đặt hàng, thanh toán (COD + ZaloPay sandbox).
- Hệ thống gợi ý sản phẩm dựa trên rule-based scoring (không dùng Machine Learning).
- Xử lý bất đồng bộ với RabbitMQ cho email và thông báo.
- Container hóa và triển khai bằng Docker Compose.
- Kiểm thử các chức năng và API quan trọng.

---

## 5. Must Have

### 5.1 Customer

- Đăng ký bằng email, nhận link xác minh qua Brevo SMTP và chỉ được đăng nhập sau khi xác minh; đăng nhập Google, đăng xuất (JWT Access Token + Refresh Token)
- Quên mật khẩu / đặt lại mật khẩu qua email
- Quản lý thông tin cá nhân và địa chỉ giao hàng
- Duyệt, tìm kiếm, lọc, sắp xếp sản phẩm (danh mục, thương hiệu, giá, giới tính, style)
- Xem chi tiết sản phẩm (biến thể, hình ảnh, đánh giá)
- Thêm / cập nhật / xóa sản phẩm trong giỏ hàng
- Thêm / xóa sản phẩm khỏi danh sách yêu thích; chuyển từ wishlist sang cart
- Đặt hàng từ giỏ hàng (kiểm tra tồn kho, áp dụng coupon, chọn phương thức vận chuyển)
- Thanh toán **COD** và **ZaloPay** (tạo order → redirect → nhận webhook kết quả)
- Theo dõi lịch sử đơn hàng, xem chi tiết đơn, trạng thái đơn hàng, hủy đơn theo điều kiện
- Viết đánh giá sản phẩm (sau khi mua)
- Xem thông báo trong ứng dụng
- Nhận danh sách gợi ý cá nhân hóa và sản phẩm tương tự

### 5.2 Admin

- CRUD sản phẩm, biến thể, hình ảnh
- CRUD danh mục (categories) và thương hiệu (brands)
- Quản lý tồn kho: cập nhật số lượng, xem sản phẩm sắp hết
- Quản lý đơn hàng: xem danh sách, cập nhật trạng thái (theo state machine ở §5.4)
- Quản lý người dùng: xem danh sách, khóa / kích hoạt tài khoản
- CRUD mã giảm giá (coupons)
- Kiểm duyệt đánh giá sản phẩm (approve / reject)
- Dashboard tổng quan: thống kê đơn hàng, doanh thu, người dùng, sản phẩm bán chạy, sản phẩm sắp hết, số tài khoản đăng ký, tổng số sản phẩm, tổng user

### 5.3 System

- Xác thực và phân quyền bằng JWT + Spring Security (ROLE_CUSTOMER, ROLE_ADMIN)
- Kiểm soát quyền truy cập API theo Role & Permission
- Rate Limiting trên auth endpoints
- Ghi nhận sự kiện bảo mật quan trọng (security audit logs)
- Transaction + Pessimistic Locking cho nghiệp vụ đặt hàng / tồn kho
- **Tích hợp ZaloPay sandbox:** bảng `payment_transactions`, create order API, webhook xác nhận kết quả; query status API dành cho reconciliation (Should Have)
- **Tính phí vận chuyển theo rule cố định** (xem §5.5)
- **Thu thập hành vi cho cả Customer (`user_id`) và Guest (`session_id`)**, merge event khi Guest đăng nhập thành công; đăng ký email/password chỉ merge ở lần đăng nhập đầu tiên sau xác minh, còn Google login merge ngay
- Xác minh email bằng link dùng một lần trước login; tự động xóa tài khoản chưa xác minh sau 7 ngày
- Gửi email thật bằng Brevo SMTP qua RabbitMQ (xác minh email, reset/thay đổi mật khẩu, xác nhận đơn hàng, thay đổi trạng thái). Ngoài email xác minh, Notification chỉ gửi mail nghiệp vụ đến địa chỉ đã xác minh
- Tạo thông báo trong ứng dụng khi có sự kiện liên quan
- Caching bằng Redis (dữ liệu truy cập thường xuyên + kết quả gợi ý)
- Lưu trữ hình ảnh trên **Cloudinary**
- Container hóa (Docker + Docker Compose)
- API documentation (OpenAPI / Swagger UI)
- Logging (SLF4J + Logback)
- Health check (Spring Boot Actuator)
- DB schema migration (Flyway)

### 5.4 Order Status — Enum chuẩn & điều kiện chuyển trạng thái

**Luồng chính:**

```
PENDING → CONFIRMED → PROCESSING → SHIPPED → DELIVERED
```

**Nhánh phụ:** `CANCELLED`. Hai chuyển trạng thái `DELIVERED → COMPLETED` và `DELIVERED → RETURNED` thuộc **Should Have**.

> **Quy ước đã chốt:** Enum chuẩn dùng **`SHIPPED`** (dạng quá khứ, đồng nhất với `DELIVERED`/`CANCELLED`).

**Bảng chuyển trạng thái hợp lệ:**

| Trạng thái hiện tại | Cho phép chuyển sang            | Ai được chuyển    |
| ------------------- | ------------------------------- | ----------------- |
| `PENDING`           | `CONFIRMED`, `CANCELLED`        | Admin / Customer¹ |
| `CONFIRMED`         | `PROCESSING`, `CANCELLED`       | Admin / Customer¹ |
| `PROCESSING`        | `SHIPPED`                       | Admin             |
| `SHIPPED`           | `DELIVERED`                     | Admin             |
| `DELIVERED`         | `COMPLETED`², `RETURNED`²       | Admin / System²   |
| `COMPLETED`         | — _(terminal)_                  | —                 |
| `CANCELLED`         | — _(terminal)_                  | —                 |
| `RETURNED`          | — _(terminal)_                  | —                 |

¹ Customer chỉ được chuyển sang `CANCELLED`.
² Các transition sau giao hàng là Should Have: `DELIVERED → COMPLETED` có thể do Admin hoặc tác vụ `@Scheduled`; `DELIVERED → RETURNED` do Admin xử lý.

**Điều kiện hủy đơn (`CANCELLED`):**

- Chỉ được hủy khi trạng thái hiện tại **∈ {`PENDING`, `CONFIRMED`}** (tức `<= CONFIRMED`).
- Từ `PROCESSING` trở đi **không được hủy** — đơn đã vào quy trình đóng gói/giao hàng.
- Khi hủy: hoàn lại tồn kho (`reserved_quantity`), ghi `order_status_history`, gửi thông báo.
- Nếu đơn đã `PAID` qua ZaloPay: đánh dấu `payment_status = REFUNDED` (hoàn tiền thủ công, ngoài phạm vi hệ thống).

**Điều kiện trả hàng (`RETURNED`):**

- Chỉ từ `DELIVERED`, do Admin thao tác.
- Hoàn lại tồn kho, `payment_status = REFUNDED`.
- Mức độ: giữ giá trị enum để thiết kế có thể mở rộng, nhưng transition và luồng xử lý là **Should Have**, không thuộc core flow.

### 5.5 Shipping Fee — Rule cố định

Hệ thống **không** tích hợp đơn vị vận chuyển thật. Phí ship tính theo rule cố định dựa trên `shipping_method`:

| Phương thức | Phí cố định  | Thời gian dự kiến |
| ----------- | ------------ | ----------------- |
| `STANDARD`  | **30.000 đ** | 3–5 ngày          |
| `EXPRESS`   | **50.000 đ** | 1–2 ngày          |

**Miễn phí ship:**

- `STANDARD` **miễn phí** khi `subtotal >= 500.000 đ`.
- `EXPRESS` **luôn** thu phí 50.000 đ, không áp dụng miễn phí.

**Công thức tính tổng đơn:**

```
subtotal        = Σ (unit_price_snapshot × quantity)
shipping_fee    = resolveShippingFee(shipping_method, subtotal)
discount_amount = coupon applied on subtotal
total_amount    = subtotal + shipping_fee − discount_amount
```

> Ngưỡng miễn phí tính trên `subtotal` (trước giảm giá), không tính trên `total_amount` — tránh việc coupon làm mất quyền freeship.
> Các giá trị 30.000 / 50.000 / 500.000 được cấu hình qua `application.yml` (`app.shipping.*`) để dễ điều chỉnh khi demo.

### 5.6 Recommendation Scoring và Fallback

> **Phạm vi đã chốt:** Customer có preference snapshot chạy weighted scoring; Guest và Customer cold-start chỉ nhận danh sách trending dùng chung, không chạy weighted scoring engine.

**Công thức scoring chuẩn duy nhất:**

```text
score = 0.30 × categoryMatch
      + 0.20 × brandMatch
      + 0.20 × interaction
      + 0.15 × popularity
      + 0.15 × rating

final_score = score × priceMatchMultiplier × recentContextBoost
```

- `categoryMatch`, `brandMatch`, `interaction`, `popularity` và `rating` phải được chuẩn hóa về thang `0..1` trước khi nhân trọng số.
- `priceMatchMultiplier` điều chỉnh theo khoảng giá sở thích.
- `recentContextBoost = 1.3` khi category của product thuộc 5 lượt xem gần nhất trong 1 giờ; các trường hợp khác dùng `1.0`. Đây là multiplier của `final_score`, không phải thành phần cộng trong `score`.
- Product không `ACTIVE` hoặc không còn tồn kho khả dụng bị loại bằng hard filter **trước khi scoring**. Inventory không nằm trong công thức và không được dùng để trừ điểm.

**Cơ chế:**

1. **Tracking:** Bảng behavior event (`user_events`) có thêm cột `session_id` (nullable) song song với `user_id` (chuyển thành nullable). Guest gửi event kèm `session_id`; Customer gửi kèm `user_id`.
2. **Gợi ý cho Guest:** Chỉ trả danh sách trending từ `rec:trending` với TTL 15 phút; danh sách này chỉ gồm product `ACTIVE` còn tồn kho khả dụng. Không tính `user_preference_snapshots`, không chạy weighted scoring và không diversity re-ranking.
3. **Customer cold-start:** Khi chưa có behavior data hoặc preference snapshot, dùng cùng danh sách `rec:trending`; không có onboarding preference hoặc partial personalization.
4. **Merge sau xác thực thành công:** Khi Guest password-login với email đã verify hoặc Google-login thành công, hệ thống gán `user_id` cho toàn bộ event có `session_id` tương ứng (`UPDATE user_events SET user_id = ? WHERE session_id = ? AND user_id IS NULL`). Registration chưa merge vì account chưa được xác minh.
5. **Ràng buộc dữ liệu:** Mỗi event phải có ít nhất một trong hai — `user_id` hoặc `session_id` (CHECK constraint).
6. **Tính snapshot và áp dụng scoring:** Job `@Scheduled` mỗi 6 giờ chỉ đọc `user_events` và UPSERT `user_preference_snapshots`; không có trigger tự động theo số lượng event. Để vận hành và demo, Admin có thể chọn một User rồi gọi `POST /api/v1/admin/recommendations/users/{userId}/recompute`; endpoint đồng bộ dùng chung `PreferenceComputationService` với scheduler, UPSERT snapshot hoặc giữ cold-start nếu không có event hợp lệ, rồi xóa `rec:{userId}` sau commit thành công. Hai trigger tạo cùng cấu trúc snapshot chuẩn hóa; request personalized kế tiếp luôn chạy công thức scoring duy nhất ở trên, không có thuật toán riêng cho manual recompute.
7. **Đo lường Should Have:** Impression/click chỉ ghi `recommendation_logs` cho Customer ở nhánh độc lập, không block core response và không làm input cho snapshot, candidate hoặc scoring. Guest không ghi log này.

**Giới hạn đã biết (nêu rõ trong báo cáo):**

- Guest không có hồ sơ sở thích riêng → gợi ý giống nhau giữa các Guest.
- `session_id` do frontend sinh và lưu ở `localStorage`/cookie, mất khi user xóa storage.
- Không cross-device tracking cho Guest.

---

## 6. Should Have

_Làm nếu còn thời gian, không bắt buộc:_

- Luồng xử lý trả hàng (`RETURNED`) chi tiết — quy trình duyệt, hoàn tiền, hoàn kho
- Tự động chuyển `DELIVERED → COMPLETED` sau N ngày (`@Scheduled`)
- Retry và Dead Letter Queue nâng cao cho RabbitMQ
- Xác thực hai lớp (2FA) cho tài khoản Admin
- Transactional Outbox Pattern cho sự kiện nghiệp vụ quan trọng
- Prometheus + Grafana cho monitoring
- CI/CD tự động hóa bằng GitHub Actions
- Testcontainers cho integration test
- Polling tự động đối soát trạng thái thanh toán ZaloPay khi webhook bị trễ/không tới (`@Scheduled` reconciliation fallback)
- Seed data script Python để demo và test recommendation
- Impression / Click tracking và CTR dashboard cho Customer; `recommendation_logs` độc lập với pipeline tính gợi ý

---

## 7. Out of Scope

_Không làm trong đồ án này:_

| Loại                             | Chi tiết                                                                                     |
| -------------------------------- | -------------------------------------------------------------------------------------------- |
| Multi-vendor / Marketplace       | Không hỗ trợ nhiều người bán                                                                 |
| Multi-currency                   | Chỉ hỗ trợ VND                                                                               |
| Payment gateway production       | ZaloPay chỉ ở mức **sandbox**; không tích hợp VNPay, MoMo, thẻ quốc tế                       |
| Hoàn tiền tự động                | `REFUNDED` chỉ là trạng thái ghi nhận — không gọi Refund API của ZaloPay                     |
| Mobile app                       | Không phát triển iOS/Android — backend API có thể tái sử dụng sau                            |
| ML/AI Recommendation             | Gợi ý dựa trên rule-based scoring, không dùng mô hình học máy                                 |
| Personalized rec cho Guest       | Guest chỉ nhận `rec:trending`, không có hồ sơ sở thích riêng                                  |
| Personalized ranking trong Search | Kết quả search hiển thị theo relevance cơ bản (text match + filter), không dùng personalized scoring |
| Data Lakehouse / Big Data        | Không xây dựng module phân tích dữ liệu lớn                                                  |
| Real-time notification           | Không dùng WebSocket/SSE — hiển thị khi user fetch                                            |
| i18n                             | Không hỗ trợ đa ngôn ngữ                                                                     |
| SEO server-side rendering        | Frontend là SPA client-side rendering                                                        |
| Full-text search engine          | Không dùng Elasticsearch/Meilisearch — dùng PostgreSQL tsvector                              |
| Shipping carrier integration     | Không tích hợp GHN/GHTK/ViettelPost — phí ship theo rule cố định (§5.5), không tracking vận đơn |
| Tính phí ship theo địa lý        | Không tính phí theo tỉnh/thành, khối lượng hay kích thước                                     |
| Self-hosted object storage       | Không dùng MinIO — chốt Cloudinary                                                           |
| Inventory reservation timeout    | Không tự động release tồn kho reserved sau thời gian chờ                                      |
| Cross-device Guest tracking      | `session_id` chỉ trong phạm vi 1 browser / 1 phiên                                            |
| Wholesale / B2B                  | Không hỗ trợ giá sỉ                                                                          |
| Subscription / Membership        | Không có hệ thống thành viên trả phí                                                         |

---

## 8. Công nghệ chính

| Layer                | Công nghệ                                                                                                            |
| -------------------- | -------------------------------------------------------------------------------------------------------------------- |
| **Backend**          | Java 21, Spring Boot 3 (Web, Security, Data JPA, Validation, Cache, Scheduling), Maven, Hibernate, MapStruct, Lombok  |
| **Frontend**         | React + TypeScript + Vite                                                                                            |
| **Database**         | PostgreSQL 16                                                                                                        |
| **Cache**            | Redis 7                                                                                                              |
| **Message Queue**    | RabbitMQ 3.13                                                                                                        |
| **Email Delivery**   | Brevo SMTP (`smtp-relay.brevo.com:587`, STARTTLS) qua Spring Mail và RabbitMQ                                       |
| **File Storage**     | **Cloudinary** _(đã chốt — bỏ MinIO)_                                                                                |
| **Payment Gateway**  | **ZaloPay Sandbox** _(Must Have)_                                                                                    |
| **API Docs**         | OpenAPI / Swagger UI                                                                                                 |
| **Logging**          | SLF4J + Logback                                                                                                      |
| **Monitoring**       | Spring Boot Actuator                                                                                                 |
| **DB Migration**     | Flyway                                                                                                               |
| **Testing**          | JUnit 5, Mockito, Spring Boot Test, Integration Test                                                                 |
| **Containerization** | Docker + Docker Compose                                                                                              |
| **Dev Tools**        | IntelliJ IDEA, VS Code, Git/GitHub, Postman/Bruno, DBeaver/DataGrip, Docker Desktop                                  |

**Cấu hình cần cho demo (qua Environment Variables / `.env`):**

| Biến                       | Mục đích                        |
| -------------------------- | ------------------------------- |
| `ZALOPAY_APP_ID`           | ZaloPay sandbox App ID          |
| `ZALOPAY_KEY1`             | Key tạo MAC khi create order    |
| `ZALOPAY_KEY2`             | Key verify callback / query     |
| `ZALOPAY_ENDPOINT`         | Sandbox base URL                |
| `CLOUDINARY_CLOUD_NAME`    | Cloudinary cloud name           |
| `CLOUDINARY_API_KEY`       | Cloudinary API key              |
| `CLOUDINARY_API_SECRET`    | Cloudinary API secret           |
| `GOOGLE_OAUTH_CLIENT_ID`   | Google login client ID          |
| `GOOGLE_OAUTH_CLIENT_SECRET` | Google login client secret    |
| `MAIL_HOST`                 | Brevo SMTP host (`smtp-relay.brevo.com`) |
| `MAIL_PORT`                 | Brevo SMTP submission port (`587`) |
| `MAIL_USERNAME`             | Brevo SMTP login |
| `MAIL_PASSWORD`             | Brevo SMTP key, lưu như secret |
| `MAIL_FROM`                 | Sender đã được xác minh trên Brevo |
| `FRONTEND_BASE_URL`         | Base URL để tạo link `/verify-email?token=...` |

---

## 9. Kiến trúc chính

Hệ thống phát triển theo kiến trúc **Modular Monolith** với cấu trúc phân tầng (layered). Mỗi module nghiệp vụ (Auth, User, Product, Cart, Order, Payment, Recommendation, Notification, Admin, …) được tổ chức riêng biệt theo chiều dọc (vertical slice) với các lớp **Controller → Service → Repository**, dễ bảo trì và có khả năng tách microservice sau này.

Thiết kế **API-first** — Backend RESTful API phục vụ riêng, Frontend SPA giao tiếp qua HTTP/JSON. API có thể tái sử dụng cho nhiều client khác nhau mà không phụ thuộc giao diện.

Container hóa bằng Docker Compose gồm các dịch vụ: Web Frontend, Spring Boot Backend, PostgreSQL, Redis, RabbitMQ. Cloudinary, Google Identity, ZaloPay Sandbox và Brevo SMTP là các dịch vụ ngoài, không container hóa.

---

*Phiên bản tài liệu: 2.1 (bản cuối) — 2026-08-27*

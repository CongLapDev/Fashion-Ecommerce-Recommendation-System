# Báo cáo tổng hợp kiểm thử HCL Fashion E-Commerce

Ngày lập: **23/10/2026**. Nhánh đối chiếu: **`feature/admin-catalog-refactor`**. Mốc mã nguồn: **`d123adf97a164bb2c01553a1813f64fce2bdf1c8`**.

Tài liệu tập trung mô tả toàn bộ test tự động và script nghiệm thu hiện có để làm nguồn viết chương kiểm thử của đồ án. Đây là **báo cáo kiểm kê source và tổng hợp bằng chứng đã có**, không phải biên bản vừa chạy lại toàn bộ hệ thống. Các kết quả thực thi được ghi riêng theo thời điểm và phạm vi. Không suy ra độ phủ mã nguồn, mức sẵn sàng production hay hiệu quả gợi ý trên người dùng thật từ số lượng test.

## Mục lục

- [1. Phạm vi và cách đọc](#scope)
- [2. Chiến lược và cách phân loại](#strategy)
- [3. Công cụ, môi trường và thành phần giả lập](#environment)
- [4. Tổng kiểm kê](#inventory)
- [5. Ma trận nghiệp vụ và kỹ thuật kiểm thử](#matrix)
- [6. Các kịch bản tiêu biểu dùng cho đồ án](#examples)
- [7. Danh mục đầy đủ test backend](#backend)
- [8. Danh mục đầy đủ test frontend](#frontend)
- [9. Browser smoke, acceptance và audit](#acceptance)
- [10. Hướng dẫn chạy và thu thập bằng chứng](#execution)
- [11. Kết quả thực thi đã được ghi nhận](#evidence)
- [12. Giới hạn và phần nên bổ sung](#limitations)
- [13. Cách sử dụng khi viết báo cáo đồ án](#thesis)
- [14. Cách cập nhật tài liệu](#maintenance)

<a id="scope"></a>

## 1. Phạm vi và cách đọc

Phạm vi kiểm kê:

1. Mọi phương thức có annotation JUnit kiểm thử trong `backend/src/test/java`: bao gồm unit, controller, integration, test với PostgreSQL/Redis và test opt-in.
2. Mọi khai báo `it`/`test`, bao gồm `.each(...)`, trong `frontend/src/test/*.test.ts(x)`.
3. Script trong `scripts/acceptance/`, browser harness Catalog và PowerShell smoke Review.
4. Cấu hình Maven/Vitest, profile test, fixture hỗ trợ và các báo cáo nghiệm thu được lưu trong repo.

Không đếm helper, fixture, `beforeEach`, cấu hình test hoặc file ảnh là một test case. Không lấy thư mục build, `node_modules`, mã trong skill, file backup hay báo cáo dữ liệu crawl làm test sản phẩm. Script seed/crawl và `qa-report.js` kiểm tra chất lượng dữ liệu không được cộng vào số JUnit/Vitest; chúng phục vụ chuẩn bị/kiểm tra dữ liệu, không thay thế nghiệm thu ứng dụng.

Các trạng thái trong báo cáo:

| Nhãn | Ý nghĩa |
|---|---|
| Có trong source | Đã xác nhận tồn tại test và ý định kiểm tra qua mã; chưa đồng nghĩa vừa chạy đạt |
| Kết quả theo mốc | Có báo cáo/log của một lần chạy xác định; không tự áp dụng cho commit hoặc môi trường khác |
| Opt-in | Chỉ chạy khi bật điều kiện; thường bị bỏ qua trong regression thông thường |
| Đề xuất | Chưa có bằng chứng đã triển khai/đạt; không trình bày thành kết quả của đồ án |

Tên method và tiêu đề test trong danh mục giữ nguyên tiếng Anh để tra cứu chính xác trong IDE. Mỗi lớp/file có mô tả tiếng Việt về nội dung và môi trường. Một method có thể chứa nhiều assertion; một method tham số hóa có thể sinh nhiều ca thực thi. Các số này không được cộng lẫn nhau.

<a id="strategy"></a>

## 2. Chiến lược và cách phân loại

### 2.1. Hộp đen, hộp trắng và hộp xám

Đây là các góc nhìn về kiến thức nội bộ và cách thiết kế/quan sát test, không phải tên framework.

| Góc nhìn | Tiêu chí áp dụng trong dự án | Ví dụ |
|---|---|---|
| Hộp đen — HD | Cấp dữ liệu vào giao diện/API, đối chiếu hành vi với yêu cầu; không cần biết cách cài đặt thuật toán | Khách không được gọi API Admin; nhập lý do trống bị từ chối; chọn màu đổi ảnh |
| Hộp trắng — HT | Test chủ động kiểm tra nhánh, thứ tự tương tác, công thức hoặc cơ chế xử lý bên trong | Mockito `inOrder` kiểm tra Order → Return → Inventory → Coupon; kiểm tra producer chỉ chạy sau commit |
| Hộp xám — HX | Thao tác qua public boundary nhưng có thiết lập/đối soát nội bộ, mock, database hoặc cache | Browser gửi yêu cầu hoàn rồi kiểm tra receipt trong DB; MockMvc phối hợp repository và mock provider |

Một file có thể kết hợp nhiều góc nhìn. Dùng Mockito không tự động làm mọi assertion thành hộp trắng; kiểm tra đầu ra service vẫn có thể theo đặc tả nghiệp vụ. Ngược lại, dùng Chrome không tự động biến toàn bộ harness thành hộp đen: các script acceptance còn seed/đọc DB và Redis nên tổng thể thiên về hộp xám. Báo cáo dùng cách ghi “HT/HX” hoặc “HD ở boundary, HX khi cô lập/đối soát” thay vì gán nhãn tuyệt đối.

### 2.2. Mức kiểm thử

| Mức | Phạm vi trong repo | Giới hạn |
|---|---|---|
| Unit/domain | Entity, state machine, signer, công thức, helper, service với dependency giả lập | Không chứng minh SQL, khóa DB hoặc provider thật |
| Component/controller | React component/hook; HTTP contract bằng MockMvc với service có thể được mock | Happy DOM không phải Chrome; MockMvc không dùng socket HTTP thật |
| Integration | Service + persistence + transaction; PostgreSQL/Redis container; nhiều lớp Spring | Có thể vẫn mock messaging/mail/gateway |
| System/acceptance | Frontend + backend đóng gói + PostgreSQL/Redis + trình duyệt; đối soát nghiệp vụ | Phạm vi provider và dữ liệu giới hạn theo từng script |
| Smoke/regression | Smoke chọn chu trình chính; regression chạy lại các ca đã có | Smoke không phải kiểm thử toàn bộ tổ hợp giao diện và nghiệp vụ |

“Unit/integration/E2E” và “hộp đen/trắng/xám” là hai trục độc lập. Tương tự, “chức năng/bảo mật/hiệu năng” là mục tiêu kiểm thử, còn “tự động/thủ công” là cách thực hiện. Không cộng các nhóm giao nhau thành tỷ lệ phần trăm phân loại.

### 2.3. Kỹ thuật đã hiện diện

- Phân vùng tương đương: khách/admin/guest; đơn đã giao/chưa giao; đã trả tiền/chưa trả; sản phẩm active/inactive; dữ liệu hợp lệ/không hợp lệ.
- Giá trị biên: cửa sổ hoàn đúng7 ngày và vượt biên; file ảnh đúng8MiB và vượt giới hạn; mốc bắt đầu/hết hạn coupon; TTL/cooldown; thời gian/diện tích hiển thị telemetry.
- Chuyển trạng thái: đơn hàng, payment, return và review; transition hợp lệ, không hợp lệ và gọi lại cùng trạng thái.
- Tổ hợp điều kiện: status × paymentStatus × quyền sở hữu × thời điểm; kiểm tra các tổ hợp thể hiện trong source, chưa tuyên bố decision-table coverage đầy đủ.
- Đồng thời: nhiều yêu cầu tranh cùng kho/coupon, approve/reject, khóa chéo admin, callback/hủy đơn và refresh/ban.
- Idempotency: request lặp, callback lặp, receipt, xử lý lại message và retry telemetry.
- Transaction/fault injection: chủ động gây lỗi bước sau để kiểm tra rollback/bù trừ; kiểm tra after-commit.
- Mô phỏng thời gian: `Clock.fixed`, fake timers và sự kiện tab ẩn/hiện; không dùng thời gian chờ thật cho mọi test nhỏ.
- Thứ tự và tính ổn định: tie-break UUID, thứ tự ranking, nhóm variant, thứ tự khóa và single-flight.
- Bất biến đối soát: tổng tiền, số lượng kho, reservedQuantity, usedCount, doanh thu SALE/RETURN, CTR cohort.

<a id="environment"></a>

## 3. Công cụ, môi trường và thành phần giả lập

### 3.1. Backend

Nguồn cấu hình: [pom.xml](../../backend/pom.xml), [application-test.yml](../../backend/src/test/resources/application-test.yml), [TestMessagingConfig.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/TestMessagingConfig.java).

| Công cụ | Vai trò |
|---|---|
| JUnit Jupiter | Khai báo test, lifecycle, test tham số hóa, điều kiện bật riêng |
| AssertJ | So sánh đầu ra, exception, collection và trạng thái |
| Mockito / Spring MockitoBean / SpyBean | Cô lập dependency; theo dõi số lần/thứ tự gọi; gây lỗi có kiểm soát |
| Spring Boot Test / MockMvc / Spring Security Test | Nạp context, kiểm tra routing, request validation, role và HTTP contract |
| H2 | Database trong RAM cho một số Spring test, không thay thế hoàn toàn PostgreSQL |
| Testcontainers | Chạy PostgreSQL16 và Redis7 thật trong Docker ở các lớp có khai báo |
| TransactionTemplate / JdbcTemplate / JPA | Tạo transaction độc lập, đọc dữ liệu đối soát, kiểm tra rollback và concurrency |
| Maven Surefire | Chạy JUnit trong lifecycle `test`/`verify`; XML kết quả ở `backend/target/surefire-reports` |

Profile `test` mặc định dùng H2 PostgreSQL mode, Hibernate `create-drop`, Flyway tắt, expiration scheduler tắt và cấu hình test riêng. Các lớp PostgreSQL ghi đè datasource, thường bật Flyway và `ddl-auto=validate`; cần đọc `DynamicPropertySource` của đúng lớp. H2 mode không chứng minh migration PostgreSQL hay lock semantics của PostgreSQL đã đúng.

`TestMessagingConfig` cung cấp mock `RabbitTemplate`, `JavaMailSender`, `StringRedisTemplate` và Google verifier. Một số lớp chủ động thay Redis bằng kết nối thật. Không suy ra “integration” có nghĩa mọi thành phần đều thật. Cấu hình listener mặc định tắt cũng không bảo đảm toàn bộ context không chạm broker: custom listener có thể yêu cầu RabbitMQ/topology. Các gate lịch sử đã ghi nhận phụ thuộc này.

### 3.2. Frontend

Nguồn: [package.json](../../frontend/package.json), [vite.config.ts](../../frontend/vite.config.ts), [setup.ts](../../frontend/src/test/setup.ts).

| Công cụ | Vai trò |
|---|---|
| Vitest | Chạy test, mock API/module, spy, fake timers |
| React Testing Library | Render component/hook, truy vấn theo role/label, mô phỏng input/click, chờ trạng thái bất đồng bộ |
| jest-dom | Assertion DOM: visible, disabled, value, accessible name, focus |
| Happy DOM | Mô phỏng môi trường DOM cho test nhanh; không thực hiện layout/render như Chrome |
| MemoryRouter / AuthContext fixture | Kiểm tra route, đăng nhập, đổi tài khoản và response cũ |
| TypeScript / ESLint / Vite build | Kiểm tra kiểu, quy tắc và đóng gói; đây là cổng kiểm tra tĩnh/build, không phải test case nghiệp vụ |

Test setup để trống Google client ID, tránh tự tải GIS SDK từ cấu hình local. Các test UI thường mock API; click thành công và payload đúng không chứng minh backend/provider đã thực hiện thật. Happy DOM không đáng tin để đo khoảng trống, crop ảnh, sticky header hoặc responsive như trình duyệt thật.

### 3.3. Browser và acceptance

Root [package.json](../../package.json) có `puppeteer-core`, `pg` và các dependency hỗ trợ script. Puppeteer-core điều khiển Chrome được cài trên máy, không tự bảo đảm có browser binary. `CHROME_PATH` có thể ghi đè đường dẫn mặc định của harness.

- **CatalogBrowserSmokeTest:** Chrome → Vite → HTTP Spring Boot thật → service/JPA → H2 riêng. ImageStorage và messaging/mail dùng test doubles. Kịch bản ảnh legacy có đọc CDN thật; điều này không đồng nghĩa upload Cloudinary thật.
- **Script acceptance Phase11:** khởi động ứng dụng đóng gói, PostgreSQL16/Redis7 riêng, RabbitMQ vhost riêng trên broker có sẵn; chạy API/Chrome và đối soát dữ liệu. Một số tính năng provider được tắt theo cấu hình harness; không suy ra Google/Brevo/ZaloPay thật đều đã được nghiệm thu.
- **ZaloPay sandbox smoke:** gọi gateway sandbox thật khi bật; ca create tạo URL để hoàn tất bên ngoài, ca query cần giao dịch đã hoàn tất. Chưa tự nhập toàn bộ nhóm thẻ trên hosted page.
- **Benchmark Recommendation:** dùng database clone cố định và Redis DB riêng, đo SQL/thời gian compute/batch; không phải tải nhiều người dùng đồng thời trên production.

<a id="inventory"></a>

## 4. Tổng kiểm kê tại mốc source

| Đơn vị kiểm kê | Số lượng | Cách hiểu |
|---|---:|---|
| Lớp backend có method test | 95 | Không cộng TestMessagingConfig/helper H2 |
| Phương thức JUnit khai báo | 455 | Có4 method tham số hóa; chưa mở rộng từng bộ dữ liệu |
| Lớp có `@Testcontainers` | 19 | Trong đó17 lớp tham chiếu PostgreSQLContainer,3 lớp có image Redis7; hai nhóm có giao nhau |
| Lớp có opt-in bằng system property | 3 | Catalog browser1 method; ZaloPay sandbox2; benchmark1 |
| File frontend `.test.ts(x)` | 26 | Fixture/setup không nằm trong số này |
| Khai báo `it`/`test` frontend | 163 | `.each` tính một khai báo trước mở rộng |
| Ca frontend trong lượt full gần nhất đã lưu | 178 | Số ca thực thi của26 file, không phải163 khai báo source |
| File trong `scripts/acceptance/` | 11 | Gồm runner, flow được import và audit; không phải11 suite độc lập |
| Script browser Catalog / PowerShell Review | 2 | Ngoài thư mục acceptance; Catalog script được gọi bởi JUnit harness |

Số lượng không phải phần trăm coverage. Không lấy455 +178 +số scenario để báo “tổng số test độc lập”: có ca cùng kiểm chứng một nghiệp vụ ở nhiều mức, có parameter expansion và có runner gọi flow/helper.

### Dữ liệu của các test tham số hóa

Backend hiện có4 method tham số hóa:

| Method | Bộ dữ liệu trong source | Kỳ vọng |
|---|---|---|
| AdminInventoryControllerTest.publicInventoryErrorsUseStandardEnvelope | INVENTORY_NOT_FOUND→404; INSUFFICIENT_STOCK, QUANTITY_BELOW_RESERVED, INVENTORY_VERSION_CONFLICT, INVENTORY_LOCK_TIMEOUT, RESERVATION_CONFLICT→409 | Envelope success=false, đúng error.code và HTTP status |
| OrderReturnServiceTest.undeliveredOrTerminalInvalidOrdersCannotReturn | PENDING, CONFIRMED, PROCESSING, SHIPPED, CANCELLED, RETURNED | RETURN_NOT_ELIGIBLE |
| OrderReturnPostgresIntegrationTest.approvalRestoresStockAndExpiredCouponExactlyOnceWithoutRefunding | Các giá trị enum PaymentMethod: COD, ZALOPAY | Cùng bất biến approve kho/coupon/receipts; payment vẫn PAID |
| ReviewStateMachineTest.invalidRating_throwsException | 0, -1, 6, 10 | AppException vì ngoài khoảng1–5 |

Frontend có10 khai báo `.each`, sinh thêm15 lần chạy so với163 khai báo:

| File / mục tiêu | Các giá trị hoặc nhóm dữ liệu |
|---|---|
| admin-catalog-pages / duplicate combination | active=true,false |
| admin-catalog-pages / sticky input khi reload | reloadFails=false,true |
| auth-p0 / giữ phiên khi khôi phục lỗi tạm thời | backend500; network error |
| behavior-session / endpoint nhận session header | /v1/events; /v1/recommendations; /v1/recommendations?k=20; /v1/auth/login; /v1/auth/google |
| behavior-tracking-ui / PDP cart | authenticated=true,false |
| behavior-tracking-ui / không ghi wishlist | guest; error |
| behavior-tracking-ui / quick-add | failed=false,true |
| events-fire-and-forget / HTTP lỗi | 429,500,503 |
| recommendation-widget / lỗi fetch | 401,429,500 |
| recommendation-widget / không render section | empty; detail-error |

Các giá trị trên là dữ liệu ca kiểm thử; không phải kết quả chạy. Các enum/bảng dữ liệu thay đổi sẽ làm số ca thực thi thay đổi dù số method giữ nguyên.

### Phân bố backend theo module

| Module | Lớp | Method khai báo |
|---|---:|---:|
| auth | 7 | 9 |
| user | 7 | 42 |
| catalog | 5 | 31 |
| cart | 2 | 5 |
| wishlist | 1 | 2 |
| inventory | 4 | 20 |
| promotion | 3 | 8 |
| order | 11 | 67 |
| payment | 10 | 34 |
| review | 7 | 48 |
| recommendation | 22 | 111 |
| notification | 6 | 45 |
| admin | 1 | 10 |
| shared | 8 | 22 |
| Application bootstrap | 1 | 1 |
| **Tổng** | **95** | **455** |

<a id="matrix"></a>

## 5. Ma trận nghiệp vụ và kỹ thuật kiểm thử

| Nhóm nghiệp vụ | Nội dung có test | Kỹ thuật/mức | Source đại diện |
|---|---|---|---|
| Auth | Vòng đời tài khoản, rotate/revoke token, reset password, rate limit, merge không làm hỏng login | Unit + integration; HD/HT/HX | AuthFlowIntegrationTest, AuthProtectionServiceTest, auth-p0 |
| User/avatar | Quyền sở hữu địa chỉ/profile; kiểm tra MIME/nội dung ảnh; dọn asset đúng commit/rollback | Biên/negative + transaction | UserFlowIntegrationTest, UserAvatarStorageServiceTest, UserServiceAvatarTransactionTest |
| Admin Users | Không tự khóa/khóa hết admin; ban/unban giữ token cũ vô hiệu; không kích hoạt nhầm INACTIVE | State/concurrency/security | AdminUserPostgresIntegrationTest, UserSecurityTokenValidatorTest, admin-users |
| Catalog | Public/admin projection, inactive, filter/search, phân trang, duplicate; upload ảnh8MiB | API + PostgreSQL; biên/quyền | CatalogControllerIntegrationTest, SearchPostgresIntegrationTest |
| Authoring Catalog | Soạn một trang, DRAFT → ảnh → SKU → ACTIVE, giữ checkpoint, lỗi một phần, không gọi kho | Component/hook + browser | catalog-unified-create, admin-catalog-pages, CatalogBrowserSmokeTest |
| Màu/size/SKU | Màu ảnh+tên, HEX tùy chọn, SKU tự sinh/manual, trùng active/inactive, giữ màu/giá | Phân vùng/nhánh/validation | admin-catalog-pages, catalog-unified-create |
| Ảnh PDP | Cùng asset1200px, fallback URL gốc, popup, zoom, focus/scroll, design gallery gốc | Component + Chrome; không visual coverage toàn diện | product-gallery, browser Catalog |
| Cart/Wishlist | Auth, CRUD, merge max quantity, availability/cap, lỗi duplicate | Unit/controller + UI | CartServiceTest, CartControllerTest, WishlistControllerTest |
| Inventory | Quantity/reserved,9 món/10 yêu cầu, batch ngược thứ tự, version conflict và rollback | Bất biến/concurrency PostgreSQL | InventoryTest, InventoryPostgresIntegrationTest |
| Promotion | Làm tròn, subtotal hợp lệ, thời gian inclusive/exclusive, quota đồng thời | Unit + PostgreSQL | PromotionServiceTest, PromotionPostgresIntegrationTest |
| Checkout/Order | Snapshot, commit trước provider, bù trừ, expire, callback/hủy race, COD queue | Transaction/state/concurrency | OrderCheckoutPostgresIntegrationTest, OrderPostgresIntegrationTest |
| Hoàn hàng | Biên7 ngày, duplicate, approve/reject race, restock/coupon receipt, giữ PAID, review eligibility | Unit/API/PostgreSQL/Chrome | OrderReturnServiceTest, OrderReturnPostgresIntegrationTest, returns-ui |
| Payment | HMAC, amount, tạo/query, idempotency callback, late success và return checksum | Unit/gateway contract/PostgreSQL; sandbox opt-in | ZaloPaySignerTest, PaymentServiceTest, PaymentPostgresIntegrationTest |
| Review | Quyền mua hàng, PENDING → APPROVED/REJECTED, aggregate, duplicate và moderation đồng thời | State/transaction/API | ReviewStateMachineTest, ReviewPostgresIntegrationTest, ReviewRuntimeSmokeTest |
| Notification/email | Điều kiện nhận email, paid ZaloPay, ownership/unread/cache, routing và retry/DLX | Unit + Spring transaction; provider chủ yếu mock | EmailConsumerTest, NotificationServiceTest, RabbitMQConfigTest |
| Recommendation Tầng1 | Năm tín hiệu, decay/price, Bayesian, top150, snapshot, shared batch context | Công thức/test vector/unit/DB | HybridScoringTest, CandidateScoringServiceTest, PreferenceSnapshotPostgresIntegrationTest |
| Recommendation serving | Stock/purchased/PDP filters, session boost, diversity, context interleaving, fallback | Unit + PostgreSQL/Redis | RecommendationOnlineIntegrationTest, OnlineRankingTest, PdpInterleavingTest |
| Freshness/recompute | Cooldown, signals pending, single-flight, worker failure, RAM sweeper | Fake clock/concurrency + live smoke | UserFreshnessTrackerTest, RecommendationPrecomputeCoordinatorTest |
| Telemetry/CTR | Dwell50%/1s, fast click, HMAC identity, replay, cohort/asOf, weighted CTR | UI timing + PostgreSQL + Chrome | recommendation-telemetry, TelemetryPostgresIntegrationTest |
| Dashboard/CSV | SALE/RETURN khác kỳ, shipping excluded, negative net, AOV/zero denominator, COD-only, BOM/injection | SQL đối soát + UI + browser | DashboardPostgresIntegrationTest, dashboard-api, dashboard-ui |
| Order workbench | Thao tác nhanh, drawer, COD acknowledgement, stale409, polling không mất input | API/DB/component + Chrome | AdminOrderControllerTest, OrderPostgresIntegrationTest, admin-orders-workbench |

Các danh mục đầy đủ ở mục7–9 là căn cứ cụ thể cho mỗi dòng, không phải lời khẳng định mọi tổ hợp của module đều đã được test.

<a id="examples"></a>

## 6. Các kịch bản tiêu biểu dùng cho đồ án

Các bảng dưới mô tả điều kiện, thao tác và kết quả mong đợi **đã thể hiện trong test**. Không ghi PASS chung cho bảng nếu chưa gắn lần chạy tương ứng. Mã TH dùng để trình bày trong luận văn; định danh method/file tại cột cuối là nguồn tra cứu.

| Mã | Điều kiện/dữ liệu và thao tác | Kết quả mong đợi | Nguồn |
|---|---|---|---|
| TH-01 | Đơn DELIVERED/PAID của đúng khách; giao đúng7×24h trước thời điểm kiểm tra | Eligible; cho gửi yêu cầu | OrderReturnServiceTest.exactlySevenDaysIsAllowedAndOneNanosecondOverIsNot |
| TH-02 | Giữ điều kiện TH-01, vượt hạn1ns ở unit hoặc1µs ở DB | Không eligible; lỗi quá hạn, không tạo return | OrderReturnServiceTest; OrderReturnPostgresIntegrationTest.requestAtExactlySevenDaysSucceedsButOneMicrosecondLaterFails |
| TH-03 | Hai request hoàn cùng đơn gửi đồng thời | Cùng hồ sơ; một dòng order_returns | OrderReturnPostgresIntegrationTest.duplicateRequestsAreSerializedAndOtherUserIsDenied |
| TH-04 | Hai admin cùng version0, approve và reject cạnh tranh | Một quyết định; bên thua nhận version conflict, không lặp kho/coupon | OrderReturnPostgresIntegrationTest.approveRejectRaceHasExactlyOneDecision |
| TH-05 | Return REQUESTED hợp lệ; admin approve, có coupon đã dùng | APPROVED; Order RETURNED/PAID; quantity tăng, reserved giữ; coupon giảm1 lần; receipts duy nhất | OrderReturnPostgresIntegrationTest.approvalRestoresStockAndExpiredCouponExactlyOnceWithoutRefunding |
| TH-06 | Gây lỗi hoàn coupon sau bước hoàn kho | Order/Return/kho/history/receipt rollback; không trạng thái dở dang | OrderReturnPostgresIntegrationTest.couponFailureRollsBackOrderReturnStockHistoryAndReceipt |
| TH-07 | Review đã được viết trước khi hoàn được approve | Review/aggregate cũ giữ; đơn RETURNED không cấp quyền viết mới; đơn giao khác vẫn có thể đủ điều kiện | OrderReturnPostgresIntegrationTest: approvalRestoresStockAndExpiredCouponExactlyOnceWithoutRefunding, approvedExistingReviewAndRatingAggregateArePreserved, anotherDeliveredPurchaseOfSameProductRemainsEligible |
| TH-08 | Kho có9 món,10 yêu cầu giữ chỗ đồng thời | Đúng9 yêu cầu thành công; không oversell | InventoryPostgresIntegrationTest.tenConcurrentReservationsForNineItemsAllowExactlyNine |
| TH-09 | Hai admin cập nhật kho cùng version | Một thao tác bị stale/version conflict | InventoryPostgresIntegrationTest.twoAdminUpdatesWithSameVersionRejectOneAsStale |
| TH-10 | Hai admin ACTIVE khóa chéo đồng thời | Không để cả hai mất ACTIVE; serialize guard | AdminUserPostgresIntegrationTest.simultaneousCrossBanCannotRemoveBothAdmins |
| TH-11 | Login → ban có reason → unban → dùng lại JWT/refresh cũ | Token cũ tiếp tục vô hiệu; phải login mới | AdminUserPostgresIntegrationTest.realJwtAndRefreshRemainInvalidAfterBanAndUnbanButFreshLoginWorks |
| TH-12 | Admin tự ban hoặc khôi phục tài khoản chưa xác minh | Self-ban bị chặn; restore không biến INACTIVE thành ACTIVE | AdminUserPostgresIntegrationTest |
| TH-13 | Upload ảnh đúng8MiB, sau đó ảnh lớn hơn giới hạn | Mốc đúng được nhận, vượt mốc bị từ chối với mã lỗi phù hợp | CatalogControllerIntegrationTest.uploadsImagesAtOnePointTwoMegabytesAndExactlyEightMebibytes; rejectsImageImmediatelyAboveEightMebibytes |
| TH-14 | Chọn ảnh, tên màu tùy chỉnh không HEX, sizeM; sửa SKU tay rồi đổi size | Payload giữ ảnh/tên, HEX null hợp lệ; SKU tay không bị ghi đè | admin-catalog-pages.test.tsx |
| TH-15 | Stage2 size cùng màu, một lần lưu; gây lỗi ảnh/SKU giữa chuỗi và retry | Không POST lại phần đã được xác nhận; chỉ ACTIVE sau đối soát đủ tài nguyên | catalog-unified-create.test.tsx |
| TH-16 | URL màu `/cache/280x280/` trên host được hỗ trợ; xem ảnh lớn | Thử `/cache/w1200/` cùng asset; lỗi thì URL gốc; không đổi domain/ảnh màu khác | product-gallery.test.tsx |
| TH-17 | Bấm ảnh mở viewer, zoom, Tab/Shift+Tab, ArrowRight và Escape | Focus ở dialog, chuyển ảnh/zoom, đóng trả focus và phục hồi body scroll | product-gallery.test.tsx |
| TH-18 | Callback payment lặp đồng thời; MAC hoặc amount không hợp lệ | Thành công hợp lệ chỉ hoàn tất/thông báo một lần; dữ liệu sai không đổi payment | PaymentPostgresIntegrationTest; PaymentServiceTest |
| TH-19 | Payment callback và hủy đơn cạnh tranh | Không hồi sinh đơn đã hủy, không nhả kho hai lần; phản hồi tiền đến muộn theo logic hiện hành | OrderPostgresIntegrationTest.callbackAndCancellationRaceNeverResurrectsOrReleasesTwice |
| TH-20 | Coupon quota còn1, hai giao dịch consume đồng thời | Chỉ một lượt dùng thành công | PromotionPostgresIntegrationTest.concurrentConsumeAtLimitAllowsExactlyOneUse |
| TH-21 | Review pending, admin approve lặp hoặc approve/reject đối nghịch | Approve lặp idempotent; không cross-transition giữa terminal states | ReviewStateMachineTest; ReviewPostgresIntegrationTest |
| TH-22 | Card gợi ý vào viewport≥50%, ở liên tục1s | Một impression; ra viewport/tab ẩn phải tính lại thời gian liên tục | recommendation-telemetry.test.tsx |
| TH-23 | Fast click trước khi đủ dwell, retry cùng idempotency key | Implicit impression+click được ghi atomic một lần; không thêm event vào scoring năm tín hiệu | TelemetryPostgresIntegrationTest; telemetry-transport.test.ts |
| TH-24 | Bản ghi telemetry đổi user/product/render hoặc hết hạn chữ ký | Bị từ chối; không làm sai số metrics | TelemetryPostgresIntegrationTest.tokenCannotBeTamperedReplayedForDifferentUserProductRenderOrAfterExpiry |
| TH-25 | Bán hàng ở kỳA, duyệt trả ở kỳB, có phí vận chuyển | SALE giữ tạiA, RETURN tạiB; shipping không vào doanh thu hàng hóa | DashboardPostgresIntegrationTest.saleAndReturnUseDifferentPeriodsAndShippingNeverEntersRevenue |
| TH-26 | Export cùng window/asOf với UI, có nội dung bắt đầu ký tự nguy cơ formula | CSV có BOM, giá trị âm số học giữ, chống formula injection của text; số liệu khớp | DashboardPostgresIntegrationTest.csvBomInjectionAndNumericNegativeArePreserved; dashboard-api.test.ts |
| TH-27 | Tab Admin ẩn/hiện khi có polling chậm; refresh lỗi | Không poll vô ích khi ẩn; trở lại thì refresh, giữ dữ liệu cũ kèm cảnh báo stale | dashboard-polling, return-polling, admin-orders-workbench |
| TH-28 | Hai cache miss đồng thời hoặc nhiều tín hiệu high-value trong cooldown | Trả fallback hợp lệ, enqueue single-flight; sweeper RAM xử lý pending khi đủ điều kiện | RecommendationOnlineIntegrationTest; UserFreshnessTrackerTest |
| TH-29 | Redis lỗi lúc ghi cache hoặc serving | Không rollback snapshot DB; fallback phù hợp, không giả rằng cache đã được ghi | RecommendationOnlineIntegrationTest.redisCacheWriteFailureCannotRollbackSnapshot; redisUnavailableServingReturnsDatabaseBootstrapInsteadOf500 |
| TH-30 | Admin xác nhận nhanh đơn COD từ bảng, hoặc thao tác từ dữ liệu cũ | Không cần mở trang chi tiết; chặn double submit; stale409 refresh thay vì tự replay mutation | admin-orders-workbench.test.tsx; OrderPostgresIntegrationTest |

TH-19 không được dùng để suy ra RETURN APPROVED đã hoàn tiền: luồng hoàn hàng đơn giản vẫn giữ PAID, tiền hoàn xử lý bên ngoài. Những trạng thái payment của đơn hủy/thanh toán muộn là nghiệp vụ khác.

<a id="backend"></a>

## 7. Danh mục đầy đủ test backend

Mỗi mục Bxxx tương ứng một lớp có test; các mục Bxxx-01... là **method khai báo**, chưa mở rộng enum/CSV/method source. Link trỏ source đúng tại mốc đối chiếu. “HT/HX” là góc nhìn chủ đạo, không phải đã đo branch coverage.

### 7.1. auth

#### B001 — AuthFlowIntegrationTest

Vòng đời đăng ký/xác minh/password login, rotate/revoke token; Google login lưu ảnh nhưng không ghi đè avatar tùy chỉnh.

Nguồn: [AuthFlowIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/auth/controller/AuthFlowIntegrationTest.java). Mức/góc nhìn: **Spring component/integration (HD boundary / HX), profile theo source**. Số method: **2**. Ranh giới cô lập có trong source: TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B001-01 | `completePasswordAccountLifecycleRotatesAndRevokesTokens` | JUnit, L45 |
| B001-02 | `googleLoginStoresPictureWithoutOverwritingCustomAvatar` | JUnit, L119 |

#### B002 — AuthMergePostgresIntegrationTest

Cố tình làm merge guest thất bại trên DB thật để chứng minh login vẫn commit độc lập và không bị rollback theo merge.

Nguồn: [AuthMergePostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/auth/controller/AuthMergePostgresIntegrationTest.java). Mức/góc nhìn: **Integration (HX), PostgreSQL16**. Số method: **1**. Ranh giới cô lập có trong source: TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B002-01 | `realDatabaseMergeFailureDoesNotRollBackPasswordLogin` | JUnit, L58 |

#### B003 — SensitiveRequestToStringTest

Kiểm tra toString của request nhạy cảm không làm lộ credential khi được đưa vào log.

Nguồn: [SensitiveRequestToStringTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/auth/dto/SensitiveRequestToStringTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT)**. Số method: **1**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B003-01 | `sensitiveRequestStringsNeverExposeCredentials` | JUnit, L11 |

#### B004 — AuthEventMergeServiceTest

Merge lỗi không làm login thất bại; metric thất bại được tăng để quan sát.

Nguồn: [AuthEventMergeServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/auth/service/AuthEventMergeServiceTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **1**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B004-01 | `mergeFailureDoesNotFailLoginFlowAndIncrementsMetric` | JUnit, L19 |

#### B005 — AuthServiceTest

Reset password bị rate limit không tạo token; reset thành công vô hiệu mọi token liên quan của tài khoản.

Nguồn: [AuthServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/auth/service/AuthServiceTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **2**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B005-01 | `forgotPasswordDoesNotCreateTokenWhenRateLimited` | JUnit, L52 |
| B005-02 | `successfulResetInvalidatesEveryTokenForUser` | JUnit, L61 |

#### B006 — SecureTokenServiceTest

Sinh token URL-safe256bit, persistence chỉ giữ SHA-256 thay vì giá trị token gốc.

Nguồn: [SecureTokenServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/auth/service/SecureTokenServiceTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT)**. Số method: **1**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B006-01 | `generatesUrlSafe256BitTokensAndStoresOnlySha256Hash` | JUnit, L11 |

#### B007 — UnverifiedAccountCleanupTest

Dọn tài khoản chưa xác minh quá thời gian lưu được cấu hình.

Nguồn: [UnverifiedAccountCleanupTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/auth/service/UnverifiedAccountCleanupTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **1**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B007-01 | `removesAccountsOlderThanConfiguredRetention` | JUnit, L11 |

### 7.2. user

#### B008 — UserAvatarIntegrationTest

API upload/replace/delete/idempotent avatar, quyền auth; external avatar không bị gọi xóa Cloudinary, storage được mock.

Nguồn: [UserAvatarIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/user/controller/UserAvatarIntegrationTest.java). Mức/góc nhìn: **Spring component/integration (HD boundary / HX), profile theo source**. Số method: **6**. Ranh giới cô lập có trong source: Spring MockitoBean, TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B008-01 | `uploadAvatarSuccess` | JUnit, L60 |
| B008-02 | `replaceAvatarDeletesOldCloudinaryAsset` | JUnit, L84 |
| B008-03 | `deleteAvatarDeletesCloudinaryAsset` | JUnit, L107 |
| B008-04 | `deleteAvatarIdempotentWhenNoAvatar` | JUnit, L124 |
| B008-05 | `deleteExternalAvatarDoesNotCallCloudinary` | JUnit, L137 |
| B008-06 | `uploadAvatarWithoutAuthReturns401` | JUnit, L152 |

#### B009 — UserFlowIntegrationTest

Profile, quyền sở hữu địa chỉ, địa chỉ mặc định và đổi password qua API.

Nguồn: [UserFlowIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/user/controller/UserFlowIntegrationTest.java). Mức/góc nhìn: **Spring component/integration (HD boundary / HX), profile theo source**. Số method: **1**. Ranh giới cô lập có trong source: TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B009-01 | `profileAddressOwnershipDefaultAndPasswordChange` | JUnit, L26 |

#### B010 — UserEventTypeTest

Enum giữ đúng năm literal của V7, tránh tự thêm IMPRESSION/CLICK vào scoring event type.

Nguồn: [UserEventTypeTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/user/entity/UserEventTypeTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT)**. Số method: **1**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B010-01 | `matchesTheFiveV7LiteralsExactly` | JUnit, L9 |

#### B011 — UserEventIndexPostgresIntegrationTest

Unique idempotency PURCHASE/REVIEW/synthetic, append-only khi không key, writer race, partial redelivery, daily UTC cap, guest merge và backfill chạy lại an toàn.

Nguồn: [UserEventIndexPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/user/repository/UserEventIndexPostgresIntegrationTest.java). Mức/góc nhìn: **Integration (HX), PostgreSQL16**. Số method: **8**. Ranh giới cô lập có trong source: TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B011-01 | `idempotencyKeyIsUniqueForPurchaseReviewAndSyntheticEvents` | JUnit, L64 |
| B011-02 | `eventsWithoutIdempotencyKeyRemainAppendOnly` | JUnit, L72 |
| B011-03 | `tv09ConcurrentWritersProduceOneLogicalPurchase` | JUnit, L83 |
| B011-04 | `partialPurchaseRedeliveryInsertsRemainingProductWithoutFailure` | JUnit, L103 |
| B011-05 | `tv11DailyViewCapCanBeComputedByUtcIdentityProductDay` | JUnit, L125 |
| B011-06 | `tv12SyntheticRowsRemainSeparatelyQueryable` | JUnit, L145 |
| B011-07 | `guestMergeIsIdempotentAndNeverReassignsOwnedEvents` | JUnit, L161 |
| B011-08 | `historicalPurchaseBackfillCanBeRerunWithoutDuplicates` | JUnit, L174 |

#### B012 — AdminUserPostgresIntegrationTest

Ban/unban JWT/refresh, INACTIVE, self/last-admin, cross-ban race, duplicate ban/version, refresh race, rollback audit và filter/order statistics.

Nguồn: [AdminUserPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/user/service/AdminUserPostgresIntegrationTest.java). Mức/góc nhìn: **Integration (HX), PostgreSQL16**. Số method: **9**. Ranh giới cô lập có trong source: TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B012-01 | `realJwtAndRefreshRemainInvalidAfterBanAndUnbanButFreshLoginWorks` | JUnit, L68 |
| B012-02 | `inactiveAndLegacyBannedAccountsNeverAccidentallyActivate` | JUnit, L83 |
| B012-03 | `selfBanAndLastAdminAreExplicitlyGuarded` | JUnit, L93 |
| B012-04 | `simultaneousCrossBanCannotRemoveBothAdmins` | JUnit, L102 |
| B012-05 | `simultaneousDuplicateBanIncrementsSecurityVersionOnlyOnce` | JUnit, L110 |
| B012-06 | `refreshRacingWithBanNeverLeavesUsableSession` | JUnit, L116 |
| B012-07 | `refreshDeletionFailureRollsBackBanVersionAndAudit` | JUnit, L126 |
| B012-08 | `adminEndpointsValidateReasonFiltersPaginationAndProtectCustomerAccess` | JUnit, L138 |
| B012-09 | `orderStatisticsExcludeReturnedAndUnpaidAmountsAndDateFiltersAreBounded` | JUnit, L150 |

#### B013 — UserAvatarStorageServiceTest

Magic bytes JPEG/PNG/WebP, RIFF giả/truncated, executable/extension mismatch/SVG/empty/oversize và delete best-effort khi thiếu cấu hình.

Nguồn: [UserAvatarStorageServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/user/service/UserAvatarStorageServiceTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT)**. Số method: **12**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B013-01 | `validJpegAccepted` | JUnit, L55 |
| B013-02 | `validPngAccepted` | JUnit, L62 |
| B013-03 | `validWebpAccepted` | JUnit, L69 |
| B013-04 | `riffNonWebpRejected` | JUnit, L76 |
| B013-05 | `truncatedWebpRejected` | JUnit, L85 |
| B013-06 | `executableDisguisedAsJpgRejected` | JUnit, L95 |
| B013-07 | `mismatchedFormatRejected` | JUnit, L104 |
| B013-08 | `mismatchedExtensionRejected` | JUnit, L114 |
| B013-09 | `svgRejected` | JUnit, L123 |
| B013-10 | `emptyFileRejected` | JUnit, L133 |
| B013-11 | `oversizedFileRejected` | JUnit, L142 |
| B013-12 | `deleteWithoutConfigurationIsBestEffort` | JUnit, L153 |

#### B014 — UserServiceAvatarTransactionTest

Commit mới xóa asset cũ; rollback giữ asset cũ và dọn asset mới; delete/avatar/profile tuân thủ transaction boundary.

Nguồn: [UserServiceAvatarTransactionTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/user/service/UserServiceAvatarTransactionTest.java). Mức/góc nhìn: **Spring component/integration (HD boundary / HX), profile theo source**. Số method: **5**. Ranh giới cô lập có trong source: Spring MockitoBean, TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B014-01 | `commitDeletesOldAssetAfterCommit` | JUnit, L52 |
| B014-02 | `rollbackPreservesOldAssetAndCleansUpNewAsset` | JUnit, L81 |
| B014-03 | `deleteAvatarCommitDeletesOldAssetAfterCommit` | JUnit, L111 |
| B014-04 | `deleteAvatarRollbackDoesNotDeleteOldAsset` | JUnit, L132 |
| B014-05 | `updateProfileDoesNotChangeAvatar` | JUnit, L153 |

### 7.3. catalog

#### B015 — CatalogBrowserSmokeTest

Harness opt-in khởi động Spring HTTP server/H2 riêng rồi gọi Chrome script; fixture/token cấp nội bộ, ImageStorage giả lập. Chi tiết8 nhóm UI/API ở mục9.

Nguồn: [CatalogBrowserSmokeTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/catalog/controller/CatalogBrowserSmokeTest.java). Mức/góc nhìn: **Browser smoke + Spring HTTP/H2 (HX; UI theo HD), opt-in**. Số method: **1**. Ranh giới cô lập có trong source: Spring MockitoBean, TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B015-01 | `completeCatalogWorkflowInChrome` | JUnit, L49 |

#### B016 — CatalogControllerIntegrationTest

Quyền public/Admin, DRAFT/inactive projection, CRUD, duplicate slug/name, phân trang, giữ payload reference, kích hoạt variant, primary image và biên upload8MiB.

Nguồn: [CatalogControllerIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/catalog/controller/CatalogControllerIntegrationTest.java). Mức/góc nhìn: **Spring component/integration (HD boundary / HX), profile theo source**. Số method: **21**. Ranh giới cô lập có trong source: Spring MockitoBean, TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B016-01 | `categoryUpdatePreservesFullPayloadIncludingInactiveParentAndOrder` | JUnit, L72 |
| B016-02 | `brandUpdatePreservesDescriptionLogoAndInactiveStatus` | JUnit, L90 |
| B016-03 | `adminDetailIncludesDraftInactiveVariantsImagesAndTagsButPublicCannotReadDraft` | JUnit, L104 |
| B016-04 | `adminDetailRequiresAdminAndMissingIdReturnsNotFound` | JUnit, L127 |
| B016-05 | `productsArePublic` | JUnit, L137 |
| B016-06 | `adminProductCreationRequiresAdminRole` | JUnit, L144 |
| B016-07 | `adminCanCreateProduct` | JUnit, L159 |
| B016-08 | `updatingCategoryToDuplicateSlugReturnsConflict` | JUnit, L174 |
| B016-09 | `updatingBrandToDuplicateNameReturnsConflict` | JUnit, L189 |
| B016-10 | `updatingTagToDuplicateSlugReturnsConflict` | JUnit, L204 |
| B016-11 | `updatingProductToDuplicateSlugReturnsConflict` | JUnit, L219 |
| B016-12 | `inactiveVariantIsVisibleToAdminButHiddenFromPublic` | JUnit, L237 |
| B016-13 | `adminCanReactivateVariant` | JUnit, L254 |
| B016-14 | `changingPrimaryImageDemotesPreviousPrimary` | JUnit, L267 |
| B016-15 | `uploadsImagesAtOnePointTwoMegabytesAndExactlyEightMebibytes` | JUnit, L289 |
| B016-16 | `rejectsImageImmediatelyAboveEightMebibytes` | JUnit, L307 |
| B016-17 | `adminCanCreateUpdateAndDeleteCategory` | JUnit, L321 |
| B016-18 | `adminCanCreateUpdateAndDeleteBrand` | JUnit, L349 |
| B016-19 | `adminCanCreateUpdateAndDeleteTag` | JUnit, L375 |
| B016-20 | `adminCanUpdateAndDeleteProduct` | JUnit, L401 |
| B016-21 | `adminProductListIsPaginated` | JUnit, L424 |

#### B017 — CatalogQueryServiceTest

Public detail không trả sản phẩm inactive hoặc sản phẩm thuộc category inactive.

Nguồn: [CatalogQueryServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/catalog/service/CatalogQueryServiceTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **2**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B017-01 | `publicDetailDoesNotExposeInactiveProduct` | JUnit, L31 |
| B017-02 | `publicDetailDoesNotExposeProductFromInactiveCategory` | JUnit, L45 |

#### B018 — ProductImageServiceTest

DB write lỗi sau upload phải gọi xóa asset mới để bù trừ; không giả rằng Cloudinary thật đã được gọi.

Nguồn: [ProductImageServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/catalog/service/ProductImageServiceTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **1**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B018-01 | `deletesUploadedAssetWhenDatabaseWriteFails` | JUnit, L29 |

#### B019 — SearchPostgresIntegrationTest

Tìm có dấu/không dấu, thứ tự relevance, nhiều trường, phối hợp filter/paging/sort và category cha bao gồm con trực tiếp trên PostgreSQL.

Nguồn: [SearchPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/catalog/service/SearchPostgresIntegrationTest.java). Mức/góc nhìn: **Integration (HX), PostgreSQL16**. Số method: **6**. Ranh giới cô lập có trong source: TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B019-01 | `searchAccentedAndUnaccentedMatchSameProducts` | JUnit, L120 |
| B019-02 | `searchRelevanceRankingOrder` | JUnit, L146 |
| B019-03 | `searchByVariousFields` | JUnit, L163 |
| B019-04 | `searchCombinedWithFilterAndPagination` | JUnit, L209 |
| B019-05 | `searchRespectsExplicitSort` | JUnit, L232 |
| B019-06 | `parentCategoryFilterIncludesDirectChildren` | JUnit, L261 |

### 7.4. cart

#### B020 — CartControllerTest

HTTP CRUD/merge của khách đã đăng nhập và envelope lỗi khi số lượng/body/service không hợp lệ; CartService được cô lập bằng mock.

Nguồn: [CartControllerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/cart/controller/CartControllerTest.java). Mức/góc nhìn: **Spring component/integration (HD boundary / HX), profile theo source**. Số method: **2**. Ranh giới cô lập có trong source: Spring MockitoBean, TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B020-01 | `authenticatedCustomerCanUseCrudAndMerge` | JUnit, L42 |
| B020-02 | `invalidQuantityAndServiceErrorUseStandardEnvelope` | JUnit, L64 |

#### B021 — CartServiceTest

Merge lấy max giữa giỏ server/guest, giới hạn bởi cap và tồn khả dụng; bỏ variant thiếu/inactive/hết hàng.

Nguồn: [CartServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/cart/service/CartServiceTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **3**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B021-01 | `mergeUsesMaximumOfServerAndGuestQuantity` | JUnit, L39 |
| B021-02 | `mergeCapsQuantityByBackendCapAndAvailability` | JUnit, L53 |
| B021-03 | `mergeSkipsMissingInactiveAndOutOfStockVariants` | JUnit, L68 |

### 7.5. wishlist

#### B022 — WishlistControllerTest

Guest bị chặn, customer CRUD, duplicate dùng mã lỗi public; service được mock.

Nguồn: [WishlistControllerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/wishlist/controller/WishlistControllerTest.java). Mức/góc nhìn: **Spring component/integration (HD boundary / HX), profile theo source**. Số method: **2**. Ranh giới cô lập có trong source: Spring MockitoBean, TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B022-01 | `guestIsRejectedAndCustomerCanUseCrud` | JUnit, L38 |
| B022-02 | `duplicateWishlistItemUsesPublicErrorCode` | JUnit, L50 |

### 7.6. inventory

#### B023 — AdminInventoryControllerTest

Quyền Admin, filter/paging, nullable thuộc tính variant, filter dashboard, cập nhật tuyệt đối, UUID/body và envelope lỗi.

Nguồn: [AdminInventoryControllerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/inventory/controller/AdminInventoryControllerTest.java). Mức/góc nhìn: **Spring component/integration (HD boundary / HX), profile theo source**. Số method: **7**. Ranh giới cô lập có trong source: Spring MockitoBean, TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B023-01 | `customerCannotAccessAdminInventory` | JUnit, L46 |
| B023-02 | `adminCanFilterAndPageInventory` | JUnit, L53 |
| B023-03 | `adminInventoryResponseKeepsNullableVariantAttributes` | JUnit, L70 |
| B023-04 | `dashboardFiltersReachServerAndInvalidStockStateIsRejected` | JUnit, L84 |
| B023-05 | `adminCanSetAbsoluteInventory` | JUnit, L94 |
| B023-06 | `invalidBodyAndUuidReturnValidationError` | JUnit, L106 |
| B023-07 | `publicInventoryErrorsUseStandardEnvelope` | tham số hóa, L121 |

#### B024 — InventoryTest

Bất biến quantity/reserved/available, không cho reserved vượt quantity và không để release/consume tạo số âm.

Nguồn: [InventoryTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/inventory/entity/InventoryTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT)**. Số method: **3**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B024-01 | `availableQuantityIsQuantityMinusReservedQuantity` | JUnit, L12 |
| B024-02 | `invariantRejectsReservedQuantityAboveQuantity` | JUnit, L19 |
| B024-03 | `releaseAndConsumeCannotMakeReservedQuantityNegative` | JUnit, L25 |

#### B025 — InventoryPostgresIntegrationTest

Giữ chỗ đồng thời, version conflict, batch input đảo thứ tự, release/consume race, rollback toàn batch và projection/filter chỉ catalog active.

Nguồn: [InventoryPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/inventory/service/InventoryPostgresIntegrationTest.java). Mức/góc nhìn: **Integration (HX), PostgreSQL16**. Số method: **8**. Ranh giới cô lập có trong source: TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B025-01 | `tenConcurrentReservationsForNineItemsAllowExactlyNine` | JUnit, L78 |
| B025-02 | `twoAdminUpdatesWithSameVersionRejectOneAsStale` | JUnit, L90 |
| B025-03 | `reversedBatchInputDoesNotDeadlockOrOversell` | JUnit, L111 |
| B025-04 | `concurrentReleaseAndConsumeNeverMakeReservationNegative` | JUnit, L132 |
| B025-05 | `insufficientItemRollsBackWholeBatch` | JUnit, L151 |
| B025-06 | `adminListIncludesNullableVariantAttributes` | JUnit, L166 |
| B025-07 | `adminListIncludesVariantAttributesFromCatalogProjection` | JUnit, L176 |
| B025-08 | `dashboardStockFiltersMatchAvailableQuantityAndOnlyActiveCatalog` | JUnit, L186 |

#### B026 — InventoryReturnServiceTest

Gộp dòng cùng variant, khóa cùng thứ tự Inventory hiện hành; dữ liệu rỗng/âm/tràn số bị chặn trước khóa kho.

Nguồn: [InventoryReturnServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/inventory/service/InventoryReturnServiceTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **2**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B026-01 | `groupsDuplicateVariantsAndLocksInSameOrderAsExistingInventoryMutations` | JUnit, L21 |
| B026-02 | `invalidEmptyNegativeOrOverflowItemsNeverLockStock` | JUnit, L40 |

### 7.7. promotion

#### B027 — CouponControllerTest

Khách authenticated validate coupon, guest bị chặn; Admin-only list và mã validation ổn định.

Nguồn: [CouponControllerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/promotion/controller/CouponControllerTest.java). Mức/góc nhìn: **Spring component/integration (HD boundary / HX), profile theo source**. Số method: **3**. Ranh giới cô lập có trong source: Spring MockitoBean, TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B027-01 | `customerCanValidateCouponButAnonymousCannot` | JUnit, L39 |
| B027-02 | `validationErrorsUseStableCode` | JUnit, L53 |
| B027-03 | `onlyAdminCanListCoupons` | JUnit, L64 |

#### B028 — PromotionPostgresIntegrationTest

Hai consume cạnh tranh tại quota cuối chỉ một lượt dùng thành công.

Nguồn: [PromotionPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/promotion/service/PromotionPostgresIntegrationTest.java). Mức/góc nhìn: **Integration (HX), PostgreSQL16**. Số method: **1**. Ranh giới cô lập có trong source: TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B028-01 | `concurrentConsumeAtLimitAllowsExactlyOneUse` | JUnit, L77 |

#### B029 — PromotionServiceTest

Eligible subtotal, làm tròn HALF_UP, discount không âm, gộp dòng, start inclusive/expiry exclusive và các nhóm inactive/future/quota/minimum/category/stock.

Nguồn: [PromotionServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/promotion/service/PromotionServiceTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **4**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B029-01 | `percentageUsesOnlyEligibleSubtotalAndRoundsHalfUp` | JUnit, L40 |
| B029-02 | `fixedDiscountCannotMakeTotalNegativeAndDuplicateLinesAreMerged` | JUnit, L60 |
| B029-03 | `boundaryIsStartInclusiveAndExpiryExclusive` | JUnit, L75 |
| B029-04 | `rejectsInactiveFutureExhaustedMinimumCategoryAndUnavailableCases` | JUnit, L92 |

### 7.8. order

#### B030 — AdminOrderControllerTest

Admin list/filter, work queue không bị hiểu thành orderId, quyền customer, transition hợp lệ và lỗi transition.

Nguồn: [AdminOrderControllerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/controller/AdminOrderControllerTest.java). Mức/góc nhìn: **Spring component/integration (HD boundary / HX), profile theo source**. Số method: **5**. Ranh giới cô lập có trong source: Spring MockitoBean, TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B030-01 | `adminCanListAndFilterAllOrders` | JUnit, L45 |
| B030-02 | `workQueueIsAdminOnlyAndNotAnOrderIdRoute` | JUnit, L66 |
| B030-03 | `customerCannotAccessAdminOrders` | JUnit, L75 |
| B030-04 | `adminCanMoveConfirmedOrderToProcessing` | JUnit, L82 |
| B030-05 | `invalidAdminTransitionReturnsBadRequest` | JUnit, L95 |

#### B031 — OrderControllerTest

Checkout COD/ZaloPay, paging/status và HTTP lỗi authentication/ownership/validation/transition với service được mock.

Nguồn: [OrderControllerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/controller/OrderControllerTest.java). Mức/góc nhìn: **Spring component/integration (HD boundary / HX), profile theo source**. Số method: **3**. Ranh giới cô lập có trong source: Spring MockitoBean, TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B031-01 | `codAndZaloPayCheckoutReturnCreated` | JUnit, L45 |
| B031-02 | `validationAuthenticationOwnershipAndTransitionErrorsUseExpectedStatuses` | JUnit, L68 |
| B031-03 | `listSupportsPagingAndStatusFilter` | JUnit, L91 |

#### B032 — OrderReturnControllerTest

HTTP customer/admin8 endpoint, reason/version/id/status validation, ownership và mã409 ổn định; WebMvc slice với service mock.

Nguồn: [OrderReturnControllerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/controller/OrderReturnControllerTest.java). Mức/góc nhìn: **WebMvc slice (HD contract / HX mocks)**. Số method: **5**. Ranh giới cô lập có trong source: Spring MockitoBean.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B032-01 | `customerCanCheckRequestAndReadOwnReturn` | JUnit, L38 |
| B032-02 | `customerCannotAccessAnyAdminEndpointAndGuestCannotRequest` | JUnit, L50 |
| B032-03 | `adminCanListCountReadAndDecide` | JUnit, L64 |
| B032-04 | `blankReasonMissingVersionBadIdAndStatusAreValidationErrors` | JUnit, L83 |
| B032-05 | `ownershipAndVersionConflictHaveStableErrorCodes` | JUnit, L95 |

#### B033 — OrderStateMachineTest

Quyền hủy theo trạng thái, payment confirmation idempotent và fulfillment Admin không được nhảy bước.

Nguồn: [OrderStateMachineTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/domain/OrderStateMachineTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT)**. Số method: **5**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B033-01 | `customerCanCancelPendingOrConfirmedOrders` | JUnit, L12 |
| B033-02 | `customerCannotCancelAnOrderAfterProcessingStarts` | JUnit, L18 |
| B033-03 | `paymentConfirmationIsIdempotent` | JUnit, L26 |
| B033-04 | `adminCanAdvanceCoreFulfillmentFlow` | JUnit, L36 |
| B033-05 | `adminCannotSkipFulfillmentStates` | JUnit, L45 |

#### B034 — OrderAllocationTest

Phân bổ phần tiền lẻ theo UUID, bảo toàn tổng và không vượt gross từng dòng.

Nguồn: [OrderAllocationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/entity/OrderAllocationTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT)**. Số method: **1**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B034-01 | `fractionalCentsAreDistributedByUuidWithoutExceedingLineGross` | JUnit, L12 |

#### B035 — OrderCheckoutPostgresIntegrationTest

Snapshot checkout COD pending; ZaloPay commit order trước gọi provider; provider lỗi bù trừ kho và giỏ hàng.

Nguồn: [OrderCheckoutPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/service/OrderCheckoutPostgresIntegrationTest.java). Mức/góc nhìn: **Integration (HX), PostgreSQL16**. Số method: **3**. Ranh giới cô lập có trong source: Spring MockitoBean, TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B035-01 | `codCheckoutUsesCatalogSnapshotAndKeepsOrderPendingForAdminConfirmation` | JUnit, L91 |
| B035-02 | `zaloPayCheckoutCommitsOrderBeforeProviderAndReturnsRedirectUrl` | JUnit, L122 |
| B035-03 | `providerFailureCompensatesStockAndCart` | JUnit, L143 |

#### B036 — OrderEventTransactionIntegrationTest

Order event chỉ publish khi commit và đúng một lần; rollback không publish.

Nguồn: [OrderEventTransactionIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/service/OrderEventTransactionIntegrationTest.java). Mức/góc nhìn: **Spring component/integration (HD boundary / HX), profile theo source**. Số method: **2**. Ranh giới cô lập có trong source: Spring MockitoBean.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B036-01 | `rollbackDoesNotPublishOrderEvent` | JUnit, L23 |
| B036-02 | `commitPublishesOrderEventExactlyOnce` | JUnit, L33 |

#### B037 — OrderExpirationPostgresIntegrationTest

Chỉ hết hạn ZaloPay pending đủ cũ, nhả reservation atomic; callback thành công muộn không hồi sinh đơn hoặc nhả kho lại.

Nguồn: [OrderExpirationPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/service/OrderExpirationPostgresIntegrationTest.java). Mức/góc nhìn: **Integration (HX), PostgreSQL16**. Số method: **2**. Ranh giới cô lập có trong source: Spring MockitoBean, TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B037-01 | `expiresOnlyOldPendingZaloPayAndReleasesReservationAtomically` | JUnit, L85 |
| B037-02 | `lateSuccessfulCallbackAfterExpirationMarksRefundedWithoutResurrectingOrReleasingAgain` | JUnit, L131 |

#### B038 — OrderPostgresIntegrationTest

Counter đơn đồng thời, callback/hủy/compensation, warning hoàn tiền thủ công, COD workbench, expectedStatus, coupon khi hủy, consume reservation khi DELIVERED và paymentUrl chỉ khi còn thanh toán được.

Nguồn: [OrderPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/service/OrderPostgresIntegrationTest.java). Mức/góc nhìn: **Integration (HX), PostgreSQL16**. Số method: **15**. Ranh giới cô lập có trong source: Spring MockitoBean, TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B038-01 | `dailyCounterAllocatesUniqueGaplessValuesUnderConcurrency` | JUnit, L100 |
| B038-02 | `callbackAndCancellationRaceNeverResurrectsOrReleasesTwice` | JUnit, L108 |
| B038-03 | `paymentInitializationCompensationCancelsAndRestoresResourcesExactlyOnce` | JUnit, L130 |
| B038-04 | `successfulZaloPayPaymentPublishesConfirmedOrderSnapshotForEmail` | JUnit, L152 |
| B038-05 | `cancellingPaidZaloPayOrderWarnsThatManualRefundIsRequired` | JUnit, L175 |
| B038-06 | `latePaymentAfterCancellationWarnsThatManualRefundIsRequired` | JUnit, L194 |
| B038-07 | `adminCanFilterOrdersAndAdvanceAValidStatus` | JUnit, L211 |
| B038-08 | `workbenchQueueExcludesPendingZaloPayAndListsOldestCodWithRecipientAndQuantity` | JUnit, L231 |
| B038-09 | `staleExpectedStatusCannotPerformAnotherTransitionOrInventoryMutation` | JUnit, L248 |
| B038-10 | `unpaidOnlineOrderCannotBeManuallyConfirmed` | JUnit, L261 |
| B038-11 | `adminCanListOrdersWithoutOptionalFilters` | JUnit, L271 |
| B038-12 | `adminCancellationRevertsCouponUsage` | JUnit, L281 |
| B038-13 | `deliveringCodOrderConsumesReservationAndMarksPaymentPaid` | JUnit, L293 |
| B038-14 | `failedZaloPayReconciliationCancelsOrderAndReleasesReservation` | JUnit, L307 |
| B038-15 | `pendingZaloPayOrderDetailExposesSavedPaymentUrlOnlyWhilePayable` | JUnit, L325 |

#### B039 — OrderReturnPostgresIntegrationTest

Nghiệm thu return với DB thật: biên7 ngày, duplicate/race/version, receipts/kho/coupon, rollback, search/detail, generic RETURNED bị cấm, review cũ giữ và quyền từ đơn khác.

Nguồn: [OrderReturnPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/service/OrderReturnPostgresIntegrationTest.java). Mức/góc nhìn: **Integration (HX), PostgreSQL16**. Số method: **15**. Ranh giới cô lập có trong source: Spring MockitoBean.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B039-01 | `approvalRestoresStockAndExpiredCouponExactlyOnceWithoutRefunding` | tham số hóa, L106 |
| B039-02 | `duplicateRequestsAreSerializedAndOtherUserIsDenied` | JUnit, L130 |
| B039-03 | `twoApprovalsOnlyRestockAndRevertCouponOnce` | JUnit, L139 |
| B039-04 | `approveRejectRaceHasExactlyOneDecision` | JUnit, L148 |
| B039-05 | `adminWithStaleVersionCannotRejectApprovedReturn` | JUnit, L157 |
| B039-06 | `requestAtExactlySevenDaysSucceedsButOneMicrosecondLaterFails` | JUnit, L169 |
| B039-07 | `couponFailureRollsBackOrderReturnStockHistoryAndReceipt` | JUnit, L182 |
| B039-08 | `missingVariantAndZeroCouponUsageDoNotPartiallyApprove` | JUnit, L194 |
| B039-09 | `noCouponOrderCanReturnAndChangedReceiptPayloadConflicts` | JUnit, L207 |
| B039-10 | `rejectionAndStaleVersionPreserveAllResources` | JUnit, L218 |
| B039-11 | `eligibilityUsesFirstDeliveryAndAllowsCompletedAndExactlySevenDays` | JUnit, L230 |
| B039-12 | `adminMayApproveTimelyRequestAfterWindowAndGenericReturnedIsForbidden` | JUnit, L240 |
| B039-13 | `groupingMultipleLinesOfSameVariantAndSearchDetailWork` | JUnit, L249 |
| B039-14 | `approvedExistingReviewAndRatingAggregateArePreserved` | JUnit, L266 |
| B039-15 | `anotherDeliveredPurchaseOfSameProductRemainsEligible` | JUnit, L279 |

#### B040 — OrderReturnServiceTest

Kiểm tra điều kiện/first delivery bằng clock cố định, biên đến nanosecond, quyền sở hữu, duplicate, thứ tự Order→Return→Inventory→Coupon, PAID giữ nguyên và reject/idempotency.

Nguồn: [OrderReturnServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/order/service/OrderReturnServiceTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **11**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B040-01 | `exactlySevenDaysIsAllowedAndOneNanosecondOverIsNot` | JUnit, L53 |
| B040-02 | `usesFirstDeliveryNotCompletionOrOrderDate` | JUnit, L59 |
| B040-03 | `undeliveredOrTerminalInvalidOrdersCannotReturn` | tham số hóa, L66 |
| B040-04 | `unpaidMissingAndFutureDeliveryAreRejected` | JUnit, L72 |
| B040-05 | `anotherUserCannotReadOrRequestReturn` | JUnit, L82 |
| B040-06 | `duplicateRequestReturnsOriginalAndDoesNotMutateResources` | JUnit, L90 |
| B040-07 | `approveLocksOrderThenReturnThenRestocksThenCouponAndKeepsPaid` | JUnit, L98 |
| B040-08 | `approveAfterDeadlineUsesOriginalTimelyRequestAndRetryDoesNotRestock` | JUnit, L112 |
| B040-09 | `rejectionLeavesOrderStockAndCouponUnchangedAndOppositeDecisionConflicts` | JUnit, L123 |
| B040-10 | `staleVersionAndBlankRejectionAreRejectedBeforeResourceMutation` | JUnit, L134 |
| B040-11 | `genericUpdateDoesNotPermitReturned` | JUnit, L142 |

### 7.9. payment

#### B041 — ZaloPayReturnControllerTest

Browser-return public được xác minh checksum, đối soát order; checksum sai400, transaction lạ404, service được mock.

Nguồn: [ZaloPayReturnControllerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/payment/controller/ZaloPayReturnControllerTest.java). Mức/góc nhìn: **Spring component/integration (HD boundary / HX), profile theo source**. Số method: **3**. Ranh giới cô lập có trong source: Spring MockitoBean, TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B041-01 | `publicReturnVerificationRespondsWithReconciledOrder` | JUnit, L47 |
| B041-02 | `invalidChecksumReturnsMappedBadRequest` | JUnit, L63 |
| B041-03 | `unknownTransactionReturnsNotFound` | JUnit, L75 |

#### B042 — PaymentTransactionTest

Entity payment success idempotent, không bị downgrade và có thể phục hồi kết quả query failed khi có thành công đã xác minh.

Nguồn: [PaymentTransactionTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/payment/entity/PaymentTransactionTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT)**. Số method: **2**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B042-01 | `successIsIdempotentAndCannotBeDowngraded` | JUnit, L14 |
| B042-02 | `verifiedSuccessCanRecoverAPreviouslyFailedQueryResult` | JUnit, L24 |

#### B043 — PaymentPostgresIntegrationTest

Callback lặp và create đồng thời chỉ tạo/notify một lần; provider lỗi vẫn giữ attempt pending để reconcile an toàn.

Nguồn: [PaymentPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/payment/service/PaymentPostgresIntegrationTest.java). Mức/góc nhìn: **Integration (HX), PostgreSQL16**. Số method: **3**. Ranh giới cô lập có trong source: Spring MockitoBean, TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B043-01 | `concurrentDuplicateCallbacksCompleteAndNotifyExactlyOnce` | JUnit, L96 |
| B043-02 | `concurrentCreatesPersistOnceBeforeCallingProviderOnce` | JUnit, L119 |
| B043-03 | `providerFailureKeepsPendingAttemptForSafeReconciliation` | JUnit, L137 |

#### B044 — PaymentReconcilerTest

Scheduler chỉ query transaction pending đủ cũ; xử lý transaction đơn hủy theo cấu hình ngay cả khi provider query tắt.

Nguồn: [PaymentReconcilerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/payment/service/PaymentReconcilerTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **2**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B044-01 | `configuredSchedulerQueriesOnlyOldPendingTransactions` | JUnit, L26 |
| B044-02 | `disabledProviderQueryStillClosesCancelledOrderTransactions` | JUnit, L44 |

#### B045 — PaymentServiceTest

Ngày Việt Nam trong mã giao dịch, lưu/reuse attempt, MAC/amount, callback idempotent, reconcile và late success của đơn hủy.

Nguồn: [PaymentServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/payment/service/PaymentServiceTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **8**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B045-01 | `createUsesVietnamDatePrefixAndPersistsProviderResponse` | JUnit, L51 |
| B045-02 | `createReusesTheActiveAttemptWithoutCallingProviderAgain` | JUnit, L84 |
| B045-03 | `createDoesNotReopenATerminalFailedOrder` | JUnit, L99 |
| B045-04 | `validCallbackCompletesOnceAndNotifiesOrderPortOnce` | JUnit, L114 |
| B045-05 | `invalidMacAndAmountMismatchAreRejectedWithoutChangingPayment` | JUnit, L131 |
| B045-06 | `reconciliationUsesTheSameIdempotentCompletionHandler` | JUnit, L146 |
| B045-07 | `failedReconciliationNotifiesOrderOnce` | JUnit, L163 |
| B045-08 | `cancelledOrderPaymentClosesAsFailedButLateSuccessStillCompletes` | JUnit, L180 |

#### B046 — ZaloPayReturnServiceTest

Checksum phải đúng trước lookup, unknown transaction, reconcile pending; browser cancellation giữ pending và không tự query lại.

Nguồn: [ZaloPayReturnServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/payment/service/ZaloPayReturnServiceTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **4**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B046-01 | `rejectsInvalidChecksumBeforeLookingUpTransaction` | JUnit, L42 |
| B046-02 | `rejectsUnknownTransactionAfterValidChecksum` | JUnit, L54 |
| B046-03 | `reconcilesPendingTransactionAndReturnsServerOrderState` | JUnit, L65 |
| B046-04 | `userCancelledReturnKeepsPendingStateWithoutReconciliation` | JUnit, L85 |

#### B047 — ZaloPaySandboxSmokeTest

Hai method opt-in gọi sandbox create/query thật. Create tạo URL cho hoàn tất bên ngoài; query cần appTransId đã thành công. Không tự nhập thẻ/OTP trên hosted UI.

Nguồn: [ZaloPaySandboxSmokeTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/payment/service/ZaloPaySandboxSmokeTest.java). Mức/góc nhìn: **Provider sandbox integration (HX), opt-in; profile dev**. Số method: **2**. Ranh giới cô lập có trong source: TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B047-01 | `createsRealSandboxPaymentForManualCompletion` | JUnit, L28 |
| B047-02 | `queriesRealCompletedSandboxPayment` | JUnit, L58 |

#### B048 — HttpZaloPayGatewayTest

Kiểm tra HTTP form ký đúng, redirect fallback, ánh xạ trạng thái provider và toString không lộ key. MockRestServiceServer chặn request của RestClient để giả lập response, không gọi sandbox/provider thật.

Nguồn: [HttpZaloPayGatewayTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/payment/zalopay/HttpZaloPayGatewayTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT)**. Số method: **4**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B048-01 | `createOrderPostsSignedFormAndReturnsPaymentUrl` | JUnit, L45 |
| B048-02 | `createOrderFallsBackToConfiguredRedirectWhenReturnUrlIsBlank` | JUnit, L71 |
| B048-03 | `queryMapsProviderStatuses` | JUnit, L87 |
| B048-04 | `propertiesNeverExposeCredentialsThroughToString` | JUnit, L114 |

#### B049 — ZaloPayPropertiesTest

Timeout outbound hữu hạn; tách điều kiện cấu hình callback/query, tránh yêu cầu dư key hoặc browser URL.

Nguồn: [ZaloPayPropertiesTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/payment/zalopay/ZaloPayPropertiesTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT)**. Số method: **3**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B049-01 | `outboundCallsHaveFiniteTimeoutsByDefault` | JUnit, L9 |
| B049-02 | `callbackConfigurationNeedsOnlyEnabledAppIdAndCallbackKey` | JUnit, L17 |
| B049-03 | `queryConfigurationDoesNotDependOnBrowserUrlsOrCallbackKey` | JUnit, L29 |

#### B050 — ZaloPaySignerTest

HMAC đúng thứ tự field, callback data thay đổi/malformed MAC bị loại, redirect checksum dùng đúng key/field order.

Nguồn: [ZaloPaySignerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/payment/zalopay/ZaloPaySignerTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT)**. Số method: **3**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B050-01 | `createOrderMacUsesTheDocumentedFieldOrder` | JUnit, L9 |
| B050-02 | `callbackVerificationRejectsChangedDataAndMalformedMac` | JUnit, L28 |
| B050-03 | `redirectVerificationUsesCallbackKeyAndDocumentedFieldOrder` | JUnit, L39 |

### 7.10. review

#### B051 — AdminReviewControllerTest

HTTP401/403/200 theo role, Admin cập nhật status qua service mock.

Nguồn: [AdminReviewControllerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/review/controller/AdminReviewControllerTest.java). Mức/góc nhìn: **Spring component/integration (HD boundary / HX), profile theo source**. Số method: **4**. Ranh giới cô lập có trong source: Spring MockitoBean, TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B051-01 | `getReviews_unauthenticated_returns401` | JUnit, L40 |
| B051-02 | `getReviews_customerRole_returns403` | JUnit, L46 |
| B051-03 | `getReviews_adminRole_returns200` | JUnit, L53 |
| B051-04 | `updateStatus_adminRole_updatesStatus` | JUnit, L67 |

#### B052 — ReviewControllerTest

Public list/summary, eligibility cần auth, rating/body validation và create trả201 PENDING.

Nguồn: [ReviewControllerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/review/controller/ReviewControllerTest.java). Mức/góc nhìn: **Spring component/integration (HD boundary / HX), profile theo source**. Số method: **8**. Ranh giới cô lập có trong source: Spring MockitoBean, TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B052-01 | `publicGetProductReviews_allowedWithoutAuth` | JUnit, L44 |
| B052-02 | `publicGetProductReviewSummary_allowedWithoutAuth` | JUnit, L58 |
| B052-03 | `getEligibility_unauthenticated_returns401` | JUnit, L70 |
| B052-04 | `getEligibility_authenticated_returnsEligibility` | JUnit, L77 |
| B052-05 | `createReview_unauthenticated_returns401` | JUnit, L93 |
| B052-06 | `createReview_invalidRating_returns400` | JUnit, L101 |
| B052-07 | `createReview_contentOver1000Characters_returns400` | JUnit, L112 |
| B052-08 | `createReview_valid_returns201WithPending` | JUnit, L124 |

#### B053 — ReviewStateMachineTest

Khởi tạo PENDING, approve/reject hợp lệ và idempotent, cấm cross-terminal, kiểm tra rating và trim content.

Nguồn: [ReviewStateMachineTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/review/entity/ReviewStateMachineTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT)**. Số method: **9**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B053-01 | `newReview_isPending` | JUnit, L14 |
| B053-02 | `pendingToApproved_succeeds` | JUnit, L20 |
| B053-03 | `pendingToRejected_succeeds` | JUnit, L29 |
| B053-04 | `approveAlreadyApproved_isIdempotent` | JUnit, L38 |
| B053-05 | `rejectAlreadyRejected_isIdempotent` | JUnit, L48 |
| B053-06 | `approvedToRejected_isForbidden` | JUnit, L58 |
| B053-07 | `rejectedToApproved_isForbidden` | JUnit, L68 |
| B053-08 | `invalidRating_throwsException` | tham số hóa, L78 |
| B053-09 | `content_isTrimmed` | JUnit, L86 |

#### B054 — ReviewRuntimeSmokeTest

Runtime integration bằng MockMvc/PostgreSQL và đối soát notification trong phạm vi test. Không có Chrome và không được gọi là browser E2E.

Nguồn: [ReviewRuntimeSmokeTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/review/ReviewRuntimeSmokeTest.java). Mức/góc nhìn: **Integration (HX), PostgreSQL16**. Số method: **1**. Ranh giới cô lập có trong source: TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B054-01 | `executeFullReviewRuntimeSmokeFlow` | JUnit, L88 |

#### B055 — AdminReviewServiceTest

Khóa Product trước Review, cập nhật aggregate khi approve, reject không tính pending và cấm chuyển ngược terminal.

Nguồn: [AdminReviewServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/review/service/AdminReviewServiceTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **5**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B055-01 | `updateStatus_approve_locksProduct_updatesAggregate` | JUnit, L48 |
| B055-02 | `updateStatus_reject_locksProduct_doesNotUpdateProductIfNoApproved` | JUnit, L68 |
| B055-03 | `updateStatus_reApproveAlreadyApproved_isIdempotent` | JUnit, L87 |
| B055-04 | `updateStatus_fromApprovedToRejected_throws400` | JUnit, L102 |
| B055-05 | `updateStatus_fromRejectedToApproved_throws400` | JUnit, L113 |

#### B056 — ReviewPostgresIntegrationTest

Quyền từ đơn giao hàng, review pending chưa đổi aggregate, duplicate409, approve/reject idempotency và race moderation/create.

Nguồn: [ReviewPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/review/service/ReviewPostgresIntegrationTest.java). Mức/góc nhìn: **Integration (HX), PostgreSQL16**. Số method: **10**. Ranh giới cô lập có trong source: TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B056-01 | `createPendingReview_fromDeliveredOrder_success_andAggregateUntouchedUntilApproved` | JUnit, L76 |
| B056-02 | `createReview_whenOrderNotDelivered_rejectedWith403` | JUnit, L110 |
| B056-03 | `createReview_whenUserNeverPurchased_rejectedWith403` | JUnit, L124 |
| B056-04 | `duplicateReview_sameUserAndProduct_rejectedWith409` | JUnit, L135 |
| B056-05 | `adminRejectReview_doesNotAffectProductAggregate` | JUnit, L151 |
| B056-06 | `idempotentApprove_doesNotChangeAggregate` | JUnit, L170 |
| B056-07 | `crossTransition_betweenTerminalStates_isForbidden` | JUnit, L189 |
| B056-08 | `concurrentModeration_onSameProduct_updatesAggregateConsistently` | JUnit, L207 |
| B056-09 | `concurrentOppositeModeration_onSameReview_allowsOnlyOneTerminalTransition` | JUnit, L237 |
| B056-10 | `concurrentCreateReview_sameUserAndProduct_oneSucceedsOneFails` | JUnit, L264 |

#### B057 — ReviewServiceTest

Product/not-found/duplicate, order item eligibility, chọn candidate, tạo pending, stable reason và batch-load author thay N+1.

Nguồn: [ReviewServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/review/service/ReviewServiceTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **11**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B057-01 | `createReview_productNotFound_throws404` | JUnit, L58 |
| B057-02 | `createReview_alreadyReviewed_throws409` | JUnit, L68 |
| B057-03 | `createReview_withSpecificOrderItem_notEligible_throws403` | JUnit, L79 |
| B057-04 | `createReview_withSpecificOrderItem_alreadyUsed_throws409` | JUnit, L92 |
| B057-05 | `createReview_withoutOrderItem_noCandidates_throws403` | JUnit, L104 |
| B057-06 | `createReview_success_resolvesCandidate_createsPending` | JUnit, L116 |
| B057-07 | `getEligibility_alreadyReviewed_returnsIneligible` | JUnit, L140 |
| B057-08 | `getEligibility_hasDeliveredOrder_returnsEligible` | JUnit, L150 |
| B057-09 | `getEligibility_specificOrderItem_validatesAndReturnsThatItem` | JUnit, L163 |
| B057-10 | `getEligibility_specificOrderItemNotEligible_returnsStableReason` | JUnit, L176 |
| B057-11 | `getProductReviews_loadsAuthorsInOneBatch` | JUnit, L188 |

### 7.11. recommendation

#### B058 — RecommendationBindingMigrationTest

Dọn binding broker cũ idempotent, không gây log nhiễu khi queue chưa có hoặc cleanup lặp.

Nguồn: [RecommendationBindingMigrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/consumer/RecommendationBindingMigrationTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **2**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B058-01 | `freshBrokerWithoutRecommendationQueueIsQuietNoOp` | JUnit, L24 |
| B058-02 | `cleanupCanRunRepeatedlyWithoutInfoOrWarningNoiseWhenQueueExists` | JUnit, L34 |

#### B059 — RecommendationEventConsumerTest

ZaloPay đã tạo PURCHASE khi paid thì DELIVERED không tạo trùng; status change chưa paid không sinh PURCHASE.

Nguồn: [RecommendationEventConsumerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/consumer/RecommendationEventConsumerTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **2**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B059-01 | `zaloPayDeliveredAfterPaymentPurchaseDoesNotCreateAnotherPurchase` | JUnit, L30 |
| B059-02 | `unpaidZaloPayStatusChangeNeverCreatesPurchase` | JUnit, L45 |

#### B060 — BehaviorEventControllerTest

Gọi trực tiếp method controller với session header sai và dependency mock, kiểm tra INVALID_SESSION_ID. Đây là unit của controller, không dùng MockMvc/HTTP server trong lớp này.

Nguồn: [BehaviorEventControllerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/controller/BehaviorEventControllerTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **1**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B060-01 | `malformedSessionHeaderUsesCanonicalCode` | JUnit, L17 |

#### B061 — RecommendationComputeBenchmarkTest

Opt-in đo compute user/trending và batch hoàn thành thật, đếm SQL, so batch shared context với đường đọc cũ trên DB clone cố định; không phải load test production.

Nguồn: [RecommendationComputeBenchmarkTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/RecommendationComputeBenchmarkTest.java). Mức/góc nhìn: **Compute/SQL benchmark (HT/HX), opt-in; DB clone + Redis14**. Số method: **1**. Ranh giới cô lập có trong source: TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B061-01 | `measureWarmComputeTrendingAndActualBatchCompletion` | JUnit, L86 |

#### B062 — RecommendationOnlineIntegrationTest

MockMvc kết hợp PostgreSQL/Redis thật, bulk SQL bounded, after-commit, lọc catalog/stock/purchased/PDP, session boost, single-flight, permissions, snapshot và fallback khi Redis lỗi.

Nguồn: [RecommendationOnlineIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/RecommendationOnlineIntegrationTest.java). Mức/góc nhìn: **Integration (HX), PostgreSQL16 + Redis7**. Số method: **18**. Ranh giới cô lập có trong source: Spring SpyBean, TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B062-01 | `contextCatalogLookupIsBoundedOrderedAndHonorsParentActivation` | JUnit, L121 |
| B062-02 | `publicFreshnessIsAfterCommitEvenInsideAnOuterTransactionAndNeverOnRollback` | JUnit, L144 |
| B062-03 | `httpContextBoostsWithoutWritingEventsAndExcludesItsOwnProduct` | JUnit, L158 |
| B062-04 | `inventoryBulkUsesExactlyOneSqlAndHonorsActiveVariantAndReservation` | JUnit, L168 |
| B062-05 | `personalizedFiltersStockPurchasedAndPdpWithoutLeakingMetadata` | JUnit, L186 |
| B062-06 | `staleCachedProductIsRecheckedThroughCatalog` | JUnit, L199 |
| B062-07 | `guestSessionBoostReadsRealRedisAndRejectsInvalidHeaderAndK` | JUnit, L206 |
| B062-08 | `twoConcurrentMissRequestsReturnTrendingAndComputeOnce` | JUnit, L219 |
| B062-09 | `adminPermissionsAndConcurrentRequestsReturn200And409` | JUnit, L238 |
| B062-10 | `purchaseTwoProductsTriggersOnceAfterCommitAndRedeliveryIsNoop` | JUnit, L264 |
| B062-11 | `purchaseRollbackDoesNotTriggerOrPersistEvents` | JUnit, L280 |
| B062-12 | `redisCacheWriteFailureCannotRollbackSnapshot` | JUnit, L288 |
| B062-13 | `redisUnavailableServingReturnsDatabaseBootstrapInsteadOf500` | JUnit, L295 |
| B062-14 | `coldUserFallsBackWithoutCreatingLongTermSnapshot` | JUnit, L303 |
| B062-15 | `firstHistoryRequestInitializesSnapshotOnceInBackground` | JUnit, L311 |
| B062-16 | `guestRequestDoesNotInitializeAuthenticatedUsersHistory` | JUnit, L343 |
| B062-17 | `trendingCacheMissUsesBoundedCatalogBootstrapAndWrites15MinuteTtl` | JUnit, L352 |
| B062-18 | `behaviorWithoutTrendingProjectionServesUncachedCatalogWhileRefreshing` | JUnit, L360 |

#### B063 — BehaviorEventServiceTest

Chỉ event mới đã commit kích hoạt freshness; dedup VIEW vẫn cập nhật session, DB không mất vì Redis lỗi; identity/type/metadata/rate-limit đúng boundary.

Nguồn: [BehaviorEventServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/BehaviorEventServiceTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **6**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B063-01 | `onlyCommittedNewAuthenticatedEventsTriggerTypedFreshness` | JUnit, L29 |
| B063-02 | `duplicateViewSkipsDatabaseButRefreshesSessionContext` | JUnit, L64 |
| B063-03 | `redisFailureDoesNotLoseRecordedDatabaseEvent` | JUnit, L78 |
| B063-04 | `rejectsMissingIdentityWithCanonicalCode` | JUnit, L95 |
| B063-05 | `rejectsSystemEventTypeAndArbitraryMetadataWithCanonicalCodes` | JUnit, L103 |
| B063-06 | `appliesRateLimitBeforePersistence` | JUnit, L116 |

#### B064 — CandidateScoringServiceTest

Năm tín hiệu/price multiplier, top150/tie-break, shared context không đổi kết quả; catalog/event đọc một lần mỗi batch và trending fallback theo totalSold.

Nguồn: [CandidateScoringServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/CandidateScoringServiceTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **7**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B064-01 | `sharedContextAndStandalonePathProduceExactlyTheSameRecords` | JUnit, L27 |
| B064-02 | `batchReadsGlobalCatalogAndEventsOnceForAllUsersAndTrending` | JUnit, L37 |
| B064-03 | `personalSignalsUseOneHistoryReadEvenWhenLateEventsArriveDuringComputation` | JUnit, L54 |
| B064-04 | `tv14TrendingZeroPopularityTieUsesBayesianRatingBeforeUuid` | JUnit, L84 |
| B064-05 | `combinesFiveSignalsAndPriceMultiplierThenOverwritesUserCache` | JUnit, L97 |
| B064-06 | `retainsOnlyTop150CandidatesWithDeterministicTieBreak` | JUnit, L126 |
| B064-07 | `trendingFallsBackToTotalSoldWhenNoBehaviorExists` | JUnit, L146 |

#### B065 — ClientIpResolverTest

Không tin forwarded header từ client lạ; chỉ lấy forwarded IP khi đi qua trusted proxy.

Nguồn: [ClientIpResolverTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/ClientIpResolverTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **2**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B065-01 | `ignoresForwardedHeaderFromUntrustedClient` | JUnit, L12 |
| B065-02 | `usesFirstForwardedAddressOnlyBehindTrustedProxy` | JUnit, L20 |

#### B066 — EventRateLimiterTest

Khi Redis rate-limit lỗi, kiểm tra chính sách fail-open theo implementation hiện hành.

Nguồn: [EventRateLimiterTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/EventRateLimiterTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **1**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B066-01 | `redisFailureFailsOpen` | JUnit, L12 |

#### B067 — HybridScoringTest

Test vector về mẫu số0, purchased exclusion, Bayesian weighted mean, percentile/price boundary, daily UTC VIEW cap và loại future event.

Nguồn: [HybridScoringTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/HybridScoringTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT)**. Số method: **6**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B067-01 | `futureViewCannotReplaceAValidViewBeforeDailyCap` | JUnit, L17 |
| B067-02 | `tv01ZeroDenominatorsReturnZero` | JUnit, L27 |
| B067-03 | `tv02PurchasedProductIsExcludedFromInteractionDenominator` | JUnit, L34 |
| B067-04 | `tv03BayesianRatingUsesWeightedCatalogMeanAndFixedM` | JUnit, L52 |
| B067-05 | `tv04PercentileContinuousAndPriceBoundariesMatchSpec` | JUnit, L63 |
| B067-06 | `tv11DailyViewCapKeepsLatestPerCanonicalIdentityProductUtcDay` | JUnit, L85 |

#### B068 — OnlineRankingTest

Saturation, penalty/greedy reevaluation, rating/UUID tie-break, session half-life và dữ liệu thời gian/giá không hợp lệ.

Nguồn: [OnlineRankingTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/OnlineRankingTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT)**. Số method: **5**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B068-01 | `tv05Saturation` | JUnit, L15 |
| B068-02 | `tv14BayesianRatingBreaksEqualScoresBeforeUuid` | JUnit, L21 |
| B068-03 | `tv06BothPenaltiesAndFinalScoreTieBreak` | JUnit, L32 |
| B068-04 | `uuidTieBreakAndGreedyReevaluation` | JUnit, L41 |
| B068-05 | `sessionHalfLifeAndFutureEventsAndInvalidPrice` | JUnit, L48 |

#### B069 — PdpInterleavingTest

Phân slot nguồn context/pool gốc, bổ sung khi pool hết, loại overlap, diversity theo món đã chọn và giữ Home không đổi.

Nguồn: [PdpInterleavingTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/PdpInterleavingTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **7**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B069-01 | `lowBaseContextCandidatesOccupyReservedSlotsWithoutInflatingScores` | JUnit, L29 |
| B069-02 | `rareContextFallsBackAndFillsEverySupportedK` | JUnit, L49 |
| B069-03 | `exhaustedOriginalPoolFallsBackToContextAndDoesNotUnderfill` | JUnit, L58 |
| B069-04 | `overlappingSourcesRemoveSelectedProductFromBothLists` | JUnit, L67 |
| B069-05 | `diversityUsesPreviouslySelectedContextEvenAtPersonalizedSlot` | JUnit, L78 |
| B069-06 | `homeMatchesUnmodifiedDiversifyExactlyAndNeverLooksUpContext` | JUnit, L89 |
| B069-07 | `unknownOrFailedContextLookupMatchesNormalSelection` | JUnit, L103 |

#### B070 — PreferenceComputationServiceTest

Chỉ CART/WISHLIST/PURCHASE tạo price observation theo hợp đồng, không lấy mọi hành vi làm dữ liệu giá.

Nguồn: [PreferenceComputationServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/PreferenceComputationServiceTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **1**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B070-01 | `collectsOnlyCartWishlistAndOnePurchasePriceObservation` | JUnit, L21 |

#### B071 — PreferenceSnapshotPostgresIntegrationTest

V18/upsert JSON typed vào một snapshot mỗi user, cập nhật ghi đè đúng trên PostgreSQL.

Nguồn: [PreferenceSnapshotPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/PreferenceSnapshotPostgresIntegrationTest.java). Mức/góc nhìn: **Integration (HX), PostgreSQL16**. Số method: **1**. Ranh giới cô lập có trong source: TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B071-01 | `v18MigrationAndUpsertPersistTypedJsonAndOverwriteOneUserRow` | JUnit, L55 |

#### B072 — RecommendationPrecomputeCoordinatorTest

Single-flight trending/user, lease ownership, worker/submission/cache failure, canonical409 Admin và batch chung evaluationTime chịu lỗi từng user.

Nguồn: [RecommendationPrecomputeCoordinatorTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/RecommendationPrecomputeCoordinatorTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **8**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B072-01 | `fiveConcurrentTrendingMissesSubmitOneTaskAndAllowNextRefreshAfterCompletion` | JUnit, L28 |
| B072-02 | `trendingSubmissionFailureDoesNotPermanentlyBlockRefresh` | JUnit, L49 |
| B072-03 | `expiredQueuedWorkerDoesNotComputeOrDeleteAnotherOwnersLock` | JUnit, L59 |
| B072-04 | `twoMissTriggersEnqueueOnceAndReleaseOnlyAfterCacheWrite` | JUnit, L69 |
| B072-05 | `failedWorkerLeavesLockToExpire` | JUnit, L83 |
| B072-06 | `lockReadFailureNotifiesFreshnessSoAcceptedDirtyStateDoesNotRemainInFlightForever` | JUnit, L92 |
| B072-07 | `adminBusyUsesCanonical409` | JUnit, L104 |
| B072-08 | `batchUsesOneEvaluationTimeAndSurvivesUserFailure` | JUnit, L111 |

#### B073 — RecommendationServingServiceTest

Context supplement có giới hạn, giữ record/score gốc, bulk filters, không bịa popularity floor, session boost không persist, cold-cache/catalog fallback hợp lệ.

Nguồn: [RecommendationServingServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/RecommendationServingServiceTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **10**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B073-01 | `missingCategoryEntersPoolWithoutChangingExistingScoresOrCache` | JUnit, L17 |
| B073-02 | `contextDuplicatesKeepOriginalRecordAndAllSupplementsPassBulkFilters` | JUnit, L53 |
| B073-03 | `failedOrEmptySupplementLookupKeepsOriginalPool` | JUnit, L77 |
| B073-04 | `homeDoesNotPerformContextLookup` | JUnit, L90 |
| B073-05 | `zeroSoldSupplementsRemainZeroRatherThanReceivingAnArtificialFloor` | JUnit, L98 |
| B073-06 | `contextBoostsWithoutPersistingOrChangingBaseScore` | JUnit, L117 |
| B073-07 | `existingContextViewKeepsItsOriginalTimestampAndIsNotCountedTwice` | JUnit, L128 |
| B073-08 | `unavailableContextDoesNotBreakServingAndExclusionRemainsIndependent` | JUnit, L142 |
| B073-09 | `behaviorColdCacheServesCatalogImmediatelyWithoutOverwritingTrending` | JUnit, L167 |
| B073-10 | `catalogFallbackStillFiltersStockAndPurchasedProducts` | JUnit, L187 |

#### B074 — RedisCandidateCacheIntegrationTest

Redis thật: overwrite personalized/trending đúng JSON shape và TTL chuẩn.

Nguồn: [RedisCandidateCacheIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/RedisCandidateCacheIntegrationTest.java). Mức/góc nhìn: **Integration (HX), Redis7**. Số method: **1**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B074-01 | `overwritesPersonalizedAndTrendingCachesWithCanonicalTtlAndJsonShape` | JUnit, L46 |

#### B075 — RedisCandidateFallbackTest

Tuổi cache dựa Redis TTL thay vì thời điểm scoring; giữ projection hợp lệ khi Redis lỗi nhưng không hồi sinh projection đã hết hạn.

Nguồn: [RedisCandidateFallbackTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/RedisCandidateFallbackTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **3**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B075-01 | `cacheLifetimeComesFromRedisTtlNotTheHistoricalScoringTime` | JUnit, L17 |
| B075-02 | `retainsActualTrendingProjectionDuringRedisFailure` | JUnit, L31 |
| B075-03 | `expiredProjectionIsNotKeptAliveByRedisFailure` | JUnit, L43 |

#### B076 — RedisSessionEventStoreIntegrationTest

Redis thật: dedup pair, trim20, TTL, snapshot session, compare-delete owner lock và đồng thời cả bucket identity/IP.

Nguồn: [RedisSessionEventStoreIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/RedisSessionEventStoreIntegrationTest.java). Mức/góc nhìn: **Integration (HX), Redis7**. Số method: **4**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B076-01 | `tv08ReplacesPairTrimsTwentyAndRefreshesTtl` | JUnit, L46 |
| B076-02 | `sessionRecordCarriesCatalogSnapshotNeededByOnlineSimilarity` | JUnit, L70 |
| B076-03 | `compareDeleteOnlyReleasesOwnedLock` | JUnit, L87 |
| B076-04 | `tv13RequiresBothIdentityAndIpBuckets` | JUnit, L97 |

#### B077 — SystemBehaviorEventServiceTest

PURCHASE dùng effective time, gộp theo product; chỉ insert mới kích hoạt refresh, redelivery không làm lại.

Nguồn: [SystemBehaviorEventServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/SystemBehaviorEventServiceTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **2**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B077-01 | `purchaseUsesEffectiveTimeAggregatesProductAndRefreshesOnlyOnInsert` | JUnit, L27 |
| B077-02 | `redeliveryNoOpDoesNotTriggerRefresh` | JUnit, L52 |

#### B078 — TelemetryPostgresIntegrationTest

Chữ ký user/product/render/expiry, implicit click atomic, batch rollback/race, weighted CTR và cohort/asOf Việt Nam, loại legacy/test, audience coverage và API/rate-limit.

Nguồn: [TelemetryPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/TelemetryPostgresIntegrationTest.java). Mức/góc nhìn: **Integration (HX), PostgreSQL16**. Số method: **10**. Ranh giới cô lập có trong source: TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B078-01 | `tokenCannotBeTamperedReplayedForDifferentUserProductRenderOrAfterExpiry` | JUnit, L60 |
| B078-02 | `implicitClickIsAtomicIdempotentAndDoesNotTouchFiveFactorEvents` | JUnit, L71 |
| B078-03 | `explicitClickRequiresImpressionAndInvalidBatchRollsBackEverything` | JUnit, L78 |
| B078-04 | `parallelRetryCreatesExactlyOneImpressionAndClick` | JUnit, L86 |
| B078-05 | `ctrIsWeightedNotAveragesAndWidgetRatioUsesObservedRenders` | JUnit, L93 |
| B078-06 | `impressionCohortKeepsLaterClicksAtAsOfAndVietnamDayBoundary` | JUnit, L101 |
| B078-07 | `legacyAndTestRowsNeverEnterLiveMetrics` | JUnit, L110 |
| B078-08 | `coverageUsesSameVerifiedCustomerOnlyAudienceAndVersionedProfiles` | JUnit, L115 |
| B078-09 | `httpGuardsBatchValidationAndRateLimits` | JUnit, L125 |
| B078-10 | `responseTokensAreCustomerOnlyAndLegacyFieldsRemain` | JUnit, L138 |

#### B079 — UserFreshnessTrackerTest

Threshold/cooldown, pending trong compute, first trigger/thin snapshot, disabled/guest/system, retry worker, high-value concurrency và sweeper RAM không đọc snapshot toàn DB.

Nguồn: [UserFreshnessTrackerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/recommendation/service/UserFreshnessTrackerTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **13**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B079-01 | `thresholdViewsEnqueueButFewerDoNot` | JUnit, L30 |
| B079-02 | `cartTriggersButCooldownPreservesLaterSignals` | JUnit, L37 |
| B079-03 | `busyLockKeepsDirtyCountersForNextAttempt` | JUnit, L47 |
| B079-04 | `eventsDuringComputeRemainPendingAfterCompletionWithoutImmediateRequeue` | JUnit, L53 |
| B079-05 | `newUserFirstTriggerIsNotDelayed` | JUnit, L64 |
| B079-06 | `thinSnapshotUsesTenSecondCooldownInsteadOfSixty` | JUnit, L69 |
| B079-07 | `disabledGuestAndSystemEventsNeverEnterFreshness` | JUnit, L81 |
| B079-08 | `failedWorkerRestoresAcceptedSignalsForNextEligibleAttempt` | JUnit, L89 |
| B079-09 | `concurrentHighValueEventsOnlyEnqueueOneComputation` | JUnit, L96 |
| B079-10 | `laterAdminOrBatchCompletionAlsoRefreshesTheFreshnessCooldown` | JUnit, L104 |
| B079-11 | `sweeperReleasesPendingHighValueWithoutAnotherEventAndDoesNotReadSnapshots` | JUnit, L114 |
| B079-12 | `sweeperRespectsThresholdDisabledAndFailedEnqueueRetry` | JUnit, L127 |
| B079-13 | `workerFailureSignalsAreEventuallyRetriedBySweeper` | JUnit, L144 |

### 7.12. notification

#### B080 — EmailConsumerTest

Điều kiện verified/email hiện tại, loại event; không gửi nhầm email cho ZaloPay pending/đơn hủy, không gửi xác nhận trùng sau paid, review không thuộc email consumer này.

Nguồn: [EmailConsumerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/notification/consumer/EmailConsumerTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **17**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B080-01 | `emailVerification_alwaysSends_regardlessOfVerificationStatus` | JUnit, L58 |
| B080-02 | `passwordReset_sendsOnlyWhenEmailVerified` | JUnit, L71 |
| B080-03 | `passwordReset_skipsWhenEmailNotVerified` | JUnit, L85 |
| B080-04 | `passwordReset_skipsWhenEventEmailDoesNotMatchCurrentUserEmail` | JUnit, L99 |
| B080-05 | `passwordReset_skipsWhenUserNotFound` | JUnit, L113 |
| B080-06 | `passwordChanged_sendsOnlyWhenEmailVerified` | JUnit, L126 |
| B080-07 | `passwordChanged_skipsWhenEmailNotVerified` | JUnit, L139 |
| B080-08 | `orderCreated_sendsOnlyWhenEmailVerified` | JUnit, L152 |
| B080-09 | `orderCreated_skipsWhenEmailNotVerified` | JUnit, L166 |
| B080-10 | `pendingZaloPayOrderCreated_doesNotSendEmail` | JUnit, L179 |
| B080-11 | `completedZaloPayPayment_sendsRichOrderConfirmationWhenEmailVerified` | JUnit, L189 |
| B080-12 | `lateCompletedZaloPayPayment_forCancelledOrderDoesNotSendEmail` | JUnit, L207 |
| B080-13 | `orderStatusChanged_sendsOnlyWhenEmailVerified` | JUnit, L224 |
| B080-14 | `pendingToConfirmed_doesNotDuplicateThePaymentConfirmationEmail` | JUnit, L239 |
| B080-15 | `cancelledOrder_doesNotSendOrderStatusEmail` | JUnit, L250 |
| B080-16 | `orderStatusChanged_skipsWhenEmailNotVerified` | JUnit, L263 |
| B080-17 | `reviewCreated_notHandledByEmailConsumer` | JUnit, L277 |

#### B081 — NotificationConsumerTest

Chuyển các order/payment/review event thành notification phù hợp, gồm khách/admin; không tạo in-app notification cho email verification.

Nguồn: [NotificationConsumerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/notification/consumer/NotificationConsumerTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **5**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B081-01 | `orderCreated_createsNotification` | JUnit, L54 |
| B081-02 | `orderStatusChanged_createsNotification` | JUnit, L78 |
| B081-03 | `paymentCompleted_createsNotification` | JUnit, L97 |
| B081-04 | `reviewCreated_createsCustomerAndAdminNotifications` | JUnit, L117 |
| B081-05 | `emailVerification_doesNotCreateInAppNotification` | JUnit, L151 |

#### B082 — NotificationControllerTest

WebMvc slice kiểm tra danh sách phân trang, unread count, đọc một/tất cả; service được mock, không phải DB/broker thật.

Nguồn: [NotificationControllerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/notification/controller/NotificationControllerTest.java). Mức/góc nhìn: **WebMvc slice (HD contract / HX mocks)**. Số method: **4**. Ranh giới cô lập có trong source: Spring MockitoBean.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B082-01 | `getNotifications_returnsPage` | JUnit, L46 |
| B082-02 | `getUnreadCount_returnsCount` | JUnit, L66 |
| B082-03 | `markAsRead_returnsSuccess` | JUnit, L79 |
| B082-04 | `markAllAsRead_returnsSuccess` | JUnit, L91 |

#### B083 — BrevoEmailServiceTest

Subject/nội dung tiếng Việt, phân biệt payment pending/paid và chuyển lỗi mail; kiểm tra qua dependency mail giả lập.

Nguồn: [BrevoEmailServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/notification/email/BrevoEmailServiceTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **9**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B083-01 | `sendEmailVerification_setsCorrectSubject` | JUnit, L41 |
| B083-02 | `sendPasswordReset_setsCorrectSubject` | JUnit, L63 |
| B083-03 | `sendPasswordChanged_setsCorrectSubject` | JUnit, L78 |
| B083-04 | `sendOrderConfirmation_setsCorrectSubject` | JUnit, L93 |
| B083-05 | `sendOrderConfirmation_marksPendingZaloPayAsAwaitingPayment` | JUnit, L115 |
| B083-06 | `sendOrderConfirmation_marksPaidZaloPayAsSuccessfulAndIncludesOrderDetails` | JUnit, L134 |
| B083-07 | `sendOrderStatusUpdate_usesVietnameseSubjectAndStatus` | JUnit, L159 |
| B083-08 | `sendPaymentConfirmation_usesVietnameseSubject` | JUnit, L176 |
| B083-09 | `sendEmailVerification_throwsOnMailError` | JUnit, L192 |

#### B084 — NotificationTest

Khởi tạo entity, id trước persistence và trường dữ liệu khi mark read.

Nguồn: [NotificationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/notification/entity/NotificationTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT)**. Số method: **3**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B084-01 | `constructorSetsFields` | JUnit, L11 |
| B084-02 | `markAsReadSetsFields` | JUnit, L29 |
| B084-03 | `idDefaultsToNullBeforePersistence` | JUnit, L40 |

#### B085 — NotificationServiceTest

Quyền sở hữu/not-found/idempotent read, unread cache hit/miss và invalidation sau đọc tất cả.

Nguồn: [NotificationServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/notification/service/NotificationServiceTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **7**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B085-01 | `markAsRead_updatesNotification` | JUnit, L42 |
| B085-02 | `markAsRead_throwsWhenNotOwned` | JUnit, L58 |
| B085-03 | `markAsRead_throwsWhenNotFound` | JUnit, L71 |
| B085-04 | `markAsRead_skipsIfAlreadyRead` | JUnit, L81 |
| B085-05 | `getUnreadCount_returnsCachedValue` | JUnit, L95 |
| B085-06 | `getUnreadCount_fallsBackToDBWhenCacheMiss` | JUnit, L107 |
| B085-07 | `markAllAsRead_invalidatesCache` | JUnit, L121 |

### 7.13. admin

#### B086 — DashboardPostgresIntegrationTest

Đối soát doanh thu theo kỳ bán/trả, loại phí vận chuyển, mốc ngày Việt Nam/asOf, AOV khi mẫu số0, snapshot phân bổ, COD-only queue, cảnh báo kho, CSV BOM/formula injection và quyền Admin.

Nguồn: [DashboardPostgresIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/admin/DashboardPostgresIntegrationTest.java). Mức/góc nhìn: **Integration (HX), PostgreSQL16**. Số method: **10**. Ranh giới cô lập có trong source: TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B086-01 | `saleAndReturnUseDifferentPeriodsAndShippingNeverEntersRevenue` | JUnit, L75 |
| B086-02 | `exactVietnamDayBoundaryAndZeroDenominators` | JUnit, L89 |
| B086-03 | `unpaidAndUnshippedDoNotCountAndLatePaidUsesEvidenceNotUpdatedAt` | JUnit, L97 |
| B086-04 | `returnOnlyPeriodIsNegativeAndRefundFlagDoesNotDeductTwice` | JUnit, L105 |
| B086-05 | `allocationReconcilesEveryCentAndPreservesKnownCategorySnapshots` | JUnit, L112 |
| B086-06 | `codOperationsIgnorePeriodAndZaloPayAndSortOldestFirst` | JUnit, L122 |
| B086-07 | `stockWarningsOnlyUseActiveProductsAndActiveSkus` | JUnit, L130 |
| B086-08 | `asOfExcludesLaterDeliveriesAndApprovalsAndLimitsGrowthWindow` | JUnit, L137 |
| B086-09 | `csvBomInjectionAndNumericNegativeArePreserved` | JUnit, L149 |
| B086-10 | `dashboardEndpointsRequireAdminValidateRangesAndReturnBoundedData` | JUnit, L157 |

### 7.14. shared

#### B087 — ApiResponseTest

Factory envelope thành công giữ data/message đúng hợp đồng API.

Nguồn: [ApiResponseTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/shared/api/ApiResponseTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT)**. Số method: **1**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B087-01 | `successFactoryWrapsDataAndMessage` | JUnit, L9 |

#### B088 — PageResponseTest

Chuyển Spring Page giữ metadata phân trang và nội dung.

Nguồn: [PageResponseTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/shared/api/PageResponseTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT)**. Số method: **1**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B088-01 | `fromPageCopiesPaginationMetadata` | JUnit, L12 |

#### B089 — RabbitMQConfigTest

Queue retry/DLX, routing payment.completed tới email và retry interceptor. Đây là kiểm tra cấu hình/bean, không chứng minh mọi broker deploy đang có đúng topology.

Nguồn: [RabbitMQConfigTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/shared/config/RabbitMQConfigTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT)**. Số method: **5**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B089-01 | `emailRetryQueueReturnsExpiredMessagesToEmailQueueThroughDefaultExchange` | JUnit, L22 |
| B089-02 | `emailQueueForwardsRejectedMessagesToDeadLetterExchange` | JUnit, L32 |
| B089-03 | `notificationRetryQueueReturnsExpiredMessagesToNotificationQueueThroughDefaultExchange` | JUnit, L41 |
| B089-04 | `paymentCompletedEventsAreBoundToEmailQueue` | JUnit, L51 |
| B089-05 | `consumerRetriesThreeTimesBeforeRejectingMessageToWorkerQueueDlx` | JUnit, L59 |

#### B090 — SecurityConfigTest

Đường auth public, protected API cần login; callback payment public nhưng vẫn kiểm tra MAC và payload.

Nguồn: [SecurityConfigTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/shared/config/SecurityConfigTest.java). Mức/góc nhìn: **Spring component/integration (HD boundary / HX), profile theo source**. Số method: **4**. Ranh giới cô lập có trong source: TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B090-01 | `publicAuthPathIsNotBlockedByAuthentication` | JUnit, L29 |
| B090-02 | `nonPublicPathRequiresAuthentication` | JUnit, L35 |
| B090-03 | `zaloPayCallbackIsPublicButStillRequiresAValidMac` | JUnit, L41 |
| B090-04 | `zaloPayCallbackRejectsMalformedPayload` | JUnit, L51 |

#### B091 — GlobalExceptionHandlerTest

Multipart vượt giới hạn ánh xạ đúng mã ảnh; exception ngoài dự kiến không lộ thông tin kỹ thuật.

Nguồn: [GlobalExceptionHandlerTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/shared/exception/GlobalExceptionHandlerTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT)**. Số method: **2**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B091-01 | `mapsMultipartTransportLimitToProductImageTooLarge` | JUnit, L21 |
| B091-02 | `unexpectedExceptionDoesNotLeakTechnicalDetails` | JUnit, L36 |

#### B092 — RabbitMQProducerTransactionIntegrationTest

After-commit publish đúng một lần, rollback không publish; RabbitTemplate được cô lập theo cấu hình test.

Nguồn: [RabbitMQProducerTransactionIntegrationTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/shared/messaging/RabbitMQProducerTransactionIntegrationTest.java). Mức/góc nhìn: **Spring component/integration (HD boundary / HX), profile theo source**. Số method: **2**. Ranh giới cô lập có trong source: TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B092-01 | `committedTransaction_publishesExactlyOnce` | JUnit, L33 |
| B092-02 | `rolledBackTransaction_doesNotPublish` | JUnit, L42 |

#### B093 — AuthProtectionServiceTest

Login failure threshold, reset cooldown/daily cap và fail-closed khi Redis không sẵn cho reset.

Nguồn: [AuthProtectionServiceTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/shared/security/AuthProtectionServiceTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **5**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B093-01 | `blocksSixthRequestAndLocksAfterFiveLoginFailures` | JUnit, L17 |
| B093-02 | `allowsFirstPasswordResetRequest` | JUnit, L34 |
| B093-03 | `blocksPasswordResetDuringCooldown` | JUnit, L47 |
| B093-04 | `blocksPasswordResetAfterDailyLimit` | JUnit, L59 |
| B093-05 | `blocksPasswordResetWhenRedisIsUnavailable` | JUnit, L71 |

#### B094 — UserSecurityTokenValidatorTest

Legacy securityVersion0 chỉ dùng trước lần ban đầu; version future/fractional hoặc BANNED bị từ chối.

Nguồn: [UserSecurityTokenValidatorTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/shared/security/UserSecurityTokenValidatorTest.java). Mức/góc nhìn: **Unit/domain/helper (HD/HT/HX mocks)**. Số method: **2**.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B094-01 | `legacyVersionZeroOnlyWorksUntilFirstBan` | JUnit, L19 |
| B094-02 | `invalidFutureOrFractionalClaimAndBannedStatusFailClosed` | JUnit, L27 |

### 7.15. Application bootstrap

#### B095 — FashionEcommerceApplicationTests

Smoke nạp ApplicationContext; không thay thế test chức năng nghiệp vụ.

Nguồn: [FashionEcommerceApplicationTests.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/FashionEcommerceApplicationTests.java). Mức/góc nhìn: **Spring component/integration (HD boundary / HX), profile theo source**. Số method: **1**. Ranh giới cô lập có trong source: TestMessagingConfig.

| ID | Method / mục tiêu kiểm chứng giữ nguyên tên source | Khai báo |
|---|---|---|
| B095-01 | `contextLoads` | JUnit, L19 |


<a id="frontend"></a>

## 8. Danh mục đầy đủ test frontend

Mỗi Fxxx là một file, Fxxx-01... là một khai báo test. Tên chứa `%s`, `$label` hoặc đánh dấu “tham số hóa” sẽ sinh nhiều lần chạy từ bảng dữ liệu. Các ca component/hook thông thường chạy trong Happy DOM, không phải browser thật; góc nhìn HD ở hành vi/DOM và HX khi mock hoặc kiểm tra lời gọi API. Ca utility thuần là unit, có thể kết hợp HT và HD theo đặc tả.

### F001 — admin-catalog-pages.test.tsx

Form ảnh+tên màu, size/SKU tự sinh/manual, duplicate/HEX, sticky input; create một trang, edit trực tiếp, publication guard, dữ liệu cũ, navigation và lỗi/upload.

Nguồn: [admin-catalog-pages.test.tsx](../../frontend/src/test/admin-catalog-pages.test.tsx). Số khai báo: **20**. Vitest/Happy DOM; không chạy Chrome trong file này.

| ID | Tiêu đề test / expected behavior trong source | Khai báo |
|---|---|---|
| F001-01 | configures a custom color from an image without HEX, then reuses it across sizes | it/test, L39 |
| F001-02 | blocks duplicate color names and allows renaming/removing unused colors | it/test, L60 |
| F001-03 | suggests normalized SKU from first three words and six ID characters | it/test, L77 |
| F001-04 | keeps manual SKU through size/color changes and resumes suggestions on request | it/test, L83 |
| F001-05 | blocks duplicate combination, including active=%s and case/spacing differences | tham số hóa, L96 |
| F001-06 | reuses exact existing HEX instead of preset and submits the unchanged API fields | it/test, L104 |
| F001-07 | accepts a custom color via picker and custom size; rejects invalid advanced HEX | it/test, L119 |
| F001-08 | supports numeric, Freesize and explicit no-size/no-color choices | it/test, L137 |
| F001-09 | keeps color/price, clears size/manual SKU and blocks replay (reload fails=%s) | tham số hóa, L153 |
| F001-10 | retains entered values on server duplicate-SKU errors and allows editing/retrying | it/test, L174 |
| F001-11 | creates only DRAFT and redirects to its edit screen after automatic slug | it/test, L186 |
| F001-12 | fetches detail directly, displays inactive SKU and locks ACTIVE without assets | it/test, L203 |
| F001-13 | publishes only after primary image and active variant exist | it/test, L210 |
| F001-14 | allows basic changes to legacy ACTIVE without assets and warns about missing assets | it/test, L220 |
| F001-15 | preserves dirty basic form while adding SKU, then enables publication | it/test, L229 |
| F001-16 | blocks navigation when user refuses unsaved-change confirmation | it/test, L244 |
| F001-17 | renders pagination and routes edit independently from list state | it/test, L253 |
| F001-18 | shows translated duplicate slug error beside the field | it/test, L260 |
| F001-19 | previews upload, makes first image primary, and revokes object URL | it/test, L268 |
| F001-20 | confirms image deletion and keeps image errors within section | it/test, L281 |

### F002 — admin-catalog-references.test.tsx

Giữ toàn bộ payload category/brand/tag trong drawer, active/logo/sort/parent, slug tự sinh hoặc thủ công, confirm delete và dịch lỗi.

Nguồn: [admin-catalog-references.test.tsx](../../frontend/src/test/admin-catalog-references.test.tsx). Số khai báo: **5**. Vitest/Happy DOM; không chạy Chrome trong file này.

| ID | Tiêu đề test / expected behavior trong source | Khai báo |
|---|---|---|
| F002-01 | prefills and preserves all category fields on update | it/test, L10 |
| F002-02 | preserves inactive brand and existing logo even though logo is not editable | it/test, L22 |
| F002-03 | requires confirmation before delete and translates server errors | it/test, L29 |
| F002-04 | auto-slugs new names while preserving a manually edited slug | it/test, L39 |
| F002-05 | edits tags with only name/slug and keeps duplicate error inside drawer | it/test, L48 |

### F003 — admin-orders-workbench.test.tsx

COD queue/thao tác nhanh/drawer, chặn double submit, xác nhận giao và thanh toán COD, cancel reason, stale409, polling không mất tìm kiếm và dữ liệu stale.

Nguồn: [admin-orders-workbench.test.tsx](../../frontend/src/test/admin-orders-workbench.test.tsx). Số khai báo: **12**. Vitest/Happy DOM; không chạy Chrome trong file này.

| ID | Tiêu đề test / expected behavior trong source | Khai báo |
|---|---|---|
| F003-01 | opens the oldest COD queue by default and shows recipient, units and quick action | it/test, L25 |
| F003-02 | confirms from the table without opening detail and blocks double submission | it/test, L32 |
| F003-03 | offers no manual confirmation for unpaid ZaloPay | it/test, L44 |
| F003-04 | unlocks successful actions without waiting for an unrelated queue refresh | it/test, L50 |
| F003-05 | opens a drawer with products, contact, totals, history and keyboard close | it/test, L58 |
| F003-06 | requires delivery and COD payment acknowledgement before consuming stock | it/test, L72 |
| F003-07 | requires a cancellation reason and trims it | it/test, L83 |
| F003-08 | reloads stale state rather than retrying the status mutation | it/test, L92 |
| F003-09 | switches work queue filters and keeps deep links to returned orders | it/test, L100 |
| F003-10 | reports failed conflict recovery honestly without retrying the mutation | it/test, L107 |
| F003-11 | polls without replacing rows or losing search input, and pauses when hidden | it/test, L116 |
| F003-12 | preserves the new-order notice when refresh fails, and keeps the table | it/test, L133 |

### F004 — admin-recommendations.test.tsx

Metrics weighted CTR/samples/coverage không bịa zero, filters kỳ/placement/pool/minimum và giữ dữ liệu cũ khi refresh lỗi.

Nguồn: [admin-recommendations.test.tsx](../../frontend/src/test/admin-recommendations.test.tsx). Số khai báo: **3**. Vitest/Happy DOM; không chạy Chrome trong file này.

| ID | Tiêu đề test / expected behavior trong source | Khai báo |
|---|---|---|
| F004-01 | renders weighted CTR, sample counts, coverage and default min20 without fabricated zeroes | it/test, L18 |
| F004-02 | applies date/placement/pool/minimum sample filters | it/test, L24 |
| F004-03 | keeps previous data with stale feedback when refresh fails | it/test, L38 |

### F005 — admin-users.test.tsx

List/filter/paging, ban reason/version/single-flight, restore INACTIVE, self/last-admin guard, recompute cold user và lỗi conflict/cache.

Nguồn: [admin-users.test.tsx](../../frontend/src/test/admin-users.test.tsx). Số khai báo: **7**. Vitest/Happy DOM; không chạy Chrome trong file này.

| ID | Tiêu đề test / expected behavior trong source | Khai báo |
|---|---|---|
| F005-01 | renders user list and sends search, role, status, date and pagination filters | it/test, L27 |
| F005-02 | requires reason, sends version and prevents duplicate ban | it/test, L41 |
| F005-03 | restores banned account and explicitly shows INACTIVE instead of activation | it/test, L59 |
| F005-04 | handles stale status with reload and last-admin guard with an actionable error | it/test, L72 |
| F005-05 | recompute is single-flight and reports zero candidates without claiming personalization | it/test, L84 |
| F005-06 | recompute conflicts and cache outages remain visible instead of false success | it/test, L97 |
| F005-07 | hides the self-ban action | it/test, L106 |

### F006 — auth-p0.test.tsx

Refresh single-flight, tránh retry vô hạn, session expired đúng một lần, transient500/network không xóa phiên sai, auth dialog và return URL an toàn.

Nguồn: [auth-p0.test.tsx](../../frontend/src/test/auth-p0.test.tsx). Số khai báo: **12**. Vitest/Happy DOM; không chạy Chrome trong file này.

| ID | Tiêu đề test / expected behavior trong source | Khai báo |
|---|---|---|
| F006-01 | 3 protected requests concurrently returning 401 create exactly 1 refresh request and all retry successfully | it/test, L30 |
| F006-02 | Refresh failure clears session once and emits SESSION_EXPIRED only once | it/test, L111 |
| F006-03 | Does not refresh auth endpoints (/v1/auth/...) through refresh interceptor and does not retry infinitely | it/test, L159 |
| F006-04 | AuthContext switches authenticated from true to false and displays SessionExpiredModal once upon session expiration | it/test, L188 |
| F006-05 | Guest clicking Wishlist or requireAuth opens dialog before calling API | it/test, L231 |
| F006-06 | Refresh returning 500 preserves tokens and does NOT emit SESSION_EXPIRED | it/test, L274 |
| F006-07 | Refresh failing due to network error preserves tokens and does NOT emit SESSION_EXPIRED | it/test, L312 |
| F006-08 | Initial session restore preserves refresh token on $label | tham số hóa, L346 |
| F006-09 | Guest on / clicking Wishlist opens dialog, logs in via real LoginPage, and lands on /wishlist | it/test, L384 |
| F006-10 | Guest clicking Account opens dialog, logs in via real LoginPage, and lands on /account/profile | it/test, L467 |
| F006-11 | Protected route preserves query and hash when redirected through real LoginPage | it/test, L538 |
| F006-12 | External return URL is rejected and falls back safely to /account/profile | it/test, L593 |

### F007 — behavior-session.test.ts

Session UUID lưu ổn định/rotate lúc logout, X-Session-Id chỉ gắn vào endpoint có hành vi liên quan.

Nguồn: [behavior-session.test.ts](../../frontend/src/test/behavior-session.test.ts). Số khai báo: **3**. Vitest/Happy DOM; không chạy Chrome trong file này.

| ID | Tiêu đề test / expected behavior trong source | Khai báo |
|---|---|---|
| F007-01 | persists one UUID and rotates it on logout boundary | it/test, L17 |
| F007-02 | sends X-Session-Id to behavior-aware endpoint %s | tham số hóa, L27 |
| F007-03 | does not send X-Session-Id to unrelated endpoints | it/test, L44 |

### F008 — behavior-tracking-ui.test.tsx

Chọn màu đổi ảnh trước size, đúng variant cho cart, VIEW StrictMode một lần, PDP context/stale route, chỉ gửi event sau thao tác cart/wishlist thành công.

Nguồn: [behavior-tracking-ui.test.tsx](../../frontend/src/test/behavior-tracking-ui.test.tsx). Số khai báo: **12**. Vitest/Happy DOM; không chạy Chrome trong file này.

| ID | Tiêu đề test / expected behavior trong source | Khai báo |
|---|---|---|
| F008-01 | shows image and name for each color and changes gallery before size selection | it/test, L44 |
| F008-02 | sorts sizes for each color while retaining the correct variant for cart | it/test, L63 |
| F008-03 | records one VIEW with the real product ID under StrictMode | it/test, L80 |
| F008-04 | mounts recommendation with real PDP context without awaiting the VIEW request | it/test, L85 |
| F008-05 | does not record a failed detail load | it/test, L91 |
| F008-06 | ignores a stale route response rather than recording the previous product | it/test, L97 |
| F008-07 | records one successful PDP CART for authenticated=%s | tham số hóa, L108 |
| F008-08 | does not record a failed PDP CART | it/test, L116 |
| F008-09 | records WISHLIST on add but not on remove | it/test, L125 |
| F008-10 | does not record WISHLIST for %s | tham số hóa, L135 |
| F008-11 | quick-add records CART only on success (failed=%s) | tham số hóa, L143 |
| F008-12 | quick-add tracks the resolved variant for guests without an authenticated mutation | it/test, L151 |

### F009 — catalog-unified-create.test.tsx

Orchestration DRAFT/assets/SKU/ACTIVE, blob→server URL, retry/checkpoint và lost SKU response; staging ảnh/màu không API, revoke, navigation, đổi ảnh nhiều size và lỗi một phần.

Nguồn: [catalog-unified-create.test.tsx](../../frontend/src/test/catalog-unified-create.test.tsx). Số khai báo: **11**. Vitest/Happy DOM; không chạy Chrome trong file này.

| ID | Tiêu đề test / expected behavior trong source | Khai báo |
|---|---|---|
| F009-01 | creates DRAFT, uploads images, resolves preview URLs, saves SKU, then publishes last | it/test, L28 |
| F009-02 | retries failed image without creating another product or uploading acknowledged images again | it/test, L38 |
| F009-03 | retries failed SKU and publication without creating already acknowledged SKUs again | it/test, L52 |
| F009-04 | does not publish if backend readback lacks primary image or active SKU | it/test, L68 |
| F009-05 | reconciles a SKU with an acknowledged payload on the same product after a lost response | it/test, L76 |
| F009-06 | stages common color images locally and protects referenced photos before saving | it/test, L84 |
| F009-07 | keeps staged files local until Save and revokes previews on removal and unmount | it/test, L111 |
| F009-08 | protects navigation and gallery deletion for a prepared color without any SKU | it/test, L123 |
| F009-09 | applies selected image to active and inactive SKU while preserving all other fields | it/test, L146 |
| F009-10 | reports partial color-image failure and reloads actual state for retry | it/test, L156 |
| F009-11 | blocks deletion of a gallery image referenced by any SKU, including inactive | it/test, L166 |

### F010 — dashboard-api.test.ts

Các request dùng cùng window/asOf, tải binary CSV nguyên vẹn và giữ structured error.

Nguồn: [dashboard-api.test.ts](../../frontend/src/test/dashboard-api.test.ts). Số khai báo: **2**. Vitest/Happy DOM; không chạy Chrome trong file này.

| ID | Tiêu đề test / expected behavior trong source | Khai báo |
|---|---|---|
| F010-01 | shares overview asOf and exact window across four aggregate requests | it/test, L6 |
| F010-02 | downloads binary CSV unchanged and preserves structured API errors | it/test, L17 |

### F011 — dashboard-charts.test.tsx

Chart surfaces/legend, số âm, payment share và daily/cumulative registration không bị gọi nhầm tổng tài khoản.

Nguồn: [dashboard-charts.test.tsx](../../frontend/src/test/dashboard-charts.test.tsx). Số khai báo: **2**. Vitest/Happy DOM; không chạy Chrome trong file này.

| ID | Tiêu đề test / expected behavior trong source | Khai báo |
|---|---|---|
| F011-01 | renders actual chart surfaces, visual legends, negative revenue and payment shares | it/test, L12 |
| F011-02 | offers daily and cumulative growth without relabeling cumulative counts as total accounts | it/test, L23 |

### F012 — dashboard-polling.test.tsx

Fake timers30s, hidden/resume, response thuộc filter cũ và queued poll khi request chậm.

Nguồn: [dashboard-polling.test.tsx](../../frontend/src/test/dashboard-polling.test.tsx). Số khai báo: **3**. Vitest/Happy DOM; không chạy Chrome trong file này.

| ID | Tiêu đề test / expected behavior trong source | Khai báo |
|---|---|---|
| F012-01 | polls each 30 seconds, pauses while hidden and refreshes immediately on return | it/test, L6 |
| F012-02 | does not start hidden and ignores responses from a previous filter | it/test, L21 |
| F012-03 | drops a queued poll when the tab hides during a slow request | it/test, L30 |

### F013 — dashboard-refinement.test.tsx

Stock alert deep link đúng filter/scope active, paging/search/Back giữ filter; zero-fill ngày và tăng trưởng chỉ trong kỳ.

Nguồn: [dashboard-refinement.test.tsx](../../frontend/src/test/dashboard-refinement.test.tsx). Số khai báo: **3**. Vitest/Happy DOM; không chạy Chrome trong file này.

| ID | Tiêu đề test / expected behavior trong source | Khai báo |
|---|---|---|
| F013-01 | links each stock alert to its exact server filter and active catalog scope | it/test, L14 |
| F013-02 | applies deep-linked stock filter, preserves it on paging/search and restores filters on Back | it/test, L20 |
| F013-03 | zero-fills registration days and calculates cumulative growth only inside the selected window | it/test, L36 |

### F014 — dashboard-ui.test.tsx

KPI negative/undefined, link COD-only, kỳ custom/range limit, giữ stale report và không export sai window/asOf.

Nguồn: [dashboard-ui.test.tsx](../../frontend/src/test/dashboard-ui.test.tsx). Số khai báo: **4**. Vitest/Happy DOM; không chạy Chrome trong file này.

| ID | Tiêu đề test / expected behavior trong source | Khai báo |
|---|---|---|
| F014-01 | renders negative adjusted revenue, undefined AOV and actionable COD-only links | it/test, L21 |
| F014-02 | changes period without refetching operations, applies custom dates, and rejects oversized periods | it/test, L30 |
| F014-03 | preserves old report on refresh error and prevents exporting stale results | it/test, L44 |
| F014-04 | exports the displayed window with its server asOf | it/test, L52 |

### F015 — events-fire-and-forget.test.ts

Behavior event best-effort: HTTP/network lỗi không retry hoặc làm hỏng tác vụ chính.

Nguồn: [events-fire-and-forget.test.ts](../../frontend/src/test/events-fire-and-forget.test.ts). Số khai báo: **2**. Vitest/Happy DOM; không chạy Chrome trong file này.

| ID | Tiêu đề test / expected behavior trong source | Khai báo |
|---|---|---|
| F015-01 | swallows HTTP %s without retry | tham số hóa, L7 |
| F015-02 | swallows network failures without retry | it/test, L17 |

### F016 — navigation-search-avatar.test.tsx

Home/search/category CTA, filter search không bị reset sai và upload/delete avatar không nhập URL thủ công.

Nguồn: [navigation-search-avatar.test.tsx](../../frontend/src/test/navigation-search-avatar.test.tsx). Số khai báo: **4**. Vitest/Happy DOM; không chạy Chrome trong file này.

| ID | Tiêu đề test / expected behavior trong source | Khai báo |
|---|---|---|
| F016-01 | HomePage hero does not contain a duplicate search bar and has correct CTAs | it/test, L38 |
| F016-02 | HomePage shows six product-type categories with generated circular cutouts | it/test, L87 |
| F016-03 | ProductsPage displays contextual titles, has only one search input on navbar, and allows clearing keyword without resetting filters | it/test, L151 |
| F016-04 | ProfilePage does NOT contain avatarUrl text input and provides file upload and delete functionality | it/test, L224 |

### F017 — product-card-rating.test.tsx

Số sao/rating dựa review thật, không score giả; quick-add lazy hydrate variant thay vì coi summary rỗng là hết hàng.

Nguồn: [product-card-rating.test.tsx](../../frontend/src/test/product-card-rating.test.tsx). Số khai báo: **3**. Vitest/Happy DOM; không chạy Chrome trong file này.

| ID | Tiêu đề test / expected behavior trong source | Khai báo |
|---|---|---|
| F017-01 | shows visual stars, numeric average, and the real approved review count | it/test, L61 |
| F017-02 | does not present a fake score when the product has no approved reviews | it/test, L70 |
| F017-03 | loads the active variant lazily instead of treating an empty list summary as out of stock | it/test, L77 |

### F018 — product-gallery.test.tsx

Chỉ upgrade đúng CDN resize nhỏ và cùng asset, gallery/popup dùng ảnh rõ, fallback về gốc, low-res cap trong viewer, zoom/focus/scroll/Escape và chọn màu không tự mở popup.

Nguồn: [product-gallery.test.tsx](../../frontend/src/test/product-gallery.test.tsx). Số khai báo: **5**. Vitest/Happy DOM; không chạy Chrome trong file này.

| ID | Tiêu đề test / expected behavior trong source | Khai báo |
|---|---|---|
| F018-01 | upgrades only known small CDN paths, preserving the same asset, query and fragment | it/test, L11 |
| F018-02 | uses the high resolution URL in gallery and popup, never the thumbnail stretched to fill | it/test, L15 |
| F018-03 | falls back to the original same-color image when high resolution fails and caps low resolution display | it/test, L24 |
| F018-04 | supports 1:1 zoom, keyboard navigation, focus trap, Escape and scroll/focus restoration | it/test, L42 |
| F018-05 | keeps color selection separate from opening the popup and resets the photo on color change | it/test, L59 |

### F019 — product-presentation.test.tsx

Sort size chữ/số/range/XL alias không đổi input, một-cỡ cuối; description chỉ đoạn đầu và mở/thu gọn đúng.

Nguồn: [product-presentation.test.tsx](../../frontend/src/test/product-presentation.test.tsx). Số khai báo: **5**. Vitest/Happy DOM; không chạy Chrome trong file này.

| ID | Tiêu đề test / expected behavior trong source | Khai báo |
|---|---|---|
| F019-01 | sorts letter sizes and XL aliases without changing the input or labels | it/test, L8 |
| F019-02 | sorts numerical, decimal and range sizes naturally with one-size last | it/test, L13 |
| F019-03 | shows only the opening paragraph until expanded and can collapse again | it/test, L17 |
| F019-04 | limits a single long paragraph and displays its full content on demand | it/test, L28 |
| F019-05 | does not add a toggle to empty or short descriptions | it/test, L36 |

### F020 — recommendation-telemetry.test.tsx

Intersection50%/continuous1s, reset khi ra viewport/hidden, fast-click implicit dedup, flush unmount, đợi ảnh load, loại guest/admin và giữ renderId qua StrictMode.

Nguồn: [recommendation-telemetry.test.tsx](../../frontend/src/test/recommendation-telemetry.test.tsx). Số khai báo: **8**. Vitest/Happy DOM; không chạy Chrome trong file này.

| ID | Tiêu đề test / expected behavior trong source | Khai báo |
|---|---|---|
| F020-01 | requires 50% area for a continuous second, then sends one debounced impression | it/test, L33 |
| F020-02 | resets dwell on viewport exit instead of adding partial time | it/test, L40 |
| F020-03 | resets dwell while hidden and waits a full second when visible again | it/test, L44 |
| F020-04 | deduplicates fast clicks and flags the implicit impression for atomic server insertion | it/test, L51 |
| F020-05 | links a normal click to its queued impression and flushes on unmount | it/test, L56 |
| F020-06 | does not count a card while its image is loading and starts dwell only after load | it/test, L61 |
| F020-07 | excludes guest and mixed Admin/Customer accounts even if metadata is present | it/test, L66 |
| F020-08 | keeps the server render ID and dwell across StrictMode and ordinary rerenders | it/test, L71 |

### F021 — recommendation-widget.test.tsx

Fetch theo context/identity/session, giữ serving order, loại stale response/PDP, skeleton/fallback/empty/error; không retry/refetch vô ích khi rerender/token refresh.

Nguồn: [recommendation-widget.test.tsx](../../frontend/src/test/recommendation-widget.test.tsx). Số khai báo: **13**. Vitest/Happy DOM; không chạy Chrome trong file này.

| ID | Tiêu đề test / expected behavior trong source | Khai báo |
|---|---|---|
| F021-01 | sends PDP context and refetches when context changes without changing exclusion | it/test, L29 |
| F021-02 | refetches on A to B login and logout using rotated session, but not same-user token refresh | it/test, L41 |
| F021-03 | separates fetch failure from a successful empty response | it/test, L67 |
| F021-04 | invalidates a pending response when customer identity changes | it/test, L81 |
| F021-05 | preserves serving order and sends exclusion, JWT and session headers | it/test, L102 |
| F021-06 | hides errors %s without refresh or retry | tham số hóa, L113 |
| F021-07 | catches network errors | it/test, L125 |
| F021-08 | hides malformed responses without breaking the containing page | it/test, L132 |
| F021-09 | fetches once under StrictMode and does not refresh on rerender | it/test, L139 |
| F021-10 | ignores a stale response after PDP exclusion changes | it/test, L150 |
| F021-11 | shows four skeletons then uses existing cards in serving order with trending label | it/test, L167 |
| F021-12 | skips failed product details and defensively excludes the current product | it/test, L181 |
| F021-13 | renders no section for %s | tham số hóa, L195 |

### F022 — return-api.test.ts

Tám endpoint, encoding/version payload, chỉ RETURN_NOT_FOUND mới được hiểu chưa có hồ sơ;409 phải truyền lên UI.

Nguồn: [return-api.test.ts](../../frontend/src/test/return-api.test.ts). Số khai báo: **3**. Vitest/Happy DOM; không chạy Chrome trong file này.

| ID | Tiêu đề test / expected behavior trong source | Khai báo |
|---|---|---|
| F022-01 | only treats RETURN_NOT_FOUND as an absent request | it/test, L13 |
| F022-02 | uses all eight endpoints, query encoding and expectedVersion payloads | it/test, L20 |
| F022-03 | propagates 409 so the UI can reload instead of showing false success | it/test, L43 |

### F023 — return-polling.test.tsx

Badge30s chỉ khi Admin/tab visible, refresh sau quyết định, giữ count stale, race cập nhật và không lộ count giữa tài khoản.

Nguồn: [return-polling.test.tsx](../../frontend/src/test/return-polling.test.tsx). Số khai báo: **5**. Vitest/Happy DOM; không chạy Chrome trong file này.

| ID | Tiêu đề test / expected behavior trong source | Khai báo |
|---|---|---|
| F023-01 | refreshes each 30s only while visible, refreshes on resume and stops after unmount | it/test, L25 |
| F023-02 | refreshes immediately after decisions and keeps a stale count on errors | it/test, L44 |
| F023-03 | does not lose an update event when an older count request is still pending | it/test, L56 |
| F023-04 | never displays a previous admin count after account switching | it/test, L67 |
| F023-05 | does not poll for a customer or an unready auth state | it/test, L77 |

### F024 — returns-ui.test.tsx

Customer reason/eligibility/retry/double-submit/rejected/approved không nói đã hoàn tiền; Admin search/paging/detail/snapshot/version/decision/conflict và stale response.

Nguồn: [returns-ui.test.tsx](../../frontend/src/test/returns-ui.test.tsx). Số khai báo: **10**. Vitest/Happy DOM; không chạy Chrome trong file này.

| ID | Tiêu đề test / expected behavior trong source | Khai báo |
|---|---|---|
| F024-01 | opens the form, validates a reason, blocks double submission and shows the created request | it/test, L38 |
| F024-02 | hides return action after the deadline and allows retry when eligibility cannot load | it/test, L58 |
| F024-03 | shows a rejection reason without permitting another request | it/test, L67 |
| F024-04 | loads an approved request for a RETURNED order without claiming money was refunded | it/test, L74 |
| F024-05 | renders account names/totals, filters, searches and paginates | it/test, L85 |
| F024-06 | separates current account and original recipient, sends version and prevents double approve | it/test, L98 |
| F024-07 | requires a rejection reason and reloads on version conflict instead of showing success | it/test, L121 |
| F024-08 | does not render false empty state when the list request fails | it/test, L136 |
| F024-09 | ignores stale list responses after filters change | it/test, L142 |
| F024-10 | drops a late detail response after navigating to another request | it/test, L151 |

### F025 — telemetry-transport.test.ts

Đổi tài khoản/logout loại queue cũ, không gửi Admin; keepalive/retry transient giữ idempotency, không retry signature rejection hoặc kích hoạt auth refresh.

Nguồn: [telemetry-transport.test.ts](../../frontend/src/test/telemetry-transport.test.ts). Số khai báo: **3**. Vitest/Happy DOM; không chạy Chrome trong file này.

| ID | Tiêu đề test / expected behavior trong source | Khai báo |
|---|---|---|
| F025-01 | drops queued events after account switch/logout and never sends Admin telemetry | it/test, L7 |
| F025-02 | uses JWT keepalive without auth refresh and retries transient failure with the same idempotency keys | it/test, L12 |
| F025-03 | does not retry signature rejection or trigger login refresh | it/test, L22 |

### F026 — ux-round2.test.tsx

Nhãn đơn/payment tiếng Việt, avatar authenticated và ScrollToTop khi đổi pathname.

Nguồn: [ux-round2.test.tsx](../../frontend/src/test/ux-round2.test.tsx). Số khai báo: **3**. Vitest/Happy DOM; không chạy Chrome trong file này.

| ID | Tiêu đề test / expected behavior trong source | Khai báo |
|---|---|---|
| F026-01 | localizes system order history and payment labels into Vietnamese | it/test, L39 |
| F026-02 | shows the authenticated customer avatar instead of the account text label | it/test, L50 |
| F026-03 | resets the document to the top when navigating to another pathname | it/test, L92 |


<a id="acceptance"></a>

## 9. Browser smoke, acceptance và audit

Không cộng một runner và flow mà nó import thành hai bộ nghiệm thu độc lập. Nhóm kịch bản ở dưới là tiêu đề harness, không phải số thao tác click/assertion.

### S01 — admin-orders-workbench-flow.cjs

Flow workbench được runner import; nhận browser/API/SQL context, không chạy độc lập.

Nguồn: [admin-orders-workbench-flow.cjs](../../scripts/acceptance/admin-orders-workbench-flow.cjs). Scenario khai báo tại file: **7**.

1. COD oldest-first queue, recipient/unit information and quick confirmation without opening detail
2. Drawer products/contact/history, editable note and prepare action
3. Shipping and explicit COD delivery confirmation consume stock once and record PAID
4. Real 30-second polling announces a new customer checkout without replacing rows/search draft
5. Two-admin stale action returns HTTP409 and refreshes the row without replay
6. Cancellation requires reason and releases reservation, unpaid ZaloPay has no confirm button
7. Mobile drawer fits viewport, no document overflow, keyboard dismissal works

### S02 — admin-orders-workbench.cjs

Runner khởi động hạ tầng/ứng dụng riêng, gọi admin-orders-workbench-flow.cjs, ghi kết quả và cleanup.

Nguồn: [admin-orders-workbench.cjs](../../scripts/acceptance/admin-orders-workbench.cjs). Không khai báo scenario bằng `test/scenario` tại file này; xem runner/flow hoặc audit mà nó thực hiện.


### S03 — admin-users.cjs

Runner/API/Chrome tự chạy các ca User Management và recompute; PostgreSQL/Redis riêng, có bật freshness phục vụ ca sweeper theo cấu hình script.

Nguồn: [admin-users.cjs](../../scripts/acceptance/admin-users.cjs). Scenario khai báo tại file: **6**.

1. Live users list filters and detail with empty order statistics
2. Live recompute cold user: zero candidates, timestamp saved, Redis projection and conflict feedback
3. Live recent-order table and link apply the Admin Orders search filter
4. Chrome ban/unban invalidates old access and refresh tokens even after restoration
5. Live inactive restore and self-ban guard
6. Live scheduled sweeper flushes one pending event without another event

### S04 — dashboard-refinement-flow.cjs

Flow bổ sung UX chart/filter/mobile, được runner import; không coi là suite CLI độc lập.

Nguồn: [dashboard-refinement-flow.cjs](../../scripts/acceptance/dashboard-refinement-flow.cjs). Scenario khai báo tại file: **3**.

1. Dashboard Recharts: real 30-day bars/line, negative values, payment donut, growth and hover tooltip
2. Real dashboard stock links apply LOW/OUT_OF_STOCK and ACTIVE filters; rows reconcile with counters
3. Charts remain usable on mobile and a single-day zero-net period

### S05 — dashboard-refinement.cjs

Runner dựng môi trường và gọi flow refinement. Artifact lịch sử có10 nhóm gộp; source flow bổ sung hiện có3 nhóm, không suy ra phải bằng nhau.

Nguồn: [dashboard-refinement.cjs](../../scripts/acceptance/dashboard-refinement.cjs). Không khai báo scenario bằng `test/scenario` tại file này; xem runner/flow hoặc audit mà nó thực hiện.


### S06 — dashboard.cjs

Runner nghiệm thu tài chính/SQL/CSV/COD/polling và Chrome dashboard.

Nguồn: [dashboard.cjs](../../scripts/acceptance/dashboard.cjs). Scenario khai báo tại file: **6**.

1. Live financial SQL reconciliation: separate SALE/RETURN periods, no shipping, negative adjusted and correct AOV
2. Live COD-only queue and independent recent orders, auth/range guards and binary CSV injection defense
3. Chrome /admin renders financial report, range switch leaves operations unchanged, download uses displayed period
4. Chrome COD and order detail links apply filters; review link and mobile dashboard are usable
5. Chrome 30-second polling pauses hidden and stale data survives a real network outage
6. Live checkout persists category/net snapshots and COD delivery stores first paid_at

### S07 — order-returns.cjs

Runner hoàn hàng API/Chrome/PostgreSQL/Redis với fixture riêng; đối soát receipts và fault injection rollback.

Nguồn: [order-returns.cjs](../../scripts/acceptance/order-returns.cjs). Scenario khai báo tại file: **10**.

1. Chrome customer submits, admin approves, customer sees result
2. Chrome admin reject reason required and customer reads rejection
3. Chrome two admins version 0: approve then stale reject 409 and automatic refresh
4. Live API eligibility: inside/outside seven days, unpaid, not delivered
5. Live API sequential and parallel duplicate request yields one row
6. Live API rejects blank reason, prevents non-admin and foreign ownership
7. Live API approval, receipts, replay, review prohibition and old review preservation
8. Live API parallel approve/reject has one winner and stale-version conflict
9. Live API coupon failure after restock rolls back all states, receipts and history
10. Live API no coupon approval

### S08 — phase11-audit.cjs

Static/release audit migration và pattern secret/ignored files; không có scenario UI. Chi tiết giới hạn ở cuối mục9.

Nguồn: [phase11-audit.cjs](../../scripts/acceptance/phase11-audit.cjs). Không khai báo scenario bằng `test/scenario` tại file này; xem runner/flow hoặc audit mà nó thực hiện.


### S09 — phase11-flow.cjs

Flow liên hoàn 11B–11E, cùng khách/đơn để đối soát xuyên chức năng; nhận context từ runner.

Nguồn: [phase11-flow.cjs](../../scripts/acceptance/phase11-flow.cjs). Scenario khai báo tại file: **7**.

1. 11B customer requests whole-order return, Admin badge/list/detail show same order
2. 11B UI approval atomically restocks consumed items, restores coupon once and preserves PAID
3. 11C users UI search/recent orders, ban/unban reject the same old JWT; new UI login succeeds
4. 11C real recompute button updates persisted timestamp and candidate count from real purchase behavior
5. 11D same approved order keeps SALE, adds RETURN at decision time; real CSV matches displayed asOf
6. 11E real Home/PDP loaded-card dwell and fast navigation persist server-validated signed telemetry
7. 11E Admin UI totals, placement chart and top products reconcile with same customer exposure cohort

### S10 — phase11.cjs

Runner tổng hợp dựng backend JAR/Vite/PostgreSQL/Redis/vhost và gọi phase11-flow.cjs; không tự bật provider payment thật.

Nguồn: [phase11.cjs](../../scripts/acceptance/phase11.cjs). Không khai báo scenario bằng `test/scenario` tại file này; xem runner/flow hoặc audit mà nó thực hiện.


### S11 — recommendation-telemetry.cjs

Runner telemetry/metrics với Chrome/API/PG/Redis, xác minh chữ ký và đối soát cohort.

Nguồn: [recommendation-telemetry.cjs](../../scripts/acceptance/recommendation-telemetry.cjs). Scenario khai báo tại file: **7**.

1. Signed source metadata, Customer-only tokens, cold trending and cached catalog fallback provenance
2. Real parallel fast-click retry, FK reconciliation, signature/render/user guards and five-factor isolation
3. Chrome actual loaded images and viewport dwell emit HOME impressions without creating user_events
4. Chrome fast click survives navigation, PDP context origins remain distinct and PDP viewport is tracked
5. Admin/Guest exclusions and real recompute produce versioned coverage in the same eligible audience
6. Metrics reconcile weighted cohorts, TEST/legacy exclusion, min20/top1 and Admin UI desktop/mobile
7. Live rate limit is enforced without duplicating exposures or contaminating five-factor events


### Catalog browser harness

Nguồn: [CatalogBrowserSmokeTest.java](../../backend/src/test/java/com/conglapdev/fashionecommerce/catalog/controller/CatalogBrowserSmokeTest.java), [admin-catalog-browser-smoke.cjs](../../scripts/admin-catalog-browser-smoke.cjs). Opt-in, tổng thể HX; phần thao tác UI là HD.

Tám nhóm của lượt nghiệm thu Catalog cuối:

1. Form một trang có đủ section, chưa persist trước Save, chưa đủ ảnh/SKU thì không publish.
2. Thiết lập màu từ ảnh ở390px không tràn nội dung, màu chuẩn bị ghi rõ chưa lưu, bỏ dropdown ảnh trong form SKU.
3. Lưu DRAFT → upload →2 SKU chung ảnh màu → ACTIVE; SKU theo ID thật; refresh đọc lại được.
4. Ảnh legacy từ CDN thật tải đủ1200px của cùng asset; bấm ảnh mở viewer, zoom1:1 mobile, phím chuyển/đóng và phục hồi scroll.
5. PDP thumbnail+tên đổi ảnh trước khi chọn size; hỗ trợ URL ngoài gallery. Gallery trả về design object-cover/aspect2:3 theo nghiệm thu.
6. Link/Back có cảnh báo thay đổi chưa lưu.
7. Reference drawer giữ sortOrder17, parentId, active=false qua PUT.
8. Drawer390px, Escape, không gọi Inventory API, không lỗi JavaScript.

Catalog fixture ảnh upload là test double; không dùng screenshot1px để chứng minh chất lượng ảnh thực. Riêng nhóm4 dùng ảnh CDN tải thật và chờ ảnh `complete`/naturalWidth, sau đó chụp popup. Các screenshot là bằng chứng một số trạng thái, chưa có visual snapshot diff toàn hệ thống.

### Review PowerShell runtime

Nguồn: [phase9-review-runtime-smoke.ps1](../../scripts/phase9-review-runtime-smoke.ps1). Script gọi API và dùng `docker exec psql` tạo/đối soát fixture, đợi notification từ listener. Đây là HX/runtime integration, **không phải browser E2E**. Script có thể ghi vào container PostgreSQL được truyền vào, mặc định theo tên local hiện có; phải đọc và chọn môi trường kiểm thử trước khi dùng. Không chạy tự động như một bước liệt kê tài liệu.

### Audit Phase11

`phase11-audit.cjs` kiểm tra tên migration liên tục V1–V22, so V1–V18 với HEAD, quét pattern secret trong file thay đổi/untracked và kiểm tra ignore fixture local. Đây là static/release audit, không phải bằng chứng đã chạy migration trên DB thật. So với HEAD chỉ phát hiện khác biệt worktree so với HEAD; không chứng minh toàn lịch sử migration chưa từng đổi so với mọi bản đã deploy. Pattern scanner không chứng minh không còn mọi loại secret hoặc lỗ hổng.

<a id="execution"></a>

## 10. Hướng dẫn chạy và thu thập bằng chứng

### 10.1. Điều kiện chung

- Backend dùng Java21 và Maven Wrapper của repo; frontend/root cài dependency theo lockfile (`npm ci` ở đúng thư mục).
- Docker daemon hoạt động cho Testcontainers và acceptance; image PostgreSQL16/Redis7 cần có hoặc tải được. Context Spring có thể cần broker/topology theo test cụ thể.
- Node và Chrome cần cho browser harness. Port trong script phải trống; có thể dùng `CHROME_PATH` để chọn binary.
- Không trỏ test có fixture/cleanup vào production hoặc DB đang dùng. Acceptance runner tạo tài nguyên riêng không đồng nghĩa mọi script smoke đều tự cô lập.
- Đọc profile/annotation và cấu hình endpoint trước khi bật test opt-in. Không cần mở thẻ sandbox hay gọi provider thật cho test Catalog.

### 10.2. Backend regression

Chạy từ `D:\hcl-fashion-ecommerce\backend`:

```powershell
.\mvnw.cmd clean verify
```

JUnit thường chạy trong pha `test`; `verify` đi qua test và build lifecycle, không có nghĩa tự chạy mọi script Node hoặc bật các test opt-in. Repo không cấu hình một bộ Maven Failsafe riêng cho mọi tên IntegrationTest; không phân loại mức test chỉ bằng phase Maven.

Chạy một nhóm đã chọn:

```powershell
.\mvnw.cmd "-Dtest=OrderReturnServiceTest,OrderReturnPostgresIntegrationTest" test
.\mvnw.cmd "-Dtest=AdminUserPostgresIntegrationTest,UserSecurityTokenValidatorTest,UserFreshnessTrackerTest" test
.\mvnw.cmd "-Dtest=DashboardPostgresIntegrationTest,TelemetryPostgresIntegrationTest" test
```

`clean` hữu ích khi kết quả/class compiled không khớp source. Không coi log cũ trong `target/surefire-reports` là bằng chứng của lệnh mới nếu chưa kiểm tra timestamp và exit code.

### 10.3. Frontend

Chạy từ `D:\hcl-fashion-ecommerce\frontend`:

```powershell
npm run test
npm run lint
npm run build
npm run test -- src/test/product-gallery.test.tsx src/test/behavior-tracking-ui.test.tsx
```

Ba cổng test/lint/build độc lập: phải xem exit code của từng lệnh. Không chỉ xem dòng cuối sau khi ghép nhiều lệnh PowerShell, vì một lệnh đọc log thành công có thể che exit code thất bại trước đó.

### 10.4. Browser Catalog

Từ `backend`:

```powershell
.\mvnw.cmd "-Dtest=CatalogBrowserSmokeTest" "-Dcatalog.browserSmoke=true" test
```

System property chứa dấu chấm được quote thành một argument trong PowerShell. Java harness khởi động test server rồi gọi script Node, cấp JWT trong environment; không copy JWT vào lệnh/report. Không gọi trực tiếp browser script khi chưa có server/token do harness cấp.

### 10.5. Acceptance với ứng dụng đóng gói

Chuẩn bị JAR đúng source qua build/test thành công, rồi chạy từ root repo theo phạm vi cần nghiệm thu:

```powershell
node scripts/acceptance/order-returns.cjs
node scripts/acceptance/admin-users.cjs
node scripts/acceptance/dashboard.cjs
node scripts/acceptance/recommendation-telemetry.cjs
node scripts/acceptance/phase11.cjs
node scripts/acceptance/dashboard-refinement.cjs
node scripts/acceptance/admin-orders-workbench.cjs
node scripts/acceptance/phase11-audit.cjs
```

Đây là danh sách lệnh tham khảo, **không yêu cầu chạy tất cả liên tiếp**. Các runner có thể dùng port cố định, tài nguyên Docker riêng và broker dùng chung; cần chạy tuần tự khi tài nguyên xung đột. Không chạy trực tiếp `*-flow.cjs` thay runner nếu file chỉ export flow nhận context. Kiểm tra cleanup và kết quả trong JSON; pass assertion nghiệp vụ không tự chứng minh cleanup thành công nếu script kết thúc lỗi.

### 10.6. Provider sandbox và benchmark — bật riêng

| Loại | Điều kiện source | Lưu ý |
|---|---|---|
| Catalog browser | `catalog.browserSmoke=true` | H2 và provider double; Chrome cần được cài |
| ZaloPay create | `zalopay.sandbox.tests=true` và `zalopay.sandbox.smoke=true` | Profile dev, tạo fixture và giao dịch sandbox thật; cần cấu hình provider ngoài repo |
| ZaloPay query | `zalopay.sandbox.tests=true` và `zalopay.sandbox.query-app-trans-id` có giá trị | Cần giao dịch đã thanh toán; không chứng minh mọi nhóm thẻ đã nhập thành công |
| Compute benchmark | `rec.benchmark.enabled=true` | Source trỏ DB clone `rec_improvement_20261016`, Redis database14; có ghi snapshot/cache; không bật trên DB người dùng |

Các nhóm thẻ test chỉ được tham chiếu bằng **tên nhóm fixture**, không ghi số thẻ/CVV/giá trị nhạy cảm vào báo cáo. Xem [hướng dẫn fixture sandbox](payment-sandbox-fixtures.md); file local được ignore, clone/CI mới phải cấp riêng. Ca create/query API không tương đương tự động nhập thẻ trên hosted payment page. Tài liệu này không chạy test sandbox, benchmark hoặc đọc nội dung fixture thẻ.

### 10.7. Mẫu ghi bằng chứng cho mỗi lần chạy

| Trường | Nội dung cần lưu |
|---|---|
| Mã lần chạy | Ngày/giờ, người thực hiện, mục tiêu |
| Source | Branch, commit SHA, tình trạng thay đổi chưa commit |
| Môi trường | OS, Java/Node, browser, DB/Redis/broker, profile, mock/provider thật |
| Lệnh | Working directory và argument; không ghi secret/token |
| Kết quả | Exit code từng cổng, pass/fail/error/skip, lý do skip |
| Đối soát | Order/Return/payment status, stock/reserved, coupon/receipt, snapshot/metrics cần thiết |
| Artifact | Log, Surefire XML, JSON acceptance, screenshot không lộ dữ liệu nhạy cảm |
| Giới hạn | Provider chưa test, chức năng opt-in bỏ qua, cấu hình khác production |
| Dọn dẹp | Fixture/container/vhost/file cấu hình đã xử lý; phần cần làm tiếp |

<a id="evidence"></a>

## 11. Kết quả thực thi đã được ghi nhận

Các mốc sau được lấy từ báo cáo/evidence trong checkout; **không có lượt full regression mới trong công việc viết tài liệu này**. Source kiểm kê hiện tại là d123adf; số ca ở mốc cũ không được thay bằng số mới hoặc cộng dồn.

| Mốc | Kết quả được ghi nhận | Phạm vi và nguồn |
|---|---|---|
| Phase11F,21/10 | Backend clean verify458:455 passed,3 opt-in skipped; frontend111/111,18 file; acceptance7 nhóm | [Gate11F](../progress/2026-10-21-phase-11f-acceptance.md), [JSON acceptance](../progress/evidence/phase-11f/live-acceptance.json), [JSON regression](../progress/evidence/phase-11f/regression.json) |
| Admin order workbench,23/10 | Browser/API/DB7 nhóm PASS; báo cáo backend461 passed/3 skipped, frontend128 | [Báo cáo workbench](../progress/2026-10-23-admin-order-workbench.md), [JSON](../progress/evidence/admin-orders-workbench/live-acceptance.json) |
| Refactor Catalog gốc,23/10 | Backend469:466 passed,3 skipped, có browser opt-in; frontend149/149,24 file | [Gate Catalog gốc](../progress/2026-10-23-admin-catalog-refactor.md); UX tạo2 bước trong mốc này đã được thay sau đó |
| Catalog một trang/màu/ảnh,23/10 | Frontend full178/178,26 file, lint/build đạt; browser cuối8 nhóm PASS | [Báo cáo UX](../progress/2026-10-23-catalog-unified-create-color-images.md); browser H2/provider double, riêng ảnh CDN đọc thật |
| Trả design gallery sau nghiệm thu | Chạy lại20 test gallery/behavior, lint/build đạt và Chrome8 nhóm PASS | Cùng [báo cáo UX](../progress/2026-10-23-catalog-unified-create-color-images.md); không ghi thành một lượt full backend mới |

Các evidence nghiệp vụ riêng được lưu trong Git:

| Nhóm | JSON đã ghi nhận PASS | Scenario groups trong artifact |
|---|---|---:|
| Returns11B-3 | [2026-10-21-phase-11b-3-live.json](../progress/evidence/2026-10-21-phase-11b-3-live.json) | 10 |
| Users/recompute11C | [2026-10-21-phase-11c-live.json](../progress/evidence/2026-10-21-phase-11c-live.json) | 6 |
| Dashboard11D | [phase-11d-live-acceptance.json](../progress/evidence/phase-11d-live-acceptance.json) | 6 |
| Telemetry11E | [phase-11e-live-acceptance.json](../progress/evidence/phase-11e-live-acceptance.json) | 7 |
| Dashboard refinement | [live-acceptance.json](../progress/evidence/dashboard-refinement/live-acceptance.json) | 10 — gồm flow nền và bổ sung, không chỉ3 khai báo trong refinement-flow |

Giờ trong JSON dùng UTC; tên báo cáo theo ngày làm việc tại Việt Nam có thể khác ngày UTC. Phải giữ timezone khi trích dẫn.

Artifacts Catalog mới nằm trong **gitignored `backups/`**, có thể không có trên clone khác:

- `backups/catalog-image-quality-tests.log`: lượt full178 ca trước điều chỉnh CSS cuối; `catalog-image-quality-lint.log`, `catalog-image-quality-build.log`.
- `backups/catalog-image-design-build.log`, `catalog-image-design-browser.log`: lượt trả design gallery.
- `backups/admin-catalog-refactor/result.json`, `06-high-resolution-viewer.png`, `07-mobile-photo-zoom.png`, `08-restored-product-gallery.png`.
- Surefire XML/log cục bộ có thể bị ghi đè bởi lần chạy sau; không phải kho bằng chứng bất biến.

Không sao chép runtime.properties, `.env`, JWT, credential hoặc fixture thẻ để làm phụ lục đồ án. Báo cáo mô tả/mock phân biệt provider thật; screenshot chỉ chứng minh trạng thái đã chụp.

<a id="limitations"></a>

## 12. Giới hạn và phần nên bổ sung

| Chủ đề | Hiện trạng xác nhận ở source | Hệ quả khi viết báo cáo |
|---|---|---|
| Coverage dòng/nhánh | Chưa thấy cấu hình JaCoCo/Vitest coverage trong pom/package/Vite config được rà soát | Không viết “coverage100%” từ số test pass |
| White-box coverage | Có kiểm tra nhánh/công thức/thứ tự; chưa có báo cáo structural coverage đầy đủ | Không khẳng định statement/branch/path coverage đã đạt một tỷ lệ |
| Mutation testing | Chưa thấy cấu hình PIT/Stryker trong các manifest chính | Chưa chứng minh test bắt được mọi thay đổi sai trong implementation |
| Visual regression | Có screenshot và vài assertion CSS/bounds, chưa có baseline screenshot diff tự động toàn UI | Test chức năng pass vẫn có thể sai crop ảnh, khoảng trắng, sticky hoặc chart layout |
| Cross-browser | Browser harness đang chọn Chrome; chưa có matrix Firefox/WebKit đầy đủ | Không tuyên bố tương thích mọi trình duyệt/thiết bị |
| Accessibility | Có kiểm tra role/label/focus/Escape ở một số flow | Chưa phải audit WCAG bằng công cụ và người dùng screen reader trên toàn site |
| Hiệu năng | Có benchmark compute/SQL và một số kiểm tra bounded query | Chưa phải load/stress/soak toàn hệ thống hoặc production SLO |
| Bảo mật | Có quyền, token, HMAC, replay, rate-limit, exception masking và secret patterns | Chưa thay thế pentest, SAST/DAST hay security review độc lập toàn diện |
| DB/provider | Có PostgreSQL/Redis thật ở một số test; H2 và test doubles ở test khác | Không gộp thành “mọi test không mock” |
| Payment | API/gateway contract và opt-in sandbox create/query | Chưa tự động nghiệm thu toàn bộ nhóm thẻ/OTP/provider failure trên hosted UI |
| Messaging/mail | Chủ yếu mock/unit, cộng runtime smoke có listener/broker trong phạm vi xác định | Không bảo đảm mọi đường Brevo/SMTP/DLX hoạt động trên môi trường deploy |
| Recommendation hiệu quả | Có test vector, ranking invariants, cache/freshness/telemetry/metrics | CTR đúng phép tính không chứng minh cải thiện doanh số, precision/recall hoặc causal uplift trên khách thật |
| Flakiness/CI | Có harness và gate local; tài liệu này chưa xác nhận pipeline CI đang thực thi mọi suite | Không viết “CI chạy tất cả mỗi commit” nếu chưa có bằng chứng riêng |
| Tính đầy đủ | Danh mục phản ánh test đã viết, không phải toàn bộ test cần có | Có thể còn tổ hợp nghiệp vụ, migration nâng cấp hoặc lỗi môi trường chưa được mô phỏng |

Hướng bổ sung ưu tiên cho đồ án nếu triển khai tiếp: đo coverage backend/frontend có scope rõ; lập yêu cầu ↔ test case ↔ bằng chứng chạy; bổ sung visual regression cho PDP/Admin, browser matrix và accessibility audit; thiết kế load test trên môi trường riêng. Đây là đề xuất, không phải trạng thái đã hoàn thành.

<a id="thesis"></a>

## 13. Cách sử dụng khi viết báo cáo đồ án

### 13.1. Đoạn mô tả phương pháp có thể tham khảo

> Hệ thống áp dụng kết hợp kiểm thử hộp đen, hộp trắng và hộp xám ở các mức đơn vị, thành phần, tích hợp và nghiệm thu hệ thống. Kiểm thử hộp đen tập trung vào giao diện người dùng, HTTP contract và kết quả theo yêu cầu; kiểm thử hộp trắng kiểm tra công thức, nhánh xử lý, tương tác và thứ tự thao tác; kiểm thử hộp xám kết hợp thao tác qua API/giao diện với dữ liệu thiết lập và đối soát database/cache. Bộ kiểm thử bao gồm trường hợp hợp lệ, không hợp lệ, giá trị biên, chuyển trạng thái, phân quyền, xử lý đồng thời, idempotency và rollback. Các cổng kiểm tra kiểu, lint và build được sử dụng bổ sung cho kiểm thử chức năng.

> Các kịch bản có thành phần giả lập và các kịch bản dùng hạ tầng thật được báo cáo riêng. Kết quả pass được gắn với phiên bản mã nguồn và môi trường thực thi. Số lượng test đạt không được sử dụng thay thế cho độ phủ mã nguồn hay đánh giá chất lượng trên production.

### 13.2. Bố cục chương kiểm thử gợi ý

1. Mục tiêu, phạm vi, yêu cầu cần kiểm chứng.
2. Môi trường, công cụ và dữ liệu kiểm thử; phần nào mock/phần nào thật.
3. Phương pháp: hai trục phân loại và kỹ thuật ở mục2.
4. Thiết kế ca: chọn các TH phù hợp ở mục6, bổ sung input cụ thể từ fixture của đúng source.
5. Kết quả thực thi: ghi actual/expected, pass/fail/skip, commit và artifact theo mục11; không sửa số lịch sử.
6. Lỗi phát hiện và cách khắc phục: ví dụ source thumbnail bị kéo lớn, gallery contain tạo khoảng trắng; test chức năng và kiểm tra trực quan phát hiện các loại lỗi khác nhau.
7. Đánh giá giới hạn và hướng cải tiến theo mục12.
8. Phụ lục: danh mục method/test và screenshot không chứa dữ liệu nhạy cảm.

### 13.3. Mẫu một dòng test case trong luận văn

| Test ID | Yêu cầu | Điều kiện trước | Input/bước thực hiện | Expected | Actual | Kết quả | Bằng chứng |
|---|---|---|---|---|---|---|---|
| TH-xx / Bxxx-yy / Fxxx-yy | Trích yêu cầu cụ thể | Fixture/profile | Các bước hoặc dữ liệu từ test | Assertion nghiệp vụ | Ghi sau khi chạy | PASS/FAIL/SKIP | Commit, command, log/screenshot |

Để trống Actual/Kết quả nếu chưa tái lập ca ở mốc nghiệm thu của luận văn. Không điền PASS chỉ vì tên test xuất hiện trong danh mục.

<a id="maintenance"></a>

## 14. Cách cập nhật tài liệu

1. Ghi branch/commit đối chiếu mới; giữ riêng bảng kết quả theo mốc cũ.
2. Kiểm kê lại annotation test Java và khai báo Vitest, đối chiếu source path/method/title; phân biệt số khai báo với số lần chạy tham số hóa.
3. Thêm/bỏ lớp hoặc script đúng thực tế; không đếm helper/runner-flow trùng.
4. Nếu chạy test, ghi exit code và số pass/fail/error/skip; ghi rõ provider/profile; không tự bật payment/benchmark khi chỉ cập nhật docs.
5. Kiểm tra link source/evidence, mục lục và tổng số mục; xác nhận không chép secret hoặc fixture thẻ.
6. Khi xuất Word, giữ lại nguồn dẫn và mốc source, tách số liệu lịch sử khỏi số liệu nghiệm thu mới.

Nguồn ưu tiên là code/config hiện hành. Tài liệu progress chứng minh điều đã được báo cáo ở thời điểm viết; không thay thế source hoặc lần chạy mới. Báo cáo này không đổi mã ứng dụng/test, không chạy giao dịch sandbox, không migrate/reset/reseed database.

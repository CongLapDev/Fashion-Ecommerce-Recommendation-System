# Kế hoạch Phase 11 — Hoàn hàng, hoàn tiền và quản trị Admin

Ngày cập nhật: 21/10/2026. Trạng thái: **11F đã đạt gate kỹ thuật; đang nghiệm thu và tối ưu giao diện theo phản hồi người dùng, chưa đóng task**.

**Lượt tối ưu dashboard:** chuyển biểu đồ SVG thủ công sang Recharts (tham khảo D:/WebServices), bổ sung trục/tooltip/chú giải cột và đường, payment donut, tăng trưởng đăng ký theo ngày/lũy kế. Sửa link SKU với `stockStatus=LOW|OUT_OF_STOCK` và `activeOnly=true` xuyên UI/API. [Thay đổi và bằng chứng nghiệm thu mới](docs/progress/2026-10-21-dashboard-ux-refinement.md). Báo cáo11F bên dưới giữ kết quả lịch sử trước lần tối ưu; không coi gate kỹ thuật là người dùng đã duyệt giao diện.

**11F nghiệm thu tích hợp:** backend clean verify 458 tests (455 passed, 3 opt-in skipped, 0 failures/errors); frontend111/111 + lint/build sạch lỗi/cảnh báo; Chrome thật/PostgreSQL16/Redis7, 7/7 nhóm kịch bản liên hoàn PASS trên cùng customer/order. V1–V22 liên tục, V1–V18 không đổi. [Báo cáo, 15 ảnh từng bước, JSON/DB evidence và hướng dẫn merge/migrate](docs/progress/2026-10-21-phase-11f-acceptance.md). Đây là readiness kỹ thuật của worktree feature/phase-11-admin-dashboard; chưa commit/merge/deploy hay migrate dev/production. Phần ghi nhận tiền hoàn thủ công, refund gateway và các mở rộng ghi “đề xuất” bên dưới không nằm trong phạm vi đã nghiệm thu.

**11B-1 và 11B-2:** backend core, V19, Return APIs, hoàn kho/coupon atomic/idempotent và Customer/Admin UI/inbox đã triển khai trên feature/phase-11b-1-order-returns. [Báo cáo backend](docs/progress/2026-10-21-phase-11b-1-order-returns.md), [báo cáo frontend](docs/progress/2026-10-21-phase-11b-2-return-ui.md) giữ nguyên bằng chứng tại từng mốc; các giới hạn chưa UI/chưa live trong đó là lịch sử.

**11B-3 nghiệm thu 21/10/2026:** backend clean verify 423 tests (420 passed, 3 opt-in skipped, 0 failures/errors), frontend 81/81 + lint/build và **10/10 scenario groups API/Chrome live PASS**, có đối soát PostgreSQL/receipts/rollback. Hai Admin dùng version cũ nhận 409 RETURN_VERSION_CONFLICT và UI tự tải lại. [Acceptance checklist, commands và bàn giao 11C](docs/progress/2026-10-21-phase-11b-3-acceptance.md). V19 đã áp dụng trên DB nghiệm thu cô lập; không tuyên bố migrate dev/production. Approve giữ PAID, không xác nhận chuyển tiền. Refund tiền nằm ngoài phạm vi 11B đã chốt.

Các phần chưa triển khai trong tài liệu này tiếp tục là kế hoạch; báo cáo 11B-3 là bằng chứng nghiệm thu riêng cho luồng hoàn hàng đơn giản. Chính sách số tiền vẫn là đề xuất, không tự suy từ chấp nhận hoàn hàng.

**11C hoàn thành 21/10/2026:** V20, Admin users list/detail/ban/restore và audit; securityVersion JWT + xóa refresh token atomic; khóa chung bảo vệ admin set và login/refresh race; UserFreshnessTracker sweeper 60s trong RAM; UI quản lý người dùng/recompute theo DESIGN.md. Backend **437 tests (434 passed, 3 opt-in skipped)**, frontend **88/88 + lint/build**, **6/6 nhóm smoke API/Chrome thật PASS**, bao gồm sweeper scheduled không cần event mới và link đơn gần đây áp đúng bộ lọc Admin Orders. [Contract 11C](docs/requirements/03-admin-users-and-recompute.md), [báo cáo và diff chính](docs/progress/2026-10-21-phase-11c-users-security-recompute.md). Cấu hình mặc định scheduler/freshness=false giữ nguyên; chỉ bật freshness/cooldown rút ngắn trong môi trường smoke cô lập.

**11D hoàn thành 21/10/2026:** `/admin` Dashboard, 8 read APIs, SQL aggregates qua module-owned read ports, V21 paid/category/net snapshots, COD-only operations/poll 30s, biểu đồ/KPI/top/customers/recent và CSV BOM/chống công thức. Backend **448 tests (445 passed, 3 opt-in skipped)**, frontend **97/97 + lint/build**, Chrome/API thật **6/6 nhóm PASS**, có đối chiếu database và CSV tải thật. [Contract tài chính/asOf/legacy](docs/requirements/04-admin-business-dashboard.md), [báo cáo, file list, diff và evidence](docs/progress/2026-10-21-phase-11d-business-dashboard.md). Chỉ migrate database nghiệm thu cô lập, chưa migrate dev/production hoặc commit/push trong task 11D.

## 1. Mục tiêu và thứ tự thực hiện

**11E hoàn thành 21/10/2026:** V22 telemetry riêng, Customer-only JWT + server-signed response/render/item metadata TTL15phút, viewport50%/1s/loaded-image, implicit fast-click và idempotency; metrics cohort/weighted CTR/coverage trên `/admin/recommendations`. Giữ legacy source/five-factor/interleaving, không ghi impression/click vào user_events. Backend **458 tests (455 passed, 3 opt-in skipped)**, frontend **111/111 + lint/build**, Chrome/API/SQL thật **7/7 nhóm PASS**. [Contract](docs/requirements/05-recommendation-telemetry.md), [báo cáo/file list/diff/evidence](docs/progress/2026-10-21-phase-11e-recommendation-telemetry.md). V22 chỉ kiểm chứng DB cô lập; chưa commit/push/deploy.

Hoàn thiện nghiệp vụ còn thiếu làm nền dữ liệu, sau đó xây Admin Dashboard và đo lường gợi ý. Giữ Spring Boot modular monolith, React/TypeScript/Vite, PostgreSQL, Redis, RabbitMQ; tái sử dụng DESIGN.md.

| Mốc | Công việc | Điều kiện chuyển mốc |
|---|---|---|
| 11A | Chốt baseline, contract, chính sách và schema | Có state machine, DTO/error codes, quy tắc tiền/kho, test matrix và wireframe được duyệt |
| 11B — HOÀN THÀNH VÀ NGHIỆM THU | Yêu cầu hoàn hàng, inbox Admin, approve/reject một bước, hoàn kho/coupon | Đã PASS Customer/Admin live, 7 ngày, duplicate, conflict, receipts và rollback; không gồm chuyển tiền |
| 11C — HOÀN THÀNH | Quản lý người dùng, bảo vệ token, recompute và sweeper | Đã kiểm chứng ban/unban, JWT/refresh, cross-admin/refresh race, UI và scheduled sweeper |
| 11D — HOÀN THÀNH | Dashboard kinh doanh, COD chờ xác nhận, CSV | Đã đối chiếu sale/return/ship/AOV/cent/asOf, links/filter, CSV và polling/visibility/network; không đồng nhất return với chuyển tiền refund |
| 11E — HOÀN THÀNH | Tracking và trang hiệu quả recommendation | Đã kiểm chứng signature/role, viewport/fast-click, concurrent dedup/rollback, cohort CTR, versioned coverage, rate limit và Admin UI |
| 11F — HOÀN THÀNH VÀ NGHIỆM THU | Gate tổng, browser smoke, tài liệu và bàn giao | Full regression, 7 nhóm browser/DB PASS, CSV tải thật, migration/secrets audit và ảnh từng bước |

Mỗi mốc có kiểm thử riêng trước khi chuyển bước; 11F là kiểm tra tích hợp cuối cùng. Không gọi toàn bộ Phase 11 hoàn thành khi chỉ xong dashboard UI.

## 2. Những điểm đã chốt trong trao đổi

- Dashboard tham khảo các khối trong D:\WebServices, triển khai theo nghiệp vụ HCL Fashion; không sao chép nguyên quy tắc của repo đó.
- Khối **đơn cần xử lý hiện tại chỉ có COD + PENDING**, đếm tất cả, sắp đơn chờ lâu nhất trước; không đợi quá 24 giờ.
- Không có cảnh báo ZaloPay pending/quá hạn hoặc CONFIRMED/PROCESSING tồn đọng trong khối này. ZaloPay vẫn có trong danh sách/thống kê chung.
- Review chờ duyệt và SKU hết/sắp hết hàng là các khối vận hành riêng, không phải cảnh báo đơn hàng.
- Việc cần xử lý hiện tại không phụ thuộc kỳ báo cáo. Đề xuất làm mới mỗi 30 giây khi tab hiển thị, dừng khi tab ẩn, cập nhật ngay sau mutation và có nút làm mới/thời điểm cập nhật.
- Giữ nút **Tính lại gợi ý** trong chi tiết người dùng, kèm lần tính gần nhất; không đặt nút chạy toàn bộ batch trên dashboard.
- Giữ AOV, cơ cấu COD/ZaloPay, user growth và 5 người dùng mới hôm nay.
- Không thêm ML/Python, không sửa công thức five-factor, PDP interleaving hoặc thay chính sách ranking trong task dashboard.
- Không chỉnh sửa file triển khai production đang có trong worktree chỉ để hoàn thành kế hoạch này; không commit/push/deploy trong bước xin duyệt.

## 3. Baseline lịch sử trước triển khai Phase 11

Bảng này lưu đầu vào lập kế hoạch; trạng thái sau triển khai xem mục1 và báo cáo11F. Các đề xuất refund chưa được triển khai tiếp tục là backlog, không suy enum REFUNDED thành chứng nhận chuyển tiền.

| Hạng mục | Source hiện tại | Hướng xử lý |
|---|---|---|
| Order return | Có enum RETURNED, không có transition/return request | Luồng chuyên biệt, không mở PATCH status cho chuyển RETURNED tùy ý |
| Refund | Paid cancellation/late payment gắn REFUNDED nhưng chỉ log cần hoàn thủ công | Bổ sung REFUND_PENDING và hồ sơ refund; REFUNDED chỉ sau admin ghi nhận đã hoàn |
| Inventory | reserve/release/consume, consume tại DELIVERED; chưa có restock return | Thêm Inventory facade nhận hàng trả, lượng cộng kho theo kiểm định, idempotent |
| User management | Chưa có UI/API admin users; JWT hiện chưa có version để vô hiệu hóa phiên khi ban | API/UI mới; contract kiểm tra trạng thái/security version và revoke refresh |
| Dashboard | Có 5 trang admin nghiệp vụ, chưa có dashboard tổng hợp | Trang /admin và read contracts do từng module sở hữu |
| Recommendation telemetry | Có bảng recommendation_logs nhưng chưa có writer/CTR | Audit bảng trước, migration bổ sung; không sửa V7 |
| Recommendation source | Public API chỉ personalized/trending, catalog fallback còn chung nhãn trending | Bổ sung metadata nguồn có tương thích, giữ nguyên thuật toán |
| Automation | Scheduler 6h/freshness mặc định tắt trong application.yml | Kiểm tra config hiệu lực; không tự coi production/dev đã bật |

Nguồn cần dùng khi triển khai: OrderService/OrderStateMachine, InventoryFacade/InventoryService, AuthService/JwtService/SecurityConfig, RecommendationServingService/PrecomputeCoordinator/UserFreshnessTracker; frontend App.tsx, AdminLayout, AdminOrdersPage, OrderDetailPage, RecommendationSection, ProductCard; Flyway hiện có V1–V18 trong source đã đọc.

## 4. Hoàn hàng đơn giản — hướng đã chốt

Nguồn chi tiết: [Đặc tả hoàn hàng đơn giản](docs/requirements/02-simple-order-return.md). Đặc tả này thay thế luồng cũ REQUESTED → APPROVED → RECEIVED → COMPLETED và quy tắc cũ không hoàn coupon.

- Khách sở hữu đơn DELIVERED/COMPLETED và PAID, yêu cầu trong 7 × 24 giờ từ DELIVERED đầu tiên. Trả toàn bộ đơn, một hồ sơ/đơn; admin xử lý sau 7 ngày được nếu request gửi đúng hạn.
- Form ngắn, không bắt upload ảnh/vận đơn. REQUESTED hiện trong inbox/badge “Yêu cầu hoàn hàng” của Admin, có thông tin khách/liên hệ, địa chỉ snapshot, đơn, sản phẩm/size/màu/SL, tiền, ngày giao/yêu cầu.
- Admin liên hệ và kiểm tra bên ngoài, có đúng hai action **Chấp nhận hoàn** hoặc **Từ chối có lý do**. Không thêm bước duyệt sơ bộ, nhận hàng hoặc kiểm định trên website.
- Chấp nhận là kết quả cuối APPROVED: admin xác nhận đã nhận đủ hàng đạt điều kiện nhập lại kho, Order RETURNED, cộng quantity theo variant (không đổi reserved), hoàn đúng một lượt coupon nếu có; tất cả atomic/idempotent.
- REQUESTED/REJECTED không thay đổi kho/coupon. Mới trao đổi nhưng hàng chưa về thì chưa nhấn Chấp nhận để tránh lượng bán ảo.
- Hoàn voucher nghĩa là giảm usedCount mã đã dùng đúng một lần; giữ nguyên hạn/điều kiện/active, không cấp voucher mới/gia hạn. Thay thế chính sách cũ không revert coupon cho đơn đã giao.
- Review cũ giữ nguyên; sau RETURNED không tạo review mới từ order item đó. Không xóa PURCHASE/REVIEW hoặc thay công thức gợi ý.
- Admin inbox đọc request từ DB để không bỏ sót khi broker lỗi, refresh/poll 30s; chưa cần notification center tổng quát/WebSocket.
- Lock/transaction Order → Return → Inventory theo variantId → Coupon; đối chiếu thứ tự hiện có trước code. Lỗi rollback tất cả; retry/hai admin không hoàn kho/coupon hai lần.
- **Chấp nhận hoàn không chứng minh tiền đã chuyển.** Hoàn tiền liên hệ ngoài hệ thống; REFUND_PENDING → REFUNDED bằng evidence tại chi tiết đơn là đề xuất riêng, không thêm bước vào state machine return.
- REFUNDED legacy phải đối soát, không tự tạo bằng chứng tiền đã hoàn. Số tiền return subtotal − discount, không ship/gửi trả; cancellation/late-payment hoàn toàn khoản đã thu vẫn là đề xuất chưa chốt riêng.
- Theo dõi tiền hoàn ngay trong chi tiết đơn nếu triển khai phần đó; không bắt xây trang /admin/refunds để vận hành return đơn giản.

## 5. Quản lý người dùng và recompute

- /admin/users: phân trang, tìm tên/email, lọc vai trò/trạng thái/xác minh/ngày đăng ký; avatar, tên, email, roles, ACTIVE/INACTIVE/BANNED, verified, createdAt.
- Detail: hồ sơ, thống kê mua hàng, liên kết đơn, lịch sử thao tác admin, snapshot computedAt, candidateCount nếu đọc được.
- Ban/unban có xác nhận và lý do. Không tự xác minh email, không tự cấp role. INACTIVE không được vô tình đổi thành ACTIVE bởi thao tác unban.
- Ban tăng securityVersion và revoke refresh qua Auth-owned contract; protected JWT kiểm tra trạng thái/version qua User-owned read port, kể cả access token còn hạn. Unban không phục hồi phiên đã bị revoke; phải login mới.
- Giữ tương thích token cũ bằng chính sách version được mô tả trong contract; kiểm thử token trước ban vẫn bị chặn cả sau unban. Không dựa frontend redirect làm bảo vệ.
- Không tự khóa chính mình hoặc admin hoạt động cuối cùng; serialize kiểm tra tập admin để tránh hai admin khóa chéo cùng lúc.
- Recompute dùng endpoint hiện tại, xử lý RECOMPUTE_IN_PROGRESS, cache/lock unavailable, user chưa có hành vi; không hứa cold-start tự tạo personalized. Chỉ hiển thị thành công và candidateCount thực tế.
- Kiểm tra scheduler/freshness hiệu lực bằng cấu hình đã lọc secrets; đo lại single-user/full batch trên fixture cô lập nếu chuẩn bị bật automation. Bật scheduler 6h/freshness là cấu hình riêng có ghi bằng chứng, không đổi mặc định production trong task UI.
- Bàn giao 11B-3 là trạng thái lịch sử trước 11C. Hiện 11C đã implement và kiểm chứng, thêm sweeper 60s; freshness cooldown, chu kỳ sweeper và batch 6 giờ là các cơ chế riêng. [Contract hiện hành](docs/requirements/03-admin-users-and-recompute.md), [kiểm chứng 11C](docs/progress/2026-10-21-phase-11c-users-security-recompute.md).

## 6. Dashboard kinh doanh

**Phạm vi yêu cầu 11D đã triển khai và kiểm chứng**, xem contract/báo cáo phía trên. Các mở rộng trong kế hoạch tổng như dòng tiền refund thực tế, tỷ lệ hoàn cohort và activity feed tổng hợp chưa thuộc lần triển khai 11D này; không suy từ số APPROVED thành đã chuyển tiền. Trường approvedAt trong định nghĩa dưới đây ánh xạ tới `order_returns.decided_at` hiện có.

### 6.1 Bố cục và trường

| Khu vực | Nội dung |
|---|---|
| KPI theo kỳ | Doanh thu bán hàng sau giảm giá; điều chỉnh do trả hàng; doanh thu sau điều chỉnh; tổng đơn phát sinh; đơn giao thành công; AOV; tỷ lệ hủy |
| Vận hành hiện tại | COD PENDING đếm/list chờ lâu trước, link lọc; review PENDING; SKU hết hàng/sắp hết hàng theo ACTIVE product |
| Xu hướng | Doanh thu và đơn giao theo ngày; trạng thái đơn được đặt trong kỳ; cơ cấu COD/ZaloPay; doanh thu theo danh mục |
| Khách hàng | Tổng tài khoản hiện có, đăng ký mới trong kỳ, biểu đồ đăng ký theo ngày, 5 người dùng mới hôm nay (avatar/tên/email/verified/time/link) |
| Sản phẩm | Tổng sản phẩm, ACTIVE/DRAFT/INACTIVE; Top 5 theo lượng bán; tên/ảnh/số lượng/giá trị bán và khoản trả liên quan |
| Theo dõi | Top 5 khách theo kỳ hoặc lũy kế; 10 đơn gần nhất; SKU/size/màu/quantity/reserved/available; hoạt động đăng ký/đơn/review/return |

Ngày báo cáo có Hôm nay/7 ngày/30 ngày/Tùy chọn, mặc định 30 ngày, giới hạn một lần truy vấn 366 ngày. Các mục tổng hiện có và hoạt động hiện tại phải có nhãn khác số liệu theo kỳ. Đơn gần nhất và hoạt động hiện tại không âm thầm chịu bộ lọc báo cáo.

### 6.2 Định nghĩa tài chính sau khi bổ sung return

- **Doanh thu bán hàng sau giảm giá**: subtotal − discount, không ship, ghi một lần tại DELIVERED đầu tiên và đã thu tiền. Nếu dữ liệu cũ paid sau giao thì dùng mốc muộn hơn có bằng chứng, không dùng updatedAt. COMPLETED không ghi thêm.
- Không làm mất doanh thu giao hàng lịch sử chỉ vì order hiện đã RETURNED/REFUNDED. Return được ghi thành **điều chỉnh riêng tại approvedAt**. Khoản refund thanh toán sau đó không giảm doanh thu lần thứ hai.
- **Doanh thu sau điều chỉnh trong kỳ = doanh thu giao hàng trong kỳ − giá trị hàng trả được chấp nhận trong kỳ**. Có thể âm nếu kỳ này chủ yếu nhận hàng từ kỳ trước; tooltip giải thích, không ép về 0.
- Đơn đã thanh toán nhưng hủy trước giao không có doanh thu giao hàng; hoàn lại tiền không được trừ doanh thu giao hàng lần nữa.
- **Tiền đã hoàn thực tế theo ghi nhận thủ công** là chỉ số dòng tiền riêng theo refund.completedAt, bao gồm cancel/late-payment/return và phần ship nếu có; không cộng/trừ lẫn với doanh thu hàng hóa.
- **AOV = doanh thu giao hàng / số đơn ghi nhận doanh thu cùng kỳ**, chưa trừ return; label/tooltip ghi rõ. Mẫu số 0 → “—”.
- **Tỷ lệ hủy**: các đơn đặt trong kỳ đang CANCELLED / tổng đơn đặt trong kỳ tại asOf. Mẫu số 0 → “—”; giải thích đây là cohort theo ngày đặt, có thể thay đổi khi đơn bị hủy sau đó.
- Sau 11B thêm tỷ lệ hoàn hàng: số đơn của cohort giao trong kỳ đã có return APPROVED / số đơn giao trong kỳ. Không lấy return của đơn kỳ trước chia cho số đơn giao kỳ này. Kỳ gần hiện tại chưa quan sát đủ 7 ngày phải có chú thích.
- Growth so kỳ liền trước cùng độ dài, ranh giới ngày Asia/Ho_Chi_Minh, truy vấn Instant theo [fromInclusive, toExclusive), số tiền BigDecimal. Mẫu trước bằng 0 không tạo % vô hạn.
- Lưu allocation giảm giá từng item theo snapshot, rounding theo precision tiền đang dùng, phần dư phân bổ xác định theo thứ tự itemId. Tổng toàn bộ dòng bằng subtotal − discount; Top 5 đơn lẻ không bắt buộc bằng toàn shop.
- Category revenue sau điều chỉnh dùng cùng allocation và ngày ghi nhận. Thêm snapshot danh mục cho giao dịch mới; hàng cũ chỉ map khi audit có cơ sở, đánh dấu historicalApproximation/Unknown, không tuyên bố danh mục hiện tại là lịch sử chắc chắn.
- Top sản phẩm/top khách mặc định xếp theo lượng/giá trị bán giao thành công trong kỳ và trình bày điều chỉnh trả riêng; chọn lũy kế áp dụng cùng định nghĩa. Không gọi tổng chi tiêu là LTV dự báo.

### 6.3 UX, CSV và độ tin cậy

- Mỗi khối có loading/empty/error/retry, lỗi API không biến thành 0. Giữ dữ liệu cũ kèm nhãn stale khi refresh lỗi; cùng reportingAsOf cho các số cần đối soát.
- Link dashboard → orders/users/inventory/returns phải khớp filter server, không chỉ đổi URL. Bổ sung paymentMethod=COD vào API list đơn hiện còn thiếu.
- CSV UTF-8 có BOM, ngày/múi giờ/bộ lọc/định nghĩa cột, số liệu khớp API; escape dấu phân cách và vô hiệu công thức spreadsheet trên text do người dùng nhập, có giới hạn dung lượng.
- Biểu đồ responsive, màu/design tokens theo DESIGN.md, có bảng số liệu thay thế và labels truy cập được. Chọn thư viện sau audit; ưu tiên React/SVG cho biểu đồ đơn giản để không bắt buộc thêm dependency.

## 7. Đo lường recommendation

**11E đã triển khai và kiểm chứng**, contract chi tiết tại [05-recommendation-telemetry](docs/requirements/05-recommendation-telemetry.md). Server ký renderId cùng metadata, không cho client đổi render để replay; metadata TTL15phút. V22 đánh dấu profile schema_version (legacy1, upsert2) để coverage có cơ sở, không backfill log legacy. Metrics chỉ provenance LIVE; automation dùng DB/server riêng hoặc server provenance TEST. Dữ liệu quan sát không chứng minh causal uplift.

### 7.1 Contract và quy ước

- Chỉ Customer đăng nhập, loại Guest và tài khoản có ROLE_ADMIN. Telemetry có auth/rate limit/validation; không chấp nhận userId do client tự khai.
- Giữ source legacy personalized/trending để không phá client; bổ sung poolSource PERSONALIZED/TRENDING/CATALOG_FALLBACK, fallbackReason, placement HOME/PDP và itemOrigin/selectionSlot cho context augmentation. Không đổi thứ tự/score hiện tại để phục vụ báo cáo.
- Server tạo responseId và metadata ràng buộc user/product/source/placement/position bằng token có chữ ký, TTL ngắn được chốt ở 11A. renderId riêng mỗi lần widget hiển thị, tái sử dụng khi retry; không để client tự nhận mọi sản phẩm là personalized.
- Impression: >=50% card trong viewport liên tục >=1 giây khi tab hiện; chỉ card hydrate/render thành công. Reset timer khi ra viewport/tab ẩn, không log skeleton hoặc product chưa tải.
- Fast-click trước 1 giây được coi là implicit impression riêng có flag; server atomically upsert impression + click. Có idempotency unique (user, renderId, product, type); click unique cho mỗi impression để CTR không vượt 100%.
- POST telemetry batch/best effort, không chặn navigation/commerce; retry cùng key, không tự tạo render mới do React rerender/StrictMode, xử lý logout/đổi user/route. Lỗi hoặc mất log là giới hạn đo lường phải ghi rõ.
- Analytics không sửa user_events hoặc đưa impression/click vào five-factor; không tạo attribution ADD_TO_CART trong bản đầu.

### 7.2 Trang /admin/recommendations

- Tổng impression, số impression có click, CTR tổng; trend ngày, phân tích HOME/PDP, poolSource và fallbackReason; số đếm luôn cạnh tỷ lệ.
- CTR tổng = tổng impression có click / tổng impression, không trung bình cộng tỷ lệ. Click gắn impression có occurredAt trong kỳ và tính trạng thái đến reportingAsOf; ngày có impression nhưng 0 click → 0%, không impression → “—”.
- Top sản phẩm CTR có filter tối thiểu 20 impressions mặc định (configurable), hiển thị samples; không suy từ 1 view/1 click thành hiệu quả chắc chắn.
- Profile coverage: ACTIVE Customer đã verified, không có ADMIN, có snapshot đúng schema / cùng tập đủ điều kiện; computedAt/freshness hiển thị riêng, không gọi mọi snapshot là hồ sơ mới.
- Tỷ lệ **widget thực sự được nhìn thấy** dùng personalized: distinct renderId có >=1 impression PERSONALIZED / distinct renderId có >=1 impression. Không gọi là tỷ lệ mọi HTTP serving request; đo HTTP serving ratio là hạng mục riêng nếu sau này cần.
- Phân biệt context-origin tại PDP với pool response; không gán mọi item của personalized response là thuần cá nhân hóa.
- Legacy log không có exposure mapping không được backfill giả. Gắn ngày bắt đầu đo, đánh dấu/exclude dữ liệu legacy/test theo provenance server; không công bố CTR chứng minh causal uplift hay A/B.

## 8. Contract API, ownership và migration dự kiến

Tất cả API có context /api; dưới đây ghi path đầy đủ. Envelope ApiResponse/PageResponse và auth chuẩn hiện tại. Đây là contract dự kiến cần khóa DTO ở 11A.

| Owner | API/contract dự kiến |
|---|---|
| Order Customer | GET /api/v1/orders/{id}/return-eligibility; POST/GET /api/v1/orders/{id}/return-request; form ngắn có ownership, không upload bắt buộc |
| Order Admin | GET /api/v1/admin/returns và /{id}; GET /pending-count; POST /{id}/approve, /reject; filter/order/version có validation |
| Order refund (đề xuất) | Ghi nhận tiền hoàn tại chi tiết đơn bằng contract Order-owned có evidence/version/idempotency; không thêm bước duyệt return |
| Inventory/Promotion | returnStock(returnId, items) và releaseCouponUsage(orderId, returnId), unique receipts; không expose cộng kho/coupon tùy ý từ client |
| User/Auth | GET /api/v1/admin/users và /{id}; PATCH /{id}/status; status/version read port, session revocation command port |
| Recommendation | Giữ POST /api/v1/admin/recommendations/users/{id}/recompute; metadata bổ sung trong GET hiện tại; POST /api/v1/recommendations/telemetry |
| Admin aggregate | GET /api/v1/admin/dashboard/overview, /series, /operations, /top-products, /top-customers, /recent-orders, /export |
| Recommendation metrics | GET /api/v1/admin/recommendation-metrics/overview, /series, /products, /coverage |

overview/series bao gồm cấu phần category/payment/status để tránh hàng chục request lẻ; operations tách riêng vì refresh 30s. DTO xác định window/timezone/asOf/metricVersion và tiền dưới dạng decimal thống nhất hiện tại. Admin aggregate chỉ gọi read services/ports do module sở hữu; SQL aggregation chạy trong owner, không load toàn catalog/orders vào Java hoặc N+1 frontend.

Schema dự kiến: return_requests/history (REQUESTED/APPROVED/REJECTED), inventory/coupon return receipts, tái sử dụng order_items snapshots, không bảng inspection; hồ sơ tiền hoàn là phần đề xuất riêng. Còn lại allocation/category snapshot, user security version, telemetry metadata/indexes. Final shape và số version dựa audit schema/Flyway tại lúc code; chỉ tạo migration tiếp theo còn trống, **không sửa V1–V18**, không reset DB.

Error contract tối thiểu: RETURN_NOT_ELIGIBLE, RETURN_WINDOW_EXPIRED, RETURN_ALREADY_EXISTS, RETURN_ALREADY_DECIDED, RETURN_VERSION_CONFLICT, RETURN_STOCK_REFERENCE_MISSING, RETURN_COUPON_REFERENCE_MISSING, REFUND_ALREADY_COMPLETED, REFUND_NEEDS_REVIEW, REFUND_AMOUNT_MISMATCH, USER_STATUS_CONFLICT, ADMIN_SELF_BAN, LAST_ACTIVE_ADMIN; tái sử dụng RECOMPUTE_IN_PROGRESS/RECOMPUTE_UNAVAILABLE và lỗi Inventory hiện có. Retry cùng idempotency key/payload trả kết quả đã có; cùng key khác payload trả conflict.

## 9. Kế hoạch triển khai và tiêu chí nghiệm thu theo mốc

| Mốc | Đầu việc cụ thể | Kiểm chứng bắt buộc |
|---|---|---|
| 11A | Read-only preflight DB, nhánh/worktree/migrations, nguồn money/history; DTO/state/lock/error/test matrix; audit DESIGN và wireframe; khóa chính sách mục 4 | Không sửa dữ liệu; có danh sách dữ liệu legacy thiếu và chính sách xử lý; chỉ code sau người dùng duyệt |
| 11B — ĐÃ NGHIỆM THU | V19, Return/Inventory/Promotion facade, Admin inbox, approve/reject một bước, Customer timeline và phân biệt tiền hoàn | Backend/frontend suite và API/Chrome live PASS; receipts/rollback/409 đã đối soát, xem báo cáo 11B-3 |
| 11C — ĐÃ KIỂM CHỨNG | Admin User APIs/UI, JWT status/version + refresh revoke, last-admin guard, recompute feedback/sweeper | Token trước ban bị từ chối cả sau unban; login mới hợp lệ; cross-admin chỉ một thắng; cold-start/conflict và scheduled sweeper live PASS |
| 11D — ĐÃ NGHIỆM THU | Owner aggregation, snapshots, dashboard/links/CSV/polling | Sale/return tách kỳ, COD-only, CSV khớp; ghi nhận tiền refund thực tế chưa thuộc phạm vi |
| 11E — ĐÃ NGHIỆM THU | Signed metadata/telemetry, viewport/click, metrics API/UI | Role/signature, implicit/dedup, cohort CTR/coverage và UI có bằng chứng11E/11F |
| 11F — ĐÃ NGHIỆM THU | Full regression, browser liên hoàn, docs/audit và bàn giao | 455 passed/3 skipped backend, frontend111/111 và lint/build, 7/7 live; screenshots/DB evidence; thay đổi hạ tầng có trước được giữ riêng khi đóng gói commit |

Tests có ý nghĩa tập trung vào tiền, state, auth, concurrency và telemetry. Dùng PostgreSQL/Redis thật qua môi trường test cô lập cho race/idempotency; không kết luận đúng chỉ bằng source hoặc mocked test.

Backend từ backend: mvn.cmd clean verify, RabbitMQ test vhost/queues cô lập, không purge dev. Frontend từ frontend: npm run test, npm run lint, npm run build. **11F đã chạy lại toàn bộ các cổng**; command, test counts/skips, cảnh báo backend còn lại và hạn chế nằm trong báo cáo nghiệm thu.

Browser smoke: Customer COD/ZaloPay đơn fixture → return request → Admin inbox → kiểm tra ngoài hệ thống theo fixture → approve/reject → Customer timeline → kho/coupon đúng → dashboard đúng; smoke ghi tiền hoàn riêng nếu làm; admin ban/unban + recompute; Customer Home/PDP impression/fast-click → metrics đúng. Thanh toán thật sandbox và việc chuyển tiền ngoài hệ thống là bằng chứng tách biệt, không gọi thao tác nhập evidence là provider refund smoke.

Test data dùng tài khoản/DB/storage prefix cô lập, không ghi credentials/JWT vào docs, không tạo log test trong metrics thật. Không sửa applied migration, reset database, upload lại tài nguyên seed hoặc tự bật scheduled jobs trên dev để làm demo.

## 10. Tài liệu và phần tồn đọng còn lại

- Khi code xong: đồng bộ current-system, requirements, roadmap, current-api, sitemap, schema dictionary, Order/Payment/Inventory state/activity/sequence và progress từng mốc; phân biệt manual refund record với provider-confirmed refund.
- Task này chỉ xử lý nợ module boundary trực tiếp cần thiết cho return/user/admin contracts. Auth ↔ User cycle, Order → AddressRepository, fresh Rabbit test topology phải được ghi nhận; sửa chỗ đang chặn thay đổi, không refactor toàn bộ hệ thống ngoài phạm vi.
- Cart-item exclusion/bulk hydration, VIEW race dedup, Redis lease renewal/fencing, outbox, notification center UI, OpenAPI/CI và deployment vẫn có backlog riêng; nếu preflight phát hiện lỗi trực tiếp làm sai luồng thì lập mục sửa có test trước mốc liên quan.
- Hoãn: trả một phần/đổi hàng, hãng vận chuyển, refund gateway tự động, dynamic RBAC/cấp quyền Admin, A/B/causal proof, giỏ hàng attribution, LTV/cohort, top size/màu và coupon analytics nâng cao.
- Không có ETA ngày hoàn thành cố định trước khi khóa policy và đo baseline; nghiệm thu theo 6 mốc với báo cáo kết quả, blockers và phạm vi thực tế.

## 11. Nội dung xin duyệt

1. Hướng return đã chốt; thứ tự **nền dữ liệu → return/inbox/hoàn kho-coupon → user/recompute → dashboard → CTR → nghiệm thu**.
2. Đã chốt: **nhận hàng và PAID, yêu cầu trong 7 ngày; Admin nhận thông tin và kiểm tra bên ngoài, chấp nhận/từ chối một lần; chấp nhận thì hoàn kho/voucher**. Bản đầu một hồ sơ toàn bộ đơn.
3. Guard triển khai: chỉ chấp nhận khi hàng đã về đủ và đạt điều kiện nhập lại kho; APPROVED không phải bằng chứng đã chuyển tiền.
4. Còn đề xuất cần duyệt: số tiền hoàn (hàng sau giảm giá, không ship/gửi trả), ghi nhận hoàn tiền thủ công và báo cáo tách doanh thu/return/dòng tiền hoàn.
5. Đồng ý giữ UI đã chốt: chỉ COD chờ xác nhận trong cảnh báo đơn; recompute tại user detail; Admin inbox/returns đơn giản và metrics có dữ liệu thật; không bắt xây trang refund riêng.

Phê duyệt kế hoạch không có nghĩa dữ liệu đã được migrate hoặc suite đã đạt. Sau duyệt, triển khai từng mốc và báo rõ bằng chứng trước khi đánh dấu DONE.

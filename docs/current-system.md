# Cập nhật source 05/11/2026 — Cart upgrade

**Đối chiếu tài liệu tại commit5548359:** [85 sơ đồ nguồn/SVG](diagrams/README.md) đã bổ sung cart-context/sales, history và mutation lock; [API](api/01-current-api.md) làm rõ exclusion superset/fallback; [as built](requirements/10-cart-recommendation-upgrade.md) làm rõ normalize augment riêng và không EntityGraph ở mutation. [Biên bản đồng bộ](progress/2026-11-05-cart-upgrade-docs-sync.md). Lượt này chỉ đọc source và kiểm docs/render, không tái chạy test ứng dụng hoặc kiểm tra DB/provider runtime; các bằng chứng dưới đây giữ ngày chạy gốc.

Nhánh `feature/cart-recommendation-upgrade`, baseline `dev` `80ebe2772c2e4fdec203be94aec69b601ddd27d9`: shared cart/guest v3, chọn biến thể và confirmation, cart layout, recommendation theo giỏ, sales-ranked cards, local/server history, batch hydration và telemetry mở rộng. [As built](requirements/10-cart-recommendation-upgrade.md), [API](api/01-current-api.md), [test và giới hạn](progress/2026-11-05-cart-recommendation-upgrade.md). Source migration V1–V24; V24 chỉ chạy DB test cô lập. DB dev V1–V23 được đọc kiểm tra, không seed/reset/migrate/.env/push/merge/deploy. Nội dung ngày cũ dưới đây là snapshot lịch sử, không phải kết quả mới của task này.

# Hiện trạng hệ thống — 23/10/2026

> Tài liệu bổ sung24/10 theo source `d123adf`: [bộ luận văn](thesis/README.md), [82 sơ đồ](diagrams/README.md), [transaction/security/data/event](architecture/13-event-catalog-and-delivery.md), [hướng dẫn demo](user-guide/03-demo-and-troubleshooting.md). Không thay đổi ứng dụng hoặc chạy nghiệm thu runtime mới trong lượt docs.

Source đối chiếu hiện tại là nhánh `feature/admin-catalog-refactor`, dựa trên `dev@09904c1`: **112 mappings nghiệp vụ, 32 routes**, migrations giữ V1–V22. Dev trước refactor có111 mappings/29 routes, gồm [order workbench](progress/2026-10-23-admin-order-workbench.md); thay đổi Catalog này chưa merge dev. [Nghiệm thu Catalog](progress/2026-10-23-admin-catalog-refactor.md), [đối chiếu thiết kế/sơ đồ](progress/2026-10-23-admin-catalog-docs-sync.md). API có context path /api; controller dùng /v1/.... [Gate11F](progress/2026-10-21-phase-11f-acceptance.md) và các mốc17/10,11B–11E bên dưới là bằng chứng lịch sử. Không xác nhận deploy/migration staging/production; metadata localV22 đã được đối chiếu READ ONLY trong audit sơ đồ22–23/10, không chụp lại DB trong lượt refactor.

**Đang nghiệm thu giao diện:** dashboard đã chuyển sang Recharts, payment donut và daily/cumulative registration growth; alert SKU dẫn tới bộ lọc kho thật qua URL/API. [Bản tối ưu và bằng chứng mới](progress/2026-10-21-dashboard-ux-refinement.md). Chưa đóng task theo yêu cầu người dùng; gate11F trước đó là kết quả kỹ thuật lịch sử.

**Catalog UX bổ sung trên nhánh feature:** form tạo sản phẩm hiển thị đủ thông tin/ảnh/SKU/xuất bản, lưu tuần tự có checkpoint thay vì bắt chuyển trang sau thông tin cơ bản. Thiết lập màu bằng lưới thumbnail và tên trước, chọn lại thẻ màu khi thêm từng size; HEX là tùy chọn dự phòng. Màu chưa có SKU được đánh dấu chưa lưu, không có bảng Color riêng. Tận dụng `variant.imageUrl` để gán một ảnh cho mọi size của màu; PDP chọn màu bằng thumbnail+tên và đổi ảnh ngay. Không đổi backend/DTO/schema, không sửa ảnh cũ tự động; [nghiệm thu và giới hạn retry/provider](progress/2026-10-23-catalog-unified-create-color-images.md).

**Bổ sung source 21/10/2026:** nhánh feature/phase-11b-1-order-returns có backend return đơn giản (8 mappings) và V19 tạo order_returns/inventory_return_receipts/coupon_return_receipts. Chấp nhận qua Return domain, giữ paymentStatus PAID, hoàn quantity và coupon usage một lần; không có UI/hoàn tiền tự động. [Báo cáo và kiểm chứng](progress/2026-10-21-phase-11b-1-order-returns.md). Các số schema/database và baseline bên dưới là snapshot 17/10, không phải bằng chứng V19 đã áp dụng lên DB dev.

**Bổ sung tiếp 11B-2 cùng ngày:** đã có Customer form/status và Admin list/detail/pending badge 30s; thay thế giới hạn “không có UI” của mốc 11B-1 phía trên. Chưa có chuyển tiền refund. [Báo cáo frontend](progress/2026-10-21-phase-11b-2-return-ui.md) phân biệt tests và browser fixture với smoke backend thật.

**11B-3 — ĐÃ HOÀN THÀNH VÀ NGHIỆM THU (21/10/2026):** 10/10 nhóm kịch bản API/Chrome live PASS trên PostgreSQL/Redis và RabbitMQ vhost cô lập; kiểm chứng receipts, rollback và hai Admin stale version trả RETURN_VERSION_CONFLICT/UI reload. Backend clean verify: 423 tests, 420 passed/3 opt-in skipped/0 lỗi; frontend 81/81, lint/build thành công. [Acceptance checklist và bàn giao 11C](progress/2026-10-21-phase-11b-3-acceptance.md). V19 chạy ở DB nghiệm thu, không xác nhận đã migrate dev/production; chuyển tiền vẫn ngoài phạm vi.

## Thành phần đang có

**11E — bổ sung 21/10/2026:** V22 và 5 mappings mới (tổng110), route `/admin/recommendations` (tổng29). Server-signed metadata + Customer-only JWT telemetry, viewport50%/1s/loaded-image và implicit fast-click; SQL weighted CTR/cohort/asOf, min20 top, profile coverage/schema2 cùng eligible audience. Legacy source và five-factor/interleaving giữ nguyên, không ghi user_events từ impression/click. [Contract và giới hạn](requirements/05-recommendation-telemetry.md), [tests/Chrome/DB evidence](progress/2026-10-21-phase-11e-recommendation-telemetry.md). Các ghi chú “chưa có writer/CTR” trong baseline17/10 bên dưới là lịch sử, được thay thế trong phạm vi 11E.

**11D — source 21/10/2026:** `/admin` có dashboard kinh doanh với 8 read APIs (tổng 105 mappings, 28 routes); V21 paid/category/net snapshots và reporting views. Doanh thu không ship, hàng trả ở kỳ duyệt, giữ sale lịch sử; operations chỉ COD PENDING và độc lập kỳ. Có CSV BOM/chống công thức, polling 30s khi tab hiển thị và stale feedback. [Contract và giới hạn asOf/legacy](requirements/04-admin-business-dashboard.md), [báo cáo kiểm chứng](progress/2026-10-21-phase-11d-business-dashboard.md). Không tự suy source thành migration dev/production hoặc kết quả triển khai online.

**11C — bổ sung 21/10/2026:** V20 và 3 Admin User mappings (tổng 97); Admin users list/detail/status UI và recompute từng user. JWT kiểm tra status/securityVersion qua read port, ban xóa refresh token cùng transaction, restore giữ version; khóa chung chặn cross-admin race. Sweeper 60s quét state RAM khi freshness enabled; base flags vẫn false. Backend 434 passed/3 opt-in skipped, frontend 88/88 và live API/Chrome/scheduled sweep PASS. [Báo cáo](progress/2026-10-21-phase-11c-users-security-recompute.md).

Một SPA React/Vite gọi một ứng dụng Spring Boot Java21. PostgreSQL giữ durable state; Redis giữ projection/cache/counter; RabbitMQ vận chuyển side effects. Compose chỉ khởi động ba infrastructure service, Java/Vite chạy riêng. Cloudinary, Google Identity Services, ZaloPay sandbox và Brevo SMTP là dịch vụ ngoài. Không ML/Python service/vector DB.

## Chức năng và bề mặt truy cập

| Chức năng | Backend/UI có thật | Giới hạn |
|---|---|---|
| Auth | Register/verify/resend, password/Google login, refresh/logout, forgot/reset | Google ID-token popup, không có OAuth authorization-code callback backend |
| User | Profile/avatar/password/address CRUD; 11C Admin list/detail/ban/restore, history, token invalidation | Không cấp role/xác minh email từ Admin; legacy ban thiếu trạng thái trước đó phục hồi INACTIVE |
| Catalog | Category/brand/tag/product, search/filter, PDP, Admin danh sách/tạo DRAFT/chỉnh sửa/tham chiếu | Admin GET chi tiết theo ID gồm variant inactive; ảnh/SKU trước xuất bản; Cloudinary cần cấu hình |
| Cart | Guest localStorage v2, Customer DB, merge request v1 sau login | Guest không có server cart; backend tái kiểm giá/stock |
| Wishlist | GET/POST/DELETE theo product, trang /wishlist | Cần login, không có endpoint move-to-cart riêng |
| Inventory | Admin list/PUT theo variant, version conflict, reserve/release/commit | Lock DB, không distributed stock lock |
| Promotion | Admin coupon CRUD, validate/consume, category restriction | Không GiftCard/Voucher ngoài coupon hiện có |
| Order | Checkout/list/detail/cancel; Admin status; return backend/UI/badge, kho/coupon receipts | Return live full-stack đã kiểm chứng; không carrier hoặc chuyển tiền refund |
| Payment | COD; ZaloPay create/callback/verify-return/reconciliation opt-in | Một transaction/order, không public endpoint tạo payment tùy ý |
| Review | Public list/summary, authenticated eligibility/create, Admin moderate | PENDING → APPROVED/REJECTED, không tự mở lại review đã xử lý |
| Notification | Email RabbitMQ/Brevo, list/read/read-all/unread API | Không đồng nghĩa có notification center UI/realtime push |
| Recommendation | Home/PDP widget, events, recompute, batch/cache/blending, sweeper RAM, signed telemetry và CTR/coverage | Pipeline được kiểm chứng trên fixture; chưa có benchmark relevance/causal uplift khách thật; automation mặc định false |

Route chính xác ở [App.tsx](../frontend/src/App.tsx), API ở [ma trận](api/01-current-api.md). Frontend wildcard redirect Home, không phải một màn404 nghiệp vụ.

## Luồng nghiệp vụ

### Đăng nhập và identity

Password account phải active/verified. Google token được verify và yêu cầu email_verified; backend cấp JWT/refresh token hệ thống. Refresh token lưu hash/rotate, logout thu hồi. Password/Google login nhận X-Session-Id; merge guest events sau auth service hoàn tất, lỗi DB merge không rollback login. Frontend lưu UUID trong localStorage, xoay khi logout; recommendation hook key gồm userId/session/exclusion/context, bỏ response identity cũ. Guest cart merge và guest event merge là hai luồng khác nhau.

### Checkout và payment

OrderCheckoutTransaction.create khóa cart, xác minh address ownership, đọc snapshot/giá Catalog, reserve inventory, consume coupon, lưu Order/items/history, xóa cart; transaction commit trước khi gọi provider. OrderCheckoutService gọi PaymentFacade ngoài transaction tạo Order; lỗi provider đi qua compensation. Không mô tả provider HTTP nằm trong cùng transaction ACID tạo Order. Payment ensureAttempt commit trước provider; requestProvider mở transaction riêng và giữ Order lock trong lúc gọi HTTP.

Standard30.000đ, miễn phí từ subtotal500.000đ; Express50.000đ theo code. Số đơn FS-yyyyMMdd-xxxxx dùng counter ngày Việt Nam. Callback đã verify gọi shared PaymentCallbackHandler cập nhật Order đồng bộ; RabbitMQProducer phát sau commit. **Không transactional outbox**: retry/DLQ không bảo đảm phát event nguyên tử với DB nếu process chết giữa hai bước.

Customer cancel/Admin transition qua OrderService; không dùng SQL update trong hướng dẫn thường. Return pending không tự coi là payment failed; paymentUrl expose có điều kiện cho Order/Payment pending. Return đơn giản đã có: DELIVERED/COMPLETED+PAID → hồ sơ REQUESTED → APPROVED/RETURNED hoặc REJECTED; chỉ Return domain được đổi RETURNED. Carrier, tự DELIVERED→COMPLETED và chuyển tiền refund vẫn chưa có. [Sơ đồ hiện hành22/10](diagrams/README.md).

Nhánh [checkout compensation](diagrams/sequence/08-checkout-compensation-flow.puml): provider create lỗi/timeout sau core commit gọi REQUIRES_NEW, chỉ khi Order còn PENDING mới CANCELLED, release hold, giảm coupon used_count và restore cart theo max quantity. Không tự bật coupon is_active. Khoảng hở: compensation không markPaymentFailed nên orders.payment_status vẫn PENDING. PaymentReconciler chạy cleanup cancelled attempts trước cờ query/reconciliation để đóng PaymentTransaction sang FAILED sau đó; cleanup không sửa orders.payment_status. Callback thành công đến muộn có thể đổi attempt FAILED→SUCCESS, Order đã hủy được đánh REFUNDED để xử lý thủ công.

[Inventory reservation](diagrams/state/04-inventory-reservation-state.puml) là vòng đời logic của lượng hàng giữ chỗ, không có bảng/enum reservation riêng. Thanh toán ZaloPay thành công chưa trừ quantity; consumeReservedAll chạy khi Admin chuyển DELIVERED, cho cả COD/ZaloPay. Row lock là cơ chế chính, @Version và Admin expectedVersion bổ sung bảo vệ stale update. Release chỉ giảm reserved_quantity, không cộng quantity.

### Review và rating

Eligibility qua purchase read port. Tạo PENDING; approve/reject có state machine, lock Product rồi Review. Approve cập nhật aggregate Catalog trong cùng transaction. review.created phát sau tạo review, Recommendation ghi REVIEW idempotent; rating Bayesian đọc aggregate đã cập nhật, không dùng mọi pending review như review công khai.

### Recommendation hai tầng

1. UI ghi VIEW sau PDP load thành công; CART/WISHLIST sau thêm thành công. Best effort, không chặn UI, không gửi PURCHASE/REVIEW qua public API. DB insert trước Redis session update; 429/5xx không toast/retry vô hạn.
2. Snapshot category/brand có decay. Price observations chỉ CART/WISHLIST/PURCHASE; continuous percentile P25/P75, center là arithmetic mean. PURCHASE dùng snapshot giá order item; REVIEW không quan sát giá.
3. Base = 0.30 category + 0.20 brand + 0.20 interaction + 0.15 popularity + 0.15 rating, rồi nhân price multiplier/recentContextBoost mặc định1.0. Top150, Bayesian m=5, daily UTC cap popularity VIEW, Imax loại PURCHASE. Batch dùng chung global context/evaluationTime.
4. Cache user7h, trending15m, session2h/max20 pairs. Admin/PURCHASE/REVIEW/khởi tạo đầu có thể compute; scheduler6h vẫn opt-in, freshness theo hành vi **mặc định bật** từ 08/11/2026 (env=false để tắt). Cache miss trả fallback ngay, không đợi batch trong HTTP. Job đơn lẻ/Admin dùng chung context RAM tối đa5 phút; batch xây context riêng.
5. Serving bulk active/stock/purchased filters, PDP exclusion, session boost/diversity. Virtual context VIEW chỉ trong memory nếu chưa có pair VIEW; GET không ghi event.
6. PDP thêm tối đa40 món qua Catalog, union tối đa190 trước lọc, giữ record cũ. Món mới dùng bootstrap sold, không giả là hybrid cá nhân. Trộn1 context :2 pool gốc, chung prefix diversity và xóa ID khỏi hai nguồn. Home dùng diversify cũ. Penalty mềm không cấm tuyệt đối category triple.

Công thức, TTL, lock, contract và test vectors ở [spec09](architecture/09-two-tier-recommendation-engine.md). Fixture0/12 →4/12 không chứng minh CTR/Precision trên người thật.

## Dữ liệu và ranh giới

PDP giữ thumbnail cho ô màu, thử ảnh1200px của cùng asset với URL resize nhỏ của `salt.tikicdn.com` khi xem gallery/popup; fallback về URL gốc nếu lỗi, không đổi dữ liệu. Gallery khôi phục design ban đầu (object-cover/aspect2:3), có popup phóng to1:1 và thông báo khi ảnh nguồn nhỏ. Không tự upscale, backfill hay thay bằng ảnh màu khác. [Bằng chứng và giới hạn](progress/2026-10-23-catalog-unified-create-color-images.md).

Baseline 17/10 có31 bảng nghiệp vụ qua V1–V18. V19 thêm returns/2 receipts, V20 thêm user status history/security version, V21 thêm snapshots/reporting views, V22 thêm telemetry/eligible-customer view. Wishlist là package riêng. User sở hữu user_events, Recommendation dùng boundary. InventoryAvailabilityReader/OrderPurchaseReader nằm shared, owner implement; Recommendation không import repository Catalog/Order/Inventory.

Không khẳng định toàn graph là DAG: UserService import RefreshTokenRepository/SecurityAuditService của Auth, Auth import User. Order còn đọc AddressRepository của User trực tiếp. Đây là nợ kiến trúc, không được vẽ thiếu cạnh để tuyên bố tuân thủ. [Module graph](architecture/03-modular-monolith.md) phân biệt import và runtime call qua port/event.

## Giới hạn và việc chưa làm

Luồng [hoàn hàng đơn giản](requirements/02-simple-order-return.md) hiện có backend core 11B-1 và UI/badge 11B-2. Badge là số REQUESTED chung, không phải notification unread cá nhân, không WebSocket/email/push. Chưa chuyển tiền refund; phân biệt chấp nhận hàng trả với đã chuyển tiền.

- Chưa có production deployment/CI workflow trong .github/workflows của checkout; không suy ra không có pipeline ngoài repo. Compose không có app containers thực thi sẵn.
- Đã có signed telemetry vào recommendation_telemetry, dashboard CTR và Admin recompute; không backfill recommendation_logs legacy. Chưa có causal uplift/benchmark khách thật. Widget chưa lọc item đã trong cart; hydrate từng product bằng request detail song song, chưa có bulk hydration API.
- Batch opt-in, freshness mặc định bật; tracker/trending single-flight in-process. Pending freshness được sweeper RAM kiểm tra mỗi60s, xét cooldown từ enqueue/compute gần nhất, không đợi thêm khoảng im lặng từ lastDirtyAt. Không bảo đảm cập nhật đúng giây hết cooldown; state mất khi restart và map chưa eviction. User Redis lease60s chưa có renewal/fencing đầy đủ cho worker vượt TTL. Xem [báo cáo freshness](progress/2026-11-08-recommendation-freshness.md).
- VIEW dedup read-before-write; chưa chứng minh chống race hai request đồng thời. Daily cap popularity không thay đảm bảo dedup transaction; bot xoay identity vẫn là giới hạn.
- Publisher sau commit không outbox; DB/Redis update không atomic. Publish/retry/backoff chạy trong thread afterCommit có thể tăng latency HTTP khi broker lỗi; async consumer không có nghĩa producer không block. Redis lỗi fallback/fail-open tùy chức năng, không phải luôn tính lại toàn catalog.
- Full backend suite chạy với Docker/RabbitMQ topology đã khai báo. Test profile tắt dynamic declaration trong khi custom listener có thể start; fresh vhost từng lỗi missing queue. Không quảng cáo suite chỉ cần H2/hoàn toàn hermetic.
- Chưa đánh giá khách thật; local latency/synthetic replay không đủ suy ra production SLO. Không sửa dữ liệu/tham số để làm đẹp báo cáo.

Gate384 run/381 passed/3 skipped và frontend63 là lịch sử17/10. [Gate11F](progress/2026-10-21-phase-11f-acceptance.md) ghi kết quả clean verify/frontend và chu trình browser/DB mới ngày21/10.

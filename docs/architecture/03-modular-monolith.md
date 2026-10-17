# 03 — Module ownership và dependency hiện hành

Baseline62a0c5a, đối chiếu imports/controllers/service ngày17/10/2026. [Sơ đồ](../diagrams/architecture/03-modular-monolith.puml). Mục tiêu là modular monolith một chiều; mục tiêu **không thay thế hiện trạng code**.

## Packages

| Package | Trách nhiệm và dữ liệu chính |
|---|---|
| auth | Register/login/Google/verify/reset/refresh, token repositories, security audit |
| user | Profile/address/avatar, user/role và behavior persistence/read/merge ports |
| catalog | Product/category/brand/tag/variant/image/search, các read ports và rating updater |
| cart | Server cart và merge Guest→Customer; carts/cart_items |
| wishlist | Wishlist riêng theo product; wishlist_items |
| inventory | Stock/version, reserve/release/consume, bulk availability adapter |
| promotion | Coupon validate/consume/revert và category restriction; coupons/coupon_categories |
| order | Checkout/state/cancel/compensation/expiry, snapshot/history/counter |
| payment | ZaloPay create/callback/query/return, payment_transactions |
| review | Create/eligibility/moderate, reviews và aggregate qua Catalog port |
| recommendation | Ingestion orchestration, snapshot/scoring/cache/serving/freshness |
| notification | Rabbit consumers/email và notifications API/cache |
| shared | API/error/security/config/messaging/read/payment contracts |
| support | Package/tổ chức mã bổ trợ hiện có, không tính domain nghiệp vụ/API riêng |

Có12 package nghiệp vụ + shared, không phải11; support không phải một service triển khai riêng. 9 nhóm dữ liệu trong docs database là cách trình bày, không phải số module.

## Import dependencies thực tế (không tính shared)

| Package | Domain imports |
|---|---|
| auth |user|
| user |auth|
| catalog |—|
| inventory |catalog|
| cart |catalog, inventory|
| wishlist |catalog|
| promotion |catalog|
| order |cart, catalog, inventory, payment, promotion, user|
| payment |—|
| review |catalog|
| recommendation |catalog, user|
| notification |—|

Đây là import package graph, không phải số round-trip SQL hay số dependency business runtime. Các call qua shared ports vẫn gọi implementation owner ở runtime dù không import package owner.

## Read/callback boundaries

- Recommendation → Catalog: EventCatalogReader, batched product attributes/active IDs, bootstrap/context lookup.
- Recommendation → User: UserBehaviorReader/UserEventWriter; không query repository user_events trực tiếp.
- Recommendation → Inventory/Order: shared InventoryAvailabilityReader, OrderPurchaseReader/BackfillReader; owner implement, không gọi ngược Recommendation.
- Payment → Order: shared PaymentCallbackHandler; Order implement, cập nhật đồng bộ khi verify result.
- Review → Order/User qua shared PurchaseEligibilityReader/UserReadPort; Review → Catalog qua catalog read/rating boundary.
- Async Order/Review/Auth → RabbitMQ → Notification/Recommendation là event graph, không phải compile-time imports ngược.

## Nợ kiến trúc phải thể hiện trung thực

**Auth↔User có vòng import**: UserService import auth.repository.RefreshTokenRepository và auth.service.SecurityAuditService; AuthService/Auth module import User. Không đồng nghĩa Spring bean đang lỗi circular construction, nhưng không được nói package graph hoàn toàn không vòng.

OrderCheckoutTransaction còn đọc user.entity.Address và AddressRepository trực tiếp, không phải mọi read User đều qua UserReadPort. Đây là hiện trạng, không phải khuyến nghị mở thêm query chéo. Đợt đồng bộ docs không đổi contract/code để che các điểm này.

Shared không chỉ có DTO: chứa config/security/messaging và các contract. Nó chưa import domain package theo kiểm kê hiện tại. Không đặt business state mutation mới vào shared.

## Transaction/async

CheckoutTransaction commit DB trước PaymentFacade.create; lỗi provider có compensation riêng. Payment callback gọi Order sync, publish sau commit. Review aggregate cùng transaction; behavior DB ghi trước Redis. Không outbox hoặc giao dịch phân tán. Inventory row locks thuộc cùng PostgreSQL transaction.

PDP retrieval/selection không sửa commerce contracts. Trộn1:2 gọi chooseNext trên prefix chung, không reset diversity hoặc nâng base. User single-flight dùng Redis lease; trending single-flight/freshness tracker chỉ trong process.

## Quy tắc cho thay đổi tiếp theo

Giữ module owner/read port; không inject repo Catalog/Inventory/Order vào Recommendation. Phát hiện vòng hiện có phải ghi nhận và xử lý riêng có test, không tự sửa phase đã đóng trong một task docs. Chỉ cập nhật graph khi code chứng minh cạnh mới/mất; không dùng bảng dependency ước lượng thay import scan.

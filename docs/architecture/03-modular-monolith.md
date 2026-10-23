# 03 — Module ownership và dependency hiện hành

Đối chiếu imports/controllers/services ngày22/10/2026, HEAD614616f. [Sơ đồ](../diagrams/architecture/03-modular-monolith.puml). Mục tiêu là modular monolith một chiều; mục tiêu **không thay thế hiện trạng code**.

Refactor Admin Catalog23/10 bổ sung GET chi tiết admin trong Catalog, tách bốn màn hình frontend và full payload tham chiếu; không thêm module/dependency Java hay port Inventory. Checklist xuất bản thuộc UI, không phải invariant domain backend. Đồ thị dependency hiện có giữ nguyên; [class/contract Catalog](../diagrams/class/04-catalog-admin-contracts.puml) và [thiết kế luồng](../detailed_design.md#admin-catalog--refactor-23102026) mô tả chi tiết phần bổ sung.

## Packages

| Package | Trách nhiệm và dữ liệu chính |
|---|---|
| auth | Register/login/Google/verify/reset/refresh, token repositories, security audit |
| user | Profile/address/avatar, user/role/behavior, Admin users/status/audit; security version và audience read ports |
| catalog | Product/category/brand/tag/variant/image/search, các read ports và rating updater |
| cart | Server cart và merge Guest→Customer; carts/cart_items |
| wishlist | Wishlist riêng theo product; wishlist_items |
| inventory | Stock/version, reserve/release/consume, return restock/receipt, bulk availability và dashboard projections |
| promotion | Coupon validate/consume/revert/category restriction; return coupon revert/receipt |
| order | Checkout/state/cancel/compensation/expiry, Return domain/service, reporting snapshots/views/read adapters |
| payment | ZaloPay create/callback/query/return, payment_transactions |
| review | Create/eligibility/moderate, reviews và aggregate qua Catalog port |
| recommendation | Ingestion/snapshot/scoring/cache/serving/freshness, presentation HMAC, telemetry/metrics/coverage |
| notification | Rabbit consumers/email và notifications API/cache |
| shared | API/error/security/config/messaging/read/payment contracts |
| admin | Tổng hợp dashboard/CSV qua shared.read.dashboard ports; không sở hữu thêm bảng |

Có 12 package nghiệp vụ + admin aggregation + shared. Nhóm dữ liệu trong database docs là cách trình bày, không phải số module; không giả lập package support thành service.

## Import dependencies thực tế (không tính shared)

| Package | Domain imports |
|---|---|
| admin |— (chỉ shared)|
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
- Promotion → Order runtime qua shared ReturnCouponReader, OrderReturnCouponReader implement; không phải import ngược.
- Admin aggregate → owner read adapters qua shared.read.dashboard; User → Auth session revoker qua shared.security. UserReadPort hiện do notification.adapter.UserReadAdapter đọc JDBC, là placement hiện có cần ghi nhận.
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

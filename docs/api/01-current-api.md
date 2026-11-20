# API hiện hành

## Bổ sung 05/11/2026 — Cart recommendation và lịch sử xem

Năm mappings mới dưới đây thuộc nhánh `feature/cart-recommendation-upgrade`, baseline `80ebe27`. Các tổng mapping bên dưới là snapshot lịch sử, chưa đếm lại toàn repository. Context path `/api` xuất hiện đúng một lần. Response bọc `ApiResponse.data`. [As built](../requirements/10-cart-recommendation-upgrade.md), [bàn giao](../progress/2026-11-05-cart-recommendation-upgrade.md).

| Method | URL | Contract |
|---|---|---|
| POST | /api/v1/recommendations/cart | Public; placement=ADD_TO_CART hoặc CART, anchorVariantId optional, guestVariantIds tối đa100, guestExclusionVariantIds tối đa1000, limit1–20 mặc định8. Account JWT đọc toàn bộ giỏ chính subject, bỏ qua arrays guest. Guest context phải thuộc exclusion; anchor phải thuộc giỏ. Optional X-Session-Id UUID. Trả presentation signed metadata, products batch, contextLimited/totalVariantCount/contextVariantCount |
| POST | /api/v1/recommendations/cart/bestsellers | Public; guestVariantIds tối đa1000 (full guest cart), excludeProductIds tối đa20, limit1–20 mặc định8. Account đọc giỏ server. Loại giỏ + exclusions trước top N; totalSold dương DESC/id ASC, public/active/có tồn. Trả title, products, presentation source=bestseller hoặc discovery. Fallback “Khám phá sản phẩm” |
| POST | /api/v1/products/cards | Public; productIds bắt buộc, tối đa100 UUID. Trả products public theo thứ tự yêu cầu, bỏ ID không public/không tồn tại; availableProductIds từ Inventory. Không thay API detail |
| POST | /api/v1/products/variants/metadata | Public; variantIds bắt buộc, tối đa1000 UUID. Metadata public cho giỏ v2: product/slug/size/color/sku/ảnh/giá; không đọc giỏ người khác |
| GET | /api/v1/users/me/recently-viewed?limit=20 | JWT; limit1–20. Trả productId/viewedAt từ VIEW_PRODUCT group MAX(createdAt), mới nhất trước/productId tie-break; lọc public và bổ sung trang tiếp theo. Không ghi event, không nhận userId/sessionId để đọc người khác |

Malformed JSON/UUID/bounds →400 VALIDATION_ERROR; X-Session-Id sai →400 INVALID_SESSION_ID. Giữ GET HOME/PDP k12–20. Cart DTO/merge max giữ nguyên; client không tự refresh/replay mutation khi 401/timeout. V24 mở rộng telemetry ADD_TO_CART/CART/CART_BESTSELLER, BESTSELLER/SALES_RANKING đồng bộ token/ingestion/metrics/admin; Guest/Admin không có token. V24 chưa apply DB dev trong task.

### Request context/exclusion của guest

- `guestVariantIds`: tập context, tối đa 100 UUID; mọi ID phải thuộc tập exclusion hiệu lực. Tập này cũng được dùng để loại trừ khi không có tập riêng.
- `guestExclusionVariantIds`: tập đầy đủ để loại sản phẩm đã có trong giỏ, tối đa 1000 UUID; nếu có dữ liệu thì phải là superset của `guestVariantIds`. Khi không gửi, null hoặc rỗng, server dùng `guestVariantIds` cho cả context và exclusion.
- Giỏ guest trên 100 variant: gửi tối đa 100 ID theo thứ tự ổn định cho context và toàn bộ membership vào exclusion; popup giữ anchor trong context. Vượt payload trả 400, không cắt exclusion ngầm. Các variant cùng product được gộp để loại toàn bộ sản phẩm đó.
- Account dùng JWT đọc giỏ server, không lấy giỏ từ arrays guest. Response báo `contextLimited`, `totalVariantCount`, `contextVariantCount`; context count là số variant được chọn trước gộp product.

## Snapshot API 23/10/2026 — Phase 11 và order workbench

**Bổ sung 23/10/2026 — Admin order workbench:** tổng **111 mappings nghiệp vụ**. `GET /api/v1/admin/orders/work-queue` (ROLE_ADMIN) trả codPending/confirmed/processing/shipped/total/latestOrderId; số đếm toàn hệ thống, COD pending không gồm ZaloPay pending. List `/api/v1/admin/orders` thêm `oldestFirst=false` mặc định, trả thêm recipientName/recipientPhone/itemQuantity, sort ổn định theo orderedAt/id; Customer list giữ contract cũ. PATCH status thêm optional `expectedStatus`: so dưới row lock, lệch trả409 ORDER_STATUS_CONFLICT trước side effects; UI luôn gửi. ZaloPay chưa PAID không được advance fulfillment (409 ORDER_PAYMENT_NOT_PAID), vẫn được hủy theo state machine. Không thêm migration. [Contract UX/API](../requirements/06-admin-order-workbench.md), [kiểm chứng](../progress/2026-10-23-admin-order-workbench.md).

Đối chiếu annotations sau refactor Admin Catalog: **112 method mappings** nghiệp vụ, chưa tính Actuator/OPTIONS (baseline17/10:86;11E:110;workbench:111). Bổ sung `GET /api/v1/admin/products/{id}` cho admin mở trực tiếp màn chỉnh sửa, bao gồm variant inactive, ảnh và tag. Không thay entity/DTO/migration. Context path /api xuất hiện đúng một lần trong URL. [Gate tích hợp11F](../progress/2026-10-21-phase-11f-acceptance.md) và [workbench23/10](../progress/2026-10-23-admin-order-workbench.md) lưu bằng chứng các chu trình đã kiểm chứng; không thay thế kiểm thử mọi mapping. Params/body/status/error chi tiết lấy từ DTO/controller/service được liên kết.

**Bổ sung source 21/10/2026 — 11B-1:** thêm 8 mappings Return bên dưới, tổng source là **94**; con số 86 và baseline phía trên là snapshot 17/10. Chưa có UI hoặc chứng nhận DB dev đã migrate V19.

## Contract Catalog sau refactor Admin23/10

`GET /api/v1/admin/products/{id}` trả `ProductResponse.forAdmin`: ảnh, tag, mọi variant kể cả inactive; ROLE_ADMIN, 401/403 nếu không đủ quyền, 404 `CATALOG_PRODUCT_NOT_FOUND` khi ID không tồn tại. [Bốn màn hình](../design/sitemap.md) dùng endpoint này để mở trực tiếp/refresh edit.

Create page gửi `status=DRAFT`, rồi upload ảnh/thêm SKU và PUT product đầy đủ payload. Điều kiện ảnh chính/SKU active trước ACTIVE chỉ ở frontend; API create/update hiện chưa enforce checklist hoặc transition matrix. Category PUT giữ đủ sortOrder/parentId/active; Brand giữ logoUrl; Category/Brand DELETE là deactivate, Tag DELETE theo FK. Không thêm field/schema hoặc gọi API kho từ Catalog. [Thiết kế và source sơ đồ](../detailed_design.md#admin-catalog--refactor-23102026).

UX mới không thêm endpoint: create chuẩn bị đủ dữ liệu cục bộ, khi lưu mới thực hiện chuỗi API trên; checkpoint các ID đã nhận để retry. `VariantRequest.imageUrl` vốn có được dùng khi POST/PUT SKU để gán ảnh màu; đổi ảnh chung cho nhiều size là nhiều PUT tuần tự, không phải batch atomic. Chặn xóa ảnh đang được dùng chỉ ở frontend; không thêm FK hoặc guard backend. [Kiểm chứng và giới hạn](../progress/2026-10-23-catalog-unified-create-color-images.md).

## Bộ lọc kho từ dashboard trong nghiệm thu

**Bổ sung nghiệm thu dashboard21/10:** `GET /api/v1/admin/inventory` nhận optional `stockStatus=LOW|OUT_OF_STOCK|HEALTHY`, `activeOnly=true|false` (mặc địnhfalse). LOW: `0 < quantity-reservedQuantity <= reorderThreshold`; OUT_OF_STOCK: khả dụng<=0; HEALTHY: khả dụng>ngưỡng. activeOnly yêu cầu variant đang hoạt động và product ACTIVE, khớp dashboard counters. Khi có stockStatus, bộ lọc này ưu tiên hơn lowStock legacy; lowStock=true cũ vẫn gồm cả sắp hết/hết hàng. Giữ phân trang và q/productId/variantId; enum sai trả400. Không thêm mapping/migration. [Bằng chứng UI/API](../progress/2026-10-21-dashboard-ux-refinement.md).

## Bổ sung telemetry và metrics (11E)

Thêm 5 mappings, tổng source **110**. [Contract đầy đủ](../requirements/05-recommendation-telemetry.md), [bằng chứng kiểm chứng](../progress/2026-10-21-phase-11e-recommendation-telemetry.md).

| Method | URL | Contract |
|---|---|---|
| POST | /api/v1/recommendations/telemetry | JWT Customer, không ADMIN; events1–40 gồm renderId/productId/token/eventType/implicit; accepted count. Unique retry; rate60 batch/phút/user, Redis lỗi503 |
| GET | /api/v1/admin/recommendation-metrics/overview | ROLE_ADMIN; window/timezone/asOf, counts/CTR, visible/personalized render ratio, measurementStartedAt |
| GET | /api/v1/admin/recommendation-metrics/series | Daily impression-cohort CTR, placement/pool/fallback/origin breakdown |
| GET | /api/v1/admin/recommendation-metrics/products | Top20, minImpressions mặc định20 (1..1.000.000), số mẫu cạnh CTR, Catalog name/slug qua batch read port |
| GET | /api/v1/admin/recommendation-metrics/coverage | Customer ACTIVE verified không ADMIN; covered/schema2, eligible, coverage%, freshWithin24h, oldest/newestComputedAt; hiện tại, độc lập date exposure |

Overview/series/products dùng range today/7days/30days/custom, from/to inclusive giờ VN max366 ngày, optional asOf/placement/poolSource/minImpressions. 400 METRICS_INVALID_RANGE. Ingestion: anonymous401, noncustomer/Admin403 TELEMETRY_CUSTOMER_ONLY, token sai/hết hạn/đổi user-product-render400 TELEMETRY_TOKEN_INVALID, explicit click thiếu impression409 TELEMETRY_IMPRESSION_REQUIRED,429 TELEMETRY_RATE_LIMITED,503 TELEMETRY_UNAVAILABLE.

GET serving hiện có bổ sung responseId/renderId/placement/poolSource; mỗi item thêm poolSource/fallbackReason/itemOrigin/position/placement/telemetryToken. Giữ legacy source và scores; Guest/Admin token=null. Token HMAC TTL15phút ký cả renderId; client không tự gán user/nguồn/provenance. Không ghi user_events hoặc thay thuật toán ranking. Metrics chỉ provenance LIVE, không backfill recommendation_logs.

## Bổ sung dashboard kinh doanh (11D)

Thêm **8 mappings**, tổng source **105** sau 11D. Chỉ ROLE_ADMIN; context `/api` đúng một lần. [Contract tài chính/range/asOf/CSV](../requirements/04-admin-business-dashboard.md).

| Method | URL | Dữ liệu |
|---|---|---|
| GET | /api/v1/admin/dashboard/operations | COD PENDING count + 5 oldest, pendingReviews, low/out SKU, catalog counts, updatedAt; độc lập kỳ |
| GET | /api/v1/admin/dashboard/overview | window, timezone, current/previous KPI, growthPercent, excludedDeliveryEvidence |
| GET | /api/v1/admin/dashboard/series | daily, statuses, payments, categories + historicalApproximation |
| GET | /api/v1/admin/dashboard/top-products | Top 5 theo lượng giao, giá trị và khoản trả trong kỳ |
| GET | /api/v1/admin/dashboard/top-customers | Top 5 theo giá trị giao, thông tin khách/đơn/khoản trả |
| GET | /api/v1/admin/dashboard/customers-overview | Tổng user, mới trong kỳ, 5 hôm nay, registrations theo ngày |
| GET | /api/v1/admin/dashboard/recent-orders | 10 đơn gần nhất toàn hệ thống |
| GET | /api/v1/admin/dashboard/export | Binary text/csv;charset=UTF-8, BOM, attachment, no-store |

Các endpoint theo kỳ nhận `range=today|7days|30days|custom`, from/to ISO inclusive VN, max 366 ngày; optional asOf ISO instant. Frontend dùng cùng asOf/ngày từ overview. Invalid range: 400 DASHBOARD_INVALID_RANGE; mẫu số 0 trả null. Admin Orders GET có thêm filter `paymentMethod=COD|ZALOPAY`, kết hợp status/paymentStatus/search/page/size như cũ.

## API quản lý người dùng (11C)

Tại mốc 11C thêm 3 mappings, tổng source **97**; recompute dùng lại endpoint đã có. Sau 11D tổng là 105 như mục phía trên. Tất cả yêu cầu ROLE_ADMIN, ID UUID.

| Method | URL | Contract |
|---|---|---|
| GET | /api/v1/admin/users | search tên/email, role, status, verified, from/to ngày ISO inclusive UTC, page/size; PageResponse<AdminUserSummary> |
| GET | /api/v1/admin/users/{id} | user, phone, orders (stats + 10 recent), recommendation (lastComputedAt/candidateCount/cacheAvailable), 20 statusHistory |
| PATCH | /api/v1/admin/users/{id}/status | `{ "status": "BANNED" hoặc "RESTORE", "reason": "...", "expectedSecurityVersion": 0 }`; trả AdminUserSummary |

Ban tăng securityVersion, xóa refresh token và ghi history trong một transaction. RESTORE giữ version và phục hồi trạng thái trước ban, không tự kích hoạt INACTIVE. Guard errors: 400 ADMIN_SELF_BAN/LAST_ACTIVE_ADMIN, 409 USER_STATUS_CONFLICT, 404 USER_NOT_FOUND. JWT trước ban bị 401 cả sau restore; token thiếu claim chỉ hợp lệ ở version DB=0. [Contract chi tiết](../requirements/03-admin-users-and-recompute.md), [tests/live evidence](../progress/2026-10-21-phase-11c-users-security-recompute.md).

## API hoàn hàng đơn giản (11B-1)

ID path là UUID. Context /api có đúng một lần. Authenticated Customer chỉ được xem/tạo return của đơn mình; /v1/admin/** cần ROLE_ADMIN.

| Method | URL đầy đủ | Request / Response data |
|---|---|---|
| GET | /api/v1/orders/{orderId}/return-eligibility | eligible, reason code, deliveredAt, deadline |
| POST | /api/v1/orders/{orderId}/return-request | body `{ "reason": "Không vừa" }`; ReturnSummaryResponse; 200 cả tạo và retry |
| GET | /api/v1/orders/{orderId}/return-request | ReturnSummaryResponse; 404 nếu không có request/không sở hữu order |
| GET | /api/v1/admin/returns | status/search/page/size; PageResponse; size 1..100, page >= 0; search UUID orderId hoặc một phần orderNumber |
| GET | /api/v1/admin/returns/pending-count | `{ "count": 1 }` là số REQUESTED, không phải unread cá nhân |
| GET | /api/v1/admin/returns/{id} | request + order snapshot/items/history + customerName/customerEmail/contactPhone + deadline |
| POST | /api/v1/admin/returns/{id}/approve | `{ "expectedVersion": 0, "adminNote": "Đã nhận và kiểm tra" }`; note tùy chọn |
| POST | /api/v1/admin/returns/{id}/reject | `{ "expectedVersion": 0, "reason": "Không đạt điều kiện" }`; reason bắt buộc |

Reason/adminNote tối đa 1000 ký tự. expectedVersion bắt buộc, không âm. Summary gồm id/orderId/orderNumber/userId/status/reason/adminNote/requestedAt/decidedAt/decidedBy/version.

11B-2 bổ sung `totalAmount` (giá trị đơn, không phải số tiền hoàn) và `customerName` nullable. Admin list lấy tên tài khoản theo batch UserReadPort.findByIds và fetch Order bằng EntityGraph, không gọi detail từng dòng. Các response summary khác có thể có customerName=null; Admin detail vẫn có customerName/customerEmail riêng và shipping snapshot. Đây là thay đổi DTO bổ sung, không có migration/endpoint mới.

Gửi request khóa Order và trả bản cũ nếu đã có, không sửa lý do cũ. Admin retry cùng action/note trả kết quả cũ. Khác action/note với expectedVersion cũ trả **409 RETURN_VERSION_CONFLICT**; nếu version hiện tại nhưng cố đổi quyết định thì trả RETURN_ALREADY_DECIDED. Bản REQUESTED có expectedVersion khác cũng trả RETURN_VERSION_CONFLICT. Action approve giữ nguyên paymentStatus PAID, không đổi PaymentTransaction hoặc gọi refund provider. Admin kiểm tra/nhận đủ hàng bên ngoài trước khi chấp nhận. Đã [nghiệm thu API/Chrome/PostgreSQL live 11B-3](../progress/2026-10-21-phase-11b-3-acceptance.md), gồm 409 tự reload UI và receipts/rollback.

Eligibility dùng DELIVERED/COMPLETED + PAID, first DELIVERED history và cửa sổ đóng [0, 7 ngày]. Request đúng hạn được xử lý sau hạn; không tái áp hạn ở approve. Gửi không đủ điều kiện trả 409 RETURN_NOT_ELIGIBLE / RETURN_WINDOW_EXPIRED / RETURN_DELIVERY_HISTORY_MISSING; eligibility GET trả eligible=false và reason tương ứng. Khi có hồ sơ, eligibility.reason=RETURN_ALREADY_EXISTS.

Thiếu stock reference/coupon hoặc usage không thể hoàn trả 409 RETURN_STOCK_REFERENCE_MISSING / RETURN_COUPON_REFERENCE_MISSING / RETURN_COUPON_USAGE_CONFLICT; toàn transaction rollback. Không cho PATCH generic order status thành RETURNED. [Báo cáo](../progress/2026-10-21-phase-11b-1-order-returns.md).

## Quyền và envelope

- /v1/admin/** yêu cầu ROLE_ADMIN; eligibility review authenticated được kiểm trước public GET products.
- Auth và callback/verify-return là permitAll nhưng vẫn có validation ở service; permitAll không bỏ verify token/MAC. JWT sai/hết hạn vẫn có thể bị security layer từ chối.
- Public Event API chỉ nhận VIEW_PRODUCT/ADD_TO_CART/ADD_TO_WISHLIST, metadata source/variantId theo whitelist; không nhận synthetic/idempotencyKey/PURCHASE/REVIEW từ client.
- Các endpoint user/cart/wishlist/order/notification khác cần JWT, service kiểm user ownership.
- Thành công dùng ApiResponse với success/data/message; pagination theo PageResponse. Lỗi theo GlobalExceptionHandler, frontend map errorCode sang tiếng Việt, không hiển thị raw backend message.
- X-Session-Id được allow trong CORS, optional trên recommendation/login; Guest Event API cần session nếu không có JWT. Đây không phải cookie hoặc JWT.
- Security mặc định STATELESS; không HTTP Basic, không server auth session. Xem [security](../architecture/06-security-flow.md).

## Ma trận endpoint

| Method | URL | Quyền/guard | Nguồn |
|---|---|---|---|
| POST | `/api/v1/auth/register` | Public; service kiểm token/credential | [AuthController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/auth/controller/AuthController.java#L26) |
| POST | `/api/v1/auth/login` | Public; service kiểm token/credential | [AuthController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/auth/controller/AuthController.java#L32) |
| POST | `/api/v1/auth/verify-email` | Public; service kiểm token/credential | [AuthController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/auth/controller/AuthController.java#L42) |
| POST | `/api/v1/auth/resend-verification` | Public; service kiểm token/credential | [AuthController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/auth/controller/AuthController.java#L48) |
| POST | `/api/v1/auth/refresh` | Public; service kiểm token/credential | [AuthController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/auth/controller/AuthController.java#L54) |
| POST | `/api/v1/auth/logout` | Public; service kiểm token/credential | [AuthController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/auth/controller/AuthController.java#L59) |
| POST | `/api/v1/auth/forgot-password` | Public; service kiểm token/credential | [AuthController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/auth/controller/AuthController.java#L65) |
| POST | `/api/v1/auth/reset-password` | Public; service kiểm token/credential | [AuthController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/auth/controller/AuthController.java#L71) |
| POST | `/api/v1/auth/google` | Public; service kiểm token/credential | [AuthController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/auth/controller/AuthController.java#L77) |
| GET | `/api/v1/cart` | Authenticated; kiểm ownership tại service | [CartController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/cart/controller/CartController.java#L32) |
| POST | `/api/v1/cart/items` | Authenticated; kiểm ownership tại service | [CartController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/cart/controller/CartController.java#L37) |
| PUT | `/api/v1/cart/items/{itemId}` | Authenticated; kiểm ownership tại service | [CartController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/cart/controller/CartController.java#L43) |
| DELETE | `/api/v1/cart/items/{itemId}` | Authenticated; kiểm ownership tại service | [CartController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/cart/controller/CartController.java#L49) |
| POST | `/api/v1/cart/merge` | Authenticated; kiểm ownership tại service | [CartController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/cart/controller/CartController.java#L55) |
| GET | `/api/v1/admin/products` | ROLE_ADMIN | [AdminCatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/AdminCatalogController.java#L6) |
| GET | `/api/v1/admin/products/{id}` | ROLE_ADMIN; đầy đủ ảnh/tag/variant active và inactive; không có ID trả 404 | [AdminCatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/AdminCatalogController.java#L7) |
| POST | `/api/v1/admin/products` | ROLE_ADMIN | [AdminCatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/AdminCatalogController.java#L8) |
| PUT | `/api/v1/admin/products/{id}` | ROLE_ADMIN | [AdminCatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/AdminCatalogController.java#L9) |
| DELETE | `/api/v1/admin/products/{id}` | ROLE_ADMIN | [AdminCatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/AdminCatalogController.java#L10) |
| POST | `/api/v1/admin/products/{id}/variants` | ROLE_ADMIN | [AdminCatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/AdminCatalogController.java#L11) |
| PUT | `/api/v1/admin/products/{id}/variants/{variantId}` | ROLE_ADMIN | [AdminCatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/AdminCatalogController.java#L12) |
| DELETE | `/api/v1/admin/products/{id}/variants/{variantId}` | ROLE_ADMIN | [AdminCatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/AdminCatalogController.java#L13) |
| PATCH | `/api/v1/admin/products/{id}/variants/{variantId}/activate` | ROLE_ADMIN | [AdminCatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/AdminCatalogController.java#L14) |
| POST | `/api/v1/admin/products/{id}/images` | ROLE_ADMIN | [AdminCatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/AdminCatalogController.java#L15) |
| PUT | `/api/v1/admin/products/{id}/images/{imageId}` | ROLE_ADMIN | [AdminCatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/AdminCatalogController.java#L16) |
| DELETE | `/api/v1/admin/products/{id}/images/{imageId}` | ROLE_ADMIN | [AdminCatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/AdminCatalogController.java#L17) |
| GET | `/api/v1/admin/categories` | ROLE_ADMIN | [AdminCatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/AdminCatalogController.java#L18) |
| POST | `/api/v1/admin/categories` | ROLE_ADMIN | [AdminCatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/AdminCatalogController.java#L19) |
| PUT | `/api/v1/admin/categories/{id}` | ROLE_ADMIN | [AdminCatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/AdminCatalogController.java#L20) |
| DELETE | `/api/v1/admin/categories/{id}` | ROLE_ADMIN | [AdminCatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/AdminCatalogController.java#L21) |
| GET | `/api/v1/admin/brands` | ROLE_ADMIN | [AdminCatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/AdminCatalogController.java#L22) |
| POST | `/api/v1/admin/brands` | ROLE_ADMIN | [AdminCatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/AdminCatalogController.java#L23) |
| PUT | `/api/v1/admin/brands/{id}` | ROLE_ADMIN | [AdminCatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/AdminCatalogController.java#L24) |
| DELETE | `/api/v1/admin/brands/{id}` | ROLE_ADMIN | [AdminCatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/AdminCatalogController.java#L25) |
| GET | `/api/v1/admin/tags` | ROLE_ADMIN | [AdminCatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/AdminCatalogController.java#L26) |
| POST | `/api/v1/admin/tags` | ROLE_ADMIN | [AdminCatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/AdminCatalogController.java#L27) |
| PUT | `/api/v1/admin/tags/{id}` | ROLE_ADMIN | [AdminCatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/AdminCatalogController.java#L28) |
| DELETE | `/api/v1/admin/tags/{id}` | ROLE_ADMIN | [AdminCatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/AdminCatalogController.java#L29) |
| GET | `/api/v1/categories` | Public (JWT optional) | [CatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/CatalogController.java#L21) |
| GET | `/api/v1/categories/{slug}` | Public (JWT optional) | [CatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/CatalogController.java#L26) |
| GET | `/api/v1/brands` | Public (JWT optional) | [CatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/CatalogController.java#L31) |
| GET | `/api/v1/tags` | Public (JWT optional) | [CatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/CatalogController.java#L36) |
| GET | `/api/v1/products` | Public (JWT optional) | [CatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/CatalogController.java#L41) |
| GET | `/api/v1/products/search` | Public (JWT optional) | [CatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/CatalogController.java#L78) |
| GET | `/api/v1/products/{slug}` | Public (JWT optional) | [CatalogController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/catalog/controller/CatalogController.java#L90) |
| GET | `/api/v1/admin/inventory` | ROLE_ADMIN | [AdminInventoryController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/inventory/controller/AdminInventoryController.java#L27) |
| PUT | `/api/v1/admin/inventory/{variantId}` | ROLE_ADMIN | [AdminInventoryController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/inventory/controller/AdminInventoryController.java#L38) |
| GET | `/api/v1/notifications` | Authenticated; kiểm ownership tại service | [NotificationController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/notification/controller/NotificationController.java#L31) |
| GET | `/api/v1/notifications/unread-count` | Authenticated; kiểm ownership tại service | [NotificationController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/notification/controller/NotificationController.java#L41) |
| PUT | `/api/v1/notifications/{id}/read` | Authenticated; kiểm ownership tại service | [NotificationController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/notification/controller/NotificationController.java#L49) |
| PUT | `/api/v1/notifications/read-all` | Authenticated; kiểm ownership tại service | [NotificationController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/notification/controller/NotificationController.java#L58) |
| GET | `/api/v1/admin/orders` | ROLE_ADMIN | [AdminOrderController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/controller/AdminOrderController.java#L36) |
| GET | `/api/v1/admin/orders/{orderId}` | ROLE_ADMIN | [AdminOrderController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/controller/AdminOrderController.java#L46) |
| PATCH | `/api/v1/admin/orders/{orderId}/status` | ROLE_ADMIN | [AdminOrderController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/controller/AdminOrderController.java#L51) |
| POST | `/api/v1/orders/checkout` | Authenticated; kiểm ownership tại service | [OrderController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/controller/OrderController.java#L42) |
| GET | `/api/v1/orders` | Authenticated; kiểm ownership tại service | [OrderController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/controller/OrderController.java#L49) |
| GET | `/api/v1/orders/{orderId}` | Authenticated; kiểm ownership tại service | [OrderController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/controller/OrderController.java#L57) |
| POST | `/api/v1/orders/{orderId}/cancel` | Authenticated; kiểm ownership tại service | [OrderController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/controller/OrderController.java#L62) |
| POST | `/api/v1/payments/zalopay/callback` | Public; verify MAC/provider | [ZaloPayCallbackController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/payment/controller/ZaloPayCallbackController.java#L20) |
| POST | `/api/v1/payments/zalopay/verify-return` | Public; verify MAC/provider | [ZaloPayReturnController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/payment/controller/ZaloPayReturnController.java#L21) |
| GET | `/api/v1/admin/coupons` | ROLE_ADMIN | [AdminCouponController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/promotion/controller/AdminCouponController.java#L29) |
| GET | `/api/v1/admin/coupons/{id}` | ROLE_ADMIN | [AdminCouponController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/promotion/controller/AdminCouponController.java#L38) |
| POST | `/api/v1/admin/coupons` | ROLE_ADMIN | [AdminCouponController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/promotion/controller/AdminCouponController.java#L43) |
| PUT | `/api/v1/admin/coupons/{id}` | ROLE_ADMIN | [AdminCouponController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/promotion/controller/AdminCouponController.java#L49) |
| DELETE | `/api/v1/admin/coupons/{id}` | ROLE_ADMIN | [AdminCouponController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/promotion/controller/AdminCouponController.java#L55) |
| POST | `/api/v1/coupons/validate` | Authenticated; kiểm ownership tại service | [CouponController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/promotion/controller/CouponController.java#L20) |
| POST | `/api/v1/events` | Guest session hoặc JWT | [BehaviorEventController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/controller/BehaviorEventController.java#L33) |
| POST | `/api/v1/admin/recommendations/users/{userId}/recompute` | ROLE_ADMIN | [RecommendationAdminController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/controller/RecommendationAdminController.java#L17) |
| GET | `/api/v1/recommendations` | Public (JWT optional) | [RecommendationController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/controller/RecommendationController.java#L22) |
| GET | `/api/v1/admin/reviews` | ROLE_ADMIN | [AdminReviewController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/review/controller/AdminReviewController.java#L34) |
| PUT | `/api/v1/admin/reviews/{id}/status` | ROLE_ADMIN | [AdminReviewController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/review/controller/AdminReviewController.java#L43) |
| GET | `/api/v1/products/{productId}/reviews` | Public (JWT optional) | [ReviewController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/review/controller/ReviewController.java#L38) |
| GET | `/api/v1/products/{productId}/reviews/summary` | Public (JWT optional) | [ReviewController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/review/controller/ReviewController.java#L48) |
| GET | `/api/v1/products/{productId}/reviews/eligibility` | Authenticated; kiểm ownership tại service | [ReviewController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/review/controller/ReviewController.java#L54) |
| POST | `/api/v1/reviews` | Authenticated; kiểm ownership tại service | [ReviewController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/review/controller/ReviewController.java#L65) |
| GET | `/api/v1/users/me` | Authenticated; kiểm ownership tại service | [UserController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/user/controller/UserController.java#L24) |
| PUT | `/api/v1/users/me` | Authenticated; kiểm ownership tại service | [UserController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/user/controller/UserController.java#L29) |
| POST | `/api/v1/users/me/avatar` | Authenticated; kiểm ownership tại service | [UserController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/user/controller/UserController.java#L34) |
| DELETE | `/api/v1/users/me/avatar` | Authenticated; kiểm ownership tại service | [UserController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/user/controller/UserController.java#L39) |
| POST | `/api/v1/users/me/change-password` | Authenticated; kiểm ownership tại service | [UserController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/user/controller/UserController.java#L44) |
| GET | `/api/v1/users/me/addresses` | Authenticated; kiểm ownership tại service | [UserController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/user/controller/UserController.java#L50) |
| POST | `/api/v1/users/me/addresses` | Authenticated; kiểm ownership tại service | [UserController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/user/controller/UserController.java#L55) |
| PUT | `/api/v1/users/me/addresses/{addressId}` | Authenticated; kiểm ownership tại service | [UserController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/user/controller/UserController.java#L61) |
| DELETE | `/api/v1/users/me/addresses/{addressId}` | Authenticated; kiểm ownership tại service | [UserController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/user/controller/UserController.java#L66) |
| GET | `/api/v1/wishlist` | Authenticated; kiểm ownership tại service | [WishlistController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/wishlist/controller/WishlistController.java#L29) |
| POST | `/api/v1/wishlist/items` | Authenticated; kiểm ownership tại service | [WishlistController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/wishlist/controller/WishlistController.java#L34) |
| DELETE | `/api/v1/wishlist/items/{productId}` | Authenticated; kiểm ownership tại service | [WishlistController.java](../../backend/src/main/java/com/conglapdev/fashionecommerce/wishlist/controller/WishlistController.java#L41) |

## Recommendation contract

GET /api/v1/recommendations nhận k mặc định12, hợp lệ12..20; excludeProductId và contextProductId độc lập, optional UUID. Không dùng query limit. Response data chứa recommendations (productId/baseScore/finalScore/source), source và k. Source của pool là personalized/trending; catalog-fallback chỉ là log nội bộ, supplemental context không có source enum riêng. Không suy ra mọi item source personalized có base hybrid.

POST /api/v1/admin/recommendations/users/{userId}/recompute chạy đồng bộ, chỉ ADMIN; trả status/userId/candidateCount/computedAt. Lock bận trả409 RECOMPUTE_IN_PROGRESS. Không có endpoint recompute-all công khai hoặc nút Admin tương ứng trong App.tsx.

POST /api/v1/events: eventType/productId/metadata; mới ghi trả201 RECORDED, VIEW dedup trả200 DEDUPLICATED, sessionContextUpdated cho biết best-effort Redis. Identity60/phút và IP300/phút mặc định, 429 RATE_LIMITED. Không tự retry vô hạn ở frontend.

## Không suy diễn endpoint/UI

Không có Admin users/revenue dashboard/CTR/impression-click writer, OAuth authorization-code callback, standalone create-payment hoặc wishlist move-to-cart endpoint trong inventory hiện tại. Wishlist → cart được ghép từ hành động UI/API sẵn có. Notification API không chứng minh notification center UI đã có.

Danh mục này không phải smoke từng86 endpoint trong lần đồng bộ docs. Các gate/runtime trước nằm trong progress; deployment ngoài repo và quyền môi trường runtime cần kiểm riêng.

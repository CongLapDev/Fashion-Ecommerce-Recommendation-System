# Phase 11E — Exposure telemetry và hiệu quả recommendation

## Mở rộng 05/11/2026 — Cart và sales

Phần Phase 11E bên dưới là baseline HOME/PDP. Nâng cấp giỏ thêm ADD_TO_CART/CART/CART_BESTSELLER, pool BESTSELLER và origin SALES_RANKING qua V24, placement VARCHAR(32); giữ dữ liệu V22. GET legacy giữ source personalized/trending và ranking cũ. Sales có presentation adapter source bestseller/discovery; discovery giữ CATALOG_FALLBACK/POOL, không gán zero sales thành BESTSELLER. [Contract](10-cart-recommendation-upgrade.md), [API](../api/01-current-api.md).

Server hydrate public cards trước khi ký vị trí cuối. Bestseller reconcile lấy response/token mới; frontend không đánh lại position hoặc xóa impression đã ghi. Metrics/admin filter nhận placement/pool mới; Customer-only eligibility và TTL/rate/unique keys giữ nguyên. Recent views không vào CTR. ADD_TO_CART behavioral event tách khỏi impression/click, chỉ phát sau mutation thành công; các chỉ số này không chứng minh attribution doanh thu.

Hook suspend/reset dwell thẻ nền khi bất kỳ modal che nội dung: chọn variant, xác nhận, gallery/auth. Chỉ thẻ trong modal trên cùng có thể qualify. Đóng/unmount/đổi response loại timer cũ; card ngoài overflow không đủ visibility. Browser real HTTP/PostgreSQL/Redis cô lập kiểm tra các điều kiện này cùng signed CART/BESTSELLER click/impression; [bằng chứng](../progress/2026-11-05-cart-recommendation-upgrade.md). Migration test nâng V23 có dữ liệu HOME/PDP sang V24; chưa áp dụng DB dev.

Trang `/admin/recommendations`; dữ liệu đo từ Home và khối RecommendationSection dùng chung trên PDP. Không thay five-factor, scoring/diversity/interleaving, eligibility stock/purchased hoặc thứ tự item. Telemetry tách khỏi `user_events`, không tạo attribution giỏ hàng/mua hàng trong bản này.

## Serving metadata và phạm vi người dùng

GET `/api/v1/recommendations` giữ legacy `source=personalized|trending`, scores, productId, k. Bổ sung responseId/renderId UUID do server cấp; placement HOME/PDP (theo contextProductId), poolSource tổng hợp. Mỗi item có poolSource, fallbackReason, itemOrigin, placement, position 1-based và telemetryToken khi đủ quyền.

- User pool → PERSONALIZED; trending batch → TRENDING; bootstrap từ Catalog → CATALOG_FALLBACK, kể cả đọc lại bootstrap từ Redis. CandidateRecord thêm poolOrigin cho provenance, không đưa field này vào tính điểm/sắp xếp.
- Cache legacy chưa có poolOrigin được ghi CATALOG_FALLBACK/LEGACY_POOL_ORIGIN_UNKNOWN thay vì đoán. Batch mới khi ghi trending đóng dấu TRENDING; bootstrap giữ CATALOG_FALLBACK. TTL cache giữ nguyên.
- PDP item ngoài pool gốc là CONTEXT_AUGMENTATION, poolSource CATALOG_FALLBACK, fallbackReason CONTEXT_AUGMENTATION. Các item pool vẫn giữ nguồn thực tế. Không coi mọi item thuộc response legacy personalized là item cá nhân hóa.
- Guest/Admin (kể cả cùng có ROLE_CUSTOMER) không được cấp telemetryToken. Customer JWT và User-owned read port kiểm tra ACTIVE + CUSTOMER, không ADMIN; ingestion kiểm tra lại audience. Không nhận userId/nguồn/vị trí khai báo từ client làm dữ liệu authoritative.

Token định dạng base64url(JSON claims).base64url(HMAC-SHA256), version 1, TTL **15 phút**. Claims ràng buộc userId, responseId, renderId, productId, poolSource, fallbackReason, placement, position, itemOrigin, provenance và expiresAt. So chữ ký bằng MessageDigest.isEqual; token sai/hết hạn hoặc đổi user/render/product → `400 TELEMETRY_TOKEN_INVALID`. Token có domain key riêng: SHA256(`recommendation-telemetry-v1:` + secret); cấu hình `APP_RECOMMENDATION_TELEMETRY_SECRET`, mặc định dùng secret JWT làm đầu vào domain derivation. Không dùng telemetry token thay access JWT.

RenderId cũng do server cấp và ký, client giữ nguyên cho vòng đời response/widget; không cho đổi renderId để replay token thành impression mới. Hook serving tái sử dụng in-flight promise trong StrictMode, rerender/token refresh cùng user không sinh render mới. Thay user/route/context tạo lần serving mới; token cũ không dùng chéo tài khoản.

## V22 và ingestion

V22 giữ V1–V21, không backfill recommendation_logs cũ. Bảng recommendation_telemetry gồm UUID id/response/render/user/product, placement, pool_source/fallback_reason/item_origin/position, event_type IMPRESSION/CLICK, is_implicit, impression_id, provenance LIVE/TEST, occurred_at/created_at. Product ID giữ lịch sử khi catalog xóa; User FK cascade theo lifecycle tài khoản.

- UNIQUE(user_id,render_id,product_id,event_type), UNIQUE(impression_id) và composite FK `(impression_id,user_id,render_id,product_id)` về cùng khóa impression. Click SQL chỉ select parent event_type IMPRESSION.
- POST `/api/v1/recommendations/telemetry`: `{events:[{renderId,productId,token,eventType,implicit}]}`, 1–40 event, token max4096 ký tự. Trả ApiResponse `{accepted:n}` là số event hợp lệ đã xử lý, **không phải số dòng insert mới** khi retry.
- Bắt buộc access JWT Customer; anonymous401, Admin/noncustomer403 TELEMETRY_CUSTOMER_ONLY. JWT/user status/securityVersion vẫn qua security filter hiện hành.
- Redis Lua rate limit riêng: **60 batch/phút/user**, TTL60s; quá hạn429 TELEMETRY_RATE_LIMITED. Redis lỗi/null →503 TELEMETRY_UNAVAILABLE (fail closed cho telemetry). Không ảnh hưởng luồng navigation/commerce vì client gửi best effort và không await.
- Một transaction cho batch, sort renderId/productId rồi IMPRESSION trước CLICK để khóa nhất quán. INSERT ON CONFLICT DO NOTHING; retry/parallel giữ một record cho mỗi unique key.
- Fast-click implicit=true upsert impression + click atomic. Click explicit không có impression →409 TELEMETRY_IMPRESSION_REQUIRED. Batch có token/event sai rollback toàn bộ; không trả success một phần.
- occurred_at dùng Clock server khi tiếp nhận, không tin timestamp client. created_at là timestamp DB. Không ghi user_events, không publish behavioral event, không trigger freshness/recompute từ telemetry.

Provenance do cấu hình **server** `APP_RECOMMENDATION_TELEMETRY_PROVENANCE=LIVE|TEST` (mặc định LIVE), được ký vào token. Metrics chỉ đọc LIVE; client không chọn provenance. Automation cần server/database riêng hoặc cấu hình TEST; harness nghiệm thu dùng LIVE trên database cô lập để kiểm tra đúng pipeline. Không gửi fixture vào server production LIVE.

## Viewport và vận chuyển

`useRecommendationTelemetry` chỉ theo dõi card đã hydrate, có primary image complete và naturalWidth>0. Không theo dõi skeleton/ảnh lỗi/ảnh đang tải. Chờ reveal opacity hoàn tất để tránh đếm card chưa nhìn thấy.

IntersectionObserver threshold 0/0.5/1; tỷ lệ >=0.5 liên tục 1000ms khi document.hidden=false. Ra viewport, ẩn tab, unmount hoặc thay response/identity thì reset/cancel timer. Visibility/load/transitionend được kiểm tra lại; không cộng dồn thời gian của nhiều lần đi qua viewport.

Navigation link trong card (chuột trái/giữa, keyboard click) được tracking; nút Thêm nhanh không là recommendation click. Click trước đủ dwell gắn implicit=true; sau impression đã qualify thì false. Mỗi product/render chỉ emit một impression và một click. Server mới là lớp chống trùng cuối cùng.

Batch debounce250ms/max40, flush khi pagehide/ẩn tab/unmount, fetch keepalive + Authorization. Kiểm tra user/roles hiện tại trước gửi/retry; đổi user/logout bỏ queue cũ. Không gọi auth refresh hoặc chặn điều hướng. Lỗi transient/409 retry một lần sau800ms với nguyên payload/key; lỗi4xx khác bỏ. Queue nằm trong RAM, không lưu localStorage.

## Metrics và coverage

ROLE_ADMIN: GET `/api/v1/admin/recommendation-metrics/{overview,series,products,coverage}`.

Overview/series/products nhận range today/7days/30days(default)/custom, from/to ISO inclusive VN (Asia/Ho_Chi_Minh), tối đa366 ngày; asOf optional; placement HOME/PDP và poolSource optional. minImpressions integer1..1.000.000, mặc định20, chỉ ảnh hưởng bảng Top (tối đa20 sản phẩm). Invalid filter →400 METRICS_INVALID_RANGE.

- Cohort = LIVE IMPRESSION có occurred_at trong `[fromInclusive,toExclusive)` và <=asOf. Clicked impression = EXISTS CLICK trỏ parent và occurred_at<=asOf, kể cả click phát sinh sau ngày impression.
- CTR = clickedImpressions/impressions×100, không trung bình các tỷ lệ; mẫu0 →null/UI“—”, có impression nhưng0click →0%. Unique parent và EXISTS bảo đảm CTR<=100%, không dùng clamp che lỗi.
- Visible-personalized ratio = distinct renderId có >=1 impression PERSONALIZED / distinct renderId có >=1 impression. Cùng date/source filters; không phải số mọi serving HTTP request.
- Series theo ngày VN, ngày trống trả impressions0/clicked0/ctrnull; breakdown placement/pool/fallbackReason/itemOrigin. Top giữ số mẫu và clicked cạnh CTR; không xếp từ nguồn user_events.
- SQL aggregation ở Recommendation module; không load raw logs/user/catalog toàn bảng vào RAM. Top lấy tên/slug Catalog hiện tại qua read port batch tối đa20; xóa product vẫn giữ ID và số đo, tên hiển thị không còn tồn tại.
- Overview trả window/timezone/asOf/metricVersion=exposure-cohort-v1 và measurementStartedAt = exposure LIVE đầu tiên. Frontend truyền đúng window/asOf cho series/products; không backfill exposure legacy. Nhiều HTTP request không phải cùng MVCC snapshot; click đến trễ hoặc backdated DB changes cần Refresh để đối chiếu.

Coverage **hiện tại**, độc lập date/source exposure: cùng User-owned view Customer ACTIVE, email verified, không ADMIN cho cả tử/mẫu. V22 thêm snapshot.schema_version: legacy default1; PreferenceSnapshotStore.upsert mới ghi2. Đúng schema2 và JSON category/brand object, price fields numeric, computedAt không tương lai mới tính covered. Hồ sơ0 tương tác vẫn là snapshot structurally valid, không khẳng định đủ tín hiệu cá nhân hóa. Không đổi thuật toán đọc profile legacy; muốn đưa profile legacy vào coverage thì recompute qua luồng hiện có.

Trả counts covered/eligible, coverage %, schemaVersion2, freshWithin24h, oldest/newestComputedAt và asOf của coverage. Coverage không đồng nghĩa độ mới hoặc mọi request đều personalized. KPI/widget ratio luôn có mẫu số giải thích; Top min20 có thể rỗng khi chưa đủ mẫu.

## Giới hạn

Đây là đo lường quan sát, không A/B/causal uplift và chưa có purchase attribution. Token chứng minh server đã serve metadata, không chứng minh browser/client trung thực hay người thật đã xem. Ngắt mạng, chặn analytics, đóng browser gấp, token quá15phút, JWT hết hạn hoặc restart làm mất queue có thể mất log; không cam kết exactly-once delivery. Nếu event tới server trễ qua ngày thì ghi theo giờ nhận. Best effort + unique keys chống trùng ở DB, không biến telemetry thành tác vụ commerce bắt buộc.

V22 được nghiệm thu trên DB cô lập; không tự reset/migrate dev/production. [Báo cáo, diff và bằng chứng](../progress/2026-10-21-phase-11e-recommendation-telemetry.md).

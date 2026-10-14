# Phase 10F — Bước 1: Chẩn đoán chất lượng gợi ý cho demo

Ngày: **2026-10-15**, Asia/Saigon. Branch: `feature/phase-10-recommendation`.
Baseline code: `9ddb77d`. Source of truth: [Spec 09](../architecture/09-two-tier-recommendation-engine.md), không sửa.

**Trạng thái: chỉ chẩn đoán; dừng trước Bước 2.** Không thay source code, tham số, schema, sản phẩm, tài khoản, event, snapshot hoặc cache. File báo cáo này là thay đổi tài liệu duy nhất. Commit riêng tài liệu theo yêu cầu; không push.

## 1. Phương pháp và giới hạn bằng chứng

- PostgreSQL dev thật: `fashion_ecommerce_db` trong `fashion_ecommerce_postgres`. Truy vấn trong `BEGIN READ ONLY`; chỉ SELECT.
- Redis dev DB0: chỉ SCAN theo prefix, GET và TTL; không SET/DEL/recompute. SCAN ở đây là thao tác audit ngoài serving, không thêm SCAN vào script ứng dụng.
- Không gọi login, Event API, Admin recompute hoặc serving GET: các endpoint có thể ghi token, event, snapshot/cache hoặc enqueue worker. Không khởi động Spring vì runner/scheduler có thể phát sinh ghi.
- Preflight không thấy listener backend ở 8080/48080. Vì vậy **không có bằng chứng response HTTP live** trong bước này.
- Cutoff dùng cho phân tích DB: `2026-10-14T17:20:08.164674Z` = **00:20:08 ngày 15/10/2026** giờ Việt Nam.
- Cache trending đọc khi còn TTL **282 giây** (preflight trước đó 311 giây); `computedAt=2026-10-14T17:09:53.299149Z`. Bảng “trạng thái phục vụ” dưới đây tái dựng từ **đúng CandidateRecord đã đọc**, không thay baseScore bằng điểm tính lại.
- Không có session Redis tại lúc đọc; không truyền session/PDP exclusion trong phép đo baseline. Vì vậy finalScore=baseScore.
- Trong quá trình audit, trending tự hết hạn; lần kiểm tra cuối TTL=-2, không còn `rec:*`/`sess:*`. Đây là expiry tự nhiên, không phải cleanup của agent. Các bảng cache là **ảnh chụp tại thời điểm đọc**, không cam kết cache vẫn tồn tại khi đọc báo cáo.
- “Batch đối chứng” là tính toán thuần trong bộ nhớ từ event/catalog thật, **không gọi computeSnapshot/upsert/recompute**. Không được gọi các pool này là cache personalized đã tồn tại.
- Mean/rating được kiểm tra bằng **hàm Java HybridScoring thật** trong JShell. Top-12 greedy được đối chiếu bằng **OnlineRanking thật** với cùng pool: `profile0=true size=146`, `profile1=true size=149`, `profile2=true size=150`. Không mock kết quả hay đổi penalty.
- SQL đối chiếu phân phối category/brand/popularity/rating, dùng stddev_pop và percentile_cont; báo cáo làm tròn 6 số thập phân. Code Java dùng double/Duration milliseconds, SQL dùng numeric/epoch; chênh lệch rất nhỏ ở chữ số sau cùng không làm khác kết luận.
- Không có DB write nên không cần tạo backup để chạy bước này. Quy tắc backup trước mọi fixture write ở Bước 3/6 vẫn bắt buộc.

## 2. (a) Dữ liệu thực tế

| Hạng mục | Số lượng |
|---|---:|
| user_events | 6 |
| user_preference_snapshots | 0 |
| recommendation_logs | 0 |
| User có snapshot hợp lệ | 0 |
| Tài khoản | 2, đều ACTIVE và đã verified |
| PURCHASE | 5; 2 user; 4 product phân biệt; cả 5 có backfilled=true |
| VIEW_PRODUCT | 1, guest |
| ADD_TO_CART / ADD_TO_WISHLIST / REVIEW event | 0 / 0 / 0 |
| Event có metadata.synthetic=true | 0 |
| Reviews nội bộ | 1 |
| Tổng products.review_count | 3124, không đồng nghĩa 3124 review nội bộ |
| Products ACTIVE / có tồn kho khả dụng | 300 / 300 |
| Category bảng / category gắn sản phẩm | 18 / 12 |
| Category cha / con | 6 / 12; mỗi category sản phẩm có 25 món |
| Brand bảng / brand gắn sản phẩm | 65 / 65 |
| Product style trống | 300/300 |
| created_at phân biệt | 1; tất cả 2026-10-04T07:41:37.836162Z |
| Product review_count=0 / avg_rating=0 | 198 / 198 |

Bối cảnh “12 category, 66 brand” cần chỉnh theo DB: 12 category là các nhóm có sản phẩm, tổng bảng có 18; hiện chỉ có 65 brand, không phải 66. Không phát hiện product thiếu category/brand hoặc FK invalid; Catalog read query trả đủ 300 sản phẩm.

Raw avg_rating trên catalog: mean=1.600000, std=2.246182. Sau Bayesian prior, rating signal không còn phân tán như raw rating (xem §5).

Profile đo được, không công bố email/password/token:

| Nhãn | userId | Vai trò | Lịch sử |
|---|---|---|---|
| H — customer có lịch sử | `b14a307c-ba12-4f78-83e6-a24367ceed95` | ROLE_CUSTOMER | 4 PURCHASE; 2 category, 3 brand |
| H2 — tài khoản đối chứng sẵn có | `edf8947f-65c1-45eb-be25-96fccc6d81b7` | ROLE_ADMIN + ROLE_CUSTOMER | 1 PURCHASE; 1 category, 1 brand |
| C0 — customer không lịch sử | **Không có trong DB** | Không tạo ở bước này | Chỉ tính control rỗng trong bộ nhớ, không gán cho tài khoản thật |

H và H2 đều thiên về Áo thun nam/MRM Manlywear. Hai account sẵn có **không phải hai persona có sở thích đối lập**. Không sử dụng tài khoản này để seed/tuning ở bước sau.

## 3. (b) Tracking UI chưa được nối

`rg -n 'recordEvent\\(' frontend/src` chỉ tìm thấy khai báo helper và test, **không có caller production UI**.

| Event cần nối | Vị trí chính xác | Điều kiện đúng khi triển khai Bước 2 |
|---|---|---|
| VIEW_PRODUCT ở PDP | frontend/src/pages/ProductDetailPage.tsx:305–309, effect load catalogApi.detail(slug) | Sau load thành công, lấy product.id thật; tránh StrictMode/request stale/route cũ phát trùng |
| ADD_TO_CART ở PDP | frontend/src/pages/ProductDetailPage.tsx:384–391 | Sau cartApi.add thành công hoặc guest addGuestCartItem thành công; truyền variantId; không log khi add thất bại |
| ADD_TO_CART quick-add | frontend/src/components/ProductCard.tsx:73–80 | Sau add thành công, dùng variant đã resolve; áp dụng cho Home/Catalog/Recommendation qua card dùng chung |
| ADD_TO_WISHLIST ở PDP | frontend/src/pages/ProductDetailPage.tsx:414–415 | Chỉ nhánh thêm thành công; không phát khi remove hoặc bị yêu cầu login |
| Helper/session | frontend/src/api/events.ts:12; frontend/src/api/client.ts:156–161 | Tái dùng best-effort helper, JWT/X-Session-Id hiện có; không mở contract commerce |

WishlistPage hiện chỉ có nhánh xóa, không phải điểm thêm cần nối (frontend/src/pages/WishlistPage.tsx:51).
Đăng nhập và rotation có session infrastructure nhưng **session UUID có mặt không đồng nghĩa có session event**.

Thêm một giới hạn UX hiện có: `frontend/src/hooks/useRecommendations.ts:9–21` fetch khi mount/exclusion/enabled đổi, không subscribe event, không tự refresh sau thao tác. Khi demo “ngay”, cần phân biệt:
- Engine tính online ở **request tiếp theo**.
- Widget đang mount không tự gọi request mới; reload/remount sẽ lấy thứ tự mới.
Không biến điều này thành polling hoặc sửa code trong bước chẩn đoán.

## 4. (c) Top-12 từ trạng thái cache đã chụp

Tất cả các bảng trong §4 có **source=trending**, không phải personalized. User cache không tồn tại và snapshot=0; serving đi fallback (`RecommendationServingService.java:39–48`).

### Guest G

| # | productId | Category | Brand | Giá (VND) | baseScore | finalScore |
|---|---|---|---|---:|---:|---:|
| 1 | `3f44039a-33a3-4175-9f5e-298e99d97a49` | Áo thun nam | MRM Manlywear | 349000 | 1.00000000 | 1.00000000 |
| 2 | `47248cb4-5cc4-40dd-8ef2-910bf8d955b7` | Áo sơ mi nam | UNIGREEN | 159000 | 0.75699585 | 0.75699585 |
| 3 | `4c90a93b-5787-45d4-ad71-6e07fd67f1d4` | Áo thun nam | Novelty | 249000 | 0.75382837 | 0.75382837 |
| 4 | `1caf3023-a56b-469d-90eb-71efc9690ef3` | Áo thun nam | MRM Manlywear | 379000 | 0.75374155 | 0.75374155 |
| 5 | `11edc3d0-098c-481a-a120-06074a984aac` | Áo thun nam | MRM Manlywear | 189000 | 0.27418739 | 0.27418739 |
| 6 | `03f9b0ae-78bb-41de-a0c4-e351dd4f3d31` | Giày thể thao nam | DINCOX | 650000 | 0.00000000 | 0.00000000 |
| 7 | `0498103c-42d5-4d3e-902b-da21c0264646` | Chân váy | FTAKY | 139000 | 0.00000000 | 0.00000000 |
| 8 | `0653dd62-5f76-4dbc-8962-a68d2a015a43` | Quần nữ | AIN Closet | 260000 | 0.00000000 | 0.00000000 |
| 9 | `071807e1-e1bd-473e-b400-b0c8c1e2902b` | Áo thun nữ | WEINS | 250000 | 0.00000000 | 0.00000000 |
| 10 | `0741112d-ed57-4a01-b002-9c372a46e68d` | Áo thun nữ | MMLG | 1080000 | 0.00000000 | 0.00000000 |
| 11 | `08f1cb31-6371-45f9-9308-f982ded9dcf6` | Áo sơ mi nam | ĐŨI VIỆT | 350000 | 0.00000000 | 0.00000000 |
| 12 | `096d689a-0b37-4708-96a6-bea1d69e7aa6` | Quần jeans nam | Leman | 549000 | 0.00000000 | 0.00000000 |

### Customer H (4 PURCHASE)

| # | productId | Category | Brand | Giá (VND) | baseScore | finalScore |
|---|---|---|---|---:|---:|---:|
| 1 | `11edc3d0-098c-481a-a120-06074a984aac` | Áo thun nam | MRM Manlywear | 189000 | 0.27418739 | 0.27418739 |
| 2 | `03f9b0ae-78bb-41de-a0c4-e351dd4f3d31` | Giày thể thao nam | DINCOX | 650000 | 0.00000000 | 0.00000000 |
| 3 | `0498103c-42d5-4d3e-902b-da21c0264646` | Chân váy | FTAKY | 139000 | 0.00000000 | 0.00000000 |
| 4 | `0653dd62-5f76-4dbc-8962-a68d2a015a43` | Quần nữ | AIN Closet | 260000 | 0.00000000 | 0.00000000 |
| 5 | `071807e1-e1bd-473e-b400-b0c8c1e2902b` | Áo thun nữ | WEINS | 250000 | 0.00000000 | 0.00000000 |
| 6 | `0741112d-ed57-4a01-b002-9c372a46e68d` | Áo thun nữ | MMLG | 1080000 | 0.00000000 | 0.00000000 |
| 7 | `08f1cb31-6371-45f9-9308-f982ded9dcf6` | Áo sơ mi nam | ĐŨI VIỆT | 350000 | 0.00000000 | 0.00000000 |
| 8 | `096d689a-0b37-4708-96a6-bea1d69e7aa6` | Quần jeans nam | Leman | 549000 | 0.00000000 | 0.00000000 |
| 9 | `099897a4-35d7-4ca3-99b8-0d1eb27a3275` | Giày sandals nữ | BIGGBEN | 379000 | 0.00000000 | 0.00000000 |
| 10 | `0b6e9a7f-f113-478c-a8b7-a33c60e4d390` | Quần jeans nam | Ninomaxx | 599000 | 0.00000000 | 0.00000000 |
| 11 | `0ba7337a-61c1-4c26-a7fd-d7943a29fe7b` | Áo thun nam | MRM Manlywear | 235000 | 0.00000000 | 0.00000000 |
| 12 | `0bc55448-4c7e-4789-8895-1d7fa8d5f886` | Quần jeans nam | Leman | 549000 | 0.00000000 | 0.00000000 |

Khác biệt với guest là **hard filter đã mua**, không phải mô hình sở thích đã được phục vụ. H chỉ còn 1/12 item điểm dương; 11/12 item còn lại bằng 0.

### Customer không lịch sử C0

Không có account thật đáp ứng yêu cầu nên **không thể đo live profile thứ ba** trong chế độ chỉ đọc.
Control trong bộ nhớ “không history/snapshot/purchased/session” dùng đúng pool trending: toàn bộ 12 dòng productId/category/brand/giá/baseScore/finalScore **giống bảng Guest G**, cùng thứ tự, source=trending; overlap=12/12. Đây là dự đoán từ serving contract, không giả nhận đã đăng nhập một user không tồn tại.

Đối chứng H2 đang có thật: top-12 theo ID =
`47248cb4-5cc4-40dd-8ef2-910bf8d955b7`, `4c90a93b-5787-45d4-ad71-6e07fd67f1d4`, `1caf3023-a56b-469d-90eb-71efc9690ef3`, `11edc3d0-098c-481a-a120-06074a984aac`, `03f9b0ae-78bb-41de-a0c4-e351dd4f3d31`, `0498103c-42d5-4d3e-902b-da21c0264646`, `0653dd62-5f76-4dbc-8962-a68d2a015a43`, `071807e1-e1bd-473e-b400-b0c8c1e2902b`, `0741112d-ed57-4a01-b002-9c372a46e68d`, `08f1cb31-6371-45f9-9308-f982ded9dcf6`, `096d689a-0b37-4708-96a6-bea1d69e7aa6`, `099897a4-35d7-4ca3-99b8-0d1eb27a3275`.
Được dùng để đo overlap user thật; không gọi H2 là “không lịch sử”.

## 5. (d) Phân phối năm signal trên toàn catalog

**N=300 cho mọi hàng.** Do không có snapshot/cache personalized hiện tại, category/brand/interaction dưới đây là kết quả full-recompute **đối chứng trong bộ nhớ** từ history hiện có; không phải decomposition của trending cache. Trending không chạy tổng hybrid năm yếu tố.

### H — 4 PURCHASE

| Signal | Min | Max | Std (population) | P05 | P25 | P50 | P75 | P95 | Số bằng 0 |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| category | 0.000000 | 1.000000 | 0.283417 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 1.000000 | 250/300 |
| brand | 0.000000 | 1.000000 | 0.225722 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 0.502399 | 276/300 |
| interaction | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 300/300 |
| popularity | 0.000000 | 1.000000 | 0.095618 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 295/300 |
| rating | 0.794161 | 0.995435 | 0.018517 | 0.918464 | 0.942484 | 0.942484 | 0.942484 | 0.968047 | 0/300 |

### H2 — 1 PURCHASE

| Signal | Min | Max | Std (population) | P05 | P25 | P50 | P75 | P95 | Số bằng 0 |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| category | 0.000000 | 1.000000 | 0.276385 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 1.000000 | 275/300 |
| brand | 0.000000 | 1.000000 | 0.210924 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 286/300 |
| interaction | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 300/300 |
| popularity | 0.000000 | 1.000000 | 0.095618 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 295/300 |
| rating | 0.794161 | 0.995435 | 0.018517 | 0.918464 | 0.942484 | 0.942484 | 0.942484 | 0.968047 | 0/300 |

### C0 — control không lịch sử, không tạo user

| Signal | Min | Max | Std (population) | P05 | P25 | P50 | P75 | P95 | Số bằng 0 |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| category | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 300/300 |
| brand | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 300/300 |
| interaction | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 300/300 |
| rating | 0.794161 | 0.995435 | 0.018517 | 0.918464 | 0.942484 | 0.942484 | 0.942484 | 0.968047 | 0/300 |
| popularity | 0.000000 | 1.000000 | 0.095618 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 0.000000 | 295/300 |

Diễn giải:

1. **Interaction bằng 0 trên 300/300 món cho cả H/H2**, vì mọi event cá nhân đều PURCHASE; sản phẩm đã mua không thuộc ImaxEligible. Không có VIEW/CART/WISHLIST/REVIEW cá nhân trên sản phẩm chưa mua. Đây là dữ liệu thiếu, không phải lỗi normalization.
2. **Popularity bằng 0 trên 295/300 món (98,33%)**. P05/P25/P50/P75/P95 đều 0; chỉ 5 product có global event. Std=0,095618 không có nghĩa toàn catalog có độ phân biệt tốt.
3. **Rating gần hằng số**: catalog weighted mean C=4.712420, prior score=0.942484. 198/300 sản phẩm (66%) nhận đúng prior; P25=P50=P75=0,942484, std=0,018517. Term rating có std khoảng **0,002778** sau trọng số 0,15. Bayesian đang làm đúng chức năng shrinkage; không kết luận “rating sai”.
4. Category/brand của H vẫn có độ phân tán (std 0,283417/0,225722), đủ khả năng tạo cá nhân hóa **nếu được tính và phục vụ**, nhưng phần lớn món ngoài sở thích bằng 0.
5. Price H: observations=4, P25=228450, P75=302850, center=262750; H2 có 1 observation nên multiplier=1,0. Dữ liệu VIEW guest không tạo price preference (PreferenceComputationService.java:39–46,68).
6. Style trống và created_at đồng nhất **không phải nguyên nhân trực tiếp của core năm yếu tố**: style không nằm trong score/sim hiện tại, novelty chưa bật. Không viện lý do này để thêm yếu tố thứ sáu.

## 6. (e) Pool, coverage và overlap

| Trạng thái | Pool trước filter | Category / brand pool | Sau purchased/stock/ACTIVE | Category / brand top-12 | Item điểm dương trong top-12 |
|---|---:|---|---:|---|---:|
| G: trending thật đã đọc | 150 | 12 / 46 | 150 | 7 / 10 | 5 |
| H: fallback trending | cùng pool 150 | 12 / 46 | 146 | 8 / 10 | 1 |
| H2: fallback trending | cùng pool 150 | 12 / 46 | 149 | 8 / 11 | 4 |
| C0: control fallback | cùng pool 150 | 12 / 46 | 150 | 7 / 10 | 5 |
| H: batch đối chứng, không ghi cache | 150 | 11 / 46 | 146 | 2 / 5 | 12 |
| H2: batch đối chứng, không ghi cache | 150 | 12 / 47 | 149 | 1 / 2 | 12 |

Cache thực chỉ có `rec:trending`: **145/150 item có baseScore=0 (96,67%)**.
Pool vẫn chứa 12 category, vì zero-score được lấp theo productId; coverage này không chứng minh relevance.
Tất cả 300 món có stock khả dụng, nên giảm pool trong bảng này chỉ do purchased, không do hết hàng.

| Cặp | Trùng top-12 | Tỷ lệ overlap (intersection / 12) |
|---|---:|---:|
| Guest / H | 8 | 66,67% |
| Guest / H2 | 11 | 91,67% |
| H / H2 | 9 | 75,00% |
| Guest / C0 control | 12 | 100,00% |
| H / C0 control | 8 | 66,67% |
| H2 / C0 control | 11 | 91,67% |
| H / H2 nếu full-recompute trong bộ nhớ | 7 | 58,33% |

Overlap không phải Precision@12, CTR hay độ chính xác; không có held-out dataset hợp lệ trong bước này.

Batch đối chứng H: pool bỏ category **Quần jeans nam**, nhưng top-12 gồm 11 Áo thun nam + 1 Áo sơ mi nam — 12/12 thuộc hai category đã có PURCHASE. H2 top-12 toàn Áo thun nam. Đây là phản ứng phù hợp dữ liệu hiện có, nhưng không tạo được demo hai sở thích khác hoàn toàn.

### Top-12 H nếu compute batch (không ghi DB/Redis)

| # | productId | Category | Brand | Giá (VND) | baseScore | finalScore |
|---|---|---|---|---:|---:|---:|
| 1 | `fe555506-55bb-4bd3-816c-74cdc84bfd12` | Áo thun nam | MRM Manlywear | 275000 | 0.77827452 | 0.77827452 |
| 2 | `f84b73d5-917e-48cf-b9c1-07fdccbb1403` | Áo thun nam | MRM Manlywear | 285000 | 0.77270672 | 0.77270672 |
| 3 | `fbb5a8c1-ce30-4225-b542-e093f8987bd2` | Áo thun nam | MRM Manlywear | 249000 | 0.76920776 | 0.76920776 |
| 4 | `0ba7337a-61c1-4c26-a7fd-d7943a29fe7b` | Áo thun nam | MRM Manlywear | 235000 | 0.76567783 | 0.76567783 |
| 5 | `e9c3ec9f-e7bd-430e-8c39-592ec7959027` | Áo thun nam | Novelty | 149000 | 0.54092151 | 0.54092151 |
| 6 | `11edc3d0-098c-481a-a120-06074a984aac` | Áo thun nam | MRM Manlywear | 189000 | 0.68249966 | 0.68249966 |
| 7 | `ada5edad-d027-477e-9ed3-4c4cbd758706` | Áo thun nam | Freeman | 245100 | 0.50294904 | 0.50294904 |
| 8 | `b2b43b93-2745-49f4-b23d-ba6729e1d242` | Áo thun nam | MRM Manlywear | 155000 | 0.64393297 | 0.64393297 |
| 9 | `7cabd755-059e-40a9-86cc-98d8faf3f2dd` | Áo thun nam | MRM Manlywear | 355000 | 0.64137260 | 0.64137260 |
| 10 | `21e93925-5f71-437b-9ae2-2d2d9c23ce1f` | Áo sơ mi nam | UNIGREEN | 169000 | 0.34248358 | 0.34248358 |
| 11 | `ef83d5c7-01ce-47fa-bfe9-8e5d5eb70d40` | Áo thun nam | MRM Manlywear | 129000 | 0.51945223 | 0.51945223 |
| 12 | `d5a45e26-50c2-4906-8165-17efe9357b7b` | Áo thun nam | US ARMY | 199000 | 0.44834088 | 0.44834088 |

## 7. (f) Diversity — cùng candidate, chỉ bật/tắt penalty trong phép đo

Đối chứng không penalty = sort finalScore DESC, productId ASC; có penalty = chạy OnlineRanking.diversify hiện có.
Hard filter và session input giữ nguyên. FinalScore trong các bảng là **điểm trước penalty**, không phải adjusted score.

| Pool/profile | Category trước → sau | Brand trước → sau | Vị trí top-12 đổi | Item giữ chung trước/sau |
|---|---|---|---:|---:|
| Trending G | 7 → 7 | 10 → 10 | 0/12 | 12/12 |
| Trending H | 8 → 8 | 10 → 10 | 0/12 | 12/12 |
| Trending H2 | 8 → 8 | 11 → 11 | 0/12 | 12/12 |
| H batch đối chứng | 1 → 2 | 2 → 5 | 8/12 | 9/12 |
| H2 batch đối chứng | 1 → 1 | 1 → 2 | 11/12 | 11/12 |

### H: bảng trước/sau theo vị trí

| # | Không penalty: productId | Score | Có penalty: productId | Score |
|---|---|---:|---|---:|
| 1 | `fe555506-55bb-4bd3-816c-74cdc84bfd12` | 0.77827452 | `fe555506-55bb-4bd3-816c-74cdc84bfd12` | 0.77827452 |
| 2 | `f84b73d5-917e-48cf-b9c1-07fdccbb1403` | 0.77270672 | `f84b73d5-917e-48cf-b9c1-07fdccbb1403` | 0.77270672 |
| 3 | `fbb5a8c1-ce30-4225-b542-e093f8987bd2` | 0.76920776 | `fbb5a8c1-ce30-4225-b542-e093f8987bd2` | 0.76920776 |
| 4 | `0ba7337a-61c1-4c26-a7fd-d7943a29fe7b` | 0.76567783 | `0ba7337a-61c1-4c26-a7fd-d7943a29fe7b` | 0.76567783 |
| 5 | `11edc3d0-098c-481a-a120-06074a984aac` | 0.68249966 | `e9c3ec9f-e7bd-430e-8c39-592ec7959027` | 0.54092151 |
| 6 | `b2b43b93-2745-49f4-b23d-ba6729e1d242` | 0.64393297 | `11edc3d0-098c-481a-a120-06074a984aac` | 0.68249966 |
| 7 | `7cabd755-059e-40a9-86cc-98d8faf3f2dd` | 0.64137260 | `ada5edad-d027-477e-9ed3-4c4cbd758706` | 0.50294904 |
| 8 | `e9c3ec9f-e7bd-430e-8c39-592ec7959027` | 0.54092151 | `b2b43b93-2745-49f4-b23d-ba6729e1d242` | 0.64393297 |
| 9 | `ef83d5c7-01ce-47fa-bfe9-8e5d5eb70d40` | 0.51945223 | `7cabd755-059e-40a9-86cc-98d8faf3f2dd` | 0.64137260 |
| 10 | `0cc482fe-db43-484d-a243-0edf44ca28db` | 0.51686276 | `21e93925-5f71-437b-9ae2-2d2d9c23ce1f` | 0.34248358 |
| 11 | `b5c9c435-a5e1-4e5e-8e6a-e9e16670e026` | 0.51309808 | `ef83d5c7-01ce-47fa-bfe9-8e5d5eb70d40` | 0.51945223 |
| 12 | `ac609e3a-defc-44c1-b2ed-52379f4b3bae` | 0.51281447 | `d5a45e26-50c2-4906-8165-17efe9357b7b` | 0.44834088 |

Trên trending G, tại vị trí 5 product `11edc3d0-098c-481a-a120-06074a984aac` vi phạm cả category và brand:
adjusted=0,27418739×0,75×0,75=**0,154230406875**, vẫn thắng mọi món còn lại có điểm 0.
Các item 0 sau đó vẫn 0 sau penalty. Vì thế bật/tắt diversity không đổi thứ tự là hệ quả toán học, không chứng minh greedy bị bỏ qua.

Trên H2 batch, penalty đưa một brand khác vào nhưng không kéo category khác lên top-12; **phạt mềm không bảo đảm quota category**. Chưa có bằng chứng đủ để đổi cường độ penalty.

## 8. (g) Nguyên nhân gốc, xếp theo tác động quan sát được

Xếp hạng định tính; không tự gán phần trăm “đóng góp nguyên nhân” khi chưa có causal ablation.

| Ưu tiên | Nguyên nhân | Bằng chứng | Hệ quả demo |
|---|---|---|---|
| 1 | Không có snapshot/candidate cá nhân ở dev | snapshot=0; user rec key=0; serving chỉ enqueue user miss nếu snapshot đã tồn tại | Danh sách đang đọc đều trending; khác user chủ yếu do purchased filter |
| 2 | UI không ghi behavioral event | Caller production recordEvent=0; CART/WISHLIST/user VIEW=0; Redis session=0 | Click/xem/thêm giỏ không tạo input cho session intent |
| 3 | Trending sparse, zero-score mass | 5/300 món có popularity; 145/150 candidate bằng 0; H top-12 có 11 món bằng 0 | Base×boost vẫn 0; thứ tự đuôi bị tie-break UUID, không phản ánh ý định |
| 4 | Profile thật thiếu và cùng sở thích | H có 4 PURCHASE, H2 có 1; đều Áo thun nam/MRM; không có user không history | Không thể nghiệm thu demo persona đối lập trên tài khoản sẵn có |
| 5 | Rating signal ít phân biệt | 198 món nhận prior; std=0,018517 | Không đủ tạo khác biệt giữa user; nguồn này vốn global |
| 6 | Widget không refetch trong mount | useRecommendations chỉ effect theo mount/exclusion/enabled | Có event mới cũng phải có request mới để nhìn thấy thay đổi |
| 7 | Pool/soft penalty hạn chế ở cấu hình hiện tại | Pool 150 nhưng positive mass nhỏ; diversity hoạt động ở batch đối chứng | Chưa chứng minh pool quá lớn hoặc penalty sai; không ưu tiên tuning |

Nguồn code:
- `backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/RecommendationServingService.java:39–48,74–76`: cache miss/snapshot gate và trending async miss.
- `backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/CandidateScoringService.java:20,39–52,60–67,75–82`: 150 pool, năm tín hiệu, fallback trending và uniform boost.
- `backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/HybridScoring.java:33–50,62–82,101–115,128–132`: Bayesian, interaction eligible, popularity và contribution.
- `backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service/OnlineRanking.java:17,21–42,45–73`: bounded session multiplier, adjusted và greedy.
- `backend/src/main/resources/application.yml:119–121`: scheduler mặc định false; .env dev không override. Không suy diễn scheduler runtime đã bật khi app không chạy.

### Hệ quả toán học cần lưu ý

- Base=0 ⇒ final=0 bất kể có session intent. Nối tracking đơn thuần chưa làm pool trending sparse tự hết điểm 0.
- Có session boost nhưng candidate không có trong pool thì không thể xuất hiện; chưa chạy fixture đổi ý định để lượng hóa coverage loss.
- `recentContextBoost` trong CandidateScoringService hiện nhân **cùng một hằng số** vào mọi personalized candidate. Với input/cache rebuild cố định, đổi 1,0 → 1,3 chỉ đổi scale, không đổi pool/thứ tự greedy. Không xem đó là nút tuning relevance có tác dụng độc lập.
- Giảm pool không tạo thêm event/signal dương và có thể làm session mất coverage. Chưa có lý do thực nghiệm để giảm 150.
- Percentile-rank popularity/rating sẽ đổi định nghĩa signal khóa trong §5.3/§5.4. Đề xuất đó hiện **không nằm trong phạm vi chỉ đổi tham số**; không làm nếu chưa có quyết định spec mới.
- Không sửa rating/sold/catalog theo persona, không sửa hằng số m=5, không bật novelty để che dữ liệu thiếu.

## 9. Lệnh đọc và cách tái lập phép đo

### Counts và tracking

```powershell
git rev-parse --short HEAD
rg -n 'recordEvent\(' frontend/src
docker exec fashion_ecommerce_postgres psql -U fashion_user -d fashion_ecommerce_db -Atc "BEGIN READ ONLY; SELECT count(*) FROM user_events; SELECT count(*) FROM user_preference_snapshots; SELECT count(*) FROM recommendation_logs; SELECT event_type,count(*) FROM user_events GROUP BY event_type; COMMIT;"
```

Redis: lấy password từ .env trong biến local (không in secret), dùng REDISCLI_AUTH; chỉ đọc:

```powershell
$diagnosticRedisPass=(Get-Content .env | Where-Object {$_ -match '^REDIS_PASSWORD='}) -replace '^REDIS_PASSWORD=',''
docker exec -e "REDISCLI_AUTH=$diagnosticRedisPass" fashion_ecommerce_redis redis-cli --scan --pattern 'rec:*'
docker exec -e "REDISCLI_AUTH=$diagnosticRedisPass" fashion_ecommerce_redis redis-cli GET rec:trending
docker exec -e "REDISCLI_AUTH=$diagnosticRedisPass" fashion_ecommerce_redis redis-cli TTL rec:trending
docker exec -e "REDISCLI_AUTH=$diagnosticRedisPass" fashion_ecommerce_redis redis-cli --scan --pattern 'sess:*'
```

TTL thay đổi theo thời gian; không gọi GET API để “tái lập cache” trong audit chỉ đọc.

### Phân phối signal

SQL bên dưới đã đối chiếu trên dữ liệu hiện có. Control UUID zero chỉ là hàng CTE, **không INSERT user**.
Với dữ liệu 6 event hiện tại chỉ có 1 VIEW nên daily-cap không loại gì; query này không thay thế production implementation khi thêm dataset có nhiều VIEW cùng ngày.

```sql
BEGIN READ ONLY;
WITH params AS (SELECT TIMESTAMPTZ '2026-10-14 17:20:08.164674+00' t),
e AS (SELECT ev.*,CASE event_type WHEN 'VIEW_PRODUCT' THEN 1 WHEN 'ADD_TO_CART' THEN 3 WHEN 'ADD_TO_WISHLIST' THEN 4 WHEN 'REVIEW' THEN 5 WHEN 'PURCHASE' THEN 6*least(greatest(coalesce((metadata->>'quantity')::int,1),1),3) END * exp(-0.01*greatest(0,extract(epoch FROM (t-created_at))/86400)) w FROM user_events ev CROSS JOIN params WHERE created_at<=t),
cat AS (SELECT user_id,category_id,sum(w) v,max(sum(w)) OVER(PARTITION BY user_id) mx FROM e WHERE user_id IS NOT NULL GROUP BY user_id,category_id),
brand AS (SELECT user_id,(metadata->>'brandId')::uuid brand_id,sum(w) v,max(sum(w)) OVER(PARTITION BY user_id) mx FROM e WHERE user_id IS NOT NULL GROUP BY user_id,metadata->>'brandId'),
bought AS (SELECT DISTINCT user_id,product_id FROM e WHERE event_type='PURCHASE'),
inter AS (SELECT user_id,product_id,sum(w) v,max(sum(w)) OVER(PARTITION BY user_id) mx FROM e WHERE user_id IS NOT NULL AND NOT EXISTS(SELECT 1 FROM bought b WHERE b.user_id=e.user_id AND b.product_id=e.product_id) GROUP BY user_id,product_id),
ratings AS (SELECT sum(avg_rating*review_count)/sum(review_count) mean FROM products WHERE review_count>0),
pop AS (SELECT product_id,sum(w) v FROM e GROUP BY product_id),
popmax AS (SELECT max(v) mx FROM pop),
u AS (SELECT id FROM users UNION ALL SELECT '00000000-0000-0000-0000-000000000000'::uuid),
signals AS (SELECT u.id uid,p.id,
coalesce(cat.v/nullif(cat.mx,0),0) category,
coalesce(brand.v/nullif(brand.mx,0),0) brand,
coalesce(inter.v/nullif(inter.mx,0),0) interaction,
coalesce(ln(1+pop.v)/ln(1+popmax.mx),0) popularity,
(CASE WHEN p.review_count=0 THEN ratings.mean ELSE (p.review_count::numeric*p.avg_rating+5*ratings.mean)/(p.review_count+5) END)/5 rating
FROM products p CROSS JOIN u CROSS JOIN ratings CROSS JOIN popmax
LEFT JOIN cat ON cat.user_id=u.id AND cat.category_id=p.category_id
LEFT JOIN brand ON brand.user_id=u.id AND brand.brand_id=p.brand_id
LEFT JOIN pop ON pop.product_id=p.id
LEFT JOIN inter ON inter.user_id=u.id AND inter.product_id=p.id)
SELECT uid,x.factor,count(*),round(min(x.s),6),round(max(x.s),6),round(stddev_pop(x.s),6),percentile_cont(ARRAY[0.05,0.25,0.5,0.75,0.95]) WITHIN GROUP(ORDER BY x.s) FROM signals s CROSS JOIN LATERAL(VALUES('category',s.category),('brand',s.brand),('interaction',s.interaction),('popularity',s.popularity),('rating',s.rating)) x(factor,s) GROUP BY uid,x.factor ORDER BY uid,x.factor;
COMMIT;
```

Cache trending đã hết hạn nên muốn tái dựng ảnh chụp bằng phép tính thuần phải dùng cutoff cache
`2026-10-14T17:09:53.299149Z`, tính weighted global popularity trên 6 event, log-normalize, round HALF_UP 8 chữ số,
sort baseScore DESC/productId ASC rồi lấy 150. Không dùng cutoff 00:20 của bảng phân phối để giả nhận các baseScore cache vẫn bit-identical.
Filter ACTIVE/stock/purchased giữ nguyên; no session nên final=base; gọi OnlineRanking.diversify trên **cùng pool** và so với sort không penalty.

JShell chạy với `--class-path backend/target/classes`, dùng ScoringProductSnapshot/CandidateRecord và hàm
HybridScoring/OnlineRanking thuần; không dựng Spring context, không nối datasource và không ghi file harness.
Kết quả xác minh Java:
```text
VERIFY mean=4.712419974391806
VERIFY rating n=300 C=4.712419974391806 min=0.7941613316261205 max=0.9954352376887587 std=0.01851733962474819
VERIFY profile0=true size=146
VERIFY profile1=true size=149
VERIFY profile2=true size=150
```

Không chạy backend/frontend regression hoặc browser write smoke trong Bước 1 vì không đổi code.
Không dùng gate 10E để tự nhận đã có Precision@12/Recall@12, chronological replay hoặc demo 5 màn của 10F.

## 10. Trạng thái và điểm dừng

| Yêu cầu | Trạng thái | Lý do |
|---|---|---|
| 1a — Counts/schema/profile snapshot | DONE | Truy vấn DB thật, snapshot hợp lệ=0 |
| 1b — Caller tracking | DONE | Liệt kê đúng PDP/quick-add/wishlist success branch |
| 1c — Ba profile live | PARTIAL | Cache thật đã chụp + serving reconstruction; không có HTTP live và không có customer không history; control được ghi rõ |
| 1d — Phân phối signal | DONE, đối chứng tính toán | N=300; SQL và Java xác minh, không giả nhận có snapshot/cache personalized |
| 1e — Pool/coverage/overlap | DONE tại thời điểm chụp | Cache 150/12/46; overlap/filter có số liệu; TTL sau đó tự hết |
| 1f — Diversity | DONE | Cùng candidate, có/không penalty; kiểm bằng OnlineRanking thật |
| 1g — Root cause/report | DONE | Xếp hạng có chứng cứ, không quy nhân quả quá dữ liệu |
| Bước 2 — Tracking thật | NOT STARTED | Dừng theo yêu cầu |
| Bước 3 — Persona synthetic | NOT STARTED | Không tạo user/event hoặc sửa tài khoản thật |
| Bước 4 — Replay/quality harness | NOT STARTED | Không giả nhận đối chứng ở đây là benchmark |
| Bước 5 — Ablation/tham số | NOT STARTED | Không sửa Spec 09/công thức/tham số |
| Bước 6 — Năm màn demo | NOT STARTED | Không đổi stock hoặc tạo PURCHASE trên dev |
| Báo cáo cuối demo-quality | NOT CREATED | Chưa có implementation/5 màn trước-sau để báo cáo |

Trước Bước 2/3, cần chốt cách đo phần 1c còn thiếu: tạo **DB demo có backup** và customer fixture không history,
không chỉnh hai account dev hiện có. Public Event API hiện chỉ cho client metadata source/variantId
(BehaviorEventService.java:32,115–135); gửi synthetic/seedRunId vào API này sẽ bị từ chối. Seeder phải ghi marker
qua luồng fixture có kiểm soát, không tự mở contract public/giả lập PURCHASE của khách thật.

Khuyến nghị: làm tracking → persona/demo DB riêng → snapshot/cache → đo lại, **chưa tuning**.
Lượt này không tạo backup/fixture/reset script, không sửa memory hoặc source, không push.

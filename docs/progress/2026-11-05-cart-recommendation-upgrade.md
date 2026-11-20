# Bàn giao nâng cấp giỏ hàng — 05/11/2026

Phạm vi: kế hoạch 04/11 đã được chủ dự án duyệt qua brief thực thi, gồm R1–R6. Nhánh `feature/cart-recommendation-upgrade`, base `80ebe2772c2e4fdec203be94aec69b601ddd27d9`. Thay đổi đang ở working tree để review; chưa commit/push/merge/deploy. File kế hoạch ngoài repo không bị sửa; [bản sao có chú thích phê duyệt](../plans/2026-11-04-cart-recommendation-upgrade.md).

## Kết quả và thiết kế đã chốt

Shared cart thay điều phối rời ở card/PDP/header/cart; giỏ khách v3 giữ dữ liệu v2. Có chọn biến thể và số lượng, popup xác nhận đúng lượng được chấp nhận, cập nhật giỏ/badge/tổng từ snapshot chung. Header vào /cart trực tiếp. Trang giỏ có banner đúng chữ và thứ tự đã duyệt, lịch sử xem, gợi ý theo giỏ cho cả Guest/Account, bán chạy riêng từ totalSold; không section phong cách, drawer/toast/flight hoặc thông báo tĩnh giỏ chưa giữ hàng.

Recommendation mới giữ five-factor/cache/legacy HOME/PDP; context có budget và exclusion toàn giỏ độc lập. Cards hydrate theo lô. History local/server đúng identity, không synthetic VIEW; telemetry mở rộng signed placements và suspend nền khi có modal. [Chi tiết hành vi và giới hạn](../requirements/10-cart-recommendation-upgrade.md), [ma trận F01–F21/R1–R6/11.1–11.4 và lệnh chạy](../testing/cart-recommendation-upgrade.md), [API](../api/01-current-api.md).

| Vùng | File chính |
|---|---|
| State và identity | frontend/src/cart/CartProvider.tsx, cart-context.ts; App.tsx; auth/AuthContext.tsx; api/client.ts; utils/guestCart.ts; LoginPage.tsx |
| UI dùng chung | CommerceDialog, CartDialogs, VariantSelector, QuantitySelector, ProductCard, ProductRail, StoreLayout; App.css |
| Cart/PDP và data | CartPage, ProductDetailPage, DeliveryScamWarningBanner; useCartRecommendations, useBestsellers, CartSuggestionSections; api/cartRecommendations.ts |
| Lịch sử frontend | utils/recentlyViewed.ts, useRecentlyViewed, RecentlyViewedSection, api/recentlyViewed.ts |
| Cart server | CartRepository/CartService, shared/read/CartContextReader |
| Catalog read ports | CatalogCardReader/ReadService, SalesRankingReader/ReadService, EventCatalogReader/ReadService, CartCatalogReader; CatalogCardsController, CartVariantMetadataController |
| Serving | CartRecommendationRequest/Controller/Service/Policy; BestsellerRequest/Controller/Service; RecommendationServingService.readCartPool |
| Telemetry | V24; TelemetryMetadata/Token/Presentation/MetricsService; useRecommendationTelemetry; AdminRecommendationsPage; events/BehaviorEventService source whitelist |
| History server | UserBehaviorReader, UserEventPersistenceService, RecentlyViewedService/Controller |
| Xóa file hết consumer | frontend/src/components/CartDrawer.tsx, frontend/src/utils/cartFeedback.ts; CSS riêng drawer/flight/toast |
| Test/harness | CartMutationPostgresIntegrationTest, CartRecommendationPolicyTest/ServiceTest, CartExperiencePostgresIntegrationTest, CartTelemetryMigrationTest; OrderCheckoutPostgresIntegrationTest; các test cart/history/request/telemetry frontend; scripts/cart-upgrade-*-smoke.cjs |

[Danh sách đầy đủ file thay đổi](2026-11-05-cart-recommendation-upgrade-files.txt) gồm cả file mới, sửa và xóa; không chỉ dựa vào git diff --stat vì chưa track file mới.

## API, migration và ownership

Năm mappings mới: POST recommendations/cart, recommendations/cart/bestsellers, products/cards, products/variants/metadata; GET users/me/recently-viewed. Tất cả dưới `/api/v1`. DTO/bounds/JWT/provenance tại [API](../api/01-current-api.md). CartContextReader do Cart sở hữu implementation, Catalog/Inventory/User cung cấp read contracts hiện có hoặc bổ sung owner adapter; không inject repository ngoại module vào Recommendation.

V24 chỉ mở rộng telemetry placement VARCHAR(32) và CHECK whitelist; không bảng history hoặc đổi sales counter. V1–V23 giữ nguyên. Flyway test nâng V23 có HOME/PDP rows sang V24 bảo toàn dữ liệu. DB dev được SELECT lại sau triển khai source: 23 migrations đều success, chưa có V24; không chạy DDL/seed/reset trên dev hoặc ghi .env. Khi triển khai môi trường thật về sau phải thực hiện quy trình backup/migration riêng; lượt này không deploy.

## Kiểm chứng mới

Frontend: 260 test/39 files pass, 0 fail. Có kiểm thử v2, cap9/10, storage lỗi, pending, stale GET, identity A→B→A, late refresh, accepted quantity/metadata, cart checkout guards, hook request/reconcile, local/server history và khôi phục identity chậm. Lượt xem chờ identity được lưu với timestamp ban đầu, không lọt vào Guest hoặc làm mất view mới hơn đã có trong account cache. CSS hover chỉ ẩn primary khi có ảnh phụ, tránh card một ảnh bị trống khi hover; quick-add hiện khi keyboard focus. Hai điều kiện CSS này được kiểm tra bằng Chrome, không viết test chỉ khẳng định tên class.

Backend full regression lúc 01:36:23 Asia/Saigon: **518 tests reported, 511 passed, 0 failure/error, 7 skipped, exit0**, thời gian4:58. [Tổng hợp từng suite và skip reason](evidence/cart-recommendation-upgrade/backend-full-verification.json) được lưu trước khi chạy targeted/browser để không trộn XML từ hai lượt. Sau full gate có bổ sung một test deterministic same-Guest-session đổi context giỏ; test này được xác minh trong lượt targeted/browser cuối, không cộng ngầm vào số518.

| Test skip trong full gate | Lý do và phạm vi |
|---|---|
| CatalogBrowserSmokeTest.completeCatalogWorkflowInChrome | opt-in catalog.browserSmoke chưa bật, browser Admin Catalog ngoài task |
| AdminSearchPostgresIntegrationTest.realChromeFindsProductsOrdersAndUsersViaRealBackend | opt-in adminSearch.browserSmoke chưa bật |
| AdminNotificationPostgresIntegrationTest.realChromeConsumesBackendSseAndRecoversMissedNotifications | opt-in notifications.browserSmoke chưa bật |
| ZaloPaySandboxSmokeTest (2 tests) | opt-in zalopay.sandbox.tests chưa bật; gateway thật ngoài gate, không dùng fixture thẻ |
| CartExperiencePostgresIntegrationTest.storefrontCartWorkflowInChromeWithRealPostgresRedisAndHttp | được chạy riêng với cart.browserSmoke=true, xem kết quả browser cuối |
| RecommendationComputeBenchmarkTest.measureWarmComputeTrendingAndActualBatchCompletion | opt-in rec.benchmark.enabled chưa bật; không tuyên bố benchmark production |

Lượt targeted/browser cuối lúc **01:40:37 Asia/Saigon:13 tests,0 failure/error/skip,exit0**, gồm9 tests CartExperience (bật browser) và4 tests CartRecommendationService (có same-session context). Frontend260/260, lint0/build0 trên source cuối; [tổng hợp cuối](evidence/cart-recommendation-upgrade/final-verification.json), [11 browser checks và số event](evidence/cart-recommendation-upgrade/browser-report.json). HOME/PDP regression nằm trong full suite; browser task này đo placements mới, không tuyên bố đã chạy lại browser HOME/PDP hay các browser Admin bị skip.

Baseline: frontend220 tests/lint pass. Backend ban đầu497 tests/1 error/6 skip; SensitiveRequestToStringTest bị stale compiled class và pass sau clean targeted không sửa source. Lượt full mới đầu tiên518 tests/1 error/7 skip gặp EOF khi test notification kết nối RabbitMQ fixture; chỉ sửa readiness test container chờ log “Server startup complete”, không thay ứng dụng notification. Full sau sửa đạt số liệu phía trên. Các lượt browser fail ở harness đã sửa fake second-tab origin/preflight parsing, chờ card bị remount khi reconcile response và chuyển tiếp reveal; không tính lượt fail là bằng chứng đạt.

Real browser dùng Chrome + Vite + Spring HTTP `/api` + PostgreSQL16/Redis Testcontainers; chỉ ảnh fixture được intercept, thêm một lỗi recommendation503 có chủ đích. Không gọi dev API/DB. Đã kiểm: PDP Trắng/M/2; card chọn Đen/S; v2 hydrate/login merge max/skipped; /cart đủ thứ tự/không trùng gợi ý-sales; add từ cart và tab khác; namespace logout/account B; mobile360/390; focus/scroll; popup cuộn ngang và overlay; signed CART/BESTSELLER click/impression gửi qua ingestion thật. Sau browser, DB assert reserved tổng bằng0, behavioral source mới tồn tại và BESTSELLER CLICK đã lưu.

UI fixture smoke riêng có desktop/mobile/empty/error/theme; đây là kiểm thử UI với API fixtures, không thay bằng chứng backend thật. Logs runtime đầy đủ ở backups/cart-recommendation-upgrade/ (gitignored); bản tổng hợp và ảnh chọn lọc bên dưới dùng dữ liệu kiểm thử không nhạy cảm. Không chạy gateway/payment sandbox vì ngoài gate task này.

| Ảnh | Nội dung |
|---|---|
| [PDP → xác nhận](evidence/cart-recommendation-upgrade/desktop-pdp-confirmation.png) | Trắng/M, lượng2, đơn giá120.000đ,4 card, ảnh một nguồn vẫn hiện khi hover |
| [Card → chọn → xác nhận](evidence/cart-recommendation-upgrade/desktop-card-confirmation.png) | Đen/S, ảnh biến thể đúng, một modal |
| [Desktop /cart](evidence/cart-recommendation-upgrade/desktop-cart-complete.png) | Banner, cart/tạm tính, history, recommendation, sales, footer đúng thứ tự |
| [Mobile360](evidence/cart-recommendation-upgrade/mobile-360-cart.png), [Mobile390](evidence/cart-recommendation-upgrade/mobile-390-cart.png) | Một cột, đầy đủ nội dung, không tràn document |
| [Popup mobile đã cuộn](evidence/cart-recommendation-upgrade/mobile-popup-overflow.png) | Rail ngang, footer hai CTA vẫn thấy, nội dung chính cuộn bên trong |
| [Catalog đối chiếu theme](evidence/cart-recommendation-upgrade/fixture-catalog-theme.png) | UI fixture smoke riêng: cùng font/nền/primary/viền/card với giỏ và popup; không phải bằng chứng API backend |

Ảnh dùng sản phẩm test và SVG áo để kiểm layout, không phải ảnh catalog production hay dữ liệu người mua thật. Đã mở kiểm tra ảnh popup desktop/mobile; so sánh theme với storefront và kiểm overflow bằng browser. Chưa chứng nhận toàn bộ độ tương phản/screen reader hoặc thiết bị iOS thật.

## R1–R6 và giới hạn còn lại

- R1: pessimistic write lock trên cart cha cho add/update/delete/merge; INSERT ON CONFLICT tránh double-create. Collection tải sau khi lấy lock; checkout path giữ nguyên. Race add đầu tiên, merge/add và cap10 có test PostgreSQL. Update quantity vẫn là giá trị tuyệt đối theo thứ tự transaction; không tự merge ý định chỉnh từ nhiều thiết bị. Guest localStorage có storage-event sync, không có transaction CAS giữa nhiều tab.
- R2: account quantityAdded=request được chấp nhận, metadata từ mutation response; guest actual quantity/cap. Client phát ADD_TO_CART một lần sau success; không replay POST khi 401/timeout. Mất response mạng chưa có idempotency server, cần reload để xác minh, không bảo đảm exactly-once.
- R3: context100, full guest exclusion1000; quá1000 trả400, không cắt. Account exclusions bao phủ toàn bộ giỏ, resolve chunk500. Response công khai contextLimited và counts; anchor nằm đầu.
- R4: tổng40 ứng viên chia đều category+brand groups, normalize sau union/dedup, cached score gốc giữ nguyên. Trên40 nhóm,40 nhóm đầu nhận query budget; mọi context vẫn rerank. Có deterministic tests cho phân bổ, normalize, interleave, anchor và dedup session.
- R5: local20/30ngày, server đọc toàn bộ events được giữ; chưa có prune job trong source. Server có thể đưa lại món >30ngày; dedup5phút khiến thứ tự đa thiết bị không hoàn toàn đồng thời với local. AuthController đã merge behavior khi login; cache transfer không replay events. Storage history best effort, storage cart báo lỗi.
- R6: reconcile dùng response/token mới, giữ impression đã ghi; mọi modal che nền suspend/reset dwell. Browser kiểm actual IntersectionObserver của overflow và background render mới khi tab khác thay giỏ. Customer-only; history không vào CTR.

totalSold vẫn là số catalog/seed phục vụ demo, chưa tính doanh số thuần website/hủy/hoàn. Không khẳng định recommendation làm tăng chuyển đổi/doanh thu. Chưa đánh giá người dùng thật, production load, Safari/iOS thật hoặc toàn bộ screen reader. Không đổi five-factor/OnlineRanking toàn cục, stock reserve/release/consume, order states hoặc ZaloPay.

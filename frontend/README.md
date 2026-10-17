# Frontend HCL Fashion

SPA React18/TypeScript5.6/Vite6.4, Router7, Tailwind4. Không còn template trắng.

## Chạy và cấu hình

Từ frontend: npm ci, npm run dev. envDir='..' đọc .env root. VITE_PORT mặc định5173, VITE_API_URL mặc định http://localhost:8080/api; không có dev proxy /api. Không commit secret vào biến VITE_* vì chúng công khai trong bundle. Google dùng client ID công khai, không đưa client secret lên frontend.

## Routes và state

App.tsx có public Home/catalog/PDP/cart/auth/payment-return; ProtectedRoute cho profile/address/password/wishlist/checkout/orders; AdminRoute cho catalog/inventory/coupons/orders/reviews. Không có dashboard analytics/Admin users/recompute UI hoặc notification center route.

Guest cart localStorage v2, merge qua request v1 sau login; server cart mới authoritative về giá/stock. Access token memory/sessionStorage, refresh localStorage; single-flight refresh và auth events. Session UUID localStorage xoay khi logout; recommendation identity key bỏ response cũ.

## Recommendation và tracking

Home dùng ranking thông thường; PDP truyền excludeProductId và contextProductId độc lập. Hook chỉ fetch theo key/mount, không polling hoặc tự refetch widget liên tục khi đang mount. Backend có cache-miss fallback, virtual VIEW và PDP blending1:2.

VIEW chỉ sau detail thành công, CART/WISHLIST chỉ nhánh thêm thành công. Event API best effort, không toast/throw/retry vô hạn khi429/5xx. PURCHASE/REVIEW do backend messages, không tự gửi từ browser.

## Kiểm chứng

npm run test; npm run lint; npm run build. Gate63 tests/lint/build ngày17/10 đã lưu [progress](../docs/progress/2026-10-16-rec-improvement.md). Happy DOM không tải Google GIS khác browser smoke thật; không dùng pass unit để khẳng định sandbox Google/ZaloPay đã chạy lại.

Nguồn chức năng/API và giới hạn: [hiện trạng](../docs/current-system.md), [API](../docs/api/01-current-api.md).

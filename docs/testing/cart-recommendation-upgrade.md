# Kiểm thử nâng cấp giỏ — 05/11/2026

[Hành vi as built](../requirements/10-cart-recommendation-upgrade.md), [kết quả chạy và ảnh](../progress/2026-11-05-cart-recommendation-upgrade.md). Các lệnh dưới đây cần dependencies đã cài, Docker cho PostgreSQL/Redis Testcontainers, Chrome và puppeteer-core sẵn trong workspace để chạy browser. Không dùng DB dev hoặc H2 thay concurrency PostgreSQL.

```powershell
# frontend
npm run test
npm run lint
npm run build

# backend
.\mvnw.cmd test '-Ddebug=false' '-Dlogging.level.root=WARN' '-Dlogging.level.org.springframework=WARN' '-Dlogging.level.com.conglapdev.fashionecommerce=WARN' '-Dlogging.level.org.hibernate.SQL=WARN'

# backend: browser thực, DB/Redis cô lập; Vite port 45239 phải rảnh
.\mvnw.cmd test '-Dtest=CartExperiencePostgresIntegrationTest' '-Dcart.browserSmoke=true' '-Ddebug=false' '-Dlogging.level.root=WARN' '-Dlogging.level.org.springframework=WARN' '-Dlogging.level.com.conglapdev.fashionecommerce=WARN' '-Dlogging.level.org.hibernate.SQL=WARN'

# repo root: UI fixtures riêng, không phải bằng chứng backend
node scripts/cart-upgrade-ui-smoke.cjs
```

Opt-in browser tạo dữ liệu trong container mới: customer test, 24 sản phẩm public, variant màu/size, tồn, số bán và giỏ mẫu. Credentials sinh cho từng lần chạy, truyền qua process environment, không ghi vào report. Chỉ ảnh fixture được intercept; một request recommendation 503 được inject rõ ràng để test lỗi. Harness gọi Spring HTTP `/api`, browser login thật và mutation thật; không mock API nghiệp vụ. Không cần payment sandbox. Logs/ảnh chi tiết ở `backups/cart-recommendation-upgrade/` (gitignored); ảnh bàn giao chọn lọc ở thư mục evidence trong báo cáo.

| Tiêu chí | Bằng chứng thực thi |
|---|---|
| F01–F04 đúng lựa chọn/quantity/dòng | cart-dialogs, cart-provider, behavior-tracking-ui; browser PDP Trắng/M/2 và card Đen/S |
| F05–F07 pending, cap, storage, lỗi | cart-provider, guest-cart-upgrade, cart-request-safety; không phát success/event khi lượng không tăng |
| F08–F10 lỗi/lifecycle/focus | cart-dialogs, cart-recommendations; browser 503, Escape, focus/scroll và không chồng dialog |
| F11 shared snapshot ở /cart | cart-provider; browser thêm từ cart rail và so API cart với UI |
| F12–F13 v2/merge max/skipped | guest-cart-upgrade, cart-provider, login-recovery; browser hydrate v2 và account 3 merge guest 2 vẫn 3, thông báo dòng bị bỏ |
| F14 checkout guards | cart-page; PostgreSQL checkout/rollback/concurrency |
| F15 identity | cart-provider A→B→A, history-identity, cart-request-safety late refresh; browser logout/account B |
| F16–F21 responsive/banner/thứ tự/guest/theme | cart-page, browser desktop/360/390 và popup ngang; ảnh đối chiếu với PDP/catalog cùng lượt; UI fixtures bổ sung empty/error |
| R1 | CartMutationPostgresIntegrationTest: first-add, merge/add race, hai add vượt cap; OrderCheckoutPostgresIntegrationTest giữ checkout |
| R2 | cart-provider accepted response metadata/request quantity; guest-cart-upgrade actual quantity; request-safety không replay POST |
| R3 | CartRecommendationServiceTest full 101 variants exclusions/anchor/JWT; cart-recommendations hook gửi context 100/exclusion 101; endpoint bounds integration |
| R4/11.2 | CartRecommendationPolicyTest chia budget/normalize/dedup/session/interleave; CartRecommendationServiceTest filter và cùng phiên Guest/pool TRENDING nhưng thay giỏ làm đổi kết quả; legacy serving regression |
| R5/11.3 history | recently-viewed, history-identity; PostgreSQL 250 non-VIEW, inactive/other user và lịch sử 60 ngày; browser A→B→A/không phát VIEW do render |
| R6/11.3 telemetry | recommendation-telemetry unit; browser modal nền + tab khác thay giỏ, overflow IntersectionObserver, signed CART/BESTSELLER impression/click; PostgreSQL token/ingestion/metrics; V23→V24 preservation |
| 11.4 tồn/checkout | PostgreSQL checkout hai khách mua đơn vị cuối: chính xác 1 success/1 INSUFFICIENT_STOCK, cart thất bại giữ nguyên; rollback nhiều dòng; cart add không tăng reserved |

Browser fixtures chỉ kiểm chứng UI với dữ liệu giả công khai; báo cáo phân biệt rõ với lượt real HTTP/Testcontainers. Không dùng số test lịch sử làm kết quả mới. Các test opt-in khác trong repository được liệt kê theo kết quả Surefire cuối ở báo cáo, không ngầm coi skipped là pass. Khả năng mobile được kiểm trên Chrome viewport, chưa chứng nhận Safari/iOS hoặc accessibility toàn bộ trình đọc màn hình.

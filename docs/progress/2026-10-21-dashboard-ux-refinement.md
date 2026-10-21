# Tối ưu dashboard trong nghiệm thu người dùng

Nhánh `feature/phase-11-admin-dashboard`, ngày21/10/2026. **Người dùng tiếp tục nghiệm thu; chưa đóng task, commit/push/merge hoặc deploy.** Báo cáo [11F trước đó](2026-10-21-phase-11f-acceptance.md) giữ bằng chứng lịch sử; lượt này bổ sung sửa UI và link kho theo phản hồi thực tế.

## Vấn đề và thay đổi

Trước đây `DashboardCharts.tsx` tự tạo SVG tối giản. Tailwind chỉ tạo layout/màu sắc, không cung cấp engine biểu đồ. Bản đó thiếu tick/trục/tooltip và legend trực quan; biểu đồ thanh toán là thanh tỷ trọng, đăng ký mới chủ yếu là danh sách ngày. Hai alert SKU cùng trỏ tới `/admin/inventory` không có filter nên danh sách không khớp số đếm.

Đã tham khảo trực tiếp `D:/WebServices/ecommerce-ui/src/components/dashboard/SalesChart.jsx` và `UserGrowthChart.jsx`: repo đó dùng Recharts. Bản HCL dùng **Recharts3.10.1** với màu/design tokens HCL; không copy giao diện tối, dữ liệu mock hoặc toàn bộ hệ thống thiết kế của repo tham khảo. [ComposedChart API](https://recharts.github.io/en-US/api/ComposedChart/) là nguồn contract thư viện.

| Khu vực | Sau sửa |
|---|---|
| Doanh thu/đơn | Cột doanh thu sau điều chỉnh, đỏ khi âm; đường số đơn trên trục riêng; trục tiền rút gọn/ngày, grid, tooltip tiền/số đơn đầy đủ, keyboard access và bảng chi tiết |
| Legend | Mẫu cột màu, mẫu đường có marker và nhãn chỉ rõ trục/đơn vị; phân biệt doanh thu âm |
| Thanh toán | Donut COD/ZaloPay theo số đơn ghi nhận SALE, tổng ở tâm; danh sách phương thức có %, số đơn và giá trị; không dữ liệu thì empty state |
| Khách hàng | Area/line đăng ký mới mỗi ngày hoặc lũy kế từ đầu kỳ; zero-fill ngày thiếu; theo đúng reporting window; giữ danh sách5 tài khoản mới hôm nay |
| SKU sắp hết | Link `stockStatus=LOW&activeOnly=true`; khả dụng>0 và<=ngưỡng |
| SKU hết | Link `stockStatus=OUT_OF_STOCK&activeOnly=true`; khả dụng<=0 |
| Danh sách kho | Server lọc trước phân trang, chỉ SKU active/product ACTIVE khi activeOnly; dropdown/checkbox đọc URL, giữ filter khi search/page/reload/Back, bỏ response cũ khi đổi filter nhanh |

Không đổi công thức doanh thu, asOf/timezone, allocation, payment state, ranking, CSV hoặc migration. Growth lũy kế trong kỳ không phải tổng tài khoản toàn hệ thống; API registrations hiện đếm tài khoản theo contract cũ, không tự đổi sang chỉ ROLE_CUSTOMER. `lowStock=true` legacy vẫn gồm cả sắp hết/hết; stockStatus mới có ưu tiên rõ ràng khi cùng gửi.

## Kiểm chứng

| Gate | Kết quả |
|---|---|
| Backend clean verify | BUILD SUCCESS, 460 tests: **457 passed, 3 opt-in skipped**, 0 failures/errors; 04:11, hoàn tất23:09:11+07 |
| Frontend | **116/116**, 20 files; lint/build không lỗi/cảnh báo |
| Chrome thật + backend/PG16/Redis7 | **10/10 nhóm PASS**: 7 nhóm11F và 3 nhóm chart/stock/mobile; không mock API |
| Kho | LOW1/OUT1 khớp đúng1 dòng mỗi danh sách; hidden variant và product INACTIVE không bị đưa vào |
| Migration | Không thêm V23; V1–V22 liên tục, V1–V18 giữ nguyên |

[Browser/SQL evidence](evidence/dashboard-refinement/live-acceptance.json), [gate summary](evidence/dashboard-refinement/regression.json), [audit](evidence/dashboard-refinement/audit.json). Ba skip tiếp tục là hai ZaloPay sandbox opt-in và một compute benchmark; không coi là passed. Backend còn WARN/stacktrace của test môi trường/rollback theo baseline, không gọi raw log sạch hoàn toàn.

Commands:

```powershell
# backend, RabbitMQ test vhost riêng
mvn.cmd '-Dmaven.repo.local=C:\Users\ADMIN\.m2\repository' '-Ddebug=false' '-Dlogging.level.root=WARN' '-Dlogging.level.com.conglapdev.fashionecommerce=WARN' '-Dspring.rabbitmq.virtual-host=/phase11-refinement-test' '-Dspring.rabbitmq.dynamic=true' clean verify
# frontend
npm.cmd run test
npm.cmd run lint
npm.cmd run build
# root, backend JAR đã build
node scripts/acceptance/dashboard-refinement.cjs
node scripts/acceptance/phase11-audit.cjs
git diff --check
```

Browser harness chạy lại luồng11F liên hoàn trước, rồi seed thêm dữ liệu lịch sử trong DB cô lập để nhìn rõ biểu đồ30 ngày, COD/ZaloPay, ngày có doanh thu âm, tăng trưởng và SKU hidden/product INACTIVE. Dữ liệu thêm là fixture trực quan, không phải dữ liệu dev hoặc khách thật. Hành vi mua/hoàn hàng/token/recompute chính vẫn dùng flow thật của11F; không mock API.

Full gate có các test mới: `InventoryPostgresIntegrationTest.dashboardStockFiltersMatchAvailableQuantityAndOnlyActiveCatalog`, controller enum/filter validation, `dashboard-refinement.test.tsx` (deep link/paging/Back/search/zero-fill), `dashboard-charts.test.tsx` (chart thật/negative/donut/growth). Các test container dashboard mock chart child ở boundary riêng để kiểm tra filter/loading/export; test chart riêng vẫn render Recharts thật, Chrome xác nhận layout và tooltip.

Lượt đầu bắt lỗi PostgreSQL `text ~~ bytea` khi từ khóa null đi qua nhánh activeOnly mới. Đã chuẩn hóa từ khóa rỗng thành chuỗi và dùng Locale.ROOT, bỏ null-guard gây suy kiểu sai trong query LIKE. Lượt frontend đầu cũng bắt timeout của container test khi phải render chart; tách test child chart đúng trách nhiệm, không tăng timeout hoặc che warning.

## Hiệu năng và file thay đổi

Chart components dùng lazy import/Suspense. Build có main≈455kB, shared chart≈357kB, business chart≈63kB, growth≈18kB; storefront không tải chart cho tới khi cần dashboard. Không tăng chunk warning threshold. Tắt animation chart để đổi bộ lọc không làm số liệu nhảy; hover/keyboard vẫn hoạt động.

Frontend: `package.json/lock`, `DashboardCharts.tsx`, `DashboardChartPrimitives.tsx`, `DashboardUserGrowth.tsx`, `DashboardTables.tsx`, `DashboardOperationsPanel.tsx`, `AdminDashboardPage.tsx`, `AdminInventoryPage.tsx`, `api/inventory.ts`, `utils/dashboardCharts.ts`, `utils/dashboardGrowth.ts` và tests dashboard.

Backend: `StockStatus.java`, `InventorySpecifications`, `InventoryService`, `AdminInventoryController`, CatalogInventoryReader/ProductVariantRepository và hai inventory tests. Không tạo V23 hoặc sửa SQL migration cũ.

Harness: `scripts/acceptance/dashboard-refinement.cjs`, `dashboard-refinement-flow.cjs`. Tài liệu: contract dashboard/API, current-system, roadmap, phase11 plan và `dashboard-review-refinement.md`. Thay đổi hạ tầng có trước giữ nguyên.

`npm install` báo3 high advisories của Vite/source-map-js/brace-expansion. Đã so package-lock với HEAD: các version này đã có trước lượt thêm chart và không đổi; không chạy `npm audit fix` làm thay đổi toolchain ngoài phạm vi UI. Node20.17 cũng có engine warning từ eslint-visitor-keys hiện hữu khi cài package; frontend test/lint/build được kiểm chứng riêng. Đây là nợ dependencies riêng, không gọi là đã xử lý.

## Ảnh để người dùng nghiệm thu

Ảnh dùng fixture cô lập nhiều ngày để nhìn rõ xu hướng, không đưa dữ liệu mẫu vào dev. Hai ảnh cận cảnh:

![Doanh thu dạng cột, số đơn dạng đường và tooltip](evidence/dashboard-refinement/22-revenue-chart-detail.png)

![Cơ cấu thanh toán donut và tỷ trọng](evidence/dashboard-refinement/23-payment-donut-detail.png)

- [Dashboard30 ngày đầy đủ](evidence/dashboard-refinement/16-dashboard-charts-desktop.png).
- [Tăng trưởng đăng ký, chuyển lũy kế trong kỳ](evidence/dashboard-refinement/17-customer-growth-cumulative.png).
- [Bấm SKU sắp hết → LOW/activeOnly](evidence/dashboard-refinement/18-stock-low-filter.png).
- [Bấm SKU hết → OUT_OF_STOCK/activeOnly](evidence/dashboard-refinement/19-stock-out-filter.png).
- [Kỳ1 ngày, doanh thu net0 vẫn thấy số đơn](evidence/dashboard-refinement/20-dashboard-single-day.png).
- [Dashboard mobile390px](evidence/dashboard-refinement/21-dashboard-mobile.png).

Sau source/build, backend dev8080 đã được khởi động lại để API filter có hiệu lực trên trang người dùng đang nghiệm thu. Preflight và kiểm tra sau restart: Flyway22/success, users2/orders26/products300 giữ nguyên, health200; không chạy migration mới hoặc reset/seed dev. `.env` giữ nguyên; runtime JAR/log/PID nằm trong `backups/phase11-dashboard-refinement/dev-runtime` được Git ignore. Frontend dev5173 tiếp tục chạy, tải lại `/admin` để nhận phiên bản UI mới.

Trạng thái bàn giao: **đợi người dùng tiếp tục nghiệm thu và bàn luận tối ưu; chưa đóng task**. Không tự commit/push/merge. Các thay đổi logo/hạ tầng đang có trong worktree ngoài phạm vi lượt này được giữ nguyên.

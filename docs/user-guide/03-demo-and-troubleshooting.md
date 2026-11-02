# Kịch bản demo, nghiệm thu và xử lý lỗi

Source24/10/2026. Đây là **runbook để thực hiện**, không phải bản ghi đã chạy lại mọi bước. Các thao tác tạo đơn, ban, approve có thay đổi dữ liệu: chỉ dùng user/order/product demo được phép. Không thao tác trên dữ liệu thật để quay video.

## 1. Chuẩn bị trước buổi bảo vệ

- Chốt commit/branch và môi trường; ghi PostgreSQL/Redis/RabbitMQ thật hay test double. Đọc [báo cáo test](../testing/01-comprehensive-testing-report.md) để tránh trình bày H2 smoke thành PostgreSQL smoke.
- Java21, Node theo toolchain hiện hành (deployment dùng22.x), Docker Linux containers; `.env` riêng đã cấu hình, không chiếu terminal có secrets.
- Kiểm tra health, đăng nhập Customer và Admin riêng browser profile; Customer ACTIVE đã xác minh. Không dùng chung tab/identity cho telemetry và Admin.
- Chuẩn bị sản phẩm active có ảnh, giá, variant tồn khả dụng; coupon phù hợp; một đơn DELIVERED+PAID trong7ngày cho return. Không sửa timestamp DB thật để “lách” điều kiện.
- Chọn khoảng báo cáo chứa các giao dịch demo, ghi asOf/timezone; báo cáo tài chính không dựa đơn vừa PENDING.
- Nếu thử payment sandbox, **đọc [fixture policy](../testing/payment-sandbox-fixtures.md)**; chỉ nạp fixture local ignored. Không ghi card/CVV vào ảnh hoặc slide.
- Nếu demo recommendation freshness, chủ động bật các env tương ứng trong môi trường demo; base config mặc định false. Chuẩn bị fallback nếu mạng/provider gián đoạn.

## 2. Chạy local từ các cửa sổ riêng

Các lệnh khởi động, không chạy trong đợt viết docs này:

```powershell
# Repo root: D:\hcl-fashion-ecommerce
docker compose config --quiet
docker compose up -d postgres redis rabbitmq
docker compose ps
```

```powershell
# Terminal backend
Set-Location D:\hcl-fashion-ecommerce\backend
.\mvnw.cmd spring-boot:run
```

```powershell
# Terminal frontend; npm ci chỉ cần khi cài/cập nhật dependency
Set-Location D:\hcl-fashion-ecommerce\frontend
npm ci
npm run dev
```

```powershell
# Terminal kiểm tra, không in cấu hình bí mật
Invoke-WebRequest http://localhost:8080/api/actuator/health
```

Mỗi native command phải thành công mới chuyển bước. Backend context `/api`; frontend mặc định5173, API `/api/v1/...`. Health xanh không chứng minh SMTP/Cloudinary/ZaloPay hay toàn bộ business flow thành công. Không dùng `docker compose down -v`, reset/seed hoặc Flyway repair để xử lý lỗi khởi động thường ngày.

## 3. Demo chính khoảng15–20phút

| Bước | Người thao tác / màn hình | Kỳ vọng và điểm cần giải thích |
|---:|---|---|
| 1 | Guest `/`→`/products`→PDP | Search/filter không personalized; màu bằng thumbnail, size hợp lệ, zoom ảnh và mô tả gọn |
| 2 | Guest thêm giỏ→login Customer | Merge có phản hồi; giỏ chưa giữ kho, giá/tồn được kiểm lại |
| 3 | Customer checkout COD | Chọn địa chỉ/ship/coupon, submit một lần; đơnPENDING và reservation, chưa gọi delivered sale |
| 4 | Admin `/admin/orders` | COD queue, hành động trên dòng/drawer, history; xác nhận→chuẩn bị→giao theo transition hợp lệ |
| 5 | Admin đánh dấu giao | Xác nhận đã giao/thu COD; orderDELIVERED/paymentPAID; consume stock |
| 6 | Customer order detail | Review eligibility; yêu cầu hoàn toàn đơn nếu đủ7ngày |
| 7 | Admin returns | Badge/polling, chi tiết liên hệ, xác nhận hàng đạt rồiapprove; giải thíchRETURNED≠REFUNDED |
| 8 | Admin inventory/coupon/dashboard | Quantity tăng, reserved giữ; coupon usage/receipt đối soát qua evidence an toàn; khoản trả theo kỳapprove |
| 9 | Admin users | Tìm user demo, snapshot/recompute; nếuban thì user phiên cũ401, unban cần login mới |
| 10 | Customer Home/PDP→Admin rec report | Dwell50%/1s và fast-click; CTR là hành vi đo được, chưa chứng minh causal uplift |
| 11 | Admin create product | Basic/images→thẻ màu→size/SKU→lưu; nhiều request/checkpoint, không transaction toàn form |

Không bắt buộc làm mọi nhánh lỗi trong15phút. Chuẩn bị evidence riêng cho409/rollback/concurrency vì khó tái hiện ổn định trên sân khấu.

## 4. Demo mở rộng và bằng chứng cần giữ

| Chủ đề | Thử nghiệm có chủ đích | Evidence |
|---|---|---|
| Return boundary | Chính xác7×24h và lớn hơn, unpaid/not delivered | Test clock/API assertion; không chờ7ngày |
| Race | Hai admin mở cùng version, approve/reject |409 và readback; không tự đổi version cho qua |
| Rollback | Fault ở coupon/inventory trong test controlled | Order/Return/qty/receipts đều rollback |
| Stock race | Hai checkout tranh SKU cuối | Một kết quả hợp lệ, không âm, không double reserve |
| Token | Ban→old access401→unban→old access401→new login | Status/network đã cheAuthorization/refresh |
| CSV | Chọn cùng asOf/window, export | BOM, tiếng Việt, totals khớp UI; file không chứa dữ liệu ngoài quyền |
| Provider | Sandbox payment/callback/reconcile | Bằng chứng riêng, không trộn provider mock với hosted page |
| Telemetry | Rời viewport trước1s, quay lại; fast-click | Batch hợp lệ/dedup và report đúng cohort |

Lưu timestamp, commit, profile, testdataID giả danh và ảnh UI. Không lưu request body đăng nhập, rawJWT/refresh, headerAuthorization, cookies, card hoặc connection string. Xem [test report](../testing/01-comprehensive-testing-report.md) cho class/command thực tế.

## 5. Chẩn đoán nhanh

| Triệu chứng | Kiểm tra trước | Cách xử lý |
|---|---|---|
| Frontend không gọi API | VITE_API_URL/build env, port/backend `/api`, network tab | Sửa đúng env ở build/dev, restart Vite nếu cần; không thêm `/api` hai lần |
| CORS/preflight | Origin chính xác, scheme/port, backend allowlist | Cấu hình origin được phép; không mở wildcard tùy tiện |
|401 | Expiry/status/version, refresh có dùng được? | Login mới khi revoked; không tiếp tục retry vô hạn |
|403 | Role/customer verification/endpoint policy | Dùng đúng user/quyền; không chỉnh localStorage để giả Admin |
|409 | Version/state changed hoặc compute busy | Reload/readback trước quyết định; không tự tăng version client |
| Flyway startup fail | DB identity/schema_history/checksum, đúng branch? | Dừng, backup/so sánh schema; không xóa history/sửa applied migration |
| Stock thiếu | Available, reservation pending và trạng thái đơn | Đối soát đơn; không giảm reserved bằngSQL tùy ý |
| Return bị chặn | Ownership, paid, first delivery, existing return | Đọc eligibility/message; request bị reject không tự được tạo lại khi contract một đơn/một hồ sơ |
| Không có gợi ý | Cohort, history, flags, snapshot/cache, availability | Dùng fallback/readback;0 candidate không tự là lỗi engine |
| Report gợi ý không tăng | Admin bị loại, Customer chưa verified, dwell, signature expiry, kỳ báo cáo | Dùng đúng identity và render mới; không giả telemetry để làm đẹp chỉ số |
| Màu/ảnh mờ | Variant image và source URL, kích thước gốc/transform | Zoom đúng source; upscale không phục hồi chi tiết ảnh gốc |
| Mail chưa nhận | SMTPsender/config,queue/retry/spam | Không phát lộ credentials; health khôngxác nhận gửi thư |
| VM dừng | Azure state, NSG, DNS, Caddy, containers | Theo runbook Azure, khởi động/đọc log; không restore DB tùy tiện |

## 6. Kết thúc buổi demo

Ghi kết quả thật và các bước không thực hiện. Đăng xuất, dọn file tải chứa dữ liệu cá nhân theo policy, lưu evidence an toàn, trả cờ/cấu hình demo về giá trị đã thống nhất. Tắt/deallocate VM theo kế hoạch chi phí nếu dùng Azure; không xóa volume hoặc Cloudinary assets để “dọn demo”.

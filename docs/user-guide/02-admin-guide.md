# Hướng dẫn quản trị

Source `d123adf`,24/10/2026. Cần tài khoản ACTIVE có ROLE_ADMIN. Ẩn nút không phải security boundary; server tiếp tục kiểm quyền và business guards. Không cấp role bằng cách sửa token ở browser.

## 1. Tổng quan và vận hành

`/admin`: chọn kỳ, xem KPI/biểu đồ tài chính và khối vận hành. Doanh thu giao hàng và khoản trả ghi tại hai mốc khác nhau; doanh thu sau điều chỉnh có thể âm. Khoản trả không phải xác nhận chuyển tiền. Phí ship không tính vào doanh thu hàng hóa.

- Đơn COD chờ xác nhận và các cảnh báo vận hành không nhất thiết phụ thuộc kỳ báo cáo.
- Alert SKU ít/hết hàng dẫn tới `/admin/inventory` với filter server phù hợp, chỉ scope active khi link yêu cầu.
- Export CSV dùng window/asOf đang hiển thị; lỗi refresh có thể giữ dữ liệu cũ và chặn export stale thay vì giả thành công.
- Tooltip/legend/chart là hỗ trợ đọc số; zero/undefined không được tự thay thành kết quả tài chính có nghĩa.

## 2. Catalog — thêm sản phẩm một trang

Mở `/admin/catalog/products/new` từ danh sách `/admin/catalog`:

1. Nhập thông tin cơ bản, category/brand/tags; tên có thể gợi ý slug, slug đã tự chỉnh không bị ghi đè tùy ý.
2. Chọn ảnh local và ảnh chính; file chưa upload cho tới nút lưu sản phẩm ở create mode.
3. Tại **Màu sắc & ảnh đại diện**, Thêm màu → chọn thumbnail → đặt tên/chọn gợi ý → Áp dụng màu. HEX nằm trong dự phòng, không bắt nhập. Có thể chuẩn bị nhiều màu.
4. Tại thêm biến thể, chọn thẻ màu rồi một size; hệ thống gợi ý SKU theo tên/ID/màu/size. Tự sửa thì mã không bị auto ghi đè; dùng Tạo lại mã gợi ý để khôi phục.
5. Nhập giá, thêm biến thể. Màu và giá giữ để chọn size tiếp theo; trùng color+size active/inactive bị chặn ở client. Không phân màu/size dùng cho phụ kiện.
6. Màu chưa có SKU ghi rõ chưa lưu; thêm size hoặc Không phân kích cỡ để màu có payload server. Màu chưa dùng có thể sửa tên/bỏ; màu đã có SKU giữ tên/HEX, đổi ảnh áp dụng cả size tạm ẩn.
7. Lưu bản nháp hoặc Lưu và mở bán. Chuỗi DRAFT → upload → SKU → readback → ACTIVE chỉ hoàn tất mới sang edit. Publish cần ảnh chính và SKU active ở UI.

Nếu lỗi giữa chuỗi, giữ form/checkpoint đã nhận trên cùng trang; sửa lỗi và retry, hoặc mở draft đã tạo. Không refresh để mong file chưa upload được tự phục hồi. Mất response create/upload chưa được xác nhận không có idempotency server tổng quát; kiểm tra draft trước khi thử tạo lại. SKU auto được tính bằng ID thật khi lưu, SKU tự sửa giữ nguyên.

## 3. Catalog — chỉnh sửa và references

`/admin/catalog/products/:id/edit` tải admin detail trực tiếp, gồm inactive SKU. Ảnh/SKU trong edit là API cập nhật trực tiếp, khác staging của create; chỉnh asset không được làm mất basic fields đang sửa. Khi rời trang có cảnh báo dirty.

- Đổi ảnh màu thực hiện nhiều PUT; có thể báo lỗi một phần x/y, reload rồi retry. Không hứa rollback cả màu.
- Ảnh đang được SKU hoặc màu chuẩn bị tham chiếu bị chặn xóa ở UI. Đây không phải FK/guard mới phía server.
- Hide/reactivate variant khác xóa dữ liệu lịch sử đơn. Stock mặc định0, nhập kho ở Inventory riêng.
- Sản phẩm ACTIVE cũ thiếu assets vẫn có thể lưu basic fields kèm cảnh báo; publication checklist chưa là invariant backend.
- `/admin/catalog/references`: category giữ sortOrder/parent/active; brand giữ logo/description/active; tag chỉ trường của tag. Category/Brand delete là ngừng hoạt động, tag theo FK; không gọi chung là hard-delete tất cả.

## 4. Inventory và coupon

`/admin/inventory`: tìm/filter SKU/product, kiểm quantity/reserved/available. Sửa quantity là số tuyệt đối, không thấp hơn reserved. Version conflict thì refresh; không sửa DB trực tiếp để vượt guard. Tồn “hết” căn cứ available, không chỉ quantity.

`/admin/coupons`: loại cố định/phần trăm, thời gian/minimum/quota/category/cap và active. Validate ở checkout là bước cuối; sửa quota không thấp hơn usedCount, expectedVersion phải đúng. Return chỉ hoàn lượt dùng một lần, không gia hạn hoặc cấp mã mới.

## 5. Workbench đơn hàng

Mặc định `/admin/orders` ưu tiên COD PENDING cũ nhất; các queue tiếp theo là chờ chuẩn bị/bàn giao/đang giao, có tất cả và advanced filters. Filter/page trong URL; queue counts độc lập tìm kiếm. Không đưa pending ZaloPay vào COD queue và không xác nhận thủ công online chưa PAID.

1. Dùng hành động tiếp theo trên dòng để xác nhận/chuẩn bị/bàn giao; Xem đơn mở drawer giữ trang và filter.
2. Drawer có hàng hóa, liên hệ/snapshot, breakdown và history; note cập nhật có thể hiển thị cho khách.
3. Đã giao cần xác nhận khách nhận hàng; COD thêm xác nhận đã thu đủ total. Bước này consume reservation và mark paid cho COD.
4. Hủy cần lý do; chặn state không hợp lệ. Return không đi qua nút generic RETURNED.
5. HTTP409 nghĩa có thao tác khác; UI reload, xem lại trước quyết định, không tự replay.
6. Poll30s khi visible báo có đơn mới theo marker; bấm cập nhật danh sách khi phù hợp. Không gọi là WebSocket hoặc realtime tuyệt đối.

## 6. Return và review

`/admin/returns`: badge REQUESTED chung, lọc/tìm và mở `/admin/returns/:id`. So sánh tài khoản hiện tại với snapshot người nhận, liên hệ khách ngoài hệ thống, nhận/kiểm hàng. Chỉ approve khi đạt điều kiện thực tế; thao tác này restock/coupon và chuyển RETURNED/APPROVED, **không chuyển tiền**. Reject bắt buộc lý do và giữ order/kho/coupon.

Hai admin mở cùng version: quyết định bên kia có thể khiến409; refresh dữ liệu. Retry cùng đích/note đã thành công có thể idempotent; không suy mọi version cũ đều có thể ghi đè.

`/admin/reviews`: duyệt/từ chối review pending. Chỉ approved vào aggregate; không đổi qua lại giữa APPROVED và REJECTED trong state machine hiện hành.

## 7. Người dùng và recompute

`/admin/users`: tìm tên/email, role/status/verified/ngày và phân trang. Chi tiết có recent orders, history/securityVersion và snapshot gợi ý. Ban/restore cần reason và version; không self-ban/last ACTIVE Admin, restore không kích hoạt nhầm INACTIVE. Ban xóa phiên cũ; unban yêu cầu khách login mới.

Nút **Tính lại gợi ý** ở chi tiết user tính Tầng1 của một user. Không bấm hàng loạt để chứng minh engine “realtime”. Cold user có thể0 candidate; success không đồng nghĩa personalization hữu ích. Busy409/cache outage phải đọc thông báo, không báo thành công giả.

## 8. Metrics gợi ý

`/admin/recommendations`: chọn kỳ/placement/pool/minimum sample. Đọc impressions, clicked impressions và weighted CTR theo cohort, Top cùng điều kiện. Audience đo loại guest/admin và account không đủ điều kiện; số coverage khác cache hit ratio. Dữ liệu thưa cần giữ sample count, không diễn giải vài click thành hiệu quả kinh doanh đã chứng minh.

Nguồn: [App.tsx](../../frontend/src/App.tsx), [AdminProductCreatePage](../../frontend/src/pages/AdminProductCreatePage.tsx), [AdminOrdersPage](../../frontend/src/pages/AdminOrdersPage.tsx), [AdminUserDetailPage](../../frontend/src/pages/AdminUserDetailPage.tsx), [workbench contract](../requirements/06-admin-order-workbench.md), [business dashboard](../requirements/04-admin-business-dashboard.md), [telemetry contract](../requirements/05-recommendation-telemetry.md).

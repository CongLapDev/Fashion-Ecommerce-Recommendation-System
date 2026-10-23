# Phase 11D — Dashboard kinh doanh

Triển khai tại `/admin`, chỉ `ROLE_ADMIN`. Dashboard tổng hợp qua các read ports trong `shared/read/dashboard`; SQL nằm tại module Order, User, Review, Catalog, Inventory. Không lấy toàn bộ entity để group/sum trong RAM. Không thay ranking recommendation, không xác nhận đã hoàn tiền.

## Tối ưu trong nghiệm thu giao diện

- Biểu đồ dùng Recharts tải riêng khi vào dashboard, Tailwind giữ styling/design tokens. Doanh thu sau điều chỉnh dùng cột (giữ được giá trị âm), số đơn dùng đường và trục riêng; legend minh họa đúng cột/đường, tooltip hiển thị tiền/số đơn/ngày đầy đủ. Có bảng số liệu thay thế và keyboard accessibility.
- Cơ cấu thanh toán dùng donut theo số đơn SALE, kèm tên phương thức, số đơn, tỷ trọng và giá trị. Không có SALE hiển thị empty state, không tạo tỷ lệ giả.
- Đăng ký mới vẽ area/line theo kỳ báo cáo, điền0 cho ngày không đăng ký; tùy chọn lũy kế chỉ tính từ đầu kỳ, không gọi đó là tổng tài khoản toàn hệ thống. Tổng tài khoản vẫn là snapshot hiện tại của API User, bao gồm các role theo contract hiện có.
- Alert stock liên kết `/admin/inventory?stockStatus=LOW&activeOnly=true` hoặc `stockStatus=OUT_OF_STOCK&activeOnly=true`. UI đọc URL và API lọc trước phân trang; LOW là khả dụng>0 và<=ngưỡng, OUT là<=0, chỉ variant đang bán/product ACTIVE. Giữ tìm kiếm, paging, reload/Back và loại response cũ khi đổi filter nhanh.
- [Ảnh/gate lần tối ưu](../progress/2026-10-21-dashboard-ux-refinement.md); người dùng tiếp tục nghiệm thu, chưa đóng task.

## Kỳ và số liệu tài chính

- `range=today|7days|30days|custom`, mặc định 30 ngày gồm hôm nay. `from/to` là ngày ISO, inclusive theo `Asia/Ho_Chi_Minh`, tối đa 366 ngày, không ngày tương lai. API trả `400 DASHBOARD_INVALID_RANGE` nếu không hợp lệ.
- SQL dùng `[fromInclusive,toExclusive)` và `event_at <= asOf`. Frontend lấy `asOf`/ngày từ overview rồi truyền nguyên sang bốn request liên quan và export; không tự lấy đồng hồ trình duyệt làm mốc báo cáo.
- SALE = `subtotal - discount_amount`, không ship; ghi một lần tại `max(first DELIVERED, first paid evidence)`. `COMPLETED` không tạo thêm sale; `RETURNED` và cờ `REFUNDED` không xóa sale lịch sử.
- V21 thêm `orders.paid_at`; COD delivery và payment callback ghi mốc thu tiền một lần. Với dữ liệu trước V21: COD PAID dùng lần giao đầu theo quy tắc thu khi giao; ZaloPay cần history `ZaloPay payment confirmed`. Không dùng `updated_at`. Thiếu bằng chứng giao/thu tiền: không cộng sale, trả số cảnh báo toàn hệ thống; không tự backfill bằng dữ liệu phỏng đoán.
- RETURN = toàn bộ giá trị hàng sau giảm giá tại `order_returns.decided_at` khi `APPROVED`. Đây chính là mốc duyệt đang có, không thêm cột `approvedAt`. REQUESTED/REJECTED không giảm doanh thu. Không trừ thêm lần nữa chỉ vì payment có cờ REFUNDED.
- Sau điều chỉnh = SALE − RETURN, được âm. AOV = SALE / số đơn SALE; tỷ lệ hủy = đơn đặt trong kỳ đã hủy / đơn đặt trong kỳ. Mẫu số 0 trả `null`, UI “—”.
- Kỳ trước liền kề cùng số ngày. Tăng trưởng = `(current-previous)/previous *100`, làm tròn 2 số; trả null khi kỳ trước <=0 hoặc chỉ số không áp dụng. Kỳ hiện tại chưa hết ngày vẫn so với toàn bộ kỳ trước, không tự cắt kỳ trước theo giờ.
- Status chart: cohort ngày đặt; payment chart: số đơn/giá trị SALE; top sản phẩm theo số lượng SALE, top khách theo giá trị SALE; tối đa 5 và cột hàng trả riêng trong cùng kỳ. Không đòi top 5 khớp tổng toàn shop.
- Hủy sau asOf không tăng tỷ lệ hủy ở cutoff cũ. Với legacy thiếu history hủy, chỉ dùng trạng thái CANCELLED hiện tại khi updated_at <= asOf. Status chart thiếu history trước cutoff và row đã đổi sau cutoff thì ghi UNKNOWN/“Không xác định tại mốc báo cáo”, không suy trạng thái hiện tại ngược về quá khứ. updated_at chỉ dùng guard này, không làm mốc doanh thu.

## Snapshot và allocation

V21 chỉ thêm migration mới, giữ V1–V20. Checkout lưu category ID/name và net amount từng dòng. Chia theo subtotal dòng, truncate 2 số rồi phân phối từng cent dư cho các dòng có phần lẻ theo UUID tăng dần. Tổng dòng bằng header `subtotal-discount`; không đổi giá tiền checkout hay phí ship. ID snapshot không FK sang category để giữ lịch sử.

Đơn cũ chưa có allocation: tính lại chỉ từ snapshot tiền của chính đơn, cùng quy tắc cent. Thiếu danh mục thì `Không xác định`; không suy từ danh mục hiện tại. `historicalApproximation=true` nếu snapshot thiếu hoặc tiền header/dòng không khớp. Dòng thiếu hoàn toàn vẫn gom giá trị header vào Unknown để tổng danh mục không mất tiền. Đổi tên danh mục/catalog sau mua không sửa snapshot cũ.

## Vận hành và giao diện

- Operations không nhận bộ lọc ngày: COD + PENDING toàn hệ thống; 5 đơn chờ lâu nhất; review PENDING; SKU thuộc product ACTIVE và variant đang bán.
- Available stock = quantity − reserved. Sắp hết: `0 < available <= reorder_threshold`; hết: `available <= 0`; hai nhóm không trùng. Catalog status counts là hiện tại.
- Recent orders: 10 đơn mới nhất toàn hệ thống, độc lập kỳ báo cáo. Tổng user là hiện tại; đăng ký trong kỳ theo asOf; 5 tài khoản hôm nay theo giờ Việt Nam, độc lập kỳ đang chọn.
- Poll operations/recent mỗi 30s khi tab hiển thị; dừng khi ẩn, lấy ngay khi hiện lại; manual refresh và thời gian server. Single flight và bỏ response của filter cũ. Không polling lại toàn bộ báo cáo tài chính.
- Giữ data cũ khi lỗi, ghi rõ stale và kỳ đang hiển thị; không dựng số 0 khi lỗi. CSV bị vô hiệu khi report cũ hoặc đang tải.
- COD link áp dụng `paymentMethod=COD&status=PENDING` thật trên Admin Orders; order link thêm orderId mở chi tiết; review link áp dụng status. Sidebar Tổng quan đứng đầu, active chỉ tại `/admin`. Dùng token DESIGN.md và SVG/CSS, không thêm dependency biểu đồ.

## Endpoints và CSV

Tất cả dưới `/api/v1/admin/dashboard`: GET `operations`, `overview`, `series`, `top-products`, `top-customers`, `customers-overview`, `recent-orders`, `export`. Overview/series/top/customers/export dùng contract kỳ phía trên. Operations/recent bỏ qua kỳ, chỉ hiện trạng. API Admin Orders thêm `paymentMethod` COD/ZALOPAY.

CSV UTF-8 BOM, CRLF, quote/escape text có dấu phẩy/nháy/xuống dòng; thêm apostrophe trước text bắt đầu công thức `=+-@` kể cả sau whitespace, hoặc tab/CR/LF đầu chuỗi. Giá trị âm kiểu numeric vẫn là số âm. Export bounded tối đa 366 ngày, top 5, SQL aggregates, guard 5 MB; một transaction read-only REPEATABLE_READ để các phần trong file cùng snapshot DB.

`asOf` đồng nhất thời điểm nghiệp vụ giữa các HTTP request, **không phải** một transaction MVCC kéo dài qua nhiều request: mutation/new backdated data giữa các request vẫn có thể làm khác biệt. CSV có snapshot transaction riêng; dùng Refresh để đối chiếu lại. Không dựng materialized reporting store hay full temporal audit trong 11D.

## Kiểm chứng

`DashboardPostgresIntegrationTest`: real PostgreSQL + Flyway V21, tài chính/return, ngày VN, asOf, cent, snapshot, stock, COD filter, auth/range và CSV. `OrderAllocationTest`: allocation domain. Frontend `dashboard-ui`, `dashboard-polling`, `dashboard-api`: period, old response, visibility polling, stale và binary CSV. `scripts/acceptance/dashboard.cjs`: HTTP + Chrome thật với PostgreSQL/Redis riêng, vhost riêng; không payment provider hoặc card test. Bằng chứng cuối tại báo cáo nghiệm thu 11D.

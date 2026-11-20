# Hướng dẫn Guest và Customer

Đối chiếu routes/components tại `d123adf`,24/10/2026. Đây là hướng dẫn hiện trạng, không phải ảnh chụp runtime mới. API có context `/api`, còn các đường dưới đây là URL frontend.

## 1. Tạo và khôi phục tài khoản

1. Mở `/register`, nhập thông tin hợp lệ. Mật khẩu không được đưa vào screenshot báo cáo.
2. Mở email xác minh và `/verify-email`; nếu thiếu email, kiểm spam hoặc dùng `/resend-verification`.
3. Đăng nhập `/login` bằng password sau khi email verified; Google button chỉ hoạt động khi cấu hình client ID/origin/provider đúng. Google không tự chứng minh cấu hình deploy đã đạt.
4. Quên mật khẩu: `/forgot-password` → email → `/reset-password`; link hết hạn/đã dùng phải xin link mới. Phản hồi forgot có thể không tiết lộ email tồn tại.
5. Khi protected API báo401 và refresh hợp lệ, client thử refresh một lần. Refresh terminal lỗi đưa về đăng nhập; lỗi mạng/5xx không nên hiểu thành bị khóa tài khoản.

## 2. Tìm và chọn sản phẩm

Trang `/products` dùng keyword/filter/sort theo UI và API; tìm kiếm không phải personalized search. Chọn sản phẩm mở `/products/:slug`.

- Chọn **màu** bằng thẻ ảnh+tên; gallery đổi ngay, chưa cần chọn size. Chọn **size** hợp lệ mới resolve variant để mua; giá cuối lấy đúng variant.
- Size được sắp xếp tự nhiên; mô tả dài có xem thêm/thu gọn. Rating hiển thị theo review được duyệt, không lấy pending làm review công khai.
- Bấm ảnh để phóng to. Popup có vừa màn hình/1:1, trước/sau, Escape và Đóng; điện thoại cuộn để xem chi tiết khi zoom.
- Gallery giữ thiết kế phủ khung2:3. Ảnh legacy dùng đúng asset lớn khi CDN hỗ trợ; nếu nguồn nhỏ thì có cảnh báo. Popup không thể tạo chi tiết không có trong ảnh gốc.
- Mục gợi ý có thể dùng personalized, trending hoặc catalog fallback. Không có gợi ý không đồng nghĩa trang sản phẩm lỗi.

## 3. Giỏ và wishlist

Guest thêm giỏ ở `/cart`: dữ liệu nằm trên browser. Sau login, giỏ được merge với server; không giả định cộng tất cả quantity — service dùng max, cap và availability, có dòng bị bỏ nếu variant không còn hợp lệ. Kiểm lại giỏ sau merge.

Wishlist `/wishlist` cần login. Khi chưa đăng nhập, dialog dẫn vào login rồi quay lại vị trí được hỗ trợ; không gọi API mutation thành công giả. Quick-add trên card cần tìm variant đang active; summary không có variants không có nghĩa tự động hết hàng.

### Cart upgrade (source5548359,05/11/2026)

PDP chọn màu/size và số lượng; card nhiều biến thể mở bộ chọn thay vì tự lấy variant đầu. Thêm thành công mở popup đúng ảnh/màu/size/lượng thực thêm và hai nút: “Xem giỏ hàng” tới /cart, “Tiếp tục mua sắm” đóng popup giữ trang nền. Gợi ý trong popup chỉ mở chi tiết; tải chậm/lỗi không chặn xác nhận. Guest đạt10/biến thể hoặc storage lỗi không được báo vừa thêm thành công.

Icon giỏ đi thẳng /cart. Thứ tự trang: banner cảnh báo tĩnh không link → dòng hàng/tạm tính → đã xem gần đây → gợi ý theo giỏ → bán chạy → tiếp tục mua sắm. Guest vẫn có gợi ý context/trending/fallback, lịch sử local và sales nếu có dữ liệu. Account dùng giỏ server; kiểm tra thông báo skippedItems sau login merge max. Không checkout khi giỏ rỗng/không khả dụng/đang thay đổi.

“Đã xem” giữ thứ tự, tối đa8 thẻ readonly, không tạo lượt xem mới chỉ vì render. Logout/đổi tài khoản ẩn lịch sử cũ; cache Guest không nhận history account. Local giữ20 món/30ngày, server có thể trả cũ hơn và thứ tự đa thiết bị có thể lệch vì dedup5phút. Bán chạy dùng totalSold catalog/seed trong demo; khi không có sales dương, khối có thể mang tên “Khám phá sản phẩm”. [Contract và giới hạn](../requirements/10-cart-recommendation-upgrade.md).

## 4. Địa chỉ và checkout

1. Quản lý `/account/addresses`, có một địa chỉ mặc định theo service; kiểm tên/điện thoại/tỉnh/quận/phường/đường.
2. Đến `/checkout`, chọn địa chỉ/phương thức vận chuyển và coupon nếu hợp lệ.
3. Kiểm tổng: subtotal +shipping −discount; server revalidate giá, stock/coupon tại đặt đơn. Coupon preview thành công chưa giữ quota.
4. COD tạo đơn PENDING chờ Admin xác nhận; ZaloPay tạo payment session và chuyển sang trang sandbox/provider khi được bật.
5. Không đóng nhãn “đã thanh toán” chỉ theo thông báo browser. Callback/query server mới là căn cứ; `/payment/return` xác minh checksum và trạng thái server.

Phí mặc định: STANDARD30.000đ, miễn STANDARD từ subtotal500.000đ; EXPRESS50.000đ theo rule hiện hành. Không nhầm phí vận chuyển với doanh thu hàng hóa trên dashboard.

## 5. Theo dõi, hủy và tiếp tục thanh toán

`/account/orders` liệt kê đơn; `/account/orders/:id` đọc theo UUID. Trạng thái đơn và trạng thái thanh toán hiển thị riêng. Có thể hủy PENDING/CONFIRMED theo nghiệp vụ; từ PROCESSING không hủy bằng quyền Customer. Note/history do Admin cập nhật có thể khách thấy, không mặc nhiên là ghi chú nội bộ.

Đơn ZaloPay pending còn payable có thể có nút tiếp tục thanh toán từ URL server lưu. Sau cancel/expire/terminal không được dùng URL đó để suy đơn tự hồi sinh. Nếu tiền thành công sau khi đơn bị hủy, liên hệ Admin để xử lý thủ công, không hứa refund gateway tự động.

## 6. Yêu cầu hoàn toàn bộ đơn

Điều kiện: đơn của khách, DELIVERED hoặc COMPLETED, payment PAID, chưa có hồ sơ và không quá7×24h từ **lần DELIVERED đầu tiên**. Đúng biên7 ngày vẫn hợp lệ; ngày tạo đơn/ngày COMPLETED không thay mốc giao.

1. Mở chi tiết đơn, bấm yêu cầu hoàn khi đủ điều kiện; nhập lý do và gửi một lần.
2. Hồ sơ REQUESTED hiện cho Admin; gửi lại không tạo hồ sơ thứ hai cho cùng đơn.
3. Admin liên hệ/kiểm hàng bên ngoài hệ thống rồi approve hoặc reject. Hệ thống không có giao nhận trả hàng/carrier riêng.
4. APPROVED: Order RETURNED, kho/coupon được xử lý, payment vẫn PAID; **không có nghĩa đã chuyển tiền hoàn**.
5. REJECTED: đọc lý do; không có luồng tự tạo hồ sơ thứ hai trong bản hiện hành.

## 7. Viết review và hồ sơ cá nhân

Review từ sản phẩm cần purchase eligibility, rating1–5 và nội dung trong giới hạn. Review mới PENDING, chưa vào public aggregate cho đến approve. Đơn RETURNED không cấp review mới; review đã viết trước đó vẫn giữ, một đơn giao khác có thể vẫn cấp eligibility theo rule.

`/account/profile` đổi tên/điện thoại/avatar; dùng upload file, không nhập URL tùy ý. `/account/password` yêu cầu password hiện tại. Khi ban, token cũ bị vô hiệu ngay; sau unban phải login mới. Đổi/reset password hiện revoke refresh nhưng không có cùng cơ chế tăng securityVersion như ban; không hứa mọi access JWT hết hiệu lực tức thì.

## 8. Lỗi thường gặp

| Thấy gì | Cách xử lý |
|---|---|
| Không đủ stock/giá đổi | Refresh giỏ/PDP, chọn lại quantity và xem tổng server; không nhấn liên tục |
| Coupon hết hạn/quota | Bỏ hoặc chọn mã khác; không giả định preview giữ lượt dùng |
| Không thấy nút return | Kiểm paid/status/mốc giao/hồ sơ đã có; nếu eligibility load lỗi dùng retry |
| Payment còn pending | Kiểm chi tiết/continue nếu còn hợp lệ; không giả lập callback để ép paid |
| Ảnh mờ | Mở popup đúng màu; nếu nguồn nhỏ cần Admin thay ảnh rõ, không chỉ zoom tiếp |
| Phiên hết hạn/lỗi mạng | Đọc thông báo, login khi cần; phân biệt mạng với bị ban |

Nguồn: [App.tsx](../../frontend/src/App.tsx), [CheckoutPage](../../frontend/src/pages/CheckoutPage.tsx), [OrderDetailPage](../../frontend/src/pages/OrderDetailPage.tsx), [ProductDetailPage](../../frontend/src/pages/ProductDetailPage.tsx), [ProductGallery](../../frontend/src/components/ProductGallery.tsx), [OrderReturnService](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderReturnService.java), [OrderCheckoutTransaction](../../backend/src/main/java/com/conglapdev/fashionecommerce/order/service/OrderCheckoutTransaction.java).

# Rà soát Use Case — 12/11/2026

Toàn bộ 14 trang cũ được rà soát và dựng lại; bổ sung trang 15 về gợi ý. Bản trước sửa được lưu nội bộ trong backups/usecase-review-20261112/original-usecase-package.zip.

| Trang cũ | include trước | extend trước | Kết luận |
|---|---:|---:|---|
| Use Case tổng quát | 0 | 0 | Làm lại: cân đối mục tiêu, quan hệ, nguồn và bố cục |
| Phân hệ Customer | 0 | 1 | Làm lại: cân đối mục tiêu, quan hệ, nguồn và bố cục |
| Phân hệ Admin | 0 | 1 | Làm lại: cân đối mục tiêu, quan hệ, nguồn và bố cục |
| Chức năng công khai | 0 | 0 | Làm lại: cân đối mục tiêu, quan hệ, nguồn và bố cục |
| Đăng ký và xác thực | 0 | 0 | Làm lại: cân đối mục tiêu, quan hệ, nguồn và bố cục |
| Tài khoản và địa chỉ | 0 | 0 | Làm lại: cân đối mục tiêu, quan hệ, nguồn và bố cục |
| Giỏ hàng và yêu thích | 0 | 0 | Làm lại: cân đối mục tiêu, quan hệ, nguồn và bố cục |
| Đặt hàng và thanh toán | 1 | 1 | Làm lại: cân đối mục tiêu, quan hệ, nguồn và bố cục |
| Theo dõi đơn và sau mua | 3 | 0 | Làm lại: cân đối mục tiêu, quan hệ, nguồn và bố cục |
| Quản trị sản phẩm | 0 | 0 | Làm lại: cân đối mục tiêu, quan hệ, nguồn và bố cục |
| Tồn kho và mã giảm giá | 0 | 0 | Làm lại: cân đối mục tiêu, quan hệ, nguồn và bố cục |
| Xử lý đơn và trả hàng | 0 | 0 | Làm lại: cân đối mục tiêu, quan hệ, nguồn và bố cục |
| Tài khoản, đánh giá và thông báo | 0 | 0 | Làm lại: cân đối mục tiêu, quan hệ, nguồn và bố cục |
| Báo cáo và quản lý gợi ý | 0 | 1 | Làm lại: cân đối mục tiêu, quan hệ, nguồn và bố cục |

## Giải thích từng quan hệ

| Trang | Quan hệ | Điều kiện / điểm mở rộng | Căn cứ nghiệp vụ |
|---|---|---|---|
| 01-overall | customer → guest «generalization» |  /  | Chuyên biệt hóa vai trò hoặc phương thức; không phải thứ tự thực hiện. |
| 01-overall | register → mail-request «include» |  /  | Luồng đăng ký hợp lệ tạo yêu cầu gửi thư xác minh; không khẳng định thư đã phát thành công. |
| 01-overall | google-login → login «generalization» |  /  | Chuyên biệt hóa vai trò hoặc phương thức; không phải thứ tự thực hiện. |
| 01-overall | detail → browse «extend» | chọn sản phẩm / Mở sản phẩm từ kết quả tra cứu | Bổ sung việc xem chi tiết trong lúc khám phá danh mục. |
| 01-overall | personal → recommend «extend» | đã đăng nhập, có pool cá nhân / Điều chỉnh danh sách theo người dùng | Danh sách nền vẫn phục vụ được khi không có hồ sơ. |
| 01-overall | images → products «extend» | chọn chỉnh sửa ảnh / Biên tập ảnh sản phẩm | Quản lý sản phẩm không bắt buộc thay ảnh trong mọi lần sử dụng. |
| 01-overall | stock → stock-guard «include» |  /  | Mọi thay đổi lượng hàng phải bảo toàn lượng đang giữ. |
| 01-overall | orders → transition «include» |  /  | Mọi lệnh đổi trạng thái phải kiểm tra trạng thái kỳ vọng và chuyển hợp lệ. |
| 01-overall | returns → return-guard «include» |  /  | Quyết định yêu cầu trả phải kiểm tra trạng thái và phiên bản hiện hành. |
| 01-overall | buy → checkout-guard «include» |  /  | Mọi lần đặt hàng phải kiểm tra dữ liệu có thẩm quyền và tính lại tổng tiền. |
| 01-overall | online → buy «extend» | chọn ZaloPay / Khởi tạo phương thức thanh toán | COD hoàn tất đặt đơn mà không cần gọi cổng ZaloPay. |
| 01-overall | coupon → buy «extend» | nhập mã giảm giá / Tính ưu đãi của đơn | Đặt hàng không yêu cầu luôn có mã giảm giá. |
| 01-overall | csv → reports «extend» | chọn xuất CSV / Xuất dữ liệu đang xem | Đọc báo cáo vẫn hoàn chỉnh khi không xuất tệp. |
| 01-overall | cancel → track «extend» | chọn hủy và đủ điều kiện / Tác vụ sau mua trên đơn | Theo dõi đơn không bắt buộc hủy, trả hoặc đánh giá; mỗi tác vụ có điều kiện riêng. |
| 01-overall | return → track «extend» | chọn trả và đủ điều kiện / Tác vụ sau mua trên đơn | Theo dõi đơn không bắt buộc hủy, trả hoặc đánh giá; mỗi tác vụ có điều kiện riêng. |
| 01-overall | review → track «extend» | chọn đánh giá và đủ điều kiện / Tác vụ sau mua trên đơn | Theo dõi đơn không bắt buộc hủy, trả hoặc đánh giá; mỗi tác vụ có điều kiện riêng. |
| 01a-customer-subsystem | update → profile «extend» | chọn cập nhật / Chỉnh sửa hồ sơ | Hành vi bổ sung theo lựa chọn; mục tiêu cơ sở vẫn có ý nghĩa khi không thực hiện nhánh này. |
| 01a-customer-subsystem | address-edit → addresses «extend» | chọn quản lý địa chỉ / Thay đổi sổ địa chỉ | Hành vi bổ sung theo lựa chọn; mục tiêu cơ sở vẫn có ý nghĩa khi không thực hiện nhánh này. |
| 01a-customer-subsystem | wish-edit → wish «extend» | chọn lưu hoặc bỏ / Thay đổi danh sách yêu thích | Hành vi bổ sung theo lựa chọn; mục tiêu cơ sở vẫn có ý nghĩa khi không thực hiện nhánh này. |
| 01a-customer-subsystem | coupon → place «extend» | nhập mã giảm giá / Tính ưu đãi | Hành vi bổ sung theo lựa chọn; mục tiêu cơ sở vẫn có ý nghĩa khi không thực hiện nhánh này. |
| 01a-customer-subsystem | online → place «extend» | chọn ZaloPay / Khởi tạo thanh toán | Hành vi bổ sung theo lựa chọn; mục tiêu cơ sở vẫn có ý nghĩa khi không thực hiện nhánh này. |
| 01a-customer-subsystem | detail → orders «extend» | chọn một đơn / Mở chi tiết đơn | Hành vi bổ sung theo lựa chọn; mục tiêu cơ sở vẫn có ý nghĩa khi không thực hiện nhánh này. |
| 01a-customer-subsystem | cancel → detail «extend» | chọn hủy và đủ điều kiện / Thao tác trên đơn | Hành vi bổ sung theo lựa chọn; mục tiêu cơ sở vẫn có ý nghĩa khi không thực hiện nhánh này. |
| 01a-customer-subsystem | return → detail «extend» | chọn trả và đủ điều kiện / Thao tác trên đơn | Hành vi bổ sung theo lựa chọn; mục tiêu cơ sở vẫn có ý nghĩa khi không thực hiện nhánh này. |
| 01a-customer-subsystem | place → checkout «include» |  /  | Đặt đơn luôn kiểm tra dữ liệu hiện hành và giữ hàng hợp lệ. |
| 01a-customer-subsystem | review → purchase-check «include» |  /  | Đánh giá phải thỏa điều kiện mua và quy tắc chống trùng. |
| 01b-admin-subsystem | stock → reserved «include» |  /  | Không giảm tồn dưới lượng đã giữ. |
| 01b-admin-subsystem | orders → transitions «include» |  /  | Trạng thái mới phải được phép từ trạng thái kỳ vọng. |
| 01b-admin-subsystem | images → catalog «extend» | chọn chỉnh sửa ảnh / Biên tập ảnh | Thao tác được chọn khi xem đối tượng; không bắt thực hiện mọi quyết định trong một lần xem. |
| 01b-admin-subsystem | approve-return → returns «extend» | chọn chấp nhận, hồ sơ hợp lệ / Quyết định hồ sơ trả | Thao tác được chọn khi xem đối tượng; không bắt thực hiện mọi quyết định trong một lần xem. |
| 01b-admin-subsystem | reject-return → returns «extend» | chọn từ chối, hồ sơ hợp lệ / Quyết định hồ sơ trả | Thao tác được chọn khi xem đối tượng; không bắt thực hiện mọi quyết định trong một lần xem. |
| 01b-admin-subsystem | ban → users «extend» | chọn thay đổi trạng thái / Quản lý trạng thái tài khoản | Thao tác được chọn khi xem đối tượng; không bắt thực hiện mọi quyết định trong một lần xem. |
| 01b-admin-subsystem | moderate → reviews «extend» | chọn đánh giá hợp lệ / Ra quyết định kiểm duyệt | Thao tác được chọn khi xem đối tượng; không bắt thực hiện mọi quyết định trong một lần xem. |
| 01b-admin-subsystem | csv → reports «extend» | chọn xuất CSV / Xuất kết quả báo cáo | Thao tác được chọn khi xem đối tượng; không bắt thực hiện mọi quyết định trong một lần xem. |
| 02-public | customer → guest «generalization» |  /  | Chuyên biệt hóa vai trò hoặc phương thức; không phải thứ tự thực hiện. |
| 02-public | search → browse «extend» | nhập tiêu chí tra cứu / Thu hẹp danh sách | Bổ sung hành vi khám phá theo lựa chọn hoặc dữ liệu hiện có. |
| 02-public | detail → browse «extend» | chọn sản phẩm / Mở thông tin sản phẩm | Bổ sung hành vi khám phá theo lựa chọn hoặc dữ liệu hiện có. |
| 02-public | ratings → detail «extend» | chọn xem đánh giá / Khám phá thông tin bổ sung | Bổ sung hành vi khám phá theo lựa chọn hoặc dữ liệu hiện có. |
| 02-public | variant → detail «extend» | chọn biến thể / Chọn lựa chọn mua | Bổ sung hành vi khám phá theo lựa chọn hoặc dữ liệu hiện có. |
| 02-public | recommend → detail «extend» | có sản phẩm gợi ý / Khám phá lựa chọn liên quan | Bổ sung hành vi khám phá theo lựa chọn hoặc dữ liệu hiện có. |
| 03-authentication | register → unique «include» |  /  | Kiểm tra bắt buộc trước khi tạo tài khoản. |
| 03-authentication | register → verification-email «include» |  /  | Luồng đăng ký hợp lệ yêu cầu gửi xác minh, không tự đăng nhập. |
| 03-authentication | verify → verify-token «include» |  /  | Kiểm tra mã và hạn dùng trước khi xác minh. |
| 03-authentication | resend → resend-check «include» |  /  | Chặn gửi lại không đủ điều kiện. |
| 03-authentication | resend → verification-email «include» |  /  | Luồng gửi lại được chấp nhận tạo yêu cầu thư mới. |
| 03-authentication | password → login «generalization» |  /  | Chuyên biệt hóa vai trò hoặc phương thức; không phải thứ tự thực hiện. |
| 03-authentication | google-login → login «generalization» |  /  | Chuyên biệt hóa vai trò hoặc phương thức; không phải thứ tự thực hiện. |
| 03-authentication | password → account-check «include» |  /  | Sau kiểm tra mật khẩu còn kiểm tra trạng thái và email theo chính sách. |
| 03-authentication | google-login → google-check «include» |  /  | Phải xác minh token do Google cấp. |
| 03-authentication | google-login → account-check «include» |  /  | Google hợp lệ không bỏ kiểm tra tài khoản nội bộ. |
| 03-authentication | password → password-check «include» |  /  | Phương thức mật khẩu phải đối chiếu thông tin với giá trị băm. |
| 03-authentication | login → session «include» |  /  | Luồng đăng nhập thành công thiết lập phiên và cấp thông tin truy cập theo chính sách. |
| 03-authentication | merge → login «extend» | có dữ liệu Guest / Sau xác thực thành công | Hợp nhất cố gắng tối đa; lỗi hợp nhất không phủ định phiên đăng nhập đã được cấp. |
| 03-authentication | reset-email → forgot «extend» | tài khoản đủ điều kiện / Xử lý địa chỉ khôi phục | Phản hồi chung không yêu cầu gửi email cho địa chỉ không tồn tại. |
| 03-authentication | reset → reset-token «include» |  /  | Mã phải hợp lệ trước khi đổi mật khẩu. |
| 04-account | edit → view «extend» | chọn chỉnh sửa / Chỉnh sửa thông tin | Người dùng lựa chọn tác vụ bổ sung trong quá trình quản lý thông tin cá nhân. |
| 04-account | avatar → view «extend» | chọn ảnh mới / Quản lý ảnh đại diện | Người dùng lựa chọn tác vụ bổ sung trong quá trình quản lý thông tin cá nhân. |
| 04-account | remove-avatar → view «extend» | có ảnh và chọn xóa / Quản lý ảnh đại diện | Người dùng lựa chọn tác vụ bổ sung trong quá trình quản lý thông tin cá nhân. |
| 04-account | add-address → addresses «extend» | chọn thêm / Quản lý sổ địa chỉ | Người dùng lựa chọn tác vụ bổ sung trong quá trình quản lý thông tin cá nhân. |
| 04-account | edit-address → addresses «extend» | chọn sửa địa chỉ / Quản lý sổ địa chỉ | Người dùng lựa chọn tác vụ bổ sung trong quá trình quản lý thông tin cá nhân. |
| 04-account | remove-address → addresses «extend» | chọn xóa địa chỉ / Quản lý sổ địa chỉ | Người dùng lựa chọn tác vụ bổ sung trong quá trình quản lý thông tin cá nhân. |
| 04-account | avatar → upload «include» |  /  | Đổi ảnh qua tệp tải lên phải lưu ảnh hợp lệ. |
| 04-account | edit-address → ownership «include» |  /  | Không sửa địa chỉ tài khoản khác. |
| 04-account | remove-address → ownership «include» |  /  | Không xóa địa chỉ tài khoản khác. |
| 04-account | password → old-password «include» |  /  | Đổi mật khẩu chủ động cần xác minh mật khẩu hiện tại. |
| 04-account | logout → revoke «include» |  /  | Đăng xuất thu hồi phiên làm mới; không khẳng định mọi access JWT bị vô hiệu ngay. |
| 05-cart-wishlist | customer → guest «generalization» |  /  | Chuyên biệt hóa vai trò hoặc phương thức; không phải thứ tự thực hiện. |
| 05-cart-wishlist | quantity → view «extend» | chọn đổi số lượng / Chỉnh sửa mục giỏ | Xem giỏ vẫn hoàn chỉnh khi không thay đổi số lượng. |
| 05-cart-wishlist | remove → view «extend» | chọn xóa sản phẩm / Chỉnh sửa mục giỏ | Xóa là lựa chọn khi quản lý giỏ, không phải bước bắt buộc. |
| 05-cart-wishlist | add → variant «include» |  /  | Thêm giỏ phải đúng biến thể và số lượng hợp lệ; chưa giữ kho. |
| 05-cart-wishlist | quantity → variant «include» |  /  | Thay đổi số lượng phải được kiểm tra. |
| 05-cart-wishlist | wish-remove → wish «extend» | chọn bỏ sản phẩm / Quản lý yêu thích | Xem danh sách không bắt buộc bỏ sản phẩm. |
| 05-cart-wishlist | wish-add → wish-check «include» |  /  | Chỉ lưu sản phẩm hợp lệ theo quy tắc dịch vụ. |
| 05-cart-wishlist | rec → exclusion «include» |  /  | Gợi ý theo giỏ không đưa lại sản phẩm thuộc tập giỏ đầy đủ. |
| 06-checkout | cod → place «generalization» |  /  | Chuyên biệt hóa vai trò hoặc phương thức; không phải thứ tự thực hiện. |
| 06-checkout | online → place «generalization» |  /  | Chuyên biệt hóa vai trò hoặc phương thức; không phải thứ tự thực hiện. |
| 06-checkout | place → cart-check «include» |  /  | Luôn đọc giỏ của principal và địa chỉ thuộc tài khoản. |
| 06-checkout | place → totals «include» |  /  | Không tin giá hoặc tổng tiền từ trình duyệt. |
| 06-checkout | place → reserve «include» |  /  | Luồng đặt đơn thành công luôn giữ lượng hàng đủ điều kiện. |
| 06-checkout | place → snapshot «include» |  /  | Luôn ghi nhận thông tin đơn và dòng hàng tại thời điểm mua. |
| 06-checkout | coupon → place «extend» | có mã giảm giá / Tính ưu đãi trước khi lưu đơn | Đơn không dùng mã vẫn hoàn tất. |
| 06-checkout | coupon → coupon-check «include» |  /  | Có mã phải kiểm tra điều kiện và giới hạn sử dụng. |
| 06-checkout | online → start-payment «include» |  /  | Đặt đơn theo phương thức này cần tạo phiên thanh toán với nhà cung cấp. |
| 06-checkout | result → verify «include» |  /  | Kết quả trình duyệt phải được xác minh/đối chiếu. |
| 06-checkout | callback → verify «include» |  /  | Phải kiểm tra chữ ký và đối chiếu trạng thái; không tin payload tùy ý. |
| 06-checkout | resume → resume-check «include» |  /  | Chỉ tiếp tục đơn chờ thuộc tài khoản và còn hợp lệ. |
| 06-checkout | resume → start-payment «include» |  /  | Luồng tiếp tục hợp lệ nhận thông tin thanh toán theo quy tắc cổng. |
| 07-order-after-sale | detail → list «extend» | chọn một đơn / Mở chi tiết đơn | Danh sách vẫn có ý nghĩa khi không chọn đơn. |
| 07-order-after-sale | history → detail «extend» | chọn xem lịch sử / Tra cứu xử lý đơn | Lịch sử là phần xem bổ sung. |
| 07-order-after-sale | cancel → detail «extend» | chọn hủy đơn / Thực hiện tác vụ sau mua | Hủy phải qua kiểm tra nghiệp vụ, không tự được phép vì đang xem đơn. |
| 07-order-after-sale | return → detail «extend» | chọn yêu cầu trả / Thực hiện tác vụ sau mua | Yêu cầu trả là mục tiêu có điều kiện, không bắt buộc khi theo dõi đơn. |
| 07-order-after-sale | detail → ownership «include» |  /  | Các tác vụ chỉ truy cập đơn của principal. |
| 07-order-after-sale | cancel → ownership «include» |  /  | Các tác vụ chỉ truy cập đơn của principal. |
| 07-order-after-sale | return → ownership «include» |  /  | Các tác vụ chỉ truy cập đơn của principal. |
| 07-order-after-sale | cancel → cancel-guard «include» |  /  | Chỉ cho phép trạng thái đủ điều kiện. |
| 07-order-after-sale | cancel → release «include» |  /  | Luồng hủy hợp lệ giải phóng phần hàng đang giữ theo giao dịch. |
| 07-order-after-sale | return → return-guard «include» |  /  | Phải thỏa trạng thái, thời hạn và không xung đột yêu cầu. |
| 07-order-after-sale | review → bought «include» |  /  | Đánh giá cần chứng cứ giao dịch đủ điều kiện và chống trùng. |
| 08-admin-catalog | detail → list «extend» | chọn sản phẩm / Mở chi tiết quản trị | Là một lựa chọn nghiệp vụ; không bắt thực hiện mọi thao tác trong một lần quản lý. |
| 08-admin-catalog | publish → detail «extend» | chọn đổi trạng thái bán / Quản lý trạng thái bán | Là một lựa chọn nghiệp vụ; không bắt thực hiện mọi thao tác trong một lần quản lý. |
| 08-admin-catalog | retire → detail «extend» | chọn ngừng hẳn / Quản lý trạng thái bán | Là một lựa chọn nghiệp vụ; không bắt thực hiện mọi thao tác trong một lần quản lý. |
| 08-admin-catalog | retire-variant → detail «extend» | chọn ngừng biến thể / Quản lý lựa chọn bán | Là một lựa chọn nghiệp vụ; không bắt thực hiện mọi thao tác trong một lần quản lý. |
| 08-admin-catalog | upload → images «extend» | chọn tải ảnh / Biên tập bộ ảnh | Là một lựa chọn nghiệp vụ; không bắt thực hiện mọi thao tác trong một lần quản lý. |
| 08-admin-catalog | delete-image → images «extend» | chọn xóa ảnh / Biên tập bộ ảnh | Là một lựa chọn nghiệp vụ; không bắt thực hiện mọi thao tác trong một lần quản lý. |
| 08-admin-catalog | create → validation «include» |  /  | Sản phẩm phải dùng dữ liệu và tham chiếu hợp lệ. |
| 08-admin-catalog | edit → validation «include» |  /  | Mọi lần cập nhật phải giữ điều kiện dữ liệu. |
| 08-admin-catalog | variant → sku «include» |  /  | Các thao tác ghi biến thể phải giữ SKU/thuộc tính hợp lệ. |
| 09-admin-stock-coupon | adjust → stock «extend» | chọn cập nhật tồn / Điều chỉnh tồn kho | Hành vi bổ sung có lựa chọn; quy tắc nghiệp vụ vẫn được kiểm tra tại máy chủ. |
| 09-admin-stock-coupon | detail → coupons «extend» | chọn một mã / Mở chi tiết mã | Hành vi bổ sung có lựa chọn; quy tắc nghiệp vụ vẫn được kiểm tra tại máy chủ. |
| 09-admin-stock-coupon | edit → detail «extend» | chọn chỉnh sửa / Quản lý mã giảm giá | Hành vi bổ sung có lựa chọn; quy tắc nghiệp vụ vẫn được kiểm tra tại máy chủ. |
| 09-admin-stock-coupon | delete → detail «extend» | chọn xóa mã / Quản lý mã giảm giá | Hành vi bổ sung có lựa chọn; quy tắc nghiệp vụ vẫn được kiểm tra tại máy chủ. |
| 09-admin-stock-coupon | active → detail «extend» | chọn đổi hiệu lực / Quản lý mã giảm giá | Hành vi bổ sung có lựa chọn; quy tắc nghiệp vụ vẫn được kiểm tra tại máy chủ. |
| 09-admin-stock-coupon | adjust → reserved «include» |  /  | Lượng hàng không được thấp hơn phần đã giữ. |
| 09-admin-stock-coupon | create → validation «include» |  /  | Mã mới phải hợp lệ về định dạng, thời gian và hạn mức. |
| 09-admin-stock-coupon | edit → validation «include» |  /  | Sửa mã không bỏ kiểm tra dữ liệu. |
| 10-admin-order-return | detail → orders «extend» | chọn một đơn / Mở chi tiết đơn | Chỉ thực hiện khi có lựa chọn và điều kiện phù hợp; không phải chuỗi trạng thái bắt buộc trong mỗi lần xem. |
| 10-admin-order-return | confirm → detail «extend» | chọn xác nhận đơn / Ra lệnh xử lý đơn | Chỉ thực hiện khi có lựa chọn và điều kiện phù hợp; không phải chuỗi trạng thái bắt buộc trong mỗi lần xem. |
| 10-admin-order-return | shipping → detail «extend» | chọn cập nhật giao hàng / Ra lệnh xử lý đơn | Chỉ thực hiện khi có lựa chọn và điều kiện phù hợp; không phải chuỗi trạng thái bắt buộc trong mỗi lần xem. |
| 10-admin-order-return | delivered → detail «extend» | xác nhận đã giao / Ra lệnh xử lý đơn | Chỉ thực hiện khi có lựa chọn và điều kiện phù hợp; không phải chuỗi trạng thái bắt buộc trong mỗi lần xem. |
| 10-admin-order-return | cancel → detail «extend» | chọn hủy và nhập lý do / Ra lệnh xử lý đơn | Chỉ thực hiện khi có lựa chọn và điều kiện phù hợp; không phải chuỗi trạng thái bắt buộc trong mỗi lần xem. |
| 10-admin-order-return | return-detail → returns «extend» | chọn một yêu cầu / Mở hồ sơ trả | Chỉ thực hiện khi có lựa chọn và điều kiện phù hợp; không phải chuỗi trạng thái bắt buộc trong mỗi lần xem. |
| 10-admin-order-return | approve → return-detail «extend» | chọn chấp nhận / Ra quyết định trả | Chỉ thực hiện khi có lựa chọn và điều kiện phù hợp; không phải chuỗi trạng thái bắt buộc trong mỗi lần xem. |
| 10-admin-order-return | reject → return-detail «extend» | chọn từ chối, có lý do / Ra quyết định trả | Chỉ thực hiện khi có lựa chọn và điều kiện phù hợp; không phải chuỗi trạng thái bắt buộc trong mỗi lần xem. |
| 10-admin-order-return | coupon → approve «extend» | đơn có mã cần khôi phục / Khôi phục quyền lợi mã | Chỉ thực hiện khi có lựa chọn và điều kiện phù hợp; không phải chuỗi trạng thái bắt buộc trong mỗi lần xem. |
| 10-admin-order-return | confirm → transition «include» |  /  | Phải phát hiện lệnh từ trạng thái cũ hoặc chuyển không hợp lệ. |
| 10-admin-order-return | shipping → transition «include» |  /  | Phải phát hiện lệnh từ trạng thái cũ hoặc chuyển không hợp lệ. |
| 10-admin-order-return | delivered → transition «include» |  /  | Phải phát hiện lệnh từ trạng thái cũ hoặc chuyển không hợp lệ. |
| 10-admin-order-return | cancel → transition «include» |  /  | Phải phát hiện lệnh từ trạng thái cũ hoặc chuyển không hợp lệ. |
| 10-admin-order-return | delivered → consume «include» |  /  | Luồng giao thành công tiêu thụ lượng đã giữ đúng một lần. |
| 10-admin-order-return | cancel → release «include» |  /  | Hủy đơn giải phóng lượng đang giữ theo quy tắc. |
| 10-admin-order-return | approve → version «include» |  /  | Chỉ ra quyết định trên hồ sơ hiện hành. |
| 10-admin-order-return | reject → version «include» |  /  | Từ chối cũng phải phát hiện quyết định cạnh tranh. |
| 10-admin-order-return | approve → restock «include» |  /  | Chấp nhận trả hoàn lượng đã tiêu thụ theo chứng từ trả; không tự chuyển tiền hoàn. |
| 11-admin-user-review | user-detail → users «extend» | chọn người dùng / Mở hồ sơ người dùng | Người dùng chủ động chọn hành vi bổ sung khi xem danh sách/chi tiết. |
| 11-admin-user-review | ban → user-detail «extend» | chọn khóa và có lý do / Quản lý trạng thái tài khoản | Người dùng chủ động chọn hành vi bổ sung khi xem danh sách/chi tiết. |
| 11-admin-user-review | unban → user-detail «extend» | chọn mở khóa / Quản lý trạng thái tài khoản | Người dùng chủ động chọn hành vi bổ sung khi xem danh sách/chi tiết. |
| 11-admin-user-review | review-detail → reviews «extend» | chọn đánh giá / Mở nội dung đánh giá | Người dùng chủ động chọn hành vi bổ sung khi xem danh sách/chi tiết. |
| 11-admin-user-review | approve → review-detail «extend» | chọn phê duyệt / Ra quyết định kiểm duyệt | Người dùng chủ động chọn hành vi bổ sung khi xem danh sách/chi tiết. |
| 11-admin-user-review | reject → review-detail «extend» | chọn từ chối / Ra quyết định kiểm duyệt | Người dùng chủ động chọn hành vi bổ sung khi xem danh sách/chi tiết. |
| 11-admin-user-review | open → notifications «extend» | chọn thông báo có đích / Đi tới công việc liên quan | Người dùng chủ động chọn hành vi bổ sung khi xem danh sách/chi tiết. |
| 11-admin-user-review | read → notifications «extend» | chọn đánh dấu đã đọc / Cập nhật tình trạng đọc | Người dùng chủ động chọn hành vi bổ sung khi xem danh sách/chi tiết. |
| 11-admin-user-review | ban → security «include» |  /  | Mọi thay đổi trạng thái phải giữ quy tắc tài khoản và làm cũ phiên không phù hợp. |
| 11-admin-user-review | unban → security «include» |  /  | Mọi thay đổi trạng thái phải giữ quy tắc tài khoản và làm cũ phiên không phù hợp. |
| 11-admin-user-review | approve → review-check «include» |  /  | Quyết định phải hợp lệ với đánh giá hiện tại. |
| 11-admin-user-review | reject → review-check «include» |  /  | Quyết định phải hợp lệ với đánh giá hiện tại. |
| 11-admin-user-review | read → ownership «include» |  /  | Không cập nhật thông báo thuộc người nhận khác. |
| 12-admin-reports | business → range «include» |  /  | Báo cáo cần kỳ thời gian và mốc dữ liệu nhất quán. |
| 12-admin-reports | metrics → cohort «include» |  /  | Số đo phải dùng cohort và cặp hiển thị/nhấp hợp lệ. |
| 12-admin-reports | compute → compute-check «include» |  /  | Không nhận yêu cầu tính chồng trái quy tắc. |
| 12-admin-reports | csv → business «extend» | chọn xuất CSV / Xuất dữ liệu đang xem | Đọc thông tin không bắt buộc thực hiện thao tác bổ sung. |
| 12-admin-reports | breakdown → business «extend» | chọn phân tích chi tiết / Khám phá số liệu | Đọc thông tin không bắt buộc thực hiện thao tác bổ sung. |
| 12-admin-reports | placement → metrics «extend» | chọn vị trí hoặc sản phẩm / Phân tích hiệu quả hiển thị | Đọc thông tin không bắt buộc thực hiện thao tác bổ sung. |
| 12-admin-reports | compute → user «extend» | chọn làm mới gợi ý / Làm mới hồ sơ gợi ý | Đọc thông tin không bắt buộc thực hiện thao tác bổ sung. |
| 13-recommendation | customer → guest «generalization» |  /  | Chuyên biệt hóa vai trò hoặc phương thức; không phải thứ tự thực hiện. |
| 13-recommendation | home → base «generalization» |  /  | Chuyên biệt hóa vai trò hoặc phương thức; không phải thứ tự thực hiện. |
| 13-recommendation | pdp → base «generalization» |  /  | Chuyên biệt hóa vai trò hoặc phương thức; không phải thứ tự thực hiện. |
| 13-recommendation | cart → base «generalization» |  /  | Chuyên biệt hóa vai trò hoặc phương thức; không phải thứ tự thực hiện. |
| 13-recommendation | base → eligible «include» |  /  | Danh sách không được vượt ràng buộc bán và khả dụng. |
| 13-recommendation | base → rank «include» |  /  | Luồng phục vụ phối hợp ngữ cảnh và lựa chọn danh sách theo vị trí. |
| 13-recommendation | cart → exclusion «include» |  /  | Tập loại trừ dùng toàn bộ giỏ, không chỉ phần ngữ cảnh giới hạn. |
| 13-recommendation | personal → base «extend» | có pool cá nhân hợp lệ / Chọn nguồn danh sách | Nguồn cá nhân là phần bổ sung; không yêu cầu mọi khách phải có hồ sơ. |
| 13-recommendation | fallback → base «extend» | thiếu nguồn cá nhân phù hợp / Chọn nguồn danh sách | Danh sách vẫn phục vụ cho người mới và Guest theo nguồn sẵn có. |
| 13-recommendation | session → rank «extend» | có phiên hoặc ngữ cảnh giỏ / Điều chỉnh ý định gần đây | Thiếu ngữ cảnh phù hợp vẫn có thể xếp hạng theo điểm cơ sở. |
| 13-recommendation | metrics → telemetry-check «include» |  /  | Chỉ Customer đủ điều kiện; Admin và Guest không thuộc cohort ghi này. |

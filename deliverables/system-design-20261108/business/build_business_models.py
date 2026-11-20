"""Prepare business-oriented diagrams and report metadata."""
from pathlib import Path
import json

BASE = Path(__file__).resolve().parent
STYLE = '''skinparam defaultFontName Arial
skinparam defaultFontSize 14
skinparam shadowing false
skinparam linetype ortho
skinparam packageStyle rectangle
skinparam usecaseBackgroundColor #F8FAFC
skinparam rectangleBackgroundColor #EFF6FF
skinparam ArrowColor #475569
'''
sections = []


def emit(number, slug, title, diagram, purpose, components, assessment, limits=''):
    file = f'{number:02d}-{slug}.puml'
    (BASE/file).write_text(diagram.strip()+'\n', encoding='utf-8')
    sections.append({'id':f'B{number:02d}','title':title,'file':file,
                     'purpose':purpose,'components':components,
                     'assessment':assessment,'limits':limits})


emit(1,'context-dfd','Sơ đồ ngữ cảnh hệ thống', r'''@startuml
title Sơ đồ ngữ cảnh hệ thống HCL Fashion
'''+STYLE+r'''
left to right direction
rectangle "Khách vãng lai" as Guest
rectangle "Khách hàng thành viên" as Customer
rectangle "Quản trị viên" as Admin
circle "0\nHỆ THỐNG\nHCL FASHION" as System
rectangle "Cổng thanh toán\nZaloPay" as Payment
rectangle "Dịch vụ\nthư điện tử" as Email
rectangle "Dịch vụ xác thực\nGoogle" as Google
Guest --> System : Tiêu chí sản phẩm; thông tin đăng ký;\nthông tin đăng nhập; giỏ hàng
System --> Guest : Danh sách và chi tiết sản phẩm;\nkết quả xác thực; gợi ý sản phẩm
Customer --> System : Thông tin tài khoản; thông tin đặt hàng;\nyêu cầu trả hàng; nội dung đánh giá
System --> Customer : Hồ sơ; thông tin đơn hàng;\nkết quả thanh toán; kết quả trả hàng
Admin --> System : Dữ liệu quản trị; điều kiện báo cáo;\nquyết định xử lý nghiệp vụ
System --> Admin : Danh sách nghiệp vụ; báo cáo;\nthông báo cần xử lý
System --> Payment : Thông tin giao dịch;\nthông tin tra soát thanh toán
Payment --> System : Thông tin giao dịch khởi tạo;\nkết quả thanh toán đã xác thực
System --> Email : Địa chỉ nhận; nội dung thư
Email --> System : Kết quả tiếp nhận gửi thư
Google --> System : Thông tin định danh có chữ ký
System --> Google : Thông tin phục vụ kiểm tra định danh
@enduml''',
'Xác định ranh giới hệ thống, các tác nhân ngoài và các nhóm thông tin trao đổi. Toàn bộ xử lý bên trong được biểu diễn bằng một tiến trình duy nhất.',
[['Tiến trình 0','Toàn bộ hệ thống bán hàng HCL Fashion.'],['Khách vãng lai','Tra cứu, đăng ký, đăng nhập và sử dụng giỏ hàng chưa gắn tài khoản.'],['Khách hàng thành viên','Thực hiện mua hàng và quản lý dữ liệu thuộc tài khoản.'],['Quản trị viên','Cung cấp dữ liệu quản trị, quyết định xử lý và khai thác báo cáo.'],['ZaloPay','Tiếp nhận giao dịch và cung cấp kết quả thanh toán.'],['Thư điện tử; Google','Hai dịch vụ ngoài hỗ trợ thông báo và xác thực định danh.']],
'Ranh giới rõ ràng giúp phân biệt dữ liệu do người dùng cung cấp với kết quả do dịch vụ ngoài xác nhận. Luồng mang tên dữ liệu, không mô tả lời gọi xử lý.',
'Sử dụng quy ước Yourdon–DeMarco: hình tròn là tiến trình, hình chữ nhật là tác nhân ngoài. Không có kho dữ liệu ở mức ngữ cảnh. Luồng Google mô tả quan hệ định danh ở mức lôgic, không yêu cầu giao tiếp mạng mới cho từng lần đăng nhập; kết quả tiếp nhận thư không đồng nghĩa người nhận đã đọc thư.')

emit(2,'bfd-overview','Sơ đồ phân rã chức năng tổng thể', r'''@startwbs
title Phân rã chức năng tổng thể HCL Fashion
skinparam defaultFontName Arial
skinparam defaultFontSize 14
skinparam shadowing false
* Hệ thống HCL Fashion
** 1. Khối người dùng
*** 1.1. Xác thực và quản lý tài khoản
*** 1.2. Tra cứu và lựa chọn sản phẩm
*** 1.3. Quản lý giỏ hàng và yêu thích
*** 1.4. Đặt hàng và thanh toán
*** 1.5. Theo dõi đơn hàng và trả hàng
*** 1.6. Đánh giá và tiếp nhận gợi ý
** 2. Khối quản trị
*** 2.1. Quản trị sản phẩm
*** 2.2. Quản lý tồn kho và mã giảm giá
*** 2.3. Xử lý đơn hàng và trả hàng
*** 2.4. Quản lý người dùng và đánh giá
*** 2.5. Thống kê và giám sát gợi ý
*** 2.6. Theo dõi thông báo vận hành
@endwbs''',
'Thiết lập cấu trúc chức năng có thứ bậc, phân định hai khối người dùng và quản trị. Các nhánh chi tiết được triển khai ở hai sơ đồ tiếp theo.',
[['Mức hệ thống','Hệ thống HCL Fashion.'],['Khối người dùng','Các hoạt động trước, trong và sau mua hàng.'],['Khối quản trị','Quản trị dữ liệu, thực hiện nghiệp vụ và giám sát hoạt động.'],['Nhánh chức năng','Một nhóm công việc cùng mục đích nghiệp vụ.']],
'Cây phân rã cho phép kiểm tra phạm vi theo từng khối mà không trộn lẫn tác vụ phát triển phần mềm với chức năng của hệ thống.',
'Đường nối thể hiện quan hệ bao hàm chức năng, không phải thứ tự xử lý hoặc luồng dữ liệu. Cấp khối là cấp tổ chức phạm vi; mức 0–1–2 của từng khối được chi tiết hóa bên dưới.')

emit(3,'bfd-storefront','Phân rã chức năng khối người dùng', r'''@startwbs
title Khối người dùng — mức 0, mức 1 và mức 2
skinparam defaultFontName Arial
skinparam defaultFontSize 14
skinparam shadowing false
* 1. Khối người dùng
** 1.1. Xác thực và\nquản lý tài khoản
*** Đăng ký; xác minh email
*** Đăng nhập; đăng xuất
*** Khôi phục; đổi mật khẩu
*** Cập nhật hồ sơ; ảnh đại diện
*** Quản lý địa chỉ nhận hàng
** 1.2. Tra cứu và\nlựa chọn sản phẩm
*** Xem danh sách sản phẩm
*** Tìm kiếm; lọc; sắp xếp
*** Xem thông tin và hình ảnh
*** Chọn màu sắc; kích cỡ
*** Xem lại sản phẩm đã xem
** 1.3. Quản lý giỏ hàng\nvà yêu thích
*** Thêm; sửa số lượng; xóa hàng
*** Xem giỏ hàng và tạm tính
*** Gộp giỏ hàng khi đăng nhập
*** Lưu; bỏ sản phẩm yêu thích
** 1.4. Đặt hàng\nvà thanh toán
*** Chọn địa chỉ; ghi chú đơn
*** Kiểm tra mã giảm giá
*** Xác nhận đặt hàng
*** Trả tiền khi nhận hàng
*** Thanh toán qua ZaloPay
*** Xem; tiếp tục thanh toán
** 1.5. Theo dõi đơn hàng\nvà trả hàng
*** Xem đơn hàng; lịch sử xử lý
*** Hủy đơn đủ điều kiện
*** Yêu cầu trả toàn bộ đơn
*** Xem kết quả trả hàng
** 1.6. Đánh giá và\ntiếp nhận gợi ý
*** Đánh giá sản phẩm đã mua
*** Xem đánh giá được duyệt
*** Nhận gợi ý trên trang chủ
*** Nhận gợi ý theo sản phẩm
*** Nhận gợi ý theo giỏ hàng
*** Xem sản phẩm bán chạy
@endwbs''',
'Phân rã khối người dùng từ phạm vi chung đến các nghiệp vụ lớn và chức năng chi tiết, bao quát khách vãng lai và khách hàng thành viên.',
[['Mức 0','Khối người dùng.'],['Mức 1','Sáu nhóm từ quản lý tài khoản đến đánh giá và gợi ý.'],['Mức 2','Các chức năng thực hiện mục tiêu mua sắm cụ thể.'],['Giỏ hàng; lịch sử xem','Có thể sử dụng trước đăng nhập; quyền và cách lưu phụ thuộc trạng thái tài khoản.']],
'Phân rã theo hành trình mua sắm làm rõ chức năng trước mua, giao dịch và sau mua. Gợi ý sản phẩm được xem là tiện ích hỗ trợ, không phải điều kiện để đặt hàng.',
'Khách vãng lai phải đăng nhập trước khi đặt hàng. Mô hình không bổ sung xác thực OTP, theo dõi vận đơn của hãng vận chuyển hay phát hành hóa đơn điện tử.')

emit(4,'bfd-admin','Phân rã chức năng khối quản trị', r'''@startwbs
title Khối quản trị — mức 0, mức 1 và mức 2
skinparam defaultFontName Arial
skinparam defaultFontSize 14
skinparam shadowing false
* 2. Khối quản trị
** 2.1. Quản trị\nsản phẩm
*** Tra cứu; thêm; sửa sản phẩm
*** Quản lý ảnh; màu sắc; kích cỡ
*** Mở bán; ngừng bán
*** Quản lý danh mục
*** Quản lý thương hiệu; nhãn
** 2.2. Quản lý tồn kho\nvà mã giảm giá
*** Tra cứu; điều chỉnh tồn kho
*** Theo dõi hàng sắp hết
*** Tạo; sửa mã giảm giá
*** Thiết lập điều kiện; thời hạn
*** Bật; tắt; theo dõi lượt dùng
** 2.3. Xử lý đơn hàng\nvà trả hàng
*** Tra cứu; xác nhận đơn
*** Chuẩn bị; giao; hoàn tất
*** Xác nhận thu tiền khi giao
*** Hủy đơn; ghi lý do
*** Duyệt; từ chối yêu cầu trả
*** Hoàn kho; điều chỉnh lượt mã
** 2.4. Quản lý người dùng\nvà đánh giá
*** Tra cứu tài khoản; lịch sử đơn
*** Khóa; mở khóa tài khoản
*** Xem lịch sử trạng thái
*** Tra cứu đánh giá cần duyệt
*** Duyệt; từ chối đánh giá
** 2.5. Thống kê và\ngiám sát gợi ý
*** Tổng hợp doanh thu; đơn hàng
*** Thống kê sản phẩm; khách hàng
*** Lọc thời gian; xuất báo cáo
*** Thống kê hiển thị; nhấp gợi ý
*** Cập nhật gợi ý cho khách hàng
** 2.6. Theo dõi\nthông báo vận hành
*** Tiếp nhận thông báo cần xử lý
*** Xem nội dung; mở nghiệp vụ
*** Lọc thông báo chưa đọc
*** Đánh dấu đã đọc
*** Xem số thông báo chưa đọc
@endwbs''',
'Làm rõ phạm vi điều hành cửa hàng từ quản trị dữ liệu đến xử lý giao dịch, giám sát và tiếp nhận cảnh báo.',
[['Mức 0','Khối quản trị.'],['Mức 1','Sáu nhóm quản trị dữ liệu, giao dịch và vận hành.'],['Mức 2','Các chức năng quản trị chi tiết theo quyền truy cập.'],['Thông báo vận hành','Gắn với đơn cần xử lý, yêu cầu trả hàng, đánh giá chờ duyệt và tồn kho thấp.']],
'Chức năng điều chỉnh kho, xử lý đơn và trả hàng được tách biệt để tránh nhầm lẫn giữa dữ liệu tồn kho và trạng thái thực hiện đơn. Thông báo hỗ trợ điều hướng tới công việc cần xử lý.',
'Chấp nhận trả hàng không tự động chuyển tiền hoàn trả qua cổng thanh toán. Mô hình hiện tại không có quản lý nhà cung cấp, phiếu nhập kho hoặc nhiều cửa hàng.')

emit(5,'usecase-overall','Sơ đồ ca sử dụng tổng quan', r'''@startuml
title Các ca sử dụng tổng quan của HCL Fashion
'''+STYLE+r'''
left to right direction
actor "Khách vãng lai" as Guest
actor "Khách hàng\nthành viên" as Customer
actor "Quản trị viên" as Admin
actor "ZaloPay" as ZaloPay
actor "Dịch vụ\nthư điện tử" as Email
actor "Google" as Google
rectangle "HỆ THỐNG HCL FASHION" {
 usecase "Xác thực và quản lý\ntài khoản cá nhân" as Account
 usecase "Tra cứu sản phẩm;\nquản lý giỏ hàng" as Shopping
 usecase "Đặt hàng và\nthanh toán" as Checkout
 usecase "Theo dõi đơn;\nyêu cầu trả hàng" as Orders
 usecase "Nhận gợi ý sản phẩm" as Experience
 usecase "Đánh giá sản phẩm đã mua" as Review
 usecase "Quản trị sản phẩm;\nkho; mã giảm giá" as Catalog
 usecase "Xử lý đơn hàng;\ntrả hàng" as Fulfillment
 usecase "Quản lý người dùng;\nkiểm duyệt đánh giá" as Governance
 usecase "Khai thác báo cáo;\ntheo dõi thông báo" as Reporting
}
Guest -- Account
Guest -- Shopping
Guest -- Experience
Customer -- Account
Customer -- Shopping
Customer -- Checkout
Customer -- Orders
Customer -- Experience
Customer -- Review
Admin -- Account
Admin -- Catalog
Admin -- Fulfillment
Admin -- Governance
Admin -- Reporting
ZaloPay -- Checkout
Google -- Account
Email -- Account
Email -- Fulfillment
@enduml''',
'Cung cấp góc nhìn phạm vi và tác nhân trước khi đi vào ca sử dụng chi tiết của từng phân hệ.',
[['Khách vãng lai','Tra cứu, giỏ hàng và nhận gợi ý chưa yêu cầu tài khoản.'],['Khách hàng thành viên','Thực hiện đặt hàng, theo dõi đơn, gửi trả hàng và đánh giá.'],['Quản trị viên','Quản trị và quyết định xử lý các nghiệp vụ được phân quyền.'],['Dịch vụ ngoài','Google hỗ trợ định danh; ZaloPay xử lý thanh toán; thư điện tử chuyển thông báo.']],
'Tách người sử dụng và dịch vụ hỗ trợ làm rõ trách nhiệm tại ranh giới hệ thống. Các mục trên là nhóm mục tiêu; quan hệ bắt buộc và mở rộng được thể hiện ở sơ đồ chi tiết.',
'Không suy diễn khách vãng lai có quyền đặt hàng hoặc quản trị viên có quyền thay mặt khách sử dụng mọi dữ liệu cá nhân. “Hệ thống” không được vẽ như một tác nhân đứng ngoài chính nó.')

emit(6,'usecase-account','Ca sử dụng xác thực và tài khoản', r'''@startuml
title Phân hệ xác thực và tài khoản
'''+STYLE+r'''
left to right direction
actor "Khách vãng lai" as Guest
actor "Người dùng\nđã đăng nhập" as User
actor "Google" as Google
actor "Dịch vụ\nthư điện tử" as Email
rectangle "XÁC THỰC VÀ TÀI KHOẢN" {
 usecase "UC01 Đăng ký tài khoản" as Register
 usecase "UC02 Xác minh email" as Verify
 usecase "UC03 Đăng nhập\nbằng mật khẩu" as Password
 usecase "UC04 Đăng nhập\nbằng Google" as Federated
 usecase "UC05 Đăng xuất" as Logout
 usecase "UC06 Khôi phục mật khẩu" as Reset
 usecase "Kiểm tra liên kết\nkhôi phục" as CheckReset
 usecase "UC07 Cập nhật hồ sơ\nvà ảnh đại diện" as Profile
 usecase "UC08 Quản lý địa chỉ\nnhận hàng" as Address
 usecase "UC09 Đổi mật khẩu" as Change
 usecase "UC10 Gửi lại thư\nxác minh" as Resend
}
Guest -- Register
Guest -- Verify
Guest -- Password
Guest -- Federated
Guest -- Reset
Guest -- Resend
User -- Logout
User -- Profile
User -- Address
User -- Change
Google -- Federated
Email -- Register
Email -- Reset
Email -- Change
Email -- Resend
Reset ..> CheckReset : <<include>>
Resend ..> Verify : <<extend>>\n[liên kết hết hạn hoặc chưa nhận thư]
@enduml''',
'Mô tả mục tiêu đăng ký, xác thực và quản lý dữ liệu cá nhân; phân biệt hai hình thức đăng nhập hiện có.',
[['Khách vãng lai','Chưa có phiên đăng nhập hợp lệ.'],['Người dùng đã đăng nhập','Khách hàng hoặc quản trị viên thao tác trên hồ sơ của chính mình.'],['«include»','Khôi phục mật khẩu luôn kiểm tra liên kết trước khi cho phép thay đổi.'],['«extend»','Gửi lại thư là nhánh bổ sung khi quá trình xác minh không thể tiếp tục với thư cũ.']],
'Quy trình xác minh email được tách khỏi đăng ký để phản ánh việc người dùng mở thư ở một thời điểm khác. Cập nhật hồ sơ không trao quyền cập nhật hồ sơ của người khác.',
'Đăng nhập hiện có bằng mật khẩu hoặc Google; không mô tả OTP. Gửi lại thư cũng có thể được khởi tạo trực tiếp, không bắt buộc phải hoàn tất ca xác minh trước đó. Bảo vệ phiên và kiểm tra quyền là điều kiện chung, không nhân bản thành quan hệ bao hàm ở mọi ca sử dụng.')

emit(7,'usecase-shopping','Ca sử dụng mua sắm, thanh toán và đơn hàng', r'''@startuml
title Phân hệ mua sắm, thanh toán và đơn hàng
'''+STYLE+r'''
left to right direction
actor "Người mua" as Buyer
actor "Khách vãng lai" as Guest
actor "Khách hàng\nthành viên" as Customer
actor "ZaloPay" as Payment
Guest --|> Buyer
Customer --|> Buyer
rectangle "MUA SẮM VÀ GIAO DỊCH" {
 usecase "UC11 Tra cứu sản phẩm" as Search
 usecase "UC12 Xem chi tiết sản phẩm" as Detail
 usecase "UC13 Quản lý giỏ hàng" as Cart
 usecase "UC14 Quản lý yêu thích" as Wish
 usecase "UC15 Xem lịch sử sản phẩm" as History
 usecase "UC16 Nhận gợi ý sản phẩm" as Rec
 usecase "UC17 Xem sản phẩm bán chạy" as Best
 usecase "UC18 Đặt hàng" as Order
 usecase "Kiểm tra giá và tồn kho" as Validate
 usecase "UC19 Sử dụng mã giảm giá" as Coupon
 usecase "UC20 Trả tiền khi nhận hàng" as COD
 usecase "UC21 Thanh toán qua ZaloPay" as Online
 usecase "UC22 Xem; tiếp tục thanh toán" as Resume
 usecase "UC23 Theo dõi đơn hàng" as Track
 usecase "UC24 Hủy đơn hàng" as Cancel
 usecase "UC25 Yêu cầu trả hàng" as Return
 usecase "UC26 Đánh giá sản phẩm" as Review
}
Buyer -- Search
Buyer -- Detail
Buyer -- Cart
Buyer -- History
Buyer -- Rec
Buyer -- Best
Customer -- Wish
Customer -- Order
Customer -- COD
Customer -- Online
Customer -- Resume
Customer -- Track
Customer -- Cancel
Customer -- Return
Customer -- Review
Payment -- Online
Payment -- Resume
Order ..> Validate : <<include>>
Coupon ..> Order : <<extend>>\n[có mã giảm giá]
COD --|> Order
Online --|> Order
@enduml''',
'Mô tả chức năng mua sắm chung và các nghiệp vụ giao dịch chỉ dành cho khách hàng thành viên.',
[['Người mua','Tác nhân khái quát cho hai loại người sử dụng mua sắm.'],['Khách vãng lai; khách hàng thành viên','Kế thừa các tương tác chung; chỉ thành viên thực hiện giao dịch tài khoản.'],['Kiểm tra giá và tồn kho','Hành vi bắt buộc trước khi tạo đơn.'],['Các nhánh thanh toán','Chọn đúng một phương thức cho từng đơn; sử dụng mã giảm giá là tùy chọn.']],
'Tách kiểm tra bắt buộc khỏi thao tác tùy chọn giúp nhận diện điều kiện thất bại trước khi tạo đơn. Trạng thái xử lý thanh toán không phụ thuộc riêng vào trang kết quả của trình duyệt.',
'Theo dõi đơn là theo dõi trạng thái do cửa hàng quản lý, không phải tích hợp vận đơn bên vận chuyển. Đánh giá và trả hàng đều phải thỏa điều kiện đơn đã mua. Phương thức thanh toán là các nhánh mở rộng theo lựa chọn, không phải hai bước bắt buộc nối tiếp.')

emit(8,'usecase-admin','Ca sử dụng quản trị và vận hành', r'''@startuml
title Phân hệ quản trị và vận hành
'''+STYLE+r'''
left to right direction
actor "Quản trị viên" as Admin
actor "Dịch vụ\nthư điện tử" as Email
rectangle "QUẢN TRỊ VÀ VẬN HÀNH" {
 usecase "UC27 Quản trị sản phẩm" as Product
 usecase "UC28 Quản trị danh mục,\nthương hiệu và nhãn" as Reference
 usecase "UC29 Quản lý tồn kho" as Inventory
 usecase "UC30 Quản lý mã giảm giá" as Coupon
 usecase "UC31 Xử lý đơn hàng" as Order
 usecase "Kiểm tra điều kiện\nchuyển trạng thái" as Guard
 usecase "UC32 Xử lý yêu cầu trả hàng" as Return
 usecase "UC33 Quản lý người dùng" as User
 usecase "UC34 Kiểm duyệt đánh giá" as Review
 usecase "UC35 Tổng hợp báo cáo\nkinh doanh" as Report
 usecase "UC36 Xuất báo cáo" as Export
 usecase "UC37 Theo dõi hiệu quả\ngợi ý sản phẩm" as Metrics
 usecase "UC38 Cập nhật gợi ý\ncho khách hàng" as Recompute
 usecase "UC39 Theo dõi thông báo\nvà đánh dấu đã đọc" as Notification
}
Admin -- Product
Admin -- Reference
Admin -- Inventory
Admin -- Coupon
Admin -- Order
Admin -- Return
Admin -- User
Admin -- Review
Admin -- Report
Admin -- Metrics
Admin -- Recompute
Admin -- Notification
Order ..> Guard : <<include>>
Export ..> Report : <<extend>>\n[cần tệp báo cáo]
Email -- Order
@enduml''',
'Xác định các mục tiêu quản trị và các ràng buộc khi quyết định xử lý nghiệp vụ.',
[['Quản trị viên','Tác nhân có quyền thực hiện chức năng quản trị theo điều kiện nghiệp vụ.'],['Kiểm tra điều kiện chuyển trạng thái','Bắt buộc trước khi ghi nhận bước xử lý đơn.'],['Xuất báo cáo','Mở rộng tùy chọn của việc khai thác báo cáo kinh doanh.'],['Thông báo quản trị','Hỗ trợ nhận diện và truy cập công việc cần xử lý.']],
'Phân hệ thể hiện cả quản trị dữ liệu lẫn giám sát hoạt động. Kiểm tra điều kiện trước chuyển trạng thái giảm nguy cơ xác nhận đơn chưa đủ điều kiện thanh toán.',
'Cập nhật gợi ý cho một khách hàng là chức năng chủ động của quản trị viên; cập nhật tự động theo hành vi là xử lý nội bộ. Chỉ chấp nhận trả hàng không chứng minh tiền đã được hoàn; báo cáo lượt nhấp không tự chứng minh tăng doanh thu.')

emit(9,'usecase-payment-orders','Ca sử dụng thanh toán và đơn hàng', r'''@startuml
title Phân hệ thanh toán và đơn hàng
'''+STYLE+r'''
left to right direction
actor "Khách hàng\nthành viên" as Customer
actor "ZaloPay" as Payment
rectangle "THANH TOÁN VÀ ĐƠN HÀNG" {
 usecase "UC18 Đặt hàng" as Order
 usecase "Kiểm tra giá và tồn kho" as Validate
 usecase "UC19 Sử dụng mã giảm giá" as Coupon
 usecase "UC20 Đặt hàng trả tiền\nkhi nhận hàng" as COD
 usecase "UC21 Đặt hàng thanh toán\nqua ZaloPay" as Online
 usecase "UC22 Xem; tiếp tục thanh toán" as Resume
 usecase "UC23 Theo dõi đơn hàng" as Track
 usecase "UC24 Hủy đơn hàng" as Cancel
 usecase "UC25 Yêu cầu trả hàng" as Return
}
Customer -- Order
Customer -- COD
Customer -- Online
Customer -- Resume
Customer -- Track
Customer -- Cancel
Customer -- Return
Payment -- Online
Payment -- Resume
Order ..> Validate : <<include>>
Coupon ..> Order : <<extend>>\n[có mã giảm giá]
COD --|> Order
Online --|> Order
@enduml''',
'Mô tả các nghiệp vụ tạo đơn, thanh toán, theo dõi và yêu cầu trả hàng của khách hàng thành viên.',
[['Khách hàng thành viên','Thực hiện giao dịch trên tài khoản và đơn hàng thuộc quyền sở hữu.'],['Kiểm tra giá và tồn kho','Bắt buộc trước khi hình thành đơn.'],['Phương thức thanh toán','Các nhánh lựa chọn trả tiền khi nhận hàng hoặc thanh toán qua ZaloPay.'],['Yêu cầu trả hàng','Đề nghị trả toàn bộ đơn khi thỏa các điều kiện nghiệp vụ.']],
'Phân biệt bước xác nhận giá và kho bắt buộc với ưu đãi tùy chọn. Kết quả thanh toán phải được kiểm tra độc lập với dữ liệu chuyển hướng từ trình duyệt.',
'Hai phương thức là các chuyên biệt hóa của việc đặt hàng, không phải hai bước bắt buộc nối tiếp. Chỉ chọn một phương thức cho mỗi đơn. Chưa có hóa đơn điện tử, tra cứu vận đơn tích hợp hoặc hoàn tiền tự động qua cổng thanh toán. Hủy đơn và trả hàng là mục tiêu riêng, có tiền điều kiện, không phải luôn được mở rộng từ ca theo dõi đơn.')

context = r'''@startdot
digraph HCL {
 graph [label="Sơ đồ ngữ cảnh hệ thống HCL Fashion", labelloc=t,
        rankdir=LR, nodesep=0.8, ranksep=1.5, splines=polyline,
        bgcolor="white", fontname="Arial", fontsize=18];
 node [shape=box, fontname="Arial", fontsize=14,
       color="#475569", style=filled, fillcolor="#EFF6FF", margin="0.2,0.15"];
 edge [fontname="Arial", fontsize=12, color="#475569", arrowsize=0.8];
 Guest [label="Khách vãng lai"];
 Customer [label="Khách hàng thành viên"];
 Admin [label="Quản trị viên"];
 System [shape=circle, label="0\nHỆ THỐNG\nHCL FASHION", width=2.8, height=2.8, fixedsize=true];
 Payment [label="Cổng thanh toán\nZaloPay"];
 Email [label="Dịch vụ\nthư điện tử"];
 Google [label="Dịch vụ xác thực\nGoogle"];
 {rank=same; Guest; Customer; Admin;}
 {rank=same; Payment; Email; Google;}
 Guest -> Customer -> Admin [style=invis];
 Payment -> Email -> Google [style=invis];
 Guest -> System [label="Tiêu chí sản phẩm;\nthông tin đăng ký, đăng nhập;\ngiỏ hàng"];
 System -> Guest [label="Thông tin sản phẩm;\nkết quả xác thực; gợi ý", constraint=false];
 Customer -> System [label="Thông tin tài khoản, đặt hàng;\nyêu cầu trả hàng; đánh giá"];
 System -> Customer [label="Hồ sơ; thông tin đơn hàng;\nkết quả thanh toán, trả hàng", constraint=false];
 Admin -> System [label="Dữ liệu quản trị;\nđiều kiện báo cáo;\nquyết định xử lý"];
 System -> Admin [label="Danh sách nghiệp vụ;\nbáo cáo; thông báo", constraint=false];
 System -> Payment [label="Thông tin giao dịch;\nthông tin tra soát thanh toán"];
 Payment -> System [label="Thông tin giao dịch khởi tạo;\nkết quả thanh toán đã xác thực", constraint=false];
 System -> Email [label="Địa chỉ nhận; nội dung thư"];
 Email -> System [label="Kết quả tiếp nhận gửi thư", constraint=false];
 System -> Google [label="Thông tin phục vụ\nkiểm tra định danh"];
 Google -> System [label="Thông tin định danh có chữ ký", constraint=false];
}
@enddot'''
(BASE/'01-context-dfd.puml').write_text(context,encoding='utf-8')

shopping = r'''@startuml
title Phân hệ danh mục và mua sắm
'''+STYLE+r'''
left to right direction
actor "Người mua" as Buyer
actor "Khách vãng lai" as Guest
actor "Khách hàng\nthành viên" as Customer
Guest --|> Buyer
Customer --|> Buyer
rectangle "DANH MỤC VÀ MUA SẮM" {
 usecase "UC11 Tra cứu sản phẩm" as Search
 usecase "UC12 Xem chi tiết sản phẩm" as Detail
 usecase "UC13 Quản lý giỏ hàng" as Cart
 usecase "UC14 Quản lý yêu thích" as Wish
 usecase "UC15 Xem lịch sử sản phẩm" as History
 usecase "UC16 Nhận gợi ý sản phẩm" as Rec
 usecase "UC17 Xem sản phẩm bán chạy" as Best
 usecase "UC18 Đặt hàng" as Order
 usecase "UC26 Đánh giá sản phẩm" as Review
}
Buyer -- Search
Buyer -- Detail
Buyer -- Cart
Buyer -- History
Buyer -- Rec
Buyer -- Best
Customer -- Wish
Customer -- Order
Customer -- Review
@enduml'''
(BASE/'07-usecase-shopping.puml').write_text(shopping,encoding='utf-8')
for entry in sections:
    if entry['id']=='B07':
        entry['title']='Ca sử dụng danh mục và mua sắm'
        entry['purpose']='Phân định chức năng mua sắm chung với các mục tiêu yêu cầu tài khoản: yêu thích, đặt hàng và đánh giá sản phẩm đã mua.'
        entry['components']=[['Người mua','Tác nhân khái quát cho khách vãng lai và khách hàng thành viên.'],['Quan hệ khái quát hóa','Hai loại người mua kế thừa các ca tra cứu, giỏ hàng, lịch sử xem và gợi ý.'],['Chức năng thành viên','Quản lý yêu thích, đặt hàng và đánh giá theo điều kiện.']]
        entry['assessment']='Kế thừa tác nhân thể hiện khả năng chung mà không gán quyền thành viên cho khách vãng lai. Không dùng quan hệ bao hàm để diễn tả việc chuyển từ một màn hình sang màn hình khác.'
        entry['limits']='Đăng nhập là tiền điều kiện của giao dịch tài khoản. Các chi tiết thanh toán và đơn hàng được mô tả ở sơ đồ tiếp theo; gợi ý lỗi không làm mất khả năng quản lý giỏ hàng.'

inventory = [
 ('UC01','Đăng ký tài khoản','Khách vãng lai','Tạo tài khoản và gửi thư xác minh.','B06'),
 ('UC02','Xác minh email','Khách vãng lai','Xác nhận quyền sở hữu email bằng liên kết hợp lệ.','B06'),
 ('UC03','Đăng nhập bằng mật khẩu','Khách vãng lai','Xác thực bằng email và mật khẩu.','B06'),
 ('UC04','Đăng nhập bằng Google','Khách vãng lai','Sử dụng định danh Google đã được xác minh.','B06'),
 ('UC05','Đăng xuất','Người dùng đã đăng nhập','Kết thúc phiên trên thiết bị đang sử dụng.','B06'),
 ('UC06','Khôi phục mật khẩu','Khách vãng lai','Đặt lại mật khẩu bằng liên kết gửi qua email.','B06'),
 ('UC07','Cập nhật hồ sơ và ảnh đại diện','Người dùng đã đăng nhập','Cập nhật thông tin và hình ảnh cá nhân.','B06'),
 ('UC08','Quản lý địa chỉ nhận hàng','Người dùng đã đăng nhập','Thêm, sửa, xóa và chọn địa chỉ mặc định.','B06'),
 ('UC09','Đổi mật khẩu','Người dùng đã đăng nhập','Thay đổi mật khẩu sau khi kiểm tra mật khẩu hiện tại.','B06'),
 ('UC10','Gửi lại thư xác minh','Khách vãng lai','Nhận liên kết xác minh mới khi cần.','B06'),
 ('UC11','Tra cứu sản phẩm','Người mua','Duyệt, tìm kiếm, lọc và sắp xếp sản phẩm.','B07'),
 ('UC12','Xem chi tiết sản phẩm','Người mua','Xem ảnh, giá, đánh giá; chọn màu và kích cỡ.','B07'),
 ('UC13','Quản lý giỏ hàng','Người mua','Thêm hàng, sửa số lượng, xóa hàng và gộp khi đăng nhập.','B07'),
 ('UC14','Quản lý yêu thích','Khách hàng thành viên','Lưu hoặc bỏ sản phẩm yêu thích.','B07'),
 ('UC15','Xem lịch sử sản phẩm','Người mua','Xem lại các sản phẩm đã truy cập.','B07'),
 ('UC16','Nhận gợi ý sản phẩm','Người mua','Nhận gợi ý tại trang chủ, chi tiết và giỏ hàng.','B07'),
 ('UC17','Xem sản phẩm bán chạy','Người mua','Xem sản phẩm có số liệu bán hoặc danh sách khám phá thay thế.','B07'),
 ('UC18','Đặt hàng','Khách hàng thành viên','Xác nhận địa chỉ, giỏ hàng và tổng tiền để tạo đơn.','B07'),
 ('UC19','Sử dụng mã giảm giá','Khách hàng thành viên','Kiểm tra và áp dụng ưu đãi đủ điều kiện.','B07'),
 ('UC20','Đặt hàng trả tiền khi nhận hàng','Khách hàng thành viên','Chọn phương thức thanh toán khi giao hàng.','B07'),
 ('UC21','Đặt hàng thanh toán qua ZaloPay','Khách hàng thành viên','Khởi tạo giao dịch và thực hiện thanh toán trực tuyến.','B07'),
 ('UC22','Xem và tiếp tục thanh toán','Khách hàng thành viên','Xem kết quả đã xác minh hoặc tiếp tục giao dịch còn hợp lệ.','B07'),
 ('UC23','Theo dõi đơn hàng','Khách hàng thành viên','Xem danh sách, chi tiết và lịch sử xử lý đơn của mình.','B07'),
 ('UC24','Hủy đơn hàng','Khách hàng thành viên','Hủy đơn thuộc quyền sở hữu khi còn đủ điều kiện.','B07'),
 ('UC25','Yêu cầu trả hàng','Khách hàng thành viên','Đề nghị trả toàn bộ đơn hàng và theo dõi kết quả.','B07'),
 ('UC26','Đánh giá sản phẩm','Khách hàng thành viên','Gửi điểm và nội dung đánh giá cho sản phẩm đã mua.','B07'),
 ('UC27','Quản trị sản phẩm','Quản trị viên','Quản lý thông tin, hình ảnh, lựa chọn màu/kích cỡ và trạng thái bán.','B08'),
 ('UC28','Quản trị danh mục, thương hiệu và nhãn','Quản trị viên','Quản lý dữ liệu phân loại sản phẩm.','B08'),
 ('UC29','Quản lý tồn kho','Quản trị viên','Tra cứu, điều chỉnh số lượng và theo dõi hàng sắp hết.','B08'),
 ('UC30','Quản lý mã giảm giá','Quản trị viên','Quản lý điều kiện, thời hạn và hạn mức sử dụng mã.','B08'),
 ('UC31','Xử lý đơn hàng','Quản trị viên','Xác nhận, chuẩn bị, giao, hoàn tất hoặc hủy đơn theo điều kiện.','B08'),
 ('UC32','Xử lý yêu cầu trả hàng','Quản trị viên','Chấp nhận hoặc từ chối; xử lý hoàn kho và lượt dùng mã khi phù hợp.','B08'),
 ('UC33','Quản lý người dùng','Quản trị viên','Tra cứu hồ sơ, lịch sử đơn; khóa và mở khóa tài khoản.','B08'),
 ('UC34','Kiểm duyệt đánh giá','Quản trị viên','Xem và chấp nhận hoặc từ chối đánh giá.','B08'),
 ('UC35','Tổng hợp báo cáo kinh doanh','Quản trị viên','Khai thác doanh thu, đơn hàng, sản phẩm và khách hàng theo kỳ.','B08'),
 ('UC36','Xuất báo cáo','Quản trị viên','Kết xuất báo cáo kinh doanh thành tệp dữ liệu.','B08'),
 ('UC37','Theo dõi hiệu quả gợi ý sản phẩm','Quản trị viên','Phân tích lượt hiển thị, lượt nhấp, tỷ lệ nhấp và độ bao phủ.','B08'),
 ('UC38','Cập nhật gợi ý cho khách hàng','Quản trị viên','Yêu cầu tính lại danh sách gợi ý cho tài khoản được chọn.','B08'),
 ('UC39','Theo dõi thông báo và đánh dấu đã đọc','Quản trị viên','Xem công việc phát sinh và quản lý trạng thái đã đọc.','B08'),
]
inventory = [(a,b,c,d,'B09' if a in {f'UC{i}' for i in range(18,26)} else e) for a,b,c,d,e in inventory]
sections.sort(key=lambda x: {'B09':7.5}.get(x['id'],int(x['id'][1:])))
(BASE/'sections.json').write_text(json.dumps(sections,ensure_ascii=False,indent=2),encoding='utf-8')
(BASE/'inventory.json').write_text(json.dumps([dict(zip(['id','name','actor','description','section'],row)) for row in inventory],ensure_ascii=False,indent=2),encoding='utf-8')
(BASE/'evidence.md').write_text('''# Internal evidence — not part of report
Read docs/requirements/07-use-case-catalog.md and docs/requirements/10-cart-recommendation-upgrade.md.
Read docs/requirements/06-admin-order-workbench.md and frontend/src/App.tsx.
Read backend/src/main/java/com/conglapdev/fashionecommerce/notification/controller/AdminNotificationController.java.
Sources describe password and Google authentication, cart merge, history, signed exposure measurement, administrative notifications, condition-guarded fulfillment and returns without automatic provider refund.
Numbering UC01–UC39 is local to the new report; it does not modify preexisting use-case identifiers.
''',encoding='utf-8')
print(f'Created {len(sections)} diagrams and {len(inventory)} use cases')

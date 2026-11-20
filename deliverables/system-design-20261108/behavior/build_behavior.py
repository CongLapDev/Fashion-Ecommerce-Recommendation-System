"""Generate the behavior-model deliverable owned by this workstream."""
from pathlib import Path
import json

BASE = Path(__file__).resolve().parent
BASE.mkdir(parents=True, exist_ok=True)
COMMON = '''skinparam shadowing false
skinparam defaultFontName Arial
skinparam defaultFontSize 15
skinparam sequenceMessageAlign center
'''
sections = []


def diagram(number, slug, title, content, purpose, components, assessment, limits):
    filename = f'{number:02d}-{slug}.puml'
    activity_layout = '!pragma useVerticalIf on\n' if number in (9, 10, 11) else ''
    text = '@startuml\n' + activity_layout + 'title ' + title + '\n' + COMMON + content.strip() + '\n@enduml\n'
    (BASE / filename).write_text(text, encoding='utf-8')
    sections.append({'id': number, 'title': title, 'file': filename,
                     'purpose': purpose, 'components': components,
                     'assessment': assessment, 'limits': limits})


diagram(9, 'checkout-activity', 'Hoạt động đặt hàng và thanh toán', r'''
|Khách hàng|
start
:Chọn địa chỉ, phương thức thanh toán;\nnhập ghi chú và mã giảm giá nếu có;
|Hệ thống bán hàng|
:Xác thực khách hàng và quyền sử dụng địa chỉ;
:Kiểm tra lại sản phẩm, giá bán,\nsố lượng và điều kiện mã giảm giá;
if (Thông tin hợp lệ và đủ hàng?) then (Có)
 :Giữ hàng, ghi nhận lượt dùng mã,\nlập đơn và lưu thông tin giá, địa chỉ;
 :Ghi lịch sử đặt hàng và làm trống giỏ;\nxác nhận giao dịch dữ liệu đặt hàng;
else (Không)
 :Thông báo nguyên nhân;\nkhông ghi nhận đơn đặt hàng;
 stop
endif
if (Thanh toán khi nhận hàng?) then (Có)
 |Khách hàng|
 :Nhận kết quả đặt hàng;\nchờ cửa hàng xác nhận;
 stop
else (Qua ZaloPay)
 |Hệ thống bán hàng|
 :Ghi nhận giao dịch thanh toán chờ xử lý;\nxác nhận giao dịch dữ liệu riêng;
 :Khóa dữ liệu đơn và gửi yêu cầu\nkhởi tạo thanh toán trong giao dịch riêng;
 |ZaloPay|
 :Tiếp nhận yêu cầu và trả kết quả khởi tạo;
 |Hệ thống bán hàng|
 if (Khởi tạo thành công?) then (Có)
  :Lưu kết quả khởi tạo và địa chỉ thanh toán;\nxác nhận giao dịch dữ liệu;
  |Khách hàng|
  :Thực hiện thanh toán trên ZaloPay;
  |ZaloPay|
  :Gửi thông báo kết quả cho hệ thống;
  |Hệ thống bán hàng|
  :Xác minh và xử lý kết quả thanh toán;\náp dụng quy trình đối soát riêng;
  |Khách hàng|
  :Xem kết quả được hệ thống xác minh;
 else (Không hoặc quá thời gian chờ)
  :Hủy giao dịch dữ liệu khởi tạo vừa lỗi;
  if (Đơn vẫn chờ xác nhận?) then (Có)
   :Trong giao dịch dữ liệu riêng:\nhủy đơn, trả hàng đang giữ, hoàn lượt dùng mã,\nkhôi phục giỏ hàng;
  else (Đã thay đổi)
   :Giữ trạng thái đã được xử lý;
  endif
  |Khách hàng|
  :Nhận thông báo chưa hoàn tất thanh toán;
 endif
endif
stop
''',
'Mô tả toàn bộ hoạt động từ xác nhận giỏ hàng đến nhận kết quả đặt hàng, phân biệt thanh toán khi nhận hàng với thanh toán trực tuyến.',
[['Khách hàng', 'Chọn thông tin nhận hàng, phương thức thanh toán và thực hiện trả tiền.'], ['Hệ thống bán hàng', 'Kiểm tra dữ liệu, giữ hàng, lập đơn và điều phối thanh toán.'], ['ZaloPay', 'Khởi tạo phiên thanh toán và cung cấp kết quả giao dịch.'], ['Giao dịch dữ liệu đặt hàng', 'Bảo đảm đơn, số lượng đang giữ, lượt dùng mã và giỏ hàng được cập nhật nhất quán.'], ['Xử lý bù', 'Khôi phục các tài nguyên nếu khởi tạo thanh toán thất bại và đơn còn chờ xử lý.']],
'Việc kiểm tra lại giá và hàng tồn tại thời điểm đặt hàng ngăn dữ liệu giỏ hàng cũ quyết định giao dịch. Giao dịch đặt hàng được xác nhận trước khi liên hệ cổng thanh toán; xử lý bù được dùng khi hai phía không thể hoàn thành đồng thời. Việc giữ khóa đơn trong lúc khởi tạo thanh toán có thể làm tăng thời gian chờ khi dịch vụ bên ngoài phản hồi chậm.',
'Không tồn tại giao dịch dữ liệu phân tán bao trùm hệ thống bán hàng và ZaloPay. Hết thời gian chờ không chứng minh phía cổng thanh toán chưa thu tiền. Sau xử lý bù, bản ghi thanh toán có thể còn chờ xử lý và cần đối soát; sơ đồ không khẳng định đã hoàn tiền.')

diagram(10, 'payment-result-activity', 'Hoạt động xác minh và đối soát thanh toán', r'''
|Nguồn kết quả|
start
if (Thông báo từ ZaloPay?) then (Có)
 :Chuyển nội dung kết quả và chữ ký xác minh;
 |Hệ thống bán hàng|
 :Kiểm tra chữ ký thông báo;
 if (Chữ ký hợp lệ?) then (Không)
  :Từ chối thông báo;
  stop
 else (Có)
 endif
else (Truy vấn kết quả)
 |Hệ thống bán hàng|
 :Xác minh dữ liệu quay về nếu có;\ntruy vấn kết quả giao dịch tại ZaloPay;
endif
:Xác định giao dịch và khóa bản ghi thanh toán;
if (Xác định được giao dịch?) then (Không)
 :Không cập nhật trạng thái;\nyêu cầu kiểm tra hoặc gửi lại phù hợp;
 stop
else (Có)
endif
if (Kết quả thành công?) then (Có)
 if (Số tiền thanh toán phù hợp?) then (Không)
  :Không ghi nhận thành công;\nyêu cầu kiểm tra hoặc gửi lại phù hợp;
  stop
 else (Có)
 endif
 if (Đã ghi nhận thành công trước đó?) then (Có)
  :Trả kết quả đã xử lý;\nkhông cập nhật lặp;
 else (Chưa)
  :Ghi nhận thanh toán thành công;
  if (Đơn đã bị hủy?) then (Có)
   :Giữ nguyên đơn đã hủy;\nghi nhận nhu cầu hoàn tiền thủ công;
  else (Chưa)
   :Ghi nhận đơn đã thanh toán;\nxác nhận đơn nếu đang chờ;
  endif
  :Xác nhận thay đổi dữ liệu;\nphát thông tin thanh toán thành công;
 endif
else (Không)
 if (Kết quả thất bại đã xác định?) then (Có)
  if (Giao dịch còn chờ xử lý?) then (Có)
   :Ghi nhận giao dịch thất bại;
   :Cập nhật thanh toán của đơn;\nhủy đơn đang chờ, trả hàng đang giữ\nvà hoàn lượt dùng mã;
  else (Không)
   :Giữ nguyên kết quả đã xác định;
  endif
 else (Còn chờ)
  :Giữ trạng thái chờ;\nkhông suy diễn thành thất bại;
 endif
endif
stop
''',
'Phân biệt thông báo thanh toán từ cổng dịch vụ với kết quả truy vấn đối soát, đồng thời mô tả các nhánh trùng lặp, đang chờ và thành công đến muộn.',
[['Chữ ký xác minh', 'Xác định thông báo có xuất phát từ nguồn được tin cậy và nội dung không bị sửa.'], ['Mã giao dịch và số tiền', 'Hai thông tin bắt buộc phải khớp trước khi ghi nhận kết quả thành công.'], ['Xử lý lặp an toàn', 'Thông báo đã ghi nhận không làm phát sinh lần cập nhật nghiệp vụ thứ hai.'], ['Kết quả đang chờ', 'Trạng thái chưa đủ căn cứ xác định thành công hoặc thất bại.'], ['Thành công đến muộn', 'Thanh toán được xác minh sau khi đơn đã hủy; không được tự giao lại hàng.']],
'Kết quả từ trình duyệt không được dùng làm bằng chứng đã thanh toán. Kiểm tra chữ ký, số tiền và khóa dữ liệu giúp ngăn giả mạo, nhầm giao dịch và cập nhật đồng thời. Nhánh thành công đến muộn bảo toàn quyết định hủy đơn, đồng thời tạo dấu hiệu để nhân viên xử lý tiền.',
'Dấu hiệu hoàn tiền thủ công không xác nhận tiền đã về khách hàng. Đối soát định kỳ phụ thuộc cấu hình vận hành; không giả định luôn được bật. Kết quả truy vấn đang chờ không làm giảm trạng thái đã thành công.')

diagram(11, 'fulfillment-activity', 'Hoạt động xử lý đơn hàng của quản trị viên', r'''
|Quản trị viên|
start
:Chọn đơn hàng cần xử lý;
|Hệ thống bán hàng|
:Kiểm tra quyền quản trị;\nđọc trạng thái và thông tin thanh toán hiện tại;
if (Đơn đã thay đổi so với khi mở?) then (Có)
 :Yêu cầu tải lại đơn hàng;
 stop
else (Không)
endif
if (Yêu cầu hủy đơn?) then (Có)
 if (Đơn còn chờ hoặc đã xác nhận?) then (Có)
  :Hủy đơn, trả hàng đang giữ\nvà hoàn lượt sử dụng mã giảm giá;
  if (Đã thanh toán?) then (Có)
   :Ghi nhận nhu cầu hoàn tiền thủ công;
  endif
 else (Không)
  :Từ chối hủy do đơn đã sang bước xử lý;
 endif
else (Tiếp tục giao hàng)
 if (Thanh toán trực tuyến chưa được xác nhận?) then (Có)
  :Từ chối chuyển bước;\nchờ kết quả thanh toán đã xác minh;
  stop
 endif
 |Quản trị viên|
 :Xác nhận bước xử lý tiếp theo;
 |Hệ thống bán hàng|
 :Kiểm tra chuyển trạng thái hợp lệ;
 if (Đơn đang chờ?) then (Có)
  :Đánh dấu đã xác nhận;
 elseif (Đơn đã xác nhận?) then (Có)
  :Đánh dấu đang xử lý;
 elseif (Đơn đang xử lý?) then (Có)
  :Đánh dấu đang giao hàng;
 elseif (Đơn đang giao hàng?) then (Có)
  |Quản trị viên|
  :Xác nhận đã giao hàng;\nxác nhận đã thu tiền nếu trả khi nhận;
  |Hệ thống bán hàng|
  :Trừ hàng đã giao khỏi tồn kho\nvà số lượng đang giữ;
  :Ghi nhận đã thu tiền với đơn trả khi nhận;\nđánh dấu đã giao thành công;
 elseif (Đơn đã giao thành công?) then (Có)
  :Đánh dấu hoàn tất đơn hàng;
 else (Trạng thái khác)
  :Từ chối thao tác không hợp lệ;
  stop
 endif
endif
:Ghi lịch sử xử lý và người thực hiện;\nxác nhận thay đổi dữ liệu;
:Gửi thông tin thay đổi trạng thái;
|Quản trị viên|
:Xem trạng thái mới của đơn;
stop
''',
'Mô tả các hành động của quản trị viên trong xác nhận, xử lý, giao hàng, hoàn tất và hủy đơn.',
[['Đối chiếu trạng thái', 'Phát hiện đơn đã thay đổi trong khi quản trị viên đang xem.'], ['Điều kiện thanh toán', 'Đơn thanh toán trực tuyến phải được xác minh đã trả tiền trước khi xử lý giao hàng.'], ['Đã giao thành công', 'Thời điểm trừ hàng đã giữ và ghi nhận tiền đối với phương thức trả khi nhận.'], ['Hoàn tất đơn hàng', 'Bước xác nhận tiếp theo do quản trị viên thực hiện sau khi giao thành công.'], ['Hủy đơn', 'Chỉ cho phép trước khi đơn chuyển sang đang xử lý.']],
'Chuyển trạng thái theo trình tự giúp cửa hàng kiểm soát trách nhiệm và lịch sử giao hàng. Đối chiếu trạng thái trước cập nhật giảm rủi ro hai nhân viên xử lý cùng đơn theo thông tin cũ. Điều chỉnh tồn kho được gắn với sự kiện nghiệp vụ rõ ràng thay vì mỗi lần xem hoặc sửa đơn.',
'Trạng thái đang giao là thông tin do cửa hàng cập nhật, không phải dữ liệu vận đơn lấy từ hãng vận chuyển. Hoàn tất đơn hàng hiện là thao tác quản trị, không khẳng định có tự động hoàn tất sau một số ngày. Trả hàng được quản lý bằng quy trình riêng.')

diagram(12, 'authentication-sequence', 'Tuần tự đăng nhập và xác thực quyền truy cập', r'''
autonumber
actor "Người dùng" as U
boundary "Giao diện đăng nhập" as UI
control "Phân hệ xác thực" as A
participant "Dịch vụ danh tính Google" as G
database "Dữ liệu tài khoản và phiên" as D
control "Kiểm soát truy cập" as K
control "Quản lý giỏ hàng" as C
U -> UI : Nhập thông tin đăng nhập\nhoặc chọn đăng nhập Google
UI -> A : Yêu cầu đăng nhập
alt Đăng nhập bằng mật khẩu
 A -> D : Đọc tài khoản và kiểm tra mật khẩu
 D --> A : Kết quả kiểm tra
else Đăng nhập Google
 A -> G : Xác minh thông tin danh tính
 G --> A : Danh tính đã xác minh hoặc từ chối
end
A -> D : Kiểm tra tài khoản hoạt động\nvà điều kiện xác minh email
alt Thông tin không hợp lệ hoặc tài khoản bị khóa
 A --> UI : Từ chối đăng nhập kèm lý do phù hợp
 UI --> U : Hiển thị hướng dẫn xử lý
else Đủ điều kiện
 A -> D : Khóa tài khoản và ghi nhận phiên mới;\nlưu giá trị kiểm chứng phiên
 A --> UI : Chứng thực truy cập và làm mới phiên
 UI --> U : Hiển thị khu vực đã đăng nhập
 opt Có giỏ hàng trước đăng nhập
  UI -> C : Đề nghị gộp giỏ hàng vào tài khoản
  C --> UI : Kết quả gộp hoặc mục không thể gộp
 end
 UI -> K : Yêu cầu sử dụng chức năng được bảo vệ\nkèm chứng thực truy cập
 K -> K : Kiểm tra chữ ký và hạn hiệu lực
 K -> D : Đối chiếu trạng thái tài khoản\nvà phiên bản bảo mật hiện tại
 D --> K : Trạng thái và quyền hạn
 alt Chứng thực hợp lệ và có quyền
  K --> UI : Cho phép truy cập chức năng
 else Hết hạn, tài khoản bị khóa hoặc thiếu quyền
  K --> UI : Yêu cầu xác thực lại hoặc từ chối truy cập
 end
end
note over A,D
Làm mới phiên phải kiểm tra lại tài khoản,
thu hồi chứng thực làm mới cũ và cấp cặp mới.
end note
''',
'Mô tả đăng nhập bằng mật khẩu hoặc danh tính Google và cách hệ thống kiểm soát những lần truy cập tiếp theo.',
[['Người dùng', 'Cung cấp thông tin đăng nhập và yêu cầu sử dụng chức năng.'], ['Phân hệ xác thực', 'Xác minh danh tính và cấp chứng thực phiên.'], ['Dịch vụ danh tính Google', 'Nguồn danh tính bên ngoài được xác minh độc lập.'], ['Dữ liệu tài khoản và phiên', 'Lưu trạng thái tài khoản, quyền và thông tin kiểm chứng phiên.'], ['Kiểm soát truy cập', 'Kiểm tra chứng thực còn hiệu lực, tài khoản hoạt động và quyền sử dụng.']],
'Đối chiếu tài khoản khi truy cập giúp việc khóa tài khoản có hiệu lực với các chứng thực cũ. Chứng thực làm mới được thay thế sau mỗi lần dùng, giảm khả năng sử dụng lặp. Lỗi gộp giỏ hàng sau đăng nhập không được biến lần đăng nhập hợp lệ thành thất bại.',
'Sơ đồ không đưa đăng nhập bằng mã dùng một lần vào phạm vi hiện có. Đăng xuất thu hồi khả năng làm mới phiên nhưng không đồng nghĩa mọi chứng thực truy cập đã cấp đều bị thu hồi tức thì. Việc đổi hoặc khôi phục mật khẩu có giới hạn khác thao tác khóa tài khoản.')

diagram(13, 'checkout-sequence', 'Tuần tự đặt hàng qua cổng thanh toán ZaloPay', r'''
autonumber
actor "Khách hàng" as U
boundary "Màn hình thanh toán" as UI
control "Điều phối đặt hàng" as O
control "Quản lý hàng và ưu đãi" as I
database "Dữ liệu bán hàng" as D
control "Xử lý thanh toán" as P
participant "ZaloPay" as Z
U -> UI : Xác nhận địa chỉ, mặt hàng và thanh toán
UI -> O : Yêu cầu đặt hàng
group Giao dịch dữ liệu đặt hàng
 O -> D : Khóa giỏ hàng; kiểm tra địa chỉ thuộc khách hàng
 O -> I : Kiểm tra giá; giữ hàng; ghi lượt dùng mã
 I -> D : Kiểm tra và cập nhật số lượng, ưu đãi
 O -> D : Lưu đơn chờ xác nhận, chi tiết, lịch sử;\nlàm trống giỏ và xác nhận giao dịch dữ liệu
end
O -> P : Khởi tạo thanh toán cho đơn đã lập
P -> D : Ghi nhận giao dịch thanh toán chờ xử lý;\nxác nhận giao dịch dữ liệu riêng
group Giai đoạn khởi tạo thanh toán
 P -> D : Khóa đơn và đọc giao dịch thanh toán
 P -> Z : Gửi yêu cầu thanh toán có xác thực
 alt Khởi tạo thành công
  Z --> P : Địa chỉ thanh toán và thông tin giao dịch
  P -> D : Lưu thông tin trả về; xác nhận giao dịch
  P --> O : Thông tin tiếp tục thanh toán
  O --> UI : Kết quả đặt hàng và địa chỉ thanh toán
  UI --> U : Chuyển đến trang thanh toán ZaloPay
 else Bị từ chối hoặc hết thời gian chờ
  Z --> P : Kết quả lỗi hoặc không có phản hồi
  P -> D : Hủy thay đổi dữ liệu khởi tạo chưa xác nhận
  P --> O : Không thể hoàn tất khởi tạo
  O -> D : Nếu đơn còn chờ: hủy đơn, trả hàng giữ,\nhoàn lượt dùng mã và khôi phục giỏ\ntrong giao dịch dữ liệu riêng
  O --> UI : Thông báo chưa hoàn tất thanh toán
 end
end
note over O,Z
Giao dịch đặt hàng và giao dịch khởi tạo thanh toán là hai giai đoạn riêng.
Không có giao dịch phân tán bảo đảm đồng thời với cổng thanh toán.
Yêu cầu khởi tạo giữ khóa đơn trong giao dịch dữ liệu riêng.
Xử lý bù sau lỗi sử dụng một giao dịch dữ liệu khác.
end note
''',
'Làm rõ thứ tự tương tác giữa đặt hàng, tồn kho, dữ liệu bán hàng và cổng thanh toán, nhất là trường hợp khởi tạo thanh toán thất bại.',
[['Điều phối đặt hàng', 'Đảm nhiệm kiểm tra giỏ, lập đơn và quyết định xử lý bù.'], ['Quản lý hàng và ưu đãi', 'Giữ hàng và sử dụng mã giảm giá sau khi kiểm tra lại điều kiện.'], ['Dữ liệu bán hàng', 'Lưu thông tin đơn, chi tiết giá, địa chỉ và lịch sử tại thời điểm đặt.'], ['Xử lý thanh toán', 'Tạo bản ghi chờ xử lý, liên hệ ZaloPay và lưu thông tin trả về.'], ['Xử lý bù', 'Khôi phục tài nguyên của đơn khi khởi tạo thất bại, với điều kiện trạng thái đơn còn phù hợp.']],
'Giữ bản ghi thanh toán trước khi gọi bên ngoài giúp nhận diện giao dịch khi có thông báo trả về bất đồng bộ. Thông tin giá và địa chỉ được lưu riêng theo đơn để lịch sử mua hàng không thay đổi khi khách sửa hồ sơ hoặc cửa hàng sửa sản phẩm. Hệ thống vẫn cần xử lý quá thời gian chờ như một tình huống chưa chắc chắn.',
'Giai đoạn liên hệ ZaloPay hiện có thể giữ khóa dữ liệu đơn trong lúc chờ phản hồi. Hết thời gian chờ không bảo đảm giao dịch bên ngoài chưa tồn tại. Xử lý bù không xác nhận đã hoàn tiền và không sửa mọi trạng thái thanh toán ngay lập tức.')

diagram(14, 'payment-callback-sequence', 'Tuần tự tiếp nhận kết quả thanh toán trực tuyến', r'''
autonumber
participant "ZaloPay" as Z
control "Tiếp nhận kết quả thanh toán" as P
database "Dữ liệu giao dịch thanh toán" as D
control "Quản lý đơn hàng" as O
database "Dữ liệu đơn hàng" as OD
participant "Gửi thông tin thanh toán" as N
Z -> P : Nội dung kết quả và chữ ký xác minh
P -> P : Kiểm tra chữ ký thông báo
alt Chữ ký không hợp lệ
 P --> Z : Từ chối thông báo
else Chữ ký hợp lệ
 P -> D : Khóa giao dịch theo mã tham chiếu
 D --> P : Giao dịch, số tiền và trạng thái
 alt Không tìm thấy giao dịch hoặc sai số tiền
  P --> Z : Chưa ghi nhận; yêu cầu kiểm tra hoặc gửi lại
 else Giao dịch đã thành công
  P --> Z : Xác nhận đã xử lý; không cập nhật lặp
 else Giao dịch đang chờ hoặc từng ghi nhận thất bại
  P -> D : Ghi nhận giao dịch thành công
  P -> O : Chuyển kết quả thành công đã xác minh
  O -> OD : Khóa đơn; đối chiếu số tiền
  alt Đơn đã bị hủy
   O -> OD : Giữ nguyên trạng thái hủy;\nghi nhận nhu cầu hoàn tiền thủ công
  else Đơn đang chờ hoặc đã xác nhận
   O -> OD : Ghi nhận đã thanh toán;\nxác nhận đơn đang chờ và lưu lịch sử
  end
  O --> P : Hoàn tất cập nhật nghiệp vụ
  P -> D : Xác nhận giao dịch dữ liệu
  O -> N : Chuyển thông tin thanh toán sau khi dữ liệu được xác nhận
  P --> Z : Xác nhận đã tiếp nhận thành công
 end
end
note over D,OD
Cập nhật thanh toán và đơn tham gia cùng giao dịch dữ liệu cục bộ.
Lỗi cập nhật trước xác nhận phải hủy toàn bộ thay đổi của lần xử lý.
end note
''',
'Thể hiện giao tiếp bất đồng bộ giữa cổng thanh toán và hệ thống bán hàng, bao gồm kiểm chứng dữ liệu, chống cập nhật lặp và cập nhật đơn.',
[['Thông báo từ ZaloPay', 'Kết quả gửi trực tiếp từ cổng thanh toán, độc lập với việc khách còn mở trình duyệt hay không.'], ['Khóa giao dịch', 'Tuần tự hóa việc xử lý các thông báo đồng thời cho cùng thanh toán.'], ['Quản lý đơn hàng', 'Đối chiếu số tiền và quyết định có xác nhận đơn hay giữ nguyên đơn đã hủy.'], ['Thông tin sau xác nhận dữ liệu', 'Chỉ chuyển thông tin thanh toán thành công sau khi thay đổi nghiệp vụ được xác nhận.']],
'Cơ chế nhận kết quả không phụ thuộc vào việc khách quay lại trang kết quả. Việc kiểm tra trùng lặp ngăn nhiều thông báo cùng một giao dịch tạo nhiều lần cập nhật. Trường hợp thanh toán đến muộn được xử lý riêng để không tự tạo lại nghĩa vụ giao hàng cho đơn đã hủy.',
'Việc chuyển thông tin sang dịch vụ thông báo không có cơ chế lưu phát tin bền vững gắn nguyên tử với giao dịch dữ liệu, nên lỗi hạ tầng có thể làm mất tác vụ gửi thông tin. Cần quy trình kiểm tra và đối soát; không coi tín hiệu yêu cầu hoàn tiền thủ công là bằng chứng đã hoàn tiền.')

diagram(15, 'order-state', 'Chuyển trạng thái đơn hàng', r'''
hide empty description
state "Chờ xác nhận\nhoặc thanh toán" as Cho
state "Đã xác nhận" as XacNhan
state "Đang xử lý" as XuLy
state "Đang giao hàng" as Giao
state "Đã giao thành công" as DaGiao
state "Hoàn tất đơn hàng" as HoanTat
state "Đã hủy" as Huy
state "Đã trả hàng" as Tra
[*] --> Cho : Lập đơn thành công
Cho --> XacNhan : Quản trị viên xác nhận\nhoặc thanh toán trực tuyến được xác minh
Cho --> Huy : Hủy hợp lệ, hết hạn chờ\nhoặc xử lý thanh toán thất bại
XacNhan --> Huy : Khách hàng hoặc quản trị viên hủy hợp lệ
XacNhan --> XuLy : Quản trị viên bắt đầu xử lý
XuLy --> Giao : Quản trị viên bàn giao để giao hàng
Giao --> DaGiao : Xác nhận giao thành công\n/ trừ hàng đang giữ; ghi thu tiền khi nhận
DaGiao --> HoanTat : Quản trị viên xác nhận hoàn tất
DaGiao --> Tra : Chấp nhận yêu cầu trả hàng hợp lệ
HoanTat --> Tra : Chấp nhận yêu cầu trả hàng hợp lệ
Huy --> [*]
Tra --> [*]
note right of XacNhan
Đã xác nhận không đồng nghĩa đã thanh toán.
Đơn trả tiền khi nhận có thể đã xác nhận
nhưng chưa thu tiền.
Đơn trả trực tuyến phải được xác minh
đã thanh toán trước khi chuyển bước giao hàng.
end note
note bottom of DaGiao
Trạng thái đơn và trạng thái thanh toán được theo dõi riêng.
Đã trả hàng không đồng nghĩa tiền đã được hoàn.
Không cho hủy từ trạng thái đang xử lý trở đi.
end note
''',
'Mô hình hóa vòng đời đơn hàng và các điều kiện chuyển trạng thái, tách biệt tiến trình giao hàng với kết quả thu tiền.',
[['Chờ xác nhận hoặc thanh toán', 'Trạng thái mới lập; đơn trả tiền khi nhận chờ xác nhận, đơn trực tuyến chờ kết quả thanh toán.'], ['Đã xác nhận', 'Đơn được chấp nhận để chuẩn bị xử lý; chưa hàm ý đã thu tiền với mọi phương thức.'], ['Đang xử lý và đang giao', 'Các bước tiếp nhận, chuẩn bị và giao hàng do cửa hàng cập nhật.'], ['Đã giao thành công', 'Đã giao hàng; trừ hàng giữ và thu tiền đối với phương thức trả khi nhận.'], ['Hoàn tất đơn hàng', 'Bước kết thúc vận hành do quản trị viên xác nhận sau giao thành công.'], ['Đã trả hàng', 'Đơn đã được chấp nhận trả toàn bộ theo quy trình trả hàng.']],
'Máy trạng thái giúp ngăn bỏ qua bước, hủy sai giai đoạn và nhầm lẫn giữa đã xác nhận với đã thanh toán. Trạng thái đã giao thành công được giữ riêng với hoàn tất để thể hiện chính xác quá trình vận hành và điều kiện trả hàng.',
'Hết hạn chờ thanh toán phụ thuộc tác vụ vận hành được cấu hình. Không có trạng thái đơn mang tên đã thanh toán hoặc hoàn tiền; hai khái niệm này thuộc dữ liệu thanh toán. Chấp nhận trả hàng không gọi cổng dịch vụ để hoàn tiền tự động.')

diagram(16, 'payment-state', 'Chuyển trạng thái giao dịch thanh toán trực tuyến', r'''
hide empty description
state "Chờ kết quả" as Cho
state "Thành công" as ThanhCong
state "Thất bại" as ThatBai
[*] --> Cho : Ghi nhận giao dịch thanh toán
Cho --> ThanhCong : Thông báo hoặc đối soát\nxác minh thành công và đúng số tiền
Cho --> ThatBai : Đối soát xác định thất bại\nhoặc đóng giao dịch của đơn đã hủy
Cho --> Cho : Kết quả vẫn đang chờ
ThatBai --> ThanhCong : Thông báo thành công hợp lệ đến muộn
ThanhCong --> ThanhCong : Nhận lại kết quả đã thành công\n/ không cập nhật lặp
ThatBai --> ThatBai : Nhận lại kết quả thất bại\n/ không cập nhật lặp
note right of ThanhCong
Thành công là kết quả giao dịch tại cổng thanh toán.
Nếu đơn đã hủy, hệ thống không giao lại hàng
và ghi nhận nhu cầu hoàn tiền thủ công.
end note
note bottom of Cho
Trang kết quả của khách không tự quyết định thành công.
Đơn có trạng thái thanh toán riêng: chờ, đã trả tiền,
thất bại hoặc ghi nhận xử lý hoàn tiền thủ công.
Không đồng nhất trạng thái đó với vòng đời giao dịch này.
end note
''',
'Mô tả trạng thái của giao dịch thanh toán với cổng bên ngoài và khả năng hiệu chỉnh khi kết quả thành công được xác minh muộn.',
[['Chờ kết quả', 'Đã có mã giao dịch nhưng chưa có kết quả cuối cùng đáng tin cậy.'], ['Thành công', 'Thông báo hoặc đối soát xác định đúng giao dịch đã thanh toán.'], ['Thất bại', 'Có kết quả thất bại hoặc giao dịch của đơn hủy được đóng theo quy trình.'], ['Thành công đến muộn', 'Kết quả xác minh hợp lệ có thể đến sau khi giao dịch đã được đánh dấu thất bại.'], ['Xử lý lặp an toàn', 'Thông báo cùng kết quả không gây lặp tác động nghiệp vụ.']],
'Việc cho phép thất bại chuyển thành thành công phản ánh tính bất đồng bộ của cổng thanh toán. Hệ thống tránh mất dấu khoản tiền đến muộn, đồng thời không đảo ngược kết quả thành công bằng một thông báo thất bại về sau.',
'Sơ đồ này mô tả giao dịch cổng thanh toán, không thay thế trạng thái thanh toán lưu trên đơn. Dấu hiệu cần hoàn tiền sau hủy đơn không làm giao dịch cổng chuyển sang trạng thái đã hoàn tiền; chức năng hoàn tiền tự động chưa được xác lập.')

diagram(17, 'return-state', 'Chuyển trạng thái yêu cầu trả hàng', r'''
hide empty description
state "Chờ xét duyệt" as Cho
state "Đã chấp nhận" as ChapNhan
state "Đã từ chối" as TuChoi
[*] --> Cho : Khách hàng gửi yêu cầu hợp lệ\n[đơn đã giao hoặc hoàn tất, đã thanh toán,\ntrong 7 ngày từ lần giao thành công đầu tiên]
Cho --> ChapNhan : Quản trị viên xác nhận đã nhận đủ hàng đạt yêu cầu\n/ cập nhật đơn đã trả hàng, hoàn tồn kho và lượt dùng mã
Cho --> TuChoi : Quản trị viên từ chối\n[lý do bắt buộc]
ChapNhan --> [*]
TuChoi --> [*]
note right of Cho
Mỗi đơn chỉ có một hồ sơ trả toàn bộ đơn.
Yêu cầu đúng hạn có thể được xét duyệt sau thời hạn 7 ngày.
Quản trị viên phải đối chiếu phiên bản hồ sơ trước khi quyết định.
end note
note bottom of ChapNhan
Các thay đổi đơn, tồn kho và lượt dùng mã được xác nhận cùng nhau.
Trạng thái thanh toán của đơn vẫn là đã thanh toán.
Đã chấp nhận trả hàng không đồng nghĩa đã chuyển tiền hoàn lại.
end note
''',
'Mô tả điều kiện tạo hồ sơ trả hàng, các quyết định xét duyệt và hệ quả nghiệp vụ của mỗi quyết định.',
[['Chờ xét duyệt', 'Hồ sơ trả toàn bộ đơn được gửi đúng điều kiện sở hữu, thanh toán và thời hạn.'], ['Đã chấp nhận', 'Quản trị viên xác nhận đủ điều kiện nhận lại hàng; cập nhật đơn, kho và mã giảm giá.'], ['Đã từ chối', 'Quyết định không chấp nhận, phải ghi lý do.'], ['Thời hạn 7 ngày', 'Tính từ lần đầu ghi nhận giao thành công đến thời điểm khách gửi yêu cầu.'], ['Đối chiếu phiên bản', 'Ngăn hai quản trị viên ghi đè các quyết định khác nhau dựa trên hồ sơ cũ.']],
'Tách hồ sơ trả hàng khỏi đơn hàng cho phép lưu nguyên yêu cầu và quyết định xét duyệt. Việc cập nhật tồn kho và lượt dùng mã cùng giao dịch giúp tránh hoàn lặp hoặc hoàn thiếu tài nguyên. Yêu cầu gửi đúng hạn vẫn có thể được xử lý sau thời hạn tiếp nhận.',
'Không hỗ trợ trả một phần hoặc đổi sang sản phẩm khác trong phạm vi này. Quyết định đã chấp nhận và đã từ chối không chuyển đổi qua lại. Quy trình chuyển tiền hoàn lại cần được cửa hàng xử lý riêng; sơ đồ không khẳng định có hoàn tiền tự động.')

diagram(18, 'recommendation-freshness-sequence', 'Tuần tự cập nhật gợi ý theo hoạt động mua sắm', r'''
autonumber
actor "Khách hàng" as U
boundary "Giao diện mua sắm" as UI
control "Ghi nhận hoạt động" as E
database "Kho dữ liệu nghiệp vụ" as D
control "Điều phối cập nhật gợi ý" as C
control "Tổng hợp dữ liệu sản phẩm dùng chung" as G
control "Xếp hạng sản phẩm theo người dùng" as R
database "Danh sách gợi ý đã tính" as K
control "Cung cấp gợi ý" as S
U -> UI : Xem, thêm giỏ hoặc yêu thích sản phẩm
UI -> E : Hoạt động đã được xác nhận
E -> D : Lưu hoạt động hợp lệ
E -> C : Ghi nhận nhu cầu cập nhật
alt Chưa đủ điều kiện hoặc còn trong khoảng chờ
 C -> C : Lưu nhu cầu trong bộ nhớ;\nkiểm tra lại theo chu kỳ 60 giây
else Đủ điều kiện và đã hết khoảng chờ
 C -> C : Đưa công việc tính gợi ý vào hàng chờ
end
opt Có công việc được tiếp nhận
 C -> G : Yêu cầu dữ liệu chung để xếp hạng
 alt Dữ liệu chung còn hạn tối đa 5 phút
  G --> C : Tái sử dụng dữ liệu đã tổng hợp
 else Dữ liệu chưa có hoặc đã hết hạn
  G -> D : Tổng hợp thông tin sản phẩm và thống kê chung
  D --> G : Dữ liệu tổng hợp
  G --> C : Dữ liệu chung mới; chia sẻ cho các công việc cùng đợt
 end
 C -> R : Tính gợi ý với dữ liệu chung và người dùng
 R -> D : Đọc lịch sử mới của người dùng
 D --> R : Hoạt động phục vụ xếp hạng
 R -> K : Lưu danh sách gợi ý mới
end
U -> UI : Tiếp tục thao tác làm phát sinh yêu cầu gợi ý
UI -> S : Yêu cầu gợi ý theo ngữ cảnh hiện tại
S -> K : Đọc danh sách gợi ý đã tính
K --> S : Danh sách đang có hoặc chưa có dữ liệu
S -> S : Kết hợp ngữ cảnh; lọc điều kiện mua;\nchọn danh sách thay thế khi chưa có gợi ý
S --> UI : Danh sách sản phẩm được phép hiển thị
UI --> U : Hiển thị sản phẩm phù hợp
note over C,R
Thông thường: 3 lượt xem mới hoặc 1 lần thêm giỏ/yêu thích.
Khoảng chờ cập nhật: 60 giây; hồ sơ ít dữ liệu dùng 10 giây.
Chưa có hồ sơ gợi ý được phép khởi tạo sớm hơn.
Chỉ đổi số lượng trong giỏ không tạo lần tính mới theo luồng này.
end note
''',
'Giải thích cách hoạt động mua sắm dẫn đến cập nhật danh sách gợi ý và cách chia sẻ dữ liệu chung để giảm công việc tổng hợp lặp.',
[['Ghi nhận hoạt động', 'Chỉ những hoạt động hợp lệ và mới được dùng để xác định nhu cầu cập nhật.'], ['Kho dữ liệu nghiệp vụ', 'Cung cấp thông tin sản phẩm, thống kê chung và lịch sử hoạt động của người dùng.'], ['Điều phối cập nhật', 'Áp dụng ngưỡng hoạt động, khoảng chờ và hàng chờ xử lý để tránh tính lại quá dày.'], ['Dữ liệu dùng chung', 'Thông tin sản phẩm và thống kê chung được sử dụng lại tối đa 5 phút.'], ['Xếp hạng theo người dùng', 'Đọc lịch sử mới của từng người dùng kết hợp với dữ liệu chung.'], ['Cung cấp gợi ý', 'Đọc danh sách đã tính, kết hợp ngữ cảnh, lọc điều kiện mua và chọn nguồn thay thế khi cần.'], ['Giao diện mua sắm', 'Gửi yêu cầu đến phân hệ cung cấp gợi ý; không truy cập trực tiếp kho dữ liệu.']],
'Tách hoạt động mua sắm khỏi tác vụ tính gợi ý giúp hạn chế tác động đến thao tác thêm giỏ. Dùng chung dữ liệu tổng hợp giúp giảm xử lý lặp giữa nhiều công việc gần nhau. Ngưỡng và khoảng chờ giới hạn tần suất tính lại, đồng thời vẫn cho phép hồ sơ ít dữ liệu được cập nhật sớm.',
'Khoảng chờ không phải cam kết thời gian hoàn tất: còn thời gian đến lượt kiểm tra, xếp hàng và tính toán. Nhu cầu đang chờ và dữ liệu tổng hợp trong bộ nhớ có thể mất khi khởi động lại. Không có cơ chế tự đẩy danh sách mới vào trang đang mở; dữ liệu chung có thể cũ trong cửa sổ 5 phút. Cập nhật theo hoạt động mặc định bật, còn tính lại toàn bộ định kỳ phụ thuộc cấu hình riêng.')

(BASE / 'sections.json').write_text(json.dumps(sections, ensure_ascii=False, indent=2), encoding='utf-8')
(BASE / 'evidence.md').write_text('''# Internal verification references — excluded from academic report

Read-only evidence inspected on 2026-11-08:

- `order/domain/OrderStateMachine.java`: allowed admin/customer transitions; confirmation rule.
- `order/service/OrderService.java`: paymentCompleted/paymentFailed, COD delivered, manual refund marker, amount check.
- `order/service/OrderReturnService.java`: eligibility seven days, full-order request, approve/reject concurrency.
- `payment/service/PaymentCreationService.java`: ensureAttempt transaction, requestProvider separate local transaction holds order lock while gateway request.
- `payment/service/PaymentService.java`: callback signature validation, amount check, duplicate succeed no-op, reconcile branches.
- `docs/diagrams/sequence/08-checkout-compensation-flow.puml`: compensation and pending-status limitation; cross-checked selected service details.
- `docs/diagrams/sequence/01-login-flow.puml` and `17-refresh-token-rotation.puml`: authentication and access validation.
- `docs/progress/2026-11-08-recommendation-freshness.md`: current default enabled, 60s/10s cooldown, 60s RAM sweep, 5m shared context, no frontend push.

No database, app runtime, payment provider or sandbox tested by this workstream. No credentials read.
''', encoding='utf-8')
print(f'Generated {len(sections)} diagrams and metadata in {BASE}')

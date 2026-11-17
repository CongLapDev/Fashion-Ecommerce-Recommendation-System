# BÁO CÁO ĐẶC TẢ VÀ THIẾT KẾ SƠ ĐỒ HỆ THỐNG HCL FASHION

Ngày biên soạn: 08/11/2026

Báo cáo phục vụ đồ án tốt nghiệp, mô tả phạm vi chức năng được khảo sát; thông tin triển khai không thay thế kiểm tra vận hành.

## 1. Phạm vi, thuật ngữ và quy ước trình bày

### 1.1. Phạm vi nghiệp vụ

| Phân hệ | Chức năng được mô tả | Giới hạn |
| --- | --- | --- |
| Tài khoản | Đăng ký, xác minh email, mật khẩu hoặc Google, hồ sơ và địa chỉ | Chưa có đăng nhập bằng mã dùng một lần hoặc cấp quyền tùy ý qua giao diện quản trị. |
| Mua sắm | Tra cứu, lựa chọn màu/kích cỡ, yêu thích, giỏ hàng và lịch sử xem | Giỏ hàng chưa bảo đảm giữ hàng; kiểm tra lại khi đặt hàng. |
| Thanh toán | Trả tiền khi nhận hàng và ZaloPay; xác minh thông báo kết quả | Không mô hình hóa cổng VNPAY hoặc hóa đơn điện tử khi chưa có nghiệp vụ tương ứng. |
| Giao và trả hàng | Cập nhật trạng thái giao hàng; yêu cầu trả toàn đơn theo điều kiện | Chưa tích hợp theo dõi vận đơn của hãng vận chuyển, trả một phần hoặc tự động chuyển tiền hoàn. |
| Quản trị | Sản phẩm, tồn kho, giảm giá, đơn hàng, người dùng, đánh giá và thông báo | Phạm vi một cửa hàng; chưa có mua hàng từ nhà cung cấp hoặc quản lý nhiều kho. |
| Gợi ý và báo cáo | Gợi ý theo hoạt động/giỏ hàng, thống kê kinh doanh và hiệu quả hiển thị | Chỉ số nhấp chưa đủ chứng minh tăng doanh thu; không tự đổi danh sách khách đang xem. |

### 1.2. Chuẩn hóa thuật ngữ

| Thuật ngữ | Ý nghĩa |
| --- | --- |
| Khách vãng lai | Người truy cập chưa đăng nhập; được tra cứu, sử dụng giỏ hàng trên trình duyệt và xem gợi ý. |
| Khách hàng thành viên | Người có tài khoản hợp lệ; được đặt hàng và quản lý thông tin của mình. |
| Quản trị viên | Người có quyền quản trị các nghiệp vụ cửa hàng theo phạm vi được cấp. |
| Xác thực người dùng | Kiểm tra danh tính và tính hợp lệ của phiên truy cập. |
| Phân quyền truy cập | Kiểm tra người dùng có quyền thực hiện nghiệp vụ hoặc sở hữu dữ liệu hay không. |
| Lựa chọn sản phẩm | Một lựa chọn màu sắc, kích cỡ tương ứng với mã hàng được bán và quản lý tồn kho. |
| Giữ hàng cho đơn | Tạm dành số lượng cho một đơn đã được tiếp nhận; thêm vào giỏ chưa giữ hàng. |
| Xác nhận đơn hàng | Tiếp nhận đơn vào quy trình xử lý; chưa đồng nghĩa đã nhận tiền, đặc biệt khi trả tiền lúc nhận hàng. |
| Xác nhận thanh toán | Ghi nhận tiền đã được xác minh qua cổng thanh toán hoặc đã thu khi giao hàng. |
| Yêu cầu trả hàng | Hồ sơ đề nghị trả toàn bộ đơn; quyết định chấp nhận không tự chuyển tiền hoàn cho khách. |
| Gợi ý sản phẩm | Danh sách sản phẩm được lựa chọn theo thông tin hiện có và hoạt động mua sắm phù hợp. |
| Lượt hiển thị hợp lệ | Một lần gợi ý đáp ứng điều kiện quan sát; được phân biệt với lượt nhấp vào gợi ý. |
| Cập nhật gợi ý theo hoạt động | Tính lại khi đủ điều kiện; kết quả mới được dùng khi có yêu cầu lấy danh sách tiếp theo. |

### 1.3. Ký pháp và cách đọc

| Loại mô hình | Quy tắc đọc | Ký pháp |
| --- | --- | --- |
| Ngữ cảnh dữ liệu | Một tiến trình trung tâm; tác nhân ngoài là hình chữ nhật; tên luồng là dữ liệu nghiệp vụ. | Ký pháp luồng dữ liệu theo Yourdon–DeMarco. |
| Phân rã chức năng | Cây chức năng; liên kết thể hiện quan hệ cha–con, không thể hiện trình tự thao tác. | Hai khối người dùng và quản trị; phân rã riêng để bảo đảm dễ đọc. |
| Ca sử dụng | Tác nhân ngoài ranh giới; ca sử dụng bên trong; quan hệ bao gồm và mở rộng có hướng. | «include» từ ca gọi đến ca bắt buộc; «extend» từ ca bổ sung đến ca cơ sở với điều kiện. |
| Hoạt động và tuần tự | Nhánh quyết định có điều kiện; làn trách nhiệm, thông điệp và phản hồi được phân biệt. | UML 2.5.1; các luồng nghiệp vụ ở đây dùng biểu đồ hoạt động UML. |
| Trạng thái | Trạng thái, điều kiện và sự kiện chuyển được phân biệt. | Tách vòng đời đơn hàng, thanh toán và yêu cầu trả hàng. |
| Dữ liệu | Chân quạ cho bội số; PK là khóa chính, FK là khóa ngoại, UK là khóa duy nhất. | 0..1: không hoặc một; 1: đúng một; 0..N: không hoặc nhiều; 1..N: ít nhất một. |
| Màn hình và triển khai | Điều hướng thể hiện quyền và đường đi; triển khai thể hiện nút và kết nối. | Điều hướng là góc nhìn trải nghiệm; triển khai dùng UML. |

Mỗi khối PlantUML độc lập và được kết xuất bằng công cụ hỗ trợ PlantUML. Quy ước UML theo [1], cách thể hiện bằng PlantUML theo [2]–[4].

### 1.4. Danh mục ca sử dụng

| Mã | Tên ca sử dụng | Tác nhân chính | Mô tả |
| --- | --- | --- | --- |
| UC01 | Đăng ký tài khoản | Khách vãng lai | Tạo tài khoản và gửi thư xác minh. |
| UC02 | Xác minh email | Khách vãng lai | Xác nhận quyền sở hữu email bằng liên kết hợp lệ. |
| UC03 | Đăng nhập bằng mật khẩu | Khách vãng lai | Xác thực bằng email và mật khẩu. |
| UC04 | Đăng nhập bằng Google | Khách vãng lai | Sử dụng định danh Google đã được xác minh. |
| UC05 | Đăng xuất | Người dùng đã đăng nhập | Kết thúc phiên trên thiết bị đang sử dụng. |
| UC06 | Khôi phục mật khẩu | Khách vãng lai | Đặt lại mật khẩu bằng liên kết gửi qua email. |
| UC07 | Cập nhật hồ sơ và ảnh đại diện | Người dùng đã đăng nhập | Cập nhật thông tin và hình ảnh cá nhân. |
| UC08 | Quản lý địa chỉ nhận hàng | Người dùng đã đăng nhập | Thêm, sửa, xóa và chọn địa chỉ mặc định. |
| UC09 | Đổi mật khẩu | Người dùng đã đăng nhập | Thay đổi mật khẩu sau khi kiểm tra mật khẩu hiện tại. |
| UC10 | Gửi lại thư xác minh | Khách vãng lai | Nhận liên kết xác minh mới khi cần. |
| UC11 | Tra cứu sản phẩm | Người mua | Duyệt, tìm kiếm, lọc và sắp xếp sản phẩm. |
| UC12 | Xem chi tiết sản phẩm | Người mua | Xem ảnh, giá, đánh giá; chọn màu và kích cỡ. |
| UC13 | Quản lý giỏ hàng | Người mua | Thêm hàng, sửa số lượng, xóa hàng và gộp khi đăng nhập. |
| UC14 | Quản lý yêu thích | Khách hàng thành viên | Lưu hoặc bỏ sản phẩm yêu thích. |
| UC15 | Xem lịch sử sản phẩm | Người mua | Xem lại các sản phẩm đã truy cập. |
| UC16 | Nhận gợi ý sản phẩm | Người mua | Nhận gợi ý tại trang chủ, chi tiết và giỏ hàng. |
| UC17 | Xem sản phẩm bán chạy | Người mua | Xem sản phẩm có số liệu bán hoặc danh sách khám phá thay thế. |
| UC18 | Đặt hàng | Khách hàng thành viên | Xác nhận địa chỉ, giỏ hàng và tổng tiền để tạo đơn. |
| UC19 | Sử dụng mã giảm giá | Khách hàng thành viên | Kiểm tra và áp dụng ưu đãi đủ điều kiện. |
| UC20 | Đặt hàng trả tiền khi nhận hàng | Khách hàng thành viên | Chọn phương thức thanh toán khi giao hàng. |
| UC21 | Đặt hàng thanh toán qua ZaloPay | Khách hàng thành viên | Khởi tạo giao dịch và thực hiện thanh toán trực tuyến. |
| UC22 | Xem và tiếp tục thanh toán | Khách hàng thành viên | Xem kết quả đã xác minh hoặc tiếp tục giao dịch còn hợp lệ. |
| UC23 | Theo dõi đơn hàng | Khách hàng thành viên | Xem danh sách, chi tiết và lịch sử xử lý đơn của mình. |
| UC24 | Hủy đơn hàng | Khách hàng thành viên | Hủy đơn thuộc quyền sở hữu khi còn đủ điều kiện. |
| UC25 | Yêu cầu trả hàng | Khách hàng thành viên | Đề nghị trả toàn bộ đơn hàng và theo dõi kết quả. |
| UC26 | Đánh giá sản phẩm | Khách hàng thành viên | Gửi điểm và nội dung đánh giá cho sản phẩm đã mua. |
| UC27 | Quản trị sản phẩm | Quản trị viên | Quản lý thông tin, hình ảnh, lựa chọn màu/kích cỡ và trạng thái bán. |
| UC28 | Quản trị danh mục, thương hiệu và nhãn | Quản trị viên | Quản lý dữ liệu phân loại sản phẩm. |
| UC29 | Quản lý tồn kho | Quản trị viên | Tra cứu, điều chỉnh số lượng và theo dõi hàng sắp hết. |
| UC30 | Quản lý mã giảm giá | Quản trị viên | Quản lý điều kiện, thời hạn và hạn mức sử dụng mã. |
| UC31 | Xử lý đơn hàng | Quản trị viên | Xác nhận, chuẩn bị, giao, hoàn tất hoặc hủy đơn theo điều kiện. |
| UC32 | Xử lý yêu cầu trả hàng | Quản trị viên | Chấp nhận hoặc từ chối; xử lý hoàn kho và lượt dùng mã khi phù hợp. |
| UC33 | Quản lý người dùng | Quản trị viên | Tra cứu hồ sơ, lịch sử đơn; khóa và mở khóa tài khoản. |
| UC34 | Kiểm duyệt đánh giá | Quản trị viên | Xem và chấp nhận hoặc từ chối đánh giá. |
| UC35 | Tổng hợp báo cáo kinh doanh | Quản trị viên | Khai thác doanh thu, đơn hàng, sản phẩm và khách hàng theo kỳ. |
| UC36 | Xuất báo cáo | Quản trị viên | Kết xuất báo cáo kinh doanh thành tệp dữ liệu. |
| UC37 | Theo dõi hiệu quả gợi ý sản phẩm | Quản trị viên | Phân tích lượt hiển thị, lượt nhấp, tỷ lệ nhấp và độ bao phủ. |
| UC38 | Cập nhật gợi ý cho khách hàng | Quản trị viên | Yêu cầu tính lại danh sách gợi ý cho tài khoản được chọn. |
| UC39 | Theo dõi thông báo và đánh dấu đã đọc | Quản trị viên | Xem công việc phát sinh và quản lý trạng thái đã đọc. |

## 2. Mô hình hóa bối cảnh và phân rã chức năng

### Hình 01. Sơ đồ ngữ cảnh hệ thống

#### 1. Mục đích sơ đồ

Xác định ranh giới hệ thống, các tác nhân ngoài và các nhóm thông tin trao đổi. Toàn bộ xử lý bên trong được biểu diễn bằng một tiến trình duy nhất.

![Hình 01. Sơ đồ ngữ cảnh hệ thống](hinh-ve/01-context-dfd.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startdot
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
@enddot
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| Tiến trình 0 | Toàn bộ hệ thống bán hàng HCL Fashion. |
| Khách vãng lai | Tra cứu, đăng ký, đăng nhập và sử dụng giỏ hàng chưa gắn tài khoản. |
| Khách hàng thành viên | Thực hiện mua hàng và quản lý dữ liệu thuộc tài khoản. |
| Quản trị viên | Cung cấp dữ liệu quản trị, quyết định xử lý và khai thác báo cáo. |
| ZaloPay | Tiếp nhận giao dịch và cung cấp kết quả thanh toán. |
| Thư điện tử; Google | Hai dịch vụ ngoài hỗ trợ thông báo và xác thực định danh. |

#### 4. Nhận xét và đánh giá kiến trúc

Ranh giới rõ ràng giúp phân biệt dữ liệu do người dùng cung cấp với kết quả do dịch vụ ngoài xác nhận. Luồng mang tên dữ liệu, không mô tả lời gọi xử lý.

Giới hạn và điều kiện: Sử dụng quy ước Yourdon–DeMarco: hình tròn là tiến trình, hình chữ nhật là tác nhân ngoài. Không có kho dữ liệu ở mức ngữ cảnh. Luồng Google mô tả quan hệ định danh ở mức lôgic, không yêu cầu giao tiếp mạng mới cho từng lần đăng nhập; kết quả tiếp nhận thư không đồng nghĩa người nhận đã đọc thư.

### Hình 02. Sơ đồ phân rã chức năng tổng thể

#### 1. Mục đích sơ đồ

Thiết lập cấu trúc chức năng có thứ bậc, phân định hai khối người dùng và quản trị. Các nhánh chi tiết được triển khai ở hai sơ đồ tiếp theo.

![Hình 02. Sơ đồ phân rã chức năng tổng thể](hinh-ve/02-bfd-overview.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startwbs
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
@endwbs
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| Mức hệ thống | Hệ thống HCL Fashion. |
| Khối người dùng | Các hoạt động trước, trong và sau mua hàng. |
| Khối quản trị | Quản trị dữ liệu, thực hiện nghiệp vụ và giám sát hoạt động. |
| Nhánh chức năng | Một nhóm công việc cùng mục đích nghiệp vụ. |

#### 4. Nhận xét và đánh giá kiến trúc

Cây phân rã cho phép kiểm tra phạm vi theo từng khối mà không trộn lẫn tác vụ phát triển phần mềm với chức năng của hệ thống.

Giới hạn và điều kiện: Đường nối thể hiện quan hệ bao hàm chức năng, không phải thứ tự xử lý hoặc luồng dữ liệu. Cấp khối là cấp tổ chức phạm vi; mức 0–1–2 của từng khối được chi tiết hóa bên dưới.

### Hình 03. Phân rã chức năng khối người dùng

#### 1. Mục đích sơ đồ

Phân rã khối người dùng từ phạm vi chung đến các nghiệp vụ lớn và chức năng chi tiết, bao quát khách vãng lai và khách hàng thành viên.

![Hình 03. Phân rã chức năng khối người dùng](hinh-ve/03-bfd-storefront.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startwbs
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
@endwbs
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| Mức 0 | Khối người dùng. |
| Mức 1 | Sáu nhóm từ quản lý tài khoản đến đánh giá và gợi ý. |
| Mức 2 | Các chức năng thực hiện mục tiêu mua sắm cụ thể. |
| Giỏ hàng; lịch sử xem | Có thể sử dụng trước đăng nhập; quyền và cách lưu phụ thuộc trạng thái tài khoản. |

#### 4. Nhận xét và đánh giá kiến trúc

Phân rã theo hành trình mua sắm làm rõ chức năng trước mua, giao dịch và sau mua. Gợi ý sản phẩm được xem là tiện ích hỗ trợ, không phải điều kiện để đặt hàng.

Giới hạn và điều kiện: Khách vãng lai phải đăng nhập trước khi đặt hàng. Mô hình không bổ sung xác thực OTP, theo dõi vận đơn của hãng vận chuyển hay phát hành hóa đơn điện tử.

### Hình 04. Phân rã chức năng khối quản trị

#### 1. Mục đích sơ đồ

Làm rõ phạm vi điều hành cửa hàng từ quản trị dữ liệu đến xử lý giao dịch, giám sát và tiếp nhận cảnh báo.

![Hình 04. Phân rã chức năng khối quản trị](hinh-ve/04-bfd-admin.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startwbs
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
@endwbs
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| Mức 0 | Khối quản trị. |
| Mức 1 | Sáu nhóm quản trị dữ liệu, giao dịch và vận hành. |
| Mức 2 | Các chức năng quản trị chi tiết theo quyền truy cập. |
| Thông báo vận hành | Gắn với đơn cần xử lý, yêu cầu trả hàng, đánh giá chờ duyệt và tồn kho thấp. |

#### 4. Nhận xét và đánh giá kiến trúc

Chức năng điều chỉnh kho, xử lý đơn và trả hàng được tách biệt để tránh nhầm lẫn giữa dữ liệu tồn kho và trạng thái thực hiện đơn. Thông báo hỗ trợ điều hướng tới công việc cần xử lý.

Giới hạn và điều kiện: Chấp nhận trả hàng không tự động chuyển tiền hoàn trả qua cổng thanh toán. Mô hình hiện tại không có quản lý nhà cung cấp, phiếu nhập kho hoặc nhiều cửa hàng.

## 3. Mô hình hóa yêu cầu và tác nhân

### Hình 05. Sơ đồ ca sử dụng tổng quan

#### 1. Mục đích sơ đồ

Cung cấp góc nhìn phạm vi và tác nhân trước khi đi vào ca sử dụng chi tiết của từng phân hệ.

![Hình 05. Sơ đồ ca sử dụng tổng quan](hinh-ve/05-usecase-overall.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startuml
title Các ca sử dụng tổng quan của HCL Fashion
skinparam defaultFontName Arial
skinparam defaultFontSize 14
skinparam shadowing false
skinparam linetype ortho
skinparam packageStyle rectangle
skinparam usecaseBackgroundColor #F8FAFC
skinparam rectangleBackgroundColor #EFF6FF
skinparam ArrowColor #475569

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
@enduml
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| Khách vãng lai | Tra cứu, giỏ hàng và nhận gợi ý chưa yêu cầu tài khoản. |
| Khách hàng thành viên | Thực hiện đặt hàng, theo dõi đơn, gửi trả hàng và đánh giá. |
| Quản trị viên | Quản trị và quyết định xử lý các nghiệp vụ được phân quyền. |
| Dịch vụ ngoài | Google hỗ trợ định danh; ZaloPay xử lý thanh toán; thư điện tử chuyển thông báo. |

#### 4. Nhận xét và đánh giá kiến trúc

Tách người sử dụng và dịch vụ hỗ trợ làm rõ trách nhiệm tại ranh giới hệ thống. Các mục trên là nhóm mục tiêu; quan hệ bắt buộc và mở rộng được thể hiện ở sơ đồ chi tiết.

Giới hạn và điều kiện: Không suy diễn khách vãng lai có quyền đặt hàng hoặc quản trị viên có quyền thay mặt khách sử dụng mọi dữ liệu cá nhân. “Hệ thống” không được vẽ như một tác nhân đứng ngoài chính nó.

### Hình 06. Ca sử dụng xác thực và tài khoản

#### 1. Mục đích sơ đồ

Mô tả mục tiêu đăng ký, xác thực và quản lý dữ liệu cá nhân; phân biệt hai hình thức đăng nhập hiện có.

![Hình 06. Ca sử dụng xác thực và tài khoản](hinh-ve/06-usecase-account.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startuml
title Phân hệ xác thực và tài khoản
skinparam defaultFontName Arial
skinparam defaultFontSize 14
skinparam shadowing false
skinparam linetype ortho
skinparam packageStyle rectangle
skinparam usecaseBackgroundColor #F8FAFC
skinparam rectangleBackgroundColor #EFF6FF
skinparam ArrowColor #475569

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
@enduml
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| Khách vãng lai | Chưa có phiên đăng nhập hợp lệ. |
| Người dùng đã đăng nhập | Khách hàng hoặc quản trị viên thao tác trên hồ sơ của chính mình. |
| «include» | Khôi phục mật khẩu luôn kiểm tra liên kết trước khi cho phép thay đổi. |
| «extend» | Gửi lại thư là nhánh bổ sung khi quá trình xác minh không thể tiếp tục với thư cũ. |

#### 4. Nhận xét và đánh giá kiến trúc

Quy trình xác minh email được tách khỏi đăng ký để phản ánh việc người dùng mở thư ở một thời điểm khác. Cập nhật hồ sơ không trao quyền cập nhật hồ sơ của người khác.

Giới hạn và điều kiện: Đăng nhập hiện có bằng mật khẩu hoặc Google; không mô tả OTP. Gửi lại thư cũng có thể được khởi tạo trực tiếp, không bắt buộc phải hoàn tất ca xác minh trước đó. Bảo vệ phiên và kiểm tra quyền là điều kiện chung, không nhân bản thành quan hệ bao hàm ở mọi ca sử dụng.

### Hình 07. Ca sử dụng danh mục và mua sắm

#### 1. Mục đích sơ đồ

Phân định chức năng mua sắm chung với các mục tiêu yêu cầu tài khoản: yêu thích, đặt hàng và đánh giá sản phẩm đã mua.

![Hình 07. Ca sử dụng danh mục và mua sắm](hinh-ve/07-usecase-shopping.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startuml
title Phân hệ danh mục và mua sắm
skinparam defaultFontName Arial
skinparam defaultFontSize 14
skinparam shadowing false
skinparam linetype ortho
skinparam packageStyle rectangle
skinparam usecaseBackgroundColor #F8FAFC
skinparam rectangleBackgroundColor #EFF6FF
skinparam ArrowColor #475569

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
@enduml
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| Người mua | Tác nhân khái quát cho khách vãng lai và khách hàng thành viên. |
| Quan hệ khái quát hóa | Hai loại người mua kế thừa các ca tra cứu, giỏ hàng, lịch sử xem và gợi ý. |
| Chức năng thành viên | Quản lý yêu thích, đặt hàng và đánh giá theo điều kiện. |

#### 4. Nhận xét và đánh giá kiến trúc

Kế thừa tác nhân thể hiện khả năng chung mà không gán quyền thành viên cho khách vãng lai. Không dùng quan hệ bao hàm để diễn tả việc chuyển từ một màn hình sang màn hình khác.

Giới hạn và điều kiện: Đăng nhập là tiền điều kiện của giao dịch tài khoản. Các chi tiết thanh toán và đơn hàng được mô tả ở sơ đồ tiếp theo; gợi ý lỗi không làm mất khả năng quản lý giỏ hàng.

### Hình 08. Ca sử dụng thanh toán và đơn hàng

#### 1. Mục đích sơ đồ

Mô tả các nghiệp vụ tạo đơn, thanh toán, theo dõi và yêu cầu trả hàng của khách hàng thành viên.

![Hình 08. Ca sử dụng thanh toán và đơn hàng](hinh-ve/08-usecase-payment-orders.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startuml
title Phân hệ thanh toán và đơn hàng
skinparam defaultFontName Arial
skinparam defaultFontSize 14
skinparam shadowing false
skinparam linetype ortho
skinparam packageStyle rectangle
skinparam usecaseBackgroundColor #F8FAFC
skinparam rectangleBackgroundColor #EFF6FF
skinparam ArrowColor #475569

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
@enduml
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| Khách hàng thành viên | Thực hiện giao dịch trên tài khoản và đơn hàng thuộc quyền sở hữu. |
| Kiểm tra giá và tồn kho | Bắt buộc trước khi hình thành đơn. |
| Phương thức thanh toán | Các nhánh lựa chọn trả tiền khi nhận hàng hoặc thanh toán qua ZaloPay. |
| Yêu cầu trả hàng | Đề nghị trả toàn bộ đơn khi thỏa các điều kiện nghiệp vụ. |

#### 4. Nhận xét và đánh giá kiến trúc

Phân biệt bước xác nhận giá và kho bắt buộc với ưu đãi tùy chọn. Kết quả thanh toán phải được kiểm tra độc lập với dữ liệu chuyển hướng từ trình duyệt.

Giới hạn và điều kiện: Hai phương thức là các chuyên biệt hóa của việc đặt hàng, không phải hai bước bắt buộc nối tiếp. Chỉ chọn một phương thức cho mỗi đơn. Chưa có hóa đơn điện tử, tra cứu vận đơn tích hợp hoặc hoàn tiền tự động qua cổng thanh toán. Hủy đơn và trả hàng là mục tiêu riêng, có tiền điều kiện, không phải luôn được mở rộng từ ca theo dõi đơn.

### Hình 09. Ca sử dụng quản trị và vận hành

#### 1. Mục đích sơ đồ

Xác định các mục tiêu quản trị và các ràng buộc khi quyết định xử lý nghiệp vụ.

![Hình 09. Ca sử dụng quản trị và vận hành](hinh-ve/09-usecase-admin.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startuml
title Phân hệ quản trị và vận hành
skinparam defaultFontName Arial
skinparam defaultFontSize 14
skinparam shadowing false
skinparam linetype ortho
skinparam packageStyle rectangle
skinparam usecaseBackgroundColor #F8FAFC
skinparam rectangleBackgroundColor #EFF6FF
skinparam ArrowColor #475569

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
@enduml
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| Quản trị viên | Tác nhân có quyền thực hiện chức năng quản trị theo điều kiện nghiệp vụ. |
| Kiểm tra điều kiện chuyển trạng thái | Bắt buộc trước khi ghi nhận bước xử lý đơn. |
| Xuất báo cáo | Mở rộng tùy chọn của việc khai thác báo cáo kinh doanh. |
| Thông báo quản trị | Hỗ trợ nhận diện và truy cập công việc cần xử lý. |

#### 4. Nhận xét và đánh giá kiến trúc

Phân hệ thể hiện cả quản trị dữ liệu lẫn giám sát hoạt động. Kiểm tra điều kiện trước chuyển trạng thái giảm nguy cơ xác nhận đơn chưa đủ điều kiện thanh toán.

Giới hạn và điều kiện: Cập nhật gợi ý cho một khách hàng là chức năng chủ động của quản trị viên; cập nhật tự động theo hành vi là xử lý nội bộ. Chỉ chấp nhận trả hàng không chứng minh tiền đã được hoàn; báo cáo lượt nhấp không tự chứng minh tăng doanh thu.

## 4. Quy trình nghiệp vụ, tương tác và trạng thái

### Hình 10. Hoạt động đặt hàng và thanh toán

#### 1. Mục đích sơ đồ

Mô tả toàn bộ hoạt động từ xác nhận giỏ hàng đến nhận kết quả đặt hàng, phân biệt thanh toán khi nhận hàng với thanh toán trực tuyến.

![Hình 10. Hoạt động đặt hàng và thanh toán](hinh-ve/10-checkout-activity.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startuml
!pragma useVerticalIf on
title Hoạt động đặt hàng và thanh toán
skinparam shadowing false
skinparam defaultFontName Arial
skinparam defaultFontSize 15
skinparam sequenceMessageAlign center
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
@enduml
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| Khách hàng | Chọn thông tin nhận hàng, phương thức thanh toán và thực hiện trả tiền. |
| Hệ thống bán hàng | Kiểm tra dữ liệu, giữ hàng, lập đơn và điều phối thanh toán. |
| ZaloPay | Khởi tạo phiên thanh toán và cung cấp kết quả giao dịch. |
| Giao dịch dữ liệu đặt hàng | Bảo đảm đơn, số lượng đang giữ, lượt dùng mã và giỏ hàng được cập nhật nhất quán. |
| Xử lý bù | Khôi phục các tài nguyên nếu khởi tạo thanh toán thất bại và đơn còn chờ xử lý. |

#### 4. Nhận xét và đánh giá kiến trúc

Việc kiểm tra lại giá và hàng tồn tại thời điểm đặt hàng ngăn dữ liệu giỏ hàng cũ quyết định giao dịch. Giao dịch đặt hàng được xác nhận trước khi liên hệ cổng thanh toán; xử lý bù được dùng khi hai phía không thể hoàn thành đồng thời. Việc giữ khóa đơn trong lúc khởi tạo thanh toán có thể làm tăng thời gian chờ khi dịch vụ bên ngoài phản hồi chậm.

Giới hạn và điều kiện: Không tồn tại giao dịch dữ liệu phân tán bao trùm hệ thống bán hàng và ZaloPay. Hết thời gian chờ không chứng minh phía cổng thanh toán chưa thu tiền. Sau xử lý bù, bản ghi thanh toán có thể còn chờ xử lý và cần đối soát; sơ đồ không khẳng định đã hoàn tiền.

### Hình 11. Hoạt động xác minh và đối soát thanh toán

#### 1. Mục đích sơ đồ

Phân biệt thông báo thanh toán từ cổng dịch vụ với kết quả truy vấn đối soát, đồng thời mô tả các nhánh trùng lặp, đang chờ và thành công đến muộn.

![Hình 11. Hoạt động xác minh và đối soát thanh toán](hinh-ve/11-payment-result-activity.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startuml
!pragma useVerticalIf on
title Hoạt động xác minh và đối soát thanh toán
skinparam shadowing false
skinparam defaultFontName Arial
skinparam defaultFontSize 15
skinparam sequenceMessageAlign center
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
@enduml
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| Chữ ký xác minh | Xác định thông báo có xuất phát từ nguồn được tin cậy và nội dung không bị sửa. |
| Mã giao dịch và số tiền | Hai thông tin bắt buộc phải khớp trước khi ghi nhận kết quả thành công. |
| Xử lý lặp an toàn | Thông báo đã ghi nhận không làm phát sinh lần cập nhật nghiệp vụ thứ hai. |
| Kết quả đang chờ | Trạng thái chưa đủ căn cứ xác định thành công hoặc thất bại. |
| Thành công đến muộn | Thanh toán được xác minh sau khi đơn đã hủy; không được tự giao lại hàng. |

#### 4. Nhận xét và đánh giá kiến trúc

Kết quả từ trình duyệt không được dùng làm bằng chứng đã thanh toán. Kiểm tra chữ ký, số tiền và khóa dữ liệu giúp ngăn giả mạo, nhầm giao dịch và cập nhật đồng thời. Nhánh thành công đến muộn bảo toàn quyết định hủy đơn, đồng thời tạo dấu hiệu để nhân viên xử lý tiền.

Giới hạn và điều kiện: Dấu hiệu hoàn tiền thủ công không xác nhận tiền đã về khách hàng. Đối soát định kỳ phụ thuộc cấu hình vận hành; không giả định luôn được bật. Kết quả truy vấn đang chờ không làm giảm trạng thái đã thành công.

### Hình 12. Hoạt động xử lý đơn hàng của quản trị viên

#### 1. Mục đích sơ đồ

Mô tả các hành động của quản trị viên trong xác nhận, xử lý, giao hàng, hoàn tất và hủy đơn.

![Hình 12. Hoạt động xử lý đơn hàng của quản trị viên](hinh-ve/12-fulfillment-activity.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startuml
!pragma useVerticalIf on
title Hoạt động xử lý đơn hàng của quản trị viên
skinparam shadowing false
skinparam defaultFontName Arial
skinparam defaultFontSize 15
skinparam sequenceMessageAlign center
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
@enduml
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| Đối chiếu trạng thái | Phát hiện đơn đã thay đổi trong khi quản trị viên đang xem. |
| Điều kiện thanh toán | Đơn thanh toán trực tuyến phải được xác minh đã trả tiền trước khi xử lý giao hàng. |
| Đã giao thành công | Thời điểm trừ hàng đã giữ và ghi nhận tiền đối với phương thức trả khi nhận. |
| Hoàn tất đơn hàng | Bước xác nhận tiếp theo do quản trị viên thực hiện sau khi giao thành công. |
| Hủy đơn | Chỉ cho phép trước khi đơn chuyển sang đang xử lý. |

#### 4. Nhận xét và đánh giá kiến trúc

Chuyển trạng thái theo trình tự giúp cửa hàng kiểm soát trách nhiệm và lịch sử giao hàng. Đối chiếu trạng thái trước cập nhật giảm rủi ro hai nhân viên xử lý cùng đơn theo thông tin cũ. Điều chỉnh tồn kho được gắn với sự kiện nghiệp vụ rõ ràng thay vì mỗi lần xem hoặc sửa đơn.

Giới hạn và điều kiện: Trạng thái đang giao là thông tin do cửa hàng cập nhật, không phải dữ liệu vận đơn lấy từ hãng vận chuyển. Hoàn tất đơn hàng hiện là thao tác quản trị, không khẳng định có tự động hoàn tất sau một số ngày. Trả hàng được quản lý bằng quy trình riêng.

### Hình 13. Tuần tự đăng nhập và xác thực quyền truy cập

#### 1. Mục đích sơ đồ

Mô tả đăng nhập bằng mật khẩu hoặc danh tính Google và cách hệ thống kiểm soát những lần truy cập tiếp theo.

![Hình 13. Tuần tự đăng nhập và xác thực quyền truy cập](hinh-ve/13-authentication-sequence.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startuml
title Tuần tự đăng nhập và xác thực quyền truy cập
skinparam shadowing false
skinparam defaultFontName Arial
skinparam defaultFontSize 15
skinparam sequenceMessageAlign center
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
@enduml
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| Người dùng | Cung cấp thông tin đăng nhập và yêu cầu sử dụng chức năng. |
| Phân hệ xác thực | Xác minh danh tính và cấp chứng thực phiên. |
| Dịch vụ danh tính Google | Nguồn danh tính bên ngoài được xác minh độc lập. |
| Dữ liệu tài khoản và phiên | Lưu trạng thái tài khoản, quyền và thông tin kiểm chứng phiên. |
| Kiểm soát truy cập | Kiểm tra chứng thực còn hiệu lực, tài khoản hoạt động và quyền sử dụng. |

#### 4. Nhận xét và đánh giá kiến trúc

Đối chiếu tài khoản khi truy cập giúp việc khóa tài khoản có hiệu lực với các chứng thực cũ. Chứng thực làm mới được thay thế sau mỗi lần dùng, giảm khả năng sử dụng lặp. Lỗi gộp giỏ hàng sau đăng nhập không được biến lần đăng nhập hợp lệ thành thất bại.

Giới hạn và điều kiện: Sơ đồ không đưa đăng nhập bằng mã dùng một lần vào phạm vi hiện có. Đăng xuất thu hồi khả năng làm mới phiên nhưng không đồng nghĩa mọi chứng thực truy cập đã cấp đều bị thu hồi tức thì. Việc đổi hoặc khôi phục mật khẩu có giới hạn khác thao tác khóa tài khoản.

### Hình 14. Tuần tự đặt hàng qua cổng thanh toán ZaloPay

#### 1. Mục đích sơ đồ

Làm rõ thứ tự tương tác giữa đặt hàng, tồn kho, dữ liệu bán hàng và cổng thanh toán, nhất là trường hợp khởi tạo thanh toán thất bại.

![Hình 14. Tuần tự đặt hàng qua cổng thanh toán ZaloPay](hinh-ve/14-checkout-sequence.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startuml
title Tuần tự đặt hàng qua cổng thanh toán ZaloPay
skinparam shadowing false
skinparam defaultFontName Arial
skinparam defaultFontSize 15
skinparam sequenceMessageAlign center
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
@enduml
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| Điều phối đặt hàng | Đảm nhiệm kiểm tra giỏ, lập đơn và quyết định xử lý bù. |
| Quản lý hàng và ưu đãi | Giữ hàng và sử dụng mã giảm giá sau khi kiểm tra lại điều kiện. |
| Dữ liệu bán hàng | Lưu thông tin đơn, chi tiết giá, địa chỉ và lịch sử tại thời điểm đặt. |
| Xử lý thanh toán | Tạo bản ghi chờ xử lý, liên hệ ZaloPay và lưu thông tin trả về. |
| Xử lý bù | Khôi phục tài nguyên của đơn khi khởi tạo thất bại, với điều kiện trạng thái đơn còn phù hợp. |

#### 4. Nhận xét và đánh giá kiến trúc

Giữ bản ghi thanh toán trước khi gọi bên ngoài giúp nhận diện giao dịch khi có thông báo trả về bất đồng bộ. Thông tin giá và địa chỉ được lưu riêng theo đơn để lịch sử mua hàng không thay đổi khi khách sửa hồ sơ hoặc cửa hàng sửa sản phẩm. Hệ thống vẫn cần xử lý quá thời gian chờ như một tình huống chưa chắc chắn.

Giới hạn và điều kiện: Giai đoạn liên hệ ZaloPay hiện có thể giữ khóa dữ liệu đơn trong lúc chờ phản hồi. Hết thời gian chờ không bảo đảm giao dịch bên ngoài chưa tồn tại. Xử lý bù không xác nhận đã hoàn tiền và không sửa mọi trạng thái thanh toán ngay lập tức.

### Hình 15. Tuần tự tiếp nhận kết quả thanh toán trực tuyến

#### 1. Mục đích sơ đồ

Thể hiện giao tiếp bất đồng bộ giữa cổng thanh toán và hệ thống bán hàng, bao gồm kiểm chứng dữ liệu, chống cập nhật lặp và cập nhật đơn.

![Hình 15. Tuần tự tiếp nhận kết quả thanh toán trực tuyến](hinh-ve/15-payment-callback-sequence.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startuml
title Tuần tự tiếp nhận kết quả thanh toán trực tuyến
skinparam shadowing false
skinparam defaultFontName Arial
skinparam defaultFontSize 15
skinparam sequenceMessageAlign center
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
@enduml
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| Thông báo từ ZaloPay | Kết quả gửi trực tiếp từ cổng thanh toán, độc lập với việc khách còn mở trình duyệt hay không. |
| Khóa giao dịch | Tuần tự hóa việc xử lý các thông báo đồng thời cho cùng thanh toán. |
| Quản lý đơn hàng | Đối chiếu số tiền và quyết định có xác nhận đơn hay giữ nguyên đơn đã hủy. |
| Thông tin sau xác nhận dữ liệu | Chỉ chuyển thông tin thanh toán thành công sau khi thay đổi nghiệp vụ được xác nhận. |

#### 4. Nhận xét và đánh giá kiến trúc

Cơ chế nhận kết quả không phụ thuộc vào việc khách quay lại trang kết quả. Việc kiểm tra trùng lặp ngăn nhiều thông báo cùng một giao dịch tạo nhiều lần cập nhật. Trường hợp thanh toán đến muộn được xử lý riêng để không tự tạo lại nghĩa vụ giao hàng cho đơn đã hủy.

Giới hạn và điều kiện: Việc chuyển thông tin sang dịch vụ thông báo không có cơ chế lưu phát tin bền vững gắn nguyên tử với giao dịch dữ liệu, nên lỗi hạ tầng có thể làm mất tác vụ gửi thông tin. Cần quy trình kiểm tra và đối soát; không coi tín hiệu yêu cầu hoàn tiền thủ công là bằng chứng đã hoàn tiền.

### Hình 16. Chuyển trạng thái đơn hàng

#### 1. Mục đích sơ đồ

Mô hình hóa vòng đời đơn hàng và các điều kiện chuyển trạng thái, tách biệt tiến trình giao hàng với kết quả thu tiền.

![Hình 16. Chuyển trạng thái đơn hàng](hinh-ve/16-order-state.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startuml
title Chuyển trạng thái đơn hàng
skinparam shadowing false
skinparam defaultFontName Arial
skinparam defaultFontSize 15
skinparam sequenceMessageAlign center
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
@enduml
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| Chờ xác nhận hoặc thanh toán | Trạng thái mới lập; đơn trả tiền khi nhận chờ xác nhận, đơn trực tuyến chờ kết quả thanh toán. |
| Đã xác nhận | Đơn được chấp nhận để chuẩn bị xử lý; chưa hàm ý đã thu tiền với mọi phương thức. |
| Đang xử lý và đang giao | Các bước tiếp nhận, chuẩn bị và giao hàng do cửa hàng cập nhật. |
| Đã giao thành công | Đã giao hàng; trừ hàng giữ và thu tiền đối với phương thức trả khi nhận. |
| Hoàn tất đơn hàng | Bước kết thúc vận hành do quản trị viên xác nhận sau giao thành công. |
| Đã trả hàng | Đơn đã được chấp nhận trả toàn bộ theo quy trình trả hàng. |

#### 4. Nhận xét và đánh giá kiến trúc

Máy trạng thái giúp ngăn bỏ qua bước, hủy sai giai đoạn và nhầm lẫn giữa đã xác nhận với đã thanh toán. Trạng thái đã giao thành công được giữ riêng với hoàn tất để thể hiện chính xác quá trình vận hành và điều kiện trả hàng.

Giới hạn và điều kiện: Hết hạn chờ thanh toán phụ thuộc tác vụ vận hành được cấu hình. Không có trạng thái đơn mang tên đã thanh toán hoặc hoàn tiền; hai khái niệm này thuộc dữ liệu thanh toán. Chấp nhận trả hàng không gọi cổng dịch vụ để hoàn tiền tự động.

### Hình 17. Chuyển trạng thái giao dịch thanh toán trực tuyến

#### 1. Mục đích sơ đồ

Mô tả trạng thái của giao dịch thanh toán với cổng bên ngoài và khả năng hiệu chỉnh khi kết quả thành công được xác minh muộn.

![Hình 17. Chuyển trạng thái giao dịch thanh toán trực tuyến](hinh-ve/17-payment-state.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startuml
title Chuyển trạng thái giao dịch thanh toán trực tuyến
skinparam shadowing false
skinparam defaultFontName Arial
skinparam defaultFontSize 15
skinparam sequenceMessageAlign center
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
@enduml
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| Chờ kết quả | Đã có mã giao dịch nhưng chưa có kết quả cuối cùng đáng tin cậy. |
| Thành công | Thông báo hoặc đối soát xác định đúng giao dịch đã thanh toán. |
| Thất bại | Có kết quả thất bại hoặc giao dịch của đơn hủy được đóng theo quy trình. |
| Thành công đến muộn | Kết quả xác minh hợp lệ có thể đến sau khi giao dịch đã được đánh dấu thất bại. |
| Xử lý lặp an toàn | Thông báo cùng kết quả không gây lặp tác động nghiệp vụ. |

#### 4. Nhận xét và đánh giá kiến trúc

Việc cho phép thất bại chuyển thành thành công phản ánh tính bất đồng bộ của cổng thanh toán. Hệ thống tránh mất dấu khoản tiền đến muộn, đồng thời không đảo ngược kết quả thành công bằng một thông báo thất bại về sau.

Giới hạn và điều kiện: Sơ đồ này mô tả giao dịch cổng thanh toán, không thay thế trạng thái thanh toán lưu trên đơn. Dấu hiệu cần hoàn tiền sau hủy đơn không làm giao dịch cổng chuyển sang trạng thái đã hoàn tiền; chức năng hoàn tiền tự động chưa được xác lập.

### Hình 18. Chuyển trạng thái yêu cầu trả hàng

#### 1. Mục đích sơ đồ

Mô tả điều kiện tạo hồ sơ trả hàng, các quyết định xét duyệt và hệ quả nghiệp vụ của mỗi quyết định.

![Hình 18. Chuyển trạng thái yêu cầu trả hàng](hinh-ve/18-return-state.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startuml
title Chuyển trạng thái yêu cầu trả hàng
skinparam shadowing false
skinparam defaultFontName Arial
skinparam defaultFontSize 15
skinparam sequenceMessageAlign center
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
@enduml
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| Chờ xét duyệt | Hồ sơ trả toàn bộ đơn được gửi đúng điều kiện sở hữu, thanh toán và thời hạn. |
| Đã chấp nhận | Quản trị viên xác nhận đủ điều kiện nhận lại hàng; cập nhật đơn, kho và mã giảm giá. |
| Đã từ chối | Quyết định không chấp nhận, phải ghi lý do. |
| Thời hạn 7 ngày | Tính từ lần đầu ghi nhận giao thành công đến thời điểm khách gửi yêu cầu. |
| Đối chiếu phiên bản | Ngăn hai quản trị viên ghi đè các quyết định khác nhau dựa trên hồ sơ cũ. |

#### 4. Nhận xét và đánh giá kiến trúc

Tách hồ sơ trả hàng khỏi đơn hàng cho phép lưu nguyên yêu cầu và quyết định xét duyệt. Việc cập nhật tồn kho và lượt dùng mã cùng giao dịch giúp tránh hoàn lặp hoặc hoàn thiếu tài nguyên. Yêu cầu gửi đúng hạn vẫn có thể được xử lý sau thời hạn tiếp nhận.

Giới hạn và điều kiện: Không hỗ trợ trả một phần hoặc đổi sang sản phẩm khác trong phạm vi này. Quyết định đã chấp nhận và đã từ chối không chuyển đổi qua lại. Quy trình chuyển tiền hoàn lại cần được cửa hàng xử lý riêng; sơ đồ không khẳng định có hoàn tiền tự động.

### Hình 19. Tuần tự cập nhật gợi ý theo hoạt động mua sắm

#### 1. Mục đích sơ đồ

Giải thích cách hoạt động mua sắm dẫn đến cập nhật danh sách gợi ý và cách chia sẻ dữ liệu chung để giảm công việc tổng hợp lặp.

![Hình 19. Tuần tự cập nhật gợi ý theo hoạt động mua sắm](hinh-ve/19-recommendation-freshness-sequence.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startuml
title Tuần tự cập nhật gợi ý theo hoạt động mua sắm
skinparam shadowing false
skinparam defaultFontName Arial
skinparam defaultFontSize 15
skinparam sequenceMessageAlign center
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
@enduml
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| Ghi nhận hoạt động | Chỉ những hoạt động hợp lệ và mới được dùng để xác định nhu cầu cập nhật. |
| Kho dữ liệu nghiệp vụ | Cung cấp thông tin sản phẩm, thống kê chung và lịch sử hoạt động của người dùng. |
| Điều phối cập nhật | Áp dụng ngưỡng hoạt động, khoảng chờ và hàng chờ xử lý để tránh tính lại quá dày. |
| Dữ liệu dùng chung | Thông tin sản phẩm và thống kê chung được sử dụng lại tối đa 5 phút. |
| Xếp hạng theo người dùng | Đọc lịch sử mới của từng người dùng kết hợp với dữ liệu chung. |
| Cung cấp gợi ý | Đọc danh sách đã tính, kết hợp ngữ cảnh, lọc điều kiện mua và chọn nguồn thay thế khi cần. |
| Giao diện mua sắm | Gửi yêu cầu đến phân hệ cung cấp gợi ý; không truy cập trực tiếp kho dữ liệu. |

#### 4. Nhận xét và đánh giá kiến trúc

Tách hoạt động mua sắm khỏi tác vụ tính gợi ý giúp hạn chế tác động đến thao tác thêm giỏ. Dùng chung dữ liệu tổng hợp giúp giảm xử lý lặp giữa nhiều công việc gần nhau. Ngưỡng và khoảng chờ giới hạn tần suất tính lại, đồng thời vẫn cho phép hồ sơ ít dữ liệu được cập nhật sớm.

Giới hạn và điều kiện: Khoảng chờ không phải cam kết thời gian hoàn tất: còn thời gian đến lượt kiểm tra, xếp hàng và tính toán. Nhu cầu đang chờ và dữ liệu tổng hợp trong bộ nhớ có thể mất khi khởi động lại. Không có cơ chế tự đẩy danh sách mới vào trang đang mở; dữ liệu chung có thể cũ trong cửa sổ 5 phút. Cập nhật theo hoạt động mặc định bật, còn tính lại toàn bộ định kỳ phụ thuộc cấu hình riêng.

## 5. Mô hình hóa dữ liệu và điều hướng màn hình

### Hình 20. Mô hình dữ liệu tài khoản và an toàn truy cập

#### 1. Mục đích sơ đồ

Mô tả cấu trúc lưu trữ, khóa định danh và quan hệ dữ liệu của nhóm tài khoản và an toàn truy cập.

![Hình 20. Mô hình dữ liệu tài khoản và an toàn truy cập](hinh-ve/20-erd-account.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startuml
title Mô hình dữ liệu tài khoản và an toàn truy cập
hide circle
hide methods
skinparam shadowing false
skinparam linetype ortho
skinparam defaultFontName Arial
skinparam defaultFontSize 12
skinparam classAttributeIconSize 0

entity "users" as users {
  {field} * id : uuid <<PK>>
  {field} * email : varchar(255)
  {field} * username : varchar(50)
  {field} * password_hash : varchar(255)
  {field} * full_name : varchar(150)
  {field}   phone : varchar(20)
  {field}   avatar_url : text
  {field} * status : varchar(20)
  {field}   email_verified_at : timestamptz
  {field} * created_at : timestamptz
  {field} * updated_at : timestamptz
  {field}   avatar_public_id : varchar(255)
  {field} * security_version : bigint
  {field}   status_before_ban : varchar(20)
}
entity "roles" as roles {
  {field} * id : uuid <<PK>>
  {field} * name : varchar(50)
}
entity "user_roles" as user_roles {
  {field} * user_id : uuid <<PK, FK>>
  {field} * role_id : uuid <<PK, FK>>
}
entity "addresses" as addresses {
  {field} * id : uuid <<PK>>
  {field} * user_id : uuid <<FK>>
  {field} * full_name : varchar(150)
  {field} * phone : varchar(20)
  {field} * province : varchar(100)
  {field} * district : varchar(100)
  {field}   ward : varchar(100)
  {field} * street : varchar(255)
  {field} * is_default : boolean
  {field} * created_at : timestamptz
  {field} * updated_at : timestamptz
}
entity "refresh_tokens" as refresh_tokens {
  {field} * id : uuid <<PK>>
  {field} * user_id : uuid <<FK>>
  {field} * token_hash : varchar(255)
  {field}   device_info : varchar(255)
  {field} * expires_at : timestamptz
  {field} * is_revoked : boolean
  {field} * created_at : timestamptz
}
entity "email_verification_tokens" as email_verification_tokens {
  {field} * id : uuid <<PK>>
  {field} * user_id : uuid <<FK>>
  {field} * token_hash : varchar(64)
  {field} * is_used : boolean
  {field} * expires_at : timestamptz
  {field} * created_at : timestamptz
}
entity "password_reset_tokens" as password_reset_tokens {
  {field} * id : uuid <<PK>>
  {field} * user_id : uuid <<FK>>
  {field} * token_hash : varchar(255)
  {field} * is_used : boolean
  {field} * expires_at : timestamptz
  {field} * created_at : timestamptz
}
entity "security_audit_logs" as security_audit_logs {
  {field} * id : uuid <<PK>>
  {field}   user_id : uuid <<FK>>
  {field} * event_type : varchar(50)
  {field}   ip_address : varchar(45)
  {field}   user_agent : text
  {field}   metadata : jsonb
  {field} * created_at : timestamptz
}
entity "user_status_history" as user_status_history {
  {field} * id : uuid <<PK>>
  {field} * user_id : uuid <<FK>>
  {field}   admin_id : uuid <<FK>>
  {field} * previous_status : varchar(20)
  {field} * status : varchar(20)
  {field} * reason : varchar(1000)
  {field} * security_version : bigint
  {field} * created_at : timestamptz
}
users ||--o{ addresses : user_id
users ||--o{ email_verification_tokens : user_id
users ||--o{ password_reset_tokens : user_id
users ||--o{ refresh_tokens : user_id
users |o--o{ security_audit_logs : user_id
roles ||--o{ user_roles : role_id
users ||--o{ user_roles : user_id
users |o--o{ user_status_history : admin_id
users ||--o{ user_status_history : user_id
legend bottom
 PK: khóa chính; FK: khóa ngoại; *: trường bắt buộc.
 Chân quạ: nhiều; vòng tròn: có thể không có; vạch: một.
 Bảng có nhãn tham chiếu được mô tả đầy đủ ở sơ đồ dữ liệu khác.
 Quan hệ chỉ thể hiện ràng buộc khóa ngoại; không suy diễn từ tên trường.
endlegend
@enduml
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| users | Tài khoản người dùng |
| roles | Vai trò sử dụng hệ thống |
| user_roles | Phân công vai trò cho người dùng |
| addresses | Địa chỉ nhận hàng |
| refresh_tokens | Thông tin duy trì phiên đăng nhập |
| email_verification_tokens | Thông tin xác minh địa chỉ thư điện tử |
| password_reset_tokens | Thông tin khôi phục mật khẩu |
| security_audit_logs | Nhật ký an toàn tài khoản |
| user_status_history | Lịch sử trạng thái tài khoản |

#### 4. Nhận xét và đánh giá kiến trúc

Tách bảng chính và bảng liên kết giúp hạn chế lặp dữ liệu; khóa ngoại bảo vệ liên kết và các ràng buộc duy nhất giới hạn số bản ghi theo đúng quan hệ một–một hoặc nhiều–nhiều.

Giới hạn và điều kiện: Mô hình phản ánh định nghĩa dữ liệu được khảo sát, không xác nhận trạng thái của một cơ sở dữ liệu đang vận hành. Cột tham chiếu nghiệp vụ không có ràng buộc khóa ngoại không được vẽ thành quan hệ vật lý.

### Hình 21. Mô hình dữ liệu danh mục sản phẩm và tồn kho

#### 1. Mục đích sơ đồ

Mô tả cấu trúc lưu trữ, khóa định danh và quan hệ dữ liệu của nhóm danh mục sản phẩm và tồn kho.

![Hình 21. Mô hình dữ liệu danh mục sản phẩm và tồn kho](hinh-ve/21-erd-catalog.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startuml
title Mô hình dữ liệu danh mục sản phẩm và tồn kho
hide circle
hide methods
skinparam shadowing false
skinparam linetype ortho
skinparam defaultFontName Arial
skinparam defaultFontSize 12
skinparam classAttributeIconSize 0

entity "categories" as categories {
  {field} * id : uuid <<PK>>
  {field}   parent_id : uuid <<FK>>
  {field} * name : varchar(100)
  {field} * slug : varchar(120)
  {field}   description : text
  {field}   image_url : text
  {field} * sort_order : integer
  {field} * is_active : boolean
  {field} * created_at : timestamptz
  {field} * updated_at : timestamptz
}
entity "brands" as brands {
  {field} * id : uuid <<PK>>
  {field} * name : varchar(100)
  {field} * slug : varchar(120)
  {field}   description : text
  {field}   logo_url : text
  {field} * is_active : boolean
  {field} * created_at : timestamptz
}
entity "products" as products {
  {field} * id : uuid <<PK>>
  {field} * category_id : uuid <<FK>>
  {field} * brand_id : uuid <<FK>>
  {field} * name : varchar(300)
  {field} * slug : varchar(350)
  {field}   description : text
  {field} * status : varchar(20)
  {field}   gender : varchar(20)
  {field}   style : varchar(50)
  {field}   material : varchar(100)
  {field} * base_price : numeric(12,2)
  {field} * avg_rating : numeric(3,2)
  {field} * review_count : integer
  {field} * total_sold : integer
  {field} * created_at : timestamptz
  {field} * updated_at : timestamptz
}
entity "product_variants" as product_variants {
  {field} * id : uuid <<PK>>
  {field} * product_id : uuid <<FK>>
  {field} * sku : varchar(100)
  {field}   size : varchar(20)
  {field}   color : varchar(50)
  {field}   color_hex : varchar(7)
  {field} * price : numeric(12,2)
  {field}   original_price : numeric(12,2)
  {field}   image_url : text
  {field} * is_active : boolean
  {field} * created_at : timestamptz
  {field} * updated_at : timestamptz
}
entity "product_images" as product_images {
  {field} * id : uuid <<PK>>
  {field} * product_id : uuid <<FK>>
  {field} * image_url : text
  {field} * sort_order : integer
  {field} * is_primary : boolean
  {field} * created_at : timestamptz
  {field}   cloudinary_public_id : varchar(255)
}
entity "tags" as tags {
  {field} * id : uuid <<PK>>
  {field} * name : varchar(50)
  {field} * slug : varchar(60)
}
entity "product_tags" as product_tags {
  {field} * product_id : uuid <<PK, FK>>
  {field} * tag_id : uuid <<PK, FK>>
}
entity "inventory" as inventory {
  {field} * id : uuid <<PK>>
  {field} * variant_id : uuid <<FK>>
  {field} * quantity : integer
  {field} * reserved_quantity : integer
  {field} * reorder_threshold : integer
  {field} * updated_at : timestamptz
  {field} * version : bigint
}
categories |o--o{ categories : parent_id
product_variants ||--o| inventory : variant_id
products ||--o{ product_images : product_id
products ||--o{ product_tags : product_id
tags ||--o{ product_tags : tag_id
products ||--o{ product_variants : product_id
brands ||--o{ products : brand_id
categories ||--o{ products : category_id
legend bottom
 PK: khóa chính; FK: khóa ngoại; *: trường bắt buộc.
 Chân quạ: nhiều; vòng tròn: có thể không có; vạch: một.
 Bảng có nhãn tham chiếu được mô tả đầy đủ ở sơ đồ dữ liệu khác.
 Quan hệ chỉ thể hiện ràng buộc khóa ngoại; không suy diễn từ tên trường.
endlegend
@enduml
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| categories | Danh mục sản phẩm phân cấp |
| brands | Thương hiệu sản phẩm |
| products | Sản phẩm kinh doanh |
| product_variants | Lựa chọn màu sắc, kích cỡ và giá bán |
| product_images | Hình ảnh sản phẩm |
| tags | Nhãn sản phẩm |
| product_tags | Phân loại sản phẩm theo nhãn |
| inventory | Số lượng tồn kho và số lượng đang giữ |

#### 4. Nhận xét và đánh giá kiến trúc

Tách bảng chính và bảng liên kết giúp hạn chế lặp dữ liệu; khóa ngoại bảo vệ liên kết và các ràng buộc duy nhất giới hạn số bản ghi theo đúng quan hệ một–một hoặc nhiều–nhiều.

Giới hạn và điều kiện: Mô hình phản ánh định nghĩa dữ liệu được khảo sát, không xác nhận trạng thái của một cơ sở dữ liệu đang vận hành. Cột tham chiếu nghiệp vụ không có ràng buộc khóa ngoại không được vẽ thành quan hệ vật lý.

### Hình 22. Mô hình dữ liệu giỏ hàng, đơn hàng và thanh toán

#### 1. Mục đích sơ đồ

Mô tả cấu trúc lưu trữ, khóa định danh và quan hệ dữ liệu của nhóm giỏ hàng, đơn hàng và thanh toán.

![Hình 22. Mô hình dữ liệu giỏ hàng, đơn hàng và thanh toán](hinh-ve/22-erd-commerce.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startuml
title Mô hình dữ liệu giỏ hàng, đơn hàng và thanh toán
hide circle
hide methods
skinparam shadowing false
skinparam linetype ortho
skinparam defaultFontName Arial
skinparam defaultFontSize 12
skinparam classAttributeIconSize 0

entity "carts" as carts {
  {field} * id : uuid <<PK>>
  {field} * user_id : uuid <<FK>>
  {field} * created_at : timestamptz
  {field} * updated_at : timestamptz
}
entity "cart_items" as cart_items {
  {field} * id : uuid <<PK>>
  {field} * cart_id : uuid <<FK>>
  {field} * variant_id : uuid <<FK>>
  {field} * quantity : integer
  {field} * added_at : timestamptz
  {field} * updated_at : timestamptz
}
entity "orders" as orders {
  {field} * id : uuid <<PK>>
  {field} * order_number : varchar(20)
  {field} * user_id : uuid <<FK>>
  {field} * shipping_name : varchar(150)
  {field} * shipping_phone : varchar(20)
  {field} * shipping_province : varchar(100)
  {field} * shipping_district : varchar(100)
  {field}   shipping_ward : varchar(100)
  {field} * shipping_street : varchar(255)
  {field} * shipping_method : varchar(10)
  {field} * subtotal : numeric(12,2)
  {field} * shipping_fee : numeric(12,2)
  {field} * discount_amount : numeric(12,2)
  {field} * total_amount : numeric(12,2)
  {field} * payment_method : varchar(30)
  {field} * payment_status : varchar(20)
  {field} * status : varchar(30)
  {field}   coupon_code : varchar(50)
  {field}   notes : text
  {field} * ordered_at : timestamptz
  {field} * updated_at : timestamptz
  {field}   paid_at : timestamptz
}
entity "order_items" as order_items {
  {field} * id : uuid <<PK>>
  {field} * order_id : uuid <<FK>>
  {field}   variant_id : uuid <<FK>>
  {field} * product_name_snapshot : varchar(300)
  {field} * variant_sku_snapshot : varchar(100)
  {field}   variant_size_snapshot : varchar(20)
  {field}   variant_color_snapshot : varchar(50)
  {field}   variant_image_snapshot : text
  {field} * unit_price_snapshot : numeric(12,2)
  {field} * quantity : integer
  {field} * subtotal : numeric(12,2)
  {field}   product_id : uuid <<FK>>
  {field}   category_id_snapshot : uuid
  {field}   category_name_snapshot : varchar(150)
  {field}   net_amount_snapshot : numeric(12,2)
}
entity "payment_transactions" as payment_transactions {
  {field} * id : uuid <<PK>>
  {field} * order_id : uuid <<FK>>
  {field} * app_trans_id : varchar(100)
  {field} * method : varchar(30)
  {field} * amount : numeric(12,2)
  {field} * status : varchar(20)
  {field}   zp_trans_id : varchar(100)
  {field}   raw_response : jsonb
  {field} * created_at : timestamptz
  {field} * updated_at : timestamptz
}
entity "order_status_history" as order_status_history {
  {field} * id : uuid <<PK>>
  {field} * order_id : uuid <<FK>>
  {field} * status : varchar(30)
  {field}   note : text
  {field}   changed_by : uuid <<FK>>
  {field} * created_at : timestamptz
}
entity "order_daily_counters" as order_daily_counters {
  {field} * order_date : date <<PK>>
  {field} * last_value : integer
}
entity "product_variants" as product_variants <<tham chiếu>> {
  {field} * id : uuid <<PK>>
}
entity "products" as products <<tham chiếu>> {
  {field} * id : uuid <<PK>>
}
entity "users" as users <<tham chiếu>> {
  {field} * id : uuid <<PK>>
}
carts ||--o{ cart_items : cart_id
product_variants ||--o{ cart_items : variant_id
users ||--o| carts : user_id
orders ||--o{ order_items : order_id
products |o--o{ order_items : product_id
product_variants |o--o{ order_items : variant_id
users |o--o{ order_status_history : changed_by
orders ||--o{ order_status_history : order_id
users ||--o{ orders : user_id
orders ||--o| payment_transactions : order_id
legend bottom
 PK: khóa chính; FK: khóa ngoại; *: trường bắt buộc.
 Chân quạ: nhiều; vòng tròn: có thể không có; vạch: một.
 Bảng có nhãn tham chiếu được mô tả đầy đủ ở sơ đồ dữ liệu khác.
 Quan hệ chỉ thể hiện ràng buộc khóa ngoại; không suy diễn từ tên trường.
endlegend
@enduml
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| carts | Giỏ hàng của tài khoản |
| cart_items | Sản phẩm và số lượng trong giỏ |
| orders | Đơn hàng và thông tin giao nhận |
| order_items | Chi tiết hàng hóa và giá tại thời điểm đặt |
| payment_transactions | Giao dịch thanh toán trực tuyến |
| order_status_history | Lịch sử xử lý đơn hàng |
| order_daily_counters | Bộ đếm phục vụ đánh số đơn theo ngày |

#### 4. Nhận xét và đánh giá kiến trúc

Thông tin hàng hóa, địa chỉ và giá trị tiền của đơn được lưu tại thời điểm đặt, giúp bảo toàn lịch sử khi danh mục thay đổi. Một đơn có nhiều dòng hàng và tối đa một giao dịch thanh toán trực tuyến theo ràng buộc duy nhất.

Giới hạn và điều kiện: Mô hình phản ánh định nghĩa dữ liệu được khảo sát, không xác nhận trạng thái của một cơ sở dữ liệu đang vận hành. Cột tham chiếu nghiệp vụ không có ràng buộc khóa ngoại không được vẽ thành quan hệ vật lý. Mã giảm giá trên đơn và thông tin danh mục lưu theo thời điểm đặt không phải khóa ngoại. Giỏ của khách chưa đăng nhập nằm trên thiết bị, không phải một bảng bổ sung.

### Hình 23. Mô hình dữ liệu giảm giá, trả hàng và đánh giá

#### 1. Mục đích sơ đồ

Mô tả cấu trúc lưu trữ, khóa định danh và quan hệ dữ liệu của nhóm giảm giá, trả hàng và đánh giá.

![Hình 23. Mô hình dữ liệu giảm giá, trả hàng và đánh giá](hinh-ve/23-erd-after-sales.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startuml
title Mô hình dữ liệu giảm giá, trả hàng và đánh giá
hide circle
hide methods
skinparam shadowing false
skinparam linetype ortho
skinparam defaultFontName Arial
skinparam defaultFontSize 12
skinparam classAttributeIconSize 0

entity "coupons" as coupons {
  {field} * id : uuid <<PK>>
  {field} * code : varchar(50)
  {field} * type : varchar(20)
  {field} * value : numeric(12,2)
  {field} * min_order_amount : numeric(12,2)
  {field}   max_discount_amount : numeric(12,2)
  {field}   max_uses : integer
  {field} * used_count : integer
  {field} * starts_at : timestamptz
  {field} * expires_at : timestamptz
  {field} * is_active : boolean
  {field} * created_at : timestamptz
  {field} * updated_at : timestamptz
  {field} * version : bigint
}
entity "coupon_categories" as coupon_categories {
  {field} * coupon_id : uuid <<PK, FK>>
  {field} * category_id : uuid <<PK, FK>>
}
entity "order_returns" as order_returns {
  {field} * id : uuid <<PK>>
  {field} * order_id : uuid <<FK>>
  {field} * user_id : uuid <<FK>>
  {field} * status : varchar(20)
  {field} * reason : varchar(1000)
  {field}   admin_note : varchar(1000)
  {field} * requested_at : timestamptz
  {field}   decided_at : timestamptz
  {field}   decided_by : uuid <<FK>>
  {field} * version : bigint
  {field} * created_at : timestamptz
  {field} * updated_at : timestamptz
}
entity "inventory_return_receipts" as inventory_return_receipts {
  {field} * return_id : uuid <<PK, FK>>
  {field} * items_fingerprint : varchar(64)
  {field} * created_at : timestamptz
}
entity "coupon_return_receipts" as coupon_return_receipts {
  {field} * return_id : uuid <<PK, FK>>
  {field} * order_id : uuid <<FK>>
  {field} * coupon_id : uuid <<FK>>
  {field} * created_at : timestamptz
}
entity "reviews" as reviews {
  {field} * id : uuid <<PK>>
  {field} * user_id : uuid <<FK>>
  {field} * product_id : uuid <<FK>>
  {field}   order_item_id : uuid <<FK>>
  {field} * rating : smallint
  {field}   content : text
  {field} * status : varchar(20)
  {field} * created_at : timestamptz
  {field} * updated_at : timestamptz
}
entity "wishlist_items" as wishlist_items {
  {field} * id : uuid <<PK>>
  {field} * user_id : uuid <<FK>>
  {field} * product_id : uuid <<FK>>
  {field} * added_at : timestamptz
}
entity "categories" as categories <<tham chiếu>> {
  {field} * id : uuid <<PK>>
}
entity "order_items" as order_items <<tham chiếu>> {
  {field} * id : uuid <<PK>>
}
entity "orders" as orders <<tham chiếu>> {
  {field} * id : uuid <<PK>>
}
entity "products" as products <<tham chiếu>> {
  {field} * id : uuid <<PK>>
}
entity "users" as users <<tham chiếu>> {
  {field} * id : uuid <<PK>>
}
categories ||--o{ coupon_categories : category_id
coupons ||--o{ coupon_categories : coupon_id
coupons ||--o{ coupon_return_receipts : coupon_id
orders ||--o| coupon_return_receipts : order_id
order_returns ||--o| coupon_return_receipts : return_id
order_returns ||--o| inventory_return_receipts : return_id
users |o--o{ order_returns : decided_by
orders ||--o| order_returns : order_id
users ||--o{ order_returns : user_id
order_items |o--o| reviews : order_item_id
products ||--o{ reviews : product_id
users ||--o{ reviews : user_id
products ||--o{ wishlist_items : product_id
users ||--o{ wishlist_items : user_id
legend bottom
 PK: khóa chính; FK: khóa ngoại; *: trường bắt buộc.
 Chân quạ: nhiều; vòng tròn: có thể không có; vạch: một.
 Bảng có nhãn tham chiếu được mô tả đầy đủ ở sơ đồ dữ liệu khác.
 Quan hệ chỉ thể hiện ràng buộc khóa ngoại; không suy diễn từ tên trường.
endlegend
@enduml
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| coupons | Mã giảm giá và điều kiện sử dụng |
| coupon_categories | Danh mục được áp dụng mã giảm giá |
| order_returns | Yêu cầu trả toàn bộ đơn hàng |
| inventory_return_receipts | Xác nhận hoàn lại tồn kho |
| coupon_return_receipts | Xác nhận hoàn lại lượt dùng mã |
| reviews | Đánh giá và kết quả kiểm duyệt |
| wishlist_items | Sản phẩm yêu thích của người dùng |

#### 4. Nhận xét và đánh giá kiến trúc

Tách bảng chính và bảng liên kết giúp hạn chế lặp dữ liệu; khóa ngoại bảo vệ liên kết và các ràng buộc duy nhất giới hạn số bản ghi theo đúng quan hệ một–một hoặc nhiều–nhiều.

Giới hạn và điều kiện: Mô hình phản ánh định nghĩa dữ liệu được khảo sát, không xác nhận trạng thái của một cơ sở dữ liệu đang vận hành. Cột tham chiếu nghiệp vụ không có ràng buộc khóa ngoại không được vẽ thành quan hệ vật lý.

### Hình 24. Mô hình dữ liệu hành vi và gợi ý sản phẩm

#### 1. Mục đích sơ đồ

Mô tả cấu trúc lưu trữ, khóa định danh và quan hệ dữ liệu của nhóm hành vi và gợi ý sản phẩm.

![Hình 24. Mô hình dữ liệu hành vi và gợi ý sản phẩm](hinh-ve/24-erd-personalization.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startuml
title Mô hình dữ liệu hành vi và gợi ý sản phẩm
hide circle
hide methods
skinparam shadowing false
skinparam linetype ortho
skinparam defaultFontName Arial
skinparam defaultFontSize 12
skinparam classAttributeIconSize 0

entity "user_events" as user_events {
  {field} * id : uuid <<PK>>
  {field}   user_id : uuid <<FK>>
  {field}   session_id : varchar(64)
  {field} * event_type : varchar(30)
  {field}   product_id : uuid <<FK>>
  {field}   category_id : uuid <<FK>>
  {field}   metadata : jsonb
  {field} * created_at : timestamptz
}
entity "user_preference_snapshots" as user_preference_snapshots {
  {field} * id : uuid <<PK>>
  {field} * user_id : uuid <<FK>>
  {field} * category_scores : jsonb
  {field} * brand_scores : jsonb
  {field} * tag_scores : jsonb
  {field}   avg_price_min : numeric(12,2)
  {field}   avg_price_max : numeric(12,2)
  {field}   preferred_price_center : numeric(12,2)
  {field}   style_preferences : jsonb
  {field} * computed_at : timestamptz
  {field} * price_preference : jsonb
  {field} * interaction_count : bigint
  {field} * last_computed_at : timestamptz
  {field} * schema_version : integer
}
entity "recommendation_logs" as recommendation_logs {
  {field} * id : uuid <<PK>>
  {field} * user_id : uuid <<FK>>
  {field} * type : varchar(20)
  {field}   source : varchar(30)
  {field}   product_ids : jsonb
  {field}   clicked_product_id : uuid <<FK>>
  {field} * created_at : timestamptz
}
entity "recommendation_telemetry" as recommendation_telemetry {
  {field} * id : uuid <<PK>>
  {field} * response_id : uuid
  {field} * render_id : uuid <<FK>>
  {field} * user_id : uuid <<FK>>
  {field} * product_id : uuid <<FK>>
  {field} * placement : varchar(32)
  {field} * pool_source : varchar(24)
  {field}   fallback_reason : varchar(64)
  {field} * item_origin : varchar(24)
  {field} * position : integer
  {field} * event_type : varchar(10)
  {field} * is_implicit : boolean
  {field}   impression_id : uuid <<FK>>
  {field} * provenance : varchar(16)
  {field} * occurred_at : timestamptz
  {field} * created_at : timestamptz
}
entity "categories" as categories <<tham chiếu>> {
  {field} * id : uuid <<PK>>
}
entity "products" as products <<tham chiếu>> {
  {field} * id : uuid <<PK>>
}
entity "users" as users <<tham chiếu>> {
  {field} * id : uuid <<PK>>
}
products |o--o{ recommendation_logs : clicked_product_id
users ||--o{ recommendation_logs : user_id
recommendation_telemetry |o--o| recommendation_telemetry : impression_id, user_id, render_id, product_id
users ||--o{ recommendation_telemetry : user_id
categories |o--o{ user_events : category_id
products |o--o{ user_events : product_id
users |o--o{ user_events : user_id
users ||--o| user_preference_snapshots : user_id
legend bottom
 PK: khóa chính; FK: khóa ngoại; *: trường bắt buộc.
 Chân quạ: nhiều; vòng tròn: có thể không có; vạch: một.
 Bảng có nhãn tham chiếu được mô tả đầy đủ ở sơ đồ dữ liệu khác.
 Quan hệ chỉ thể hiện ràng buộc khóa ngoại; không suy diễn từ tên trường.
endlegend
@enduml
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| user_events | Hoạt động phục vụ xác định sở thích |
| user_preference_snapshots | Kết quả tổng hợp sở thích người dùng |
| recommendation_logs | Lịch sử tương tác gợi ý trước đây |
| recommendation_telemetry | Lượt hiển thị và lượt nhấp gợi ý có liên kết |

#### 4. Nhận xét và đánh giá kiến trúc

Tách hoạt động dùng để xác định sở thích khỏi số liệu đánh giá hiển thị gợi ý giúp tránh nhầm mục đích dữ liệu. Lượt nhấp liên kết về lượt hiển thị cùng người dùng, lần hiển thị và sản phẩm thông qua khóa ngoại ghép.

Giới hạn và điều kiện: Mô hình phản ánh định nghĩa dữ liệu được khảo sát, không xác nhận trạng thái của một cơ sở dữ liệu đang vận hành. Cột tham chiếu nghiệp vụ không có ràng buộc khóa ngoại không được vẽ thành quan hệ vật lý. Mã sản phẩm trong bảng đo lường gợi ý không có khóa ngoại đến danh mục. Một số trường JSON lưu cấu trúc linh hoạt; không được diễn giải chúng thành bảng quan hệ độc lập.

### Hình 25. Mô hình dữ liệu thông báo nghiệp vụ

#### 1. Mục đích sơ đồ

Mô tả cấu trúc lưu trữ, khóa định danh và quan hệ dữ liệu của nhóm thông báo nghiệp vụ.

![Hình 25. Mô hình dữ liệu thông báo nghiệp vụ](hinh-ve/25-erd-notifications.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startuml
title Mô hình dữ liệu thông báo nghiệp vụ
hide circle
hide methods
skinparam shadowing false
skinparam linetype ortho
skinparam defaultFontName Arial
skinparam defaultFontSize 12
skinparam classAttributeIconSize 0

entity "notifications" as notifications {
  {field} * id : uuid <<PK>>
  {field} * user_id : uuid <<FK>>
  {field} * type : varchar(30)
  {field} * title : varchar(255)
  {field}   content : text
  {field} * is_read : boolean
  {field}   ref_type : varchar(30)
  {field}   ref_id : uuid
  {field} * created_at : timestamptz
  {field}   read_at : timestamptz
}
entity "admin_notifications" as admin_notifications {
  {field} * id : uuid <<PK>>
  {field} * type : varchar(50)
  {field} * title : varchar(255)
  {field}   content : text
  {field}   ref_type : varchar(30)
  {field}   ref_id : uuid
  {field} * source_event_id : varchar(100)
  {field} * created_at : timestamptz
}
entity "admin_notification_recipients" as admin_notification_recipients {
  {field} * id : uuid <<PK>>
  {field} * notification_id : uuid <<FK>>
  {field} * admin_id : uuid <<FK>>
  {field} * is_read : boolean
  {field}   read_at : timestamptz
  {field} * created_at : timestamptz
}
entity "users" as users <<tham chiếu>> {
  {field} * id : uuid <<PK>>
}
users ||--o{ notifications : user_id
admin_notifications ||--o{ admin_notification_recipients : notification_id
users ||--o{ admin_notification_recipients : admin_id
legend bottom
 PK: khóa chính; FK: khóa ngoại; *: trường bắt buộc.
 Chân quạ: nhiều; vòng tròn: có thể không có; vạch: một.
 Bảng có nhãn tham chiếu được mô tả đầy đủ ở sơ đồ dữ liệu khác.
 Quan hệ chỉ thể hiện ràng buộc khóa ngoại; không suy diễn từ tên trường.
endlegend
@enduml
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| notifications | Thông báo của người dùng |
| admin_notifications | Nội dung thông báo nghiệp vụ quản trị |
| admin_notification_recipients | Người nhận và trạng thái đọc thông báo |

#### 4. Nhận xét và đánh giá kiến trúc

Tách bảng chính và bảng liên kết giúp hạn chế lặp dữ liệu; khóa ngoại bảo vệ liên kết và các ràng buộc duy nhất giới hạn số bản ghi theo đúng quan hệ một–một hoặc nhiều–nhiều.

Giới hạn và điều kiện: Mô hình phản ánh định nghĩa dữ liệu được khảo sát, không xác nhận trạng thái của một cơ sở dữ liệu đang vận hành. Cột tham chiếu nghiệp vụ không có ràng buộc khóa ngoại không được vẽ thành quan hệ vật lý.

### Hình 26. Phân luồng màn hình mua sắm và tài khoản

#### 1. Mục đích sơ đồ

Thể hiện các tuyến thao tác chính từ tìm kiếm sản phẩm đến đặt hàng và theo dõi đơn, đồng thời phân biệt màn hình với hộp thoại.

![Hình 26. Phân luồng màn hình mua sắm và tài khoản](hinh-ve/26-screen-storefront.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startuml
title Phân luồng màn hình mua sắm và tài khoản
top to bottom direction
skinparam shadowing false
skinparam linetype ortho
skinparam defaultFontName Arial
rectangle "Trang chủ" as HOME
rectangle "Danh sách sản phẩm\nTìm kiếm, lọc và sắp xếp" as LIST
rectangle "Chi tiết sản phẩm\nHình ảnh, màu sắc, kích cỡ, đánh giá" as DETAIL
rectangle "Xác nhận thêm vào giỏ\nHộp thoại trên màn hình hiện tại" as ADDED
rectangle "Giỏ hàng\nSản phẩm, tạm tính, đã xem và gợi ý" as CART
rectangle "Đăng nhập\nĐăng ký và khôi phục mật khẩu" as AUTH
rectangle "Thanh toán\nĐịa chỉ, mã giảm giá, phương thức" as CHECKOUT
rectangle "Kết quả thanh toán trực tuyến" as RESULT
rectangle "Danh sách đơn hàng" as ORDERS
rectangle "Chi tiết đơn hàng\nHủy đơn, tiếp tục thanh toán, trả hàng" as ORDER
rectangle "Hồ sơ, địa chỉ và mật khẩu" as ACCOUNT
rectangle "Sản phẩm yêu thích" as WISH
HOME -down-> LIST
LIST -down-> DETAIL
DETAIL -down-> ADDED
ADDED -down-> CART
CART -right-> AUTH
AUTH -down-> CHECKOUT
CART -down-> CHECKOUT
CHECKOUT -down-> RESULT
CHECKOUT -left-> ORDER
RESULT -left-> ORDER
HOME -left-> ORDERS
ORDERS -down-> ORDER
HOME -right-> ACCOUNT
ACCOUNT -down-> WISH
WISH -left-> DETAIL
legend bottom
 Màn hình tài khoản, yêu thích, đơn hàng và thanh toán yêu cầu đăng nhập.
 Giỏ chưa đăng nhập đi qua đăng nhập; gộp giỏ thành công rồi tiếp tục mua.
 Trả tiền khi nhận dẫn trực tiếp tới chi tiết đơn; ZaloPay qua màn hình kết quả.
 Đóng hộp thoại để tiếp tục tại trang trước; bộ chọn màu, kích cỡ có thể xuất hiện trước khi thêm.
endlegend
@enduml
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| Trang chủ và danh sách sản phẩm | Điểm bắt đầu khám phá và tìm kiếm hàng hóa. |
| Chi tiết và xác nhận thêm vào giỏ | Chọn đúng sản phẩm trước khi xác nhận; hộp thoại không phải một trang riêng. |
| Giỏ hàng và thanh toán | Tổng hợp hàng hóa, yêu cầu đăng nhập và kiểm tra trước khi đặt. |
| Kết quả và đơn hàng | Phản hồi thanh toán được xác minh rồi dẫn tới thông tin đơn. |
| Hồ sơ và yêu thích | Các màn hình dành cho tài khoản đã đăng nhập. |

#### 4. Nhận xét và đánh giá kiến trúc

Đường mua hàng có điểm chuyển rõ ràng và cho phép quay lại sản phẩm. Việc xác nhận thêm vào giỏ độc lập với việc tải gợi ý, giúp thao tác mua sắm tiếp tục khi gợi ý chưa sẵn sàng.

Giới hạn và điều kiện: Mũi tên mô tả tuyến trải nghiệm chính, không biểu diễn mọi liên kết có thể nhấp. Xem kết quả trên trình duyệt không tự xác nhận thanh toán thành công.

### Hình 27. Phân luồng màn hình quản trị và vận hành

#### 1. Mục đích sơ đồ

Tổ chức các màn hình quản trị theo nhóm công việc và xác định tuyến đi từ danh sách đến trang hoặc vùng chi tiết.

![Hình 27. Phân luồng màn hình quản trị và vận hành](hinh-ve/27-screen-admin.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startuml
title Phân luồng màn hình quản trị và vận hành
left to right direction
skinparam shadowing false
skinparam linetype ortho
skinparam defaultFontName Arial
rectangle "Đăng nhập với quyền quản trị" as LOGIN
rectangle "Không gian quản trị\nThanh điều hướng và thông báo" as SHELL
package "Sản phẩm và hàng hóa" {
 rectangle "Danh sách sản phẩm" as PRODUCTS
 rectangle "Thêm hoặc chỉnh sửa sản phẩm\nThông tin, ảnh, màu sắc và kích cỡ" as EDIT
 rectangle "Danh mục, thương hiệu và nhãn" as REFS
 rectangle "Tồn kho" as STOCK
 rectangle "Mã giảm giá" as COUPONS
}
package "Giao dịch và khách hàng" {
 rectangle "Danh sách và chi tiết đơn hàng" as ORDERS
 rectangle "Danh sách yêu cầu trả hàng" as RETURNS
 rectangle "Chi tiết và quyết định trả hàng" as RETURN
 rectangle "Đánh giá chờ kiểm duyệt" as REVIEWS
 rectangle "Danh sách người dùng" as USERS
 rectangle "Chi tiết người dùng\nKhóa, mở khóa và cập nhật gợi ý" as USER
}
package "Báo cáo" {
 rectangle "Tổng quan kinh doanh\nDoanh thu, đơn hàng và xuất báo cáo" as DASH
 rectangle "Hiệu quả gợi ý sản phẩm" as METRICS
}
LOGIN --> SHELL : xác thực và kiểm tra quyền
SHELL --> PRODUCTS
PRODUCTS --> EDIT : thêm mới hoặc chọn sản phẩm
SHELL --> REFS
SHELL --> STOCK
SHELL --> COUPONS
SHELL --> ORDERS
SHELL --> RETURNS
RETURNS --> RETURN : chọn yêu cầu
SHELL --> REVIEWS
SHELL --> USERS
USERS --> USER : chọn người dùng
SHELL --> DASH
SHELL --> METRICS
note bottom of SHELL
Các mục được truy cập bằng thanh điều hướng dùng chung.
Thông báo đưa người quản trị tới công việc liên quan.
Mở chi tiết đơn và thông báo có thể dùng bảng bên hoặc hộp thoại.
end note
@enduml
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| Không gian quản trị | Thanh điều hướng, tài khoản và thông báo được dùng chung. |
| Sản phẩm và hàng hóa | Quản lý sản phẩm, thông tin phân loại, tồn kho và mã giảm giá. |
| Giao dịch và khách hàng | Xử lý đơn, trả hàng, đánh giá và trạng thái người dùng. |
| Báo cáo | Tổng hợp tình hình kinh doanh và hiệu quả hiển thị gợi ý. |

#### 4. Nhận xét và đánh giá kiến trúc

Tập trung điều hướng giúp quản trị viên chuyển công việc mà vẫn theo dõi thông báo. Tách danh sách và chi tiết giảm mật độ thông tin, còn quyền xử lý tiếp tục được kiểm tra ở mỗi yêu cầu.

Giới hạn và điều kiện: Sơ đồ mô tả cấu trúc màn hình; số ô không tương đương số địa chỉ truy cập. Các thao tác nhạy cảm cần xác nhận, điều kiện nghiệp vụ và dữ liệu mới nhất.

## 6. Mô hình hóa kiến trúc triển khai

### Hình 28. Mô hình triển khai hệ thống HCL Fashion

#### 1. Mục đích sơ đồ

Xác định nơi thực thi các thành phần, kênh giao tiếp và ranh giới mạng giữa thiết bị, nền tảng giao diện, máy chủ ứng dụng và dịch vụ bên ngoài.

![Hình 28. Mô hình triển khai hệ thống HCL Fashion](hinh-ve/28-deployment.svg)

#### 2. Mã nguồn sơ đồ (PlantUML)

```plantuml
@startuml
title Mô hình triển khai hệ thống HCL Fashion
left to right direction
skinparam shadowing false
skinparam linetype ortho
skinparam defaultFontName Arial
node "Thiết bị người dùng" as DEVICE {
 artifact "Trình duyệt máy tính\nhoặc trình duyệt di động" as BROWSER
}
cloud "Nền tảng Vercel" as VERCEL {
 artifact "Ứng dụng web React / Vite\nTệp giao diện tĩnh" as WEB
}
node "Máy chủ ảo Azure\nUbuntu / Docker Compose" as VM {
 node "Điểm vào công khai" {
  artifact "Caddy\nTLS và chuyển tiếp yêu cầu" as PROXY
 }
 node "Mạng dịch vụ nội bộ" {
  artifact "Dịch vụ ứng dụng\nSpring Boot" as APP
  database "PostgreSQL 16\nDữ liệu nghiệp vụ" as PG
  database "Redis 7\nBộ nhớ đệm, phiên và khóa" as REDIS
  queue "RabbitMQ 4.2\nHàng đợi thông điệp" as MQ
 }
 artifact "Các vùng lưu trữ bền vững\nDữ liệu, thông điệp và chứng thư" as VOLUMES
}
cloud "Google\nXác minh đăng nhập" as GOOGLE
cloud "ZaloPay\nXử lý thanh toán" as PAY
cloud "Cloudinary\nLưu trữ hình ảnh" as IMG
cloud "Brevo / SMTP\nGửi thư điện tử" as MAIL
BROWSER --> WEB : HTTPS: tải giao diện
BROWSER --> PROXY : HTTPS: yêu cầu nghiệp vụ
PROXY --> APP : HTTP nội bộ: 8080
APP --> PG : SQL: 5432
APP --> REDIS : giao thức Redis: 6379
APP --> MQ : AMQP: 5672
APP --> GOOGLE : HTTPS
APP --> PAY : HTTPS
PAY --> PROXY : HTTPS: thông báo kết quả thanh toán
APP --> IMG : HTTPS
APP --> MAIL : SMTP có mã hóa
PG -- VOLUMES
REDIS -- VOLUMES
MQ -- VOLUMES
note bottom of VM
Chỉ điểm vào công khai cung cấp cổng 80/443 cho người dùng.
Các dịch vụ dữ liệu không mở cổng trực tiếp ra Internet.
Mô hình thể hiện cấu trúc triển khai, không xác nhận
tình trạng hoạt động trực tiếp tại thời điểm lập báo cáo.
end note
@enduml
```

#### 3. Bảng giải thích thành phần và kịch bản

| Thành phần / bước | Ý nghĩa nghiệp vụ |
| --- | --- |
| Thiết bị người dùng và Vercel | Trình duyệt tải giao diện web tĩnh qua kết nối mã hóa. |
| Caddy và dịch vụ ứng dụng | Điểm tiếp nhận công khai kết thúc TLS và chuyển tiếp tới ứng dụng trong mạng riêng. |
| PostgreSQL, Redis và RabbitMQ | Lần lượt quản lý dữ liệu nghiệp vụ, dữ liệu truy xuất nhanh và thông điệp bất đồng bộ. |
| Google, ZaloPay, Cloudinary và dịch vụ thư | Cung cấp xác minh đăng nhập, thanh toán, lưu ảnh và gửi email. |
| Vùng lưu trữ bền vững | Giữ dữ liệu khi dịch vụ được khởi động lại; cần có chính sách sao lưu riêng. |

#### 4. Nhận xét và đánh giá kiến trúc

Một điểm vào công khai giúp thu hẹp bề mặt truy cập và thống nhất mã hóa kết nối. Tách bộ nhớ đệm và hàng đợi khỏi dữ liệu nghiệp vụ cho phép điều chỉnh tài nguyên theo tải. Tuy nhiên các dịch vụ nội bộ cùng nằm trên một máy chủ nên chưa có khả năng chịu lỗi khi cả máy chủ ngừng hoạt động.

Giới hạn và điều kiện: Mô hình mô tả cấu trúc triển khai được lựa chọn, không xác nhận nhà cung cấp đang sẵn sàng hay các thành phần đã đạt tính sẵn sàng cao. Dữ liệu ảnh của bên ngoài và thông điệp chờ không được mặc nhiên coi là đã nằm trong bản sao lưu cơ sở dữ liệu.

## 7. Đánh giá tổng thể và nội dung bảo vệ

Phân tách chức năng của người dùng và quản trị giúp kiểm tra phạm vi, quyền thao tác và trách nhiệm. Khách chưa đăng nhập có thể mua sắm đến bước giỏ hàng; đặt hàng yêu cầu tài khoản hợp lệ.
Kiểm tra lại giá, tồn kho và mã giảm giá tại thời điểm đặt hàng bảo vệ tính đúng đắn của giao dịch. Trạng thái thanh toán được xác minh bằng dữ liệu đáng tin cậy; thông tin chuyển hướng từ trình duyệt không đủ để xác nhận đã nhận tiền.
Ba vòng đời đơn hàng, thanh toán và yêu cầu trả hàng được mô hình hóa riêng. Đây là cơ sở giải thích vì sao đã xác nhận đơn không luôn có nghĩa đã trả tiền, và chấp nhận trả hàng chưa có nghĩa đã hoàn tiền qua cổng thanh toán.
Phân chia dữ liệu theo nghiệp vụ và giữ ảnh chụp thông tin mua hàng cho phép tra cứu lịch sử khi sản phẩm hoặc địa chỉ thay đổi. Cơ chế giữ hàng và kiểm soát cập nhật đồng thời cần được bảo vệ ở mọi đường xử lý liên quan.
Cập nhật gợi ý theo hoạt động hỗ trợ phản ánh nhu cầu mới, nhưng thời gian chờ phụ thuộc điều kiện tính lại và lịch xử lý. Mất trạng thái chờ khi khởi động lại, thời hạn dữ liệu dùng chung và chi phí tính toán là những giới hạn cần tiếp tục đánh giá.
Đo hiệu quả hiển thị giúp quan sát hệ thống gợi ý, nhưng cần thiết kế đánh giá riêng để kết luận tác động đến chất lượng lựa chọn hoặc doanh thu. Mô hình triển khai cần được kiểm tra về sao lưu, bảo mật, khả năng phục hồi và tải thực tế trước khi mở rộng.

| Câu hỏi bảo vệ | Ý chính trả lời |
| --- | --- |
| Vì sao không gộp trạng thái đơn và thanh toán? | Đơn trả tiền khi nhận hàng có thể được xác nhận và giao trước khi thu tiền; đơn trực tuyến cần xác minh thanh toán trước khi tiếp tục xử lý. |
| Vì sao giỏ hàng chưa giữ tồn kho? | Giỏ thể hiện ý định mua; chỉ đặt hàng mới phát sinh giữ hàng và có cơ chế giải phóng khi hủy hoặc hết hạn. |
| Vì sao trả hàng và hoàn tiền được phân biệt? | Trả hàng là quyết định nghiệp vụ về hàng đã bán; việc chuyển tiền hoàn là nghiệp vụ tài chính cần bằng chứng riêng. |
| Vì sao tách dữ liệu hành vi và số liệu hiển thị? | Hoạt động mua sắm phục vụ lựa chọn gợi ý, còn hiển thị/nhấp phục vụ đo lường; trộn hai mục đích có thể làm sai cách diễn giải kết quả. |
| Cập nhật gợi ý có phải tức thời không? | Có ngưỡng hoạt động, khoảng chờ và lịch xử lý; danh sách mới được sử dụng khi có yêu cầu lấy gợi ý tiếp theo. |

## 8. Tài liệu tham khảo

[[1] Object Management Group. Unified Modeling Language 2.5.1.](https://www.omg.org/spec/UML/2.5.1)

[[2] PlantUML. Use case diagram.](https://plantuml.com/use-case-diagram)

[[3] PlantUML. Information Engineering diagram.](https://plantuml.com/ie-diagram)

[[4] PlantUML. Activity diagram.](https://plantuml.com/activity-diagram-beta)

"""Build focused data, navigation and deployment models from reviewed definitions."""
from pathlib import Path
import re
import json

ROOT = Path(__file__).resolve().parents[3]
OUT = Path(__file__).resolve().parent
OLD = (ROOT/'docs/diagrams/architecture/04-erd.puml').read_text(encoding='utf-8')
tables = {}
for name, content in re.findall(r'entity (\w+) \{\n(.*?)\n\}', OLD, re.S):
    columns = []
    for field, typ, flags in re.findall(r'\{field\} (\w+) : ([^\n\[]+)([^\n]*)', content):
        typ = typ.strip().replace('character varying', 'varchar').replace('timestamp with time zone', 'timestamptz')
        columns.append({'name': field, 'type': typ, 'required': '[NULL]' not in flags, 'pk': '[PK]' in flags, 'references': []})
    tables[name] = {'name': name, 'columns': columns}
relations = []
for p, pc, c, cc, fields in re.findall(r'^(\w+) "([^"]+)" -- "([^"]+)" (\w+) : (.+)$', OLD, re.M):
    # The original declaration is parent, parent-cardinality, child-cardinality, child.
    parent, parent_card, child_card, child = p, pc, c, cc
    relations.append({'parent': parent, 'child': child, 'parentCardinality': parent_card, 'childCardinality': child_card, 'columns': fields.split(', ')})
for t in tables.values():
    if t['name'] == 'recommendation_telemetry':
        for c in t['columns']:
            if c['name'] == 'placement': c['type'] = 'varchar(32)'

def add(name, columns):
    cols = []
    for column, typ, required, pk in columns:
        cols.append({'name': column, 'type': typ, 'required': required, 'pk': pk, 'references': []})
    tables[name] = {'name': name, 'columns': cols}

add('admin_notifications', [
 ('id','uuid',True,True),('type','varchar(50)',True,False),('title','varchar(255)',True,False),
 ('content','text',False,False),('ref_type','varchar(30)',False,False),('ref_id','uuid',False,False),
 ('source_event_id','varchar(100)',True,False),('created_at','timestamptz',True,False)])
add('admin_notification_recipients', [
 ('id','uuid',True,True),('notification_id','uuid',True,False),('admin_id','uuid',True,False),
 ('is_read','boolean',True,False),('read_at','timestamptz',False,False),('created_at','timestamptz',True,False)])
relations += [
 {'parent':'admin_notifications','child':'admin_notification_recipients','parentCardinality':'1','childCardinality':'0..*','columns':['notification_id']},
 {'parent':'users','child':'admin_notification_recipients','parentCardinality':'1','childCardinality':'0..*','columns':['admin_id']},
]
for rel in relations:
    for col in rel['columns']:
        for field in tables[rel['child']]['columns']:
            if field['name'] == col:
                field['references'].append(rel['parent'])

MEANINGS = {
 'users':'Tài khoản người dùng', 'roles':'Vai trò sử dụng hệ thống', 'user_roles':'Phân công vai trò cho người dùng',
 'addresses':'Địa chỉ nhận hàng', 'refresh_tokens':'Thông tin duy trì phiên đăng nhập',
 'email_verification_tokens':'Thông tin xác minh địa chỉ thư điện tử', 'password_reset_tokens':'Thông tin khôi phục mật khẩu',
 'security_audit_logs':'Nhật ký an toàn tài khoản', 'user_status_history':'Lịch sử trạng thái tài khoản',
 'brands':'Thương hiệu sản phẩm', 'categories':'Danh mục sản phẩm phân cấp', 'products':'Sản phẩm kinh doanh',
 'product_variants':'Lựa chọn màu sắc, kích cỡ và giá bán', 'product_images':'Hình ảnh sản phẩm', 'tags':'Nhãn sản phẩm',
 'product_tags':'Phân loại sản phẩm theo nhãn', 'inventory':'Số lượng tồn kho và số lượng đang giữ',
 'carts':'Giỏ hàng của tài khoản', 'cart_items':'Sản phẩm và số lượng trong giỏ', 'orders':'Đơn hàng và thông tin giao nhận',
 'order_items':'Chi tiết hàng hóa và giá tại thời điểm đặt', 'payment_transactions':'Giao dịch thanh toán trực tuyến',
 'order_status_history':'Lịch sử xử lý đơn hàng', 'order_daily_counters':'Bộ đếm phục vụ đánh số đơn theo ngày',
 'order_returns':'Yêu cầu trả toàn bộ đơn hàng', 'inventory_return_receipts':'Xác nhận hoàn lại tồn kho',
 'coupon_return_receipts':'Xác nhận hoàn lại lượt dùng mã', 'coupons':'Mã giảm giá và điều kiện sử dụng',
 'coupon_categories':'Danh mục được áp dụng mã giảm giá', 'reviews':'Đánh giá và kết quả kiểm duyệt',
 'wishlist_items':'Sản phẩm yêu thích của người dùng', 'user_events':'Hoạt động phục vụ xác định sở thích',
 'user_preference_snapshots':'Kết quả tổng hợp sở thích người dùng', 'recommendation_logs':'Lịch sử tương tác gợi ý trước đây',
 'recommendation_telemetry':'Lượt hiển thị và lượt nhấp gợi ý có liên kết', 'notifications':'Thông báo của người dùng',
 'admin_notifications':'Nội dung thông báo nghiệp vụ quản trị', 'admin_notification_recipients':'Người nhận và trạng thái đọc thông báo',
}
GROUPS = [
 (20,'Mô hình dữ liệu tài khoản và an toàn truy cập','20-erd-account.puml', ['users','roles','user_roles','addresses','refresh_tokens','email_verification_tokens','password_reset_tokens','security_audit_logs','user_status_history']),
 (21,'Mô hình dữ liệu danh mục sản phẩm và tồn kho','21-erd-catalog.puml', ['categories','brands','products','product_variants','product_images','tags','product_tags','inventory']),
 (22,'Mô hình dữ liệu giỏ hàng, đơn hàng và thanh toán','22-erd-commerce.puml', ['carts','cart_items','orders','order_items','payment_transactions','order_status_history','order_daily_counters']),
 (23,'Mô hình dữ liệu giảm giá, trả hàng và đánh giá','23-erd-after-sales.puml', ['coupons','coupon_categories','order_returns','inventory_return_receipts','coupon_return_receipts','reviews','wishlist_items']),
 (24,'Mô hình dữ liệu hành vi và gợi ý sản phẩm','24-erd-personalization.puml', ['user_events','user_preference_snapshots','recommendation_logs','recommendation_telemetry']),
 (28,'Mô hình dữ liệu thông báo nghiệp vụ','28-erd-notifications.puml', ['notifications','admin_notifications','admin_notification_recipients']),
]
assert len(tables)==38
assert {x for _,_,_,names in GROUPS for x in names} == set(tables)
sections = []
def header(title):
    return f'@startuml\ntitle {title}\nhide circle\nhide methods\nskinparam shadowing false\nskinparam linetype ortho\nskinparam defaultFontName Arial\nskinparam defaultFontSize 12\nskinparam classAttributeIconSize 0\n'

for id_, title, file, names in GROUPS:
    rels = [r for r in relations if r['child'] in names]
    external = sorted({r['parent'] for r in rels}-set(names))
    lines = [header(title)]
    for name in names + external:
        lines.append(f'entity "{name}" as {name}' + (' <<tham chiếu>>' if name in external else '')+' {')
        cols = tables[name]['columns'] if name in names else [c for c in tables[name]['columns'] if c['pk']]
        for c in cols:
            marks = (['PK'] if c['pk'] else []) + (['FK'] if c['references'] else [])
            # An asterisk marks a required column according to the schema definition.
            prefix = '*' if c['required'] else ' '
            lines.append(f"  {{field}} {prefix} {c['name']} : {c['type']}" + (' <<'+', '.join(marks)+'>>' if marks else ''))
        lines.append('}')
    for r in rels:
        left = '||' if r['parentCardinality']=='1' else '|o'
        right = 'o{' if r['childCardinality']=='0..*' else 'o|'
        lines.append(f"{r['parent']} {left}--{right} {r['child']} : {', '.join(r['columns'])}")
    lines += [
      'legend bottom',
      ' PK: khóa chính; FK: khóa ngoại; *: trường bắt buộc.',
      ' Chân quạ: nhiều; vòng tròn: có thể không có; vạch: một.',
      ' Bảng có nhãn tham chiếu được mô tả đầy đủ ở sơ đồ dữ liệu khác.',
      ' Quan hệ chỉ thể hiện ràng buộc khóa ngoại; không suy diễn từ tên trường.',
      'endlegend', '@enduml']
    (OUT/file).write_text('\n'.join(lines)+'\n',encoding='utf-8')
    purpose = 'Mô tả cấu trúc lưu trữ, khóa định danh và quan hệ dữ liệu của nhóm '+title.removeprefix('Mô hình dữ liệu ')+'.'
    assessment = 'Tách bảng chính và bảng liên kết giúp hạn chế lặp dữ liệu; khóa ngoại bảo vệ liên kết và các ràng buộc duy nhất giới hạn số bản ghi theo đúng quan hệ một–một hoặc nhiều–nhiều.'
    limits = 'Mô hình phản ánh định nghĩa dữ liệu được khảo sát, không xác nhận trạng thái của một cơ sở dữ liệu đang vận hành. Cột tham chiếu nghiệp vụ không có ràng buộc khóa ngoại không được vẽ thành quan hệ vật lý.'
    if id_ ==22:
        assessment = 'Thông tin hàng hóa, địa chỉ và giá trị tiền của đơn được lưu tại thời điểm đặt, giúp bảo toàn lịch sử khi danh mục thay đổi. Một đơn có nhiều dòng hàng và tối đa một giao dịch thanh toán trực tuyến theo ràng buộc duy nhất.'
        limits += ' Mã giảm giá trên đơn và thông tin danh mục lưu theo thời điểm đặt không phải khóa ngoại. Giỏ của khách chưa đăng nhập nằm trên thiết bị, không phải một bảng bổ sung.'
    if id_==24:
        assessment = 'Tách hoạt động dùng để xác định sở thích khỏi số liệu đánh giá hiển thị gợi ý giúp tránh nhầm mục đích dữ liệu. Lượt nhấp liên kết về lượt hiển thị cùng người dùng, lần hiển thị và sản phẩm thông qua khóa ngoại ghép.'
        limits += ' Mã sản phẩm trong bảng đo lường gợi ý không có khóa ngoại đến danh mục. Một số trường JSON lưu cấu trúc linh hoạt; không được diễn giải chúng thành bảng quan hệ độc lập.'
    sections.append({'id':id_, 'title':title,'file':file,'purpose':purpose,'components':[[name,MEANINGS[name]] for name in names], 'assessment':assessment,'limits':limits})

views = [
 ['order_reporting_facts','Tổng hợp bằng chứng thanh toán, giao hàng và thời điểm ghi nhận doanh thu.'],
 ['order_reporting_lines','Phân bổ giá trị giảm giá trên các dòng hàng để lập báo cáo.'],
 ['catalog_active_skus','Danh sách lựa chọn sản phẩm đang được phép bán.'],
 ['order_reporting_events','Các phát sinh bán hàng và trả hàng dùng cho báo cáo.'],
 ['order_reporting_line_events','Các phát sinh báo cáo theo dòng hàng.'],
 ['recommendation_eligible_customers','Tập khách hàng đủ điều kiện đo lường gợi ý.'],
]
dictionary={'title':'Từ điển dữ liệu hệ thống HCL Fashion','tableCount':len(tables),'tables':[
 dict(t,meaning=MEANINGS[t['name']]) for t in tables.values()], 'relationships':relations,'views':[{'name':n,'meaning':m} for n,m in views],
 'note':'Dấu bắt buộc và khóa phản ánh cấu trúc định nghĩa. Không bao gồm dữ liệu cá nhân, mật khẩu thực, khóa bí mật hoặc dữ liệu giao dịch. Các bảng liên kết có khóa chính ghép được giữ nguyên.'}
(OUT/'data_dictionary.json').write_text(json.dumps(dictionary,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')

store = r'''@startuml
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
'''
(OUT/'25-screen-storefront.puml').write_text(store,encoding='utf-8')
sections.append({'id':25,'title':'Phân luồng màn hình mua sắm và tài khoản','file':'25-screen-storefront.puml',
 'purpose':'Thể hiện các tuyến thao tác chính từ tìm kiếm sản phẩm đến đặt hàng và theo dõi đơn, đồng thời phân biệt màn hình với hộp thoại.',
 'components':[['Trang chủ và danh sách sản phẩm','Điểm bắt đầu khám phá và tìm kiếm hàng hóa.'],['Chi tiết và xác nhận thêm vào giỏ','Chọn đúng sản phẩm trước khi xác nhận; hộp thoại không phải một trang riêng.'],['Giỏ hàng và thanh toán','Tổng hợp hàng hóa, yêu cầu đăng nhập và kiểm tra trước khi đặt.'],['Kết quả và đơn hàng','Phản hồi thanh toán được xác minh rồi dẫn tới thông tin đơn.'],['Hồ sơ và yêu thích','Các màn hình dành cho tài khoản đã đăng nhập.']],
 'assessment':'Đường mua hàng có điểm chuyển rõ ràng và cho phép quay lại sản phẩm. Việc xác nhận thêm vào giỏ độc lập với việc tải gợi ý, giúp thao tác mua sắm tiếp tục khi gợi ý chưa sẵn sàng.',
 'limits':'Mũi tên mô tả tuyến trải nghiệm chính, không biểu diễn mọi liên kết có thể nhấp. Xem kết quả trên trình duyệt không tự xác nhận thanh toán thành công.'})

admin = r'''@startuml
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
'''
(OUT/'26-screen-admin.puml').write_text(admin,encoding='utf-8')
sections.append({'id':26,'title':'Phân luồng màn hình quản trị và vận hành','file':'26-screen-admin.puml',
 'purpose':'Tổ chức các màn hình quản trị theo nhóm công việc và xác định tuyến đi từ danh sách đến trang hoặc vùng chi tiết.',
 'components':[['Không gian quản trị','Thanh điều hướng, tài khoản và thông báo được dùng chung.'],['Sản phẩm và hàng hóa','Quản lý sản phẩm, thông tin phân loại, tồn kho và mã giảm giá.'],['Giao dịch và khách hàng','Xử lý đơn, trả hàng, đánh giá và trạng thái người dùng.'],['Báo cáo','Tổng hợp tình hình kinh doanh và hiệu quả hiển thị gợi ý.']],
 'assessment':'Tập trung điều hướng giúp quản trị viên chuyển công việc mà vẫn theo dõi thông báo. Tách danh sách và chi tiết giảm mật độ thông tin, còn quyền xử lý tiếp tục được kiểm tra ở mỗi yêu cầu.',
 'limits':'Sơ đồ mô tả cấu trúc màn hình; số ô không tương đương số địa chỉ truy cập. Các thao tác nhạy cảm cần xác nhận, điều kiện nghiệp vụ và dữ liệu mới nhất.'})

deploy = r'''@startuml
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
'''
(OUT/'27-deployment.puml').write_text(deploy,encoding='utf-8')
sections.append({'id':27,'title':'Mô hình triển khai hệ thống HCL Fashion','file':'27-deployment.puml',
 'purpose':'Xác định nơi thực thi các thành phần, kênh giao tiếp và ranh giới mạng giữa thiết bị, nền tảng giao diện, máy chủ ứng dụng và dịch vụ bên ngoài.',
 'components':[['Thiết bị người dùng và Vercel','Trình duyệt tải giao diện web tĩnh qua kết nối mã hóa.'],['Caddy và dịch vụ ứng dụng','Điểm tiếp nhận công khai kết thúc TLS và chuyển tiếp tới ứng dụng trong mạng riêng.'],['PostgreSQL, Redis và RabbitMQ','Lần lượt quản lý dữ liệu nghiệp vụ, dữ liệu truy xuất nhanh và thông điệp bất đồng bộ.'],['Google, ZaloPay, Cloudinary và dịch vụ thư','Cung cấp xác minh đăng nhập, thanh toán, lưu ảnh và gửi email.'],['Vùng lưu trữ bền vững','Giữ dữ liệu khi dịch vụ được khởi động lại; cần có chính sách sao lưu riêng.']],
 'assessment':'Một điểm vào công khai giúp thu hẹp bề mặt truy cập và thống nhất mã hóa kết nối. Tách bộ nhớ đệm và hàng đợi khỏi dữ liệu nghiệp vụ cho phép điều chỉnh tài nguyên theo tải. Tuy nhiên các dịch vụ nội bộ cùng nằm trên một máy chủ nên chưa có khả năng chịu lỗi khi cả máy chủ ngừng hoạt động.',
 'limits':'Mô hình mô tả cấu trúc triển khai được lựa chọn, không xác nhận nhà cung cấp đang sẵn sàng hay các thành phần đã đạt tính sẵn sàng cao. Dữ liệu ảnh của bên ngoài và thông điệp chờ không được mặc nhiên coi là đã nằm trong bản sao lưu cơ sở dữ liệu.'})

sections.sort(key=lambda s:s['id'])
(OUT/'sections.json').write_text(json.dumps(sections,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
evidence = '''# Internal evidence (excluded from academic report)

- Full physical definitions: docs/diagrams/architecture/04-erd.puml (36 tables), compared with SQL migrations V1 through V24.
- Added V23 admin_notifications and admin_notification_recipients; V24 placement is varchar(32), no new table.
- Relations preserve real FK constraints; no FK for telemetry product_id, coupon_code or order line category snapshots.
- Unique payment order_id in V13 enforces maximum one payment_transactions row per order, not arbitrary N attempts.
- V19 return constraints and receipt tables are retained; V20 status history; V21 three reporting line fields and paid_at.
- V22 schema_version in user_preference_snapshots; composite telemetry self-FK retained.
- Navigation checked against frontend/src/App.tsx and existing navigation diagrams; no invoice/carrier integration added.
- Deployment checked against infrastructure/production/compose.yml and Caddyfile; Vercel / Azure design only, no live provider inspection.
- No secrets, .env files, database values or live database were accessed.
'''
(OUT/'evidence.md').write_text(evidence,encoding='utf-8')
print(json.dumps({'diagrams':len(sections),'tables':len(tables),'columns':sum(len(t['columns']) for t in tables.values()),'relationships':len(relations),'views':len(views)}))

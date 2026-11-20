# -*- coding: utf-8 -*-
"""Role-aware screen maps, native legends, and explicit action/screen boundaries."""
from pathlib import Path
import re
from database_diagram_shapes import DataDiagram,port

COLORS={'guest':'#dbeafe','customer':'#fef3c7','admin':'#dcfce7','auth':'#ede9fe','payment':'#fef3c7','external':'#e2e8f0'}
APP=(Path(__file__).resolve().parents[1]/'frontend/src/App.tsx').read_text(encoding='utf-8')
PROTECTED=APP.index('<Route element={<ProtectedRoute')
ADMIN=APP.index('<Route element={<AdminRoute')
ROUTE_ROLES={m[1]:['GUEST','CUSTOMER','ADMIN'] if m.start()<PROTECTED else ['CUSTOMER','ADMIN'] if m.start()<ADMIN else ['ADMIN'] for m in re.finditer(r'<Route path="([^"]+)"',APP) if m[1]!='*'}


class Navigation(DataDiagram):
    def __init__(self,key,name,width,height,section,mapping):
        super().__init__(key,name,width,height,section)
        self.mapping=mapping;self.screen_info={}

    def screen(self,key,label,x,y,routes=(),tone='guest',kind='SCREEN',w=530,h=130):
        shape='decision' if kind=='GUARD' else 'rounded' if kind in ('ACTION','ROLE','GROUP','PORTAL') else 'box'
        self.node(key,label,x,y,w,h,shape,font=19,bold=kind not in ('ACTION','EXTERNAL'),fill=COLORS[tone])
        self.boxes.add(key)
        assert all(r in ROUTE_ROLES for r in routes),(key,routes)
        self.screen_info[key]=dict(kind=kind,tone=tone,routes=list(routes),roles=sorted({role for r in routes for role in ROUTE_ROLES[r]}))
        if routes:self.mapping.setdefault(self.key,{})[key]=list(routes)

    def go(self,a,b,label='',conditional=False):
        ex,en=port(self,a,b)
        self.link(a,b,label,ex,en,'contract' if conditional else 'sync')

    def model(self):
        model=super().model()
        for c in model.findall('root/mxCell'):
            if c.get('id') in self.screen_info:
                info=self.screen_info[c.get('id')]
                c.set('screenKind',info['kind']);c.set('allowedRoles',','.join(info['roles']))
                c.set('screenRoutes',','.join(info['routes']))
        return model

    def complete(self,note):
        self.finish()
        y=max(n['rect'][1]+n['rect'][3] for n in self.nodes)+130
        self.group('legend','CHÚ GIẢI',70,y,self.width-140,400,font=21)
        gap=(self.width-200)/6
        for i,(tone,label) in enumerate([('guest','GUEST / KHU CÔNG KHAI'),('customer','CUSTOMER / TÀI KHOẢN'),('admin','ADMIN / QUẢN TRỊ'),('auth','XÁC THỰC'),('payment','ĐẶT HÀNG / THANH TOÁN'),('external','DỊCH VỤ NGOÀI / ĐIỂM NỐI')]):
            self.node('legend-'+tone,label,95+i*gap,y+60,gap-20,72,'box',font=17,bold=True,fill=COLORS[tone])
        text=('Chữ nhật: màn hình có route hoặc màn hình dịch vụ ngoài. Bo góc: nhóm menu, vai trò, hộp thoại hoặc thao tác trong trang. '
              'Hình thoi: điều kiện. Mũi tên liền: điều hướng / bước tiếp theo. Nét đứt: có điều kiện, quay lại hoặc route hỗ trợ.\n'
              'Guest dùng khu công khai; đăng ký chưa đồng nghĩa đã đăng nhập. Customer và Admin vẫn có thể xem khu công khai; Admin được vào các trang tài khoản đã đăng nhập.\n'+note)
        self.text('legend-explanation',text,95,y+155,self.width-190,215,font=18,align='left')
        self.height=y+440
        return self


def overview(mapping):
    d=Navigation('260-screen-overview','2.6 · Tổng thể theo Guest / Customer / Admin',5760,3260,'2.6',mapping)
    for key,title,x in [('guest-zone','GUEST · KHÁCH CHƯA ĐĂNG NHẬP',30),('customer-zone','CUSTOMER · KHÁCH HÀNG ĐÃ ĐĂNG NHẬP',1930),('admin-zone','ADMIN · QUẢN TRỊ VIÊN',3830)]:d.zone(key,title,x,30,1860,3160)
    def n(k,t,col,row,routes=(),tone='guest',kind='SCREEN'):
        d.screen(k,t,90+col*590,row,routes,tone,kind,w=510,h=130)
    d.screen('guest','GUEST\nChưa đăng nhập',600,150,tone='guest',kind='ROLE',w=660)
    d.screen('customer','CUSTOMER\nĐã đăng nhập',2500,150,tone='customer',kind='ROLE',w=660)
    d.screen('admin','ADMIN\nĐã đăng nhập · ROLE_ADMIN',4400,150,tone='admin',kind='ROLE',w=660)
    guest=[
      ('home','Trang chủ',0,460,('/',),'guest','SCREEN'),('list','Danh sách / Tìm kiếm',1,460,('/products',),'guest','SCREEN'),('detail','Chi tiết sản phẩm',2,460,('/products/:slug',),'guest','SCREEN'),
      ('login','Đăng nhập',0,800,('/login',),'auth','SCREEN'),('prompt','Hộp thoại yêu cầu đăng nhập',1,800,(),'auth','ACTION'),('cart','Giỏ hàng Guest\nLưu trên trình duyệt',2,800,('/cart',),'guest','SCREEN'),
      ('register','Đăng ký tài khoản',0,1140,('/register',),'auth','SCREEN'),('verify','Xác minh email',1,1140,('/verify-email',),'auth','SCREEN'),('resend','Gửi lại email xác minh',2,1140,('/resend-verification',),'auth','SCREEN'),
      ('forgot','Quên mật khẩu',0,1480,('/forgot-password',),'auth','SCREEN'),('reset','Đặt lại mật khẩu',1,1480,('/reset-password',),'auth','SCREEN'),('google','Google / Email–mật khẩu\nHai cách đăng nhập',2,1480,(),'auth','ACTION'),
      ('merge','Gộp giỏ nếu có\nQuay lại trang đã yêu cầu',1,1820,(),'auth','ACTION'),
    ]
    for args in guest:n(*args)
    for k,t,x,y,rs,tone,kind in [
      ('profile','Hồ sơ cá nhân',1990,460,('/account/profile',),'customer','SCREEN'),('addresses','Địa chỉ nhận hàng',2580,460,('/account/addresses',),'customer','SCREEN'),('password','Đổi mật khẩu',3170,460,('/account/password',),'customer','SCREEN'),
      ('wishlist','Sản phẩm yêu thích',1990,800,('/wishlist',),'customer','SCREEN'),('orders','Đơn hàng của tôi',2580,800,('/account/orders',),'customer','SCREEN'),('order-detail','Chi tiết đơn hàng',3170,800,('/account/orders/:id',),'customer','SCREEN'),
      ('checkout','Trang thanh toán',1990,1140,('/checkout',),'payment','SCREEN'),('pay-return','Kết quả ZaloPay',2580,1140,('/payment/return',),'payment','SCREEN'),('provider','Cổng ZaloPay',3170,1140,(),'external','EXTERNAL'),
      ('form','Địa chỉ · Giao hàng\nMã giảm giá · Ghi chú',1990,1480,(),'payment','ACTION'),('cod','Chọn COD / Đặt hàng',2580,1480,(),'payment','ACTION'),('aftersale','Hủy / Trả / Đánh giá\nKhi đủ điều kiện',3170,1480,(),'customer','ACTION'),
      ('logout','Đăng xuất\nVề trang đăng nhập',2580,1820,(),'auth','ACTION')]:d.screen(k,t,x,y,rs,tone,kind,w=510)
    d.screen('shell','Bố cục quản trị\nSidebar · Thông báo · Tài khoản',4420,460,tone='admin',kind='GROUP',w=650)
    for k,t,col in [('ops','Điều hành',0),('catalog-menu','Danh mục',1),('commerce','Thương mại',2)]:d.screen(k,t,3890+590*col,800,tone='admin',kind='GROUP',w=510)
    admin=[
      ('dashboard','Tổng quan kinh doanh',3890,1140,('/admin',)),('metrics','Hiệu quả gợi ý',3890,1480,('/admin/recommendations',)),('users','Danh sách người dùng',3890,1820,('/admin/users',)),('user-detail','Chi tiết người dùng',3890,2160,('/admin/users/:id',)),
      ('products','Danh sách sản phẩm',4480,1140,('/admin/catalog','/admin/catalog/products')),('create','Thêm sản phẩm',4480,1480,('/admin/catalog/products/new',)),('edit','Sửa sản phẩm',4480,1820,('/admin/catalog/products/:id/edit',)),('refs','Danh mục / Thương hiệu / Nhãn',4480,2160,('/admin/catalog/references',)),('inventory','Tồn kho',4480,2500,('/admin/inventory',)),
      ('admin-orders','Xử lý đơn hàng',5070,1140,('/admin/orders',)),('returns','Danh sách trả hàng',5070,1480,('/admin/returns',)),('return-detail','Chi tiết / Xét duyệt trả',5070,1820,('/admin/returns/:id',)),('coupons','Mã giảm giá',5070,2160,('/admin/coupons',)),('reviews','Kiểm duyệt đánh giá',5070,2500,('/admin/reviews',)),
    ]
    for k,t,x,y,rs in admin:d.screen(k,t,x,y,rs,'admin',w=510)
    d.screen('admin-logout','Đăng xuất → Trang đăng nhập',3890,2500,tone='admin',kind='ACTION',w=510)
    d.screen('store-link','Xem cửa hàng',5070,2840,tone='admin',kind='ACTION',w=510)
    d.screen('bell','Thông báo công việc\nMở đối tượng liên quan',4480,2840,tone='admin',kind='ACTION',w=510)
    for a,b,l in [
      ('guest','home',''),('home','list',''),('list','detail','Chọn sản phẩm'),('detail','cart','Chọn biến thể / Thêm giỏ'),('cart','prompt','Guest chọn thanh toán'),('home','prompt','Guest mở tài khoản / Yêu thích'),('prompt','login','Tiếp tục đăng nhập'),('login','register','Chưa có tài khoản'),('register','verify','Mở liên kết email'),('verify','resend','Cần gửi lại'),('verify','login','Sau xác minh'),('login','forgot',''),('forgot','reset','Mở liên kết email'),('google','login','Phương thức xác thực'),('login','merge','Thành công'),('merge','customer','Tài khoản Customer'),('merge','admin','Tài khoản Admin'),
      ('customer','home','Dùng chung khu công khai'),('customer','profile',''),('profile','addresses',''),('profile','password',''),('customer','wishlist',''),('customer','orders',''),('orders','order-detail','Chọn đơn'),('cart','checkout','Đã đăng nhập'),('checkout','form',''),('form','cod','COD'),('cod','order-detail','Đơn đã tạo'),('form','provider','ZaloPay'),('provider','pay-return','Trở về'),('pay-return','order-detail','Mở đơn liên quan'),('order-detail','aftersale',''),('customer','logout',''),('logout','home',''),
      ('admin','shell','Có ROLE_ADMIN'),('shell','ops',''),('shell','catalog-menu',''),('shell','commerce',''),('ops','dashboard',''),('ops','metrics',''),('ops','users',''),('users','user-detail',''),('catalog-menu','products',''),('products','create',''),('products','edit',''),('catalog-menu','refs','Route hỗ trợ'),('catalog-menu','inventory',''),('commerce','admin-orders',''),('commerce','returns',''),('returns','return-detail',''),('commerce','coupons',''),('commerce','reviews',''),('shell','bell',''),('shell','admin-logout',''),('admin-logout','home','Xem cửa hàng')]:d.go(a,b,l,conditional=l in ('Đã đăng nhập','Tài khoản Customer','Tài khoản Admin','Route hỗ trợ','Dùng chung khu công khai'))
    # AccountShell/AdminLayout both navigate to /login on logout.
    d.links=[(a,'login' if a in ('logout','admin-logout') else b,l,ex,en,mode) for a,b,l,ex,en,mode in d.links if a!='admin-logout']
    d.go('admin-logout','login','Kết thúc phiên',conditional=True)
    d.go('shell','store-link');d.go('store-link','home','Xem cửa hàng',conditional=True)
    d.screen('admin-check','Đã đăng nhập và\ncó ROLE_ADMIN?',4380,315,tone='auth',kind='GUARD',w=660,h=120)
    d.links=[v for v in d.links if not (v[0]=='admin' and v[1]=='shell')]
    d.go('admin','admin-check','Yêu cầu vào quản trị')
    d.go('customer','admin-check','Nếu mở URL Admin',conditional=True)
    d.go('admin-check','shell','Có')
    d.go('admin-check','home','Thiếu quyền → Về cửa hàng',conditional=True)
    return d.complete('Ba nhóm menu Admin khớp sidebar thực tế. Route references không có mục sidebar riêng. Đăng xuất chuyển tới trang đăng nhập ở trạng thái Guest. Các nhánh Customer không cấp quyền quản trị; đăng nhập không tự chuyển mọi tài khoản tới Admin.')


def guest(mapping):
    d=Navigation('261a-guest-navigation','2.6.1 · Guest và chuyển sang đăng nhập',2690,2780,'2.6.1',mapping)
    specs=[
      ('role','GUEST · Chưa đăng nhập',900,60,(),'guest','ROLE'),
      ('home','Trang chủ',80,380,('/',),'guest','SCREEN'),('list','Danh sách / Tìm kiếm sản phẩm',900,380,('/products',),'guest','SCREEN'),('detail','Chi tiết sản phẩm',1720,380,('/products/:slug',),'guest','SCREEN'),
      ('filter','Tìm kiếm · Lọc · Sắp xếp\nPhân trang',80,700,(),'guest','ACTION'),('cart','Giỏ Guest\nĐổi số lượng / Xóa mục',900,1020,('/cart',),'guest','SCREEN'),('variant','Chọn màu · Kích cỡ\nSố lượng / Thêm vào giỏ',1720,700,(),'guest','ACTION'),
      ('rec','Vùng gợi ý Home / PDP\nNguồn dự phòng + phiên',80,1020,(),'guest','ACTION'),('popup','Hộp thoại sau thêm giỏ\nGợi ý / Xem giỏ / Tiếp tục mua',1720,1020,(),'guest','ACTION'),
      ('prompt','Hộp thoại cần đăng nhập\nThanh toán / Tài khoản / Yêu thích',900,1340,(),'auth','ACTION'),('request','Chọn thanh toán hoặc\nchức năng cần tài khoản',1720,1340,(),'guest','ACTION'),
      ('register','Đăng ký tài khoản',80,1660,('/register',),'auth','SCREEN'),('login','Trang đăng nhập',900,1660,('/login',),'auth','SCREEN'),('google','Đăng nhập Google',1720,1660,(),'auth','ACTION'),
      ('verify','Xác minh email',80,1980,('/verify-email',),'auth','SCREEN'),('forgot','Quên mật khẩu',900,1980,('/forgot-password',),'auth','SCREEN'),('credentials','Email / Mật khẩu\nThử lại khi có lỗi',1720,1980,(),'auth','ACTION'),
      ('resend','Gửi lại email xác minh',80,2300,('/resend-verification',),'auth','SCREEN'),('reset','Đặt lại mật khẩu',900,2300,('/reset-password',),'auth','SCREEN'),('continue','Gộp giỏ nếu có\nTrở về trang yêu cầu theo vai trò',1720,2300,(),'external','PORTAL'),
    ]
    for k,t,x,y,rs,tone,kind in specs:d.screen(k,t,x,y,rs,tone,kind,w=680,h=145)
    d.screen('stay','Đóng hộp thoại\nỞ lại trang đang xem',1720,2620,tone='guest',kind='ACTION',w=680,h=145)
    edges=[('role','home',''),('home','list',''),('list','filter','Trong cùng trang'),('list','detail','Chọn sản phẩm'),('detail','variant',''),('variant','popup','Thêm thành công'),('popup','cart','Xem giỏ'),('popup','detail','Tiếp tục mua'),('home','rec',''),('detail','rec',''),('cart','request',''),('request','prompt','Cần đăng nhập'),('home','prompt','Mở tài khoản / Yêu thích'),('prompt','login','Đồng ý đăng nhập'),('prompt','cart','Đóng hộp thoại'),('login','register','Chưa có tài khoản'),('register','verify','Kiểm tra email'),('verify','resend','Hết hạn / Cần gửi lại'),('verify','login','Đã xác minh'),('login','forgot',''),('forgot','reset','Liên kết trong email'),('reset','login','Đặt lại thành công'),('login','google','Chọn Google'),('login','credentials','Chọn tài khoản'),('google','continue','Xác thực thành công'),('credentials','continue','Xác thực thành công')]
    for a,b,l in edges:
        if a=='popup' and b=='detail':b='stay';l='Tiếp tục mua'
        if a=='prompt' and l=='Đóng hộp thoại':b='stay'
        d.go(a,b,l,conditional=l in ('Đóng hộp thoại','Tiếp tục mua'))
    d.go('list','variant','Thêm nhanh nếu cần chọn biến thể',conditional=True)
    d.go('rec','detail','Chọn sản phẩm gợi ý')
    return d.complete('Guest được xem và thao tác giỏ cục bộ; checkout/hồ sơ/yêu thích yêu cầu đăng nhập. Đăng ký chỉ tạo tài khoản và yêu cầu xác minh. Gộp giỏ có thể cần thử lại; không giả định luôn thành công. Điểm nối cuối sang sơ đồ Customer hoặc Admin, không phải một trang mới.')


def customer(mapping):
    d=Navigation('261-customer-navigation','2.6.1–2.6.2 · Customer đầy đủ',3230,2670,'2.6.1',mapping)
    specs=[
      ('role','CUSTOMER · Đã đăng nhập',1260,50,(),'customer','ROLE'),
      ('home','Trang chủ / Vùng gợi ý',80,380,('/',),'guest','SCREEN'),('list','Danh sách / Tìm kiếm',850,380,('/products',),'guest','SCREEN'),('detail','Chi tiết sản phẩm / Gợi ý PDP',1620,380,('/products/:slug',),'guest','SCREEN'),('cart','Giỏ tài khoản\nGợi ý theo giỏ / Bán chạy',2390,380,('/cart',),'customer','SCREEN'),
      ('profile','Hồ sơ cá nhân',80,780,('/account/profile',),'customer','SCREEN'),('addresses','Địa chỉ nhận hàng',850,780,('/account/addresses',),'customer','SCREEN'),('password','Đổi mật khẩu',1620,780,('/account/password',),'customer','SCREEN'),('wish','Sản phẩm yêu thích',2390,780,('/wishlist',),'customer','SCREEN'),
      ('orders','Đơn hàng của tôi',80,1180,('/account/orders',),'customer','SCREEN'),('order-detail','Chi tiết đơn / Lịch sử trạng thái',850,1180,('/account/orders/:id',),'customer','SCREEN'),('cancel','Hộp thoại hủy đơn\nXác nhận và lý do',1620,1180,(),'customer','ACTION'),('returns','Yêu cầu trả hàng\nBiểu mẫu / Trạng thái xét duyệt',2390,1180,(),'customer','ACTION'),
      ('logout','Đăng xuất\nTrở về trạng thái Guest',80,1580,(),'auth','ACTION'),('cod','Chọn COD / Đặt hàng',850,1580,(),'payment','ACTION'),('form','Chọn địa chỉ · Giao hàng\nMã giảm giá · Ghi chú',1620,1580,(),'payment','ACTION'),('checkout','Trang thanh toán',2390,1580,('/checkout',),'payment','SCREEN'),
      ('review','Viết đánh giá sản phẩm\nTrong trang sản phẩm',80,1980,(),'customer','ACTION'),('resume','Tiếp tục thanh toán ZaloPay\nTừ đơn còn cho phép',850,1980,(),'payment','ACTION'),('pay-return','Kết quả ZaloPay\nĐã xác minh / Đang chờ / Lỗi',1620,1980,('/payment/return',),'payment','SCREEN'),('provider','Cổng thanh toán ZaloPay',2390,1980,(),'external','EXTERNAL'),
      ('popup','Chọn biến thể / Sau thêm giỏ\nGợi ý ADD_TO_CART',1620,2380,(),'customer','ACTION'),
    ]
    for k,t,x,y,rs,tone,kind in specs:d.screen(k,t,x,y,rs,tone,kind,w=630,h=145)
    d.screen('login-after','Trang đăng nhập\nĐã trở về trạng thái Guest',80,2380,('/login',),'auth',w=630,h=145)
    edges=[('role','home',''),('home','list',''),('list','detail',''),('detail','popup','Chọn biến thể / Thêm giỏ'),('popup','cart','Xem giỏ'),('role','profile','Menu tài khoản'),('profile','addresses',''),('profile','password',''),('role','wish',''),('wish','detail','Chọn sản phẩm'),('role','orders',''),('orders','order-detail','Chọn đơn'),('order-detail','cancel','Được phép hủy'),('order-detail','returns','Đủ điều kiện trả'),('order-detail','review','Đủ điều kiện đánh giá'),('review','detail','Mở form ở sản phẩm'),('order-detail','resume','Có URL / Có thể tiếp tục'),('resume','provider',''),('cart','checkout','Giỏ hợp lệ'),('checkout','addresses','Thêm địa chỉ nếu thiếu'),('checkout','form',''),('form','cod','COD'),('cod','order-detail','Đơn đã tạo'),('form','provider','ZaloPay'),('provider','pay-return','Trở về từ cổng'),('pay-return','order-detail','Xem đơn'),('role','logout',''),('logout','home','Guest')]
    for a,b,l in edges:
        if a=='order-detail' and b=='review':b='detail';l='Viết đánh giá khi đủ điều kiện'
        if a=='review' and b=='detail':l='Gửi đánh giá / Làm mới'
        if a=='logout':b='login-after'
        d.go(a,b,l,conditional=l in ('Được phép hủy','Đủ điều kiện trả','Đủ điều kiện đánh giá','Có URL / Có thể tiếp tục','Thêm địa chỉ nếu thiếu','Guest','Gửi đánh giá / Làm mới'))
    d.go('detail','review','Mở biểu mẫu đánh giá')
    d.go('cancel','order-detail','Hủy thành công / Làm mới',conditional=True)
    d.go('returns','order-detail','Gửi / Xem trạng thái',conditional=True)
    d.go('popup','detail','Đóng hộp thoại từ PDP',conditional=True)
    d.go('addresses','checkout','Quay lại chọn địa chỉ',conditional=True)
    return d.complete('Các khối hủy/trả/đánh giá, chọn biến thể và gợi ý là vùng UI/hộp thoại, không phải URL mới. COD tạo đơn rồi mở chi tiết; ZaloPay chuyển sang dịch vụ ngoài rồi máy chủ kiểm tra kết quả. Customer không có quyền vào /admin; Admin có thể dùng các trang tài khoản đã đăng nhập này.')


def admin(mapping):
    d=Navigation('263-admin-navigation','2.6.3 · Admin đầy đủ theo sidebar',3850,3460,'2.6.3',mapping)
    d.screen('role','ADMIN\nĐã đăng nhập và có ROLE_ADMIN',1310,60,tone='admin',kind='ROLE',w=800,h=150)
    d.screen('profile-menu','Menu tài khoản quản trị\nHồ sơ cá nhân',100,60,('/account/profile',),'admin','ACTION',w=800,h=150)
    d.screen('bell','Chuông thông báo\nDanh sách / Đánh dấu đã đọc',2860,60,tone='admin',kind='ACTION',w=800,h=150)
    for k,t,x in [('ops','ĐIỀU HÀNH',100),('goods','DANH MỤC',1300),('trade','THƯƠNG MẠI',2500)]:d.screen(k,t,x,430,tone='admin',kind='GROUP',w=950,h=130)
    specs=[
      ('dashboard','Tổng quan kinh doanh',100,760,('/admin',),'SCREEN'),('metrics','Hiệu quả gợi ý',100,1090,('/admin/recommendations',),'SCREEN'),('users','Danh sách người dùng',100,1420,('/admin/users',),'SCREEN'),('user-detail','Chi tiết người dùng',100,1750,('/admin/users/:id',),'SCREEN'),('user-actions','Khóa / Mở khóa tài khoản\nTính lại hồ sơ gợi ý',100,2080,(),'ACTION'),('dashboard-tools','Lọc kỳ báo cáo / Xuất CSV\nLọc số liệu gợi ý',100,2410,(),'ACTION'),('logout','Đăng xuất',100,2740,(),'ACTION'),
      ('products','Danh sách sản phẩm',1300,760,('/admin/catalog','/admin/catalog/products'),'SCREEN'),('create','Thêm sản phẩm',1300,1090,('/admin/catalog/products/new',),'SCREEN'),('edit','Chỉnh sửa sản phẩm',1300,1420,('/admin/catalog/products/:id/edit',),'SCREEN'),('product-fields','Thông tin / Ảnh / Màu / SKU\nLưu / Mở bán / Ngừng bán',1300,1750,(),'ACTION'),('refs','Danh mục / Thương hiệu / Nhãn',1300,2080,('/admin/catalog/references',),'SCREEN'),('inventory','Danh sách tồn kho',1300,2410,('/admin/inventory',),'SCREEN'),('stock-edit','Hộp thoại cập nhật tồn kho',1300,2740,(),'ACTION'),
      ('orders','Đơn hàng / Drawer chi tiết',2500,760,('/admin/orders',),'SCREEN'),('status','Xác nhận / Tiến độ / Hủy đơn\nTheo trạng thái hợp lệ',2500,1090,(),'ACTION'),('returns','Danh sách yêu cầu trả hàng',2500,1420,('/admin/returns',),'SCREEN'),('return-detail','Chi tiết yêu cầu trả hàng',2500,1750,('/admin/returns/:id',),'SCREEN'),('return-actions','Chấp nhận / Từ chối\nHộp thoại lý do và xác nhận',2500,2080,(),'ACTION'),('coupons','Danh sách mã giảm giá',2500,2410,('/admin/coupons',),'SCREEN'),('coupon-edit','Tạo / Sửa / Bật tắt / Xóa mã\nForm và hộp thoại trong trang',2500,2740,(),'ACTION'),('reviews','Đánh giá / Duyệt / Từ chối',2500,3070,('/admin/reviews',),'SCREEN'),
    ]
    for k,t,x,y,rs,kind in specs:d.screen(k,t,x,y,rs,'admin',kind,w=950,h=150)
    d.screen('login-out','Trang đăng nhập · Guest',1300,3070,('/login',),'auth',w=950,h=150)
    d.screen('store-link','Trang chủ cửa hàng',100,3070,('/',),'guest',w=950,h=150)
    edges=[('role','ops','Sidebar'),('role','goods','Sidebar'),('role','trade','Sidebar'),('role','profile-menu',''),('role','bell',''),('ops','dashboard',''),('ops','metrics',''),('ops','users',''),('users','user-detail','Mở tài khoản'),('user-detail','user-actions','Theo quyền / Điều kiện'),('dashboard','dashboard-tools',''),('metrics','dashboard-tools',''),('role','logout',''),('goods','products',''),('products','create',''),('products','edit',''),('create','edit','Tạo thành công'),('create','product-fields',''),('edit','product-fields',''),('goods','refs','Route hỗ trợ; không có mục sidebar'),('goods','inventory',''),('inventory','stock-edit','Cập nhật một dòng'),('trade','orders',''),('orders','status',''),('trade','returns',''),('returns','return-detail','Chọn yêu cầu'),('return-detail','return-actions',''),('trade','coupons',''),('coupons','coupon-edit',''),('trade','reviews',''),('bell','orders','Ví dụ: thông báo đơn hàng')]
    for a,b,l in edges:d.go(a,b,l,conditional=l.startswith('Route hỗ trợ') or l.startswith('Theo quyền'))
    d.go('logout','login-out','Kết thúc phiên',conditional=True)
    d.go('role','store-link','Xem cửa hàng',conditional=True)
    return d.complete('Chỉ ROLE_ADMIN qua được AdminRoute. Ba nhóm sidebar đúng source AdminLayout. References là route hỗ trợ không có mục sidebar trực tiếp; xem bằng đường dẫn được bảo vệ. Chi tiết đơn là drawer trong trang đơn, các form/hộp thoại không có route riêng. Admin được mở hồ sơ cá nhân và quay về cửa hàng từ bố cục chung.')


def verify_navigation(pages,out):
    """Validate role scopes and visible legends on the exported navigation pages."""
    from xml.etree import ElementTree as ET
    nav=[p for p in pages if isinstance(p,Navigation)]
    assert len(nav)==4
    entries={p.key:p for p in nav};represented=set();legend_count=0
    for p in nav:
        exported=ET.parse(out/(p.key+'.drawio')).getroot()
        cells={c.get('id'):c for c in exported.findall('.//mxCell')}
        legend=next(n for n in p.nodes if n['id']=='legend')
        assert all(n['rect'][1]+n['rect'][3]<legend['rect'][1] for n in p.nodes if n['id'] in p.screen_info)
        for tone in COLORS:assert 'legend-'+tone in cells
        assert 'legend-explanation' in cells;legend_count+=1
        for key,info in p.screen_info.items():
            c=cells[key]
            assert c.get('screenKind')==info['kind']
            assert c.get('screenRoutes')==','.join(info['routes'])
            if info['routes']:
                expected=sorted({role for r in info['routes'] for role in ROUTE_ROLES[r]})
                assert c.get('allowedRoles')==','.join(expected)
            represented.update(info['routes'])
    assert represented==set(ROUTE_ROLES)
    guest_routes={r for v in entries['261a-guest-navigation'].screen_info.values() for r in v['routes']}
    assert not any(r.startswith(('/admin','/account')) or r in ('/checkout','/wishlist') for r in guest_routes)
    customer_routes={r for v in entries['261-customer-navigation'].screen_info.values() for r in v['routes']}
    assert not any(r.startswith('/admin') for r in customer_routes)
    assert entries['260-screen-overview'].screen_info['admin-check']['kind']=='GUARD'
    text=['# Vai trò và phạm vi phân luồng','',
      '| Vai trò | Khu vực sử dụng | Chuyển trạng thái |','|---|---|---|',
      '| Guest | Home, danh sách, PDP, gợi ý theo phiên, giỏ cục bộ, các trang xác thực | Chức năng cần tài khoản mở nhắc đăng nhập; đăng ký cần xác minh và chưa tự đăng nhập |',
      '| Customer | Khu công khai + hồ sơ/địa chỉ/mật khẩu/yêu thích/checkout/đơn hàng | Đăng nhập có thể gộp giỏ rồi về returnTo; đăng xuất về /login; không qua AdminRoute khi thiếu ROLE_ADMIN |',
      '| Admin | Khu công khai + trang tài khoản đã đăng nhập + khu quản trị | Kiểm ROLE_ADMIN; menu hồ sơ, Xem cửa hàng và đăng xuất trong bố cục chung |','',
      '## Các điểm đối chiếu giao diện','',
      '- App.tsx / ProtectedRoute / AdminRoute: phân phạm vi theo vị trí route trong wrapper; Guest là trạng thái chưa xác thực, không là ROLE_GUEST trong database.',
      '- AuthContext / AuthRequiredDialog / StoreLayout / CartPage: lời nhắc khi mở thanh toán, tài khoản hoặc yêu thích; có returnTo và đóng hộp thoại giữ trang gốc.',
      '- LoginPage / RegisterPage / EmailActionPages: Google hoặc tài khoản; đăng ký thông báo kiểm tra email; gộp giỏ có thể lỗi/thử lại; không suy ra mọi Admin được tự động chuyển tới /admin.',
      '- AccountShell / AdminLayout: logout chuyển /login, tách với nút Xem cửa hàng.',
      '- AdminLayout: sidebar đúng Điều hành, Danh mục, Thương mại. References không có mục sidebar trực tiếp nên đường vào được đánh dấu route hỗ trợ, không bịa nút điều hướng.',
      '- CartDialogs / CheckoutPage / OrderDetailPage và các trang Admin: phân biệt trang, drawer/dialog, form và dịch vụ ZaloPay. Mô hình không biến các ô nhập hay nút thành URL mới.','',
      '## Quyền route đọc trực tiếp từ App.tsx','',
      '| Route | Vai trò qua được wrapper |','|---|---|']
    for r,roles in ROUTE_ROLES.items():text.append('| `'+r+'` | '+', '.join(roles)+' |')
    text+=['','Chú giải dưới mỗi sơ đồ là nội dung native Draw.io, không là hình đính kèm. Đường là tuyến chính, các nhánh trạng thái vẫn chịu điều kiện của service. Đây là đối chiếu source, chưa là kiểm chứng thao tác browser.','']
    (out/'2.6-vai-tro-va-doi-chieu.md').write_text('\n'.join(text),encoding='utf-8')
    return dict(roleNavigationPages=4,legendsBelowDiagram=legend_count,roleScopeChecks='PASS')


def simple_overview(mapping):
    """A single connected storefront, authenticated account and administration flow."""
    d=Navigation('260-screen-overview','2.6 · Phân luồng màn hình thống nhất',4270,2200,'2.6',mapping)
    for key,title,x,tone in [('guest','GUEST\nKhách chưa đăng nhập',80,'guest'),('customer','CUSTOMER\nTài khoản đã đăng nhập',2160,'customer'),('admin','ADMIN\nKhu quản trị',3190,'admin')]:
        d.screen(key,title,x,60,tone=tone,kind='ROLE',w=530,h=130)
    specs=[
      ('g-home','Trang chủ dùng chung\nSản phẩm · Danh mục · Gợi ý',760,60,('/',),'guest','SCREEN'),
      ('g-products','Danh sách sản phẩm',80,650,('/products',),'guest','SCREEN'),
      ('g-cart','Giỏ hàng dùng chung\nĐổi số lượng / Xóa sản phẩm',760,1250,('/cart',),'guest','SCREEN'),
      ('g-search','Tìm kiếm · Lọc\nXem theo danh mục',80,950,(),'guest','ACTION'),
      ('g-detail','Chi tiết sản phẩm\nẢnh · Giá · Đánh giá · Gợi ý',80,1250,('/products/:slug',),'guest','SCREEN'),
      ('g-variant','Chọn màu · Kích cỡ · Số lượng\nThêm vào giỏ',80,1550,(),'guest','ACTION'),
      ('g-auth','Đăng ký / Đăng nhập\nEmail · Google · Khôi phục',1480,60,('/login','/register','/verify-email','/resend-verification','/forgot-password','/reset-password'),'guest','SCREEN'),
      ('c-account','Tài khoản cá nhân',2160,350,(),'customer','GROUP'),
      ('c-checkout','Thanh toán\nĐịa chỉ · Giao hàng · Mã giảm giá',1480,650,('/checkout',),'customer','SCREEN'),
      ('c-payment','COD / ZaloPay\nXem kết quả thanh toán',1480,950,('/payment/return',),'customer','ACTION'),
      ('c-orders','Đơn hàng của tôi\nTheo dõi / Xem chi tiết',1480,1250,('/account/orders','/account/orders/:id'),'customer','SCREEN'),
      ('c-after','Hủy đơn · Yêu cầu trả hàng\nĐánh giá khi đủ điều kiện',1480,1550,(),'customer','ACTION'),
      ('c-profile','Hồ sơ / Đổi mật khẩu',2160,650,('/account/profile','/account/password'),'customer','SCREEN'),
      ('c-address','Địa chỉ nhận hàng',2160,950,('/account/addresses',),'customer','SCREEN'),
      ('c-wish','Sản phẩm yêu thích',2160,1250,('/wishlist',),'customer','SCREEN'),
      ('c-rec','Gợi ý cá nhân hóa\nXem / Chọn mua sản phẩm',760,650,(),'customer','ACTION'),
      ('a-goods','Quản lý hàng hóa',2880,350,(),'admin','GROUP'),
      ('a-operation','Quản trị và vận hành',3560,350,(),'admin','GROUP'),
      ('a-products','Quản lý sản phẩm\nThêm / Sửa · Ảnh · Biến thể',2880,650,('/admin/catalog','/admin/catalog/products','/admin/catalog/products/new','/admin/catalog/products/:id/edit'),'admin','SCREEN'),
      ('a-refs','Danh mục\nThương hiệu · Nhãn',2880,950,('/admin/catalog/references',),'admin','SCREEN'),
      ('a-inventory','Quản lý tồn kho',2880,1250,('/admin/inventory',),'admin','SCREEN'),
      ('a-coupon','Quản lý mã giảm giá',2880,1550,('/admin/coupons',),'admin','SCREEN'),
      ('a-orders','Đơn hàng / Trả hàng\nXem chi tiết · Xử lý yêu cầu',3560,650,('/admin/orders','/admin/returns','/admin/returns/:id'),'admin','SCREEN'),
      ('a-review','Kiểm duyệt đánh giá',3560,950,('/admin/reviews',),'admin','SCREEN'),
      ('a-users','Quản lý người dùng\nXem chi tiết · Khóa / Mở khóa',3560,1250,('/admin/users','/admin/users/:id'),'admin','SCREEN'),
      ('a-reports','Báo cáo kinh doanh\nHiệu quả gợi ý sản phẩm',3560,1550,('/admin','/admin/recommendations'),'admin','SCREEN'),
    ]
    for k,t,x,y,rs,tone,kind in specs:d.screen(k,t,x,y,rs,tone,kind,w=530,h=130)
    edges=[('guest','g-home'),('g-home','g-auth'),('g-home','g-products'),('g-home','g-cart'),('g-products','g-search'),('g-search','g-detail'),('g-detail','g-variant'),('g-variant','g-cart'),
      ('customer','c-account'),('c-checkout','c-payment'),('c-payment','c-orders'),('c-orders','c-after'),('c-account','c-profile'),('c-account','c-address'),('c-account','c-wish'),
      ('admin','a-goods'),('admin','a-operation'),('a-goods','a-products'),('a-goods','a-refs'),('a-goods','a-inventory'),('a-goods','a-coupon'),('a-operation','a-orders'),('a-operation','a-review'),('a-operation','a-users'),('a-operation','a-reports')]
    for a,b in edges:d.go(a,b)
    d.go('g-auth','customer','Đăng nhập thành công')
    d.go('customer','admin','Mở quản trị [có quyền Admin]',conditional=True)
    d.go('customer','g-home','Tiếp tục mua sắm',conditional=True)
    d.go('admin','g-home','Xem cửa hàng',conditional=True)
    d.go('g-cart','g-auth','Guest chọn thanh toán',conditional=True)
    d.go('g-cart','c-checkout','Đã đăng nhập',conditional=True)
    d.go('customer','c-orders','Xem đơn đã đặt')
    d.go('g-home','c-rec','Có hồ sơ cá nhân',conditional=True)
    d.go('c-rec','g-detail','Chọn sản phẩm')
    d.go('c-wish','g-detail','Chọn sản phẩm',conditional=True)
    d.finish()
    y=max(n['rect'][1]+n['rect'][3] for n in d.nodes)+130
    d.group('legend','CHÚ GIẢI',80,y,d.width-160,300,font=21)
    for i,(tone,label) in enumerate([('guest','GUEST · KHÁCH VÃNG LAI'),('customer','CUSTOMER · KHÁCH HÀNG'),('admin','ADMIN · QUẢN TRỊ VIÊN')]):
        d.node('legend-'+tone,label,110+i*(d.width-220)/3,y+60,(d.width-220)/3-35,75,'box',font=20,bold=True,fill=COLORS[tone])
    d.text('legend-explanation','Xanh dương: chức năng công khai cho Guest, Customer và Admin. Vàng: chức năng bổ sung sau đăng nhập cho Customer và Admin. Xanh lá: chỉ Admin.\nMũi tên liền: điều hướng / thao tác chính; nét đứt: chuyển hướng có điều kiện hoặc quay về. Trang chủ, sản phẩm và giỏ hàng chỉ vẽ một lần để dùng chung.\nGuest phải đăng nhập trước khi đặt hàng; đăng ký và xác minh email chưa tạo phiên đăng nhập. Có quyền Admin mới mở khu quản trị. Hủy / Trả / Đánh giá cần đủ điều kiện.',110,y+155,d.width-220,115,font=19,align='left')
    d.height=y+340
    return d


def verify_simple_navigation(pages,out):
    from xml.etree import ElementTree as ET
    nav=[p for p in pages if isinstance(p,Navigation)]
    assert len(nav)==1
    p=nav[0];tree=ET.parse(out/(p.key+'.drawio'));cells={c.get('id'):c for c in tree.findall('.//mxCell')}
    assert all(key in cells for key in ('guest','customer','admin','legend','legend-guest','legend-customer','legend-admin','legend-explanation'))
    tones={info['tone'] for info in p.screen_info.values()};assert tones=={'guest','customer','admin'}
    represented={r for info in p.screen_info.values() for r in info['routes']};assert represented==set(ROUTE_ROLES)
    legend=next(n for n in p.nodes if n['id']=='legend')
    assert all(n['rect'][1]+n['rect'][3]<legend['rect'][1] for n in p.nodes if n['id'] in p.screen_info)
    for key,info in p.screen_info.items():
        if key.startswith('g-'):assert not any(r.startswith(('/admin','/account')) or r in ('/checkout','/wishlist') for r in info['routes'])
        if key.startswith('c-'):assert not any(r.startswith('/admin') for r in info['routes'])
    adjacency={key:set() for key in p.screen_info}
    for a,b,*_ in p.links:
        adjacency[a].add(b);adjacency[b].add(a)
    visited=set();pending=['guest']
    while pending:
        key=pending.pop()
        if key not in visited:visited.add(key);pending.extend(adjacency[key]-visited)
    assert visited==set(p.screen_info),'Screen flow must be one connected graph'
    pairs={(a,b) for a,b,*_ in p.links}
    assert {('g-auth','customer'),('customer','admin'),('customer','g-home'),('admin','g-home'),('g-cart','c-checkout')}<=pairs
    for route in ('/','/cart','/products','/products/:slug'):
        assert sum(route in info['routes'] for info in p.screen_info.values())==1
    (out/'2.6-vai-tro-va-doi-chieu.md').write_text('# Phân luồng màn hình thống nhất\n\nMột đồ thị liên thông, ba màu chức năng: xanh dương dùng chung cho Guest/Customer/Admin; vàng bổ sung sau đăng nhập cho Customer/Admin; xanh lá chỉ Admin. Trang chủ, danh sách, chi tiết và giỏ hàng mỗi màn hình chỉ xuất hiện một lần.\n\nLuồng chung: Guest → Trang chủ → Sản phẩm → Chi tiết → Chọn biến thể → Giỏ hàng. Guest chọn thanh toán phải đăng nhập; tài khoản đã đăng nhập đi từ giỏ sang checkout, COD/ZaloPay, đơn hàng và thao tác sau mua. Đăng ký/xác minh không tự tạo phiên đăng nhập. Tài khoản đăng nhập tiếp tục mua sắm tại trang chủ hoặc dùng hồ sơ, địa chỉ, yêu thích, đơn hàng. Gợi ý cá nhân hóa nối về chi tiết sản phẩm; gợi ý chung vẫn có ở khu công khai. Chỉ tài khoản có quyền Admin mới mở khu quản trị; Admin có đường trở lại cửa hàng và dùng chức năng tài khoản đã đăng nhập. Không có bước nâng cấp Customer thành Admin.\n\nMũi tên thể hiện điều hướng hoặc nhánh thao tác chính, không bắt buộc người dùng thực hiện mọi chức năng theo thứ tự. Nét đứt chỉ điều kiện/quay lại; điều kiện được ghi trên đường. Hủy, trả và đánh giá cần đủ điều kiện nghiệp vụ.\n\nNguồn: App.tsx, ProtectedRoute, AdminRoute, StoreLayout, AccountShell, AdminLayout, CartDialogs và các pages. Sơ đồ gộp những chức năng cùng trang/nhóm để giữ mức tổng quát như mẫu; không tạo URL mới cho các nhóm thao tác. Chú giải nằm bên dưới.\n',encoding='utf-8')
    return dict(roleNavigationPages=1,legendsBelowDiagram=1,roleColors=3,roleScopeChecks='PASS',connectedScreenComponents=1,sharedPublicScreensDrawnOnce=True)

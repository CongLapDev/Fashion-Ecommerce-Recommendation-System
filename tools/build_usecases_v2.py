"""Independent native Use Case revision; never rewrites the Chapter 2 package."""
from pathlib import Path
from xml.etree import ElementTree as E
import csv
import hashlib
import json
import math
import sys
import zipfile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'tools'))
from drawio_lib import Diagram

OUT = ROOT / 'docs/diagrams/use-cases-v2-20261109'
EVIDENCE = ROOT / 'backups/usecase-v2-20261109'
MAPPING = []
RELATIONS = []


class UseCase(Diagram):
    def __init__(self, key, name, width=1280, height=1240):
        super().__init__(key, name, width, height, '2.2.3' if key.startswith('01-') else '2.2.4')
        self.group('system', 'HCL FASHION', 300, 60, width-360, height-120, font=20)

    def goal(self, key, label, x, y, refs, w=330, h=90, secondary=False):
        self.node(key, label, x, y, w, h, 'ellipse', level=2 if secondary else 1, font=20)
        MAPPING.append(dict(page=self.key, cell=key, goal=label.replace('\n', ' '), canonical=refs))
        return key

    def relation(self, key, source, target, kind, points=None, exit=(1,.4), entry=(0,.5), label_box=None, condition=''):
        assert kind in ('association', 'generalization', 'include', 'extend')
        def perimeter(cell, port):
            node=next(n for n in self.nodes if n['id']==cell)
            x,y=port
            if node['kind']=='ellipse':
                if x in (0,1):x=.5+(1 if x else -1)*.5*math.sqrt(max(0,1-((y-.5)*2)**2))
                elif y in (0,1):y=.5+(1 if y else -1)*.5*math.sqrt(max(0,1-((x-.5)*2)**2))
            return x,y
        exit,entry=perimeter(source,exit),perimeter(target,entry)
        label = None if kind in ('association', 'generalization') else '«'+kind+'»'+('\n['+condition+']' if condition else '')
        self.edge(key, source, target, points, exit=exit, entry=entry,
                  arrow=kind!='association', dashed=kind in ('include', 'extend'),
                  end_arrow='block' if kind=='generalization' else 'open' if kind in ('include','extend') else 'none',
                  label=label, label_box=label_box, font=16)
        self.edges[-1]['relationship'] = kind
        RELATIONS.append(dict(page=self.key, id=key, source=source, target=target, kind=kind, condition=condition))

    def assoc(self, actor, goal, key=None, points=None, exit=(1,.4), entry=None):
        if entry is None:
            a = self.point(actor, exit)
            n = next(n for n in self.nodes if n['id']==goal)
            x,y,w,h = n['rect']
            # End at the ellipse boundary on the line from actor to center.
            dx,dy = a[0]-(x+w/2), a[1]-(y+h/2)
            scale=1/math.sqrt((dx/(w/2))**2+(dy/(h/2))**2)
            entry=(.5+dx*scale/w, .5+dy*scale/h)
        self.relation(key or actor+'-'+goal, actor, goal, 'association', points, exit, entry)

    def model(self):
        model = super().model()
        cells = {c.get('id'):c for c in model.findall('./root/mxCell')}
        for edge in self.edges:
            if edge.get('relationship')=='generalization':
                cell=cells[edge['id']]
                cell.set('style',cell.get('style').replace('endFill=1;', 'endFill=0;').replace('endSize=9;', 'endSize=16;'))
        # UML boundary is a frame; pure name is inside the frame, not a figure caption.
        model.set('page', '0')
        return model

    @staticmethod
    def marker(root,tip,near,kind):
        if kind != 'generalization':
            return Diagram.marker(root,tip,near,kind)
        dx,dy=tip[0]-near[0],tip[1]-near[1]
        length=math.hypot(dx,dy)
        if length<.01:return
        ux,uy=dx/length,dy/length
        points=[tip,(tip[0]-16*ux-7*uy,tip[1]-16*uy+7*ux),(tip[0]-16*ux+7*uy,tip[1]-16*uy-7*ux)]
        E.SubElement(root,'polygon',points=' '.join(f'{x},{y}' for x,y in points),fill='white',stroke='#475569',attrib={'stroke-width':'1.5'})

    def svg(self):
        # Use the same hollow triangle as native UML without modifying the shared library.
        edges = self.edges
        for edge in edges:
            if edge.get('relationship')=='generalization':edge['end_arrow']='generalization'
        result=super().svg()
        for edge in edges:
            if edge.get('relationship')=='generalization':edge['end_arrow']='block'
        # super.svg generated embedded XML while preview marker was temporarily changed.
        result.set('content',E.tostring(self.xml(),encoding='unicode'))
        return result


def fan(key,name,items,actor='Quản trị viên'):
    count=len(items)
    height=1320 if count<=6 else 1500
    d=UseCase(key,name,1280,height)
    origin=(150,height/2)
    d.actor('actor',actor,80,height/2-32)
    radius=700 if count<=6 else 820
    limit=43
    for i,(cell,label,refs) in enumerate(items):
        angle=math.radians(-limit+2*limit*i/(count-1))
        cx=origin[0]+radius*math.cos(angle)
        cy=origin[1]+radius*math.sin(angle)
        d.goal(cell,label,cx-170,cy-45,refs,w=340)
        d.assoc('actor',cell)
    return d


def common():
    d=fan('02-public','Chức năng công khai',[
        ('browse','Xem danh sách sản phẩm','UC08'),
        ('search','Tìm kiếm, lọc sản phẩm','UC08'),
        ('detail','Xem chi tiết sản phẩm','UC09'),
        ('variant','Chọn màu và kích cỡ','UC09'),
        ('recommend','Xem sản phẩm gợi ý','UC20'),
        ('history','Xem sản phẩm đã xem','UC10/UC20 - bổ sung 05/11'),
    ],'Khách vãng lai\n(Guest)')
    d.actor('customer','Khách hàng\n(Customer)',80,1020)
    d.relation('customer-is-guest','customer','actor','generalization',[(30,1052),(30,660)],exit=(0,.4),entry=(0,.4))
    return d


def overall():
    d=UseCase('01-overall','Use Case tổng quát',1600,1380)
    d.nodes[0]['rect'][2]=1080
    d.actor('guest','Khách vãng lai\n(Guest)',80,550)
    d.actor('customer','Khách hàng\n(Customer)',80,1120)
    d.actor('admin','Quản trị viên',1450,650)
    goals=[('register','Đăng ký tài khoản',430,135,'UC01'),('login','Đăng nhập',430,310,'UC03'),
           ('search','Tra cứu sản phẩm',430,485,'UC08/UC09'),
           ('cart','Quản lý giỏ hàng',430,660,'UC10'),('rec','Xem sản phẩm gợi ý',430,835,'UC20'),
           ('buy','Đặt hàng',430,1035,'UC13/UC14'),('track','Theo dõi đơn hàng',430,1210,'UC16'),
           ('catalog','Quản lý sản phẩm',950,135,'UC23/UC24'),('stock','Quản lý tồn kho',950,335,'UC25'),
           ('coupon','Quản lý mã giảm giá',950,535,'UC26'),('orders','Xử lý đơn hàng',950,735,'UC27/UC28'),
           ('users','Quản lý người dùng',950,935,'UC30'),('report','Xem báo cáo',950,1135,'UC32/UC33')]
    for cell,label,x,y,refs in goals:d.goal(cell,label,x,y,refs,w=320,h=78)
    d.assoc('guest','register',points=[(330,200)],entry=(0,.5))
    for target in ['login','search','cart','rec']:d.assoc('guest',target)
    for target in ['buy','track']:d.assoc('customer',target)
    for target in ['stock','coupon','orders','users']:d.assoc('admin',target,exit=(0,.4))
    d.assoc('admin','catalog',points=[(1330,682),(1330,174)],exit=(0,.4),entry=(1,.5))
    d.assoc('admin','report',points=[(1350,682),(1350,1174)],exit=(0,.4),entry=(1,.5))
    d.relation('customer-is-guest','customer','guest','generalization',[(30,1152),(30,582)],exit=(0,.4),entry=(0,.4))
    return d


def customer_subsystem():
    d=fan('01a-customer-subsystem','Phân hệ Customer',[
        ('profile','Quản lý hồ sơ','UC06'),('address','Quản lý địa chỉ','UC07'),
        ('wishlist','Quản lý yêu thích','UC11'),('place','Đặt hàng','UC13/UC14'),
        ('track','Theo dõi đơn hàng','UC16'),('cancel','Hủy đơn hàng','UC17'),
        ('return','Yêu cầu trả hàng','UC18'),('review','Đánh giá sản phẩm','UC19'),
    ],'Khách hàng\n(Customer)')
    d.width=1820;d.nodes[0]['rect'][2]=1460;d.section='2.2.3'
    d.actor('guest','Khách vãng lai\n(Guest)',80,115)
    d.relation('customer-is-guest','actor','guest','generalization',[(30,750),(30,147)],exit=(0,.4),entry=(0,.4))
    d.goal('cod','Đặt hàng COD',1340,480,'UC13',w=310,secondary=True)
    d.goal('zalopay','Đặt hàng ZaloPay',1340,680,'UC14',w=310,secondary=True)
    d.relation('cod-kind','cod','place','generalization',exit=(0,.5),entry=(1,.25))
    d.relation('zalopay-kind','zalopay','place','generalization',exit=(0,.5),entry=(1,.75))
    d.goal('coupon','Áp dụng mã giảm giá',1340,900,'UC12',w=310,secondary=True)
    d.relation('optional-coupon','coupon','place','extend',[(1230,945),(1230,730)],exit=(0,.5),entry=(1,.8),
               label_box=(1170,790,170,70),condition='có mã giảm giá')
    return d


def admin_subsystem():
    d=fan('01b-admin-subsystem','Phân hệ Admin',[
        ('catalog','Quản lý sản phẩm','UC23/UC24'),('stock','Quản lý tồn kho','UC25'),
        ('coupons','Quản lý mã giảm giá','UC26'),('orders','Xử lý đơn hàng','UC27'),
        ('returns','Xét duyệt trả hàng','UC28'),('users','Quản lý người dùng','UC30'),
        ('reviews','Kiểm duyệt đánh giá','UC29'),('reports','Xem báo cáo','UC32/UC33'),
        ('notifications','Theo dõi thông báo','UC34 - thông báo quản trị'),
    ])
    d.width=1820;d.nodes[0]['rect'][2]=1460;d.section='2.2.3'
    d.goal('accept','Chấp nhận trả hàng',1340,600,'UC28',w=310,secondary=True)
    d.goal('reject','Từ chối trả hàng',1340,820,'UC28',w=310,secondary=True)
    d.relation('accept-kind','accept','returns','generalization',exit=(0,.5),entry=(1,.25))
    d.relation('reject-kind','reject','returns','generalization',exit=(0,.5),entry=(1,.75))
    d.goal('csv','Xuất báo cáo CSV',1340,1180,'UC32',w=310,secondary=True)
    d.relation('optional-csv','csv','reports','extend',exit=(0,.5),entry=(1,.5),
               label_box=(1070,1240,240,70),condition='chọn xuất báo cáo')
    return d


def authentication():
    d=UseCase('03-authentication','Đăng ký và xác thực',1600,1260)
    d.nodes[0]['rect'][2]=1080
    d.actor('guest','Khách vãng lai\n(Guest)',80,550)
    for cell,label,y,refs in [('register','Đăng ký tài khoản',120,'UC01'),('verify','Xác minh email',320,'UC02'),
                             ('login','Đăng nhập',530,'UC03'),('reset','Khôi phục mật khẩu',770,'UC05'),
                             ('resend','Gửi lại thư xác minh',1000,'UC02')]:
        d.goal(cell,label,420,y,refs,w=320)
        d.assoc('guest',cell)
    d.goal('password','Đăng nhập bằng\nmật khẩu',980,480,'UC03',w=300,secondary=True)
    d.goal('google-login','Đăng nhập bằng\nGoogle',980,650,'UC03',w=300,secondary=True)
    d.relation('password-kind','password','login','generalization',exit=(0,.5),entry=(1,.3))
    d.relation('google-kind','google-login','login','generalization',[(870,695),(870,600)],exit=(0,.5),entry=(1,.78))
    d.actor('google','Google',1430,650)
    d.assoc('google','google-login',exit=(0,.4))
    d.actor('mail','Dịch vụ\nthư điện tử',1430,210)
    # Secondary provider associations are routed in dedicated clear corridors.
    d.assoc('mail','register',points=[(1340,242),(1340,165)],exit=(0,.4),entry=(1,.5))
    d.assoc('mail','reset',points=[(1380,242),(1380,815)],exit=(0,.4),entry=(1,.5))
    d.assoc('mail','resend',points=[(1400,242),(1400,1045)],exit=(0,.4),entry=(1,.5))
    return d


def account():
    return fan('04-account','Tài khoản và địa chỉ',[
        ('profile','Xem, cập nhật hồ sơ','UC06'),('avatar','Đổi, xóa ảnh đại diện','UC06'),
        ('password','Đổi mật khẩu','UC07'),('add-address','Thêm địa chỉ nhận hàng','UC07'),
        ('edit-address','Sửa địa chỉ nhận hàng','UC07'),('delete-address','Xóa địa chỉ nhận hàng','UC07'),
        ('logout','Đăng xuất','UC04'),
    ],'Khách hàng\n(Customer)')


def cart():
    d=UseCase('05-cart-wishlist','Giỏ hàng và yêu thích',1350,1600)
    d.actor('guest','Khách vãng lai\n(Guest)',80,320)
    d.actor('customer','Khách hàng\n(Customer)',80,1200)
    for cell,label,x,y,refs in [('view','Xem giỏ hàng',430,130,'UC10'),('add','Thêm sản phẩm vào giỏ',680,260,'UC10'),
                               ('quantity','Đổi số lượng',680,450,'UC10'),('remove','Xóa sản phẩm khỏi giỏ',430,610,'UC10'),
                               ('merge','Gộp giỏ sau đăng nhập',430,830,'UC10'),('wish-view','Xem danh sách yêu thích',720,1020,'UC11'),
                               ('wish-add','Lưu sản phẩm yêu thích',720,1210,'UC11'),('wish-remove','Bỏ sản phẩm yêu thích',430,1400,'UC11')]:
        d.goal(cell,label,x,y,refs,w=340)
        d.assoc('guest' if cell in ['view','add','quantity','remove'] else 'customer',cell)
    d.relation('customer-is-guest','customer','guest','generalization',[(30,1232),(30,352)],exit=(0,.4),entry=(0,.4))
    return d


def checkout():
    d=UseCase('06-checkout','Đặt hàng và thanh toán',1600,1210)
    d.nodes[0]['rect'][2]=1080
    d.actor('customer','Khách hàng\n(Customer)',80,550)
    positions=[('place','Đặt hàng',450,190,'UC13/UC14'),('coupon','Áp dụng mã giảm giá',450,460,'UC12'),
               ('result','Xem kết quả thanh toán',450,730,'UC15'),('resume','Tiếp tục thanh toán',450,970,'UC15')]
    for cell,label,x,y,refs in positions:d.goal(cell,label,x,y,refs,w=330)
    for goal in ['place','result','resume']:d.assoc('customer',goal)
    d.goal('cod','Đặt hàng trả tiền\nkhi nhận',1000,130,'UC13',w=310,secondary=True)
    d.goal('online','Đặt hàng qua\nZaloPay',1000,280,'UC14',w=310,secondary=True)
    d.goal('check','Kiểm tra điều kiện\nđặt hàng',1000,510,'UC13/UC14 - bước bắt buộc',w=310,secondary=True)
    d.relation('cod-kind','cod','place','generalization',exit=(0,.5),entry=(1,.25))
    d.relation('online-kind','online','place','generalization',exit=(0,.5),entry=(1,.75))
    d.relation('coupon-optional','coupon','place','extend',exit=(.5,0),entry=(.5,1),label_box=(635,335,190,70),condition='có mã giảm giá')
    d.relation('place-check','place','check','include',[(900,235),(900,555)],exit=(1,.5),entry=(0,.5),label_box=(820,390,160,40))
    d.actor('payment','ZaloPay',1430,820)
    for goal,yy in [('online',325),('result',775),('resume',1015)]:
        corridor=1370 if goal=='online' else 1390 if goal=='result' else 1410
        d.assoc('payment',goal,points=[(corridor,852),(corridor,yy)],exit=(0,.4),entry=(1,.5))
    return d


def after_sale():
    d=UseCase('07-order-after-sale','Theo dõi đơn và sau mua',1600,1260)
    d.actor('customer','Khách hàng\n(Customer)',80,550)
    for cell,label,x,y,refs in [('list','Xem đơn hàng',470,135,'UC16'),('history','Xem lịch sử xử lý đơn',470,330,'UC16'),
                               ('cancel','Hủy đơn hàng',470,550,'UC17'),('return','Yêu cầu trả hàng',470,770,'UC18'),
                               ('review','Đánh giá sản phẩm',470,990,'UC19')]:
        d.goal(cell,label,x,y,refs,w=330)
        d.assoc('customer',cell)
    for cell,label,y,refs in [('cancel-guard','Kiểm tra điều kiện hủy',550,'UC17 - bước bắt buộc'),
                              ('return-guard','Kiểm tra điều kiện trả',770,'UC18 - bước bắt buộc'),
                              ('purchase-guard','Kiểm tra sản phẩm\nđã mua',990,'UC19 - bước bắt buộc')]:
        d.goal(cell,label,1100,y,refs,w=340,secondary=True)
        target={'cancel-guard':'cancel','return-guard':'return','purchase-guard':'review'}[cell]
        d.relation(target+'-check',target,cell,'include',exit=(1,.5),entry=(0,.5),label_box=(835,y+22,230,40))
    return d


def admin_catalog():
    return fan('08-admin-catalog','Quản trị sản phẩm',[
        ('list','Tra cứu sản phẩm','UC23'),('create','Thêm sản phẩm','UC23'),('edit','Cập nhật sản phẩm','UC23'),
        ('publish','Mở bán, ngừng bán','UC23'),('variant','Quản lý màu và kích cỡ','UC23'),
        ('images','Quản lý ảnh sản phẩm','UC23'),('references','Quản lý danh mục,\nthương hiệu và nhãn','UC24'),
        ('delete','Xóa sản phẩm đủ điều kiện','UC23'),
    ])


def admin_stock_coupon():
    return fan('09-admin-stock-coupon','Tồn kho và mã giảm giá',[
        ('stock','Tra cứu tồn kho','UC25'),('adjust','Điều chỉnh tồn kho','UC25'),
        ('coupon-list','Tra cứu mã giảm giá','UC26'),('coupon-create','Tạo mã giảm giá','UC26'),
        ('coupon-update','Sửa mã giảm giá','UC26'),('coupon-state','Bật, tắt mã giảm giá','UC26'),
        ('coupon-usage','Xem lượt dùng mã','UC26'),('coupon-delete','Xóa mã giảm giá','UC26'),
    ])


def admin_order_return():
    return fan('10-admin-order-return','Xử lý đơn và trả hàng',[
        ('list','Tra cứu đơn hàng','UC27'),('confirm','Xác nhận đơn hàng','UC27'),
        ('fulfill','Cập nhật tiến độ giao hàng','UC27'),('delivered','Xác nhận giao thành công','UC27'),
        ('cancel','Hủy đơn kèm lý do','UC27'),('accept','Chấp nhận trả hàng','UC28'),
        ('reject','Từ chối trả hàng','UC28'),
    ])


def admin_user_review():
    return fan('11-admin-user-review','Tài khoản, đánh giá và thông báo',[
        ('users','Tra cứu tài khoản','UC30'),('ban','Khóa tài khoản','UC30'),('unban','Mở khóa tài khoản','UC30'),
        ('reviews','Tra cứu đánh giá','UC29'),('approve','Phê duyệt đánh giá','UC29'),('reject','Từ chối đánh giá','UC29'),
        ('notifications','Xem thông báo công việc','UC34 - thông báo quản trị'),
        ('read','Đánh dấu thông báo đã đọc','UC34 - thông báo quản trị'),
    ])


def admin_reports():
    d=UseCase('12-admin-reports','Báo cáo và quản lý gợi ý',1510,1210)
    d.actor('admin','Quản trị viên',80,530)
    for cell,label,x,y,refs in [('business','Xem báo cáo kinh doanh',450,130,'UC32'),
                               ('products','Xem thống kê sản phẩm',700,380,'UC32'),
                               ('metrics','Xem hiệu quả gợi ý',700,640,'UC33'),
                               ('compute','Tính lại gợi ý\ncho khách hàng',450,950,'UC31')]:
        d.goal(cell,label,x,y,refs,w=340)
        d.assoc('admin',cell)
    d.goal('csv','Xuất báo cáo CSV',1060,130,'UC32',w=300,secondary=True)
    d.relation('csv-optional','csv','business','extend',exit=(0,.5),entry=(1,.5),label_box=(805,180,235,70),condition='chọn xuất báo cáo')
    return d


def intersects_box(a,b,rect):
    x,y,w,h=rect
    # Liang-Barsky clipping against a slightly inset box: touching a border is allowed.
    x+=3;y+=3;w-=6;h-=6
    dx,dy=b[0]-a[0],b[1]-a[1]
    t0,t1=0.,1.
    for p,q in [(-dx,a[0]-x),(dx,x+w-a[0]),(-dy,a[1]-y),(dy,y+h-a[1])]:
        if abs(p)<1e-9:
            if q<0:return False
        else:
            r=q/p
            if p<0:t0=max(t0,r)
            else:t1=min(t1,r)
            if t0>t1:return False
    return t1-t0>1e-5


def documentation(records):
    text='''# Use Case HCL Fashion — bản riêng 09/11/2026

Mở **[00-use-cases-v2.drawio](00-use-cases-v2.drawio)** trên app.diagrams.net bằng **File → Open from → Device**. Tệp đã được sửa trực tiếp, có **14 trang**: một tổng quát, hai phân hệ Customer/Admin và 11 trang chi tiết. Từng tác nhân, hình elip và đường nối đều chỉnh sửa được. Từng trang cũng có tệp riêng trong thư mục này. Dữ liệu là XML Draw.io nguyên bản; không cần dán PlantUML/Mermaid hoặc chuyển đổi định dạng.

Bộ này độc lập với `docs/diagrams/chapter-2/00-chuong-2-tat-ca.drawio`. Không chạy lại công cụ tích hợp Chương 2 để dùng bộ này. Không thay ngữ cảnh, phân rã, hoạt động, trình tự, kiến trúc hoặc ERD. Các chỉnh sửa đường nét của người dùng trong bộ cũ được giữ nguyên.

## Danh mục trang

| Trang | Nguồn chỉnh sửa | Xem trước |
|---|---|---|
'''
    for i,r in enumerate(records,1):
        text+='| %02d. %s | [Draw.io](%s) | [SVG](%s) |\n'%(i,r['name'],r['source'],r['preview'])
    text+='''
## Guest, Customer và kế thừa

Mô hình có đúng ba tác nhân con người: **Khách vãng lai (Guest), Khách hàng (Customer), Quản trị viên**. Bỏ tác nhân trung gian khỏi toàn bộ bản vẽ.

- **Customer → Guest:** tam giác rỗng hướng về Guest, thể hiện Customer kế thừa khả năng truy cập công khai: tra cứu sản phẩm, giỏ hàng, gợi ý và lịch sử xem.
- Guest được dùng làm vai trò truy cập cơ sở trong sơ đồ, không phải một trạng thái tài khoản trong DB. Đăng ký/đăng nhập có tiền điều kiện chưa có phiên phù hợp; quan hệ kế thừa không buộc Customer đã đăng nhập phải đăng ký lại hoặc đăng nhập lại.
- Customer có thêm tài khoản, yêu thích, đặt hàng và sau mua. Các mục tiêu bổ sung được làm rõ ở trang phân hệ Customer; trang công khai không cần lặp liên kết Customer đến từng Use Case được kế thừa.
- Quản trị viên đứng riêng với các mục tiêu vận hành, không mặc định kế thừa quyền mua hàng của Customer. Google, dịch vụ thư và ZaloPay chỉ xuất hiện trong hình chi tiết có liên quan.

Việc Guest đăng nhập thành công và bắt đầu phiên Customer là chuyển đổi ngữ cảnh xác thực, được giải thích trong UC03 và luồng đăng nhập. Kế thừa tác nhân không phải sơ đồ chuyển trạng thái. Đăng ký chưa tự đồng nghĩa có phiên đăng nhập; luồng mật khẩu còn phụ thuộc xác minh email. Trang phân hệ Customer chỉ vẽ lại các mục tiêu riêng; Guest trên trang đó là tham chiếu về phần công khai đã mô tả ở tổng quát và trang 02.

Người dùng mang quyền quản trị vẫn có thể sử dụng chức năng công khai và tài khoản của mình theo cơ chế hiện hành; các hình quản trị tập trung mục tiêu vận hành cửa hàng. Biểu đồ không thay thế ma trận phân quyền hoặc điều kiện bảo vệ API.

## Quan hệ và mức chi tiết

- Các đường tác nhân–Use Case không có mũi tên, không dùng một đường trục chung như cây phân rã. Các chức năng xếp theo vùng và hình quạt để lần theo từng liên kết.
- Khái quát hóa Use Case: đăng nhập bằng mật khẩu/Google là hai dạng của đăng nhập; COD/ZaloPay là hai dạng đặt hàng. Tam giác rỗng hướng về ca tổng quát.
- `include`: đặt hàng luôn kiểm tra điều kiện hợp lệ; hủy đơn, yêu cầu trả và đánh giá luôn kiểm tra điều kiện nghiệp vụ tương ứng. Điều kiện đặt hàng gồm tài khoản, địa chỉ, giá, tồn kho và mã giảm giá nếu được cung cấp.
- `extend`: áp dụng mã giảm giá chỉ khi có mã; xuất CSV chỉ khi chọn xuất báo cáo. Không nối sửa/xóa/thanh toán vào xem chi tiết bằng `extend` chỉ vì chúng cùng xuất hiện trên một màn hình.
- Đăng ký và xác minh email là hai mục tiêu khác thời điểm, không gắn `include` để ngụ ý đăng ký hoàn tất ngay cả xác minh. Gửi lại thư là mục tiêu khôi phục khả năng xác minh, không bắt buộc ở mọi lần đăng ký.
- Cổng thanh toán liên quan đặt hàng trực tuyến, kiểm tra kết quả và tiếp tục thanh toán; không tham gia đặt hàng COD. Dịch vụ thư liên quan các yêu cầu gửi thư; liên kết không bảo đảm thư đã đến người nhận.

[Bảng đối chiếu](use-case-mapping.csv) ghi từng mục tiêu trên từng hình về mã UC gốc. Các phần tách của UC10/UC23/UC26 vẫn truy về mã cha hiện hành; không tự đánh lại danh mục UC01–UC35. Hình tổng quát chọn mục tiêu tiêu biểu; các hình chi tiết bổ sung thao tác cụ thể, không lặp toàn bộ mọi trang.

Trang tổng quát ưu tiên nhận diện vai trò và vùng nghiệp vụ. Trang phân hệ Customer trình bày mục tiêu riêng và các lựa chọn đặt hàng. Trang phân hệ Admin bổ sung tồn kho, mã giảm giá, đơn, xét duyệt trả, người dùng, đánh giá, thông báo và báo cáo. Chấp nhận/từ chối là hai biến thể của xét duyệt trả hàng; không hàm ý hoàn tiền tự động.

UC21, UC22 và UC35 là thu thập dữ liệu/tự động hóa, vẫn nằm trong bộ kiến trúc/gợi ý trước. Thông báo quản trị là chức năng hiện có, có đối chiếu vào nhóm UC34 cùng nguồn riêng; không suy ra một trung tâm thông báo Customer hoàn chỉnh. Làm mới phiên của UC04 là cơ chế hỗ trợ; đăng xuất là mục tiêu chủ động được vẽ.

Không bổ sung hoàn tiền tự động khi chấp nhận trả hàng, quản lý nhiều kho, phân vai người dùng tùy ý hoặc những chức năng chỉ xuất hiện trong báo cáo mẫu.

## Căn cứ

- Báo cáo mẫu người dùng cung cấp: `D:\\pass subject\\pthttmdt\\Report3_Software Requirement Specification.pdf`, trang 13–17 (bố trí Use Case theo vai trò), trang 7–13 (danh mục), trang 25–26 (đặc tả). Chỉ tham khảo cách tổ chức; không sao chép nghiệp vụ thư viện hoặc mọi quan hệ của mẫu.
- `docs/requirements/07-use-case-catalog.md`: UC01–UC35 và các điều kiện nghiệp vụ.
- `docs/requirements/10-cart-recommendation-upgrade.md`: giỏ khách/thành viên, gộp giỏ, lịch sử xem và gợi ý.
- Các controller/service hiện hành thuộc auth, user, catalog, inventory, promotion, order, payment, review, recommendation, reporting và notification.
- Đối chiếu cụ thể UserController, AdminCatalogController/CatalogAdminService, AdminInventoryController, AdminCouponController/PromotionService, AdminReviewController/ReviewStatus và AdminNotificationController để tránh đưa thêm địa chỉ mặc định, trạng thái đánh giá hoặc thao tác chưa được hỗ trợ.

## Xuất hình và kiểm tra

Chọn trang cần dùng → **File → Export as → SVG**, chọn trang hiện tại và Crop; đặt tên hình trong Word. Không đưa tên tệp hay chú giải kỹ thuật lên canvas. Dùng trang báo cáo đủ rộng và giữ chữ đọc được; có thể chỉnh tiếp vì toàn bộ đối tượng là native Draw.io.

Đã kiểm tra XML, ID, đầu nối, kiểu mũi tên UML, nguồn SVG nhúng khớp Draw.io, hình nằm trong biên hệ thống, tác nhân ngoài biên và đường nối không xuyên hình khác. Đã xem ảnh dựng từ SVG. [Kết quả kiểm tra](validation.json) cũng ghi kiểm tra hash của các tệp Chương 2, ngữ cảnh và phân rã theo trạng thái ngay trước lượt sửa này. Chưa xác nhận thao tác import/export trên giao diện web trong lượt này.
'''
    (OUT/'README.md').write_text(text,encoding='utf-8')


def package():
    target=ROOT/'deliverables/Use_Case_HCL_Fashion_V2_20261109.zip'
    with zipfile.ZipFile(target,'w',zipfile.ZIP_DEFLATED,compresslevel=9) as bundle:
        for path in sorted(OUT.rglob('*')):
            if path.is_file():bundle.write(path,'Use_Case_HCL_Fashion_V2_20261109/'+path.relative_to(OUT).as_posix())
    with zipfile.ZipFile(target) as bundle:assert bundle.testzip() is None
    print(target)


def build():
    OUT.mkdir(parents=True,exist_ok=True)
    MAPPING.clear();RELATIONS.clear()
    protected=list((ROOT/'docs/diagrams/chapter-2').rglob('*'))+list((ROOT/'docs/diagrams/analysis/drawio').rglob('*'))
    protected.append(ROOT/'docs/diagrams/architecture/01-system-context.drawio')
    before={str(p.relative_to(ROOT)):hashlib.sha256(p.read_bytes()).hexdigest() for p in protected if p.is_file()}
    (EVIDENCE/'protected-three-actors-before.json').write_text(json.dumps(before,indent=2),encoding='utf-8')
    diagrams=[overall(),customer_subsystem(),admin_subsystem(),common(),authentication(),account(),cart(),checkout(),after_sale(),
              admin_catalog(),admin_stock_coupon(),admin_order_return(),admin_user_review(),admin_reports()]
    records=[]
    collisions=[]
    issues=[]
    for d in diagrams:
        if d.key=='01-overall':
            for node in d.nodes:
                if node['kind']=='ellipse':node['fill']='#bfdbfe'
        records.append(d.save(OUT,d.key))
        model=d.model()
        cells=model.findall('./root/mxCell')
        ids=[c.get('id') for c in cells]
        assert len(ids)==len(set(ids)),d.key
        known=set(ids)
        for cell in cells:
            for attr in ('parent','source','target'):
                if cell.get(attr):assert cell.get(attr) in known,(d.key,cell.get('id'),attr)
            if cell.get('edge')=='1':
                style=cell.get('style')
                relation=next(r for r in RELATIONS if r['page']==d.key and r['id']==cell.get('id'))
                if relation['kind']=='generalization':assert 'endArrow=block;' in style and 'endFill=0;' in style
                if relation['kind'] in ('include','extend'):assert 'dashed=1;' in style and 'endArrow=open;' in style
        frame=d.nodes[0]['rect']
        for node in d.nodes[1:]:
            if node['kind'] not in ('ellipse','actor'):continue
            x,y,w,h=node['rect'];fx,fy,fw,fh=frame
            if node['kind']=='ellipse' and not (x>=fx and y>=fy+55 and x+w<=fx+fw and y+h<=fy+fh):
                issues.append([d.key,node['id'],'Goal outside frame or overlaps frame name'])
            if node['kind']=='actor' and not (x+w<=fx or x>=fx+fw):
                issues.append([d.key,node['id'],'Actor inside boundary'])
        ellipses=[n for n in d.nodes if n['kind']=='ellipse']
        for i,a in enumerate(ellipses):
            ax,ay,aw,ah=a['rect']
            for b in ellipses[i+1:]:
                bx,by,bw,bh=b['rect']
                if min(ax+aw,bx+bw)>max(ax,bx) and min(ay+ah,by+bh)>max(ay,by):
                    issues.append([d.key,a['id'],b['id'],'Overlapping goal boxes'])
        for edge in d.edges:
            for node in d.nodes:
                if node['id'] in [edge['source'],edge['target']] or node['kind'] in ['group','text']:
                    continue
                if any(intersects_box(a,b,node['rect']) for a,b in zip(d.path(edge),d.path(edge)[1:])):
                    collisions.append([d.key,edge['id'],node['id']])
        # Render actual native SVG at modest resolution, for inspecting all pages.
        import fitz
        (EVIDENCE/'preview').mkdir(parents=True,exist_ok=True)
        doc=fitz.open(str(OUT/records[-1]['preview']))
        doc[0].get_pixmap(matrix=fitz.Matrix(.85,.85)).save(str(EVIDENCE/'preview'/(d.key+'.png')))
    master=E.Element('mxfile',host='app.diagrams.net',type='device')
    for d in diagrams:master.append(d.xml().find('diagram'))
    (OUT/'00-use-cases-v2.drawio').write_bytes(E.tostring(master,encoding='utf-8',xml_declaration=True))
    with (OUT/'use-case-mapping.csv').open('w',encoding='utf-8-sig',newline='') as f:
        writer=csv.DictWriter(f,fieldnames=['page','cell','goal','canonical']);writer.writeheader();writer.writerows(MAPPING)
    (OUT/'catalog.json').write_text(json.dumps(records,ensure_ascii=False,indent=2),encoding='utf-8')
    (OUT/'relationships.json').write_text(json.dumps(RELATIONS,ensure_ascii=False,indent=2),encoding='utf-8')
    changed=[name for name,sha in before.items() if hashlib.sha256((ROOT/name).read_bytes()).hexdigest()!=sha]
    assert len(E.parse(OUT/'00-use-cases-v2.drawio').findall('diagram'))==14
    all_xml=(OUT/'00-use-cases-v2.drawio').read_text(encoding='utf-8')
    assert 'Người truy cập' not in all_xml
    main=diagrams[0]
    assert {n['id'] for n in main.nodes if n['kind']=='actor'}=={'guest','customer','admin'}
    assert any(e['source']=='customer' and e['target']=='guest' and e['relationship']=='generalization' for e in main.edges)
    for record in records:
        embedded=E.parse(OUT/record['preview']).getroot().get('content')
        assert E.tostring(E.fromstring(embedded))==E.tostring(E.parse(OUT/record['source']).getroot())
    result=dict(pages=len(diagrams),goalOccurrences=len(MAPPING),relationships=len(RELATIONS),
                xml='PASS',svgEmbeddedSource='PASS',nativeUmlMarkers='PASS',
                connectorNodeIntersections=collisions,layoutIssues=issues,
                protectedFiles=len(before),protectedFilesChanged=changed)
    (OUT/'validation.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps(result,ensure_ascii=True))
    assert not changed,changed
    assert not collisions,collisions
    assert not issues,issues
    documentation(records)
    package()
    return records


if __name__=='__main__':
    # Preserve the entry point while preventing the superseded fan-only diagrams
    # from overwriting the reviewed include/extend revision.
    from revise_usecases_20261112 import build as revised_build
    revised_build()

# -*- coding: utf-8 -*-
"""Rebuild the editable Use Case package after a Report3/source/UML audit."""
from pathlib import Path
from xml.etree import ElementTree as ET
from collections import Counter,defaultdict
import csv,hashlib,json,math,re,zipfile
from drawio_lib import Diagram,wrapped
from database_diagram_shapes import DataDiagram
from database_routing import segments,hits_box,common_length
from usecase_readable_layout import finish as readable_finish,validate

ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'docs/diagrams/use-cases-v2-20261109'
QA=ROOT/'backups/usecase-review-20261112'
JAVA=ROOT/'backend/src/main/java/com/conglapdev/fashionecommerce'
SOURCES={}
PROVIDERS={'google':'Google','email':'Dịch vụ email','cloud':'Dịch vụ lưu trữ ảnh\n(Cloudinary)','zalopay':'ZaloPay'}

def source(*patterns):
    paths=[]
    for pattern in patterns:
        found=list(JAVA.rglob(pattern));assert found,pattern
        for p in found:
            key=str(p.relative_to(ROOT));SOURCES[key]=hashlib.sha256(p.read_bytes()).hexdigest();paths.append(key)
    return paths

class Page(DataDiagram):
    def __init__(self,key,title,rows=7,columns=3,overview=False):
        self.columns=columns;self.rows=rows;self.overview=overview
        width=3700 if overview else 2850
        height=rows*250+260
        super().__init__(key,title,width,height,'2.2.3' if key.startswith('01') else '2.2.4')
        self.group('system','HCL FASHION',320,60,width-640,height-130,font=22)
        self.zones.add('system')
        self.goals={};self.actors={};self.relations=[];self.label_rects={};self.notes=[]

    def goal(self,key,label,col,row,refs,secondary=False):
        x=440+col*(680 if self.overview else 700);y=165+row*250
        w=450 if self.overview else 470
        self.node(key,label,x,y,w,104,'ellipse',font=21,fill='#eff6ff' if secondary else '#dbeafe')
        self.boxes.add(key)
        self.goals[key]=dict(label=label,sources=refs,extensionPoints=[])
        return key

    def person(self,key,label,row=2,right=False):
        x=self.width-205 if right else 110;y=165+row*250
        self.actor(key,'',x,y,80,90);self.boxes.add(key)
        self.text(key+'-label',label,x-75,y+98,230,78,font=18)
        self.boxes.add(key+'-label')
        self.actors[key]=label
        return key

    def provider(self,key,row):return self.person(key,PROVIDERS[key],row,right=True)

    def association(self,actor,*goals):
        for goal in goals:self.rel(actor,goal,'association',reason='Tác nhân tham gia mục tiêu này.')

    def rel(self,a,b,kind,condition='',point='',reason='',refs=()):
        assert kind in ['association','include','extend','generalization']
        assert a!=b
        if kind=='extend':
            assert condition and point and reason,(self.key,a,b)
            self.goals[b]['extensionPoints'].append(point)
        if kind=='include':assert reason,(self.key,a,b)
        if a in self.actors:
            ax,ay,*_=next(n['rect'] for n in self.nodes if n['id']==a)
            bx,by,*_=next(n['rect'] for n in self.nodes if n['id']==b)
            if b in self.actors:ex,en=(0,.4),(0,.4)
            else:ex,en=((1,.4),(0,.5)) if ax<bx else ((0,.4),(1,.5))
        else:
            ax,ay,aw,ah=next(n['rect'] for n in self.nodes if n['id']==a)
            bx,by,bw,bh=next(n['rect'] for n in self.nodes if n['id']==b)
            if abs(ax-bx)<100:ex,en=((.5,1),(.5,0)) if ay<by else ((.5,0),(.5,1))
            else:ex,en=((1,.5),(0,.5)) if ax<bx else ((0,.5),(1,.5))
        label='«'+kind+'»'+('\n['+condition+']' if condition else '') if kind in ['include','extend'] else ''
        self.links.append((a,b,label,ex,en,'contract' if kind in ['include','extend'] else 'sync'))
        self.relations.append(dict(source=a,target=b,kind=kind,condition=condition,extensionPoint=point,rationale=reason,sources=list(refs)))

    def inc(self,a,b,reason):self.rel(a,b,'include',reason=reason)
    def ext(self,a,b,condition,point,reason):self.rel(a,b,'extend',condition,point,reason)
    def gen(self,a,b):self.rel(a,b,'generalization',reason='Chuyên biệt hóa vai trò hoặc phương thức; không phải thứ tự thực hiện.')

    @staticmethod
    def on_ellipse(port):
        x,y=port
        if x in (0,1):x=.5+(1 if x else -1)*.5*math.sqrt(max(0,1-(2*y-1)**2))
        elif y in (0,1):y=.5+(1 if y else -1)*.5*math.sqrt(max(0,1-(2*x-1)**2))
        return x,y

    def finish(self):
        readable_finish(self)
        self.position_labels()
        bottom=self.height+20
        self.text('uml-note','Nét liền: tham gia. Tam giác rỗng: kế thừa/chuyên biệt. «include»: hành vi bắt buộc. «extend»: hành vi bổ sung theo điều kiện trong ngoặc vuông.\nPhiên và quyền hợp lệ là tiền điều kiện của nghiệp vụ được bảo vệ; không bắt đăng nhập lại trong từng chức năng.',200,bottom,self.width-400,90,font=18,align='left')
        self.height+=135
        return self

    def position_labels(self):
        bodies=[n['rect'] for n in self.nodes if n['id'] in self.boxes]
        for edge in sorted(self.edges,key=lambda e:len(e.get('caption','')),reverse=True):
            if not edge.get('caption'):continue
            label=wrapped(edge['caption'],225,17)
            width=245;height=max(28,len(label.splitlines())*22+8)
            path=self.path(edge);segs=segments(path);length=sum(math.dist(a,b) for a,b in segs)
            candidates=[];offset=0
            for a,b in segs:
                size=math.dist(a,b);horizontal=abs(b[0]-a[0])>=abs(b[1]-a[1])
                for fraction in [.5,.3,.7,.15,.85]:
                    px=a[0]+fraction*(b[0]-a[0]);py=a[1]+fraction*(b[1]-a[1])
                    for side in [-1,1]:
                        for extra in [0,65,130,195]:
                            distance=(height/2+6 if horizontal else width/2+8)+extra
                            cx,cy=(px,py+side*distance) if horizontal else (px+side*distance,py)
                            rect=(cx-width/2,cy-height/2,width,height)
                            if rect[0]<15 or rect[1]<15 or cx+width/2>self.width-15 or cy+height/2>self.height-15:continue
                            if any(rect_overlap(rect,other,4) for other in bodies+list(self.label_rects.values())):continue
                            crossing=sum(hits_box(c,d,rect) for other in self.edges if other!=edge for c,d in segments(self.path(other)))
                            score=crossing*10000+abs(.5-(offset+fraction*size)/length)*100+(0 if horizontal else 30)+extra*.4
                            candidates.append((score,rect,(offset+fraction*size)/length,side,horizontal,distance))
                offset+=size
            assert candidates,(self.key,edge['id'],'no clear relation label')
            score,rect,fraction,side,horizontal,distance=min(candidates,key=lambda v:v[0])
            self.label_rects[edge['id']]=rect
            edge['label']=label;edge['label_position']=fraction;edge['label_offset']=(0,side*distance) if horizontal else (side*distance,0)
            edge['label_crossings']=int(score//10000)

    def model(self):
        model=super().model();root=model.find('root');cells={c.get('id'):c for c in root}
        for key,info in self.goals.items():
            cells[key].set('useCaseSources',';'.join(info['sources']))
            if info['extensionPoints']:cells[key].set('extensionPoints',';'.join(sorted(set(info['extensionPoints']))))
        for edge in self.edges:
            c=cells[edge['id']];r=edge['relationship'];c.set('umlRelation',r['kind']);c.set('rationale',r['rationale'])
            if r['kind']=='generalization':c.set('style',c.get('style').replace('endFill=1;','endFill=0;').replace('endSize=9;','endSize=17;'))
            if r['kind'] in ['include','extend']:
                c.attrib.pop('value',None)
                c.set('condition',r['condition']);c.set('extensionPoint',r['extensionPoint'])
                label=ET.SubElement(root,'mxCell',id=edge['id']+'-uml-label',value=edge['label'],vertex='1',connectable='0',parent=edge['id'],
                    style='edgeLabel;html=0;whiteSpace=wrap;align=center;verticalAlign=middle;fontFamily=Arial;fontSize=17;fontColor=#0f172a;labelBackgroundColor=#ffffff;fillColor=#ffffff;strokeColor=none;spacing=3;')
                g=ET.SubElement(label,'mxGeometry',x=str(2*edge['label_position']-1),y='0',relative='1',width=str(self.label_rects[edge['id']][2]),height=str(self.label_rects[edge['id']][3]),attrib={'as':'geometry'})
                ET.SubElement(g,'mxPoint',x=str(edge['label_offset'][0]),y=str(edge['label_offset'][1]),attrib={'as':'offset'})
        return model

    @staticmethod
    def marker(root,tip,near,kind):
        if kind!='generalization':return Diagram.marker(root,tip,near,kind)
        dx,dy=tip[0]-near[0],tip[1]-near[1];length=math.hypot(dx,dy)
        if length<.01:return
        ux,uy=dx/length,dy/length
        pts=[tip,(tip[0]-17*ux-7*uy,tip[1]-17*uy+7*ux),(tip[0]-17*ux+7*uy,tip[1]-17*uy-7*ux)]
        ET.SubElement(root,'polygon',points=' '.join(f'{x},{y}' for x,y in pts),fill='white',stroke='#475569',attrib={'stroke-width':'1.5'})

def rect_overlap(a,b,pad=0):
    x,y,w,h=a;xx,yy,ww,hh=b
    return min(x+w,xx+ww)+pad>max(x,xx) and min(y+h,yy+hh)+pad>max(y,yy)

def define(p,specs,refs):
    for key,label,col,row in specs:p.goal(key,label,col,row,refs,secondary=col>0)
    return p

def main_overview():
    refs=source('SecurityConfig.java','AuthService.java','OrderCheckoutService.java','CatalogAdminService.java','RecommendationServingService.java','OrderReturnService.java','UserService.java')
    p=Page('01-overall','Use Case tổng quát',rows=11,columns=4,overview=True)
    specs=[
      ('register','Đăng ký tài khoản',0,0),('login','Đăng nhập',0,1),('browse','Tra cứu sản phẩm',0,2),('cart','Quản lý giỏ hàng',0,3),('recommend','Xem sản phẩm gợi ý',0,4),
      ('profile','Quản lý hồ sơ cá nhân',0,5),('address','Quản lý địa chỉ nhận hàng',0,6),('wish','Quản lý yêu thích',0,7),('track','Theo dõi đơn hàng',0,8),('cancel','Hủy đơn hàng',0,9),('return','Yêu cầu trả hàng',0,10),('review','Đánh giá sản phẩm đã mua',1,10),('logout','Đăng xuất',1,9),
      ('mail-request','Yêu cầu gửi email tài khoản',1,0),('google-login','Đăng nhập bằng Google',1,1),('detail','Xem chi tiết sản phẩm',1,2),('buy','Đặt hàng',1,6),('online','Thanh toán ZaloPay',1,7),('coupon','Áp dụng mã giảm giá',1,8),('personal','Cá nhân hóa danh sách gợi ý',1,4),
      ('images','Quản lý ảnh sản phẩm',2,0),('stock-guard','Kiểm tra lượng hàng đã giữ',2,2),('transition','Kiểm tra chuyển trạng thái',2,4),('return-guard','Kiểm tra yêu cầu trả hàng',2,5),('checkout-guard','Kiểm tra giỏ và tính tổng tiền',2,6),('compute','Tính lại gợi ý khách hàng',2,7),('csv','Xuất báo cáo CSV',2,8),('payment-result','Xác minh kết quả thanh toán',2,9),
      ('products','Quản lý sản phẩm và biến thể',3,0),('refs','Quản lý danh mục / thương hiệu / nhãn',3,1),('stock','Điều chỉnh tồn kho',3,2),('coupons','Quản lý mã giảm giá',3,3),('orders','Xử lý trạng thái đơn hàng',3,4),('returns','Xét duyệt yêu cầu trả hàng',3,5),('users','Quản lý người dùng',3,6),('reviews','Kiểm duyệt đánh giá',3,7),('reports','Xem báo cáo và thống kê',3,8),('notifications','Theo dõi thông báo công việc',3,9),('metrics','Xem hiệu quả gợi ý',3,10)]
    define(p,specs,refs)
    p.person('guest','Khách truy cập\n(Guest)',2)
    p.person('customer','Khách hàng\n(Customer)',7)
    p.person('admin','Quản trị viên\n(Admin)',5,right=True)
    for key,row in [('google',1),('email',-.15),('cloud',2.5),('zalopay',9)]:p.provider(key,row)
    p.association('guest','register','login','browse','cart','recommend')
    p.association('customer','profile','address','wish','buy','track','logout')
    p.gen('customer','guest')
    p.association('admin','login','products','refs','stock','coupons','orders','returns','users','reviews','reports','compute','notifications','metrics')
    p.association('google','google-login');p.association('email','mail-request');p.association('cloud','images');p.association('zalopay','online','payment-result')
    p.inc('register','mail-request','Luồng đăng ký hợp lệ tạo yêu cầu gửi thư xác minh; không khẳng định thư đã phát thành công.')
    p.gen('google-login','login')
    p.ext('detail','browse','chọn sản phẩm','Mở sản phẩm từ kết quả tra cứu','Bổ sung việc xem chi tiết trong lúc khám phá danh mục.')
    p.ext('personal','recommend','đã đăng nhập, có pool cá nhân','Điều chỉnh danh sách theo người dùng','Danh sách nền vẫn phục vụ được khi không có hồ sơ.')
    p.ext('images','products','chọn chỉnh sửa ảnh','Biên tập ảnh sản phẩm','Quản lý sản phẩm không bắt buộc thay ảnh trong mọi lần sử dụng.')
    p.inc('stock','stock-guard','Mọi thay đổi lượng hàng phải bảo toàn lượng đang giữ.')
    p.inc('orders','transition','Mọi lệnh đổi trạng thái phải kiểm tra trạng thái kỳ vọng và chuyển hợp lệ.')
    p.inc('returns','return-guard','Quyết định yêu cầu trả phải kiểm tra trạng thái và phiên bản hiện hành.')
    p.inc('buy','checkout-guard','Mọi lần đặt hàng phải kiểm tra dữ liệu có thẩm quyền và tính lại tổng tiền.')
    p.ext('online','buy','chọn ZaloPay','Khởi tạo phương thức thanh toán','COD hoàn tất đặt đơn mà không cần gọi cổng ZaloPay.')
    p.ext('coupon','buy','nhập mã giảm giá','Tính ưu đãi của đơn','Đặt hàng không yêu cầu luôn có mã giảm giá.')
    p.ext('csv','reports','chọn xuất CSV','Xuất dữ liệu đang xem','Đọc báo cáo vẫn hoàn chỉnh khi không xuất tệp.')
    for a,condition in [('cancel','chọn hủy và đủ điều kiện'),('return','chọn trả và đủ điều kiện'),('review','chọn đánh giá và đủ điều kiện')]:p.ext(a,'track',condition,'Tác vụ sau mua trên đơn','Theo dõi đơn không bắt buộc hủy, trả hoặc đánh giá; mỗi tác vụ có điều kiện riêng.')
    return p

def customer_page():
    refs=source('UserController.java','OrderController.java','OrderReturnController.java','ReviewController.java','CartController.java','WishlistController.java')
    p=Page('01a-customer-subsystem','Phân hệ Customer',rows=8)
    define(p,[('profile','Xem hồ sơ cá nhân',0,0),('addresses','Xem địa chỉ nhận hàng',0,1),('wish','Xem sản phẩm yêu thích',0,2),('place','Đặt hàng',0,3),('orders','Xem danh sách đơn hàng',0,5),('review','Đánh giá sản phẩm đã mua',0,7),
      ('update','Cập nhật hồ sơ',1,0),('address-edit','Thêm / sửa / xóa địa chỉ',1,1),('wish-edit','Lưu / bỏ sản phẩm yêu thích',1,2),('checkout','Kiểm tra giỏ và giữ hàng',1,3),('coupon','Áp dụng mã giảm giá',2,3),('online','Thanh toán ZaloPay',2,4),('detail','Xem chi tiết đơn hàng',1,5),('cancel','Hủy đơn hàng',2,5),('return','Yêu cầu trả hàng',2,6),('purchase-check','Kiểm tra điều kiện đã mua',1,7)],refs)
    p.person('customer','Khách hàng\n(Customer)',3);p.association('customer','profile','addresses','wish','place','orders','review')
    for a,b,c,ep in [('update','profile','chọn cập nhật','Chỉnh sửa hồ sơ'),('address-edit','addresses','chọn quản lý địa chỉ','Thay đổi sổ địa chỉ'),('wish-edit','wish','chọn lưu hoặc bỏ','Thay đổi danh sách yêu thích'),('coupon','place','nhập mã giảm giá','Tính ưu đãi'),('online','place','chọn ZaloPay','Khởi tạo thanh toán'),('detail','orders','chọn một đơn','Mở chi tiết đơn'),('cancel','detail','chọn hủy và đủ điều kiện','Thao tác trên đơn'),('return','detail','chọn trả và đủ điều kiện','Thao tác trên đơn')]:p.ext(a,b,c,ep,'Hành vi bổ sung theo lựa chọn; mục tiêu cơ sở vẫn có ý nghĩa khi không thực hiện nhánh này.')
    p.inc('place','checkout','Đặt đơn luôn kiểm tra dữ liệu hiện hành và giữ hàng hợp lệ.');p.inc('review','purchase-check','Đánh giá phải thỏa điều kiện mua và quy tắc chống trùng.')
    p.provider('zalopay',4);p.association('zalopay','online')
    return p

def admin_page():
    refs=source('AdminCatalogController.java','AdminCouponController.java','AdminOrderController.java','AdminReturnController.java','AdminUserController.java','AdminReviewController.java','RecommendationAdminController.java')
    p=Page('01b-admin-subsystem','Phân hệ Admin',rows=8)
    define(p,[('catalog','Quản lý sản phẩm / tham chiếu',0,0),('stock','Điều chỉnh tồn kho',0,1),('coupon','Quản lý mã giảm giá',0,2),('orders','Cập nhật trạng thái đơn hàng',0,3),('returns','Xem hồ sơ trả hàng',0,4),('users','Xem thông tin người dùng',0,5),('reviews','Xem đánh giá chờ duyệt',0,6),('reports','Xem báo cáo kinh doanh',0,7),
      ('images','Quản lý ảnh sản phẩm',1,0),('reserved','Kiểm tra lượng đã giữ',1,1),('transitions','Kiểm tra chuyển trạng thái',1,3),('approve-return','Chấp nhận trả hàng',1,4),('reject-return','Từ chối trả hàng',2,4),('ban','Khóa / mở khóa tài khoản',1,5),('moderate','Phê duyệt / từ chối đánh giá',1,6),('csv','Xuất báo cáo CSV',1,7),('rec-metrics','Xem hiệu quả gợi ý',2,6),('recompute','Yêu cầu tính lại gợi ý',2,7)],refs)
    p.person('admin','Quản trị viên\n(Admin)',3);p.association('admin','catalog','stock','coupon','orders','returns','users','reviews','reports','rec-metrics','recompute')
    p.provider('cloud',0);p.association('cloud','images')
    p.inc('stock','reserved','Không giảm tồn dưới lượng đã giữ.');p.inc('orders','transitions','Trạng thái mới phải được phép từ trạng thái kỳ vọng.')
    for a,b,c,ep in [('images','catalog','chọn chỉnh sửa ảnh','Biên tập ảnh'),('approve-return','returns','chọn chấp nhận, hồ sơ hợp lệ','Quyết định hồ sơ trả'),('reject-return','returns','chọn từ chối, hồ sơ hợp lệ','Quyết định hồ sơ trả'),('ban','users','chọn thay đổi trạng thái','Quản lý trạng thái tài khoản'),('moderate','reviews','chọn đánh giá hợp lệ','Ra quyết định kiểm duyệt'),('csv','reports','chọn xuất CSV','Xuất kết quả báo cáo')]:p.ext(a,b,c,ep,'Thao tác được chọn khi xem đối tượng; không bắt thực hiện mọi quyết định trong một lần xem.')
    return p

def public_page():
    refs=source('CatalogController.java','RecommendationController.java','RecentlyViewedController.java')
    p=Page('02-public','Tra cứu và khám phá sản phẩm',rows=5)
    define(p,[('browse','Xem danh sách sản phẩm',0,0),('detail','Xem chi tiết sản phẩm',0,2),('history','Xem sản phẩm đã xem',0,4),('search','Tìm kiếm / lọc / sắp xếp',1,0),('ratings','Xem đánh giá sản phẩm',1,2),('variant','Chọn màu / kích cỡ / số lượng',1,3),('recommend','Xem gợi ý liên quan',2,2)],refs)
    p.person('guest','Khách truy cập\n(Guest)',1);p.person('customer','Khách hàng\n(Customer)',3.5);p.gen('customer','guest')
    p.association('guest','browse','detail','history')
    for a,b,c,ep in [('search','browse','nhập tiêu chí tra cứu','Thu hẹp danh sách'),('detail','browse','chọn sản phẩm','Mở thông tin sản phẩm'),('ratings','detail','chọn xem đánh giá','Khám phá thông tin bổ sung'),('variant','detail','chọn biến thể','Chọn lựa chọn mua'),('recommend','detail','có sản phẩm gợi ý','Khám phá lựa chọn liên quan')]:p.ext(a,b,c,ep,'Bổ sung hành vi khám phá theo lựa chọn hoặc dữ liệu hiện có.')
    return p

def auth_page():
    refs=source('AuthService.java','AuthController.java','GoogleIdentityVerifier.java','BrevoEmailService.java','EmailConsumer.java')
    p=Page('03-authentication','Đăng ký, đăng nhập và khôi phục tài khoản',rows=8)
    define(p,[('register','Đăng ký tài khoản',0,0),('verify','Xác minh email',0,1),('resend','Yêu cầu gửi lại thư xác minh',0,2),('login','Đăng nhập',0,3),('forgot','Yêu cầu khôi phục mật khẩu',0,6),('reset','Đặt lại mật khẩu',0,7),
      ('unique','Kiểm tra dữ liệu và trùng tài khoản',1,0),('verification-email','Yêu cầu gửi thư xác minh',2,0),('verify-token','Kiểm tra mã xác minh',1,1),('resend-check','Kiểm tra điều kiện gửi lại',1,2),('password-check','Xác minh thông tin mật khẩu',2,2),('password','Đăng nhập bằng mật khẩu',1,3),('google-login','Đăng nhập bằng Google',1,4),('session','Thiết lập phiên đăng nhập',1,5),('account-check','Kiểm tra tài khoản được phép đăng nhập',2,3),('google-check','Xác minh danh tính Google',2,4),('merge','Hợp nhất giỏ và hành vi Guest',2,5),('reset-email','Yêu cầu gửi thư khôi phục',1,6),('reset-token','Kiểm tra mã đặt lại mật khẩu',1,7)],refs)
    p.person('guest','Khách chưa đăng nhập\n(Guest)',3);p.association('guest','register','verify','resend','login','forgot','reset')
    p.provider('email',.5);p.provider('google',4);p.association('email','verification-email','reset-email');p.association('google','google-check')
    p.inc('register','unique','Kiểm tra bắt buộc trước khi tạo tài khoản.');p.inc('register','verification-email','Luồng đăng ký hợp lệ yêu cầu gửi xác minh, không tự đăng nhập.');p.inc('verify','verify-token','Kiểm tra mã và hạn dùng trước khi xác minh.');p.inc('resend','resend-check','Chặn gửi lại không đủ điều kiện.');p.inc('resend','verification-email','Luồng gửi lại được chấp nhận tạo yêu cầu thư mới.')
    p.gen('password','login');p.gen('google-login','login');p.inc('password','account-check','Sau kiểm tra mật khẩu còn kiểm tra trạng thái và email theo chính sách.');p.inc('google-login','google-check','Phải xác minh token do Google cấp.');p.inc('google-login','account-check','Google hợp lệ không bỏ kiểm tra tài khoản nội bộ.')
    p.inc('password','password-check','Phương thức mật khẩu phải đối chiếu thông tin với giá trị băm.');p.inc('login','session','Luồng đăng nhập thành công thiết lập phiên và cấp thông tin truy cập theo chính sách.')
    p.ext('merge','login','có dữ liệu Guest','Sau xác thực thành công','Hợp nhất cố gắng tối đa; lỗi hợp nhất không phủ định phiên đăng nhập đã được cấp.')
    p.ext('reset-email','forgot','tài khoản đủ điều kiện','Xử lý địa chỉ khôi phục','Phản hồi chung không yêu cầu gửi email cho địa chỉ không tồn tại.')
    p.inc('reset','reset-token','Mã phải hợp lệ trước khi đổi mật khẩu.')
    return p

def account_page():
    refs=source('UserService.java','UserAvatarStorageService.java','AuthService.java')
    p=Page('04-account','Hồ sơ, địa chỉ và bảo mật tài khoản',rows=7)
    define(p,[('view','Xem hồ sơ cá nhân',0,0),('addresses','Xem địa chỉ nhận hàng',0,3),('password','Đổi mật khẩu',0,5),('logout','Đăng xuất',0,6),('edit','Cập nhật hồ sơ',1,0),('avatar','Đổi ảnh đại diện',1,1),('remove-avatar','Xóa ảnh đại diện',2,1),('upload','Lưu ảnh lên dịch vụ ảnh',2,0),('add-address','Thêm địa chỉ',1,3),('edit-address','Sửa địa chỉ',1,4),('remove-address','Xóa địa chỉ',2,4),('ownership','Kiểm tra địa chỉ thuộc tài khoản',2,3),('old-password','Kiểm tra mật khẩu hiện tại',1,5),('revoke','Thu hồi refresh token',1,6)],refs)
    p.person('customer','Khách hàng\n(Customer)',2);p.person('admin','Quản trị viên\n(Admin)',5.3);p.provider('cloud',.5)
    for a in ['customer','admin']:p.association(a,'view','addresses','password','logout')
    p.association('cloud','upload','remove-avatar')
    for a,b,c,ep in [('edit','view','chọn chỉnh sửa','Chỉnh sửa thông tin'),('avatar','view','chọn ảnh mới','Quản lý ảnh đại diện'),('remove-avatar','view','có ảnh và chọn xóa','Quản lý ảnh đại diện'),('add-address','addresses','chọn thêm','Quản lý sổ địa chỉ'),('edit-address','addresses','chọn sửa địa chỉ','Quản lý sổ địa chỉ'),('remove-address','addresses','chọn xóa địa chỉ','Quản lý sổ địa chỉ')]:p.ext(a,b,c,ep,'Người dùng lựa chọn tác vụ bổ sung trong quá trình quản lý thông tin cá nhân.')
    p.inc('avatar','upload','Đổi ảnh qua tệp tải lên phải lưu ảnh hợp lệ.');p.inc('edit-address','ownership','Không sửa địa chỉ tài khoản khác.');p.inc('remove-address','ownership','Không xóa địa chỉ tài khoản khác.');p.inc('password','old-password','Đổi mật khẩu chủ động cần xác minh mật khẩu hiện tại.');p.inc('logout','revoke','Đăng xuất thu hồi phiên làm mới; không khẳng định mọi access JWT bị vô hiệu ngay.')
    return p

def cart_page():
    refs=source('CartService.java','CartController.java','WishlistService.java')
    p=Page('05-cart-wishlist','Giỏ hàng và sản phẩm yêu thích',rows=7)
    define(p,[('view','Xem giỏ hàng',0,0),('wish','Xem danh sách yêu thích',0,4),('add','Thêm sản phẩm vào giỏ',1,0),('quantity','Đổi số lượng trong giỏ',1,1),('remove','Xóa sản phẩm khỏi giỏ',1,2),('variant','Kiểm tra biến thể và số lượng',2,0),('wish-add','Lưu sản phẩm yêu thích',1,4),('wish-remove','Bỏ sản phẩm yêu thích',1,5),('wish-check','Kiểm tra sản phẩm được phép lưu',2,4),('rec','Xem gợi ý theo giỏ hàng',0,2),('exclusion','Loại sản phẩm đang có trong giỏ',2,2)],refs)
    p.person('guest','Khách truy cập\n(Guest)',0);p.person('customer','Khách hàng\n(Customer)',4);p.gen('customer','guest');p.association('guest','view','add','rec');p.association('customer','wish','wish-add')
    p.ext('quantity','view','chọn đổi số lượng','Chỉnh sửa mục giỏ','Xem giỏ vẫn hoàn chỉnh khi không thay đổi số lượng.');p.ext('remove','view','chọn xóa sản phẩm','Chỉnh sửa mục giỏ','Xóa là lựa chọn khi quản lý giỏ, không phải bước bắt buộc.');p.inc('add','variant','Thêm giỏ phải đúng biến thể và số lượng hợp lệ; chưa giữ kho.');p.inc('quantity','variant','Thay đổi số lượng phải được kiểm tra.');p.ext('wish-remove','wish','chọn bỏ sản phẩm','Quản lý yêu thích','Xem danh sách không bắt buộc bỏ sản phẩm.');p.inc('wish-add','wish-check','Chỉ lưu sản phẩm hợp lệ theo quy tắc dịch vụ.');p.inc('rec','exclusion','Gợi ý theo giỏ không đưa lại sản phẩm thuộc tập giỏ đầy đủ.')
    return p

def checkout_page():
    refs=source('OrderCheckoutService.java','OrderCheckoutTransaction.java','ZaloPay*Controller.java','PaymentService.java')
    p=Page('06-checkout','Đặt hàng và thanh toán',rows=8)
    define(p,[('place','Đặt hàng',0,1),('cod','Đặt hàng COD',0,0),('online','Đặt hàng ZaloPay',0,3),('result','Xem kết quả thanh toán',0,6),('resume','Tiếp tục thanh toán đơn chờ',0,7),('cart-check','Kiểm tra giỏ và địa chỉ nhận',1,0),('totals','Tính giá và tổng tiền phía máy chủ',1,1),('reserve','Giữ số lượng hàng cho đơn',1,2),('snapshot','Tạo đơn và lưu bản chụp',1,3),('coupon','Áp dụng mã giảm giá',2,0),('coupon-check','Kiểm tra và ghi nhận lượt dùng mã',2,1),('start-payment','Cấp liên kết thanh toán ZaloPay',2,3),('verify','Xác minh dữ liệu thanh toán',1,6),('resume-check','Kiểm tra đơn còn được thanh toán',1,7),('callback','Tiếp nhận kết quả từ ZaloPay',2,6)],refs)
    p.person('customer','Khách hàng\n(Customer)',2);p.provider('zalopay',5)
    p.association('customer','place','cod','online','result','resume');p.association('zalopay','start-payment','verify','callback')
    p.gen('cod','place');p.gen('online','place')
    for b,why in [('cart-check','Luôn đọc giỏ của principal và địa chỉ thuộc tài khoản.'),('totals','Không tin giá hoặc tổng tiền từ trình duyệt.'),('reserve','Luồng đặt đơn thành công luôn giữ lượng hàng đủ điều kiện.'),('snapshot','Luôn ghi nhận thông tin đơn và dòng hàng tại thời điểm mua.')]:p.inc('place',b,why)
    p.ext('coupon','place','có mã giảm giá','Tính ưu đãi trước khi lưu đơn','Đơn không dùng mã vẫn hoàn tất.');p.inc('coupon','coupon-check','Có mã phải kiểm tra điều kiện và giới hạn sử dụng.');p.inc('online','start-payment','Đặt đơn theo phương thức này cần tạo phiên thanh toán với nhà cung cấp.');p.inc('result','verify','Kết quả trình duyệt phải được xác minh/đối chiếu.');p.inc('callback','verify','Phải kiểm tra chữ ký và đối chiếu trạng thái; không tin payload tùy ý.');p.inc('resume','resume-check','Chỉ tiếp tục đơn chờ thuộc tài khoản và còn hợp lệ.');p.inc('resume','start-payment','Luồng tiếp tục hợp lệ nhận thông tin thanh toán theo quy tắc cổng.')
    return p

def after_sale_page():
    refs=source('OrderService.java','OrderReturnService.java','ReviewService.java')
    p=Page('07-order-after-sale','Theo dõi đơn hàng và sau mua',rows=7)
    define(p,[('list','Xem đơn hàng của tôi',0,0),('detail','Xem chi tiết đơn hàng',0,2),('history','Xem lịch sử xử lý đơn',1,2),('cancel','Hủy đơn hàng',1,3),('return','Yêu cầu trả hàng',1,4),('review','Đánh giá sản phẩm',1,6),('ownership','Kiểm tra quyền sở hữu đơn',2,0),('cancel-guard','Kiểm tra điều kiện hủy',2,3),('release','Giải phóng lượng hàng đã giữ',2,2),('return-guard','Kiểm tra thời hạn và điều kiện trả',2,4),('bought','Kiểm tra điều kiện đánh giá đã mua',2,6)],refs)
    p.person('customer','Khách hàng\n(Customer)',2);p.association('customer','list','detail','review')
    p.ext('detail','list','chọn một đơn','Mở chi tiết đơn','Danh sách vẫn có ý nghĩa khi không chọn đơn.');p.ext('history','detail','chọn xem lịch sử','Tra cứu xử lý đơn','Lịch sử là phần xem bổ sung.');p.ext('cancel','detail','chọn hủy đơn','Thực hiện tác vụ sau mua','Hủy phải qua kiểm tra nghiệp vụ, không tự được phép vì đang xem đơn.');p.ext('return','detail','chọn yêu cầu trả','Thực hiện tác vụ sau mua','Yêu cầu trả là mục tiêu có điều kiện, không bắt buộc khi theo dõi đơn.')
    for a in ['detail','cancel','return']:p.inc(a,'ownership','Các tác vụ chỉ truy cập đơn của principal.')
    p.inc('cancel','cancel-guard','Chỉ cho phép trạng thái đủ điều kiện.');p.inc('cancel','release','Luồng hủy hợp lệ giải phóng phần hàng đang giữ theo giao dịch.');p.inc('return','return-guard','Phải thỏa trạng thái, thời hạn và không xung đột yêu cầu.');p.inc('review','bought','Đánh giá cần chứng cứ giao dịch đủ điều kiện và chống trùng.')
    return p

def catalog_page():
    refs=source('CatalogAdminService.java','ProductImageService.java')
    p=Page('08-admin-catalog','Quản trị sản phẩm, biến thể và ảnh',rows=8)
    define(p,[('list','Tra cứu sản phẩm quản trị',0,0),('create','Thêm sản phẩm',0,2),('edit','Cập nhật sản phẩm',0,3),('variant','Thêm / sửa biến thể sản phẩm',0,4),('images','Quản lý ảnh sản phẩm',0,6),('refs','Quản lý danh mục / thương hiệu / nhãn',0,7),('detail','Xem chi tiết sản phẩm quản trị',1,0),('publish','Mở bán / ẩn sản phẩm',1,1),('retire','Ngừng hẳn sản phẩm',2,1),('validation','Kiểm tra dữ liệu và tham chiếu',1,2),('sku','Kiểm tra SKU và dữ liệu biến thể',1,4),('retire-variant','Ngừng bán biến thể',2,4),('upload','Tải ảnh sản phẩm lên dịch vụ ảnh',1,6),('delete-image','Xóa ảnh sản phẩm',2,6)],refs)
    p.person('admin','Quản trị viên\n(Admin)',3);p.provider('cloud',6);p.association('admin','list','create','edit','variant','images','refs');p.association('cloud','upload','delete-image')
    for a,b,c,ep in [('detail','list','chọn sản phẩm','Mở chi tiết quản trị'),('publish','detail','chọn đổi trạng thái bán','Quản lý trạng thái bán'),('retire','detail','chọn ngừng hẳn','Quản lý trạng thái bán'),('retire-variant','detail','chọn ngừng biến thể','Quản lý lựa chọn bán'),('upload','images','chọn tải ảnh','Biên tập bộ ảnh'),('delete-image','images','chọn xóa ảnh','Biên tập bộ ảnh')]:p.ext(a,b,c,ep,'Là một lựa chọn nghiệp vụ; không bắt thực hiện mọi thao tác trong một lần quản lý.')
    p.inc('create','validation','Sản phẩm phải dùng dữ liệu và tham chiếu hợp lệ.');p.inc('edit','validation','Mọi lần cập nhật phải giữ điều kiện dữ liệu.');p.inc('variant','sku','Các thao tác ghi biến thể phải giữ SKU/thuộc tính hợp lệ.')
    return p

def stock_coupon_page():
    refs=source('InventoryService.java','PromotionService.java')
    p=Page('09-admin-stock-coupon','Tồn kho và mã giảm giá',rows=7)
    define(p,[('stock','Tra cứu tồn kho',0,0),('coupons','Tra cứu mã giảm giá',0,3),('create','Tạo mã giảm giá',0,6),('adjust','Điều chỉnh lượng hàng / ngưỡng cảnh báo',1,0),('reserved','Kiểm tra lượng hàng đã giữ',2,0),('detail','Xem chi tiết mã và lượt sử dụng',1,3),('edit','Sửa mã giảm giá',1,4),('delete','Xóa mã giảm giá',2,4),('validation','Kiểm tra mã, thời hạn và hạn mức',2,6),('active','Bật / tắt mã giảm giá',1,5)],refs)
    p.person('admin','Quản trị viên\n(Admin)',2);p.association('admin','stock','coupons','create')
    for a,b,c,ep in [('adjust','stock','chọn cập nhật tồn','Điều chỉnh tồn kho'),('detail','coupons','chọn một mã','Mở chi tiết mã'),('edit','detail','chọn chỉnh sửa','Quản lý mã giảm giá'),('delete','detail','chọn xóa mã','Quản lý mã giảm giá'),('active','detail','chọn đổi hiệu lực','Quản lý mã giảm giá')]:p.ext(a,b,c,ep,'Hành vi bổ sung có lựa chọn; quy tắc nghiệp vụ vẫn được kiểm tra tại máy chủ.')
    p.inc('adjust','reserved','Lượng hàng không được thấp hơn phần đã giữ.');p.inc('create','validation','Mã mới phải hợp lệ về định dạng, thời gian và hạn mức.');p.inc('edit','validation','Sửa mã không bỏ kiểm tra dữ liệu.')
    return p

def order_return_page():
    refs=source('OrderService.java','OrderReturnService.java','InventoryReturnService.java','PromotionService.java')
    p=Page('10-admin-order-return','Xử lý đơn hàng và quyết định trả hàng',rows=9)
    define(p,[('orders','Tra cứu đơn hàng',0,0),('returns','Tra cứu yêu cầu trả hàng',0,5),('detail','Xem chi tiết và lịch sử đơn',1,0),('confirm','Xác nhận đơn',1,1),('shipping','Cập nhật tiến độ giao',1,2),('delivered','Xác nhận giao thành công',1,3),('cancel','Hủy đơn kèm lý do',1,4),('transition','Kiểm tra trạng thái kỳ vọng / chuyển hợp lệ',2,1),('consume','Tiêu thụ phần hàng đã giữ',2,3),('release','Giải phóng phần hàng đã giữ',2,4),('return-detail','Xem chi tiết hồ sơ trả',1,5),('approve','Chấp nhận trả hàng',1,6),('reject','Từ chối trả hàng',1,8),('version','Kiểm tra trạng thái và phiên bản hồ sơ',2,5),('restock','Hoàn lại hàng theo yêu cầu trả',2,6),('coupon','Khôi phục lượt mã đã dùng',2,7)],refs)
    p.person('admin','Quản trị viên\n(Admin)',3);p.association('admin','orders','returns')
    for a,b,c,ep in [('detail','orders','chọn một đơn','Mở chi tiết đơn'),('confirm','detail','chọn xác nhận đơn','Ra lệnh xử lý đơn'),('shipping','detail','chọn cập nhật giao hàng','Ra lệnh xử lý đơn'),('delivered','detail','xác nhận đã giao','Ra lệnh xử lý đơn'),('cancel','detail','chọn hủy và nhập lý do','Ra lệnh xử lý đơn'),('return-detail','returns','chọn một yêu cầu','Mở hồ sơ trả'),('approve','return-detail','chọn chấp nhận','Ra quyết định trả'),('reject','return-detail','chọn từ chối, có lý do','Ra quyết định trả'),('coupon','approve','đơn có mã cần khôi phục','Khôi phục quyền lợi mã')]:p.ext(a,b,c,ep,'Chỉ thực hiện khi có lựa chọn và điều kiện phù hợp; không phải chuỗi trạng thái bắt buộc trong mỗi lần xem.')
    for a in ['confirm','shipping','delivered','cancel']:p.inc(a,'transition','Phải phát hiện lệnh từ trạng thái cũ hoặc chuyển không hợp lệ.')
    p.inc('delivered','consume','Luồng giao thành công tiêu thụ lượng đã giữ đúng một lần.');p.inc('cancel','release','Hủy đơn giải phóng lượng đang giữ theo quy tắc.');p.inc('approve','version','Chỉ ra quyết định trên hồ sơ hiện hành.');p.inc('reject','version','Từ chối cũng phải phát hiện quyết định cạnh tranh.');p.inc('approve','restock','Chấp nhận trả hoàn lượng đã tiêu thụ theo chứng từ trả; không tự chuyển tiền hoàn.')
    return p

def users_reviews_page():
    refs=source('AdminUserService.java','AdminReviewService.java','AdminNotificationService.java')
    p=Page('11-admin-user-review','Người dùng, kiểm duyệt và thông báo',rows=8)
    define(p,[('users','Tra cứu người dùng',0,0),('reviews','Tra cứu đánh giá',0,3),('notifications','Xem thông báo công việc',0,6),('user-detail','Xem hồ sơ và đơn gần đây',1,0),('ban','Khóa tài khoản',1,1),('unban','Mở khóa tài khoản',2,1),('security','Kiểm tra trạng thái và cập nhật phiên bản bảo mật',2,0),('review-detail','Xem nội dung đánh giá',1,3),('approve','Phê duyệt đánh giá',1,4),('reject','Từ chối đánh giá',2,4),('review-check','Kiểm tra quyết định kiểm duyệt',2,3),('open','Mở đối tượng liên quan thông báo',1,6),('read','Đánh dấu thông báo đã đọc',1,7),('ownership','Kiểm tra thông báo thuộc người nhận',2,7)],refs)
    p.person('admin','Quản trị viên\n(Admin)',3);p.association('admin','users','reviews','notifications')
    for a,b,c,ep in [('user-detail','users','chọn người dùng','Mở hồ sơ người dùng'),('ban','user-detail','chọn khóa và có lý do','Quản lý trạng thái tài khoản'),('unban','user-detail','chọn mở khóa','Quản lý trạng thái tài khoản'),('review-detail','reviews','chọn đánh giá','Mở nội dung đánh giá'),('approve','review-detail','chọn phê duyệt','Ra quyết định kiểm duyệt'),('reject','review-detail','chọn từ chối','Ra quyết định kiểm duyệt'),('open','notifications','chọn thông báo có đích','Đi tới công việc liên quan'),('read','notifications','chọn đánh dấu đã đọc','Cập nhật tình trạng đọc')]:p.ext(a,b,c,ep,'Người dùng chủ động chọn hành vi bổ sung khi xem danh sách/chi tiết.')
    for a in ['ban','unban']:p.inc(a,'security','Mọi thay đổi trạng thái phải giữ quy tắc tài khoản và làm cũ phiên không phù hợp.')
    for a in ['approve','reject']:p.inc(a,'review-check','Quyết định phải hợp lệ với đánh giá hiện tại.')
    p.inc('read','ownership','Không cập nhật thông báo thuộc người nhận khác.')
    return p

def reports_page():
    refs=source('DashboardService.java','RecommendationMetricsService.java','RecommendationPrecomputeCoordinator.java')
    p=Page('12-admin-reports','Báo cáo kinh doanh và quản trị gợi ý',rows=7)
    define(p,[('business','Xem báo cáo kinh doanh',0,0),('metrics','Xem hiệu quả gợi ý',0,3),('user','Xem thông tin gợi ý khách hàng',0,6),('range','Xác định khoảng thời gian và thời điểm chốt',1,0),('csv','Xuất dữ liệu CSV',2,0),('breakdown','Xem phân tích doanh thu / sản phẩm',1,1),('cohort','Tổng hợp hiển thị và nhấp hợp lệ',1,3),('placement','Xem theo vị trí / sản phẩm gợi ý',2,3),('compute','Yêu cầu tính lại gợi ý',1,6),('compute-check','Kiểm tra tài khoản và yêu cầu đang xử lý',2,6)],refs)
    p.person('admin','Quản trị viên\n(Admin)',3);p.association('admin','business','metrics','user','compute')
    p.inc('business','range','Báo cáo cần kỳ thời gian và mốc dữ liệu nhất quán.');p.inc('metrics','cohort','Số đo phải dùng cohort và cặp hiển thị/nhấp hợp lệ.');p.inc('compute','compute-check','Không nhận yêu cầu tính chồng trái quy tắc.')
    for a,b,c,ep in [('csv','business','chọn xuất CSV','Xuất dữ liệu đang xem'),('breakdown','business','chọn phân tích chi tiết','Khám phá số liệu'),('placement','metrics','chọn vị trí hoặc sản phẩm','Phân tích hiệu quả hiển thị'),('compute','user','chọn làm mới gợi ý','Làm mới hồ sơ gợi ý')]:p.ext(a,b,c,ep,'Đọc thông tin không bắt buộc thực hiện thao tác bổ sung.')
    return p

def recommendation_page():
    refs=source('RecommendationServingService.java','CartRecommendationService.java','CandidateScoringService.java','OnlineRanking.java','TelemetryController.java')
    p=Page('13-recommendation','Gợi ý sản phẩm theo người dùng và ngữ cảnh',rows=8)
    define(p,[('home','Xem gợi ý trên trang chủ',0,0),('pdp','Xem gợi ý tại chi tiết sản phẩm',0,2),('cart','Xem gợi ý theo giỏ hàng',0,4),('metrics','Ghi nhận tương tác gợi ý hợp lệ',0,7),('base','Xem danh sách gợi ý sản phẩm',1,2),('eligible','Lọc sản phẩm được bán và có thể mua',1,0),('rank','Xếp hạng theo ngữ cảnh và đa dạng',2,2),('exclusion','Loại sản phẩm trong giỏ đầy đủ',1,4),('personal','Áp dụng hồ sơ cá nhân',2,0),('session','Điều chỉnh theo hành vi phiên',2,3),('fallback','Dùng nguồn phổ biến / dự phòng',2,4),('click','Chọn xem sản phẩm từ gợi ý',1,6),('telemetry-check','Kiểm tra quyền, chữ ký và hiển thị hợp lệ',1,7)],refs)
    p.person('guest','Khách truy cập\n(Guest)',1);p.person('customer','Khách hàng\n(Customer)',6);p.gen('customer','guest');p.association('guest','home','pdp','cart','click');p.association('customer','metrics')
    for a in ['home','pdp','cart']:p.gen(a,'base')
    p.inc('base','eligible','Danh sách không được vượt ràng buộc bán và khả dụng.');p.inc('base','rank','Luồng phục vụ phối hợp ngữ cảnh và lựa chọn danh sách theo vị trí.')
    p.inc('cart','exclusion','Tập loại trừ dùng toàn bộ giỏ, không chỉ phần ngữ cảnh giới hạn.')
    p.ext('personal','base','có pool cá nhân hợp lệ','Chọn nguồn danh sách','Nguồn cá nhân là phần bổ sung; không yêu cầu mọi khách phải có hồ sơ.')
    p.ext('fallback','base','thiếu nguồn cá nhân phù hợp','Chọn nguồn danh sách','Danh sách vẫn phục vụ cho người mới và Guest theo nguồn sẵn có.')
    p.ext('session','rank','có phiên hoặc ngữ cảnh giỏ','Điều chỉnh ý định gần đây','Thiếu ngữ cảnh phù hợp vẫn có thể xếp hạng theo điểm cơ sở.');p.inc('metrics','telemetry-check','Chỉ Customer đủ điều kiện; Admin và Guest không thuộc cohort ghi này.')
    return p

BUILDERS=[main_overview,customer_page,admin_page,public_page,auth_page,account_page,cart_page,checkout_page,after_sale_page,catalog_page,stock_coupon_page,order_return_page,users_reviews_page,reports_page,recommendation_page]

def build():
    QA.mkdir(parents=True,exist_ok=True);OUT.mkdir(exist_ok=True,parents=True)
    before={str(p.relative_to(ROOT)):hashlib.sha256(p.read_bytes()).hexdigest() for p in (ROOT/'docs/diagrams').rglob('*') if p.is_file() and OUT not in p.parents}
    original=OUT/'00-use-cases-v2.drawio'
    backup=QA/'original-usecase-package.zip'
    if not backup.exists():
        with zipfile.ZipFile(backup,'w',zipfile.ZIP_DEFLATED) as z:
            for f in OUT.glob('*'):
                if f.is_file():z.write(f,f.name)
    layout_backup=QA/'before-diagonal-layout.zip'
    if not layout_backup.exists():
        with zipfile.ZipFile(layout_backup,'w',zipfile.ZIP_DEFLATED) as z:
            for f in OUT.glob('*'):
                if f.is_file():z.write(f,f.name)
    with zipfile.ZipFile(backup) as z:
        old=ET.fromstring(z.read('00-use-cases-v2.drawio')) if '00-use-cases-v2.drawio' in z.namelist() else ET.Element('mxfile')
    audit=[]
    for page in old.findall('diagram'):
        cells=page.findall('.//mxCell')
        audit.append(dict(id=page.get('id'),name=page.get('name'),include=sum('«include»' in c.get('value','') for c in cells),extend=sum('«extend»' in c.get('value','') for c in cells)))
    pages=[]
    for fn in BUILDERS:pages.append(fn().finish())
    master=ET.Element('mxfile',host='app.diagrams.net',type='device')
    records=[];relations=[];goals=[]
    for p in pages:
        validate_export(p)
        root=p.xml();ET.indent(root,space='  ');(OUT/(p.key+'.drawio')).write_bytes(ET.tostring(root,encoding='utf-8',xml_declaration=True))
        master.append(root.find('diagram'))
        count=Counter(r['kind'] for r in p.relations)
        records.append(dict(id=p.key,name=p.name,source=p.key+'.drawio',section=p.section,actors=p.actors,goals=len(p.goals),layout=p.routing_stats,**count))
        relations.extend(dict(page=p.key,**r) for r in p.relations)
        goals.extend(dict(page=p.key,id=k,goal=v['label'].replace('\n',' '),sources=';'.join(v['sources']),extensionPoints=';'.join(sorted(set(v['extensionPoints'])))) for k,v in p.goals.items())
    ET.indent(master,space='  ');original.write_bytes(ET.tostring(master,encoding='utf-8',xml_declaration=True))
    (OUT/'catalog.json').write_text(json.dumps(records,ensure_ascii=False,indent=2),encoding='utf-8')
    (OUT/'relationships.json').write_text(json.dumps(relations,ensure_ascii=False,indent=2),encoding='utf-8')
    with (OUT/'use-case-mapping.csv').open('w',encoding='utf-8-sig',newline='') as f:
        writer=csv.DictWriter(f,fieldnames=['page','id','goal','sources','extensionPoints']);writer.writeheader();writer.writerows(goals)
    (QA/'audit-before.json').write_text(json.dumps(audit,ensure_ascii=False,indent=2),encoding='utf-8')
    (QA/'source-evidence.json').write_text(json.dumps(dict(sourceSHA256=SOURCES,protectedSHA256=before),ensure_ascii=False,indent=2),encoding='utf-8')
    assert all(hashlib.sha256((ROOT/key).read_bytes()).hexdigest()==value for key,value in before.items())
    assert set(pages[0].actors)=={'guest','customer','admin','google','email','cloud','zalopay'}
    totals=Counter(r['kind'] for r in relations)
    layout=Counter()
    for p in pages:layout.update({k:v for k,v in p.routing_stats.items() if k!='maximumBends'})
    result=dict(pages=len(pages),actorsInOverview=7,goalOccurrences=len(goals),relationships=dict(totals),layout=dict(layout),maximumBends=max(p.routing_stats['maximumBends'] for p in pages),xml='PASS',umlDirectionAndConditions='PASS',nonIncidentShapeIntersections=0,overlappingEdgePairs=0,relationLabelsOverlappingShapes=0,protectedFiles=len(before),protectedFilesChanged=0,publishedImageExports=0)
    (OUT/'validation.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf-8')
    documentation(records,relations,audit)
    # Internal visual QA only: this is not a public SVG/PNG export package.
    preview(pages)
    print(json.dumps(result,ensure_ascii=False))
    return result

def validate_export(p):
    xml=p.xml();cells={c.get('id'):c for c in xml.findall('.//mxCell')}
    assert len(cells)==len(xml.findall('.//mxCell'))
    frame=next(n['rect'] for n in p.nodes if n['id']=='system');fx,fy,fw,fh=frame
    for n in p.nodes:
        x,y,w,h=n['rect'];assert x>=0 and y>=0 and x+w<=p.width and y+h<=p.height,(p.key,n['id'],'canvas')
        assert n['font']>=16,(p.key,n['id'],'font')
        if n['id'] in p.goals:assert x>=fx and x+w<=fx+fw and y>=fy+60 and y+h<=fy+fh
        if n['id'] in p.actors:assert x+w<fx or x>fx+fw or y+h<fy or y>fy+fh
    bodies=[n for n in p.nodes if n['id'] in p.boxes]
    for i,n in enumerate(bodies):
        assert not any(rect_overlap(n['rect'],other['rect']) for other in bodies[:i]),(p.key,n['id'],'overlapping nodes')
    graph=defaultdict(set)
    for e,r in zip(p.edges,p.relations):
        a,b=r['source'],r['target'];assert a in cells and b in cells
        graph[a].add(b);graph[b].add(a)
        st=cells[e['id']].get('style')
        if r['kind'] in ['include','extend']:assert a in p.goals and b in p.goals and 'dashed=1;' in st and 'endArrow=open;' in st
        if r['kind']=='extend':assert r['condition'] and r['extensionPoint'] in p.goals[b]['extensionPoints']
        if r['kind']=='generalization':assert 'endFill=0;' in st
        if r['kind']=='association':assert (a in p.actors)!=(b in p.actors)
    reached=set(p.actors);todo=list(reached)
    while todo:
        a=todo.pop()
        for b in graph[a]-reached:reached.add(b);todo.append(b)
    assert set(p.goals)<=reached,(p.key,'orphan use cases',set(p.goals)-reached)
    # No include cycles; do not encode the navigation sequence as mandatory behavior.
    includes=defaultdict(list)
    for r in p.relations:
        if r['kind']=='include':includes[r['source']].append(r['target'])
    def walk(k,stack):
        assert k not in stack,(p.key,'include cycle',k)
        for child in includes[k]:walk(child,stack|{k})
    for k in list(includes):walk(k,set())
    for rect in p.label_rects.values():assert not any(rect_overlap(rect,n['rect']) for n in bodies)

def documentation(records,relations,audit):
    lines=['# Use Case HCL Fashion — rà soát 12/11/2026','',
      '[Mở file tổng hợp đã sửa](00-use-cases-v2.drawio). Tệp giữ nguyên đường dẫn, hiện có **15 trang**: tổng quát, hai phân hệ, 11 trang chi tiết đã rà soát và một trang gợi ý sản phẩm bổ sung. Chỉ xuất XML Draw.io; không tạo bộ ảnh mới. Các hình ellipse, actor, đường và nhãn quan hệ đều chỉnh sửa được.','',
      '## Danh mục','', '| Trang | Tệp | include | extend |','|---|---|---:|---:|']
    for p in records:lines.append(f"| {p['name']} | [{p['source']}]({p['source']}) | {p.get('include',0)} | {p.get('extend',0)} |")
    lines+=['','## Bố cục và đường nối','',
      'Các trang dùng bố cục tỏa từ tác nhân: ưu tiên nối thẳng hoặc chéo đến từng Use Case. Các hành vi liên quan được đặt gần nhau; chỉ uốn ngắn khi cần tránh hình. Đường có thể giao nhau nhưng không chạy trùng thành bó hoặc đi xuyên qua một Use Case khác. Nhãn include/extend gắn với đường tương ứng và có thể kéo riêng trong Draw.io. Nội dung nghiệp vụ, điều kiện và chiều quan hệ được giữ nguyên trong lần chỉnh bố cục này.',
      '', '## Ký pháp và phạm vi','',
      '- Actor ngoài ranh giới; Use Case bên trong; association là nét liền không mũi tên. Bảy tác nhân tổng quát gồm Guest, Customer, Admin, Google, ZaloPay, dịch vụ email và dịch vụ lưu trữ ảnh. Không gộp thư/ảnh thành một tác nhân. PostgreSQL, Redis, RabbitMQ và thuật toán nội bộ không phải tác nhân ngoài của bộ Use Case này.',
      '- «include»: mũi tên từ ca cơ sở đến hành vi bắt buộc trong luồng thành công. «extend»: mũi tên từ ca bổ sung về ca cơ sở; luôn ghi điều kiện, lưu extension point trong XML và bảng giải thích. Không nối CRUD bằng include với nghĩa mọi lần quản lý phải thêm/sửa/xóa đủ.',
      '- Customer → Guest: kế thừa các khả năng truy cập công khai. Guest ở đây là vai trò truy cập cơ sở; đăng ký/đăng nhập vẫn có tiền điều kiện chưa có phiên phù hợp. Quan hệ này không phải chuyển trạng thái tài khoản và không buộc Customer đăng ký lại. Không thêm kế thừa Admin → Customer vì cohort telemetry loại Admin; Admin được nối riêng đến các chức năng dùng chung khi cần.',
      '- Đăng nhập bằng mật khẩu/Google và đặt hàng COD/ZaloPay là chuyên biệt hóa. Luồng xác minh email không được include vào đăng ký vì diễn ra sau đó. Không nối mọi nghiệp vụ đến đăng nhập: phiên và quyền hợp lệ là tiền điều kiện.',
      '- Quản trị dùng “ngừng hẳn/ngừng biến thể” theo ngữ nghĩa endpoint thực tế, không gọi là xóa cứng tùy ý. Chấp nhận trả hoàn hàng/lượt mã theo điều kiện, không có Use Case tự động hoàn tiền khi chưa triển khai.',
      '- Yêu cầu email có thể được xử lý bất đồng bộ; include biểu diễn việc tạo yêu cầu trong luồng hợp lệ, không chứng nhận thư đã đến hộp thư. Hợp nhất Guest là nhánh sau xác thực theo khả năng, lỗi nhánh không làm đăng nhập trở thành thất bại.',
      '- Các thao tác mở chi tiết/chỉnh sửa dùng extend theo extension point khi đang xem đối tượng, tương tự Report3. Chúng không mô tả mũi tên điều hướng bắt buộc và vẫn có thể có đường truy cập trực tiếp.',
      '- Trên trang gợi ý, Guest/Customer dùng nguồn phù hợp dữ liệu; ghi telemetry chỉ liên kết Customer, có guard loại Admin. Không có dịch vụ AI ngoài hoặc mô hình học máy được huấn luyện trong bộ này.',
      '', '## Đối chiếu mẫu và nguồn','',
      'Report3_Software Requirement Specification.pdf: mục 1.3.3, trang PDF 13–17 (Figure 6–10); học cách phân hệ, kế thừa và thể hiện hành vi bổ sung. Các đường nét/chiều mũi tên trong mẫu vẫn được đối chiếu với UML trước khi áp dụng; không sao chép chức năng hệ thống quản lý tài liệu.',
      '[Visual Paradigm — UML Use Case Diagram Notations Guide](https://www.visual-paradigm.com/support/documents/vpuserguide/94/2575/84257_usecasediagr.html): khái niệm actor, include, extend và generalization.',
      '[OMG — UML 2.5.1](https://www.omg.org/spec/UML/2.5.1): nguồn tiêu chuẩn. Các cấu trúc nghiệp vụ đối chiếu Java hiện tại, không suy từ sơ đồ cũ.',
      '', '## Tệp đi kèm','',
      '[Rà soát từng trang và giải thích quan hệ](RA-SOAT-USE-CASE.md) · [Tác nhân cho báo cáo](2.1.2-tac-nhan-de-xuat.md) · [Quan hệ có điều kiện/lý do](relationships.json) · [Ánh xạ nguồn](use-case-mapping.csv) · [Kiểm tra](validation.json).',
      '', 'Không sửa Word để tránh ghi đè phần sinh viên đang biên tập. Không thay các bộ ngữ cảnh, phân rã, hoạt động/trình tự, kiến trúc, dữ liệu hoặc giao diện. Thư mục preview cũ và ZIP ngày 09/11 là bản cũ, không đại diện XML vừa sửa; xuất lại trực tiếp từ file tổng hợp hiện tại. Kiểm tra hình học không thay thao tác import/export thật trên web.','']
    (OUT/'README.md').write_text('\n'.join(lines),encoding='utf-8')
    a=['# Rà soát Use Case — 12/11/2026','','Toàn bộ 14 trang cũ được rà soát và dựng lại; bổ sung trang 15 về gợi ý. Bản trước sửa được lưu nội bộ trong backups/usecase-review-20261112/original-usecase-package.zip.','','| Trang cũ | include trước | extend trước | Kết luận |','|---|---:|---:|---|']
    for p in audit:a.append(f"| {p['name']} | {p['include']} | {p['extend']} | Làm lại: cân đối mục tiêu, quan hệ, nguồn và bố cục |")
    a+=['','## Giải thích từng quan hệ','','| Trang | Quan hệ | Điều kiện / điểm mở rộng | Căn cứ nghiệp vụ |','|---|---|---|---|']
    for r in relations:
        if r['kind']=='association':continue
        a.append(f"| {r['page']} | {r['source']} → {r['target']} «{r['kind']}» | {r['condition']} / {r['extensionPoint']} | {r['rationale']} |")
    (OUT/'RA-SOAT-USE-CASE.md').write_text('\n'.join(a)+'\n',encoding='utf-8')
    (OUT/'2.1.2-tac-nhan-de-xuat.md').write_text('''# Nội dung đề xuất cho mục 2.1.2

Hệ thống có ba tác nhân người dùng và bốn tác nhân hỗ trợ bên ngoài. Guest sử dụng các chức năng công khai; Customer có thêm chức năng gắn với tài khoản. Admin thực hiện nghiệp vụ quản trị theo quyền được cấp và có thể sử dụng các chức năng tài khoản/cửa hàng phù hợp. Google hỗ trợ xác minh danh tính đăng nhập, ZaloPay hỗ trợ thanh toán, dịch vụ email tiếp nhận yêu cầu gửi thư và Cloudinary hỗ trợ lưu trữ/xóa ảnh. Guest là vai trò truy cập, không phải role lưu trong cơ sở dữ liệu. Quan hệ kế thừa Customer–Guest thể hiện khả năng dùng chung, không biểu diễn việc đăng nhập chuyển vai trò.

| Tác nhân | Trách nhiệm / tương tác |
|---|---|
| Guest | Tra cứu, xem chi tiết, giỏ cục bộ, lịch sử xem và gợi ý; đăng ký/đăng nhập khi phù hợp |
| Customer | Tài khoản, địa chỉ, yêu thích, giỏ máy chủ, đặt/theo dõi/sau mua, cá nhân hóa và tương tác gợi ý đủ điều kiện |
| Admin | Hàng hóa, kho, mã, đơn/trả, tài khoản, đánh giá, thông báo, báo cáo và quản trị gợi ý |
| Google | Xác minh thông tin đăng nhập Google |
| ZaloPay | Tạo giao dịch, trả kết quả và đối chiếu thanh toán |
| Dịch vụ email | Xác minh tài khoản, khôi phục mật khẩu và thư nghiệp vụ theo luồng được triển khai |
| Dịch vụ lưu trữ ảnh (Cloudinary) | Lưu/xóa ảnh sản phẩm và ảnh đại diện |

Điều chỉnh bảng cũ: tách “Dịch vụ thư/ảnh” thành hai tác nhân. Khi mô tả thừa kế, không nói đăng ký tự tạo phiên Customer. Trong UML, thông điệp bất đồng bộ và thuật toán bên trong không được biến thành tác nhân bên ngoài chỉ để tăng số lượng.
''',encoding='utf-8')

def preview(pages):
    import fitz
    for p in pages:
        for e in p.edges:
            if e['relationship']['kind']=='generalization':e['end_arrow']='generalization'
        svg=p.svg()
        for e in p.edges:
            if e['relationship']['kind']=='generalization':e['end_arrow']='block'
        # Shared renderer does not draw edge-attached captions; add their same geometry for QA.
        ns='{http://www.w3.org/2000/svg}'
        for edge in p.edges:
            if edge['id'] not in p.label_rects:continue
            x,y,w,h=p.label_rects[edge['id']]
            ET.SubElement(svg,'rect',x=str(x),y=str(y),width=str(w),height=str(h),fill='white')
            Diagram.svg_text(svg,edge['label'],(x,y,w,h),17)
        data=ET.tostring(svg,encoding='utf-8')
        (QA/(p.key+'.svg')).write_bytes(data)
        if p.key in ['01-overall','03-authentication','06-checkout','10-admin-order-return','13-recommendation']:
            with fitz.open(stream=data,filetype='svg') as f:f[0].get_pixmap(matrix=fitz.Matrix(.75,.75),alpha=False).save(str(QA/(p.key+'.png')))

if __name__=='__main__':build()

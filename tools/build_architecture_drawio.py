# -*- coding: utf-8 -*-
"""Chapter 2.3: native diagrams.net XML and source-grounded design tables only."""
from pathlib import Path
from xml.etree import ElementTree as E
from collections import defaultdict
import csv
import hashlib
import json
import re
import sys

ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'tools'))
from drawio_lib import Diagram
from build_behavior_drawio import orthogonal,clear_segment

OUT=ROOT/'docs/diagrams/architecture-20261109'
JAVA=ROOT/'backend/src/main/java/com/conglapdev/fashionecommerce'


class Architecture(Diagram):
    def __init__(self,key,name,width,height,section):
        super().__init__(key,name,width,height,section)
        self.boxes=set();self.children={};self.links=[];self.zones=set()

    def zone(self,key,title,x,y,w,h):
        self.group(key,title,x,y,w,h,font=20)
        self.nodes[-1]['style']='dashed=1;dashPattern=6 4;spacingLeft=14;'
        self.zones.add(key)

    def card(self,key,title,detail,x,y,w=330,h=160,primary=False,store=False):
        self.node(key,'',x,y,w,h,'rounded',level=2,style='container=1;collapsible=0;recursiveResize=0;'+('shape=cylinder3;size=14;boundedLbl=1;' if store else ''))
        self.boxes.add(key)
        self.node(key+'-title',title,x+12,y+(20 if store else 8),w-24,54,'text',font=20,bold=True,
                  fill='none' if store else '#bfdbfe' if primary else '#dbeafe',style='rounded=1;arcSize=10;')
        self.text(key+'-detail',detail,x+14,y+72,w-28,h-80,font=17)
        self.children[key+'-title']=key;self.children[key+'-detail']=key
        return key

    def link(self,source,target,label='',exit=(1,.5),entry=(0,.5),mode='sync'):
        self.links.append((source,target,label,exit,entry,mode))

    def finish(self):
        box_lookup={n['id']:n['rect'] for n in self.nodes if n['id'] in self.boxes}
        obstacles=[(x-6,y-6,w+12,h+12) for x,y,w,h in box_lookup.values()]
        def outward(p,port):
            return (p[0]+(-17 if port[0]==0 else 17 if port[0]==1 else 0),p[1]+(-17 if port[1]==0 else 17 if port[1]==1 else 0))
        for i,(a,b,label,ex,en,mode) in enumerate(self.links):
            p=self.point(a,ex);q=self.point(b,en)
            route=orthogonal(outward(p,ex),outward(q,en),obstacles,self.width,self.height)
            self.edge('link-'+str(i),a,b,route,exit=ex,entry=en,dashed=mode in ('async','contract'),end_arrow='open' if mode in ('async','contract') else 'block')
            self.edges[-1]['caption']=label
        # Keep card children together and use the smallest containing architecture boundary.
        for n in self.nodes:
            if n['id'] not in self.boxes:continue
            x,y,w,h=n['rect'];parents=[]
            for z in self.nodes:
                if z['id'] not in self.zones:continue
                zx,zy,zw,zh=z['rect']
                if x>=zx and y>=zy+60 and x+w<=zx+zw and y+h<=zy+zh:parents.append((zw*zh,z['id']))
            if parents:self.children[n['id']]=min(parents)[1]
        issues=[]
        for e in self.edges:
            for key,rect in box_lookup.items():
                if key in (e['source'],e['target']):continue
                x,y,w,h=rect
                for a,b in zip(self.path(e),self.path(e)[1:]):
                    if not clear_segment(a,b,[(x+2,y+2,w-4,h-4)]):issues.append((self.key,e['id'],key))
        assert not issues,issues
        return self

    def model(self):
        model=super().model();model.set('page','0');root=model.find('root')
        cells={c.get('id'):c for c in root.findall('mxCell')};rects={n['id']:n['rect'] for n in self.nodes}
        for child,parent in self.children.items():
            c=cells[child];c.set('parent',parent);g=c.find('mxGeometry');px,py,*_=rects[parent]
            g.set('x',str(float(g.get('x',0))-px));g.set('y',str(float(g.get('y',0))-py))
        for edge in self.edges:
            c=cells[edge['id']]
            if edge.get('caption'):
                c.set('value',edge['caption']);c.set('style',c.get('style')+'fontFamily=Arial;fontSize=16;fontColor=#334155;labelBackgroundColor=#ffffff;spacing=5;')
        # Parent zones/card containers precede their labels in the XML as well as visually.
        nodes=[c for c in list(root) if c.get('vertex')=='1']
        def depth(c):
            p=c.get('parent');n=0
            while p in self.children or p in self.boxes or p in self.zones:
                n+=1;p=cells[p].get('parent')
            return n
        for c in nodes:root.remove(c)
        for c in sorted(nodes,key=depth):root.append(c)
        return model


def overall():
    d=Architecture('231-overall','2.3.1 Kiến trúc tổng thể',1700,1370,'2.3.1')
    d.zone('application','Ứng dụng Spring Boot · một tiến trình',350,300,860,740)
    d.zone('data','Hạ tầng dữ liệu và thông điệp',30,1080,1190,250)
    d.zone('external','Dịch vụ bên ngoài',1270,30,400,1300)
    d.card('people','Người sử dụng','Guest · Customer · Admin',50,90,270,150,True)
    d.card('web','Ứng dụng web','React · giao diện trong trình duyệt',430,90,380,150,True)
    d.card('api','REST API','Spring MVC · Spring Security\nNhận yêu cầu và kiểm soát truy cập',560,380,450,170,True)
    d.card('modules','Module nghiệp vụ','Bán hàng · tài khoản\nGợi ý sản phẩm',390,650,340,170)
    d.card('workers','Bộ xử lý sự kiện','Listener RabbitMQ\nThông báo · email · hành vi',810,650,340,170)
    d.card('pg','PostgreSQL','Dữ liệu nghiệp vụ và refresh token',60,1160,340,150,store=True)
    d.card('redis','Redis','Cache gợi ý · hành vi phiên\nKhóa phối hợp',450,1160,340,150,store=True)
    d.card('rabbit','RabbitMQ','Exchange · queue\nThông điệp bất đồng bộ',840,1160,340,150)
    for key,title,detail,y in [('google','Google Identity','Đăng nhập Google\nID token / JWKS',120),('cloud','Cloudinary / CDN','Tải ảnh · lưu và xóa ảnh',420),('zp','ZaloPay','Khởi tạo, tra soát\nCallback thanh toán',720),('mail','Brevo / SMTP','Gửi thư điện tử',1020)]:d.card(key,title,detail,1310,y,320,170)
    for args in [('people','web','Sử dụng giao diện'),('web','api','HTTP(S) · JSON',(.5,1),(.5,0)),('api','modules','Gọi nghiệp vụ',(.25,1),(.5,0)),('api','google','Xác minh định danh',(1,.3),(0,.5)),('web','google','Đăng nhập Google'),('web','cloud','Tải ảnh công khai',(1,.8),(0,.2)),('modules','pg','JPA / SQL',(.2,1),(.5,0)),('modules','redis','Cache / khóa',(.7,1),(.5,0)),('modules','rabbit','Phát sau commit',(1,.7),(0,.5),'async'),('rabbit','workers','AMQP · nhận sự kiện',(.5,0),(.5,1),'async'),('workers','pg','Lưu thông báo',(0,.8),(1,.5)),('workers','redis','Cập nhật dữ liệu phiên',(0,.3),(1,.5)),('modules','cloud','Quản lý ảnh',(1,.2),(0,.7)),('modules','zp','Create / query'),('zp','api','Callback có chữ ký',(0,.8),(1,.8)),('workers','mail','Gửi thư qua SMTP'),('workers','web','SSE thông báo Admin',(.5,0),(1,.9),'async')]:d.link(*args)
    return d.finish()


MODULES=[
    ('auth','Xác thực','Đăng ký · Google · JWT\nRefresh token · audit'),('user','Người dùng','Hồ sơ · địa chỉ · vai trò\nHành vi và trạng thái tài khoản'),('catalog','Danh mục sản phẩm','Sản phẩm · biến thể · ảnh\nDanh mục · thương hiệu · nhãn'),('cart','Giỏ hàng','Giỏ tài khoản · gộp Guest\nKhóa và cập nhật giỏ'),
    ('wishlist','Yêu thích','Lưu sản phẩm theo tài khoản'),('inventory','Tồn kho','Giữ · trả giữ · xuất kho\nHoàn kho và kiểm tra khả dụng'),('promotion','Khuyến mãi','Kiểm tra · dùng mã giảm giá\nHoàn lượt dùng và receipt'),('order','Đơn hàng','Đặt · xử lý · hủy · trả hàng\nLịch sử và dữ liệu báo cáo'),
    ('payment','Thanh toán','ZaloPay create / query / callback\nGiao dịch thanh toán'),('review','Đánh giá','Điều kiện đã mua · kiểm duyệt\nCập nhật tổng hợp đánh giá'),('recommendation','Gợi ý sản phẩm','Hành vi · hồ sơ · xếp hạng\nCache · phục vụ · đo lường'),('notification','Thông báo','Consumer · email\nThông báo tài khoản và Admin'),
]


def module_map():
    d=Architecture('232a-module-map','2.3.2a Bản đồ module',1640,1160,'2.3.2')
    d.zone('server','Ứng dụng Spring Boot · các module trong cùng tiến trình',30,30,1580,1100)
    for i,(code,title,detail) in enumerate(MODULES):d.card(code,title+' · '+code,detail,60+(i%4)*390,120+(i//4)*230,350,180)
    d.card('admin','Tổng hợp quản trị · admin','Dashboard · báo cáo CSV\nĐọc qua các cổng báo cáo',60,850,350,180)
    d.card('shared','Hợp đồng và hạ tầng dùng chung · shared','API / lỗi · security · cấu hình · messaging\nRead ports · hợp đồng thanh toán và sự kiện',450,850,1130,180,True)
    return d.finish()


def module_links():
    d=Architecture('232b-module-links','2.3.2b Phối hợp liên module',1800,1460,'2.3.2')
    d.zone('commerce','Phối hợp giao dịch bán hàng',30,30,1740,800)
    d.zone('recommendations','Đọc dữ liệu phục vụ gợi ý · không thay thế module sở hữu',30,870,1740,550)
    for key,title,detail,x,y,w in [('cart','Giỏ hàng','Khóa giỏ · tạo snapshot',70,120,320),('catalog','Danh mục','Giá · biến thể · sản phẩm',470,120,320),('user','Người dùng','Tài khoản · địa chỉ',870,120,320),('inventory','Tồn kho','Reserve / release / consume',1270,120,340),('auth','Xác thực','Phiên và audit bảo mật',70,400,320),('order','Đơn hàng','Điều phối checkout\nGiao dịch PostgreSQL',650,400,420),('promotion','Khuyến mãi','Consume / revert lượt mã',1270,400,340),('payment','Thanh toán','Khởi tạo ZaloPay\nTrả kết quả qua hợp đồng',650,650,420)]:d.card(key,title,detail,x,y,w,150,primary=key=='order')
    for args in [('order','cart','Khóa / đọc giỏ',(.1,0),(.5,1)),('order','catalog','Snapshot giá',(.35,0),(.5,1)),('order','user','Địa chỉ / tài khoản',(.65,0),(.5,1)),('order','inventory','Giữ / trả / xuất kho',(.9,0),(.5,1)),('order','promotion','Kiểm tra / dùng mã'),('order','payment','PaymentFacade',(.35,1),(.35,0),'contract'),('payment','order','Callback đồng bộ',(.75,0),(.75,1),'contract'),('auth','user','Đọc tài khoản',(1,.2),(0,.5)),('user','auth','Thu hồi phiên / audit',(0,.75),(1,.8))]:d.link(*args)
    d.card('rec','Gợi ý sản phẩm','Đọc theo lô qua cổng dữ liệu\nTính điểm và phục vụ',690,960,420,150,True)
    for i,(key,title,detail) in enumerate([('r-cat','Catalog read ports','Sản phẩm · thuộc tính'),('r-user','UserBehaviorReader','Hành vi bền vững'),('r-stock','InventoryAvailabilityReader','Sản phẩm còn hàng'),('r-order','OrderPurchaseReader','Lịch sử đã mua')]):
        d.card(key,title,detail,70+420*i,1200,360,160)
        d.link('rec',key,'Cổng đọc',(.15+.23*i,1),(.5,0),'contract')
    return d.finish()


def rest_api():
    d=Architecture('233-rest-api','2.3.3 Cấu trúc và xử lý REST API',1680,1310,'2.3.3')
    d.card('client','Ứng dụng khách','HTTP(S) · JSON · Bearer token khi cần',60,30,1520,140,True)
    d.zone('resources','Nhóm tài nguyên · tiền tố /api/v1',30,220,1580,420)
    for i,(key,title,detail) in enumerate([('auth','Xác thực / tài khoản','/auth/... · /users/me/...'),('catalog','Danh mục / đánh giá','/products · /products/{id}/reviews'),('cart','Giỏ / yêu thích','/cart/... · /wishlist/...'),('orders','Đơn / thanh toán','/orders/... · /payments/zalopay/...'),('rec','Gợi ý / hành vi','/recommendations/... · /events'),('admin','Quản trị','/admin/orders/... · /admin/returns/...')]):d.card(key,title,detail,60+(i%3)*520,300+(i//3)*170,470,140)
    for i,(key,title,detail) in enumerate([('security','Spring Security','Danh tính · vai trò\nChính sách theo URL'),('controller','Controller / DTO','Ánh xạ HTTP\nKiểm tra định dạng đầu vào'),('service','Dịch vụ nghiệp vụ','Quyền sở hữu · điều kiện\nRanh giới giao dịch'),('repo','Persistence / adapter','JPA · SQL · cổng dữ liệu')]):d.card(key,title,detail,60+i*400,750,320,180,primary=key=='service')
    d.card('response','Hợp đồng phản hồi','ApiResponse hoặc PageResponse\nErrorResponse · status HTTP theo trường hợp',620,1090,560,170)
    for args in [('client','resources','Yêu cầu API',(.5,1),(.5,0)),('resources','security','Tuyến xử lý',(.07,1),(.5,0)),('security','controller','Yêu cầu được phép'),('controller','service','DTO đã kiểm tra'),('service','repo','Đọc / ghi dữ liệu'),('service','response','Kết quả nghiệp vụ',(.5,1),(.5,0)),('controller','response','Lỗi dữ liệu / nghiệp vụ',(.5,1),(0,.4)),('response','client','HTTP status + JSON',(1,.5),(1,.5))]:d.link(*args)
    return d.finish()


def rabbit_topology():
    d=Architecture('234a-rabbit-topology','2.3.4a Định tuyến sự kiện RabbitMQ',1900,1420,'2.3.4')
    d.zone('publishers','Spring Boot · phát sự kiện',30,30,380,1080)
    d.zone('broker','RabbitMQ',450,30,940,1080)
    d.zone('listeners','Spring Boot · xử lý sự kiện',1430,30,440,1080)
    for key,title,detail,y in [('auth','Xác thực','Xác minh email\nĐổi / đặt lại mật khẩu',130),('order','Đơn hàng / thanh toán','Tạo đơn · đổi trạng thái\nThanh toán · yêu cầu trả',370),('review','Đánh giá','Đánh giá mới',610),('stock','Tồn kho','Cảnh báo tồn thấp',850)]:d.card(key,title,detail,60,y,320,170)
    d.card('exchange','Topic Exchange','fashionshop.events\nĐịnh tuyến theo routing key',510,470,350,170,True)
    queues=[('email','Thư điện tử','fashionshop.email.queue','Gửi thư','EmailConsumer\nGọi SMTP'),('notification','Thông báo tài khoản','fashionshop.notification.queue','Thông báo tài khoản','NotificationConsumer\nLưu thông báo'),('admin','Thông báo quản trị','fashionshop.admin.notification.queue','Thông báo Admin','AdminNotificationConsumer\nLưu CSDL · SSE sau commit'),('rec','Hành vi từ giao dịch','fashionshop.recommendation.queue','Cập nhật gợi ý','RecommendationEventConsumer\nGhi hành vi · đề nghị tính nền')]
    for i,(key,title,queue,ctitle,cdetail) in enumerate(queues):
        y=130+240*i;d.card('q-'+key,title,queue,990,y,350,170);d.card('c-'+key,ctitle,cdetail,1470,y,360,170)
        d.link('exchange','q-'+key,{'email':'Email / đơn / thanh toán','notification':'Đơn / thanh toán / đánh giá','admin':'Đơn / trả / đánh giá / kho','rec':'Thanh toán / trạng thái / đánh giá'}[key],(1,.5),(0,.5),'async')
        d.link('q-'+key,'c-'+key,'Nhận thông điệp',mode='async')
    for key in ['auth','order','review','stock']:d.link(key,'exchange','Sau commit',mode='async')
    d.card('db','PostgreSQL','Thông báo và dữ liệu hành vi',600,1210,540,150,store=True)
    d.card('smtp','Brevo / SMTP','Gửi email ra ngoài hệ thống',1470,1210,360,150)
    d.link('c-email','smtp','SMTP',(.5,1),(.5,0))
    for key in ['c-notification','c-admin','c-rec']:d.link(key,'db','Ghi dữ liệu',(0,.8),(1,.5))
    return d.finish()


def rabbit_delivery():
    d=Architecture('234b-rabbit-delivery','2.3.4b Sau commit, retry và DLQ',1800,1140,'2.3.4')
    d.zone('publisher','Ứng dụng · phát sự kiện',30,30,680,1070)
    d.zone('broker','RabbitMQ',730,30,330,1070)
    d.zone('consumer','Ứng dụng · xử lý sự kiện',1080,30,690,1070)
    for key,title,detail,x,y,w,h in [('tx','Giao dịch nghiệp vụ','Lưu dữ liệu PostgreSQL',70,140,270,170),('publish','Phát sau commit','RabbitMQProducer\nTối đa 3 lần gửi',400,140,270,170),('queue','Exchange / queue','Định tuyến và lưu thông điệp',760,140,270,170),('listener','Listener','Nhận và thực thi xử lý',1110,140,270,170),('effect','Tác động nghiệp vụ','CSDL · email · hành vi',1460,140,270,170),('rollback','Giao dịch rollback','Không phát sự kiện',70,470,270,170),('lost','Hết lượt gửi','Ghi log thất bại\nChưa có outbox phát lại',400,470,270,170),('retry','Thử lại listener','Tối đa 3 lần\nBackoff tăng dần',1110,470,270,170),('ack','Xử lý thành công','Container xác nhận\nSau listener hoàn tất',1460,470,270,170),('dlx','Dead-letter exchange','fashionshop.dlx',760,730,270,150),('dlq','Hàng đợi lỗi','fashionshop.dead.queue',760,930,270,150)]:d.card(key,title,detail,x,y,w,h,primary=key in ('publish','queue'))
    for args in [('tx','publish','Commit'),('tx','rollback','Rollback',(.5,1),(.5,0)),('publish','publish','Lỗi gửi: còn lượt',(1,.2),(.5,0)),('publish','lost','Hết 3 lần',(.5,1),(.5,0)),('publish','queue','AMQP',(1,.5),(0,.5),'async'),('queue','listener','Delivery',(1,.5),(0,.5),'async'),('listener','effect','Thực hiện'),('effect','ack','Thành công',(.5,1),(.5,0)),('effect','retry','Lỗi xử lý',(.2,1),(1,.5)),('retry','listener','Còn lượt',(.5,0),(.5,1)),('retry','dlx','Hết lượt: reject, requeue=false',(0,.8),(1,.5),'async'),('dlx','dlq','Dead-letter',(.5,1),(.5,0),'async'),('ack','queue','Xác nhận xử lý',(0,.8),(.5,1),'async')]:d.link(*args)
    return d.finish()


def authentication():
    d=Architecture('235a-token-lifecycle','2.3.5a Xác thực và vòng đời token',1740,1370,'2.3.5')
    d.zone('browser','Trình duyệt',30,30,370,1300)
    d.zone('backend','Xác thực · Spring Boot',440,30,650,1300)
    d.zone('identity','Nguồn định danh và dữ liệu phiên',1130,30,580,1300)
    for key,title,detail,x,y,w,h in [('login','Yêu cầu đăng nhập','Mật khẩu hoặc ID token Google',65,150,300,170),('verify','Xác thực danh tính','BCrypt / Google token\nTài khoản ACTIVE; xác minh phù hợp',480,150,570,170),('google','Google Identity','Dịch vụ bên ngoài\nID token / JWKS và claims',1170,150,500,170),('users','Dữ liệu tài khoản','User · role · securityVersion',1170,440,500,170),('tokens','Cấp cặp token','JWT ký HMAC · mặc định 15 phút\nRefresh token · mặc định 7 ngày',480,440,570,170),('accept','Phiên phía trình duyệt','Dùng access token cho API\nGiữ refresh để yêu cầu làm mới',65,440,300,190),('refresh','Yêu cầu làm mới','Gửi refresh token',65,790,300,170),('rotate','Kiểm tra và xoay phiên','Refresh còn dùng được\nKhóa tài khoản; kiểm tra ACTIVE',480,790,570,170),('sessions','Kho refresh token','Lưu dạng băm trong PostgreSQL\nThời hạn và trạng thái thu hồi',1170,790,500,170),('logout','Đăng xuất','Xóa phiên tại trình duyệt\nYêu cầu thu hồi refresh',65,1100,300,170),('deny','Từ chối xác thực','Sai thông tin / hết hạn\nĐã dùng / bị khóa / bị thu hồi',480,1100,570,170),('revoke','Thu hồi refresh token','Token cũ không được dùng làm mới\nKhông đồng nghĩa JWT mất hiệu lực ngay',1170,1100,500,170)]:d.card(key,title,detail,x,y,w,h,primary=key in ('verify','tokens'),store=key in ('users','sessions'))
    for args in [('login','verify','Thông tin đăng nhập'),('verify','google','Kiểm tra Google nếu chọn'),('verify','users','Tra cứu tài khoản',(1,.8),(0,.4)),('verify','tokens','Hợp lệ',(.5,1),(.5,0)),('tokens','sessions','Lưu hash refresh',(1,.5),(.5,0)),('tokens','accept','Trả cặp token',(0,.5),(1,.5)),('refresh','rotate','Yêu cầu làm mới'),('rotate','sessions','Kiểm tra token'),('rotate','tokens','Hợp lệ: thu hồi cũ, cấp mới',(.5,0),(.8,1)),('rotate','deny','Không hợp lệ',(.5,1),(.5,0)),('verify','deny','Đăng nhập bị từ chối',(0,.8),(0,.2)),('logout','revoke','Thu hồi refresh'),('revoke','sessions','Đánh dấu thu hồi',(.5,0),(.5,1))]:d.link(*args)
    return d.finish()


def authorization():
    d=Architecture('235b-authorization','2.3.5b Các lớp kiểm soát truy cập',1640,1160,'2.3.5')
    d.zone('backend','Spring Security và kiểm tra nghiệp vụ phía máy chủ',420,30,1190,1090)
    for key,title,detail,x,y,w,h in [('client','Yêu cầu từ trình duyệt','Guest · Customer · Admin\nBearer token khi có',50,160,310,170),('entry','Chuỗi filter','Nhận request\nTrích Bearer token nếu có',460,160,330,170),('jwt','Kiểm tra JWT','Chữ ký · issuer · thời hạn',840,160,330,170),('state','Trạng thái tài khoản','ACTIVE + securityVersion\nĐọc CSDL; lỗi thì từ chối',1220,160,330,170),('route','Chính sách theo URL','permitAll / authenticated\nROLE_ADMIN với /admin/**',460,500,330,180),('owner','Quyền sở hữu / nghiệp vụ','Principal sở hữu tài nguyên\nĐiều kiện riêng từng thao tác',1220,500,330,180),('public','Tài nguyên công khai','Không bắt buộc tài khoản\nBearer sai vẫn có thể bị từ chối',460,860,330,180),('deny','Phản hồi từ chối','401: chứng thực không hợp lệ\n403: thiếu quyền\n404 / 409: tùy nghiệp vụ',840,860,330,180),('allow','Thực thi nghiệp vụ','Chỉ thực hiện khi qua đủ kiểm tra',1220,860,330,180)]:d.card(key,title,detail,x,y,w,h,primary=key in ('entry','allow'))
    for args in [('client','entry','HTTP request'),('entry','jwt','Có Bearer'),('entry','route','Không Bearer: anonymous',(.5,1),(.5,0)),('jwt','state','JWT hợp lệ'),('state','route','Principal hợp lệ',(.5,1),(1,.3)),('route','public','Public',(.5,1),(.5,0)),('route','owner','Đủ quyền theo URL'),('owner','allow','Đủ điều kiện',(.5,1),(.5,0)),('jwt','deny','JWT sai / hết hạn',(.5,1),(.5,0)),('state','deny','Bị khóa / version cũ',(1,.7),(1,.2)),('route','deny','Chưa đăng nhập / thiếu vai trò',(1,.8),(0,.5)),('owner','deny','Sai chủ sở hữu / vi phạm điều kiện',(0,.8),(1,.7))]:d.link(*args)
    return d.finish()


# Selected contracts, intentionally not an inventory count for the entire repository.
API=[
 ('POST','/auth/register','Public','RegisterRequest','RegisterResponse','201','Trùng tài khoản 409; dữ liệu sai 400','auth/controller/AuthController.java'),
 ('POST','/auth/login','Public','LoginRequest; X-Session-Id tùy chọn','TokenResponse','200','Sai thông tin; email chưa xác minh; tài khoản khóa','auth/controller/AuthController.java'),
 ('POST','/auth/google','Public','GoogleLoginRequest; X-Session-Id tùy chọn','TokenResponse','200','Xác minh token Google phía máy chủ','auth/controller/AuthController.java'),
 ('POST','/auth/refresh','Public URL; cần refresh hợp lệ','TokenRequest','TokenResponse','200','Refresh chỉ dùng được khi còn hợp lệ; xoay phiên','auth/controller/AuthController.java'),
 ('POST','/auth/logout','Public URL; cần token cần thu hồi','TokenRequest','Void trong ApiResponse','200','Thu hồi refresh; không hứa revoke access JWT ngay','auth/controller/AuthController.java'),
 ('POST','/auth/verify-email','Public URL; cần mã hợp lệ','VerifyTokenRequest','Void trong ApiResponse','200','Mã hết hạn / đã dùng bị từ chối','auth/controller/AuthController.java'),
 ('GET','/products','Public','Query tìm kiếm / lọc / phân trang','ProductResponse trong PageResponse','200','Phạm vi public; phân trang có giới hạn','catalog/controller/CatalogController.java'),
 ('GET','/users/me','JWT; dữ liệu principal','Không','ProfileResponse','200','Không nhận userId để đọc hồ sơ người khác','user/controller/UserController.java'),
 ('GET','/cart','JWT; giỏ principal','Không','CartResponse','200','Guest dùng giỏ trình duyệt, không gọi GET này vô danh','cart/controller/CartController.java'),
 ('POST','/cart/items','JWT; giỏ principal','CartItemRequest','CartResponse','201','Kiểm tra biến thể, số lượng, tồn','cart/controller/CartController.java'),
 ('PUT','/cart/items/{itemId}','JWT; sở hữu item','CartQuantityRequest','CartResponse','200','Kiểm tra quyền sở hữu và số lượng','cart/controller/CartController.java'),
 ('DELETE','/cart/items/{itemId}','JWT; sở hữu item','Không','Không có body','204','Không bọc ApiResponse khi không có nội dung','cart/controller/CartController.java'),
 ('POST','/cart/merge','JWT; giỏ principal','CartMergeRequest','CartMergeResponse','200','Lấy max(server, Guest); có skippedItems','cart/controller/CartController.java'),
 ('POST','/orders/checkout','JWT; giỏ và địa chỉ principal','CheckoutRequest','CheckoutResponse','201','Giữ kho / mã cùng transaction; thanh toán sau commit','order/controller/OrderController.java'),
 ('GET','/orders/{orderId}','JWT; sở hữu đơn','orderId','OrderDetailResponse','200','Không thấy tài nguyên thuộc người khác','order/controller/OrderController.java'),
 ('POST','/orders/{orderId}/cancel','JWT; sở hữu đơn','CancelOrderRequest tùy chọn','OrderDetailResponse','200','Chỉ trạng thái cho phép; hoàn tiền thủ công nếu cần','order/controller/OrderController.java'),
 ('POST','/orders/{orderId}/return-request','JWT; sở hữu đơn','CreateReturnRequest','ReturnSummaryResponse','200','PAID, đã giao, 7 ngày từ lần giao đầu; lặp trả hồ sơ cũ','order/controller/OrderReturnController.java'),
 ('PATCH','/admin/orders/{orderId}/status','ROLE_ADMIN','UpdateOrderStatusRequest','OrderDetailResponse','200','status, note, expectedStatus; không phải expectedVersion','order/controller/AdminOrderController.java'),
 ('POST','/admin/returns/{id}/approve','ROLE_ADMIN','ApproveReturnRequest','ReturnSummaryResponse','200','expectedVersion; hoàn kho/lượt mã một lần; không chuyển tiền hoàn','order/controller/AdminReturnController.java'),
 ('POST','/admin/returns/{id}/reject','ROLE_ADMIN','RejectReturnRequest','ReturnSummaryResponse','200','reason và expectedVersion; không đổi kho','order/controller/AdminReturnController.java'),
 ('GET','/recommendations','Public; cá nhân hóa nếu có JWT phù hợp','k, contextProductId, excludeProductId; session tùy chọn','RecommendationPresentationService.Response','200','Bộ đệm / fallback; không đợi tính nền','recommendation/controller/RecommendationController.java'),
 ('POST','/recommendations/cart','Public; JWT ưu tiên giỏ server','CartRecommendationRequest','Response','200','Guest context <=100; exclusion <=1000; limit 1–20','recommendation/controller/CartRecommendationController.java'),
 ('POST','/recommendations/telemetry','ROLE_CUSTOMER và không ROLE_ADMIN','TelemetryBatch','accepted trong Map','200','400 token sai; 409 thiếu impression; 429; 503 tùy lỗi','recommendation/controller/TelemetryController.java'),
 ('POST','/payments/zalopay/callback','Public URL; kiểm tra chữ ký provider','ZaloPayCallbackRequest','ZaloPayCallbackResult','200 theo giao thức','Không dùng JWT để thay chữ ký callback','payment/controller/ZaloPayCallbackController.java'),
 ('POST','/payments/zalopay/verify-return','Public URL; xác minh dữ liệu / tra soát','ZaloPayReturnRequest','ZaloPayReturnResponse','200','PENDING không phải FAILED; phản hồi đã xác minh','payment/controller/ZaloPayReturnController.java'),
]

PERMISSIONS=[
 ('Duyệt danh mục, xem sản phẩm','Có','Có','Có','Public; Bearer được gửi vẫn phải hợp lệ','SecurityConfig; CatalogController'),
 ('Gợi ý Home/PDP và gợi ý theo giỏ','Có','Có','Có','Giỏ Guest từ payload; có JWT dùng giỏ principal','SecurityConfig; RecommendationController; CartRecommendationController'),
 ('Đăng ký, đăng nhập, làm mới','Theo điều kiện','Theo điều kiện','Theo điều kiện','Public URL không bỏ qua kiểm tra credential/refresh; không cần đăng nhập lại khi phiên còn dùng được','AuthController; AuthService'),
 ('Hồ sơ và địa chỉ tài khoản','Không','Của mình','Của mình','JWT và principal; API không chỉ bảo vệ bằng nút trên UI','UserController; SecurityConfig'),
 ('Giỏ server và yêu thích','Không','Của mình','Của mình','Authenticated, không phải yêu cầu ROLE_CUSTOMER riêng; Guest có giỏ local','CartController; WishlistController'),
 ('Đặt, xem, hủy, yêu cầu trả đơn của mình','Không','Theo điều kiện','Theo điều kiện','Guard JWT + ownership + trạng thái; API hiện không chặn riêng ROLE_ADMIN','OrderController; OrderCheckoutTransaction; OrderReturnService'),
 ('Quản trị catalog/kho/mã/đơn/returns/users','Không','Không','Có','ROLE_ADMIN và các guard nghiệp vụ; không được bỏ qua expectedStatus / expectedVersion phù hợp','SecurityConfig; AdminOrderController; AdminReturnController'),
 ('Báo cáo kinh doanh, hiệu quả gợi ý, tính lại gợi ý','Không','Không','Có','ROLE_ADMIN; recompute có single-flight, có thể trả conflict','SecurityConfig; RecommendationAdminController; RecommendationMetricsController'),
 ('Thông báo quản trị / SSE','Không','Không','Có','ROLE_ADMIN; dữ liệu người nhận và quyền trong dịch vụ','AdminNotificationController; AdminNotificationService'),
 ('Gửi telemetry hiển thị/nhấp','Không','Có điều kiện','Không','Có ROLE_CUSTOMER, không có ROLE_ADMIN, token danh sách hợp lệ; tài khoản có cả hai role vẫn bị chặn','TelemetryController; TelemetryIngestionService'),
 ('Callback / verify-return ZaloPay','Không dùng role','Không dùng role','Không dùng role','Public endpoint; chữ ký và đối chiếu provider/transaction; dữ liệu trình duyệt không tự quyết PAID','ZaloPayCallbackController; ZaloPayReturnService'),
]


def mapping_set(path):
    source=path.read_text(encoding='utf-8');head=source.split('public class',1)[0]
    bases=re.findall(r'@RequestMapping\("([^"]+)"\)',head);base=bases[-1] if bases else ''
    result=set()
    for m in re.finditer(r'@(Get|Post|Put|Patch|Delete)Mapping\b(?:\(([^)]*)\))?',source,re.S):
        paths=re.findall(r'"(/[^"\n]*)"',m.group(2) or '') or ['']
        for suffix in paths:result.add((m.group(1).upper(),base+suffix))
    return result


def tables():
    headers=['Method','URI','Quyền / danh tính','Đầu vào','Dữ liệu trả về','HTTP thành công','Điều kiện / lỗi đáng chú ý','Nguồn']
    rows=[]
    for method,uri,auth,body,response,status,notes,source in API:
        assert (method,'/v1'+uri) in mapping_set(JAVA/source),(source,method,uri)
        rows.append([method,'/api/v1'+uri,auth,body,response,status,notes,source])
    # Verify externally visible types against source; no old endpoint inventory totals are reused.
    with (OUT/'2.3.3-api-chinh.csv').open('w',newline='',encoding='utf-8-sig') as f:
        writer=csv.writer(f);writer.writerow(headers);writer.writerows(rows)
    text='''# 2.3.3 — Hợp đồng REST API chính

Danh mục chọn lọc, không phải tổng số endpoint của hệ thống. Context path `/api` kết hợp controller `/v1` đúng một lần. Nguồn dưới bảng tương đối với `backend/src/main/java/com/conglapdev/fashionecommerce/`.

Thành công thông thường: `ApiResponse<T> { success, data, message }`. Danh sách phân trang trong `data` dùng `{ content, page, size, totalElements, totalPages, last }`. Lỗi do `GlobalExceptionHandler` xử lý dùng `{ success: false, error: { code, message, timestamp, path } }`. Lỗi tại filter Spring Security, callback, SSE và phản hồi 204 có hợp đồng riêng; không khẳng định tất cả phản hồi được bọc một mẫu JSON.

'''
    text+='| '+' | '.join(headers)+' |\n|'+'---|'*len(headers)+'\n'
    for row in rows:text+='| '+' | '.join(str(v).replace('|',' / ') for v in row)+' |\n'
    text+='''
## Hợp đồng cập nhật cần phân biệt

- `UpdateOrderStatusRequest`: `status`, `note`, `expectedStatus`. Đây là trạng thái kỳ vọng; không tự đổi thành ETag/If-Match hoặc expectedVersion.
- `ApproveReturnRequest` / `RejectReturnRequest`: expectedVersion theo hồ sơ, kèm note hoặc reason.
- Payload checkout mô tả địa chỉ, phương thức giao/thanh toán, mã giảm giá và returnUrl; máy chủ tự đọc giỏ và tính giá. Không nhận giá tiền do trình duyệt quyết định.
- POST được sử dụng cho một số truy vấn theo lô/ngữ cảnh để truyền payload có giới hạn, như cart recommendations; không suy mọi POST là tạo một hàng dữ liệu mới.
- DTO/service vẫn phải kiểm tra ownership và điều kiện nghiệp vụ sau khi request qua SecurityFilterChain.

Các mã lỗi cần mô tả theo từng endpoint: 400 dữ liệu không hợp lệ; 401 chứng thực; 403 quyền; 404 tài nguyên không thấy theo truy vấn có phạm vi; 409 xung đột/trạng thái; 429/503 cho các cơ chế có áp dụng. Không tự gắn mọi mã lỗi này vào mọi endpoint.
'''
    (OUT/'2.3.3-thiet-ke-api.md').write_text(text,encoding='utf-8')
    h=['Nhóm chức năng','Guest','Customer','Admin','Điều kiện thực tế','Nguồn']
    with (OUT/'2.3.5-ma-tran-quyen.csv').open('w',newline='',encoding='utf-8-sig') as f:
        w=csv.writer(f);w.writerow(h);w.writerows(PERMISSIONS)
    text='''# 2.3.5 — Ma trận kiểm soát truy cập API

Đây là quyền API theo mã nguồn, không phải ma trận màn hình. Guest không phải role được lưu trong DB. Tài khoản có thể mang nhiều role; riêng telemetry loại trừ ROLE_ADMIN kể cả khi cùng có ROLE_CUSTOMER. JWT được kiểm tra chữ ký, issuer, thời hạn, ACTIVE và securityVersion hiện tại; lỗi tra cứu trạng thái đóng quyền truy cập. “Của mình” được xác định từ principal phía máy chủ.

'''
    text+='| '+' | '.join(h)+' |\n|'+'---|'*len(h)+'\n'
    for row in PERMISSIONS:text+='| '+' | '.join(row)+' |\n'
    text+='''
Admin có thể gọi API thông thường khi chỉ yêu cầu authenticated và đáp ứng ownership. Điều đó không có nghĩa màn hình Admin đang cung cấp luồng mua hàng. Không biến cách chia màn hình thành guard phía máy chủ chưa tồn tại.

JWT/refresh có thời hạn mặc định lần lượt 15 phút/7 ngày trong cấu hình; biến môi trường có thể thay đổi. Refresh token lưu dạng băm tại PostgreSQL, xoay khi làm mới. Logout thu hồi refresh và xóa trạng thái phía client; không hứa access JWT mất hiệu lực ngay. Khóa tài khoản / thay đổi securityVersion làm JWT cũ bị từ chối ở validator hiện hành. CORS không thay thế xác thực, role hoặc ownership.
'''
    (OUT/'2.3.5-phan-quyen.md').write_text(text,encoding='utf-8')


def validate(d):
    cells=d.model().findall('./root/mxCell');ids={c.get('id') for c in cells};assert len(ids)==len(cells)
    for c in cells:
        for attr in ('parent','source','target'):
            if c.get(attr):assert c.get(attr) in ids,(d.key,c.get('id'),attr)
        assert 'image=' not in c.get('style','')
    for n in d.nodes:
        x,y,w,h=n['rect'];assert min(x,y)>=0 and x+w<=d.width+.01 and y+h<=d.height+.01,(d.key,n['id'],'bounds')
        assert n['font']>=16,(d.key,n['id'],n['font'])
    boxes=[n for n in d.nodes if n['id'] in d.boxes]
    for i,a in enumerate(boxes):
        x,y,w,h=a['rect']
        for b in boxes[i+1:]:
            xx,yy,ww,hh=b['rect']
            assert min(x+w,xx+ww)<=max(x,xx) or min(y+h,yy+hh)<=max(y,yy),(d.key,a['id'],b['id'],'overlap')
    return dict(id=d.key,name=d.name,section=d.section,source=d.key+'.drawio',cards=len(d.boxes),edges=len(d.edges),width=d.width,height=d.height)


def main():
    OUT.mkdir(parents=True,exist_ok=True)
    old=[p for folder in ['docs/diagrams/chapter-2','docs/diagrams/use-cases-v2-20261109','docs/diagrams/behavior-20261109','docs/diagrams/analysis/drawio','docs/diagrams/architecture'] for p in (ROOT/folder).rglob('*') if p.is_file()]
    before={str(p.relative_to(ROOT)):hashlib.sha256(p.read_bytes()).hexdigest() for p in old}
    pages=[overall(),module_map(),module_links(),rest_api(),rabbit_topology(),rabbit_delivery(),authentication(),authorization()]
    master=E.Element('mxfile',host='app.diagrams.net',type='device');records=[]
    for d in pages:
        records.append(validate(d));master.append(d.xml().find('diagram'))
        single=d.xml(); E.indent(single,space='  ')
        (OUT/(d.key+'.drawio')).write_bytes(E.tostring(single,encoding='utf-8',xml_declaration=True))
    E.indent(master,space='  ')
    (OUT/'00-kien-truc-he-thong.drawio').write_bytes(E.tostring(master,encoding='utf-8',xml_declaration=True))
    tables()
    # Static import evidence: do not substitute this for a complete runtime dependency graph.
    dirs=[p for p in JAVA.iterdir() if p.is_dir() and list(p.rglob('*.java'))]
    deps={p.name:set() for p in dirs}
    for p in JAVA.rglob('*.java'):
        owner=p.relative_to(JAVA).parts[0]
        if owner in deps:deps[owner].update(re.findall(r'^import (?:static )?com\.conglapdev\.fashionecommerce\.([a-z]+)\.',p.read_text(encoding='utf-8'),re.M))
    assert len(dirs)==14 and 'support' not in deps
    assert 'user' in deps['auth'] and 'auth' in deps['user']
    modules={code for code,_,_ in MODULES}|{'admin','shared'}
    assert modules==set(deps),(modules,set(deps))
    (OUT/'source-evidence.json').write_text(json.dumps(dict(modulePackages=sorted(deps),domainImports={k:sorted(v-{k,'shared'}) for k,v in deps.items()},protectedBeforeSHA256=before),ensure_ascii=False,indent=2),encoding='utf-8')
    changed=[p for p,h in before.items() if hashlib.sha256((ROOT/p).read_bytes()).hexdigest()!=h]
    assert not changed,changed
    result=dict(diagrams=len(pages),modulePackages=len(deps),selectedAPIContracts=len(API),permissionRows=len(PERMISSIONS),imageExports=0,xml='PASS',nativeObjects='PASS',bounds='PASS',cardOverlaps=0,connectorCardIntersections=0,minimumFont=16,protectedFiles=len(before),protectedChanged=changed,pages=records)
    (OUT/'validation.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf-8')
    text='''# 2.3 — Thiết kế kiến trúc hệ thống

[Mở bộ 8 trang Draw.io](00-kien-truc-he-thong.drawio) bằng File → Open from → Device trên app.diagrams.net. Mỗi hình cũng có nguồn riêng bên dưới. Tất cả là đối tượng native, có thể chỉnh chữ, khung thành phần và đường nối. Lượt này không xuất SVG/PNG/PDF và không thay các tệp đã rà soát đến 2.2.6.

| Mục | Hình thiết kế | Nguồn |
|---|---|---|
'''
    for r in records:text+='| '+r['section']+' | '+r['name']+' | [Draw.io]('+r['source']+') |\n'
    text+='''
## Bảng dùng trong báo cáo

- [Thiết kế REST API chính](2.3.3-thiet-ke-api.md) · [CSV](2.3.3-api-chinh.csv).
- [Ma trận phân quyền API](2.3.5-phan-quyen.md) · [CSV](2.3.5-ma-tran-quyen.csv).

## Cách đọc và giới hạn thiết kế

- Hình 2.3.1 tham khảo cách phân biệt ứng dụng, kho dữ liệu và hệ thống ngoài của C4 Container. Là góc nhìn logic; không chứng nhận sơ đồ triển khai cloud/production. Không thêm API Gateway, load balancer, replica hoặc service riêng khi source chưa có. Khung Spring Boot là một tiến trình; producer và consumer thuộc cùng ứng dụng, không mặc định là các worker deployment tách biệt.
- Hình 2.3.2a là bản đồ 12 module nghiệp vụ, admin tổng hợp và shared. Mỗi ô là module Java, không phải microservice hoặc database riêng. Thư mục support/demo không có Java nghiệp vụ nên không tạo module giả. Shared chứa hợp đồng lẫn hạ tầng cấu hình/security/messaging, không chỉ DTO.
- Hình 2.3.2b chọn các tương tác quan trọng. Order gọi PaymentFacade khi khởi tạo; Payment gọi hợp đồng callback đồng bộ do Order triển khai để cập nhật kết quả. Sự kiện RabbitMQ được phát sau commit, không thay callback giao dịch. Recommendation đọc qua các cổng theo lô, không truy cập trực tiếp repository của chủ dữ liệu.
- Có phụ thuộc Auth ↔ User trong source hiện hành; không tuyên bố kiến trúc không vòng. OrderCheckoutTransaction còn dùng AddressRepository trực tiếp. Những điểm này được giữ trong thuyết minh, không đổi ứng dụng để làm sơ đồ đẹp hơn. Đồ thị import tĩnh trong source-evidence.json khác đồ thị tương tác runtime; hình phối hợp không vẽ mọi import. Không khẳng định mọi module đều thực thi Clean/Hexagonal Architecture đầy đủ hoặc dự án cài Spring Modulith.
- Hình REST phân biệt nhóm tài nguyên với đường xử lý Security → Controller/DTO → Service → Persistence. Tiền tố URL công khai là /api/v1. POST không chỉ có nghĩa tạo tài nguyên; một số endpoint nhận bộ tiêu chí có giới hạn. Phản hồi chuẩn, phân trang, lỗi MVC và ngoại lệ callback/SSE/204 được mô tả trong bảng API.
- RabbitMQ dùng topic exchange fashionshop.events, bốn queue nghiệp vụ độc lập và các listener tương ứng. Thư điện tử/notification nhận sự kiện theo binding thực tế, không có nghĩa mọi queue đều nhận mọi sự kiện. PURCHASE/REVIEW từ giao dịch có thể đi qua MQ; ingestion VIEW/CART/WISHLIST trực tiếp không mặc nhiên đi qua MQ.
- Nhánh gợi ý từ consumer ghi nhận hành vi hệ thống và phối hợp yêu cầu làm mới. Không có bảo đảm mỗi thông điệp sẽ lập tức tính lại gợi ý hoặc đẩy gợi ý trực tiếp lên UI. SSE ở hình tổng thể chỉ dành thông báo Admin hiện có.
- Producer phát sau commit và thử tối đa 3 lần. Hết lượt gửi có thể mất sự kiện; chưa có outbox. Không vẽ publisher confirms như cơ chế đã được cấu hình trong source. Retry listener là stateless interceptor, tối đa 3 lần với backoff 1 giây nhân 2 (trần cấu hình 5 giây), rồi RejectAndDontRequeueRecoverer → DLX direct fashionshop.dlx → fashionshop.dead.queue. Không gọi đây là exactly-once hoặc bảo đảm không mất dữ liệu trong mọi sự cố.
- Có email/notification .retry queue TTL 60 giây được khai báo nhưng không có đường ứng dụng tự gửi mọi lỗi listener vào đó. Vì vậy sơ đồ không trình bày delayed retry là nhánh đang chạy mặc định. Bảng binding dưới đây ghi queue/routing key từ RabbitMQConfig, không suy từ tên gợi ý.
- Xác thực và phân quyền là hai góc nhìn khác nhau: cấp/refresh/revoke token và kiểm soát từng request. JWT mặc định 15 phút, refresh 7 ngày; giá trị có thể được override. Refresh lưu dạng băm tại PostgreSQL, không đồng nhất với dữ liệu hành vi phiên trong Redis. Logout không bảo đảm access JWT mất hiệu lực ngay. Ban/securityVersion được kiểm tra theo DB ở validator.
- Public endpoint không có nghĩa tin dữ liệu trình duyệt. ZaloPay vẫn xác minh chữ ký/đối chiếu giao dịch; có Bearer không hợp lệ có thể bị chặn ngay cả với URL permitAll. Role/ownership được kiểm tra phía máy chủ; CORS và việc ẩn nút UI không thay quyền.

## Binding sự kiện hiện hành

| Queue | Routing keys |
|---|---|
| fashionshop.email.queue | auth.email.verification.requested; auth.password.reset.requested; auth.password.changed; order.created; order.status.changed; payment.completed |
| fashionshop.notification.queue | order.created; order.status.changed; payment.completed; review.created |
| fashionshop.admin.notification.queue | order.created; payment.completed; order.return.requested; review.created; inventory.low-stock |
| fashionshop.recommendation.queue | review.created; payment.completed; order.status.changed |

## Mẫu trình bày đã tham khảo

- [C4 Container](https://c4model.com/diagrams/container) và [thư viện C4 của Draw.io](https://www.drawio.com/docs/diagram-types/c4-modelling/): ranh giới ứng dụng, thành phần và nhãn kết nối. Mượn cách tổ chức, không nhận toàn bộ ký pháp C4 hoặc thêm thành phần từ mẫu.
- [Spring Modulith — Fundamentals](https://docs.spring.io/spring-modulith/reference/fundamentals.html): module có giao diện công khai, phần nội bộ và quan hệ yêu cầu/cung cấp; không phải tuyên bố có dependency thư viện này trong pom.
- [Microsoft Web API design](https://learn.microsoft.com/en-us/azure/architecture/best-practices/api-design): thiết kế tài nguyên và hợp đồng HTTP.
- [RabbitMQ Topics](https://www.rabbitmq.com/tutorials/tutorial-five-spring-amqp), [acknowledgements/confirms](https://www.rabbitmq.com/docs/confirms), [DLX](https://www.rabbitmq.com/docs/dlx): phân biệt định tuyến, xử lý và dead-lettering. Các tính năng của phiên bản tài liệu mới không tự trở thành cấu hình hiện có của dự án.
- [Spring Security Architecture](https://docs.spring.io/spring-security/reference/servlet/architecture.html): vị trí filter chain và kiểm soát yêu cầu; đối chiếu SecurityConfig/JwtConfig/UserSecurityTokenValidator thực tế.

## Kiểm tra

Đối chiếu tĩnh mã nguồn ngày 09/11/2026. Bộ tạo kiểm tra 14 package có mã Java, từng route được chọn với annotation controller, số trang, XML, ID, parent, đầu nối, font tối thiểu 16, kích thước, hộp không đè nhau và đường nối không xuyên hộp khác. Các thành phần có tiêu đề/nội dung là nhóm native có thể di chuyển cùng nhau. [Kết quả](validation.json) · [Bằng chứng source và hash bảo vệ](source-evidence.json).

Chỉ sinh XML và bảng Markdown/CSV; không render hình, không chạy ứng dụng và chưa thử import/export bằng giao diện web. Những kiểm tra trên không thay bằng chứng runtime. Không sửa Java/React/cấu hình/DB hoặc các sơ đồ cũ. Tên hình/chú thích đặt trong Word; canvas chỉ giữ tên vùng và nội dung thành phần.
'''
    (OUT/'README.md').write_text(text,encoding='utf-8')
    print(json.dumps({k:v for k,v in result.items() if k!='pages'},ensure_ascii=True))


if __name__=='__main__':
    # Keep legacy semantic definitions, but preserve the approved visual style.
    from redesign_architecture_package import main as restyle_main
    restyle_main()

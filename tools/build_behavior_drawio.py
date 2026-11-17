# -*- coding: utf-8 -*-
"""Native editable activity/sequence XML only. No image or rendering calls."""
from pathlib import Path
from xml.etree import ElementTree as E
from collections import defaultdict
import hashlib
import heapq
import json
import sys

ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'tools'))
from drawio_lib import Diagram,wrapped
OUT=ROOT/'docs/diagrams/behavior-20261109'


def clear_segment(a,b,boxes):
    for x,y,w,h in boxes:
        if a[0]==b[0]:
            if x<a[0]<x+w and max(min(a[1],b[1]),y)<min(max(a[1],b[1]),y+h):return False
        else:
            if y<a[1]<y+h and max(min(a[0],b[0]),x)<min(max(a[0],b[0]),x+w):return False
    return True


def orthogonal(a,b,boxes,width,height):
    xs=sorted({a[0],b[0],22,width-22}|{v for x,y,w,h in boxes for v in (x-8,x+w+8) if 15<=v<=width-15})
    ys=sorted({a[1],b[1],105,height-22}|{v for x,y,w,h in boxes for v in (y-8,y+h+8) if 100<=v<=height-15})
    start=(xs.index(a[0]),ys.index(a[1]),0);goal=(xs.index(b[0]),ys.index(b[1]))
    dist={start:0};previous={};queue=[(0,start)]
    while queue:
        cost,state=heapq.heappop(queue)
        if cost!=dist[state]:continue
        i,j,direction=state
        if (i,j)==goal:
            path=[]
            while True:
                path.append((xs[state[0]],ys[state[1]]))
                if state==start:break
                state=previous[state]
            path.reverse();simple=[]
            for p in path:
                if len(simple)>1 and ((simple[-2][0]==simple[-1][0]==p[0]) or (simple[-2][1]==simple[-1][1]==p[1])):simple.pop()
                simple.append(p)
            return simple
        for ni,nj,nd in [(i-1,j,1),(i+1,j,1),(i,j-1,2),(i,j+1,2)]:
            if not (0<=ni<len(xs) and 0<=nj<len(ys)):continue
            p=(xs[i],ys[j]);q=(xs[ni],ys[nj])
            if not clear_segment(p,q,boxes):continue
            value=cost+abs(p[0]-q[0])+abs(p[1]-q[1])+(28 if direction and direction!=nd else 0)
            target=(ni,nj,nd)
            if value<dist.get(target,float('inf')):
                dist[target]=value;previous[target]=state;heapq.heappush(queue,(value,target))
    raise AssertionError(('No route',a,b))


class Activity(Diagram):
    def __init__(self,key,name,lanes,rows):
        super().__init__(key,name,60+420*len(lanes),230+rows*125,section='2.2.5')
        self.flow={};self.links=[]
        for i,label in enumerate(lanes):
            self.group('lane-'+str(i),'',30+i*420,25,420,self.height-50)
            self.node('header-'+str(i),label,30+i*420,25,420,65,level=0,font=20,bold=True)

    def item(self,key,lane,row,label='',kind='action'):
        center=240+420*lane;y=135+125*row
        if kind in ('start','end'):
            self.node(key,'',center-13,y+25,26,26,'ellipse',fill='#334155' if kind=='start' else 'white')
            if kind=='end':self.node(key+'-dot','',center-7,y+31,14,14,'ellipse',fill='#334155',stroke='#334155')
        else:
            self.node(key,label,center-(135 if kind=='decision' else 160),y,270 if kind=='decision' else 320,
                      100,'decision' if kind=='decision' else 'rounded',level=1 if kind=='decision' else 2,font=18)
        self.flow[key]=dict(lane=lane,row=row,kind=kind)
        return self

    def connect(self,source,target,guard='',exit=None,entry=None):
        a=self.flow[source];b=self.flow[target]
        if exit is None:
            if a['row']==b['row']:exit=(1,.5) if b['lane']>a['lane'] else (0,.5)
            elif guard and a['kind']=='decision' and b['lane']!=a['lane']:exit=(1,.5) if b['lane']>a['lane'] else (0,.5)
            else:exit=(.5,1) if b['row']>a['row'] else (0,.5)
        if entry is None:entry=(0,.5) if a['row']==b['row'] and a['lane']<b['lane'] else (1,.5) if a['row']==b['row'] else (.5,0)
        self.links.append((source,target,guard,exit,entry))
        return self

    def finish(self):
        # Exclusive alternatives must merge before entering an action/decision.
        incoming_count=defaultdict(int)
        for source,target,*_ in self.links:incoming_count[target]+=1
        for target,count in list(incoming_count.items()):
            if count<2 or self.flow[target]['kind']=='end':continue
            original=next(n for n in self.nodes if n['id']==target)
            x,y,w,h=original['rect'];center=x+w/2
            candidates=[(center-10,y-35),(center-195,y-35),(center+175,y-35)]
            occupied=[n['rect'] for n in self.nodes if n['id'] in self.flow]
            for xx,yy in candidates:
                if all(min(xx+20,bx+bw)<=max(xx,bx) or min(yy+20,by+bh)<=max(yy,by) for bx,by,bw,bh in occupied):break
            else:raise AssertionError((self.key,target,'No space for merge'))
            key='merge-'+target
            self.node(key,'',xx,yy,20,20,'decision',font=16,level=2)
            self.flow[key]=dict(lane=self.flow[target]['lane'],row=self.flow[target]['row']-.28,kind='merge')
            self.links=[(a,key if b==target else b,g,ex,en) for a,b,g,ex,en in self.links]
            self.links.append((key,target,'',(.5,1),(.5,0)))
        bodies={n['id']:n for n in self.nodes if n['id'] in self.flow}
        boxes=[(n['rect'][0]-2,n['rect'][1]-2,n['rect'][2]+4,n['rect'][3]+4) for n in bodies.values()]
        def offset(p,port):return (p[0]+(-5 if port[0]==0 else 5 if port[0]==1 else 0),p[1]+(-5 if port[1]==0 else 5 if port[1]==1 else 0))
        for index,(source,target,guard,exit,entry) in enumerate(self.links):
            p=self.point(source,exit);q=self.point(target,entry)
            first=offset(p,exit);last=offset(q,entry)
            route=orthogonal(first,last,boxes,self.width,self.height)
            self.edge('flow-'+str(index),source,target,route,exit=exit,entry=entry)
            self.edges[-1]['guard']=guard
        adjacency=defaultdict(list);incoming=defaultdict(int)
        for a,b,*_ in self.links:adjacency[a].append(b);incoming[b]+=1
        starts=[k for k,v in self.flow.items() if v['kind']=='start'];assert len(starts)==1
        seen=set();pending=starts[:]
        while pending:
            k=pending.pop()
            if k not in seen:seen.add(k);pending+=adjacency[k]
        assert seen==set(self.flow),(self.key,'Unreachable',set(self.flow)-seen)
        reverse=defaultdict(list)
        for a,b,*_ in self.links:reverse[b].append(a)
        seen_end=set();pending=[k for k,v in self.flow.items() if v['kind']=='end']
        while pending:
            k=pending.pop()
            if k not in seen_end:seen_end.add(k);pending+=reverse[k]
        assert seen_end==set(self.flow),(self.key,'Cannot reach an end',set(self.flow)-seen_end)
        for k,v in self.flow.items():
            if v['kind']=='decision':assert len(adjacency[k])>=2,(self.key,k,'No alternatives')
            elif v['kind']=='end':assert not adjacency[k]
            elif v['kind']!='start':assert adjacency[k],(self.key,k,'Dead action')
            if v['kind']=='merge':assert len(adjacency[k])==1 and incoming[k]>=2
            elif v['kind']!='end':assert incoming[k]<=1,(self.key,k,'Implicit join')
        return self

    def model(self):
        model=super().model();model.set('page','0')
        cells={c.get('id'):c for c in model.findall('./root/mxCell')}
        for edge in self.edges:
            if edge.get('guard'):
                c=cells[edge['id']];c.set('value',edge['guard'])
                c.set('style',c.get('style')+'fontFamily=Arial;fontSize=16;fontColor=#0f172a;labelBackgroundColor=#ffffff;spacing=4;')
        return model


def activity_pages():
    pages=[]
    a=Activity('a01-register','Đăng ký và xác minh email',['Khách vãng lai','Hệ thống','Dịch vụ thư'],14)
    for v in [('s',0,0,'','start'),('input',0,1,'Nhập thông tin đăng ký'),('check',1,2,'Kiểm tra dữ liệu và tài khoản trùng'),('valid',1,3,'Thông tin hợp lệ?','decision'),
              ('bad',0,3,'Thông báo lỗi; sửa thông tin'),('bad-end',0,4,'','end'),('create',1,4,'Tạo tài khoản chưa xác minh và mã xác minh'),('queue',1,5,'Lưu thành công; yêu cầu gửi thư sau giao dịch'),
              ('notice',0,6,'Nhận thông báo: cần xác minh email'),('mail',2,7,'Gửi thư xác minh bất đồng bộ'),('confirm',0,8,'Mở liên kết và xác nhận'),('token',1,9,'Mã còn hiệu lực, chưa sử dụng?','decision'),
              ('expired',0,9,'Thông báo mã không hợp lệ; có thể gửi lại thư'),('expired-end',0,10,'','end'),('verified',1,10,'Đánh dấu email đã xác minh'),('login',0,11,'Đăng nhập riêng sau xác minh'),('end',0,12,'','end')]:a.item(*v)
    for v in [('s','input'),('input','check'),('check','valid'),('valid','bad','Không'),('bad','bad-end'),('valid','create','Có'),('create','queue'),('queue','notice'),('notice','mail'),('mail','confirm'),('confirm','token'),('token','expired','Không'),('expired','expired-end'),('token','verified','Có'),('verified','login'),('login','end')]:a.connect(*v)
    pages.append(a.finish())
    a=Activity('a02-login-cart','Đăng nhập và gộp giỏ Guest',['Người dùng','Giao diện','Máy chủ'],17)
    for v in [('s',0,0,'','start'),('input',0,1,'Đăng nhập bằng mật khẩu hoặc Google'),('auth',2,2,'Xác thực theo phương thức; kiểm tra tài khoản'),('valid',2,3,'Đủ điều kiện đăng nhập?','decision'),('error',0,3,'Báo sai thông tin hoặc tài khoản không khả dụng'),('error-end',0,4,'','end'),
              ('issue',2,4,'Lưu phiên làm mới; cấp chứng thực truy cập'),('events',2,5,'Gán hành vi Guest nếu có; lỗi không hủy đăng nhập'),('accept',1,6,'Lưu danh tính; chuyển sang ngữ cảnh tài khoản'),('cart',1,7,'Có giỏ Guest cần gộp?','decision'),('merge',2,8,'Kiểm tra sản phẩm, tồn kho; gộp với giỏ tài khoản'),('ok',2,9,'Gộp thành công?','decision'),
              ('clear',1,10,'Xóa giỏ Guest; tải giỏ mới và báo dòng bỏ qua'),('keep',1,12,'Giữ giỏ Guest để thử lại; vẫn duy trì đăng nhập'),('ready',0,14,'Sử dụng hệ thống với tài khoản đã đăng nhập'),('end',0,15,'','end')]:a.item(*v)
    for v in [('s','input'),('input','auth'),('auth','valid'),('valid','error','Không'),('error','error-end'),('valid','issue','Có'),('issue','events'),('events','accept'),('accept','cart'),('cart','ready','Không'),('cart','merge','Có'),('merge','ok'),('ok','clear','Có'),('ok','keep','Không'),('clear','ready'),('keep','ready'),('ready','end')]:a.connect(*v)
    pages.append(a.finish())
    a=Activity('a03-checkout','Đặt hàng COD hoặc ZaloPay',['Khách hàng','Hệ thống','ZaloPay'],17)
    for v in [('s',0,0,'','start'),('submit',0,1,'Chọn địa chỉ, mặt hàng và phương thức thanh toán'),('check',1,2,'Kiểm tra giỏ, tài khoản, địa chỉ, giá, kho và mã giảm giá'),('valid',1,3,'Hợp lệ và đủ hàng?','decision'),('invalid',0,3,'Thông báo lý do; không tạo đơn'),('invalid-end',0,4,'','end'),
              ('place',1,4,'Giữ hàng, ghi lượt mã; lưu đơn và lịch sử'),('commit',1,5,'Làm trống giỏ; xác nhận giao dịch tạo đơn'),('method',1,6,'Phương thức thanh toán?','decision'),('cod',0,6,'Đặt hàng COD thành công; chờ cửa hàng xử lý'),('cod-end',0,7,'','end'),('attempt',1,7,'Lưu giao dịch thanh toán chờ riêng'),('provider',2,8,'Tiếp nhận yêu cầu khởi tạo thanh toán'),
              ('created',1,9,'Khởi tạo thành công?','decision'),('compensate',1,11,'Nếu đơn còn chờ: hủy, trả hàng giữ, hoàn lượt mã và khôi phục giỏ'),('error',0,12,'Thông báo chưa khởi tạo được thanh toán'),('error-end',0,13,'','end'),('url',0,10,'Nhận địa chỉ thanh toán và tiếp tục trên ZaloPay'),('end',0,14,'','end')]:a.item(*v)
    for v in [('s','submit'),('submit','check'),('check','valid'),('valid','invalid','Không'),('invalid','invalid-end'),('valid','place','Có'),('place','commit'),('commit','method'),('method','cod','COD'),('cod','cod-end'),('method','attempt','ZaloPay'),('attempt','provider'),('provider','created'),('created','url','Có'),('url','end'),('created','compensate','Không / lỗi kết nối'),('compensate','error'),('error','error-end')]:a.connect(*v)
    pages.append(a.finish())
    a=Activity('a04-payment-result','Xác minh kết quả thanh toán',['ZaloPay','Máy chủ','Giao diện khách hàng'],18)
    for v in [('s',1,0,'','start'),('receive',1,1,'Nhận callback hoặc yêu cầu kiểm tra từ giao diện'),('source',1,2,'Nguồn xác minh?','decision'),('mac',0,3,'Callback: gửi dữ liệu có chữ ký'),('query',2,3,'Giao diện: yêu cầu máy chủ tra soát'),('verify',1,4,'Xác minh chữ ký hoặc hỏi ZaloPay; kiểm tra giao dịch, số tiền'),('valid',1,5,'Dữ liệu đáng tin cậy?','decision'),('invalid',1,6,'Trả lỗi cho bên gọi; không đổi dữ liệu'),('invalid-end',0,7,'','end'),
              ('status',1,7,'Kết quả giao dịch?','decision'),('success',1,8,'Ghi thành công một lần; cập nhật đơn theo trạng thái hiện tại'),('failed',1,10,'Ghi thất bại nếu còn chờ; bù trừ đơn theo điều kiện'),('pending',1,12,'Giữ trạng thái chờ; không kết luận thất bại'),('reply',1,14,'Yêu cầu ban đầu từ giao diện?','decision'),('ack',0,15,'Nhận phản hồi callback; không đẩy kết quả sang trình duyệt'),('ack-end',0,16,'','end'),('ui',2,15,'Hiển thị kết quả; còn chờ thì kiểm tra lại có giới hạn'),('end',2,16,'','end')]:a.item(*v)
    for v in [('s','receive'),('receive','source'),('source','mac','Callback'),('source','query','Giao diện'),('mac','verify'),('query','verify'),('verify','valid'),('valid','invalid','Không'),('invalid','invalid-end'),('valid','status','Có'),('status','success','Thành công'),('status','failed','Thất bại'),('status','pending','Còn chờ'),('success','reply'),('failed','reply'),('pending','reply'),('reply','ack','Không'),('ack','ack-end'),('reply','ui','Có'),('ui','end')]:a.connect(*v)
    pages.append(a.finish())
    a=Activity('a05-fulfillment','Quản trị viên xử lý đơn hàng',['Quản trị viên','Hệ thống','Kho và ưu đãi'],18)
    for v in [('s',0,0,'','start'),('choose',0,1,'Chọn đơn, thao tác và ghi chú'),('check',1,2,'Đọc lại đơn; kiểm tra quyền, trạng thái và phiên bản'),('fresh',1,3,'Dữ liệu còn hợp lệ?','decision'),('reload',0,3,'Báo lỗi hoặc yêu cầu tải lại đơn'),('reload-end',0,4,'','end'),('cancel',1,4,'Yêu cầu hủy đơn?','decision'),('cancel-check',1,5,'Đơn còn chờ hoặc đã xác nhận?','decision'),('deny',0,5,'Không cho hủy đơn đã sang bước xử lý'),('deny-end',0,6,'','end'),('release',2,6,'Trả hàng giữ và lượt mã khi hủy; không tự chuyển tiền hoàn'),
              ('paid',1,7,'COD hoặc đã thanh toán trực tuyến?','decision'),('wait',0,7,'Chờ kết quả thanh toán được xác minh'),('wait-end',0,8,'','end'),('advance',1,8,'Kiểm tra bước chuyển và cập nhật trạng thái'),('delivered',1,9,'Chuyển sang đã giao?','decision'),('consume',2,10,'Trừ hàng đã giao và lượng giữ; ghi đã thu COD nếu có'),('history',1,12,'Lưu trạng thái và lịch sử cùng giao dịch'),('saved',1,13,'Lưu thành công?','decision'),('rollback',0,13,'Hoàn tác toàn bộ; thông báo lỗi'),('rollback-end',0,14,'','end'),('notify',1,14,'Phát sự kiện thay đổi sau commit'),('result',0,15,'Xem trạng thái đơn mới'),('end',0,16,'','end')]:a.item(*v)
    for v in [('s','choose'),('choose','check'),('check','fresh'),('fresh','reload','Không'),('reload','reload-end'),('fresh','cancel','Có'),('cancel','cancel-check','Có'),('cancel-check','deny','Không'),('deny','deny-end'),('cancel-check','release','Có'),('release','history'),('cancel','paid','Không'),('paid','wait','Không'),('wait','wait-end'),('paid','advance','Có'),('advance','delivered'),('delivered','consume','Có'),('consume','history'),('delivered','history','Không'),('history','saved'),('saved','rollback','Không'),('rollback','rollback-end'),('saved','notify','Có'),('notify','result'),('result','end')]:a.connect(*v)
    pages.append(a.finish())
    a=Activity('a06-return','Yêu cầu và xét duyệt trả hàng',['Khách hàng','Hệ thống','Quản trị viên'],19)
    for v in [('s',0,0,'','start'),('request',0,1,'Gửi yêu cầu trả toàn bộ đơn và lý do'),('existing',1,2,'Đã có hồ sơ của đơn?','decision'),('same',0,2,'Xem lại hồ sơ đã có; không tạo thêm'),('same-end',0,3,'','end'),('check',1,3,'Kiểm tra sở hữu, đã trả tiền, đã giao và hạn 7 ngày từ lần giao đầu'),('eligible',1,4,'Đủ điều kiện gửi?','decision'),('invalid',0,4,'Thông báo lý do không đủ điều kiện'),('invalid-end',0,5,'','end'),('save',1,5,'Lưu hồ sơ chờ xét duyệt'),('inspect',2,6,'Liên hệ, nhận và kiểm tra hàng ngoài hệ thống'),('decide',2,7,'Gửi quyết định và ghi chú / lý do'),('repeat',1,8,'Lặp cùng quyết định đã ghi?','decision'),('same-decision',2,8,'Trả lại kết quả đã có; không xử lý kho lần nữa'),('same-decision-end',2,9,'','end'),('version',1,9,'Phiên bản khớp và chưa bị quyết định khác?','decision'),('reload',2,10,'Yêu cầu tải lại hồ sơ; không ghi quyết định cũ'),('reload-end',2,11,'','end'),('choice',1,10,'Quyết định là chấp nhận?','decision'),('accept',1,11,'Chấp nhận; hoàn kho và lượt mã trong cùng giao dịch'),('reject',1,13,'Từ chối kèm lý do; không đổi kho và đơn'),('result',0,15,'Xem quyết định; không diễn giải thành đã chuyển tiền hoàn'),('end',0,16,'','end')]:a.item(*v)
    next(n for n in a.nodes if n['id']=='result')['rect'][1]+=125
    next(n for n in a.nodes if n['id']=='end')['rect'][1]+=125
    next(n for n in a.nodes if n['id']=='end-dot')['rect'][1]+=125
    a.flow['result']['row']=16;a.flow['end']['row']=17
    a.item('saved',1,14,'Lưu thay đổi thành công?','decision').item('rollback',2,14,'Hoàn tác toàn bộ; trả lỗi xét duyệt').item('rollback-end',2,15,'','end')
    for v in [('s','request'),('request','existing'),('existing','same','Có'),('same','same-end'),('existing','check','Không'),('check','eligible'),('eligible','invalid','Không'),('invalid','invalid-end'),('eligible','save','Có'),('save','inspect'),('inspect','decide'),('decide','repeat'),('repeat','same-decision','Có'),('same-decision','same-decision-end'),('repeat','version','Không'),('version','reload','Không'),('reload','reload-end'),('version','choice','Có'),('choice','accept','Có'),('choice','reject','Không'),('accept','saved'),('reject','saved'),('saved','rollback','Không'),('rollback','rollback-end'),('saved','result','Có'),('result','end')]:a.connect(*v)
    pages.append(a.finish())
    a=Activity('a07-recommendations','Nhận danh sách sản phẩm gợi ý',['Guest hoặc Customer','Hệ thống','Nguồn dữ liệu'],17)
    for v in [('s',0,0,'','start'),('open',0,1,'Mở trang chủ, sản phẩm hoặc giỏ hàng'),('identity',1,2,'Xác định danh tính, phiên và ngữ cảnh yêu cầu'),('member',1,3,'Customer?','decision'),('personal',2,4,'Đọc tập gợi ý cá nhân'),('trending',2,6,'Đọc sản phẩm xu hướng'),('pool',1,7,'Đã có tập ứng viên?','decision'),('cold',1,8,'Đề nghị tính nền nếu Customer có lịch sử; không chờ tính xong'),('fallback',2,9,'Thử xu hướng; thiếu thì lấy sản phẩm từ danh mục'),('filter',1,10,'Lọc sản phẩm hợp lệ, còn hàng; loại các sản phẩm cần loại trừ'),('rank',1,11,'Xếp hạng theo phiên/ngữ cảnh; chọn danh sách đa dạng'),('items',1,12,'Còn sản phẩm phù hợp?','decision'),('empty',0,12,'Hiển thị trạng thái chưa có gợi ý'),('empty-end',0,13,'','end'),('show',0,14,'Xem danh sách gợi ý và thông tin sản phẩm'),('end',0,15,'','end')]:a.item(*v)
    for v in [('s','open'),('open','identity'),('identity','member'),('member','personal','Có'),('personal','pool'),('member','trending','Không'),('trending','pool'),('pool','cold','Không'),('cold','fallback'),('fallback','filter'),('pool','filter','Có'),('filter','rank'),('rank','items'),('items','empty','Không'),('empty','empty-end'),('items','show','Có'),('show','end')]:a.connect(*v)
    pages.append(a.finish())
    return pages


class Sequence(Diagram):
    def __init__(self,key,name,participants):
        super().__init__(key,name,270+260*len(participants),1000,section='2.2.6')
        self.people=participants;self.centers={p[0]:170+260*i for i,p in enumerate(participants)}
        self.cursor=195;self.last_bottom=147;self.stack=[];self.frames=[];self.messages=[]

    def call(self,source,target,label,kind='sync'):
        x1=self.centers[source];x2=self.centers[target];y=self.cursor
        if source==target:
            pts=[(x1+7,y),(x1+65,y),(x1+65,y+29),(x1+7,y+29)]
            self.line('message-'+str(len(self.messages)),pts,arrow=True,dashed=kind=='reply')
            height=len(wrapped(label,201,17).splitlines())*22+12
            self.text('caption-'+str(len(self.messages)),label,x1+78,y-16,225,height,font=17,align='left')
            caption=next(n for n in self.nodes if n['id']=='caption-'+str(len(self.messages)))
            self.cursor+=max(98,height+25)
            self.last_bottom=y-16+height
        else:
            height=len(wrapped(label,abs(x2-x1)-56,17).splitlines())*22+8
            y+=max(0,height-62)
            self.line('message-'+str(len(self.messages)),[(x1+(7 if x2>x1 else -7),y),(x2+(-7 if x2>x1 else 7),y)],arrow=True,dashed=kind=='reply')
            self.text('caption-'+str(len(self.messages)),label,min(x1,x2)+16,y-height-8,abs(x2-x1)-32,height,font=17)
            self.cursor=y+90
            self.last_bottom=y
        self.edges[-1]['end_arrow']='open' if kind in ('reply','async') else 'block'
        self.messages.append(dict(id='message-'+str(len(self.messages)),source=source,target=target,y=y,kind=kind))
        return self

    def fragment(self,kind,guard):
        key='frame-'+str(len(self.frames));depth=len(self.stack);frame=dict(id=key,kind=kind,start=self.cursor-13,end=None,guards=[],depth=depth)
        self.frames.append(frame);self.stack.append(frame)
        self.text(key+'-kind',kind,38+18*depth,self.cursor-10,90,33,font=18,bold=True,align='left')
        self.text(key+'-guard-0','['+guard+']',140+18*depth,self.cursor-8,self.width-205-36*depth,38,font=17,align='left')
        if kind=='ref':
            self.nodes[-1]['label']=guard
        frame['guards'].append(guard);self.last_bottom=self.cursor+30;self.cursor+=120
        return self

    def branch(self,guard):
        frame=self.stack[-1]
        depth=frame['depth']
        self.line(frame['id']+'-separator-'+str(len(frame['guards'])),[(30+18*depth,self.cursor-20),(self.width-30-18*depth,self.cursor-20)],dashed=True)
        self.text(frame['id']+'-guard-'+str(len(frame['guards'])),'['+guard+']',140+18*depth,self.cursor-10,self.width-205-36*depth,38,font=17,align='left')
        frame['guards'].append(guard);self.last_bottom=self.cursor+30;self.cursor+=115
        return self

    def end(self):
        end=self.last_bottom+18
        self.stack.pop()['end']=end
        self.last_bottom=end;self.cursor=max(self.cursor+15,end+88)
        return self

    def ref(self,label):
        self.fragment('ref',label);self.end();return self

    def finish(self):
        assert not self.stack,self.key
        self.height=self.cursor+65
        for f in self.frames:
            self.group(f['id'],'',25+18*f['depth'],f['start'],self.width-50-36*f['depth'],f['end']-f['start'])
        for key,label,actor in self.people:
            x=self.centers[key]
            self.node('participant-'+key,'',x-112,25,224,self.height-45,'group',stroke='none')
            if actor:self.actor('head-'+key,label,x-30,30,w=60,h=75)
            else:self.node('head-'+key,label,x-110,40,220,82,level=0,font=18,bold=True)
            self.line('lifeline-'+key,[(x,147),(x,self.height-30)],dashed=True)
        for index,m in enumerate(self.messages):
            if m['kind']!='reply' and not next(p[2] for p in self.people if p[0]==m['target']):
                self.node('activation-'+str(index),'',self.centers[m['target']]-7,m['y'],14,36,level=1)
        return self

    def model(self):
        model=super().model();model.set('page','0');root=model.find('root')
        cells={c.get('id'):c for c in root.findall('mxCell')}
        # Header, dashed lifeline, activation and connection ports move with their participant.
        for key,label,actor in self.people:
            parent='participant-'+key;px=self.centers[key]-112;py=25
            for name in ['head-'+key]:
                c=cells[name];c.set('parent',parent);g=c.find('mxGeometry');g.set('x',str(float(g.get('x'))-px));g.set('y',str(float(g.get('y'))-py))
            c=cells['lifeline-'+key];c.set('parent',parent)
            for p in c.findall('.//mxPoint'):p.set('x',str(float(p.get('x'))-px));p.set('y',str(float(p.get('y'))-py))
        for index,m in enumerate(self.messages):
            for which,key in [('source',m['source']),('target',m['target'])]:
                x=self.centers[key];other=self.centers[m['target'] if which=='source' else m['source']]
                xx=x+(7 if (other>x)==(which=='source') else -7) if other!=x else x+7
                yy=m['y']+(29 if other==x and which=='target' else 0)
                port=m['id']+'-'+which
                c=E.SubElement(root,'mxCell',id=port,vertex='1',parent='participant-'+key,
                    style='ellipse;fillColor=none;strokeColor=none;opacity=0;resizable=0;')
                E.SubElement(c,'mxGeometry',x=str(xx-(x-112)-.5),y=str(yy-25-.5),width='1',height='1',attrib={'as':'geometry'})
                edge=cells[m['id']];edge.set(which,port)
                edge.set('style',edge.get('style')+('exitX=0.5;exitY=0.5;exitPerimeter=0;' if which=='source' else 'entryX=0.5;entryY=0.5;entryPerimeter=0;'))
            c=cells[m['id']];g=c.find('mxGeometry')
            for p in list(g):
                if p.get('as') in ('sourcePoint','targetPoint'):g.remove(p)
            name='activation-'+str(index)
            if name in cells:
                c=cells[name];c.set('parent','participant-'+m['target']);g=c.find('mxGeometry')
                g.set('x','105');g.set('y',str(m['y']-25))
        # Draw frames and participant groups before messages and captions.
        groups=[c for c in list(root) if c.get('id','').startswith(('frame-','participant-')) and c.get('id','') in {f['id'] for f in self.frames}|{'participant-'+p[0] for p in self.people}]
        for c in groups:root.remove(c)
        for i,c in enumerate(groups):root.insert(2+i,c)
        return model


def sequence_pages():
    pages=[]
    s=Sequence('s01-register','Đăng ký và xác minh email',[('u','Khách vãng lai',True),('ui','Giao diện',False),('auth','Xác thực',False),('db','CSDL',False),('mq','RabbitMQ',False),('mail','Dịch vụ thư',False)])
    s.call('u','ui','Nhập thông tin đăng ký').call('ui','auth','Gửi đăng ký').call('auth','db','Kiểm tra email, tên tài khoản')
    s.fragment('alt','Thông tin không hợp lệ hoặc trùng').call('auth','ui','Trả lỗi; không tạo tài khoản','reply')
    s.branch('Thông tin hợp lệ').call('auth','db','Tạo tài khoản chưa xác minh; lưu mã dạng băm').call('db','auth','Giao dịch đã lưu','reply').call('auth','mq','Yêu cầu gửi thư sau commit','async').call('auth','ui','Đăng ký thành công; cần xác minh','reply').call('mq','mail','Chuyển yêu cầu gửi thư','async').call('mail','u','Thư chứa liên kết xác minh','async')
    s.call('u','ui','Mở liên kết rồi xác nhận').call('ui','auth','Gửi mã xác minh').call('auth','db','Kiểm tra mã chưa dùng và chưa hết hạn')
    s.fragment('alt','Mã hợp lệ').call('auth','db','Đánh dấu đã xác minh; sử dụng mã').call('auth','ui','Xác minh thành công; đăng nhập riêng','reply')
    s.branch('Mã không hợp lệ').call('auth','ui','Thông báo lỗi; cho phép yêu cầu gửi lại thư','reply').end().end()
    pages.append(s.finish())
    s=Sequence('s02-login-cart','Đăng nhập và gộp giỏ Guest',[('u','Người dùng',True),('ui','Giao diện',False),('auth','Xác thực',False),('db','CSDL',False),('cart','Dịch vụ giỏ',False)])
    s.call('u','ui','Chọn mật khẩu hoặc Google').call('ui','auth','Gửi thông tin và định danh phiên Guest').call('auth','auth','Kiểm tra mật khẩu hoặc token Google; trạng thái tài khoản')
    s.fragment('alt','Xác thực thất bại / tài khoản không khả dụng').call('auth','ui','Từ chối đăng nhập, nêu lý do','reply')
    s.branch('Đủ điều kiện đăng nhập').call('auth','db','Lưu phiên làm mới; cấp token truy cập').call('db','auth','Commit xác thực','reply')
    s.fragment('opt','Có định danh phiên Guest hợp lệ').call('auth','db','Gán hành vi Guest trong giao dịch riêng; lỗi không hủy đăng nhập').end()
    s.call('auth','ui','Trả token và danh tính','reply').call('ui','ui','Chuyển ngữ cảnh; không dùng dữ liệu tài khoản trước')
    s.fragment('opt','Có giỏ Guest cần gộp').call('ui','cart','Gộp giỏ bằng JWT của Customer').call('cart','db','Khóa giỏ; kiểm tra biến thể, tồn và giới hạn').call('cart','cart','Lấy max(số lượng server, Guest); không cộng hai giỏ')
    s.fragment('alt','Gộp thành công').call('cart','ui','Giỏ mới và các dòng bị bỏ qua','reply').call('ui','ui','Xóa giỏ Guest; tải lại giỏ tài khoản')
    s.branch('Gộp thất bại').call('cart','ui','Trả lỗi','reply').call('ui','ui','Giữ giỏ Guest và phiên đăng nhập; thử lại có chủ đích').end().end().call('ui','u','Hiển thị giao diện đã đăng nhập','reply').end()
    pages.append(s.finish())
    s=Sequence('s03-checkout','Đặt hàng COD hoặc ZaloPay',[('u','Khách hàng',True),('order','API đặt hàng',False),('stock','Kho và ưu đãi',False),('db','CSDL',False),('pay','Thanh toán',False),('zp','ZaloPay',False)])
    s.call('u','order','Xác nhận giỏ, địa chỉ và phương thức').call('order','db','Khóa giỏ; kiểm tra tài khoản và địa chỉ').call('order','stock','Kiểm tra giá, giữ hàng và ghi lượt mã')
    s.fragment('alt','Không hợp lệ hoặc thiếu hàng').call('order','db','Rollback giao dịch tạo đơn').call('order','u','Trả lý do; chưa tạo đơn','reply')
    s.branch('Đủ điều kiện').call('order','db','Lưu đơn, chi tiết, lịch sử; làm trống giỏ').call('db','order','Commit tạo đơn','reply')
    s.fragment('alt','COD').call('order','u','Thông tin đơn COD đã tạo','reply')
    s.branch('ZaloPay').call('order','pay','Khởi tạo thanh toán cho đơn đã lưu').call('pay','db','Lưu giao dịch chờ bằng giao dịch riêng').call('pay','db','Khóa đơn, đọc giao dịch và kiểm tra số tiền').call('pay','zp','Gửi yêu cầu khởi tạo có xác thực')
    s.fragment('alt','Khởi tạo thành công').call('zp','pay','Mã giao dịch và địa chỉ thanh toán','reply').call('pay','db','Lưu phản hồi khởi tạo; commit').call('pay','order','Địa chỉ thanh toán','reply').call('order','u','Đơn hàng và địa chỉ tiếp tục thanh toán','reply')
    s.branch('Lỗi khởi tạo / kết nối').call('pay','order','Báo lỗi khởi tạo','reply').call('order','db','Giao dịch bù riêng: hủy nếu đơn còn chờ').call('order','stock','Trả hàng giữ, hoàn lượt mã').call('order','db','Khôi phục giỏ và commit bù trừ').call('order','u','Thông báo chưa khởi tạo được thanh toán','reply').end().end().end()
    pages.append(s.finish())
    s=Sequence('s04-payment-result','Xác minh kết quả thanh toán',[('zp','ZaloPay',False),('ui','Giao diện',False),('api','API thanh toán',False),('pay','Xử lý kết quả',False),('order','Đơn hàng',False),('db','CSDL',False)])
    s.fragment('alt','Callback từ ZaloPay').call('zp','api','Gửi dữ liệu callback và chữ ký').call('api','pay','Xác minh chữ ký callback')
    s.fragment('break','Chữ ký không hợp lệ').call('pay','api','Kết quả từ chối','reply').call('api','zp','Phản hồi callback không hợp lệ','reply').end()
    s.branch('Giao diện yêu cầu kiểm tra').call('ui','api','Gửi yêu cầu xác minh kết quả').call('api','pay','Kiểm tra dữ liệu trả về; tra soát').call('pay','zp','Hỏi trạng thái giao dịch').call('zp','pay','Thành công / thất bại / còn chờ','reply').end()
    s.call('pay','db','Khóa giao dịch; đối chiếu mã và số tiền')
    s.fragment('break','Không tìm thấy giao dịch hoặc sai dữ liệu').call('pay','api','Từ chối / yêu cầu thử lại theo hợp đồng','reply')
    s.fragment('alt','Nguồn là callback').call('api','zp','Yêu cầu thử lại; chưa xác nhận thành công','reply')
    s.branch('Nguồn là giao diện').call('api','ui','Trả lỗi xác minh; không báo đã thanh toán','reply').end().end()
    s.fragment('alt','Kết quả thành công').call('pay','db','Ghi SUCCESS nếu chưa ghi thành công')
    s.fragment('opt','Lần đầu chuyển sang thành công').call('pay','order','Xử lý thanh toán hoàn tất').call('order','db','Ghi PAID; xác nhận đơn nếu còn phù hợp')
    s.fragment('opt','Đơn đã hủy').call('order','db','Giữ đơn hủy; đánh dấu cần xử lý tiền hoàn thủ công').end().end()
    s.branch('Tra soát xác nhận thất bại').call('pay','db','Ghi FAILED nếu giao dịch còn chờ').call('pay','order','Xử lý thất bại theo guard').call('order','db','Bù trừ khi đơn còn chờ; không hạ trạng thái đã thành công')
    s.branch('Còn chờ').call('pay','pay','Giữ nguyên trạng thái; không coi là thất bại').end()
    s.call('pay','db','Commit thay đổi được phép').call('pay','api','Kết quả đã xác minh','reply')
    s.fragment('alt','Nguồn là callback').call('api','zp','Trả phản hồi callback','reply')
    s.branch('Nguồn là giao diện').call('api','ui','Trả trạng thái thanh toán','reply')
    s.fragment('opt','Còn chờ và chưa hết giới hạn kiểm tra').ref('Lặp quy trình xác minh bằng yêu cầu mới sau khoảng chờ').end().end()
    pages.append(s.finish())
    s=Sequence('s05-fulfillment','Quản trị viên xử lý đơn hàng',[('u','Quản trị viên',True),('ui','Giao diện',False),('order','Dịch vụ đơn',False),('stock','Kho và ưu đãi',False),('db','CSDL',False),('mq','RabbitMQ',False)])
    s.call('u','ui','Chọn trạng thái tiếp theo và ghi chú').call('ui','order','Gửi thao tác cùng phiên bản đang xem').call('order','db','Khóa đơn; đọc trạng thái và phiên bản')
    s.fragment('break','Thiếu quyền, xung đột hoặc bước chuyển không hợp lệ').call('order','ui','Trả lỗi; yêu cầu tải lại','reply').end()
    s.fragment('break','Đơn ZaloPay chưa PAID và thao tác không phải hủy').call('order','ui','Yêu cầu chờ xác minh thanh toán','reply').end()
    s.fragment('alt','Hủy đơn còn chờ hoặc đã xác nhận').call('order','stock','Trả hàng giữ, hoàn lượt mã').call('order','db','Ghi CANCELLED; tiền hoàn xử lý thủ công nếu cần')
    s.branch('Xác nhận giao thành công').call('order','stock','Tiêu thụ tồn và lượng đang giữ').call('order','db','Ghi DELIVERED; COD ghi nhận đã thanh toán')
    s.branch('Bước chuyển hợp lệ khác').call('order','db','Ghi trạng thái tiếp theo').end()
    s.call('order','db','Ghi lịch sử, người thực hiện; commit cùng giao dịch').call('order','mq','Sự kiện thay đổi trạng thái sau commit','async').call('order','ui','Trạng thái và phiên bản mới','reply').call('ui','u','Hiển thị đơn mới','reply')
    pages.append(s.finish())
    s=Sequence('s06-return','Yêu cầu và xét duyệt trả hàng',[('u','Khách hàng',True),('admin','Quản trị viên',True),('ret','Dịch vụ trả hàng',False),('stock','Kho hàng',False),('coupon','Ưu đãi',False),('db','CSDL',False)])
    s.call('u','ret','Gửi lý do trả toàn bộ đơn').call('ret','db','Khóa đơn; tìm hồ sơ đã có')
    s.fragment('alt','Đã có hồ sơ').call('ret','u','Trả cùng hồ sơ; không tạo thêm','reply')
    s.branch('Chưa có hồ sơ').call('ret','ret','Kiểm tra sở hữu, PAID, đã giao và hạn 7 ngày từ lần giao đầu')
    s.fragment('break','Không đủ điều kiện').call('ret','u','Trả lý do; không tạo hồ sơ','reply').end()
    s.call('ret','db','Lưu REQUESTED; commit').call('ret','u','Hồ sơ chờ xét duyệt','reply').end()
    s.ref('Admin liên hệ, nhận và kiểm tra hàng ngoài hệ thống')
    s.call('admin','ret','Gửi quyết định, ghi chú và expectedVersion').call('ret','db','Khóa Order trước Return; đọc dữ liệu hiện tại')
    s.fragment('alt','Lặp lại cùng quyết định đã ghi').call('ret','admin','Trả kết quả đã có; không hoàn kho lần nữa','reply')
    s.branch('Quyết định mới')
    s.fragment('break','Phiên bản cũ hoặc hồ sơ đã có quyết định khác').call('ret','admin','Trả xung đột; yêu cầu tải lại','reply').end()
    s.fragment('alt','Chấp nhận').call('ret','db','Ghi APPROVED và RETURNED; payment vẫn PAID').call('ret','stock','Hoàn hàng một lần theo mã hồ sơ').call('stock','db','Khóa tồn; tăng số lượng; ghi receipt')
    s.fragment('opt','Đơn có mã giảm giá').call('ret','coupon','Hoàn lượt dùng mã một lần').call('coupon','db','Giảm lượt dùng và ghi receipt').end()
    s.fragment('break','Một bước cập nhật thất bại').call('ret','db','Rollback toàn bộ quyết định, kho và lượt mã').call('ret','admin','Trả lỗi; chưa xác nhận thành công','reply').end()
    s.branch('Từ chối').call('ret','db','Ghi REJECTED và lý do; giữ đơn, kho, mã').end()
    s.call('ret','db','Commit quyết định và thay đổi liên quan').call('ret','admin','Kết quả xét duyệt','reply').end()
    s.call('u','ret','Mở lại chi tiết đơn / hồ sơ').call('ret','db','Đọc hồ sơ thuộc khách hàng').call('ret','u','Quyết định và ghi chú; không báo đã chuyển tiền hoàn','reply')
    pages.append(s.finish())
    s=Sequence('s07-recommendations','Nhận danh sách sản phẩm gợi ý',[('u','Guest / Customer',True),('api','API gợi ý',False),('redis','Redis',False),('catalog','Danh mục và kho',False),('db','Dữ liệu hành vi',False),('coord','Tính gợi ý nền',False)])
    s.call('u','api','Yêu cầu gợi ý kèm phiên và ngữ cảnh')
    s.fragment('alt','Customer').call('api','redis','Đọc tập ứng viên cá nhân')
    s.branch('Guest').call('api','redis','Đọc tập xu hướng').end()
    s.fragment('opt','Thiếu tập ứng viên')
    s.fragment('opt','Customer đã có hồ sơ hoặc lịch sử').call('api','db','Kiểm tra hồ sơ / lịch sử gần đây').call('api','coord','Đề nghị tính lại; không đợi kết quả','async').end()
    s.call('api','redis','Thử tập xu hướng')
    s.fragment('opt','Xu hướng không đủ hoặc chưa sẵn sàng').call('api','catalog','Lấy tập sản phẩm hợp lệ từ danh mục').end().end()
    s.call('api','catalog','Bổ sung ngữ cảnh; đọc sản phẩm và tồn theo lô').call('api','db','Đọc tập đã mua của Customer nếu có').call('api','redis','Đọc hành vi phiên có giới hạn').call('api','api','Lọc sản phẩm, loại trừ theo yêu cầu; xếp hạng và đa dạng hóa')
    s.fragment('opt','Danh sách thuộc audience Customer phù hợp').call('api','api','Ký thông tin danh sách cuối cho đo lường').end()
    s.fragment('alt','Có sản phẩm phù hợp').call('api','u','Danh sách sản phẩm và thông tin hiển thị','reply')
    s.branch('Không còn sản phẩm phù hợp').call('api','u','Danh sách rỗng với trạng thái hiển thị rõ','reply').end()
    pages.append(s.finish())
    return pages


def validate_model(d):
    model=d.model();cells=model.findall('./root/mxCell');ids={c.get('id') for c in cells};assert len(ids)==len(cells)
    for c in cells:
        for k in ('parent','source','target'):
            if c.get(k):assert c.get(k) in ids,(d.key,c.get('id'),k)
        assert 'shape=image' not in c.get('style','')
        if c.get('vertex')=='1':
            g=c.find('mxGeometry');assert float(g.get('width'))>0 and float(g.get('height'))>0
    for n in d.nodes:
        x,y,w,h=n['rect'];assert x>=0 and y>=0 and x+w<=d.width+.01 and y+h<=d.height+.01,(d.key,n['id'],n['rect'])
    # No rendering is involved in these syntax and geometry checks.
    return dict(id=d.key,name=d.name,vertices=sum(c.get('vertex')=='1' for c in cells),edges=sum(c.get('edge')=='1' for c in cells),width=d.width,height=d.height)


def main():
    OUT.mkdir(parents=True,exist_ok=True)
    protected=[p for folder in ['docs/diagrams/chapter-2','docs/diagrams/use-cases-v2-20261109','docs/diagrams/analysis/drawio','docs/diagrams/architecture'] for p in (ROOT/folder).rglob('*') if p.is_file()]
    before={str(p.relative_to(ROOT)):hashlib.sha256(p.read_bytes()).hexdigest() for p in protected}
    activities=activity_pages();sequences=sequence_pages();records=[]
    for filename,pages in [('2.2.5-bieu-do-hoat-dong.drawio',activities),('2.2.6-bieu-do-trinh-tu.drawio',sequences)]:
        assert len(pages)==7
        root=E.Element('mxfile',host='app.diagrams.net',type='device')
        for d in pages:
            records.append(validate_model(d));root.append(d.xml().find('diagram'))
        E.indent(root,space='  ')
        (OUT/filename).write_bytes(E.tostring(root,encoding='utf-8',xml_declaration=True))
        assert len(E.parse(OUT/filename).findall('diagram'))==7
    changed=[p for p,h in before.items() if hashlib.sha256((ROOT/p).read_bytes()).hexdigest()!=h]
    assert not changed,changed
    result=dict(activityPages=7,sequencePages=7,imageExports=0,protectedFiles=len(before),protectedChanged=changed,checks='XML, IDs, endpoints, bounds, flow reachability, branch count',pages=records)
    (OUT/'validation.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf-8')
    (OUT/'README.md').write_text('''# Biểu đồ hoạt động và trình tự — 2.2.5 / 2.2.6

Hai tệp XML Draw.io độc lập, mỗi tệp có 7 trang:

- [2.2.5 — Biểu đồ hoạt động](2.2.5-bieu-do-hoat-dong.drawio).
- [2.2.6 — Biểu đồ trình tự](2.2.6-bieu-do-trinh-tu.drawio).

Mở trên app.diagrams.net bằng File → Open from → Device. Chọn trang ở thanh bên dưới. Không cần dán mã hoặc chuyển từ PlantUML. Lượt này chỉ sinh mã, không tạo SVG, PNG hoặc PDF.

| Trang | Luồng nghiệp vụ | Mã UC đối chiếu |
|---|---|---|
| 01 | Đăng ký và xác minh email | UC01–UC02 |
| 02 | Đăng nhập và gộp giỏ Guest | UC03, UC10 |
| 03 | Đặt hàng COD hoặc ZaloPay | UC12–UC14 |
| 04 | Xác minh kết quả thanh toán | UC15 |
| 05 | Quản trị viên xử lý đơn hàng | UC27 |
| 06 | Yêu cầu và xét duyệt trả hàng | UC18, UC28 |
| 07 | Nhận danh sách sản phẩm gợi ý | UC20 và bổ sung ngữ cảnh giỏ |

## Phạm vi và quy ước

Các hoạt động đặt trong làn trách nhiệm; trình tự có đường sống đứt nét, thanh thực thi và khung alt/opt/break/ref. Đường tác động đồng bộ dùng mũi tên đặc; phản hồi dùng đường đứt; phát thông điệp bất đồng bộ dùng mũi tên mở. Tên hình đặt trong Word, không có tiêu đề toàn hình hoặc chú giải ngoài nội dung trên canvas. Tên trang dùng để điều hướng. Ba mức xanh sáng, chữ Arial tối. Một số luồng dài cần khổ trang phù hợp khi xuất; toàn bộ đối tượng và chữ đều sửa được.

Sơ đồ mô tả tương tác ở mức dịch vụ nghiệp vụ, không kê mọi lớp, câu SQL hoặc request phụ. Các bước được rút gọn vẫn phải đọc cùng tiền điều kiện/ngoại lệ trong đặc tả Use Case. Dịch vụ xác thực đại diện cả mật khẩu và kiểm tra Google; trang 02 tập trung phần chung và chuyển giỏ sau đăng nhập. Không vẽ kiểm soát quyền của mọi API vào luồng đăng nhập.

- Đăng ký không tự đăng nhập; gửi thư sau commit, qua RabbitMQ. Giao diện không chờ dịch vụ thư hoàn tất để trả thành công đăng ký. Trang hoạt động mô tả hành trình người dùng tiếp tục chờ/mở thư, không khẳng định HTTP đăng ký chặn tới lúc nhận thư. Thư chưa đến có luồng gửi lại ở đặc tả UC02; không thể coi yêu cầu gửi thư là bằng chứng thư đã giao.
- Gán hành vi Guest và gộp giỏ là hai bước khác nhau, độc lập giao dịch đăng nhập. Lỗi gộp không hủy phiên. Số lượng gộp lấy max, không cộng; dòng không hợp lệ có thể bị bỏ qua. Lịch sử xem cục bộ và đổi phiên khi đăng xuất không nằm hết trên hình này.
- Tạo đơn, giữ hàng, dùng mã và làm trống giỏ cùng giao dịch tạo đơn. Khởi tạo thanh toán xảy ra sau đó; lỗi có bù trừ với guard đơn còn PENDING. Hình hoạt động đặt hàng dừng khi có địa chỉ thanh toán; kết quả được mô tả riêng ở trang 04.
- Callback và yêu cầu từ trình duyệt là hai nguồn khác nhau. Callback hợp lệ báo thành công; FAILED/PENDING đến từ tra soát. Callback trả lời ZaloPay; giao diện đọc kết quả bằng yêu cầu riêng. PENDING không phải FAILED. Callback lặp không thực hiện lại tác động nghiệp vụ; SUCCESS không bị hạ thành FAILED.
- Thành công đến sau khi đơn bị hủy giữ đơn CANCELLED. Source hiện đánh dấu payment_status REFUNDED và ghi cảnh báo cần hoàn thủ công; trạng thái đó không chứng minh đã chuyển tiền hoàn. Trang 04 giữ cách diễn giải nghiệp vụ, không thêm lệnh gọi API hoàn tiền.
- Admin chỉ xử lý đơn ZaloPay sau PAID, trừ thao tác hủy được phép. Trạng thái chuyển theo chuỗi hợp lệ; hình hoạt động gộp các bước trung gian. Tiêu thụ tồn/giữ hàng và thu COD diễn ra khi DELIVERED. Lỗi DB hoặc cập nhật kho trong giao dịch phải rollback, không báo thành công.
- Trả toàn bộ đơn: sở hữu, PAID, DELIVERED/COMPLETED, trong 7 ngày từ DELIVERED đầu tiên; thời hạn xét tại lúc gửi, không loại hồ sơ chỉ vì Admin duyệt sau 7 ngày. Nhận/kiểm tra hàng là công việc ngoài hệ thống. Approve hoàn kho và lượt mã cùng giao dịch, giữ PAID; reject không đổi đơn/kho/mã. Cùng quyết định đã ghi được trả lại, không hoàn kho hai lần. Lỗi bất kỳ bước cập nhật phải rollback toàn bộ.
- Gợi ý phân biệt Guest/Customer, tập cá nhân, xu hướng và danh mục dự phòng. Chỉ đề nghị tính nền khi Customer đủ điều kiện; phục vụ không đợi tính xong. Ngữ cảnh PDP/giỏ được biểu diễn ở mức tổng quát: loại toàn bộ sản phẩm giỏ trước chọn top N, lọc đã mua nếu có, còn hàng và đa dạng hóa. Giá/trọng số/công thức, freshness, telemetry và RabbitMQ chi tiết tiếp tục nằm ở 2.3–2.5; không giả mọi lần lấy gợi ý đều tạo một VIEW bền.

## Nguồn đối chiếu và kiểm tra

Danh mục UC: `docs/requirements/07-use-case-catalog.md`; giỏ/gợi ý: `docs/requirements/10-cart-recommendation-upgrade.md`. Mã nguồn: AuthController/AuthService, CartService, OrderCheckoutService/OrderCheckoutTransaction/OrderCompensationService, OrderService/OrderStateMachine, OrderReturnService, PaymentService/PaymentCreationService, PaymentReturnPage và RecommendationServingService cùng nhánh phục vụ giỏ.

[Kết quả kiểm tra](validation.json) ghi XML, ID, đầu nối, kích thước, khả năng đi từ bắt đầu đến các bước và nhánh quyết định. Các tệp Chương 2, Use Case đã rà soát, ngữ cảnh và phân rã được so hash trước/sau và giữ nguyên. Không chạy lại trình xuất bộ Chương 2. Không render ảnh hoặc kiểm tra bằng giao diện web trong lượt này theo yêu cầu người dùng.
''',encoding='utf-8')
    print(json.dumps({k:v for k,v in result.items() if k!='pages'},ensure_ascii=True))


if __name__=='__main__':main()

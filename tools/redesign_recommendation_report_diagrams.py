"""Three readable algorithm diagrams, synchronized without modifying navigation or Word."""
from pathlib import Path
from xml.etree import ElementTree as E
import copy
import hashlib
import json
import time
import fitz

from build_architecture_drawio import Architecture
from build_compact_database_report import hit

ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'docs/diagrams/recommendation-ui-20261110'
QA=ROOT/'backups/recommendation-diagrams-20261116'


class Flow(Architecture):
    def box(self,key,title,detail,x,y,w=430,h=115,main=False,decision=False):
        self.node(key,title+('\n'+detail if detail else ''),x,y,w,h,
                  'decision' if decision else 'rounded',font=23,bold=False,
                  fill='#d6e8fb' if main else '#f2f7fd',stroke='#52728d',
                  style='arcSize=8;strokeWidth=1.5;spacing=10;')
        self.boxes.add(key)
        return key

    def wire(self,a,b,ex=(.5,1),en=(.5,0),points=None,label=None,labelbox=None,dashed=False):
        self.edge('flow-'+str(len(self.edges)),a,b,points=points,exit=ex,entry=en,
                  end_arrow='open' if dashed else 'block',dashed=dashed,
                  label=label,label_box=labelbox,font=20)

    def frame(self,key,title,x,y,w,h):
        self.group(key,title,x,y,w,h,font=25)
        self.nodes[-1]['style']='strokeColor=#8da6bc;strokeWidth=1.5;spacingLeft=12;'
        self.zones.add(key)

    def finalize(self):
        shapes={n['id']:n['rect'] for n in self.nodes if n['id'] in self.boxes}
        for e in self.edges:
            path=self.path(e)
            for a,b in zip(path,path[1:]):
                for key,r in shapes.items():
                    assert not hit(a,b,r),(self.key,e['id'],key,a,b)
        for n in self.nodes:
            x,y,w,h=n['rect'];assert x>=0 and y>=0 and x+w<=self.width and y+h<=self.height,(self.key,n['id'])
        for n in self.nodes:
            if n['id'] not in self.boxes:continue
            x,y,w,h=n['rect']
            for zone in self.nodes:
                if zone['id'] not in self.zones:continue
                zx,zy,zw,zh=zone['rect']
                if zx<=x and zy+50<=y and x+w<=zx+zw and y+h<=zy+zh:self.children[n['id']]=zone['id']
        return self


def profile():
    d=Flow('252-profile','2.5.2 · Xây dựng hồ sơ sở thích',1320,1190,'2.5.2')
    d.text('title','XÂY DỰNG HỒ SƠ SỞ THÍCH NGƯỜI DÙNG',40,15,1240,50,font=27,bold=True)
    d.box('history','1. Đọc lịch sử hành vi','Theo tài khoản · user_events',445,95,430,90)
    d.box('cutoff','2. Chọn sự kiện đến thời điểm tính','Thời điểm phát sinh ≤ t',445,240,430,100)
    d.box('weight','3a. Tính đóng góp của từng hành vi','Trọng số loại hành vi × suy giảm theo thời gian',60,430,510,115)
    d.box('price','3b. Chọn các quan sát giá','Thêm giỏ · Yêu thích · Mua\nChỉ nhận giá dương',750,430,510,115)
    d.box('aggregate','4a. Tổng hợp mức quan tâm','Cộng đóng góp theo danh mục và thương hiệu',60,610,510,100)
    d.box('statistics','4b. Tổng hợp sở thích về giá','Số quan sát · P25 · P75 · Giá trung bình',750,610,510,100)
    d.box('profile','5. Hợp nhất thành hồ sơ sở thích','Điểm danh mục · Điểm thương hiệu\nThống kê giá · Số tương tác · Thời điểm tính',390,825,540,125,main=True)
    d.box('persist','6. Lưu hoặc cập nhật hồ sơ','PostgreSQL · user_preference_snapshots\nKèm phiên bản cấu trúc hồ sơ',390,1015,540,115,main=True)
    d.wire('history','cutoff')
    d.wire('cutoff','weight',(.2,1),(.5,0))
    d.wire('cutoff','price',(.8,1),(.5,0))
    d.wire('weight','aggregate');d.wire('price','statistics')
    d.wire('aggregate','profile',(.5,1),(.2,0))
    d.wire('statistics','profile',(.5,1),(.8,0))
    d.wire('profile','persist')
    return d.finalize()


def pipeline():
    d=Flow('255-pipeline','2.5.5 · Quy trình gợi ý hai tầng',1640,1530,'2.5.5')
    d.text('title','QUY TRÌNH TẠO VÀ PHỤC VỤ DANH SÁCH GỢI Ý',30,15,1580,50,font=27,bold=True)
    d.frame('offline','TẦNG 1 · TÍNH TRƯỚC / LÀM MỚI NỀN',30,95,690,900)
    d.frame('online','TẦNG 2 · PHỤC VỤ YÊU CẦU',900,95,710,1320)
    d.box('trigger','Yêu cầu tính nền','Theo hành vi hoặc thiếu tập ứng viên\nLịch định kỳ nếu được bật',70,180,610,115)
    d.box('data','Đọc dữ liệu và tổng hợp','Hồ sơ sở thích · Phổ biến · Đánh giá\nLưu hồ sơ tại PostgreSQL',70,360,610,115)
    d.box('score','Tính điểm và tạo tập ứng viên','Cá nhân: năm yếu tố + hệ số giá\nPhổ biến: tổng hợp riêng từ hành vi / số bán',70,540,610,130)
    d.box('cache','Lưu các tập ứng viên trên Redis','Tối đa 150 sản phẩm mỗi tập\nCá nhân: 7 giờ · Phổ biến: 15 phút',70,745,610,130,main=True)
    d.box('request','1. Nhận yêu cầu gợi ý','Trang chủ · Chi tiết · Sau thêm giỏ · Giỏ hàng\nTài khoản (nếu có) · Phiên · Ngữ cảnh',940,180,630,110)
    d.box('select','2. Chọn nguồn ứng viên','Ưu tiên tập cá nhân hợp lệ\nThiếu: nguồn phổ biến → danh mục dự phòng',940,365,630,110,main=True)
    d.box('augment','3. Bổ sung và hợp nhất theo ngữ cảnh','Chi tiết / giỏ: tối đa 40 ứng viên bổ sung\nHợp nhất theo mã sản phẩm, loại trùng',940,550,630,110)
    d.box('filter','4. Lọc điều kiện mua và tập loại trừ','Còn bán · Có biến thể còn hàng · Chưa mua\nLoại sản phẩm đang xem / đã có trong giỏ',940,735,630,110)
    d.box('session','5. Điều chỉnh điểm theo phiên','Tương tác gần đây + ngữ cảnh hiện tại',940,920,630,95)
    d.box('rank','6. Lựa chọn danh sách cuối','Chọn tham lam và giảm lặp nhóm\nỞ chi tiết / giỏ: phối hợp nguồn nền và ngữ cảnh',940,1085,630,110)
    d.box('result','7. Trả và hiển thị danh sách','Tối đa K sản phẩm, kèm thông tin nguồn\nGhi nhận hiển thị / nhấp khi đủ điều kiện',940,1265,630,110,main=True)
    for a,b in [('trigger','data'),('data','score'),('score','cache'),('request','select'),('select','augment'),('augment','filter'),('filter','session'),('session','rank'),('rank','result')]:d.wire(a,b)
    d.wire('cache','select',(1,.2),(0,.75),label='Đọc bộ đệm',labelbox=(725,560,170,50))
    d.text('refresh-note','Nếu thiếu tập cá nhân nhưng đã có hồ sơ hoặc hành vi,\nhệ thống có thể yêu cầu tính nền.\nYêu cầu hiện tại tiếp tục dùng nguồn dự phòng.',45,1090,680,160,font=23,align='left')
    d.text('ttl-note','Thời hạn bộ đệm không phải chu kỳ tính lại.\nKết quả mới được dùng ở lần truy xuất tiếp theo.',45,1300,680,105,font=22,align='left')
    d.text('role-note','Khách chưa đăng nhập sử dụng nguồn nền và ngữ cảnh; không có hồ sơ sở thích dài hạn gắn với tài khoản.',40,1450,1560,55,font=21)
    return d.finalize()


def cold_start():
    d=Flow('256-cold-start','2.5.6 · Người dùng mới và khách',1620,1640,'2.5.6')
    d.text('title','PHỤC VỤ GỢI Ý KHI THIẾU DỮ LIỆU CÁ NHÂN',30,15,1560,50,font=27,bold=True)
    d.box('request','Nhận yêu cầu gợi ý','Tài khoản (nếu có) · Phiên · Ngữ cảnh',570,105,480,95)
    d.box('identity','Đã đăng nhập?','',660,270,300,145,decision=True)
    d.box('account','Đọc tập ứng viên cá nhân','Kiểm tra dữ liệu bộ đệm hợp lệ',80,500,490,105)
    d.box('guest','Khách chưa đăng nhập','Không sử dụng hồ sơ dài hạn\nGiữ ngữ cảnh phiên / sản phẩm / giỏ nếu có',1050,500,490,115)
    d.box('ready','Có tập cá nhân\nhợp lệ?','',165,705,320,150,decision=True)
    d.box('missing','Chưa có tập cá nhân hợp lệ','Nếu đã có hồ sơ hoặc hành vi: yêu cầu tính nền\nKhông chờ hoàn tất trong yêu cầu hiện tại',650,715,470,125)
    d.box('personal','Dùng tập cá nhân','Có thể khai thác cả hồ sơ còn ít dữ liệu',80,1020,490,110,main=True)
    d.box('fallback','Dùng nguồn dự phòng','Nguồn phổ biến\nNếu thiếu: lấy từ danh mục sản phẩm',1050,1020,490,110,main=True)
    d.box('rank','Lọc sản phẩm và xếp hạng lại','Điều kiện mua · Tập loại trừ\nĐiều chỉnh theo phiên / ngữ cảnh · Giảm lặp',540,1260,540,125)
    d.box('result','Trả danh sách cho yêu cầu hiện tại','Kết quả tính nền được dùng ở lần đọc tiếp theo',540,1465,540,100,main=True)
    d.wire('request','identity')
    d.wire('identity','account',(0,.5),(.5,0),label='Có',labelbox=(465,360,90,40))
    d.wire('identity','guest',(1,.5),(.5,0),label='Không',labelbox=(1080,360,100,40))
    d.wire('account','ready')
    d.wire('ready','personal',(.5,1),(.5,0),label='Có',labelbox=(340,915,85,40))
    d.wire('ready','missing',(1,.5),(0,.5),label='Không',labelbox=(500,715,130,40))
    d.wire('missing','fallback',(.85,1),(.2,0))
    d.wire('guest','fallback',(.75,1),(.75,0))
    d.wire('personal','rank',(.5,1),(.15,0))
    d.wire('fallback','rank',(.5,1),(.85,0))
    d.wire('rank','result')
    return d.finalize()


def main():
    pages=[profile(),pipeline(),cold_start()]
    QA.mkdir(parents=True,exist_ok=True)
    targets={d.key+'.drawio' for d in pages}|{'2.5-he-thong-goi-y.drawio','00-goi-y-va-phan-luong-man-hinh.drawio'}
    stamp=str(time.time_ns())
    protected={p.name:hashlib.sha256(p.read_bytes()).hexdigest() for p in OUT.glob('*') if p.is_file() and p.name not in targets}
    for name in targets:(QA/(stamp+'-before-'+name)).write_bytes((OUT/name).read_bytes())
    for d in pages:
        E.ElementTree(d.xml()).write(OUT/(d.key+'.drawio'),encoding='utf-8',xml_declaration=True)
        svg=E.tostring(d.svg(),encoding='utf-8')
        doc=fitz.open(stream=svg,filetype='svg');scale=min(1,1800/d.width)
        doc[0].get_pixmap(matrix=fitz.Matrix(scale,scale)).save(QA/(d.key+'.png'));doc.close()
    master=E.parse(OUT/'00-goi-y-va-phan-luong-man-hinh.drawio')
    preserved=[E.tostring(x) for x in master.getroot() if x.get('id') not in {d.key for d in pages}]
    for d in pages:
        old=next(x for x in master.getroot() if x.get('id')==d.key)
        old.clear();old.attrib.update(id=d.key,name=d.name);old.append(d.model())
    master.write(OUT/'00-goi-y-va-phan-luong-man-hinh.drawio',encoding='utf-8',xml_declaration=True)
    aggregate=E.Element('mxfile',host='app.diagrams.net',type='device')
    for d in pages:aggregate.append(copy.deepcopy(next(x for x in master.getroot() if x.get('id')==d.key)))
    E.ElementTree(aggregate).write(OUT/'2.5-he-thong-goi-y.drawio',encoding='utf-8',xml_declaration=True)
    assert preserved==[E.tostring(x) for x in master.getroot() if x.get('id') not in {d.key for d in pages}]
    validation=[]
    for d in pages:
        single=E.parse(OUT/(d.key+'.drawio')).getroot()[0]
        combined=next(x for x in E.parse(OUT/'2.5-he-thong-goi-y.drawio').getroot() if x.get('id')==d.key)
        assert E.tostring(single)==E.tostring(combined)
        cs=combined.findall('.//mxCell');ids=[x.get('id') for x in cs];assert len(ids)==len(set(ids))
        for c in cs:
            assert c.get('parent','0') in ids
            if c.get('edge')=='1':assert c.get('source') in ids and c.get('target') in ids
        validation.append(dict(page=d.key,nodes=len(d.boxes),edges=len(d.edges),edge_table_collisions=0))
    for name,digest in protected.items():assert hashlib.sha256((OUT/name).read_bytes()).hexdigest()==digest,name
    (QA/'validation.json').write_text(json.dumps(dict(pages=validation,protected_files=len(protected),navigation_unchanged=True),ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps(validation,ensure_ascii=False))


if __name__=='__main__':main()

"""Editable logical DFD, one page; straight spokes and repeated logical stores."""
from pathlib import Path
from xml.etree import ElementTree as ET
import json
import math
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / 'docs/diagrams/dfd-20261119'
QA = ROOT / 'backups/dfd-20261119'
WIDTH, HEIGHT = 3440, 2160
nodes, flows, labels = {}, [], []
FONT = 'C:/Windows/Fonts/arial.ttf'
BOLD = 'C:/Windows/Fonts/arialbd.ttf'


def node(key, text, cx, cy, kind, code=None):
    w, h = (260, 170) if kind == 'process' else (230, 76)
    nodes[key] = dict(key=key, text=text, rect=(cx-w/2, cy-h/2, w, h),
                      kind=kind, code=code or key)
    return key


def center(key):
    x, y, w, h = nodes[key]['rect']
    return x+w/2, y+h/2


def port(key, toward, offset=0):
    cx, cy = center(key)
    tx, ty = toward
    dx, dy = tx-cx, ty-cy
    length = math.hypot(dx, dy)
    ux, uy = dx/length, dy/length
    nx, ny = -uy, ux
    _, _, w, h = nodes[key]['rect']
    ox, oy = nx*offset, ny*offset
    if nodes[key]['kind'] == 'process':
        a = ux*ux/(w/2)**2+uy*uy/(h/2)**2
        b = 2*(ox*ux/(w/2)**2+oy*uy/(h/2)**2)
        c = ox*ox/(w/2)**2+oy*oy/(h/2)**2-1
        t = (-b+math.sqrt(b*b-4*a*c))/(2*a)
    else:
        ts = []
        if abs(ux) > 1e-9:
            ts.append(((w/2 if ux > 0 else -w/2)-ox)/ux)
        if abs(uy) > 1e-9:
            ts.append(((h/2 if uy > 0 else -h/2)-oy)/uy)
        t = min(t for t in ts if t >= 0)
    return cx+ox+t*ux, cy+oy+t*uy


def flow(source, target, text, offset=0, main=False):
    # Opposite signs give geometrically parallel channels at the two ends.
    a = port(source, center(target), offset)
    b = port(target, center(source), -offset)
    flows.append(dict(key=f'f{len(flows)+1:02}', source=source, target=target,
                      text=text, a=a, b=b, main=main))


def pair(process, satellite, incoming, outgoing):
    # Distinct one-way arrows preserve a single data-flow name per direction.
    if incoming:
        flow(satellite,process,incoming,18 if outgoing else 0)
    if outgoing:
        flow(process,satellite,outgoing,18 if incoming else 0)


def satellite(process, suffix, text, slot, kind, code):
    cx, cy = center(process)
    dx, dy = dict(L=(-440, 0), R=(440, 0), T=(0, -365), B=(0, 365),
                  TL=(-365, -300), TR=(365, -300),
                  BL=(-365, 300), BR=(365, 300))[slot]
    return node(process+'-'+suffix, text, cx+dx, cy+dy, kind, code)


def attach(p, suffix, text, slot, kind, code, incoming=None, outgoing=None):
    s = satellite(p, suffix, text, slot, kind, code)
    pair(p, s, incoming, outgoing)


def build():
    for key, title, x, y in [
        ('p1', '1.0\nQuản lý\ntài khoản', 570, 550),
        ('p2', '2.0\nQuản lý và\ntra cứu sản phẩm', 1720, 550),
        ('p6', '6.0\nXử lý gợi ý\nsản phẩm', 2870, 550),
        ('p3', '3.0\nQuản lý giỏ hàng\nvà đặt hàng', 570, 1550),
        ('p4', '4.0\nXử lý\nthanh toán', 1720, 1550),
        ('p5', '5.0\nQuản lý đơn hàng\nvà sau mua', 2870, 1550),
    ]:
        node(key, title, x, y, 'process')

    attach('p1','buyer','E1 · Người mua\nGuest / Customer','L','entity','E1',
           'Thông tin đăng ký,\nđăng nhập, hồ sơ','Kết quả xác thực,\nthông tin tài khoản')
    attach('p1','google','E4 · Google\nIdentity','TL','entity','E4',
           'Khóa công khai\nxác minh danh tính','Yêu cầu khóa\nxác minh danh tính')
    attach('p1','mail','E6 · Dịch vụ\nthư điện tử','TR','entity','E6',
           'Kết quả tiếp nhận\nthư điện tử','Địa chỉ, nội dung\nthư xác minh / đặt lại')
    attach('p1','account','D1 · Tài khoản\nvà quyền truy cập','T','store','D1',
           'Danh tính, quyền,\nhồ sơ đã lưu','Hồ sơ, thông tin\nxác thực cập nhật')
    attach('p1','admin','E3 · Quản trị viên','R','entity','E3',
           'Thông tin quản lý\ntài khoản, quyền','Danh sách, trạng thái\ntài khoản')

    attach('p2','buyer','E1 · Người mua\nGuest / Customer','L','entity','E1',
           'Tiêu chí tra cứu,\nsản phẩm cần xem','Danh sách, chi tiết\nsản phẩm')
    attach('p2','admin','E3 · Quản trị viên','TL','entity','E3',
           'Dữ liệu hàng hóa,\nđiều chỉnh tồn kho','Thông tin hàng hóa,\nsố lượng tồn')
    attach('p2','cloud','E7 · Cloudinary','T','entity','E7',
           'Địa chỉ, kết quả\nlưu / xóa ảnh','Ảnh, thông tin\nlưu / xóa ảnh')
    attach('p2','catalog','D2 · Sản phẩm\nvà tồn kho','B','store','D2',
           'Thông tin hàng hóa,\ngiá, lượng khả dụng','Danh mục, biến thể,\nảnh, tồn kho cập nhật')

    attach('p6','buyer','E1 · Người mua\nGuest / Customer','T','entity','E1',
           'Ngữ cảnh, hành vi,\ntương tác hiển thị','Danh sách\nsản phẩm gợi ý')
    attach('p6','admin','E3 · Quản trị viên','TR','entity','E3',
           'Tiêu chí thống kê\nhiệu quả gợi ý','Số liệu hiển thị,\nnhấp, độ bao phủ')
    attach('p6','profile','D6 · Hồ sơ sở thích\nvà đo lường gợi ý','R','store','D6',
           'Hồ sơ, dữ liệu\nđo lường đã lưu','Hồ sơ tổng hợp,\nbản ghi đo lường')
    attach('p6','events','D5 · Lịch sử\nhành vi người dùng','BR','store','D5',
           'Lịch sử\ntương tác','Sự kiện hành vi\nđã kiểm tra')

    attach('p3','buyer','E1 · Người mua\nGuest / Customer','L','entity','E1',
           'Giỏ, địa chỉ chọn,\nthông tin đặt hàng','Thông tin giỏ,\nkết quả đặt hàng')
    attach('p3','cart','D3 · Giỏ hàng\nvà yêu thích','TL','store','D3',
           'Sản phẩm, biến thể,\nsố lượng đã chọn','Giỏ, danh sách\nyêu thích cập nhật')
    attach('p3','orders','D4 · Đơn hàng\nvà thanh toán','TR','store','D4',
           None,'Đơn, chi tiết,\nbản chụp giao dịch')
    attach('p3','catalog','D2 · Sản phẩm\nvà tồn kho','BL','store','D2',
           'Giá, trạng thái bán,\nlượng khả dụng','Số lượng\nđang giữ cập nhật')
    attach('p3','coupon','D8 · Mã giảm giá','BR','store','D8',
           'Điều kiện, lượt mã\ncòn sử dụng','Lượt dùng mã\nđã ghi nhận')
    attach('p3','mail','E6 · Dịch vụ\nthư điện tử','B','entity','E6',
           'Kết quả tiếp nhận\nthư điện tử','Địa chỉ, nội dung\nthư đơn hàng')

    attach('p4','orders','D4 · Đơn hàng\nvà thanh toán','T','store','D4',
           'Thông tin đơn,\ngiao dịch hiện có','Kết quả, trạng thái\ngiao dịch')
    attach('p4','buyer','E2 · Khách hàng\nđã đăng nhập','TL','entity','E2',
           'Thông tin tiếp tục /\nkiểm tra thanh toán','Đường dẫn, kết quả\nthanh toán')
    attach('p4','gateway','E5 · ZaloPay','B','entity','E5',
           'Kết quả khởi tạo,\ncallback / tra soát','Thông tin giao dịch,\ndữ liệu tra soát')

    attach('p5','buyer','E2 · Khách hàng\nđã đăng nhập','TL','entity','E2',
           'Tra cứu, hủy đơn,\ntrả hàng, đánh giá','Trạng thái đơn,\nkết quả sau mua')
    attach('p5','admin','E3 · Quản trị viên','TR','entity','E3',
           'Quyết định xử lý,\ntiêu chí thống kê','Đơn, yêu cầu sau mua,\nbáo cáo, thông báo')
    attach('p5','aftersale','D7 · Trả hàng\nvà đánh giá','R','store','D7',
           'Hồ sơ, trạng thái\nsau mua đã lưu','Hồ sơ trả, biên nhận,\nđánh giá cập nhật')
    attach('p5','catalog','D2 · Sản phẩm\nvà tồn kho','BL','store','D2',
           None,'Số lượng giao / trả,\nđánh giá tổng hợp')
    attach('p5','coupon','D8 · Mã giảm giá','BR','store','D8',
           None,'Lượt dùng mã hoàn lại\nkhi hủy / duyệt trả')
    attach('p5','orders','D4 · Đơn hàng\nvà thanh toán','B','store','D4',
           'Đơn, lịch sử,\nthông tin thanh toán','Trạng thái,\nlịch sử xử lý đơn')

    # Five legible cross-process data flows, with the corresponding slots kept free.
    flow('p1','p3','Danh tính khách hàng,\nthông tin địa chỉ', main=True)
    flow('p2','p6','Thuộc tính sản phẩm,\ngiá, khả năng bán', main=True)
    flow('p3','p4','Mã đơn, phương thức,\nsố tiền thanh toán', main=True)
    flow('p4','p5','Kết quả thanh toán\nđã xác minh', main=True)
    flow('p5','p6','Dữ liệu mua hàng,\nđánh giá hợp lệ', main=True)


def overlap(a,b,pad=0):
    return a[0] < b[0]+b[2]+pad and a[0]+a[2]+pad > b[0] and a[1] < b[1]+b[3]+pad and a[1]+a[3]+pad > b[1]


def segment_hits(a,b,rect,pad=0):
    x,y,w,h=rect; x-=pad; y-=pad; w+=2*pad; h+=2*pad
    # Open-interior segment/rectangle intersection (Liang-Barsky).
    lo,hi=0.00001,.99999
    for base,delta,minv,maxv in [(a[0],b[0]-a[0],x,x+w),(a[1],b[1]-a[1],y,y+h)]:
        if abs(delta)<1e-9:
            if not minv<base<maxv:return False
        else:
            t1,t2=sorted(((minv-base)/delta,(maxv-base)/delta))
            lo=max(lo,t1); hi=min(hi,t2)
            if lo>=hi:return False
    return True


def place_labels():
    for f in sorted(flows,key=lambda x:not x['main']):
        a,b=f['a'],f['b']; dx,dy=b[0]-a[0],b[1]-a[1]
        length=math.hypot(dx,dy); nx,ny=-dy/length,dx/length
        font=20 if f['main'] else 18
        ft=ImageFont.truetype(FONT,font)
        w=max(ft.getlength(s) for s in f['text'].splitlines())+16
        h=len(f['text'].splitlines())*(font+5)+10
        choices=[]
        for t in [.5,.42,.58,.32,.68,.22,.78]:
            for off in [0,30,-30,48,-48,65,-65,90,-90,115,-115]:
                cx=a[0]+dx*t+nx*off;cy=a[1]+dy*t+ny*off
                r=(cx-w/2,cy-h/2,w,h)
                score=sum(5000 for n in nodes.values() if overlap(r,n['rect'],5))
                score+=sum(1500 for q in labels if overlap(r,q['rect'],5))
                score+=sum(75 for e in flows if e is not f and segment_hits(e['a'],e['b'],r,2))
                score+=abs(t-.5)*10+abs(off)*.03
                if r[0]<20 or r[1]<110 or r[0]+w>WIDTH-20 or r[1]+h>HEIGHT-175:score+=10000
                choices.append((score,r))
        score,rect=min(choices,key=lambda v:v[0])
        labels.append(dict(key=f['key']+'-label',text=f['text'],rect=rect,font=font,score=score))


def write_xml():
    root=ET.Element('mxfile',host='app.diagrams.net',type='device')
    page=ET.SubElement(root,'diagram',id='dfd-muc-dinh',name='DFD mức đỉnh')
    model=ET.SubElement(page,'mxGraphModel',dx=str(WIDTH),dy=str(HEIGHT),grid='0',guides='1',
                        page='0',pageScale='1',pageWidth=str(WIDTH),pageHeight=str(HEIGHT),
                        math='0',shadow='0',background='#ffffff')
    graph=ET.SubElement(model,'root');ET.SubElement(graph,'mxCell',id='0');ET.SubElement(graph,'mxCell',id='1',parent='0')
    def geom(cell,r):
        x,y,w,h=r
        ET.SubElement(cell,'mxGeometry',x=str(round(x,3)),y=str(round(y,3)),width=str(round(w,3)),height=str(round(h,3)),attrib={'as':'geometry'})
    for f in flows:
        a,b=f['a'],f['b'];sx,sy,sw,sh=nodes[f['source']]['rect'];tx,ty,tw,th=nodes[f['target']]['rect']
        style=('edgeStyle=none;rounded=0;html=0;strokeColor=#475569;strokeWidth=1.5;'
               f'startArrow={"open" if f.get("duplex") else "none"};endArrow=open;endSize=10;startSize=10;endFill=0;startFill=0;jumpStyle=arc;jumpSize=8;'
               f'exitX={(a[0]-sx)/sw};exitY={(a[1]-sy)/sh};exitPerimeter=0;'
               f'entryX={(b[0]-tx)/tw};entryY={(b[1]-ty)/th};entryPerimeter=0;')
        cell=ET.SubElement(graph,'mxCell',id=f['key'],edge='1',parent='1',source=f['source'],target=f['target'],style=style)
        ET.SubElement(cell,'mxGeometry',relative='1',attrib={'as':'geometry'})
    def vertex(key,text,r,style):
        cell=ET.SubElement(graph,'mxCell',id=key,value=text,vertex='1',parent='1',style=style);geom(cell,r)
    base='whiteSpace=wrap;html=0;fontFamily=Arial;fontColor=#172b4d;align=center;verticalAlign=middle;spacing=6;'
    for n in nodes.values():
        if n['kind']=='process':style='ellipse;fillColor=#eaf2fb;strokeColor=#475569;strokeWidth=1.6;fontSize=23;fontStyle=1;'
        elif n['kind']=='store':style='shape=partialRectangle;top=1;bottom=1;left=0;right=0;fillColor=#ffffff;strokeColor=#475569;strokeWidth=1.5;fontSize=20;fontStyle=1;'
        else:style='rounded=0;fillColor=#ffffff;strokeColor=#64748b;strokeWidth=1.3;fontSize=20;'
        vertex(n['key'],n['text'],n['rect'],base+style)
    for l in labels:
        vertex(l['key'],l['text'],l['rect'],base+f'text;strokeColor=none;fillColor=#ffffff;fontSize={l["font"]};spacing=2;')
    vertex('title','BIỂU ĐỒ LUỒNG DỮ LIỆU MỨC ĐỈNH',(250,25,WIDTH-500,50),base+'text;strokeColor=none;fillColor=none;fontSize=30;fontStyle=1;')
    vertex('subtitle','Hệ thống thương mại điện tử thời trang và gợi ý sản phẩm',(450,79,WIDTH-900,35),base+'text;strokeColor=none;fillColor=none;fontSize=22;')
    legend=[
        'CHÚ THÍCH: Bầu dục = tiến trình; chữ nhật = tác nhân ngoài; hai đường song song = kho dữ liệu; mũi tên = chiều dữ liệu.',
        'Ký hiệu lặp cùng mã E / D là cùng một tác nhân / kho dữ liệu, được đặt lại để rút ngắn đường nối; không phải các hệ thống độc lập.',
        'E1 gồm Guest / Customer; đặt đơn cần đăng nhập. E2 là khách đã đăng nhập; gợi ý Guest theo ngữ cảnh, chưa có hồ sơ tài khoản.',
    ]
    for i,text in enumerate(legend):
        vertex('legend'+str(i),text,(80,2020+i*36,WIDTH-160,32),base+'text;strokeColor=none;fillColor=none;fontSize=20;')
    ET.indent(root)
    (OUT/'2.2.1-dfd-muc-dinh.drawio').write_bytes(ET.tostring(root,encoding='utf-8',xml_declaration=True))


def render():
    im=Image.new('RGB',(WIDTH,HEIGHT),'white');d=ImageDraw.Draw(im)
    def text(t,r,size=20,bold=False):
        x,y,w,h=r;ft=ImageFont.truetype(BOLD if bold else FONT,size)
        d.multiline_text((x+w/2,y+h/2),t,font=ft,fill='#172b4d',anchor='mm',align='center',spacing=5)
    text('BIỂU ĐỒ LUỒNG DỮ LIỆU MỨC ĐỈNH',(250,25,WIDTH-500,50),30,True)
    text('Hệ thống thương mại điện tử thời trang và gợi ý sản phẩm',(450,79,WIDTH-900,35),22)
    for f in flows:
        a,b=f['a'],f['b'];d.line([a,b],fill='#475569',width=2)
        dx,dy=b[0]-a[0],b[1]-a[1];length=math.hypot(dx,dy);ux,uy=dx/length,dy/length
        for side in [-1,1]:d.line([b,(b[0]-ux*11-uy*side*5,b[1]-uy*11+ux*side*5)],fill='#475569',width=2)
        if f.get('duplex'):
            for side in [-1,1]:d.line([a,(a[0]+ux*11-uy*side*5,a[1]+uy*11+ux*side*5)],fill='#475569',width=2)
    for n in nodes.values():
        x,y,w,h=n['rect'];r=(x,y,x+w,y+h)
        if n['kind']=='process':d.ellipse(r,fill='#eaf2fb',outline='#475569',width=2)
        elif n['kind']=='store':
            d.rectangle(r,fill='white');d.line([(x,y),(x+w,y)],fill='#475569',width=2);d.line([(x,y+h),(x+w,y+h)],fill='#475569',width=2)
        else:d.rectangle(r,fill='white',outline='#64748b',width=2)
        text(n['text'],n['rect'],23 if n['kind']=='process' else 20,n['kind']!='entity')
    for l in labels:
        x,y,w,h=l['rect'];d.rectangle((x,y,x+w,y+h),fill='white');text(l['text'],l['rect'],l['font'])
    for i,t in enumerate([
        'CHÚ THÍCH: Bầu dục = tiến trình; chữ nhật = tác nhân; hai đường song song = kho dữ liệu; mũi tên = chiều dữ liệu.',
        'Ký hiệu lặp cùng mã E / D là cùng một tác nhân / kho dữ liệu, được đặt lại để rút ngắn đường nối.',
        'E1: Guest / Customer. E2: khách đã đăng nhập. DFD không biểu diễn thứ tự màn hình.',
    ]):text(t,(80,2020+i*36,WIDTH-160,32),20)
    im.save(QA/'preview.png')
    im.resize((1720,1080)).save(QA/'overview.png')


def validate():
    hits=[]
    for f in flows:
        assert nodes[f['source']]['kind']=='process' or nodes[f['target']]['kind']=='process'
        assert f['text'].strip()
        for key,n in nodes.items():
            if key not in (f['source'],f['target']) and segment_hits(f['a'],f['b'],n['rect'],3):hits.append((f['key'],key))
    label_hits=[(l['key'],n['key']) for l in labels for n in nodes.values() if overlap(l['rect'],n['rect'])]
    overlaps=[(a['key'],b['key']) for i,a in enumerate(labels) for b in labels[i+1:] if overlap(a['rect'],b['rect'])]
    processes=[n for n in nodes.values() if n['kind']=='process']
    for p in processes:
        assert any(f['target']==p['key'] or (f.get('duplex') and f['source']==p['key']) for f in flows)
        assert any(f['source']==p['key'] or (f.get('duplex') and f['target']==p['key']) for f in flows)
    assert not hits, hits
    assert not label_hits, label_hits
    assert not overlaps, overlaps
    ET.parse(OUT/'2.2.1-dfd-muc-dinh.drawio')
    result=dict(processes=len(processes),flows=len(flows),logical_stores=sorted({n['code'] for n in nodes.values() if n['kind']=='store'}),
                edge_node_collisions=hits,label_node_collisions=label_hits,label_overlaps=overlaps)
    (OUT/'validation.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf-8')
    (OUT/'data-flows.json').write_text(json.dumps(flows,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps(result,ensure_ascii=False))


if __name__=='__main__':
    OUT.mkdir(parents=True,exist_ok=True);QA.mkdir(parents=True,exist_ok=True)
    build();place_labels();write_xml();render();validate()

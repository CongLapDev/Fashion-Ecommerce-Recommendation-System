"""Six editable child DFD pages, retaining the existing parent interface flows."""
from copy import deepcopy
from pathlib import Path
from xml.etree import ElementTree as ET
import hashlib
import json
import math
from PIL import Image, ImageDraw, ImageFont
import build_dfd_level_top as base

ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'docs/diagrams/dfd-20261119'
QA=ROOT/'backups/dfd-details-20261119'
TARGET=OUT/'2.2.1-dfd-muc-duoi-dinh.drawio'

SPECS=[
 dict(parent='p1',title='Tài khoản và quyền truy cập',
      children=[('1.1','Tiếp nhận đăng ký,\nhồ sơ và khôi phục'),('1.2','Xác minh danh tính\nvà cấp phiên truy cập'),
                ('1.3','Xử lý thư xác minh\nvà khôi phục'),('1.4','Quản lý tài khoản\nvà quyền')],
      positions=[0,1,3,4],
      mapping={'f01':'1.1','f02':'1.2','f03':'1.2','f04':'1.2','f05':'1.3','f06':'1.3',
               'f07':'1.2','f08':'1.1','f09':'1.4','f10':'1.4','f54':'1.2'},
      internal=[('1.1','1.2','Thông tin tài khoản,\nthông tin đăng nhập'),('1.2','1.1','Danh tính, điều kiện\ncập nhật đã xác minh'),
                ('1.1','1.3','Địa chỉ email,\nmục đích xác minh / đặt lại')],
      stores=[('1.3','p1-account','Thông tin tài khoản,\nyêu cầu xác minh đã lưu','Token xác minh / đặt lại\nvà trạng thái sử dụng'),
              ('1.4','p1-account','Danh sách tài khoản,\nquyền và trạng thái','Quyền, trạng thái\nvà lịch sử cập nhật')],
      note='Dữ liệu đăng nhập được xác minh trước khi cấp phiên; quản lý quyền không cho phép tự đăng ký thành Admin.'),
 dict(parent='p2',title='Sản phẩm, hình ảnh và tồn kho',
      children=[('2.1','Tra cứu và cung cấp\nthông tin sản phẩm'),('2.2','Quản lý danh mục,\nsản phẩm và biến thể'),
                ('2.3','Quản lý hình ảnh\nsản phẩm'),('2.4','Tra cứu và\nđiều chỉnh tồn kho')],
      positions=[0,1,4,3],
      mapping={'f11':'2.1','f12':'2.1','f13':'2.2','f14':'2.4','f15':'2.3','f16':'2.3',
               'f17':'2.1','f18':'2.2','f55':'2.1'},
      split={'f13':[('2.2','Dữ liệu danh mục,\nsản phẩm và biến thể'),('2.4','Yêu cầu điều chỉnh\nsố lượng tồn kho')],
             'f14':[('2.2','Thông tin hàng hóa,\nkết quả quản lý sản phẩm'),('2.4','Số lượng tồn,\nkết quả điều chỉnh kho')]},
      internal=[('2.2','2.3','Ảnh và tham chiếu\nsản phẩm cần quản lý'),('2.3','2.2','Địa chỉ ảnh,\ntham chiếu tài nguyên'),
                ('2.2','2.4','Thông tin biến thể,\nyêu cầu điều chỉnh kho')],
      stores=[('2.2','p2-catalog','Danh mục, thương hiệu,\nbiến thể hiện có',None),
              ('2.3','p2-catalog','Thông tin ảnh,\nsản phẩm liên quan','Địa chỉ ảnh,\nthứ tự và ảnh đại diện'),
              ('2.4','p2-catalog','Số lượng thực tế,\nsố lượng đang giữ','Số lượng và ngưỡng\ncảnh báo cập nhật')],
      note='Một sản phẩm có nhiều biến thể; tồn kho được kiểm soát theo biến thể. Luồng dữ liệu không biểu diễn thứ tự màn hình.'),
 dict(parent='p3',title='Giỏ hàng và đặt hàng',
      children=[('3.1','Quản lý giỏ hàng\nvà danh sách yêu thích'),('3.2','Kiểm tra thông tin\nvà điều kiện đặt hàng'),
                ('3.3','Giữ hàng và\nxác định ưu đãi'),('3.4','Lập đơn hàng\nvà thông báo kết quả')],
      positions=[0,1,4,3],
      mapping={'f27':'3.1','f28':'3.4','f29':'3.1','f30':'3.1','f31':'3.4','f32':'3.2',
               'f33':'3.3','f34':'3.3','f35':'3.3','f36':'3.4','f37':'3.4','f54':'3.2','f56':'3.4'},
      internal=[('3.1','3.2','Nội dung giỏ, địa chỉ,\nthông tin đặt hàng'),('3.2','3.3','Biến thể, số lượng,\ngiá đã kiểm tra'),
                ('3.3','3.4','Dữ liệu giữ hàng,\ngiảm giá và tổng tiền'),('3.1','3.4','Thông tin giỏ,\nkết quả cập nhật giỏ')],
      stores=[('3.4','p3-cart',None,'Nội dung giỏ\nsau khi tạo đơn')],
      note='Guest quản lý giỏ; đặt đơn cần đăng nhập. Giá được kiểm tra phía máy chủ; dữ liệu giữ hàng, mã và đơn được phối hợp trong giao dịch.'),
 dict(parent='p4',title='Thanh toán và xác minh kết quả',
      children=[('4.1','Khởi tạo giao dịch\nthanh toán'),('4.2','Xác minh dữ liệu\nphản hồi thanh toán'),
                ('4.3','Tiếp tục thanh toán\nvà tra soát'),('4.4','Ghi nhận và cung cấp\nkết quả thanh toán')],
      positions=[0,1,3,4],
      mapping={'f38':'4.1','f39':'4.4','f40':'4.3','f41':'4.4','f42':'4.2','f43':'4.1','f56':'4.1','f57':'4.4'},
      split={'f42':[('4.1','Kết quả khởi tạo\ngiao dịch'),('4.2','Dữ liệu callback\nthanh toán'),('4.3','Kết quả tra soát\ngiao dịch')],
             'f43':[('4.1','Thông tin khởi tạo\ngiao dịch'),('4.3','Thông tin tra soát\ngiao dịch')]},
      internal=[('4.1','4.2','Tham chiếu giao dịch,\nsố tiền cần đối chiếu'),('4.2','4.4','Kết quả đã xác minh,\nthông tin giao dịch'),
                ('4.3','4.4','Đường dẫn tiếp tục\nthanh toán'),('4.3','4.2','Kết quả tra soát\ncần xác minh')],
      stores=[('4.1','p4-orders',None,'Tham chiếu và\nthông tin giao dịch tạo mới'),
              ('4.2','p4-orders','Tham chiếu, số tiền,\ntrạng thái hiện tại',None),
              ('4.3','p4-orders','Giao dịch chờ,\nđường dẫn thanh toán',None)],
      note='Luồng với ZaloPay được kế thừa từ tiến trình 4.0; xác minh bao gồm đối chiếu tham chiếu, số tiền và trạng thái, xử lý phản hồi lặp.'),
 dict(parent='p5',title='Đơn hàng, trả hàng và đánh giá',
      children=[('5.1','Tiếp nhận yêu cầu\nvà tra cứu đơn hàng'),('5.2','Xử lý trạng thái\nvà hủy đơn hàng'),
                ('5.3','Tiếp nhận và\nxét duyệt trả hàng'),('5.4','Ghi nhận và\nkiểm duyệt đánh giá'),
                ('5.5','Tổng hợp kết quả,\nbáo cáo và thông báo')],
      positions=[0,1,2,3,4],
      mapping={'f44':'5.1','f45':'5.5','f46':'5.2','f47':'5.5','f48':'5.3','f49':'5.3',
               'f50':'5.2','f51':'5.3','f52':'5.1','f53':'5.5','f57':'5.2','f58':'5.5'},
      split={'f44':[('5.1','Thông tin tra cứu\nđơn hàng'),('5.2','Yêu cầu hủy đơn'),('5.3','Yêu cầu trả hàng,\nlý do và tham chiếu đơn'),('5.4','Thông tin đánh giá,\nđơn và sản phẩm')],
             'f46':[('5.2','Quyết định xử lý\ntrạng thái / hủy đơn'),('5.3','Quyết định xét duyệt\nyêu cầu trả hàng'),
                    ('5.4','Quyết định kiểm duyệt\nđánh giá'),('5.5','Tiêu chí thống kê\nvà theo dõi nghiệp vụ')],
             'f48':[('5.3','Hồ sơ trả hàng,\nbiên nhận đã lưu'),('5.4','Đánh giá đã có,\ntrạng thái kiểm duyệt')],
             'f49':[('5.3','Hồ sơ trả, biên nhận,\nquyết định cập nhật'),('5.4','Nội dung và trạng thái\nđánh giá cập nhật')],
             'f50':[('5.2','Số lượng giao /\ngiải phóng lượng giữ'),('5.3','Số lượng hoàn kho\ntheo hồ sơ đã duyệt'),('5.4','Điểm và số lượt\nđánh giá hợp lệ')],
             'f51':[('5.2','Lượt dùng mã hoàn lại\nkhi hủy đơn'),('5.3','Lượt dùng mã hoàn lại\nkhi duyệt trả')]},
      internal=[('5.1','5.2','Thông tin đơn,\nyêu cầu xử lý / hủy'),('5.1','5.4','Thông tin đánh giá,\nđơn và người mua'),
                ('5.2','5.3','Thông tin đơn đã giao,\ntrạng thái thanh toán'),('5.2','5.5','Trạng thái đơn,\ndữ liệu mua hàng'),
                ('5.4','5.5','Đánh giá hợp lệ,\nkết quả kiểm duyệt')],
      stores=[('5.5','p5-orders','Thông tin đơn,\nlịch sử và thanh toán',None),
              ('5.5','p5-aftersale','Hồ sơ trả, biên nhận,\nđánh giá và kết quả xử lý',None)],
      note='Trả hàng theo toàn bộ đơn đã trả tiền, trong 7 ngày từ giao thành công; duyệt hoàn kho/lượt mã. Chưa có hoàn tiền ZaloPay tự động.'),
 dict(parent='p6',title='Hành vi, hồ sơ và danh sách gợi ý',
      children=[('6.1','Tiếp nhận và\nkiểm tra hành vi'),('6.2','Xây dựng hồ sơ\nsở thích người dùng'),
                ('6.3','Chấm điểm và tạo\ntập ứng viên'),('6.4','Lọc và xếp hạng\ntheo ngữ cảnh'),
                ('6.5','Ghi nhận hiển thị\nvà tương tác gợi ý'),('6.6','Tổng hợp chỉ số\nhiệu quả gợi ý')],
      positions=[0,1,2,5,4,3],
      mapping={'f19':'6.1','f20':'6.4','f21':'6.6','f22':'6.6','f23':'6.2','f24':'6.2',
               'f25':'6.2','f26':'6.1','f55':'6.3','f58':'6.1'},
      split={'f19':[('6.1','Dữ liệu hành vi\nngười dùng'),('6.4','Ngữ cảnh phiên,\nsản phẩm và giỏ hàng'),('6.5','Dữ liệu hiển thị\nvà nhấp sản phẩm')],
             'f23':[('6.2','Hồ sơ sở thích\nđã lưu'),('6.6','Hồ sơ và dữ liệu\nđo lường đã lưu')],
             'f24':[('6.2','Hồ sơ sở thích\nđã tổng hợp'),('6.5','Bản ghi đo lường\nđã kiểm tra')],
             'f25':[('6.2','Lịch sử tương tác\nđến thời điểm tính'),('6.4','Lịch sử mua\nvà tương tác liên quan')],
             'f55':[('6.3','Thuộc tính sản phẩm,\ngiá và đánh giá'),('6.4','Trạng thái bán,\nkhả năng còn hàng')]},
      internal=[('6.1','6.2','Hành vi hợp lệ\nđến thời điểm tính'),('6.2','6.3','Sở thích danh mục,\nthương hiệu và giá'),
                ('6.3','6.4','Ứng viên cá nhân\nhoặc nguồn dự phòng'),('6.4','6.5','Thông tin lần gợi ý,\nnguồn và vị trí hiển thị'),
                ('6.5','6.6','Dữ liệu đo lường\nđã kiểm tra')],
      stores=[],
      note='Tập ứng viên là dữ liệu dẫn xuất trong tiến trình 6.3, không phải kho gốc mới; Guest dùng nguồn nền/ngữ cảnh, chưa có hồ sơ dài hạn riêng.'),
]


def activate(nodes,flows,labels,width):
    base.nodes,base.flows,base.labels=nodes,flows,labels
    base.WIDTH,base.HEIGHT=width,2330


def build_parent():
    activate({},[],[],3440)
    base.build()
    # Guard against silently ignoring manual changes in the parent Draw.io file.
    actual=ET.parse(OUT/'2.2.1-dfd-muc-dinh.drawio')
    cells={c.get('id'):c for c in actual.findall('.//mxCell')}
    for f in base.flows:
        c=cells[f['key']]
        assert (c.get('source'),c.get('target'))==(f['source'],f['target']),f['key']
        assert cells[f['key']+'-label'].get('value')==f['text'],f['key']
    return deepcopy(base.nodes),deepcopy(base.flows)


def position(index):
    return 620+(index%3)*1220,600+(index//3)*1100


def slot_candidates(cx,cy):
    for scale in (1,1.08,.92):
        for slot,(dx,dy) in dict(T=(0,-390),B=(0,390),L=(-465,0),R=(465,0),
                                TL=(-380,-310),TR=(380,-310),BL=(-380,310),BR=(380,310)).items():
            yield slot,(cx+dx*scale,cy+dy*scale)


def add_satellite(stage,original,parent_nodes,boundary_edges):
    original_node=parent_nodes[original]
    key=stage+'--'+original
    if key in base.nodes:return key
    logical=original_node['code']
    kind=original_node['kind']
    if kind=='process':
        kind='boundary'
        label=original_node['text']+'\n(ngoài phạm vi trang)'
    else:label=original_node['text']
    cx,cy=base.center(stage)
    choices=[]
    for slot,(x,y) in slot_candidates(cx,cy):
        w,h=(240,110) if kind=='boundary' else (240,80)
        rect=(x-w/2,y-h/2,w,h)
        if rect[0]<15 or rect[0]+w>base.WIDTH-15 or rect[1]<125 or rect[1]+h>base.HEIGHT-180:continue
        score=sum(100000 for n in base.nodes.values() if base.overlap(rect,n['rect'],28))
        score+=sum(10000 for e in base.flows if base.segment_hits(e['a'],e['b'],rect,10))
        # Check candidate spokes before accepting this satellite.
        base.nodes[key]=dict(key=key,text=label,rect=rect,kind=kind,code=logical)
        for direction in boundary_edges:
            a=base.port(stage,(x,y),18 if direction=='out' else -18)
            b=base.port(key,(cx,cy),-18 if direction=='out' else 18)
            score+=sum(10000 for k,n in base.nodes.items() if k not in (stage,key) and base.segment_hits(a,b,n['rect'],6))
        del base.nodes[key]
        preference=(0 if kind=='store' and slot in ('T','B') else 3)
        choices.append((score+preference,rect))
    if not choices:raise ValueError((stage,original,'no slots'))
    score,rect=min(choices,key=lambda v:v[0])
    if score>=10000:raise ValueError((stage,original,'blocked slot',score))
    base.nodes[key]=dict(key=key,text=label,rect=rect,kind=kind,code=logical)
    return key


def wrap_text(s,width,font):
    ft=ImageFont.truetype(base.FONT,font)
    out=[]
    for line in s.splitlines():
        current=''
        for word in line.split():
            candidate=(current+' '+word).strip()
            if current and ft.getlength(candidate)>width:
                out.append(current);current=word
            else:current=candidate
        out.append(current)
    return '\n'.join(out)


def create_page(spec,pnodes,pflows):
    width=2460 if max(spec['positions'])<=4 and 2 not in spec['positions'] else 3680
    activate({},[],[],width)
    for (key,title),index in zip(spec['children'],spec['positions']):
        x,y=position(index)
        base.node(key,key+'\n'+title,x,y,'process',key)
    for source,target,label in spec['internal']:
        reverse=any(s==target and t==source for s,t,_ in spec['internal'])
        base.flow(source,target,label,18 if reverse else 0,True)
        base.flows[-1]['scope']='internal'

    grouped={}
    for f in pflows:
        parent=spec['parent']
        if parent not in (f['source'],f['target']):continue
        outgoing=f['source']==parent
        other=f['target'] if outgoing else f['source']
        parts=spec.get('split',{}).get(f['key'],[(spec['mapping'][f['key']],f['text'])])
        for stage,label in parts:
            expanded=deepcopy(f);expanded['parent_text']=f['text'];expanded['text']=label
            grouped.setdefault((stage,other),[]).append((outgoing,expanded))
    extras=[]
    for stage,other,read,write in spec['stores']:
        for outgoing,label in ((False,read),(True,write)):
            if label:
                extras.append((stage,other,outgoing,label))
                grouped.setdefault((stage,other),[])
    # Place most constrained stages and satellites with both directions first.
    groups=sorted(grouped,key=lambda g:(-sum(1 for k in grouped if k[0]==g[0]),-len(grouped[g])))
    for stage,other in groups:
        directions=['out' if v[0] else 'in' for v in grouped[(stage,other)]]
        directions += ['out' if out else 'in' for s,o,out,_ in extras if (s,o)==(stage,other)]
        sat=add_satellite(stage,other,pnodes,directions)
        duplex='out' in directions and 'in' in directions
        for outgoing,f in grouped[(stage,other)]:
            source,target=(stage,sat) if outgoing else (sat,stage)
            base.flow(source,target,f['text'],18 if duplex else 0)
            base.flows[-1].update(scope='parent',parent_flow=f['key'],parent_text=f.get('parent_text',f['text']),parent_source=f['source'],parent_target=f['target'])
        for s,o,outgoing,label in extras:
            if (s,o)!=(stage,other):continue
            source,target=(stage,sat) if outgoing else (sat,stage)
            base.flow(source,target,label,18 if duplex else 0)
            base.flows[-1].update(scope='store_detail')

    # Derive data dispatch explicitly where an aggregate parent flow covers several child purposes.
    # Store reads are internal details of the same eight parent logical stores.
    base.place_labels()
    return dict(spec=spec,nodes=deepcopy(base.nodes),flows=deepcopy(base.flows),labels=deepcopy(base.labels),width=width,height=base.HEIGHT)


def xml_page(page):
    spec=page['spec'];width=page['width'];height=page['height']
    d=ET.Element('diagram',id='dfd-detail-'+spec['parent'],name=spec['parent'][1:]+'. '+spec['title'])
    model=ET.SubElement(d,'mxGraphModel',dx=str(width),dy=str(height),grid='0',guides='1',page='0',pageWidth=str(width),pageHeight=str(height),background='#ffffff',math='0',shadow='0')
    graph=ET.SubElement(model,'root');ET.SubElement(graph,'mxCell',id='0');ET.SubElement(graph,'mxCell',id='1',parent='0')
    def vertex(key,text,rect,style):
        c=ET.SubElement(graph,'mxCell',id=key,value=text,style=style,vertex='1',parent='1')
        x,y,w,h=rect
        ET.SubElement(c,'mxGeometry',x=str(round(x,3)),y=str(round(y,3)),width=str(round(w,3)),height=str(round(h,3)),attrib={'as':'geometry'})
    for f in page['flows']:
        a,b=f['a'],f['b'];sx,sy,sw,sh=page['nodes'][f['source']]['rect'];tx,ty,tw,th=page['nodes'][f['target']]['rect']
        style=('edgeStyle=none;rounded=0;html=0;strokeColor=#475569;strokeWidth=1.5;startArrow=none;endArrow=open;endFill=0;endSize=10;'
               f'exitX={(a[0]-sx)/sw};exitY={(a[1]-sy)/sh};exitPerimeter=0;entryX={(b[0]-tx)/tw};entryY={(b[1]-ty)/th};entryPerimeter=0;')
        c=ET.SubElement(graph,'mxCell',id=f['key'],source=f['source'],target=f['target'],edge='1',parent='1',style=style)
        ET.SubElement(c,'mxGeometry',relative='1',attrib={'as':'geometry'})
    common='whiteSpace=wrap;html=0;fontFamily=Arial;fontColor=#172b4d;align=center;verticalAlign=middle;spacing=5;'
    for n in page['nodes'].values():
        kind=n['kind']
        if kind=='process':shape='ellipse;fillColor=#eaf2fb;strokeWidth=1.6;fontSize=23;fontStyle=1;'
        elif kind=='store':shape='shape=partialRectangle;left=0;right=0;top=1;bottom=1;fillColor=#ffffff;strokeWidth=1.5;fontSize=20;fontStyle=1;'
        else:shape='rounded=0;fillColor=#ffffff;strokeWidth=1.3;fontSize=19;'+('dashed=1;dashPattern=5 4;' if kind=='boundary' else '')
        vertex(n['key'],n['text'],n['rect'],common+'strokeColor=#475569;'+shape)
    for l in page['labels']:
        vertex(l['key'],l['text'],l['rect'],common+f'text;strokeColor=none;fillColor=#ffffff;fontSize={l["font"]};spacing=2;')
    title=f'DFD MỨC DƯỚI ĐỈNH — {spec["parent"][1:]}.0 {spec["title"].upper()}'
    vertex('title',title,(100,25,width-200,65),common+'text;strokeColor=none;fillColor=none;fontSize=29;fontStyle=1;')
    legend=[
        'Bầu dục: tiến trình con; chữ nhật: tác nhân; hai đường song song: kho. Ô nét đứt: tiến trình khác ngoài phạm vi phân rã.',
        'Ký hiệu lặp cùng mã E / D chỉ cùng một đối tượng. Mũi tên thể hiện dữ liệu; không phải thứ tự thao tác hay luồng điều khiển.',
        spec['note']]
    for i,t in enumerate(legend):vertex('note'+str(i),wrap_text(t,width-200,20),(80,height-160+i*44,width-160,42),common+'text;strokeColor=none;fillColor=none;fontSize=20;')
    return d


def preview(page):
    im=Image.new('RGB',(page['width'],page['height']),'white');draw=ImageDraw.Draw(im)
    def text(value,rect,size,bold=False):
        x,y,w,h=rect;ft=ImageFont.truetype(base.BOLD if bold else base.FONT,size)
        draw.multiline_text((x+w/2,y+h/2),value,font=ft,fill='#172b4d',anchor='mm',align='center',spacing=5)
    spec=page['spec'];w,h=page['width'],page['height']
    text('DFD MỨC DƯỚI ĐỈNH — '+spec['parent'][1:]+'.0 '+spec['title'].upper(),(100,25,w-200,65),29,True)
    for f in page['flows']:
        a,b=f['a'],f['b'];draw.line([a,b],fill='#475569',width=2)
        dx,dy=b[0]-a[0],b[1]-a[1];mag=math.hypot(dx,dy);ux,uy=dx/mag,dy/mag
        for side in (-1,1):draw.line([b,(b[0]-ux*11-uy*side*5,b[1]-uy*11+ux*side*5)],fill='#475569',width=2)
    for n in page['nodes'].values():
        x,y,nw,nh=n['rect'];box=(x,y,x+nw,y+nh);kind=n['kind']
        if kind=='process':draw.ellipse(box,fill='#eaf2fb',outline='#475569',width=2)
        elif kind=='store':
            draw.rectangle(box,fill='white');draw.line([(x,y),(x+nw,y)],fill='#475569',width=2);draw.line([(x,y+nh),(x+nw,y+nh)],fill='#475569',width=2)
        elif kind=='boundary':
            draw.rectangle(box,fill='white')
            for a,b in [((x,y),(x+nw,y)),((x+nw,y),(x+nw,y+nh)),((x+nw,y+nh),(x,y+nh)),((x,y+nh),(x,y))]:
                length=math.dist(a,b)
                for start in range(0,int(length),15):
                    end=min(start+9,length)
                    aa=(a[0]+(b[0]-a[0])*start/length,a[1]+(b[1]-a[1])*start/length)
                    bb=(a[0]+(b[0]-a[0])*end/length,a[1]+(b[1]-a[1])*end/length)
                    draw.line([aa,bb],fill='#475569',width=2)
        else:draw.rectangle(box,fill='white',outline='#475569',width=2)
        text(n['text'],n['rect'],23 if kind=='process' else 20,kind in ('process','store'))
    for l in page['labels']:
        x,y,lw,lh=l['rect'];draw.rectangle((x,y,x+lw,y+lh),fill='white');text(l['text'],l['rect'],l['font'])
    for i,t in enumerate(['Bầu dục: tiến trình con; chữ nhật: tác nhân; hai đường song song: kho. Ô nét đứt: tiến trình khác ngoài phạm vi trang.',
                           'Ký hiệu lặp cùng mã E / D là cùng một đối tượng. Mũi tên là dữ liệu, không phải thứ tự thực hiện.',spec['note']]):
        text(wrap_text(t,w-200,20),(80,h-160+i*44,w-160,42),20)
    im.save(QA/(spec['parent']+'.png'))
    small=im.copy();small.thumbnail((1500,1100));small.save(QA/(spec['parent']+'-overview.png'))


def validate(page,parent_flows):
    nodes,flows,labels=page['nodes'],page['flows'],page['labels']
    collisions=[]
    for f in flows:
        assert f['text'].strip()
        assert nodes[f['source']]['kind']=='process' or nodes[f['target']]['kind']=='process'
        for key,n in nodes.items():
            if key not in (f['source'],f['target']) and base.segment_hits(f['a'],f['b'],n['rect'],2):collisions.append((f['key'],key))
    label_hits=[(l['key'],n['key']) for l in labels for n in nodes.values() if base.overlap(l['rect'],n['rect'])]
    overlaps=[(a['key'],b['key']) for i,a in enumerate(labels) for b in labels[i+1:] if base.overlap(a['rect'],b['rect'])]
    parent=page['spec']['parent']
    expected={f['key'] for f in parent_flows if parent in (f['source'],f['target'])}
    covered={f['parent_flow'] for f in flows if f.get('parent_flow')}
    assert expected==covered,(parent,expected-covered,covered-expected)
    for key,n in nodes.items():
        if n['kind']=='process':
            assert any(f['target']==key for f in flows),(key,'no input')
            assert any(f['source']==key for f in flows),(key,'no output')
    assert not collisions,(parent,collisions)
    assert not label_hits,(parent,label_hits)
    assert not overlaps,(parent,overlaps)
    return dict(parent=parent,children=[n['code'] for n in nodes.values() if n['kind']=='process'],flows=len(flows),
                parent_interfaces_expected=len(expected),parent_interfaces_covered=len(covered),
                edge_node_collisions=collisions,label_node_collisions=label_hits,label_overlaps=overlaps)


def main():
    OUT.mkdir(parents=True,exist_ok=True);QA.mkdir(parents=True,exist_ok=True)
    old=OUT/'2.2.1-dfd-muc-dinh.drawio';before=hashlib.sha256(old.read_bytes()).hexdigest()
    pnodes,pflows=build_parent();pages=[];checks=[]
    for spec in SPECS:
        print('Building',spec['parent'],flush=True)
        page=create_page(spec,pnodes,pflows);pages.append(page)
        checks.append(validate(page,pflows));preview(page)
    root=ET.Element('mxfile',host='app.diagrams.net',type='device')
    for page in pages:root.append(xml_page(page))
    ET.indent(root)
    TARGET.write_bytes(ET.tostring(root,encoding='utf-8',xml_declaration=True));ET.parse(TARGET)
    assert before==hashlib.sha256(old.read_bytes()).hexdigest()
    report=dict(pages=checks,child_processes=sum(len(c['children']) for c in checks),
                parent_file_unchanged=True,parent_sha256=before)
    (OUT/'validation-details.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf-8')
    (OUT/'data-flows-details.json').write_text(json.dumps([dict(parent=p['spec']['parent'],flows=p['flows']) for p in pages],ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps(report,ensure_ascii=False,indent=2))


if __name__=='__main__':main()

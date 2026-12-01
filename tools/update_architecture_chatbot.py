"""Update only the approved logo overview, including chatbot and Gemini."""
from pathlib import Path
from xml.etree import ElementTree as E
import re,json,copy
import redesign_architecture_overview as v
from database_routing import hits_box

ROOT=Path(__file__).resolve().parents[1]
BACKUP=ROOT/'backups/architecture-chatbot-20261201'

def main():
    v.QA=BACKUP;BACKUP.mkdir(parents=True,exist_ok=True)
    v.design()
    specs=[(e['key'],e['source'],e['target'],e['label'],e['async_']) for e in v.edges]
    v.edges.clear();v.W,v.H=2350,2040
    v.CUSTOM['chat']='<path d="M12 18h104v68H58l-27 24V86H12z" fill="white" stroke="#475569" stroke-width="6" stroke-linejoin="round"/><circle cx="38" cy="52" r="6"/><circle cx="64" cy="52" r="6"/><circle cx="90" cy="52" r="6"/>'
    v.CUSTOM['gemini']='<defs><linearGradient id="g"><stop stop-color="#4285f4"/><stop offset="1" stop-color="#a277e8"/></linearGradient></defs><path fill="url(#g)" d="M64 4C60 40 40 60 4 64c36 4 56 24 60 60 4-36 24-56 60-60C88 60 68 40 64 4z"/>'
    for f in v.frames:
        if f['key']=='external':f['box']=(1840,70,450,1830)
    for n in v.nodes:
        if n['key']=='mail':n['box']=(1910,1600,300,180)
        if n['key']=='redis':n['detail']='Bộ đệm gợi ý · phiên tư vấn · khóa'
        if n['key']=='workers':n['detail']='Email · thông báo · hành vi'
    v.node('chat','chat','Tư vấn mua sắm','Luồng thực thi riêng · kiểm tra kết quả',1240,660,350,185,76,76)
    v.node('gemini','gemini','Gemini','Hiểu nhu cầu · hỗ trợ hội thoại',1910,1230,300,180,74,74)
    v.GROUPS={'people':'presentation','web':'presentation','api':'application','modules':'application','workers':'application','chat':'application','pg':'data','redis':'data','rabbit':'data','google':'external','cloud':'external','zp':'external','mail':'external','gemini':'external'}
    specs.extend([
        ('api-chat','api','chat','Điều phối tư vấn',False),
        ('chat-web','chat','web','SSE · tiến độ / kết quả tư vấn',True),
        ('chat-modules','chat','modules','Đọc dữ liệu',False),
        ('chat-redis','chat','redis','Đọc / lưu phiên tư vấn',False),
        ('chat-gemini','chat','gemini','Nhu cầu / công cụ / phản hồi',False),
    ])
    v.route_diagonal(specs)
    next(t for t in v.texts if t['key']=='note')['box']=(350,1930,1650,35)
    v.text('chat-note','Gemini không truy cập trực tiếp CSDL. Tư vấn không tạo đơn, thanh toán hoặc giữ hàng.',450,1980,1550,35,19,False,'#64748b')
    model=v.build_xml();cs=model.findall('root/mxCell');ids={c.get('id') for c in cs};assert len(ids)==len(cs)
    for c in cs:
        for attr in ['parent','source','target']:
            if c.get(attr):assert c.get(attr) in ids
    nm={n['key']:n for n in v.nodes}
    for edge in v.edges:
        def point(key,a):
            x,y,w,h=nm[key]['box'];return x+w*a[0],y+h*a[1]
        points=[point(edge['source'],edge['ex'])]+edge['points']+[point(edge['target'],edge['en'])]
        for node in v.nodes:
            if node['key'] in (edge['source'],edge['target'],'react-mark'):continue
            assert not any(hits_box(a,b,node['box']) for a,b in zip(points,points[1:])),(edge['key'],node['key'])
    page=E.Element('diagram',id='231-overall',name='2.3.1 Kiến trúc tổng thể');page.append(model)
    paths=[v.OUT/'231-overall.drawio',v.OUT/'00-kien-truc-he-thong.drawio',ROOT/'docs/diagrams/chapter-2/2.3-kien-truc.drawio',ROOT/'docs/diagrams/chapter-2/00-chuong-2-tat-ca.drawio']
    for path in paths:
        raw=path.read_bytes();count=0;untouched=[]
        def replace(match):
            nonlocal count
            old=E.fromstring(match.group())
            if not old.get('id','').endswith(('231-overall','231-kien-truc-tong-the')):untouched.append(match.group());return match.group()
            revised=copy.deepcopy(page);revised.set('id',old.get('id'));revised.set('name',old.get('name'));count+=1
            return E.tostring(revised,encoding='utf-8')
        revised=re.sub(rb'<diagram\b[^>]*>.*?</diagram>',replace,raw,flags=re.S);assert count==1,path
        E.fromstring(revised)
        for old in untouched:assert old in revised
        backup=BACKUP/path.relative_to(ROOT);backup.parent.mkdir(parents=True,exist_ok=True);assert not backup.exists()
        backup.write_bytes(raw);path.write_bytes(revised)
    v.preview()
    print(json.dumps({'pages_updated':4,'components':len(v.nodes)-1,'edges':len(v.edges),'other_pages_unchanged':True,'edge_node_intersections':0}))

if __name__=='__main__':main()

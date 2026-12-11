"""Add chatbot use cases while retaining the approved native use-case layout."""
from pathlib import Path
import copy, math, re, json
import xml.etree.ElementTree as E
from drawio_lib import Diagram

ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'docs/diagrams/use-cases-v2-20261109'
BACKUP=ROOT/'backups/usecase-chatbot-20261201'
PAGE=re.compile(rb'<diagram\b[^>]*>.*?</diagram>',re.S)

def backup_write(path,data):
    if path.exists():
        target=BACKUP/path.relative_to(ROOT);target.parent.mkdir(parents=True,exist_ok=True)
        assert not target.exists(), 'Original backup already exists'
        target.write_bytes(path.read_bytes())
    path.parent.mkdir(parents=True,exist_ok=True);path.write_bytes(data)

def cells(page):return {c.get('id'):c for c in page.findall('mxGraphModel/root/mxCell')}

def rect(c,cs):
    g=c.find('mxGeometry');x,y,w,h=[float(g.get(k,'0')) for k in ['x','y','width','height']]
    if c.get('parent') not in ('0','1',None) and cs[c.get('parent')].get('vertex')=='1':
        px,py,_,_=rect(cs[c.get('parent')],cs);x+=px;y+=py
    return x,y,w,h

def main():
    page=E.parse(OUT/'01-overall.drawio').find('diagram');cs=cells(page);g=page.find('mxGraphModel/root')
    assert 'chat' not in cs
    def clone(template,key,value,x,y,w=None,h=None,parent=None):
        c=copy.deepcopy(cs[template]);c.set('id',key);c.set('value',value)
        if parent:c.set('parent',parent)
        geo=c.find('mxGeometry');geo.set('x',str(x));geo.set('y',str(y))
        if w:geo.set('width',str(w))
        if h:geo.set('height',str(h))
        for attr in ['useCaseSources','extensionPoints']:c.attrib.pop(attr,None)
        g.append(c);cs[key]=c
    cs['system'].set('value','HỆ THỐNG THƯƠNG MẠI ĐIỆN TỬ THỜI TRANG')
    clone('recommend','chat','Tư vấn mua sắm qua chatbot',180,1320)
    clone('google','gemini','',140,1580)
    clone('google-label','gemini-label','Dịch vụ AI\n(Gemini)',65,1696)
    def association(key,source,target,exit,entry,points=()):
        edge=copy.deepcopy(cs['link-1']);edge.set('id',key);edge.set('source',source);edge.set('target',target)
        style=edge.get('style');style=re.sub(r'(exitX|exitY|entryX|entryY)=[^;]+;', '',style)
        edge.set('style',style+f'exitX={exit[0]};exitY={exit[1]};entryX={entry[0]};entryY={entry[1]};')
        geo=edge.find('mxGeometry');geo.clear();geo.attrib.update({'as':'geometry','relative':'1'})
        if points:
            arr=E.SubElement(geo,'Array',{'as':'points'})
            for x,y in points:E.SubElement(arr,'mxPoint',x=str(x),y=str(y))
        g.insert(2,edge);cs[key]=edge
    association('chat-guest','guest','chat',(.5,.4),(.15,.1429285786),[(330,1310),(550,1510)])
    association('chat-gemini','gemini','chat',(.5,.4),(0,.5))
    # A single shared public use case; Customer inherits the Guest association.
    for c in [cs['chat'],cs['gemini'],cs['gemini-label']]:
        r=rect(c,cs)
        for key,other in cs.items():
            if key in ['system',c.get('id')] or other.get('vertex')!='1' or other.find('mxGeometry').get('relative')=='1':continue
            x,y,w,h=rect(other,cs);a,b,ww,hh=r
            assert not(a<x+w and a+ww>x and b<y+h and b+hh>y),(c.get('id'),key)

    d=Diagram('14-chatbot','Tư vấn mua sắm qua chatbot',1700,1240)
    d.group('system','HỆ THỐNG THƯƠNG MẠI ĐIỆN TỬ THỜI TRANG',300,60,1080,1100,font=19)
    d.actor('guest','Khách truy cập\n(Guest)',90,500)
    d.actor('customer','Khách hàng\n(Customer)',90,880)
    d.actor('gemini','Dịch vụ AI\n(Gemini)',1530,440)
    for key,text,x,y in [('consult','Tư vấn mua sắm\nqua chatbot',520,500),('understand','Xử lý nhu cầu và\nngữ cảnh hội thoại',1010,170),('clarify','Làm rõ nhu cầu',480,170),('offer','Tư vấn kèm\nsản phẩm đề xuất',670,800),('read','Truy xuất thông tin\nsản phẩm thực tế',1030,650),('guard','Kiểm tra thông tin\nsản phẩm đề xuất',1030,980)]:
        d.node(key,text,x,y,300,90,'ellipse',font=20)
    d.edge('buyer-consult','guest','consult',exit=(1,.4),entry=(0,.5),arrow=False)
    d.edge('customer-guest','customer','guest',points=[(40,840),(40,536)],exit=(.5,0),entry=(0,.4),end_arrow='block')
    d.edges[-1]['generalization']=True
    d.edge('gemini-understand','gemini','understand',exit=(.5,.4),entry=(1,.5),arrow=False)
    d.edge('gemini-consult','gemini','consult',exit=(0,.4),entry=(1,.5),arrow=False)
    def relation(key,source,target,kind,labelbox,exit,entry,condition=None):
        label='«'+kind+'»'+ ('\n['+condition+']' if condition else '')
        d.edge(key,source,target,exit=exit,entry=entry,end_arrow='open',dashed=True,label=label,label_box=labelbox,font=17)
    relation('consult-understand','consult','understand','include',(800,335,220,50),(.85,.1429285786),(.1,.8))
    relation('clarify-consult','clarify','consult','extend',(420,335,240,70),(.5,1),(.3,.0417424305),'thiếu hoặc mơ hồ thông tin')
    relation('offer-consult','offer','consult','extend',(540,670,290,70),(.2,.1),(.7,.9582575695),'cần đề xuất sản phẩm')
    relation('offer-read','offer','read','include',(935,740,170,40),(.9,.2),(.1,.8))
    relation('offer-guard','offer','guard','include',(935,925,170,40),(.9,.8),(.1,.2))
    d.text('note','Guest và Customer đều được tư vấn. Đề xuất sản phẩm phải dựa trên dữ liệu đã truy xuất và kiểm tra.\nChatbot không tạo đơn, thanh toán hoặc giữ hàng. Tư vấn được phép hỏi lại khi chưa đủ thông tin.',330,1170,1050,60,font=16)
    detail=d.xml().find('diagram')
    # Use the same native UML metadata and hollow generalization marker as existing pages.
    dc=cells(detail)
    for edge in detail.findall('mxGraphModel/root/mxCell'):
        if edge.get('edge')!='1':continue
        key=edge.get('id');kind='association'
        if key=='customer-guest':kind='generalization';edge.set('style',edge.get('style').replace('endFill=1','endFill=0'))
        elif key in ['consult-understand','offer-read','offer-guard']:kind='include'
        elif key in ['clarify-consult','offer-consult']:kind='extend'
        edge.set('umlRelation',kind);edge.set('rationale','Hành vi tư vấn và các điều kiện nghiệp vụ tương ứng.')
        if kind=='extend':
            condition='thiếu hoặc mơ hồ thông tin' if key=='clarify-consult' else 'cần đề xuất sản phẩm'
            edge.set('condition',condition);edge.set('extensionPoint',condition)
            target=dc[edge.get('target')];target.set('extensionPoints',target.get('extensionPoints','')+';'+condition)
        if kind in ['include','extend']:
            label=dc[key+'-label'];label.set('id',key+'-uml-label')
            # Keep explicit label rectangles for predictable exported placement.
    # Validate IDs, native references and final detail bounds before any writes.
    for pg in [page,detail]:
        c=cells(pg); assert len(c)==len(pg.findall('mxGraphModel/root/mxCell'))
        for item in c.values():
            if item.get('edge')=='1':assert item.get('source') in c and item.get('target') in c
    def replace_pages(path,overall_id,append_detail=False):
        raw=path.read_bytes();unchanged=[];count=0
        def replace(m):
            nonlocal count
            old=E.fromstring(m.group())
            if old.get('id')!=overall_id:unchanged.append(m.group());return m.group()
            new=copy.deepcopy(page);new.set('id',overall_id);new.set('name',old.get('name'));count+=1
            return E.tostring(new,encoding='utf-8')
        result=PAGE.sub(replace,raw);assert count==1
        if append_detail:
            assert b'id="14-chatbot"' not in result
            result=result.replace(b'</mxfile>',E.tostring(detail,encoding='utf-8')+b'</mxfile>')
        E.fromstring(result)
        for old in unchanged:assert old in result
        backup_write(path,result)
    replace_pages(OUT/'01-overall.drawio','01-overall')
    replace_pages(OUT/'00-use-cases-v2.drawio','01-overall',True)
    wrapper=E.Element('mxfile',host='app.diagrams.net',type='device');wrapper.append(detail)
    backup_write(OUT/'14-chatbot.drawio',E.tostring(wrapper,encoding='utf-8',xml_declaration=True))
    for rel in ['chapter-2/business/223-usecase-overall.drawio','chapter-2/2.2-phan-tich.drawio','chapter-2/00-chuong-2-tat-ca.drawio']:
        path=ROOT/'docs/diagrams'/rel
        pid=next(p.get('id') for p in E.parse(path).findall('diagram') if '223-usecase-overall' in p.get('id',''))
        replace_pages(path,pid)
    BACKUP.mkdir(parents=True,exist_ok=True)
    (BACKUP/'detail-review.svg').write_bytes(E.tostring(d.svg(),encoding='utf-8'))
    print(json.dumps({'overall':'updated','detail':'14-chatbot.drawio','aggregate_pages':len(E.parse(OUT/'00-use-cases-v2.drawio').findall('diagram')),'other_pages_unchanged':True}))

if __name__=='__main__':main()

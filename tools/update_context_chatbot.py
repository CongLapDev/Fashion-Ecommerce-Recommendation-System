"""Update the existing context page, preserving other compilation pages verbatim."""
from pathlib import Path
import copy
import hashlib
import json
import re
import xml.etree.ElementTree as E

ROOT=Path(__file__).resolve().parents[1]
CANONICAL=ROOT/'docs/diagrams/chapter-2/analysis/2.2.1-context.drawio'
TARGETS=[CANONICAL,
    ROOT/'docs/diagrams/chapter-2/2.2-phan-tich.drawio',
    ROOT/'docs/diagrams/chapter-2/00-chuong-2-tat-ca.drawio',
    ROOT/'docs/diagrams/architecture/01-system-context.drawio']
BACKUP=ROOT/'backups/context-chatbot-20261130'
PAGE=re.compile(rb'<diagram\b[^>]*>.*?</diagram>',re.S)
MODEL=re.compile(rb'<mxGraphModel\b.*?</mxGraphModel>',re.S)

def update():
    original=E.parse(CANONICAL).getroot().find('diagram/mxGraphModel')
    if original.find("root/mxCell[@id='gemini']") is not None:
        raise RuntimeError('Gemini is already present; inspect rather than shifting the page again.')
    model=copy.deepcopy(original);cells=model.find('root')
    # Open a separate top sector so the new service does not cross old flows.
    for geometry in model.iter('mxGeometry'):
        if 'y' in geometry.attrib:geometry.set('y',str(float(geometry.get('y'))+160).removesuffix('.0'))
    for point in model.iter('mxPoint'):
        if 'y' in point.attrib:point.set('y',str(float(point.get('y'))+160).removesuffix('.0'))
    model.set('dy','1110');model.set('pageHeight','1110')
    by_id={c.get('id'):c for c in cells.findall('mxCell')}
    by_id['google'].set('value','Google Identity\n(Xác thực Google)')
    for key,label in {
        'guest-in-label':'Thông tin tra cứu, tài khoản\nDữ liệu giỏ hàng, nhu cầu tư vấn',
        'guest-out-label':'Thông tin sản phẩm, gợi ý\nKết quả xác thực, giỏ hàng, tư vấn',
        'customer-in-label':'Thông tin tài khoản, đặt hàng\nYêu cầu trả hàng, đánh giá, tư vấn',
        'customer-out-label':'Thông tin đơn hàng, thanh toán\nKết quả trả hàng, gợi ý và tư vấn',
    }.items():by_id[key].set('value',label)
    service=copy.deepcopy(by_id['google']);service.set('id','gemini');service.set('value','Dịch vụ AI\nGemini')
    service.find('mxGeometry').attrib.update(x='590',y='40',width='180',height='70');cells.append(service)
    label_style=by_id['google-in-label'].get('style')
    for key,value,x in [
        ('gemini-out-label','Nội dung, ngữ cảnh tư vấn\nDữ liệu sản phẩm truy xuất',340),
        ('gemini-in-label','Yêu cầu gọi công cụ\nNội dung phản hồi tư vấn',735),
    ]:
        c=E.SubElement(cells,'mxCell',id=key,value=value,style=label_style,vertex='1',parent='1')
        E.SubElement(c,'mxGeometry',{'as':'geometry','x':str(x),'y':'135','width':'285','height':'55'})
    base='edgeStyle=none;rounded=0;html=0;strokeColor=#475569;strokeWidth=1.5;startArrow=none;endArrow=block;endFill=1;endSize=9;'
    for key,source,target,exitpoint,entry in [
        ('gemini-out','system','gemini',(.375,.015877),(1/3,1)),
        ('gemini-in','gemini','system',(2/3,1),(.625,.015877)),
    ]:
        style=base+f'exitX={exitpoint[0]};exitY={exitpoint[1]};exitPerimeter=0;entryX={entry[0]};entryY={entry[1]};entryPerimeter=0;'
        edge=E.Element('mxCell',id=key,source=source,target=target,edge='1',parent='1',style=style)
        E.SubElement(edge,'mxGeometry',{'as':'geometry','relative':'1'});cells.insert(2,edge)
    model_bytes=E.tostring(model,encoding='utf-8')
    BACKUP.mkdir(parents=True,exist_ok=True);results=[]
    for path in TARGETS:
        raw=path.read_bytes();pages=list(PAGE.finditer(raw));matches=[]
        for page in pages:
            d=E.fromstring(page.group())
            if d.get('id','').endswith('hcl-context') or 'Ngữ cảnh hệ thống' in d.get('name',''):matches.append(page)
        assert len(matches)==1,(path,len(matches))
        page=matches[0];old_page=page.group();new_page,n=MODEL.subn(lambda _:model_bytes,old_page);assert n==1
        revised=raw[:page.start()]+new_page+raw[page.end():]
        E.fromstring(revised)
        backup=BACKUP/path.relative_to(ROOT);backup.parent.mkdir(parents=True,exist_ok=True)
        if not backup.exists():backup.write_bytes(raw)
        # All non-context pages remain byte-for-byte identical.
        revised_pages=list(PAGE.finditer(revised));assert len(pages)==len(revised_pages)
        for before,after in zip(pages,revised_pages):
            if before.start()!=page.start():assert before.group()==after.group()
        path.write_bytes(revised)
        results.append({'path':str(path.relative_to(ROOT)),'pages':len(pages),'other_pages_unchanged':True,'sha256':hashlib.sha256(revised).hexdigest()})
    ids=[c.get('id') for c in cells.findall('mxCell')];assert len(ids)==len(set(ids))
    edges=[c for c in cells.findall('mxCell') if c.get('edge')=='1'];assert len(edges)==16
    entities={'guest','customer','admin','google','gemini','email','payment','images'}
    for c in edges:
        assert c.get('source') in ids and c.get('target') in ids
        assert 'system' in [c.get('source'),c.get('target')]
    for key in entities:
        assert any(c.get('source')==key and c.get('target')=='system' for c in edges)
        assert any(c.get('target')==key and c.get('source')=='system' for c in edges)
    for c in cells.findall('mxCell'):
        if c.get('vertex')!='1':continue
        g=c.find('mxGeometry');x,y,w,h=[float(g.get(k,'0')) for k in ['x','y','width','height']]
        assert x>=0 and y>=0 and x+w<=1360 and y+h<=1110,c.get('id')
    result={'entities':8,'central_processes':1,'flows':16,'files':results}
    (BACKUP/'validation.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps(result,ensure_ascii=False))

if __name__=='__main__':update()

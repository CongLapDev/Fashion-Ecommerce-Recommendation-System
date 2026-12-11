"""Add logical consultation process 7.0 without rebuilding existing DFD clusters."""
from pathlib import Path
import copy
import json
import re
import xml.etree.ElementTree as E
from build_dfd_level_top import overlap,segment_hits

ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'docs/diagrams/dfd-20261119'
BACKUP=ROOT/'backups/dfd-chatbot-20261130'

def main():
    path=OUT/'2.2.1-dfd-muc-dinh.drawio'
    raw=path.read_bytes();tree=E.fromstring(raw);model=tree.find('diagram/mxGraphModel');graph=model.find('root')
    cells={c.get('id'):c for c in graph.findall('mxCell')}
    assert 'p7' not in cells,'Consultation is already present; do not duplicate it.'
    old={k:E.tostring(c) for k,c in cells.items()}
    model.attrib.update(dx='3620',dy='3180',pageWidth='3620',pageHeight='3180')
    for key in ['legend0','legend1','legend2']:
        g=cells[key].find('mxGeometry');g.set('y',str(float(g.get('y'))+1000))
    # Keep six existing process clusters in place; make room for new cross-flows.
    cells['f21-label'].find('mxGeometry').attrib.update(x='3280',y='330')
    cells['f23-label'].find('mxGeometry').set('x','3043.526')

    def clone(template,key,value,x,y):
        c=copy.deepcopy(cells[template]);c.set('id',key);c.set('value',value)
        c.find('mxGeometry').attrib.update(x=str(x),y=str(y));graph.append(c);cells[key]=c
    clone('p4','p7','7.0\nTư vấn mua sắm\nbằng hội thoại',1590,2465)
    clone('p1-buyer','p7-buyer','E1 · Người mua\nGuest / Customer',1165,2512)
    clone('p6-buyer','p7-gemini','E8 · Gemini',1605,2147)
    clone('p5-catalog','p7-catalog','D2 · Sản phẩm\nvà tồn kho',1240,2812)
    clone('p5-coupon','p7-session','D9 · Phiên tư vấn',1970,2812)

    def rect(key):return tuple(float(cells[key].find('mxGeometry').get(k)) for k in ['x','y','width','height'])
    def port(key,uv):
        x,y,w,h=rect(key);return [x+w*uv[0],y+h*uv[1]]
    additions=[]
    def flow(key,source,target,text,exitpoint,entry,labelrect,points=None,main=False):
        style=('edgeStyle=none;rounded=0;html=0;strokeColor=#475569;strokeWidth=1.5;startArrow=none;'
               'endArrow=open;endSize=10;startSize=10;endFill=0;startFill=0;jumpStyle=arc;jumpSize=8;'
               f'exitX={exitpoint[0]};exitY={exitpoint[1]};exitPerimeter=0;entryX={entry[0]};entryY={entry[1]};entryPerimeter=0;')
        c=E.Element('mxCell',id=key,edge='1',parent='1',source=source,target=target,style=style)
        geo=E.SubElement(c,'mxGeometry',{'as':'geometry','relative':'1'})
        if points:
            arr=E.SubElement(geo,'Array',{'as':'points'})
            for x,y in points:E.SubElement(arr,'mxPoint',x=str(x),y=str(y))
        graph.insert(2,c);cells[key]=c
        label=copy.deepcopy(cells['f19-label']);label.set('id',key+'-label');label.set('value',text)
        if main:label.set('style',label.get('style').replace('fontSize=18','fontSize=20'))
        label.find('mxGeometry').attrib.update(zip(['x','y','width','height'],map(str,labelrect)))
        graph.append(label);cells[key+'-label']=label
        additions.append(dict(key=key,source=source,target=target,text=text,a=port(source,exitpoint),b=port(target,entry),main=main,points=points or []))
    flow('f59','p7-buyer','p7','Nhu cầu tư vấn,\nđiều kiện lựa chọn',(1,.7368421053),(.0113396606,.6058823529),(1405,2580,180,62))
    flow('f60','p7','p7-buyer','Kết quả tư vấn,\nthông tin sản phẩm',(.0113396606,.3941176471),(1,.2631578947),(1405,2465,180,62))
    flow('f61','p7','p7-gemini','Nội dung, ngữ cảnh tư vấn,\ndữ liệu sản phẩm truy xuất',(.5692307692,.0048160942),(.5782608696,1),(1765,2300,300,62))
    flow('f62','p7-gemini','p7','Yêu cầu gọi công cụ,\nnội dung phản hồi tư vấn',(.4217391304,1),(.4307692308,.0048160942),(1410,2300,270,62))
    flow('f63','p7-catalog','p7','Thông tin sản phẩm, biến thể,\ngiá và lượng hàng có thể bán',(.8242667354,0),(.2600638698,.9386691845),(1220,2650,270,70))
    flow('f64','p7-session','p7','Ngữ cảnh và kết quả\nhội thoại đã lưu',(.4222377499,0),(.8734835528,.8324304977),(1955,2645,260,70))
    flow('f65','p7','p7-session','Ngữ cảnh, kết quả lượt\nvà trạng thái phiên cập nhật',(.7399361302,.9386691845),(.1757332646,0),(1560,2740,310,60))
    flow('f66','p6','p7','Nguồn sản phẩm gợi ý\ncho yêu cầu khám phá',(.9,.2),(.9886603394,.6058823529),(2320,2585,360,65),[(3550,360),(3550,2568)],True)
    flow('f67','p7','p6','Định danh, ngữ cảnh\nyêu cầu khám phá',(.9886603394,.3941176471),(.94,.2625131583),(2320,2445,360,65),[(3490,2532),(3490,395)],True)
    legend=copy.deepcopy(cells['legend2']);legend.set('id','legend3')
    legend.set('value','7.0 chỉ đọc dữ liệu hàng hóa để tư vấn; D9 lưu ngữ cảnh có thời hạn. Gemini không trực tiếp truy cập kho dữ liệu hoặc xử lý đơn hàng.')
    legend.find('mxGeometry').set('y','3128');graph.append(legend);cells['legend3']=legend

    vertices={k:rect(k) for k,c in cells.items() if c.get('vertex')=='1' and not k.endswith('-label') and k not in ['title','subtitle'] and not k.startswith('legend')}
    labelboxes={k:rect(k) for k in cells if k.endswith('-label')}
    edge_node=[];label_node=[];label_overlap=[];new_edge_labels=[]
    for f in additions:
        pts=[f['a']]+f['points']+[f['b']]
        for a,b in zip(pts,pts[1:]):
            for key,r in vertices.items():
                if key not in (f['source'],f['target']) and segment_hits(a,b,r,3):edge_node.append((f['key'],key))
            for key,r in labelboxes.items():
                if key!=f['key']+'-label' and segment_hits(a,b,r,0):new_edge_labels.append((f['key'],key))
    for key,r in labelboxes.items():
        for n,nr in vertices.items():
            if overlap(r,nr):label_node.append((key,n))
    for i,(key,r) in enumerate(labelboxes.items()):
        for other,orr in list(labelboxes.items())[i+1:]:
            if overlap(r,orr):label_overlap.append((key,other))
    assert not edge_node,edge_node
    assert not label_node,label_node
    assert not label_overlap,label_overlap
    assert not new_edge_labels,new_edge_labels
    for key,c in cells.items():
        if c.get('edge')=='1':
            assert c.get('source') in cells and c.get('target') in cells
            assert c.get('source') in {'p1','p2','p3','p4','p5','p6','p7'} or c.get('target') in {'p1','p2','p3','p4','p5','p6','p7'}
        if c.get('vertex')=='1':
            x,y,w,h=rect(key);assert min(x,y)>=0 and x+w<=3620 and y+h<=3180,key
    changed_old={'legend0','legend1','legend2','f21-label','f23-label'}
    for key,before in old.items():
        if key not in changed_old:assert E.tostring(cells[key])==before,key
    # Consultation reads catalog data; no write flow to catalog, orders or payment.
    assert not any(f['source']=='p7' and f['target'] in {'p7-catalog','p3','p4','p5'} for f in additions)
    BACKUP.mkdir(parents=True,exist_ok=True)
    for name in ['2.2.1-dfd-muc-dinh.drawio','data-flows.json','validation.json','README.md']:
        if not (BACKUP/name).exists():(BACKUP/name).write_bytes((OUT/name).read_bytes())
    revised=E.tostring(tree,encoding='utf-8',xml_declaration=True);E.fromstring(revised);path.write_bytes(revised)
    records=json.loads((OUT/'data-flows.json').read_text(encoding='utf-8'));records.extend(additions)
    (OUT/'data-flows.json').write_text(json.dumps(records,ensure_ascii=False,indent=2),encoding='utf-8')
    validation=dict(processes=7,flows=67,logical_stores=['D'+str(i) for i in range(1,10)],edge_node_collisions=edge_node,
                    label_node_collisions=label_node,label_overlaps=label_overlap,new_edge_label_collisions=new_edge_labels,
                    original_processes_and_flows_unchanged=True,chat_catalog_read_only=True)
    (OUT/'validation.json').write_text(json.dumps(validation,ensure_ascii=False,indent=2),encoding='utf-8')
    doc=(OUT/'README.md').read_text(encoding='utf-8').replace('Sáu tiến trình:','Bảy tiến trình:').replace('xử lý gợi ý sản phẩm.','xử lý gợi ý sản phẩm; tư vấn mua sắm bằng hội thoại.').replace('Tám kho logic:','Chín kho logic:').replace('| D8 | Mã giảm giá |','| D8 | Mã giảm giá |\n| D9 | Phiên tư vấn có thời hạn |').replace('thành sáu tiến trình chính.','thành bảy tiến trình chính.')
    doc+='\n## Bổ sung ngày 30/11/2026\n\nThêm 7.0 – Tư vấn mua sắm, E8 – Gemini và D9 – Phiên tư vấn. Người mua gửi nhu cầu và nhận kết quả; 7.0 đọc D2, đọc/ghi D9 và trao đổi với Gemini. Hai luồng 7.0 ↔ 6.0 phục vụ nhánh khám phá có sử dụng nguồn gợi ý. Không thêm luồng chatbot ghi hàng hóa, tạo đơn hoặc thanh toán. Sáu tiến trình cũ và 58 luồng cũ giữ nguyên. DFD dưới đỉnh chưa cập nhật ở lượt này.\n'
    (OUT/'README.md').write_text(doc,encoding='utf-8')
    print(json.dumps(validation,ensure_ascii=False))

if __name__=='__main__':main()

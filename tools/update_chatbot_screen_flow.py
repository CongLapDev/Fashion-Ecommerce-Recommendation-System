"""Add the public chatbot window to the existing unified navigation diagram."""
from pathlib import Path
import copy,re
from xml.etree import ElementTree as E

ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'docs/diagrams/recommendation-ui-20261110'
BACKUP=ROOT/'backups/screen-flow-chatbot-20261201'

def main():
    path=OUT/'2.6-phan-luong-man-hinh.drawio';pg=E.parse(path).find('diagram');g=pg.find('mxGraphModel/root');cs={c.get('id'):c for c in g}
    assert 'g-chat' not in cs
    node=copy.deepcopy(cs['g-home']);node.set('id','g-chat');node.set('value','Chatbot tư vấn mua sắm\nNhập nhu cầu · Xem sản phẩm đề xuất');node.find('mxGeometry').attrib.update(x='940',y='450');g.append(node);cs['g-chat']=node
    def points(edge,pts):
        geo=edge.find('mxGeometry')
        for child in list(geo):geo.remove(child)
        arr=E.SubElement(geo,'Array',{'as':'points'})
        for x,y in pts:E.SubElement(arr,'mxPoint',x=str(x),y=str(y))
    def ports(edge,exit,entry):
        s=re.sub(r'(exitX|exitY|entryX|entryY)=[^;]+;','',edge.get('style'))
        edge.set('style',s+f'exitX={exit[0]};exitY={exit[1]};entryX={entry[0]};entryY={entry[1]};')
    # The original home-to-recommendations route passes through the new window.
    ports(cs['link-32'],(.95,1),(1,.5));points(cs['link-32'],[(1550,350),(1550,815)])
    def edge(key,source,target,label,exit,entry,pts):
        c=copy.deepcopy(cs['link-3']);c.set('id',key);c.set('source',source);c.set('target',target);c.set('value',label)
        ports(c,exit,entry);points(c,pts)
        c.set('style',c.get('style')+'fontFamily=Arial;fontSize=16;fontColor=#334155;labelBackgroundColor=#ffffff;')
        g.insert(2,c);cs[key]=c
    edge('chat-open','g-home','g-chat','Guest / Customer',(.4,1),(.4,0),[])
    edge('chat-product','g-chat','g-detail','Xem sản phẩm đề xuất',(0,.5),(1,.3),[(846,515),(846,1300),(810,1389)])
    legend=cs['legend-explanation'];legend.set('value',legend.get('value')+'\nChatbot dùng chung cho Guest và Customer; có thể mở chi tiết sản phẩm từ kết quả tư vấn, không đặt hàng trực tiếp trong hội thoại.')
    # Give the existing legend enough height for the additional explanation.
    legend.find('mxGeometry').set('height','150');cs['legend'].find('mxGeometry').set('height','335')
    model=pg.find('mxGraphModel');model.set('pageHeight','2290');model.set('dy','2290')
    assert len(cs)==len(g)
    for c in g:
        if c.get('edge')=='1':assert c.get('source') in cs and c.get('target') in cs
    for path in [path,OUT/'00-goi-y-va-phan-luong-man-hinh.drawio',OUT/'260-screen-overview.drawio']:
        raw=path.read_bytes();unchanged=[];count=0
        def replace(m):
            nonlocal count
            old=E.fromstring(m.group())
            if old.get('id')!='260-screen-overview':unchanged.append(m.group());return m.group()
            count+=1;return E.tostring(pg,encoding='utf-8')
        revised=re.sub(rb'<diagram\b[^>]*>.*?</diagram>',replace,raw,flags=re.S);assert count==1
        E.fromstring(revised)
        for old in unchanged:assert old in revised
        dest=BACKUP/path.name;dest.parent.mkdir(parents=True,exist_ok=True);assert not dest.exists()
        dest.write_bytes(raw);path.write_bytes(revised)
    print('Updated both navigation sources; other pages unchanged; public color and existing role legend retained.')

if __name__=='__main__':main()

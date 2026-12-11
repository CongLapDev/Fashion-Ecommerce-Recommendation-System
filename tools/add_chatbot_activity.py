"""Native, editable swimlane activity for the supplementary sales chatbot."""
from pathlib import Path
from xml.etree import ElementTree as E
import sys,re,copy
sys.path.insert(0,str(Path(__file__).resolve().parent))
from drawio_lib import Diagram

ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'docs/diagrams/behavior-20261109'
BACKUP=ROOT/'backups/chatbot-activity-20261201'

def main():
    d=Diagram('a08-chatbot','Tư vấn mua sắm qua chatbot',1500,2490,section='2.2.5')
    for i,title in enumerate(['Người dùng\nGuest / Customer','Hệ thống','Gemini']):
        d.group('lane-'+str(i),'',30+i*480,70,480,2330)
        d.node('header-'+str(i),title,30+i*480,70,480,80,font=21,bold=True,level=0)
    d.text('title','BIỂU ĐỒ HOẠT ĐỘNG TƯ VẤN MUA SẮM QUA CHATBOT',100,10,1300,50,font=23,bold=True)
    def action(key,label,lane,y):d.node(key,label,100+480*lane,y,340,90,'rounded',font=19)
    def decision(key,label,lane,y):d.node(key,label,135+480*lane,y,270,110,'decision',font=18,level=1)
    def merge(key,lane,y):d.node(key,'',260+480*lane,y,20,20,'decision')
    def end(key,lane,y):
        d.node(key,'',256+480*lane,y,28,28,'ellipse',fill='white')
        d.node(key+'-dot','',263+480*lane,y+7,14,14,'ellipse',fill='#334155')
    d.node('start','',257,170,26,26,'ellipse',fill='#334155')
    merge('new-turn',0,225)
    action('input','Mở chatbot; gửi nhu cầu\nhoặc điều chỉnh lựa chọn',0,280)
    action('receive','Kiểm tra yêu cầu và phiên;\ntiếp nhận ngữ cảnh hội thoại',1,280)
    action('understand','Phân tích nhu cầu và điều kiện\ntừ nội dung, ngữ cảnh hội thoại',2,450)
    decision('clear','Nhu cầu đã rõ\nvà không mâu thuẫn?',1,640)
    action('ask','Nhận câu hỏi làm rõ\nhoặc yêu cầu điều chỉnh',0,650)
    action('amend','Bổ sung hoặc thay đổi\nđiều kiện lựa chọn',0,810)
    decision('need-data','Cần dữ liệu\nsản phẩm?',1,850)
    action('read','Thực hiện công cụ tra cứu:\nsản phẩm, biến thể, giá, tồn kho',1,1050)
    merge('response-input',2,1190)
    action('compose','Xây dựng phản hồi từ ngữ cảnh\nvà dữ liệu được cung cấp',2,1250)
    action('verify','Kiểm tra kết quả, thông tin sản phẩm;\nyêu cầu hiệu chỉnh trong giới hạn',1,1460)
    decision('valid','Có kết quả\nđáp ứng kiểm tra?',1,1640)
    action('safe','Nhận thông báo chưa thể tư vấn\nhoặc chưa đủ căn cứ trả lời',0,1650)
    end('failed-end',0,1830)
    action('save','Lưu kết quả lượt tư vấn\nvà cập nhật ngữ cảnh phiên',1,1830)
    action('display','Xem phản hồi, sản phẩm đề xuất\nhoặc thông báo không có lựa chọn phù hợp',0,2010)
    decision('continue','Tiếp tục\ntrao đổi?',0,2180)
    end('end',0,2345)
    def flow(key,source,target,exit=(.5,1),entry=(.5,0),points=None,label=None,box=None):
        d.edge(key,source,target,points=points,exit=exit,entry=entry,end_arrow='open',label=label,label_box=box,font=17)
    flow('f01','start','new-turn');flow('f02','new-turn','input')
    flow('f03','input','receive',(1,.5),(0,.5))
    flow('f04','receive','understand',(1,.5),(0,.5))
    flow('f05','understand','clear',(0,.5),(1,.5))
    flow('f06','clear','ask',(0,.5),(1,.5),label='[Chưa rõ / mâu thuẫn]',box=(423,650,170,50))
    flow('f07','ask','amend')
    flow('f08','amend','new-turn',(0,.5),(0,.5),[(65,855),(65,235)])
    flow('f09','clear','need-data',label='[Đã rõ]',box=(765,775,140,38))
    flow('f10','need-data','read',label='[Có]',box=(765,995,110,38))
    flow('f11','need-data','response-input',(1,.5),(1,.5),[(1410,905),(1410,1200)],'[Không]',(1240,865,145,38))
    flow('f12','read','response-input',(1,.5),(0,.5))
    flow('f13','response-input','compose')
    flow('f14','compose','verify',(0,.5),(1,.5))
    flow('f15','verify','valid')
    flow('f16','valid','safe',(0,.5),(1,.5),label='[Không]',box=(445,1630,120,38))
    flow('f17','safe','failed-end')
    flow('f18','valid','save',label='[Có]',box=(765,1770,110,38))
    flow('f19','save','display',(0,.5),(1,.5))
    flow('f20','display','continue')
    flow('f21','continue','new-turn',(0,.5),(0,.5),[(45,2235),(45,235)],'[Có]',(55,2180,90,38))
    flow('f22','continue','end',label='[Không]',box=(280,2300,130,38))
    d.text('read-note','Tra cứu do hệ thống thực hiện. Nhánh khám phá phù hợp\ncó thể sử dụng nguồn gợi ý; không bắt buộc mọi lượt.',1020,1020,370,100,font=16)
    d.text('error-note','Ngoại lệ AI, lưu phiên hoặc kết nối: thông báo lỗi và kết thúc lượt;\nngười dùng có thể thử lại. Không coi lượt lỗi là tư vấn thành công.\nXem gợi ý và tư vấn chưa tạo đơn, thanh toán hoặc giữ hàng.',520,2110,900,160,font=17)
    d.text('note','Phạm vi: xử lý một cuộc hội thoại; các bước gọi công cụ và hiệu chỉnh được gộp ở mức nghiệp vụ.\nKhông tìm thấy sản phẩm là kết quả hợp lệ nếu được xác định từ dữ liệu, không mặc nhiên là lỗi hệ thống.',120,2410,1260,70,font=16)
    # Verify flow reachability and references before writing.
    ids={n['id'] for n in d.nodes};assert len(ids)==len(d.nodes)
    adj={k:[] for k in ids};rev={k:[] for k in ids}
    for edge in d.edges:
        assert edge['source'] in ids and edge['target'] in ids
        adj[edge['source']].append(edge['target']);rev[edge['target']].append(edge['source'])
    def visit(seed,graph):
        seen=set();pending=list(seed)
        while pending:
            k=pending.pop()
            if k not in seen:seen.add(k);pending.extend(graph[k])
        return seen
    required={e[k] for e in d.edges for k in ['source','target']}
    assert required<=visit(['start'],adj)
    assert required<=visit(['end','failed-end'],rev)
    for n in d.nodes:
        x,y,w,h=n['rect'];assert x>=0 and y>=0 and x+w<=d.width and y+h<=d.height
    # Native lane containers remain behind all editable actions and connectors.
    pg=d.xml().find('diagram');xml=E.Element('mxfile',host='app.diagrams.net',type='device');xml.append(pg)
    single=OUT/'2.2.5-hoat-dong-chatbot.drawio';assert not single.exists()
    single.write_bytes(E.tostring(xml,encoding='utf-8',xml_declaration=True))
    combined=OUT/'2.2.5-bieu-do-hoat-dong.drawio';raw=combined.read_bytes();assert b'id="a08-chatbot"' not in raw
    revised=raw.replace(b'</mxfile>',E.tostring(pg,encoding='utf-8')+b'</mxfile>');E.fromstring(revised)
    oldpages=re.findall(rb'<diagram\b.*?</diagram>',raw,re.S)
    for old in oldpages:assert old in revised
    BACKUP.mkdir(parents=True,exist_ok=True);(BACKUP/combined.name).write_bytes(raw);combined.write_bytes(revised)
    (BACKUP/'review.svg').write_bytes(E.tostring(d.svg(),encoding='utf-8'))
    print('Added standalone chatbot activity and appended page to activity collection; existing pages unchanged.')

if __name__=='__main__':main()

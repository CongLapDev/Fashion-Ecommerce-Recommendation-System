# -*- coding: utf-8 -*-
"""Build the advisor-outline thesis from existing evidence and images only."""
from pathlib import Path
from xml.etree import ElementTree as E
from copy import deepcopy
from collections import Counter
import hashlib,json,re,zipfile,io
from PIL import Image
import fitz
import generate_thesis_draft as x

ROOT=Path(__file__).resolve().parents[1]
BASE=ROOT/'backups/final-thesis-20261110'
SOURCE=BASE/'manuscript.md'
OUT=ROOT/'deliverables/Bao_cao_do_an_HCL_Fashion_Hoan_chinh_20261110.docx'
TEMPLATE=Path('D:/Docs thực tập/Báo cáo thực tập_Hoàng Công Lập_22CN2_2255010122.docx')
M='http://schemas.openxmlformats.org/officeDocument/2006/math'
E.register_namespace('m',M)
e=x.elem

class Thesis:
    def __init__(self):
        self.doc=e('w:document');self.body=e('w:body',parent=self.doc)
        self.media=[];self.images=[];self.links=[];self.comments=[];self.headings=[];self.tables=[]
        self.chapter=0;self.equations=0

    def p(self,text='',style='Normal',align=None,page=False,keep=False):
        p=e('w:p',parent=self.body);pr=e('w:pPr',parent=p)
        e('w:pStyle',{'w:val':style},pr)
        if align:e('w:jc',{'w:val':align},pr)
        if page:e('w:pageBreakBefore',parent=pr)
        if keep:e('w:keepNext',parent=pr)
        if text:self.run(p,text)
        return p

    def run(self,p,text,bold=False):
        r=e('w:r',parent=p)
        if bold:e('w:b',parent=e('w:rPr',parent=r))
        t=e('w:t',parent=r,text=str(text));t.set('{http://www.w3.org/XML/1998/namespace}space','preserve')
        return r

    def note(self,p,text):
        i=len(self.comments);self.comments.append(text)
        p.insert(1,e('w:commentRangeStart',{'w:id':i}))
        e('w:commentRangeEnd',{'w:id':i},p)
        e('w:commentReference',{'w:id':i},e('w:r',parent=p))

    def field(self,p,instruction,value='1'):
        field=e('w:fldSimple',{'w:instr':instruction},p);self.run(field,value)
        return field

    def caption(self,kind,title):
        collection=self.images if kind=='Hình' else self.tables
        p=self.p(style='Caption',align='center' if kind=='Hình' else 'left',keep=kind=='Bảng')
        self.run(p,kind+' ');self.field(p,' SEQ '+kind+r' \* ARABIC ',str(len(collection)))
        self.run(p,'. '+title)
        return p

    def table(self,rows,title=None,widths=None):
        if title:self.tables.append(title);self.caption('Bảng',title)
        n=len(rows[0]);widths=widths or ([2500,6571] if n==2 else [9071//n]*n)
        if n==3 and widths==[9071//n]*n:widths=[1800,3500,3771]
        table=e('w:tbl',parent=self.body);pr=e('w:tblPr',parent=table)
        e('w:tblW',{'w:w':9071,'w:type':'dxa'},pr);e('w:tblLayout',{'w:type':'fixed'},pr)
        borders=e('w:tblBorders',parent=pr)
        for k in ['top','left','bottom','right','insideH','insideV']:e('w:'+k,{'w:val':'single','w:sz':4,'w:color':'808080'},borders)
        margins=e('w:tblCellMar',parent=pr)
        for k in ['top','bottom']:e('w:'+k,{'w:w':45,'w:type':'dxa'},margins)
        for k in ['left','right']:e('w:'+k,{'w:w':65,'w:type':'dxa'},margins)
        grid=e('w:tblGrid',parent=table)
        for w in widths:e('w:gridCol',{'w:w':w},grid)
        for i,row in enumerate(rows):
            assert len(row)==n,(title,row)
            tr=e('w:tr',parent=table);trp=e('w:trPr',parent=tr);e('w:cantSplit',parent=trp)
            if i==0:e('w:tblHeader',parent=trp)
            for w,text in zip(widths,row):
                tc=e('w:tc',parent=tr);cp=e('w:tcPr',parent=tc);e('w:tcW',{'w:w':w,'w:type':'dxa'},cp)
                if i==0:e('w:shd',{'w:fill':'EDEDED'},cp)
                p=e('w:p',parent=tc);pp=e('w:pPr',parent=p);e('w:pStyle',{'w:val':'TableText'},pp)
                self.run(p,text,i==0)
        self.p(style='Spacer')

    def picture(self,path,title,height=11,note=''):
        path=ROOT/path;raw=path.read_bytes()
        if path.suffix.lower()=='.svg':
            with fitz.open(path) as f:
                page=f[0];scale=min(2.5,4200/max(page.rect.width,page.rect.height))
                raw=page.get_pixmap(matrix=fitz.Matrix(scale,scale),alpha=False).tobytes('png')
        with Image.open(io.BytesIO(raw)) as im:w,h=im.size
        factor=min(16*360000/w,height*360000/h);cx,cy=int(w*factor),int(h*factor)
        i=len(self.images)+1;name=f'image{i}.png';self.media.append((name,raw))
        self.images.append(dict(number=i,caption=title,path=str(path.relative_to(ROOT)),temporary=bool(note),note=note,sourceSHA256=hashlib.sha256(path.read_bytes()).hexdigest()))
        p=self.p(style='Image',align='center',keep=True)
        inline=e('wp:inline',{'distT':0,'distB':0,'distL':0,'distR':0},e('w:drawing',parent=e('w:r',parent=p)))
        e('wp:extent',{'cx':cx,'cy':cy},inline);e('wp:docPr',{'id':i,'name':f'Hình {i}','descr':title},inline)
        e('a:graphicFrameLocks',{'noChangeAspect':1},e('wp:cNvGraphicFramePr',parent=inline))
        gd=e('a:graphicData',{'uri':x.NS['pic']},e('a:graphic',parent=inline));pic=e('pic:pic',parent=gd)
        nv=e('pic:nvPicPr',parent=pic);e('pic:cNvPr',{'id':i,'name':name},nv);e('pic:cNvPicPr',parent=nv)
        fill=e('pic:blipFill',parent=pic);e('a:blip',{'r:embed':f'img{i}'},fill);e('a:fillRect',parent=e('a:stretch',parent=fill))
        sp=e('pic:spPr',parent=pic);tr=e('a:xfrm',parent=sp);e('a:off',{'x':0,'y':0},tr);e('a:ext',{'cx':cx,'cy':cy},tr);e('a:avLst',parent=e('a:prstGeom',{'prst':'rect'},sp))
        caption=self.caption('Hình',title)
        if note:self.note(caption,'ẢNH TẠM — '+note+' Nguồn ảnh: '+str(path.relative_to(ROOT)))

    def equation(self,text):
        self.equations+=1
        p=self.p(style='Equation',align='center')
        math=E.SubElement(p,'{'+M+'}oMathPara');m=E.SubElement(math,'{'+M+'}oMath')
        from thesis_equations import equations,add
        index=len(self.doc.findall('.//{'+M+'}oMath'))-1
        add(m,equations()[index])
        self.run(p,f'    ({self.chapter}.{self.equations})')

    def hyperlink(self,text,url):
        p=self.p(style='Reference');rid='link'+str(len(self.links)+1);self.links.append((rid,url))
        link=e('w:hyperlink',{'r:id':rid},p);r=self.run(link,text+' '+url)
        rp=e('w:rPr');e('w:color',{'w:val':'000000'},rp);e('w:u',{'w:val':'single'},rp);r.insert(0,rp)

    def heading(self,title,level):
        if title.startswith('CHƯƠNG '):self.chapter=int(re.search(r'\d+',title)[0]);self.equations=0
        self.headings.append(title);self.p(title,'Heading'+str(level),'center' if level==1 else 'left')

    def section(self,final=False,number_format=None,start=None,footer='footer'):
        if final:s=e('w:sectPr',parent=self.body)
        else:s=e('w:sectPr',parent=self.p().find(x.q('w:pPr')))
        e('w:footerReference',{'w:type':'default','r:id':footer},s)
        e('w:type',{'w:val':'nextPage'},s)
        e('w:pgSz',{'w:w':11906,'w:h':16838},s)
        e('w:pgMar',{'w:top':1418,'w:bottom':1418,'w:left':1701,'w:right':1134,'w:header':720,'w:footer':720},s)
        if number_format or start:
            e('w:pgNumType',{**({'w:fmt':number_format} if number_format else {}),**({'w:start':start} if start else {})},s)

    def front(self):
        for text in ['TRƯỜNG ĐẠI HỌC KIẾN TRÚC HÀ NỘI','KHOA CÔNG NGHỆ THÔNG TIN']:
            self.p(text,'CoverSmall','center')
        self.p('','CoverGap');self.p('ĐỒ ÁN TỐT NGHIỆP','CoverTitle','center');self.p('','CoverGap')
        p=self.p('XÂY DỰNG HỆ THỐNG THƯƠNG MẠI ĐIỆN TỬ THỜI TRANG TÍCH HỢP GỢI Ý SẢN PHẨM CÁ NHÂN HÓA','CoverTitle','center')
        self.note(p,'Xác nhận tên đề tài chính thức trên quyết định giao đề tài; tên hiện tại được diễn đạt theo sản phẩm HCL Fashion.')
        self.p('HCL FASHION','CoverSmall','center');self.p('','CoverGap')
        for t in ['Sinh viên thực hiện: Hoàng Công Lập','Mã sinh viên: 2255010122','Lớp: 22CN2','Giảng viên hướng dẫn: [BỔ SUNG HỌ TÊN, HỌC HÀM/HỌC VỊ]']:
            self.p(t,'CoverInfo')
        self.p('','CoverGap');self.p('Hà Nội, tháng 11 năm 2026','CoverSmall','center')
        self.section(footer='blankFooter',number_format='decimal',start=1)
        self.p('LỜI CẢM ƠN','FrontHeading','center')
        self.p('Em xin trân trọng cảm ơn các thầy, cô Khoa Công nghệ thông tin, Trường Đại học Kiến trúc Hà Nội đã trang bị kiến thức và phương pháp làm việc để em thực hiện đồ án tốt nghiệp. Em đặc biệt cảm ơn giảng viên hướng dẫn đã góp ý về phạm vi nghiên cứu, cách phân tích hệ thống và cách trình bày kết quả trong suốt quá trình thực hiện đề tài.')
        self.p('Em xin cảm ơn gia đình và bạn bè đã hỗ trợ, động viên trong quá trình học tập và hoàn thành sản phẩm. Những góp ý về trải nghiệm mua sắm và cách tổ chức nội dung giúp em nhìn nhận rõ hơn các yêu cầu thực tế của hệ thống.')
        self.p('Trong phạm vi thời gian và kinh nghiệm còn hạn chế, đồ án vẫn còn những nội dung cần tiếp tục kiểm chứng, đặc biệt là đánh giá chất lượng gợi ý trên dữ liệu người dùng thật. Em kính mong nhận được ý kiến của các thầy, cô để hoàn thiện sản phẩm và phương pháp nghiên cứu.')
        self.p('Sinh viên thực hiện\nHoàng Công Lập','Signature','right')
        self.p('LỜI CAM ĐOAN','FrontHeading','center',page=True)
        p=self.p('Em xin cam đoan nội dung nghiên cứu, thiết kế và triển khai trong đồ án này được trình bày trung thực theo quá trình thực hiện đề tài. Các tài liệu tham khảo được trích dẫn trong báo cáo; kết quả minh họa được phân biệt với số liệu kiểm thử và kết quả thực nghiệm. Những hạn chế chưa được kiểm chứng được nêu rõ, không trình bày thành kết quả đã đạt được.')
        self.note(p,'Sinh viên phải tự xác nhận tuyên bố về quyền tác giả, nguồn mã, tài nguyên giao diện và phạm vi đóng góp trước khi ký; đây là bản dự thảo lời cam đoan.')
        self.p('Em chịu trách nhiệm về tính chính xác của các thông tin được xác nhận trong bản báo cáo nộp chính thức.')
        self.p('Hà Nội, ngày … tháng … năm 2026\nSinh viên thực hiện\nHoàng Công Lập','Signature','right')
        self.p('LỜI MỞ ĐẦU','FrontHeading','center',page=True)
        self.p('Một cửa hàng thời trang trực tuyến cần đồng thời giải quyết hai yêu cầu: giao dịch mua bán phải nhất quán và sản phẩm được giới thiệu phải phù hợp với nhu cầu tại thời điểm mua sắm. Khi danh mục tăng về số lượng, màu sắc và kích cỡ, việc chỉ sắp xếp theo giá hoặc thời gian đăng bán chưa tận dụng được lịch sử tương tác của từng người dùng. Tuy nhiên, bổ sung gợi ý cũng không được làm gián đoạn giỏ hàng, thanh toán hoặc việc kiểm soát tồn kho.')
        self.p('Đề tài xây dựng HCL Fashion theo hướng kết hợp các nghiệp vụ thương mại điện tử với cơ chế gợi ý tính điểm đa yếu tố. Việc lựa chọn một mô hình có thể giải thích giúp đối chiếu từng đóng góp vào điểm số, xử lý người dùng mới và trình bày rõ nguyên nhân thay đổi thứ hạng. Kiến trúc tính trước và xếp hạng theo ngữ cảnh được sử dụng để cân bằng chi phí tính toán với khả năng phản ánh ý định mua sắm gần đây.')
        self.p('Báo cáo trình bày lần lượt cơ sở lựa chọn giải pháp, phân tích và thiết kế, triển khai và kiểm thử, sau cùng là kết luận và hướng phát triển. Trọng tâm đánh giá gồm tính đúng của luồng giao dịch, khả năng kiểm soát truy cập và mức độ tái lập của thuật toán. Chất lượng xếp hạng được xem là một câu hỏi thực nghiệm riêng, cần dữ liệu kiểm chứng và phương án đối sánh trước khi kết luận về hiệu quả kinh doanh.')
        self.p('MỤC LỤC','FrontHeading','center',page=True)
        self.field(self.p(style='Reference'),r' TOC \o "1-3" \h \z \u ','Mục lục tự động')
        for title,instr in [('DANH MỤC BẢNG BIỂU',r' TOC \h \z \c "Bảng" '),('DANH MỤC HÌNH ẢNH',r' TOC \h \z \c "Hình" ')]:
            self.p(title,'FrontHeading','center',page=True);self.field(self.p(style='Reference'),instr,'Danh mục tự động')
        self.p('DANH MỤC KÝ HIỆU VÀ CHỮ VIẾT TẮT','FrontHeading','center',page=True)
        self.table([['Ký hiệu','Diễn giải'],['API','Giao diện lập trình ứng dụng'],['JWT','JSON Web Token — thông tin xác thực có chữ ký'],['REST','Phong cách thiết kế giao diện tài nguyên trên HTTP'],['RBAC','Kiểm soát truy cập theo vai trò'],['ERD','Biểu đồ thực thể và mối quan hệ'],['PK / FK / UQ','Khóa chính / Khóa ngoại / Ràng buộc duy nhất'],['SKU','Mã định danh một biến thể bán hàng'],['TTL','Thời gian tồn tại của dữ liệu bộ đệm'],['MQ / DLQ','Hàng đợi thông điệp / Hàng đợi thông điệp lỗi'],['SSE','Kết nối sự kiện một chiều từ máy chủ đến trình duyệt'],['COD','Thanh toán khi nhận hàng'],['CTR','Tỷ lệ lượt hiển thị được nhấp'],['NDCG@K','Độ lợi tích lũy chiết khấu chuẩn hóa tại K vị trí'],['P@K / R@K','Độ chính xác / Độ bao phủ mục liên quan tại K vị trí'],['u, p, e, t','Người dùng, sản phẩm, sự kiện, thời điểm đánh giá'],['C, B, I, P, R','Tín hiệu danh mục, thương hiệu, tương tác, phổ biến, đánh giá'],['K / N','Số kết quả trả về / số ứng viên được xét']])
        self.section(number_format='lowerRoman',start=1)

    def parse(self):
        lines=SOURCE.read_text(encoding='utf-8').splitlines();i=0;pending=None
        while i<len(lines):
            line=lines[i].strip();i+=1
            if not line:continue
            if line.startswith('#'):
                m=re.match(r'(#{1,3}) (.*)',line);self.heading(m[2],len(m[1]));continue
            if line.startswith('@table '):pending=line[7:];continue
            if line.startswith('|'):
                rows=[]
                while True:
                    cells=[v.strip() for v in line.strip('|').split('|')]
                    if not all(re.fullmatch(r':?-+:?',v) for v in cells):rows.append(cells)
                    if i>=len(lines) or not lines[i].strip().startswith('|'):break
                    line=lines[i].strip();i+=1
                self.table(rows,pending);pending=None;continue
            if line.startswith('@fig '):
                vals=line[5:].split(' | ');self.picture(vals[0],vals[1],float(vals[2]),vals[3] if len(vals)>3 else '');continue
            if line.startswith('@eq '):self.equation(line[4:]);continue
            if line.startswith('@ref '):
                text,url=line[5:].split(' | ');self.hyperlink(text,url);continue
            if line=='@review':self.review();continue
            if line=='@schema':self.schema();continue
            if line=='@dictionary':self.dictionary();continue
            if line.startswith('@note '):self.note(self.body[-1],line[6:]);continue
            if line.startswith('@code '):self.p(line[6:],'Code');continue
            self.p(line)

    def schema(self):
        data=json.loads((ROOT/'docs/diagrams/database-20261109/schema-evidence.json').read_text(encoding='utf-8'))['tables']
        rows=[['Bảng','Số cột','Vai trò trong mô hình']]
        for name,t in data.items():rows.append([name,str(len(t['columns'])),t['meaning']])
        self.table(rows,'Danh mục đầy đủ các bảng dữ liệu ứng dụng')

    def dictionary(self):
        source=(ROOT/'docs/diagrams/database-20261109/2.4.3-tu-dien-du-lieu.md').read_text(encoding='utf-8')
        chosen=['users','products','product_variants','inventory','orders','order_items','user_events','user_preference_snapshots','recommendation_telemetry']
        for name in chosen:
            match=re.search(r'^## '+name+r' — ([^\n]+)\n(.*?)(?=\n## |\Z)',source,re.M|re.S)
            assert match,name
            rows=[['Trường','Kiểu','Bắt buộc','Khóa / liên kết','Ý nghĩa']]
            for line in match[2].splitlines():
                if not line.startswith('|') or line.startswith('|---') or line.startswith('| Cột'):continue
                v=[s.strip().replace('`','') for s in line.strip('|').split('|')]
                assert len(v)==6,(name,v)
                key=re.sub(r'; DELETE [A-Z ]+','',v[4])
                key=re.sub(r'\b(PK|UQ)\('+re.escape(v[0])+r'\)',r'\1',key)
                key=re.sub(r'FK\('+re.escape(v[0])+r'\)\s*→','FK →',key)
                rows.append([v[0],v[1],v[2],key,v[5]])
            self.table(rows,name+' — '+match[1],widths=[2350,1400,950,1900,2471])
            rules=re.search(r'```sql\n(.*?)\n```',match[2],re.S)
            if rules:
                # Full definitions remain in the original reviewed dictionary; quote selected checks only.
                checks=[s.strip().replace('`','') for s in rules[1].splitlines() if 'CHECK' in s or 'UNIQUE' in s]
                if checks:self.p('Ràng buộc tiêu biểu: '+'; '.join(checks[:3])+'.','Reference')

    def review(self):
        self.table([['Nội dung','Việc cần hoàn thiện trước khi nộp'],['Thông tin hành chính','Xác nhận tên đề tài, tên giảng viên hướng dẫn, ngày ký và mẫu bìa chính thức.'],['Lời cam đoan','Tự xác nhận đóng góp, nguồn mã và quyền sử dụng ảnh/tài nguyên trước khi ký.'],['Sơ đồ','Thay các ảnh có nhận xét “ẢNH TẠM” bằng bản xuất từ Draw.io đã duyệt. Không dùng phiên bản cũ để phản biện cấu trúc mới.'],['Ảnh giao diện','Thay dữ liệu kiểm thử và ảnh có sản phẩm giả lập bằng ảnh demo hoàn thiện; kiểm tra quyền sử dụng hình ảnh.'],['Chất lượng gợi ý','Thực hiện đánh giá theo thời gian với baseline; điền số người dùng, số sự kiện, P@K, R@K, NDCG@K và độ bao phủ.'],['Hiệu năng','Bổ sung CPU/RAM, dữ liệu, cấu hình, số mẫu, tải đồng thời, p50/p95/p99 và tỷ lệ lỗi của lần đo cuối.'],['Kiểm thử nghiệm thu','Chạy hồi quy tại phiên bản nộp; ghi kết quả thực tế, ca bỏ qua và các phụ thuộc được giả lập.'],['Triển khai','Xác nhận cấu hình demo cuối, đường dẫn truy cập và trạng thái dịch vụ khi bảo vệ; không coi cấu hình có trong dự án là bằng chứng đang hoạt động.'],['Bảo mật','Đối chiếu chính sách token, CORS, dữ liệu nhạy cảm, dữ liệu thử và quyền truy cập ở môi trường nộp.'],['Trình bày','Cập nhật mục lục/danh mục sau khi thay ảnh; kiểm tra tổng số trang, nhãn hình và công thức.']],'Danh sách rà soát trước khi nộp')
        self.table([['Hình','Ảnh tạm và hướng thay thế']]+[[str(v['number']),v['note']] for v in self.images if v['temporary']],'Danh sách ảnh cần đối chiếu hoặc thay thế')

    def styles(self):
        styles=e('w:styles');dd=e('w:docDefaults',parent=styles)
        rp=e('w:rPr',parent=e('w:rPrDefault',parent=dd));self.font(rp,26)
        for name in ['Normal','Heading1','Heading2','Heading3','FrontHeading','TableText','Caption','Reference','Equation','Code','Image','Spacer','Signature','CoverTitle','CoverSmall','CoverInfo','CoverGap','TOC1','TOC2','TOC3']:
            st=e('w:style',{'w:type':'paragraph','w:styleId':name,**({'w:default':1} if name=='Normal' else {})},styles)
            e('w:name',{'w:val':('heading '+name[-1]) if name.startswith('Heading') else name},st)
            if name!='Normal':e('w:basedOn',{'w:val':'Normal'},st)
            pp=e('w:pPr',parent=st);e('w:widowControl',parent=pp)
            e('w:spacing',{'w:line':312 if name in ['Normal','Signature'] else 240,'w:lineRule':'auto','w:before':100 if name.startswith('Heading') else 0,'w:after':70 if name=='Normal' else 60},pp)
            e('w:ind',{'w:firstLine':567 if name=='Normal' else 0},pp)
            e('w:jc',{'w:val':'both' if name=='Normal' else 'left'},pp)
            size=26
            if name.startswith('Heading'):
                size=28;e('w:outlineLvl',{'w:val':int(name[-1])-1},pp);e('w:keepNext',parent=pp);e('w:keepLines',parent=pp)
                if name=='Heading1':e('w:pageBreakBefore',parent=pp)
            if name=='FrontHeading':size=28;e('w:keepNext',parent=pp)
            if name in ['TableText','Caption','Reference','TOC3']:size=23
            if name=='Code':size=21
            if name=='CoverTitle':size=32
            if name.startswith('Cover'):e('w:spacing',{'w:before':120,'w:after':120,'w:line':360,'w:lineRule':'auto'},pp)
            if name=='CoverGap':size=28;e('w:spacing',{'w:before':180,'w:after':180},pp)
            if name in ['Image','Spacer']:size=4;e('w:spacing',{'w:before':0,'w:after':0,'w:line':240,'w:lineRule':'auto'},pp)
            rp=e('w:rPr',parent=st);self.font(rp,size,'Consolas' if name=='Code' else 'Times New Roman')
            if name.startswith('Heading') or name in ['FrontHeading','CoverTitle','CoverSmall']:e('w:b',parent=rp)
            if name=='Caption':e('w:i',parent=rp)
        return styles

    @staticmethod
    def font(rp,size,family='Times New Roman'):
        e('w:rFonts',{f'w:{k}':family for k in ['ascii','hAnsi','eastAsia','cs']},rp);e('w:sz',{'w:val':size},rp);e('w:szCs',{'w:val':size},rp)

    def save(self):
        self.section(True,number_format='decimal',start=1)
        footer=e('w:ftr');p=e('w:p',parent=footer);e('w:jc',{'w:val':'center'},e('w:pPr',parent=p));self.field(p,' PAGE ')
        comments=e('w:comments')
        for i,text in enumerate(self.comments):
            c=e('w:comment',{'w:id':i,'w:author':'Rà soát báo cáo','w:date':'2026-11-10T00:00:00Z'},comments);self.run(e('w:p',parent=c),text)
        settings=e('w:settings');e('w:updateFields',{'w:val':'true'},settings)
        mathpr=E.SubElement(settings,'{'+M+'}mathPr');E.SubElement(mathpr,'{'+M+'}mathFont',{'{'+M+'}val':'Cambria Math'})
        compat=e('w:compat',parent=settings);e('w:compatSetting',{'w:name':'compatibilityMode','w:uri':'http://schemas.microsoft.com/office/word','w:val':15},compat)
        relns='http://schemas.openxmlformats.org/package/2006/relationships'
        rel=E.Element('Relationships',xmlns=relns)
        for rid,kind,target in [('styles','styles','styles.xml'),('footer','footer','footer1.xml'),('blankFooter','footer','footer2.xml'),('settings','settings','settings.xml'),('comments','comments','comments.xml')]:E.SubElement(rel,'Relationship',Id=rid,Type=x.NS['r']+'/'+kind,Target=target)
        for i,(name,_) in enumerate(self.media,1):E.SubElement(rel,'Relationship',Id=f'img{i}',Type=x.NS['r']+'/image',Target='media/'+name)
        for rid,url in self.links:E.SubElement(rel,'Relationship',Id=rid,Type=x.NS['r']+'/hyperlink',Target=url,TargetMode='External')
        package=E.Element('Relationships',xmlns=relns);E.SubElement(package,'Relationship',Id='root',Type=x.NS['r']+'/officeDocument',Target='word/document.xml')
        types=E.Element('Types',xmlns='http://schemas.openxmlformats.org/package/2006/content-types')
        for ext,ct in [('rels','application/vnd.openxmlformats-package.relationships+xml'),('xml','application/xml'),('png','image/png')]:E.SubElement(types,'Default',Extension=ext,ContentType=ct)
        parts={'word/document.xml':self.doc,'word/styles.xml':self.styles(),'word/settings.xml':settings,'word/footer1.xml':footer,'word/footer2.xml':e('w:ftr'),'word/comments.xml':comments}
        for part,ct in [('document.xml','document.main'),('styles.xml','styles'),('settings.xml','settings'),('footer1.xml','footer'),('footer2.xml','footer'),('comments.xml','comments')]:E.SubElement(types,'Override',PartName='/word/'+part,ContentType='application/vnd.openxmlformats-officedocument.wordprocessingml.'+ct+'+xml')
        parts.update({'[Content_Types].xml':types,'_rels/.rels':package,'word/_rels/document.xml.rels':rel})
        with zipfile.ZipFile(OUT,'w',zipfile.ZIP_DEFLATED) as z:
            for name,node in parts.items():z.writestr(name,E.tostring(node,encoding='utf-8',xml_declaration=True))
            for name,data in self.media:z.writestr('word/media/'+name,data)
        with zipfile.ZipFile(OUT) as z:
            assert z.testzip() is None
            for name in z.namelist():
                if name.endswith(('.xml','.rels')):E.fromstring(z.read(name))
        manifest=dict(output=str(OUT),template=str(TEMPLATE),font='Times New Roman',size=13,lineSpacing=1.3,headings=self.headings,images=self.images,tables=self.tables,comments=len(self.comments),equations=len(self.doc.findall('.//{'+M+'}oMath')),zipXML='PASS')
        (BASE/'manifest.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2),encoding='utf-8')
        print(json.dumps({k:v for k,v in manifest.items() if k not in ['images','headings','tables']},ensure_ascii=False))

if __name__=='__main__':
    BASE.mkdir(parents=True,exist_ok=True);OUT.parent.mkdir(exist_ok=True)
    report=Thesis();report.front();report.parse();report.save()

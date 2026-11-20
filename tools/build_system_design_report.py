"""Assemble the Vietnamese system-design report, editable diagrams and Word package."""
from pathlib import Path
from xml.etree import ElementTree as E
import argparse
import hashlib
import json
import re
import shutil
import zipfile

import fitz
import generate_thesis_draft as x

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / 'deliverables/system-design-20261108'
OUT = ROOT / 'deliverables/Bao_cao_dac_ta_thiet_ke_HCL_Fashion_20261108.docx'
EVIDENCE = ROOT / 'backups/system-design-20261108'
ASVG = 'http://schemas.microsoft.com/office/drawing/2016/SVG/main'
E.register_namespace('asvg', ASVG)
NS = x.NS
TITLE = 'BÁO CÁO ĐẶC TẢ VÀ THIẾT KẾ SƠ ĐỒ HỆ THỐNG HCL FASHION'

TERMS = [
    ['Khách vãng lai', 'Người truy cập chưa đăng nhập; được tra cứu, sử dụng giỏ hàng trên trình duyệt và xem gợi ý.'],
    ['Khách hàng thành viên', 'Người có tài khoản hợp lệ; được đặt hàng và quản lý thông tin của mình.'],
    ['Quản trị viên', 'Người có quyền quản trị các nghiệp vụ cửa hàng theo phạm vi được cấp.'],
    ['Xác thực người dùng', 'Kiểm tra danh tính và tính hợp lệ của phiên truy cập.'],
    ['Phân quyền truy cập', 'Kiểm tra người dùng có quyền thực hiện nghiệp vụ hoặc sở hữu dữ liệu hay không.'],
    ['Lựa chọn sản phẩm', 'Một lựa chọn màu sắc, kích cỡ tương ứng với mã hàng được bán và quản lý tồn kho.'],
    ['Giữ hàng cho đơn', 'Tạm dành số lượng cho một đơn đã được tiếp nhận; thêm vào giỏ chưa giữ hàng.'],
    ['Xác nhận đơn hàng', 'Tiếp nhận đơn vào quy trình xử lý; chưa đồng nghĩa đã nhận tiền, đặc biệt khi trả tiền lúc nhận hàng.'],
    ['Xác nhận thanh toán', 'Ghi nhận tiền đã được xác minh qua cổng thanh toán hoặc đã thu khi giao hàng.'],
    ['Yêu cầu trả hàng', 'Hồ sơ đề nghị trả toàn bộ đơn; quyết định chấp nhận không tự chuyển tiền hoàn cho khách.'],
    ['Gợi ý sản phẩm', 'Danh sách sản phẩm được lựa chọn theo thông tin hiện có và hoạt động mua sắm phù hợp.'],
    ['Lượt hiển thị hợp lệ', 'Một lần gợi ý đáp ứng điều kiện quan sát; được phân biệt với lượt nhấp vào gợi ý.'],
    ['Cập nhật gợi ý theo hoạt động', 'Tính lại khi đủ điều kiện; kết quả mới được dùng khi có yêu cầu lấy danh sách tiếp theo.'],
]
SCOPE = [
    ['Tài khoản', 'Đăng ký, xác minh email, mật khẩu hoặc Google, hồ sơ và địa chỉ', 'Chưa có đăng nhập bằng mã dùng một lần hoặc cấp quyền tùy ý qua giao diện quản trị.'],
    ['Mua sắm', 'Tra cứu, lựa chọn màu/kích cỡ, yêu thích, giỏ hàng và lịch sử xem', 'Giỏ hàng chưa bảo đảm giữ hàng; kiểm tra lại khi đặt hàng.'],
    ['Thanh toán', 'Trả tiền khi nhận hàng và ZaloPay; xác minh thông báo kết quả', 'Không mô hình hóa cổng VNPAY hoặc hóa đơn điện tử khi chưa có nghiệp vụ tương ứng.'],
    ['Giao và trả hàng', 'Cập nhật trạng thái giao hàng; yêu cầu trả toàn đơn theo điều kiện', 'Chưa tích hợp theo dõi vận đơn của hãng vận chuyển, trả một phần hoặc tự động chuyển tiền hoàn.'],
    ['Quản trị', 'Sản phẩm, tồn kho, giảm giá, đơn hàng, người dùng, đánh giá và thông báo', 'Phạm vi một cửa hàng; chưa có mua hàng từ nhà cung cấp hoặc quản lý nhiều kho.'],
    ['Gợi ý và báo cáo', 'Gợi ý theo hoạt động/giỏ hàng, thống kê kinh doanh và hiệu quả hiển thị', 'Chỉ số nhấp chưa đủ chứng minh tăng doanh thu; không tự đổi danh sách khách đang xem.'],
]
NOTATION = [
    ['Ngữ cảnh dữ liệu', 'Một tiến trình trung tâm; tác nhân ngoài là hình chữ nhật; tên luồng là dữ liệu nghiệp vụ.', 'Ký pháp luồng dữ liệu theo Yourdon–DeMarco.'],
    ['Phân rã chức năng', 'Cây chức năng; liên kết thể hiện quan hệ cha–con, không thể hiện trình tự thao tác.', 'Hai khối người dùng và quản trị; phân rã riêng để bảo đảm dễ đọc.'],
    ['Ca sử dụng', 'Tác nhân ngoài ranh giới; ca sử dụng bên trong; quan hệ bao gồm và mở rộng có hướng.', '«include» từ ca gọi đến ca bắt buộc; «extend» từ ca bổ sung đến ca cơ sở với điều kiện.'],
    ['Hoạt động và tuần tự', 'Nhánh quyết định có điều kiện; làn trách nhiệm, thông điệp và phản hồi được phân biệt.', 'UML 2.5.1; các luồng nghiệp vụ ở đây dùng biểu đồ hoạt động UML.'],
    ['Trạng thái', 'Trạng thái, điều kiện và sự kiện chuyển được phân biệt.', 'Tách vòng đời đơn hàng, thanh toán và yêu cầu trả hàng.'],
    ['Dữ liệu', 'Chân quạ cho bội số; PK là khóa chính, FK là khóa ngoại, UK là khóa duy nhất.', '0..1: không hoặc một; 1: đúng một; 0..N: không hoặc nhiều; 1..N: ít nhất một.'],
    ['Màn hình và triển khai', 'Điều hướng thể hiện quyền và đường đi; triển khai thể hiện nút và kết nối.', 'Điều hướng là góc nhìn trải nghiệm; triển khai dùng UML.'],
]
REFERENCES = [
    ('[1] Object Management Group. Unified Modeling Language 2.5.1.', 'https://www.omg.org/spec/UML/2.5.1'),
    ('[2] PlantUML. Use case diagram.', 'https://plantuml.com/use-case-diagram'),
    ('[3] PlantUML. Information Engineering diagram.', 'https://plantuml.com/ie-diagram'),
    ('[4] PlantUML. Activity diagram.', 'https://plantuml.com/activity-diagram-beta'),
]


class Document:
    def __init__(self):
        self.doc = x.elem('w:document')
        self.body = x.elem('w:body', parent=self.doc)
        self.media = []
        self.images = []
        self.links = []

    def paragraph(self, text='', style='Normal', bold=False, page=False, align=None):
        p = x.elem('w:p', parent=self.body)
        pp = x.elem('w:pPr', parent=p)
        x.elem('w:pStyle', {'w:val': style}, pp)
        if page:
            x.elem('w:pageBreakBefore', parent=pp)
        if align:
            x.elem('w:jc', {'w:val': align}, pp)
        if text:
            r = x.elem('w:r', parent=p)
            if bold:
                x.elem('w:b', parent=x.elem('w:rPr', parent=r))
            t = x.elem('w:t', parent=r, text=str(text))
            t.set('{http://www.w3.org/XML/1998/namespace}space', 'preserve')
        return p

    def hyperlink(self, label, url):
        p = self.paragraph()
        rid = f'link{len(self.links)+1}'
        self.links.append((rid, url))
        link = x.elem('w:hyperlink', {'r:id': rid}, p)
        run = x.elem('w:r', parent=link)
        rp = x.elem('w:rPr', parent=run)
        x.elem('w:color', {'w:val': '1D4ED8'}, rp)
        x.elem('w:u', {'w:val': 'single'}, rp)
        x.elem('w:t', parent=run, text=label)

    def table(self, headers, rows, widths=None):
        count = len(headers)
        widths = widths or ([2200, 7297] if count == 2 else [2100, 3698, 3699])
        if count == 4 and widths == [2100, 3698, 3699]:
            widths = [850, 2450, 1800, 4397]
        assert count == len(widths)
        tbl = x.elem('w:tbl', parent=self.body)
        pr = x.elem('w:tblPr', parent=tbl)
        x.elem('w:tblW', {'w:w': sum(widths), 'w:type': 'dxa'}, pr)
        x.elem('w:tblLayout', {'w:type': 'fixed'}, pr)
        borders = x.elem('w:tblBorders', parent=pr)
        for side in ['top', 'left', 'bottom', 'right', 'insideH', 'insideV']:
            x.elem('w:'+side, {'w:val': 'single', 'w:sz': 4, 'w:color': 'CBD5E1'}, borders)
        margins = x.elem('w:tblCellMar', parent=pr)
        for side in ['top','left','bottom','right']:
            x.elem('w:'+side, {'w:w': 75, 'w:type': 'dxa'}, margins)
        grid = x.elem('w:tblGrid', parent=tbl)
        for width in widths:
            x.elem('w:gridCol', {'w:w': width}, grid)
        for index, row in enumerate([headers]+list(rows)):
            assert len(row) == count
            tr = x.elem('w:tr', parent=tbl)
            trp = x.elem('w:trPr', parent=tr)
            x.elem('w:cantSplit', parent=trp)
            if index == 0:
                x.elem('w:tblHeader', parent=trp)
            for width, value in zip(widths, row):
                tc = x.elem('w:tc', parent=tr)
                cp = x.elem('w:tcPr', parent=tc)
                x.elem('w:tcW', {'w:w': width, 'w:type': 'dxa'}, cp)
                if index == 0:
                    x.elem('w:shd', {'w:fill': 'E2E8F0'}, cp)
                p = x.elem('w:p', parent=tc)
                x.elem('w:pStyle', {'w:val': 'TableText'}, x.elem('w:pPr', parent=p))
                r = x.elem('w:r', parent=p)
                if index == 0:
                    x.elem('w:b', parent=x.elem('w:rPr', parent=r))
                x.elem('w:t', parent=r, text=str(value))
        self.paragraph()

    def section(self, width=11906, height=16838, final=False):
        if final:
            sect = x.elem('w:sectPr', parent=self.body)
        else:
            p = self.paragraph()
            sect = x.elem('w:sectPr', parent=p.find(x.q('w:pPr')))
        x.elem('w:footerReference', {'w:type': 'default', 'r:id': 'footer'}, sect)
        x.elem('w:type', {'w:val': 'nextPage'}, sect)
        attrs = {'w:w': width, 'w:h': height}
        if width > height:
            attrs['w:orient'] = 'landscape'
        x.elem('w:pgSz', attrs, sect)
        x.elem('w:pgMar', {'w:top': 1134, 'w:bottom': 1134, 'w:left': 1417,
                           'w:right': 992, 'w:header': 400, 'w:footer': 400}, sect)

    def picture(self, path, caption, pw, ph):
        svg = path.read_bytes()
        view = fitz.open(path)
        width, height = view[0].rect.width, view[0].rect.height
        factor = min(2.0, 4600/max(width, height))
        png = view[0].get_pixmap(matrix=fitz.Matrix(factor, factor), alpha=False).tobytes('png')
        view.close()
        n = len(self.images)+1
        self.media.extend([(f'image{n}.png', png), (f'image{n}.svg', svg)])
        p = self.paragraph(align='center')
        drawing = x.elem('w:drawing', parent=x.elem('w:r', parent=p))
        inline = x.elem('wp:inline', {'distT': 0, 'distB': 0, 'distL': 0, 'distR': 0}, drawing)
        scale = min((pw-2600)*635/width, (ph-4900)*635/height)
        cx, cy = int(width*scale), int(height*scale)
        x.elem('wp:extent', {'cx': cx, 'cy': cy}, inline)
        x.elem('wp:docPr', {'id': n, 'name': f'Hình {n}', 'descr': caption}, inline)
        lock = x.elem('wp:cNvGraphicFramePr', parent=inline)
        x.elem('a:graphicFrameLocks', {'noChangeAspect': 1}, lock)
        graphic = x.elem('a:graphic', parent=inline)
        data = x.elem('a:graphicData', {'uri': NS['pic']}, graphic)
        pic = x.elem('pic:pic', parent=data)
        nv = x.elem('pic:nvPicPr', parent=pic)
        x.elem('pic:cNvPr', {'id': n, 'name': path.name}, nv)
        x.elem('pic:cNvPicPr', parent=nv)
        fill = x.elem('pic:blipFill', parent=pic)
        blip = x.elem('a:blip', {'r:embed': f'png{n}'}, fill)
        ext = x.elem('a:ext', {'uri': '{96DAC541-7B7A-43D3-8B79-37D633B846F1}'}, x.elem('a:extLst', parent=blip))
        E.SubElement(ext, '{'+ASVG+'}svgBlip', {x.q('r:embed'): f'svg{n}'})
        x.elem('a:fillRect', parent=x.elem('a:stretch', parent=fill))
        sp = x.elem('pic:spPr', parent=pic)
        tr = x.elem('a:xfrm', parent=sp)
        x.elem('a:off', {'x': 0, 'y': 0}, tr)
        x.elem('a:ext', {'cx': cx, 'cy': cy}, tr)
        x.elem('a:avLst', parent=x.elem('a:prstGeom', {'prst': 'rect'}, sp))
        self.images.append({'caption': caption, 'source': path.name, 'width': width,
                            'height': height, 'pageTwips': [pw, ph],
                            'sha256': hashlib.sha256(svg).hexdigest()})

    def write(self):
        styles = make_styles()
        footer = x.elem('w:ftr')
        p = x.elem('w:p', parent=footer)
        pp = x.elem('w:pPr', parent=p)
        x.elem('w:jc', {'w:val': 'right'}, pp)
        r = x.elem('w:r', parent=p)
        x.elem('w:t', parent=r, text='HCL Fashion • Đặc tả và thiết kế hệ thống | ')
        field = x.elem('w:fldSimple', {'w:instr': 'PAGE'}, p)
        x.elem('w:t', parent=x.elem('w:r', parent=field), text='1')
        settings = x.elem('w:settings')
        x.elem('w:updateFields', {'w:val': 'true'}, settings)
        compat = x.elem('w:compat', parent=settings)
        x.elem('w:compatSetting', {'w:name': 'compatibilityMode', 'w:uri': 'http://schemas.microsoft.com/office/word', 'w:val': 15}, compat)
        relns = 'http://schemas.openxmlformats.org/package/2006/relationships'
        rel = E.Element('Relationships', xmlns=relns)
        for rid, kind, target in [('styles','styles','styles.xml'), ('footer','footer','footer1.xml'), ('settings','settings','settings.xml')]:
            E.SubElement(rel, 'Relationship', Id=rid, Type=NS['r']+'/'+kind, Target=target)
        for n in range(1, len(self.images)+1):
            for suffix in ['png','svg']:
                E.SubElement(rel, 'Relationship', Id=f'{suffix}{n}', Type=NS['r']+'/image', Target=f'media/image{n}.{suffix}')
        for rid, url in self.links:
            E.SubElement(rel, 'Relationship', Id=rid, Type=NS['r']+'/hyperlink', Target=url, TargetMode='External')
        package = E.Element('Relationships', xmlns=relns)
        E.SubElement(package, 'Relationship', Id='document', Type=NS['r']+'/officeDocument', Target='word/document.xml')
        types = E.Element('Types', xmlns='http://schemas.openxmlformats.org/package/2006/content-types')
        for ext, ct in [('rels','application/vnd.openxmlformats-package.relationships+xml'),('xml','application/xml'),('png','image/png'),('svg','image/svg+xml')]:
            E.SubElement(types, 'Default', Extension=ext, ContentType=ct)
        for path, ct in [('document.xml','document.main'),('styles.xml','styles'),('footer1.xml','footer'),('settings.xml','settings')]:
            E.SubElement(types,'Override',PartName='/word/'+path,ContentType='application/vnd.openxmlformats-officedocument.wordprocessingml.'+ct+'+xml')
        with zipfile.ZipFile(OUT, 'w', zipfile.ZIP_DEFLATED) as z:
            for path, node in {'[Content_Types].xml': types, '_rels/.rels': package,
                               'word/document.xml': self.doc, 'word/styles.xml': styles,
                               'word/settings.xml': settings, 'word/footer1.xml': footer,
                               'word/_rels/document.xml.rels': rel}.items():
                z.writestr(path, x.xml(node))
            for name, data in self.media:
                z.writestr('word/media/'+name, data)


def make_styles():
    styles = x.elem('w:styles')
    for name in ['Normal','Title','Heading1','Heading2','Heading3','Caption','TableText','DiagramCode','TOC1','TOC2']:
        attrs = {'w:type': 'paragraph', 'w:styleId': name}
        if name == 'Normal':
            attrs['w:default'] = 1
        st = x.elem('w:style', attrs, styles)
        x.elem('w:name', {'w:val': 'heading '+name[-1] if name.startswith('Heading') else name}, st)
        if name != 'Normal':
            x.elem('w:basedOn', {'w:val': 'Normal'}, st)
        pp = x.elem('w:pPr', parent=st)
        code = name == 'DiagramCode'
        x.elem('w:spacing', {'w:before': 0 if code else 80, 'w:after': 0 if code else 90,
                             'w:line': 210 if code else 270, 'w:lineRule': 'auto'}, pp)
        if name.startswith('Heading'):
            x.elem('w:keepNext', parent=pp)
            x.elem('w:keepLines', parent=pp)
            x.elem('w:outlineLvl', {'w:val': int(name[-1])-1}, pp)
        if code:
            x.elem('w:shd', {'w:fill': 'F1F5F9'}, pp)
        rp = x.elem('w:rPr', parent=st)
        font = 'Consolas' if code else 'Times New Roman'
        x.elem('w:rFonts', {f'w:{k}': font for k in ['ascii','hAnsi','cs','eastAsia']}, rp)
        size = {'Title': 32, 'Heading1': 29, 'Heading2': 26, 'Heading3': 24,
                'Caption': 20, 'TableText': 21, 'DiagramCode': 17}.get(name, 24)
        x.elem('w:sz', {'w:val': size}, rp)
        x.elem('w:szCs', {'w:val': size}, rp)
        if name.startswith('Heading') or name == 'Title':
            x.elem('w:b', parent=rp)
    return styles


def md_table(headers, rows):
    def cells(values):
        return '| '+' | '.join(str(v).replace('|', '\\|').replace('\n', '<br>') for v in values)+' |'
    return '\n'.join([cells(headers), cells(['---']*len(headers))]+[cells(row) for row in rows])


def normalize_sections():
    all_sections = []
    for lane in ['business','behavior','data']:
        path = BASE/lane/'sections.json'
        content = json.loads(path.read_text(encoding='utf-8'))
        sections = content if isinstance(content, list) else content['sections']
        for section in sections:
            section['_lane'] = lane
            if lane == 'business':
                section['_chapter'] = 'context' if len(all_sections) < 4 else 'requirements'
            elif lane == 'behavior':
                section['_chapter'] = 'behavior'
            else:
                section['_chapter'] = 'deployment' if 'deployment' in section['file'] else 'data'
            file = BASE/lane/section['file']
            if not file.exists():
                file = next((BASE/lane).rglob(Path(section['file']).name))
            section['_source'] = file
            rendered = file.parent/'rendered'/file.with_suffix('.svg').name
            if not rendered.exists():
                rendered = next((BASE/lane).rglob(file.with_suffix('.svg').name))
            section['_svg'] = rendered
            all_sections.append(section)
    # Keep the six related data models together, followed by navigation and deployment.
    all_sections.sort(key=lambda s: (
        {'context': 0, 'requirements': 1, 'behavior': 2, 'data': 3, 'deployment': 4}[s['_chapter']],
        1 if s['_lane'] == 'data' and 'screen' in s['file'] else 0,
    ))
    return all_sections


def build():
    BASE.mkdir(parents=True, exist_ok=True)
    EVIDENCE.mkdir(parents=True, exist_ok=True)
    diagrams = BASE/'so-do'
    illustrations = BASE/'hinh-ve'
    diagrams.mkdir(exist_ok=True)
    illustrations.mkdir(exist_ok=True)
    sections = normalize_sections()
    prior_manifest = EVIDENCE/'manifest.json'
    if prior_manifest.exists():
        prior = json.loads(prior_manifest.read_text(encoding='utf-8'))
        for rec in prior.get('figures', []):
            for key in ['source', 'image']:
                old = (BASE/rec[key]).resolve()
                if old.parent in [diagrams.resolve(), illustrations.resolve()] and old.is_file():
                    old.unlink()
    inventory_raw = json.loads((BASE/'business/inventory.json').read_text(encoding='utf-8'))
    inventory = inventory_raw if isinstance(inventory_raw, list) else inventory_raw['use_cases']
    document = Document()
    document.paragraph('HCL FASHION', 'Title', align='center')
    document.paragraph(TITLE, 'Title', align='center')
    document.paragraph('Tài liệu phục vụ đồ án tốt nghiệp', align='center')
    document.paragraph('Ngày biên soạn: 08/11/2026', align='center')
    document.paragraph('Sinh viên: [Bổ sung] • Lớp: [Bổ sung]')
    document.paragraph('Giảng viên hướng dẫn: [Bổ sung]')
    document.paragraph('Báo cáo trình bày bối cảnh, chức năng, yêu cầu, quy trình nghiệp vụ, tương tác, dữ liệu, điều hướng và triển khai của hệ thống bán hàng thời trang HCL Fashion.')
    document.paragraph('Các mô hình được đối chiếu theo phạm vi chức năng khảo sát đến ngày 08/11/2026. Thông tin triển khai mô tả cấu trúc thiết kế, không thay thế việc kiểm tra vận hành tại thời điểm sử dụng.')
    document.paragraph(f'Bộ tài liệu gồm {len(sections)} sơ đồ và {len(inventory)} ca sử dụng. Mỗi sơ đồ có mục đích, mã PlantUML hoàn chỉnh, bảng giải thích và đánh giá; hình vector được nhúng để có thể phóng to.')
    document.paragraph('Phần dữ liệu gồm sáu ERD liên kết, bao quát 38 bảng, 309 thuộc tính và 52 quan hệ khóa ngoại theo định nghĩa dữ liệu được khảo sát. Các góc nhìn chỉ lặp bảng tham chiếu khi cần làm rõ quan hệ.')
    document.section()
    document.paragraph('MỤC LỤC', 'Title')
    field = x.elem('w:fldSimple', {'w:instr': ' TOC \\o "1-2" \\h \\z \\u '}, document.paragraph())
    x.elem('w:t', parent=x.elem('w:r', parent=field), text='Cập nhật mục lục trong Microsoft Word.')
    document.section()
    document.paragraph('1. Phạm vi, thuật ngữ và quy ước trình bày', 'Heading1')
    document.paragraph('1.1. Phạm vi nghiệp vụ', 'Heading2')
    document.table(['Phân hệ','Chức năng được mô tả','Giới hạn'], SCOPE)
    document.paragraph('1.2. Chuẩn hóa thuật ngữ', 'Heading2')
    document.table(['Thuật ngữ','Ý nghĩa sử dụng trong báo cáo'], TERMS)
    document.paragraph('1.3. Ký pháp và quy tắc đọc', 'Heading2')
    document.table(['Loại mô hình','Quy tắc đọc','Ký pháp'], NOTATION)
    document.paragraph('Quy ước UML tham chiếu tài liệu [1]; cách thể hiện ca sử dụng, dữ liệu và hoạt động bằng PlantUML theo [2]–[4]. Danh mục chức năng và luồng điều hướng là các góc nhìn bổ sung; mỗi liên kết được diễn giải theo loại mô hình của nó.')
    document.paragraph('Các hình ngữ cảnh không phân rã xử lý nội bộ. Các cây chức năng không dùng quan hệ bao gồm hay mở rộng của UML. Ở sơ đồ dữ liệu, quan hệ nghiệp vụ không có khóa ngoại được ghi rõ, không diễn giải thành ràng buộc vật lý.')
    document.paragraph('Mã PlantUML trong từng phần là một khối độc lập. Có thể mở bằng công cụ xem PlantUML hoặc tiện ích PlantUML của trình soạn thảo. Mermaid Live Editor dùng định dạng Mermaid; với bộ tài liệu này cần chọn công cụ hỗ trợ PlantUML. Không cần tài nguyên sơ đồ bên ngoài để kết xuất.')
    document.paragraph('1.4. Danh mục ca sử dụng', 'Heading2', page=True)
    inv_rows = [[r.get('id',r.get('uc_id','')), r.get('name',r.get('title','')), r.get('actor',r.get('primary_actor','')),r.get('description',r.get('summary',''))] for r in inventory]
    document.table(['Mã','Tên ca sử dụng','Tác nhân chính','Mô tả'], inv_rows)
    md = ['# '+TITLE, '', 'Ngày biên soạn: 08/11/2026', '',
          'Báo cáo phục vụ đồ án tốt nghiệp, mô tả phạm vi chức năng được khảo sát; thông tin triển khai không thay thế kiểm tra vận hành.', '',
          '## 1. Phạm vi, thuật ngữ và quy ước trình bày', '', '### 1.1. Phạm vi nghiệp vụ', '', md_table(['Phân hệ','Chức năng được mô tả','Giới hạn'],SCOPE), '',
          '### 1.2. Chuẩn hóa thuật ngữ', '', md_table(['Thuật ngữ','Ý nghĩa'],TERMS), '',
          '### 1.3. Ký pháp và cách đọc', '', md_table(['Loại mô hình','Quy tắc đọc','Ký pháp'],NOTATION), '',
          'Mỗi khối PlantUML độc lập và được kết xuất bằng công cụ hỗ trợ PlantUML. Quy ước UML theo [1], cách thể hiện bằng PlantUML theo [2]–[4].', '',
          '### 1.4. Danh mục ca sử dụng', '', md_table(['Mã','Tên ca sử dụng','Tác nhân chính','Mô tả'],inv_rows), '']
    chapters = {'context': '2. Mô hình hóa bối cảnh và phân rã chức năng',
                'requirements': '3. Mô hình hóa yêu cầu và tác nhân',
                'behavior': '4. Quy trình nghiệp vụ, tương tác và trạng thái',
                'data': '5. Mô hình hóa dữ liệu và điều hướng màn hình',
                'deployment': '6. Mô hình hóa kiến trúc triển khai'}
    previous = None
    figure_index = []
    for index, entry in enumerate(sections, 1):
        lane = entry['_lane']
        chapter = entry['_chapter']
        source = entry['_source']
        target = diagrams/f"{index:02d}-{re.sub(r'^[0-9]+-', '', source.name)}"
        svg_target = illustrations/target.with_suffix('.svg').name
        shutil.copyfile(source, target)
        shutil.copyfile(entry['_svg'], svg_target)
        code = target.read_text(encoding='utf-8').strip()
        title = entry['title']
        document.section()
        if chapter != previous:
            document.paragraph(chapters[chapter], 'Heading1')
            md.extend(['## '+chapters[chapter], ''])
            previous = chapter
        document.paragraph(f'Hình {index:02d}. {title}', 'Heading2')
        document.paragraph('1. Mục đích sơ đồ', 'Heading3')
        document.paragraph(entry['purpose'])
        image_doc = fitz.open(svg_target)
        w,h = image_doc[0].rect.width, image_doc[0].rect.height
        image_doc.close()
        pw,ph = (16838,23811) if w>1250 or h>1300 else (11906,16838)
        if min((ph-2600)/w,(pw-4900)/h) > min((pw-2600)/w,(ph-4900)/h):
            pw,ph = ph,pw
        document.picture(svg_target, title, pw, ph)
        document.paragraph(f'Hình {index:02d}. {title}', 'Caption', align='center')
        document.section(pw,ph)
        document.paragraph(f'Hình {index:02d} — Thuyết minh và mã sơ đồ', 'Heading3')
        document.paragraph('2. Mã nguồn sơ đồ (PlantUML)', 'Heading3')
        for line in code.splitlines():
            document.paragraph(line, 'DiagramCode')
        document.paragraph('3. Bảng giải thích thành phần và kịch bản', 'Heading3')
        components = entry['components']
        if components and isinstance(components[0], dict):
            components = [[r.get('element',r.get('name','')),r.get('meaning',r.get('description',''))] for r in components]
        document.table(['Thành phần / bước','Ý nghĩa nghiệp vụ'], components)
        document.paragraph('4. Nhận xét và đánh giá kiến trúc', 'Heading3')
        assessment = entry['assessment']
        if isinstance(assessment, list):
            assessment = ' '.join(assessment)
        document.paragraph(assessment)
        limits = entry.get('limits','')
        if isinstance(limits, list):
            limits = ' '.join(limits)
        if limits:
            document.paragraph('Giới hạn và điều kiện: '+limits)
        md.extend([f'### Hình {index:02d}. {title}', '', '#### 1. Mục đích sơ đồ', '', entry['purpose'], '',
                   f'![Hình {index:02d}. {title}]({svg_target.relative_to(BASE).as_posix()})', '',
                   '#### 2. Mã nguồn sơ đồ (PlantUML)', '', '```plantuml',code,'```','',
                   '#### 3. Bảng giải thích thành phần và kịch bản','',md_table(['Thành phần / bước','Ý nghĩa nghiệp vụ'],components),'',
                   '#### 4. Nhận xét và đánh giá kiến trúc','',assessment,''])
        if limits:
            md.extend(['Giới hạn và điều kiện: '+limits,''])
        figure_index.append({'number':index,'title':title,'source':target.relative_to(BASE).as_posix(), 'image':svg_target.relative_to(BASE).as_posix(),
                             'sourceSha256': hashlib.sha256(target.read_bytes()).hexdigest()})
    document.section()
    document.paragraph('7. Đánh giá tổng thể và nội dung bảo vệ', 'Heading1')
    conclusions = [
        'Phân tách chức năng của người dùng và quản trị giúp kiểm tra phạm vi, quyền thao tác và trách nhiệm. Khách chưa đăng nhập có thể mua sắm đến bước giỏ hàng; đặt hàng yêu cầu tài khoản hợp lệ.',
        'Kiểm tra lại giá, tồn kho và mã giảm giá tại thời điểm đặt hàng bảo vệ tính đúng đắn của giao dịch. Trạng thái thanh toán được xác minh bằng dữ liệu đáng tin cậy; thông tin chuyển hướng từ trình duyệt không đủ để xác nhận đã nhận tiền.',
        'Ba vòng đời đơn hàng, thanh toán và yêu cầu trả hàng được mô hình hóa riêng. Đây là cơ sở giải thích vì sao đã xác nhận đơn không luôn có nghĩa đã trả tiền, và chấp nhận trả hàng chưa có nghĩa đã hoàn tiền qua cổng thanh toán.',
        'Phân chia dữ liệu theo nghiệp vụ và giữ ảnh chụp thông tin mua hàng cho phép tra cứu lịch sử khi sản phẩm hoặc địa chỉ thay đổi. Cơ chế giữ hàng và kiểm soát cập nhật đồng thời cần được bảo vệ ở mọi đường xử lý liên quan.',
        'Cập nhật gợi ý theo hoạt động hỗ trợ phản ánh nhu cầu mới, nhưng thời gian chờ phụ thuộc điều kiện tính lại và lịch xử lý. Mất trạng thái chờ khi khởi động lại, thời hạn dữ liệu dùng chung và chi phí tính toán là những giới hạn cần tiếp tục đánh giá.',
        'Đo hiệu quả hiển thị giúp quan sát hệ thống gợi ý, nhưng cần thiết kế đánh giá riêng để kết luận tác động đến chất lượng lựa chọn hoặc doanh thu. Mô hình triển khai cần được kiểm tra về sao lưu, bảo mật, khả năng phục hồi và tải thực tế trước khi mở rộng.',
    ]
    for text in conclusions:
        document.paragraph(text)
    questions = [
        ['Vì sao không gộp trạng thái đơn và thanh toán?', 'Đơn trả tiền khi nhận hàng có thể được xác nhận và giao trước khi thu tiền; đơn trực tuyến cần xác minh thanh toán trước khi tiếp tục xử lý.'],
        ['Vì sao giỏ hàng chưa giữ tồn kho?', 'Giỏ thể hiện ý định mua; chỉ đặt hàng mới phát sinh giữ hàng và có cơ chế giải phóng khi hủy hoặc hết hạn.'],
        ['Vì sao trả hàng và hoàn tiền được phân biệt?', 'Trả hàng là quyết định nghiệp vụ về hàng đã bán; việc chuyển tiền hoàn là nghiệp vụ tài chính cần bằng chứng riêng.'],
        ['Vì sao tách dữ liệu hành vi và số liệu hiển thị?', 'Hoạt động mua sắm phục vụ lựa chọn gợi ý, còn hiển thị/nhấp phục vụ đo lường; trộn hai mục đích có thể làm sai cách diễn giải kết quả.'],
        ['Cập nhật gợi ý có phải tức thời không?', 'Có ngưỡng hoạt động, khoảng chờ và lịch xử lý; danh sách mới được sử dụng khi có yêu cầu lấy gợi ý tiếp theo.'],
    ]
    document.table(['Câu hỏi bảo vệ','Ý chính trả lời'],questions)
    document.paragraph('8. Tài liệu tham khảo', 'Heading1', page=True)
    md.extend(['## 7. Đánh giá tổng thể và nội dung bảo vệ','']+conclusions+['',md_table(['Câu hỏi bảo vệ','Ý chính trả lời'],questions),'','## 8. Tài liệu tham khảo',''])
    for label,url in REFERENCES:
        document.hyperlink(label,url)
        md.extend([f'[{label}]({url})',''])
    document.section(final=True)
    document.write()
    (BASE/'Bao_cao_dac_ta_va_thiet_ke_he_thong.md').write_text('\n'.join(md)+'\n',encoding='utf-8')
    manifest = {'output':str(OUT),'diagrams':len(sections),'useCases':len(inventory), 'images':document.images,'figures':figure_index}
    with zipfile.ZipFile(OUT) as z:
        assert z.testzip() is None
        for name in z.namelist():
            if name.endswith(('.xml','.rels','.svg')):
                E.fromstring(z.read(name))
    manifest['zipXmlCheck'] = 'PASS'
    (EVIDENCE/'manifest.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2),encoding='utf-8')
    (BASE/'Danh_muc_so_do.json').write_text(json.dumps(figure_index,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps({'diagrams':len(sections),'useCases':len(inventory),'docx':str(OUT),'bytes':OUT.stat().st_size,'zipXmlCheck':'PASS'},ensure_ascii=False))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.parse_args()
    build()

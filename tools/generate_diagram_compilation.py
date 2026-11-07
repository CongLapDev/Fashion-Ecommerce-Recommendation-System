"""Compile the current diagram catalog into a self-contained Word document."""
from pathlib import Path
from collections import Counter
import hashlib
import argparse
import json
import re
import zipfile
import xml.etree.ElementTree as E

import fitz
import generate_thesis_draft as g

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT / 'docs/diagrams'
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--output', type=Path, default=ROOT / 'deliverables/Tong_hop_bieu_do_phan_tich_thiet_ke_HCL_Fashion.docx')
OUT = parser.parse_args().output.resolve()
EVIDENCE = ROOT / 'backups/diagram-compilation'
GROUPS = [
    ('analysis', 'Phân rã chức năng và truy vết', 'Phạm vi chức năng và liên kết yêu cầu với kiểm thử.'),
    ('use-case', 'Tác nhân và ca sử dụng (Use case)', 'Chức năng của Guest, Customer, Admin và các hệ thống ngoài.'),
    ('architecture', 'Kiến trúc, triển khai và mô hình dữ liệu ERD', 'Bối cảnh, module, hạ tầng, bảo mật, giao dịch, thành phần và cấu trúc dữ liệu.'),
    ('data-flow', 'Luồng dữ liệu (DFD) và pipeline', 'Nguồn dữ liệu, xử lý, kho dữ liệu và các pipeline nghiệp vụ.'),
    ('class', 'Biểu đồ lớp và hợp đồng', 'Quan hệ lớp, trách nhiệm dịch vụ và các hợp đồng giữa module.'),
    ('sequence', 'Biểu đồ trình tự', 'Thông điệp giữa các thành phần trong các luồng nghiệp vụ và xử lý đồng thời.'),
    ('activity', 'Biểu đồ hoạt động', 'Các bước xử lý, nhánh quyết định và quy trình nghiệp vụ.'),
    ('state', 'Biểu đồ trạng thái', 'Vòng đời đối tượng nghiệp vụ và mô hình hành vi frontend/cache.'),
    ('object', 'Biểu đồ đối tượng', 'Ví dụ đối tượng minh họa tiền hàng và hoàn kho; không phải dữ liệu thật.'),
    ('timing', 'Biểu đồ thời gian', 'Điều kiện dwell/viewability liên tục cho ghi nhận impression.'),
    ('ui', 'Sơ đồ điều hướng giao diện', 'Quan hệ giữa các màn hình cửa hàng và trang quản trị.'),
]
ASVG = 'http://schemas.microsoft.com/office/drawing/2016/SVG/main'
E.register_namespace('asvg', ASVG)


def para(body, text='', style='Normal', **kwargs):
    return g.paragraph(body, text, style, indent=False, **kwargs)


def section(body, width=11906, height=16838, final=False):
    if final:
        sect = g.elem('w:sectPr', parent=body)
    else:
        p = para(body)
        sect = g.elem('w:sectPr', parent=g.elem('w:pPr', parent=p))
    g.elem('w:footerReference', {'w:type': 'default', 'r:id': 'rIdFooter'}, sect)
    g.elem('w:type', {'w:val': 'nextPage'}, sect)
    attrs = {'w:w': width, 'w:h': height}
    if width > height:
        attrs['w:orient'] = 'landscape'
    g.elem('w:pgSz', attrs, sect)
    g.elem('w:pgMar', {'w:top': 850, 'w:bottom': 850, 'w:left': 850,
                      'w:right': 850, 'w:header': 350, 'w:footer': 350}, sect)


def title_for(path, description):
    text = path.read_text(encoding='utf-8')
    match = re.search(r'^title\s+(.+)$', text, re.M)
    title = match.group(1).strip() if match else description
    if title == path.stem:
        title = path.stem[3:].replace('-', ' ').capitalize()
    return title.replace('\\n', ' — ')


def picture(body, svg, number, title, width, height, available_w, available_h):
    data = svg.read_bytes()
    source_doc = fitz.open(svg)
    scale = min(2.0, 4400 / max(width, height))
    png = source_doc[0].get_pixmap(matrix=fitz.Matrix(scale, scale), alpha=False).tobytes('png')
    source_doc.close()
    p = para(body, align='center')
    ppr = p.find(g.q('w:pPr'))
    g.elem('w:spacing', {'w:before': 0, 'w:after': 0, 'w:line': 240, 'w:lineRule': 'auto'}, ppr)
    drawing = g.elem('w:drawing', parent=g.elem('w:r', parent=p))
    inline = g.elem('wp:inline', {'distT': 0, 'distB': 0, 'distL': 0, 'distR': 0}, drawing)
    factor = min(available_w / width, available_h / height)
    cx, cy = int(width * factor), int(height * factor)
    g.elem('wp:extent', {'cx': cx, 'cy': cy}, inline)
    g.elem('wp:docPr', {'id': number, 'name': f'Hình {number}', 'descr': title}, inline)
    locks = g.elem('wp:cNvGraphicFramePr', parent=inline)
    g.elem('a:graphicFrameLocks', {'noChangeAspect': 1}, locks)
    graphic = g.elem('a:graphic', parent=inline)
    gd = g.elem('a:graphicData', {'uri': g.NS['pic']}, graphic)
    pic = g.elem('pic:pic', parent=gd)
    nv = g.elem('pic:nvPicPr', parent=pic)
    g.elem('pic:cNvPr', {'id': number, 'name': svg.name}, nv)
    g.elem('pic:cNvPicPr', parent=nv)
    fill = g.elem('pic:blipFill', parent=pic)
    blip = g.elem('a:blip', {'r:embed': f'png{number}'}, fill)
    ext = g.elem('a:ext', {'uri': '{96DAC541-7B7A-43D3-8B79-37D633B846F1}'}, g.elem('a:extLst', parent=blip))
    E.SubElement(ext, '{'+ASVG+'}svgBlip', {g.q('r:embed'): f'svg{number}'})
    g.elem('a:fillRect', parent=g.elem('a:stretch', parent=fill))
    sp = g.elem('pic:spPr', parent=pic)
    xf = g.elem('a:xfrm', parent=sp)
    g.elem('a:off', {'x': 0, 'y': 0}, xf)
    g.elem('a:ext', {'cx': cx, 'cy': cy}, xf)
    g.elem('a:avLst', parent=g.elem('a:prstGeom', {'prst': 'rect'}, sp))
    return png, data


def build():
    EVIDENCE.mkdir(parents=True, exist_ok=True)
    catalog = {}
    for line in (BASE/'README.md').read_text(encoding='utf-8').splitlines():
        m = re.match(r'\| \[[^]]+\]\(([^)]+\.puml)\) \| .*? \| (.*?) \|$', line)
        if m:
            catalog[m[1]] = m[2]
    sources = {p.relative_to(BASE).as_posix() for p in BASE.rglob('*.puml')}
    assert sources == set(catalog), 'Catalog and diagram sources differ'
    assert {p.split('/')[0] for p in sources} == {x[0] for x in GROUPS}
    document = g.elem('w:document')
    body = g.elem('w:body', parent=document)
    para(body, 'HCL FASHION', align='center', bold=True)
    para(body, 'TỔNG HỢP BIỂU ĐỒ PHÂN TÍCH VÀ THIẾT KẾ', align='center', bold=True)
    para(body, '85 biểu đồ • 11 nhóm • Tổng hợp ngày 06/11/2026', align='center')
    para(body, 'Nguồn: bộ PlantUML và SVG hiện có tại docs/diagrams; bao gồm các cập nhật Cart / Recommendation được ghi nhận ngày 05/11/2026, đối chiếu source 5548359.')
    para(body, 'Hiệu chỉnh ngày 06/11/2026: sơ đồ phân rã chức năng được viết lại theo 14 nhóm công việc và các chức năng con, dùng tên tiếng Việt dễ hiểu; bổ sung các chức năng còn thiếu sau khi đối chiếu màn hình và mã nguồn hiện có. Các hình còn lại giữ thời điểm và phạm vi của nguồn gốc.')
    para(body, 'Tài liệu tập hợp toàn bộ hình trong danh mục hiện hành, không chỉ các hình vừa thay đổi. Mỗi hình có mã, tên, nội dung và đường dẫn nguồn. Các hình được sắp xếp theo mạch phân tích, cấu trúc, hành vi và giao diện.')
    para(body, 'Cách sử dụng', bold=True)
    para(body, 'Mở Navigation Pane để duyệt theo nhóm/hình hoặc dùng mục lục. Hình nhỏ dùng A4, hình phức tạp dùng A3; hướng giấy được chọn theo tỷ lệ hình. Hình SVG vector và PNG dự phòng đều được nhúng trong file, không cần thư mục ảnh bên ngoài. Với ERD/pipeline rộng, phóng to trong Word để đọc chi tiết.')
    para(body, 'Phạm vi và nhãn bằng chứng', bold=True)
    para(body, 'Giữ nguyên nội dung và nhãn thời điểm trên các hình gốc. ERD V22 là snapshot metadata ngày 22/10/2026, không phải xác nhận schema hiện tại. Topology demo, restore drill và protocol đánh giá mang nhãn đề xuất/chuẩn bị theo tài liệu nguồn; ví dụ đối tượng là dữ liệu minh họa. Các mô hình trạng thái UI/cache không tự tạo thêm enum hay bảng DB.')
    para(body, 'Đây là bản tổng hợp tài liệu. Không kiểm tra lại runtime, database hoặc trạng thái triển khai trong lần xuất Word này. Nguồn đối chiếu: docs/diagrams/README.md và docs/progress/2026-11-05-cart-upgrade-docs-sync.md.')
    counts = Counter(p.split('/')[0] for p in sources)
    g.table(body, [['Nhóm biểu đồ', 'Số hình']] + [[label, str(counts[key])] for key,label,_ in GROUPS] + [['Tổng cộng', str(len(sources))]])
    section(body)
    para(body, 'MỤC LỤC', bold=True, align='center')
    p = para(body)
    field = g.elem('w:fldSimple', {'w:instr': ' TOC \\o "1-2" \\h \\z \\u '}, p)
    g.run(field, 'Mục lục sẽ được cập nhật khi mở bằng Microsoft Word.')
    section(body)
    media, records = [], []
    n = 0
    for group_no, (key, label, purpose) in enumerate(GROUPS, 1):
        for local_no, source in enumerate(sorted(x for x in sources if x.startswith(key+'/')), 1):
            n += 1
            svg = BASE/'rendered'/Path(source).with_suffix('.svg')
            root = E.fromstring(svg.read_bytes())
            width = float(root.attrib['width'].replace('px', ''))
            height = float(root.attrib['height'].replace('px', ''))
            large = width > 1250 or height > 1500
            pw, ph = (16838, 23811) if large else (11906, 16838)
            # Reserve room for the heading, caption and source on each sheet.
            portrait_fit = min((pw-1700)/width, (ph-4200)/height)
            landscape_fit = min((ph-1700)/width, (pw-4200)/height)
            if landscape_fit > portrait_fit:
                pw, ph = ph, pw
            if local_no == 1:
                para(body, f'{group_no}. {label} ({counts[key]} hình)', 'Heading1', bold=True)
                para(body, purpose)
            title = title_for(BASE/source, catalog[source])
            para(body, f'Hình {n:02d}. {title}', 'Heading2', bold=True)
            para(body, f'Nội dung: {catalog[source]}', 'Caption')
            para(body, f'Nguồn: docs/diagrams/{source}', 'Caption')
            # More reserve on the first page of each group for its heading.
            reserve = 4900 if local_no == 1 else 3800
            png, vector = picture(body, svg, n, title, width, height,
                                  (pw-1700)*635, (ph-reserve)*635)
            media.extend([(f'image{n}.png', png), (f'image{n}.svg', vector)])
            records.append({'number': n, 'group': key, 'title': title, 'source': source,
                            'svg': svg.relative_to(ROOT).as_posix(),
                            'sourceSha256': hashlib.sha256((BASE/source).read_bytes()).hexdigest(),
                            'svgSha256': hashlib.sha256(vector).hexdigest(),
                            'pageTwips': [pw, ph], 'svgDimensions': [width, height]})
            section(body, pw, ph, final=n == len(sources))
    styles = g.build_styles()
    # Keep heading and caption spacing compact; page breaks are set by sections.
    for st in styles.findall(g.q('w:style')):
        pp = st.find(g.q('w:pPr'))
        for node in list(pp):
            if node.tag in [g.q('w:pageBreakBefore'), g.q('w:ind')]:
                pp.remove(node)
        if st.attrib[g.q('w:styleId')] == 'Caption':
            rp = st.find(g.q('w:rPr'))
            rp.find(g.q('w:sz')).set(g.q('w:val'), '20')
            rp.find(g.q('w:szCs')).set(g.q('w:val'), '20')
    footer = g.elem('w:ftr')
    p = para(footer, 'HCL Fashion • Phân tích và thiết kế | ', align='right')
    g.elem('w:fldSimple', {'w:instr': 'PAGE'}, p)
    settings = g.elem('w:settings')
    g.elem('w:updateFields', {'w:val': 'true'}, settings)
    relns = 'http://schemas.openxmlformats.org/package/2006/relationships'
    rel = E.Element('Relationships', xmlns=relns)
    for rid, kind, target in [('rIdStyles','styles','styles.xml'), ('rIdFooter','footer','footer1.xml'), ('rIdSettings','settings','settings.xml')]:
        E.SubElement(rel,'Relationship',Id=rid,Type=g.NS['r']+'/'+kind,Target=target)
    for i in range(1, n+1):
        for ext in ['png', 'svg']:
            E.SubElement(rel,'Relationship',Id=f'{ext}{i}',Type=g.NS['r']+'/image',Target=f'media/image{i}.{ext}')
    package = E.Element('Relationships', xmlns=relns)
    E.SubElement(package,'Relationship',Id='rId1',Type=g.NS['r']+'/officeDocument',Target='word/document.xml')
    types = E.Element('Types', xmlns='http://schemas.openxmlformats.org/package/2006/content-types')
    for ext, ct in [('rels','application/vnd.openxmlformats-package.relationships+xml'),('xml','application/xml'),('png','image/png'),('svg','image/svg+xml')]:
        E.SubElement(types,'Default',Extension=ext,ContentType=ct)
    for path, ct in [('document.xml','document.main'),('styles.xml','styles'),('footer1.xml','footer'),('settings.xml','settings')]:
        E.SubElement(types,'Override',PartName='/word/'+path,ContentType='application/vnd.openxmlformats-officedocument.wordprocessingml.'+ct+'+xml')
    with zipfile.ZipFile(OUT, 'w', zipfile.ZIP_DEFLATED) as z:
        for path, node in {'[Content_Types].xml':types, '_rels/.rels':package, 'word/document.xml':document, 'word/styles.xml':styles, 'word/settings.xml':settings, 'word/footer1.xml':footer, 'word/_rels/document.xml.rels':rel}.items():
            z.writestr(path, g.xml(node))
        for name, data in media:
            z.writestr('word/media/'+name, data)
    with zipfile.ZipFile(OUT) as z:
        assert z.testzip() is None
        for name in z.namelist():
            if name.endswith(('.xml', '.rels', '.svg')):
                E.fromstring(z.read(name))
    manifest = {'output': str(OUT), 'diagrams': n, 'groups': len(GROUPS), 'embeddedSvg': n, 'embeddedPng': n, 'zipXmlCheck': 'PASS', 'records': records}
    (EVIDENCE/'manifest.json').write_text(json.dumps(manifest, ensure_ascii=False, indent=2), encoding='utf-8')
    print(json.dumps({k:v for k,v in manifest.items() if k != 'records'}, ensure_ascii=False), flush=True)


if __name__ == '__main__':
    build()

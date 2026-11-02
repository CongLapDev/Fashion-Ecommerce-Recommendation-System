"""Build the editable Word draft from its UTF-8 manuscript and local images."""
from pathlib import Path
from xml.etree import ElementTree as E
from PIL import Image
import hashlib
import json
import re
import zipfile

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / 'deliverables/report-draft/noi-dung-bao-cao.md'
OUTPUT = ROOT / 'deliverables/Bao_cao_do_an_HCL_Fashion_Ban_nhap.docx'
NS = {
 'w': 'http://schemas.openxmlformats.org/wordprocessingml/2006/main',
 'r': 'http://schemas.openxmlformats.org/officeDocument/2006/relationships',
 'wp': 'http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing',
 'a': 'http://schemas.openxmlformats.org/drawingml/2006/main',
 'pic': 'http://schemas.openxmlformats.org/drawingml/2006/picture',
}
for prefix, uri in NS.items():
    E.register_namespace(prefix, uri)
media = []
headings = []
images = []


def q(name):
    prefix, local = name.split(':', 1)
    return '{' + NS[prefix] + '}' + local


def elem(name, attrs=None, parent=None, text=None):
    attrs = {q(k) if ':' in k else k: str(v) for k, v in (attrs or {}).items()}
    node = E.Element(q(name), attrs) if parent is None else E.SubElement(parent, q(name), attrs)
    node.text = text
    return node


def font(parent, bold=False, italic=False):
    rp = elem('w:rPr', parent=parent)
    elem('w:rFonts', {f'w:{k}': 'Times New Roman' for k in ['ascii', 'hAnsi', 'eastAsia', 'cs']}, rp)
    elem('w:sz', {'w:val': 26}, rp)
    elem('w:szCs', {'w:val': 26}, rp)
    if bold:
        elem('w:b', parent=rp)
    if italic:
        elem('w:i', parent=rp)
    return rp


def run(parent, text, bold=False, italic=False):
    node = elem('w:r', parent=parent)
    font(node, bold, italic)
    t = elem('w:t', parent=node, text=text.replace(chr(96), '').replace('**', ''))
    t.set('{http://www.w3.org/XML/1998/namespace}space', 'preserve')
    return node


def paragraph(parent, text='', style='Normal', align=None, bold=False,
              italic=False, indent=True, keep=False, page=False):
    p = elem('w:p', parent=parent)
    pp = elem('w:pPr', parent=p)
    elem('w:pStyle', {'w:val': style}, pp)
    if align:
        elem('w:jc', {'w:val': align}, pp)
    if not indent:
        elem('w:ind', {'w:firstLine': 0}, pp)
    if keep:
        elem('w:keepNext', parent=pp)
    if page:
        elem('w:pageBreakBefore', parent=pp)
    if text:
        run(p, text, bold, italic)
    return p


def spacing(parent, before=0, after=100):
    elem('w:spacing', {'w:line':312, 'w:lineRule':'auto',
                       'w:before':before, 'w:after':after}, parent)


def table(parent, rows):
    n = len(rows[0])
    widths = [1300,3450,4321] if n == 3 and rows[0][0] == 'Mã' else (
             [2100,3500,3471] if n == 3 else [2600,6471])
    t = elem('w:tbl', parent=parent)
    prop = elem('w:tblPr', parent=t)
    elem('w:tblW', {'w:w':9071, 'w:type':'dxa'}, prop)
    elem('w:tblLayout', {'w:type':'fixed'}, prop)
    borders = elem('w:tblBorders', parent=prop)
    for side in ['top','left','bottom','right','insideH','insideV']:
        elem('w:'+side, {'w:val':'single','w:sz':4,'w:color':'777777'}, borders)
    margins = elem('w:tblCellMar', parent=prop)
    for side in ['top','left','bottom','right']:
        elem('w:'+side, {'w:w':80,'w:type':'dxa'}, margins)
    grid = elem('w:tblGrid', parent=t)
    for width in widths:
        elem('w:gridCol', {'w:w':width}, grid)
    for i, row in enumerate(rows):
        tr = elem('w:tr', parent=t)
        trp = elem('w:trPr', parent=tr)
        elem('w:cantSplit', parent=trp)
        if i == 0:
            elem('w:tblHeader', parent=trp)
        for width, text in zip(widths, row):
            cell = elem('w:tc', parent=tr)
            cp = elem('w:tcPr', parent=cell)
            elem('w:tcW', {'w:w':width,'w:type':'dxa'}, cp)
            elem('w:vAlign', {'w:val':'top'}, cp)
            if i == 0:
                elem('w:shd', {'w:fill':'EDEDE8'}, cp)
            paragraph(cell, text, 'TableText', align='left', bold=i==0, indent=False)
    paragraph(parent, indent=False)


def picture(parent, path, caption):
    number = len(media) + 1
    data = path.read_bytes()
    with Image.open(path) as im:
        width, height = im.size
        im.verify()
    scale = min(5_670_000/width, 6_500_000/height)
    cx, cy = int(width*scale), int(height*scale)
    name = f'image{number}.png'
    media.append((name, data))
    images.append({'caption':caption, 'source':path.relative_to(ROOT).as_posix(),
                   'pixels':[width,height], 'sha256':hashlib.sha256(data).hexdigest()})
    p = paragraph(parent, align='center', indent=False, keep=True)
    drawing = elem('w:drawing', parent=elem('w:r', parent=p))
    inline = elem('wp:inline', {'distT':0,'distB':0,'distL':0,'distR':0}, drawing)
    elem('wp:extent', {'cx':cx,'cy':cy}, inline)
    elem('wp:docPr', {'id':number,'name':f'Hinh {number}','descr':caption}, inline)
    locks = elem('wp:cNvGraphicFramePr', parent=inline)
    elem('a:graphicFrameLocks', {'noChangeAspect':1}, locks)
    graphic = elem('a:graphic', parent=inline)
    gd = elem('a:graphicData', {'uri':NS['pic']}, graphic)
    pic = elem('pic:pic', parent=gd)
    nv = elem('pic:nvPicPr', parent=pic)
    elem('pic:cNvPr', {'id':number,'name':name}, nv)
    elem('pic:cNvPicPr', parent=nv)
    fill = elem('pic:blipFill', parent=pic)
    elem('a:blip', {'r:embed':f'rIdImage{number}'}, fill)
    elem('a:fillRect', parent=elem('a:stretch', parent=fill))
    sp = elem('pic:spPr', parent=pic)
    xform = elem('a:xfrm', parent=sp)
    elem('a:off', {'x':0,'y':0}, xform)
    elem('a:ext', {'cx':cx,'cy':cy}, xform)
    elem('a:avLst', parent=elem('a:prstGeom', {'prst':'rect'}, sp))
    paragraph(parent, caption, 'Caption', align='center', italic=True, indent=False)


def xml(node):
    return E.tostring(node, encoding='utf-8', xml_declaration=True)


def build_styles():
    styles = elem('w:styles')
    defaults = elem('w:docDefaults', parent=styles)
    rp = elem('w:rPrDefault', parent=defaults)
    font(rp)
    pp = elem('w:pPr', parent=elem('w:pPrDefault', parent=defaults))
    spacing(pp)
    elem('w:widowControl', parent=pp)
    for name in ['Normal','Heading1','Heading2','Heading3','TableText','Caption',
                 'TOCHeading','TOC1','TOC2','TOC3']:
        attrs = {'w:type':'paragraph','w:styleId':name}
        if name == 'Normal':
            attrs['w:default'] = 1
        st = elem('w:style', attrs, styles)
        display = 'heading '+name[-1] if name.startswith('Heading') else name
        elem('w:name', {'w:val':display}, st)
        if name != 'Normal':
            elem('w:basedOn', {'w:val':'Normal'}, st)
        pp = elem('w:pPr', parent=st)
        spacing(pp, before=160 if name.startswith('Heading') else 0)
        elem('w:ind', {'w:firstLine':567 if name=='Normal' else 0}, pp)
        elem('w:jc', {'w:val':'both' if name=='Normal' else 'left'}, pp)
        if name.startswith('Heading'):
            level = int(name[-1])
            elem('w:keepNext', parent=pp)
            elem('w:keepLines', parent=pp)
            elem('w:outlineLvl', {'w:val':level-1}, pp)
            if level == 1:
                elem('w:pageBreakBefore', parent=pp)
        font(st, bold=name.startswith('Heading'))
    return styles


def build():
    doc = elem('w:document')
    body = elem('w:body', parent=doc)
    for text in ['BÁO CÁO ĐỒ ÁN — BẢN NHÁP',
                 'XÂY DỰNG WEBSITE THƯƠNG MẠI ĐIỆN TỬ THỜI TRANG',
                 'VÀ MODULE CÁ NHÂN HÓA SẢN PHẨM HCL FASHION']:
        paragraph(body, text, align='center', bold=True, indent=False)
    for text in ['Trường/Khoa: [Bổ sung]',
                 'Sinh viên / Mã sinh viên / Lớp: [Bổ sung]',
                 'Giảng viên hướng dẫn: [Bổ sung]',
                 'Ngày lập bản nháp: 24/10/2026']:
        paragraph(body, text, indent=False)
    paragraph(body, 'Ghi chú bản thảo', bold=True, indent=False)
    paragraph(body, 'Bản nháp dựa trên source d123adf và tài liệu hiện có. Kết quả kiểm thử được dẫn theo lần chạy đã ghi nhận; không chạy lại toàn bộ test hoặc xác nhận production trong lần soạn báo cáo. Ảnh giao diện dùng dữ liệu nghiệm thu có sẵn. Thông tin hành chính để người dùng hoàn thiện.')
    paragraph(body, 'Bố cục ba chương theo yêu cầu; số mục giao diện và kiểm thử được chuẩn hóa thành3.3.1–3.3.2 và3.4.1–3.4.4. Khu vực cửa hàng là Admin một cửa hàng, không phải marketplace nhiều người bán.')
    paragraph(body, 'MỤC LỤC', 'TOCHeading', align='center', bold=True, indent=False, page=True)
    p = paragraph(body, indent=False)
    field = elem('w:fldSimple', {'w:instr':r' TOC \o "1-3" \h \z \u '}, p)
    run(field, 'Cập nhật mục lục trong Word bằng F9.')
    lines = SOURCE.read_text(encoding='utf-8').splitlines()
    i = 0
    while i < len(lines):
        text = lines[i].strip()
        if not text:
            i += 1
            continue
        match = re.match(r'^(#{1,3})\s+(.+)$', text)
        image = re.match(r'^!\[([^]]+)\]\(([^)]+)\)$', text)
        if match:
            level, title = len(match.group(1)), match.group(2)
            headings.append(title)
            paragraph(body, title, f'Heading{level}', align='center' if level==1 else 'left',
                      bold=True, indent=False)
        elif image:
            picture(body, (SOURCE.parent/image.group(2)).resolve(), image.group(1))
        elif text.startswith('|'):
            rows=[]
            while i < len(lines) and lines[i].strip().startswith('|'):
                cells=[c.strip() for c in lines[i].strip().strip('|').split('|')]
                if not all(re.fullmatch(r':?-+:?', c) for c in cells):
                    rows.append(cells)
                i += 1
            table(body, rows)
            continue
        else:
            source_note = text.startswith(('Nguồn đại diện', 'Các lớp đại diện', '[1]', '[2]',
                                          '[3]', '[4]', '[5]', '[6]', '[7]', '[8]', '[9]',
                                          '[10]', '[11]', '[12]'))
            paragraph(body, '• '+text[2:] if text.startswith('- ') else text,
                      indent=not (text.startswith('- ') or source_note),
                      align='left' if text.startswith('- ') or source_note else None)
        i += 1
    sect = elem('w:sectPr', parent=body)
    elem('w:footerReference', {'w:type':'default','r:id':'rIdFooter'}, sect)
    elem('w:pgSz', {'w:w':11906,'w:h':16838}, sect)
    elem('w:pgMar', {'w:top':1417,'w:bottom':1417,'w:left':1701,'w:right':1134,
                    'w:header':567,'w:footer':567,'w:gutter':0}, sect)
    footer=elem('w:ftr')
    p=paragraph(footer, align='right', indent=False)
    field=elem('w:fldSimple', {'w:instr':'PAGE'}, p)
    run(field, '1')
    settings=elem('w:settings')
    elem('w:updateFields', {'w:val':'true'}, settings)
    compat=elem('w:compat', parent=settings)
    elem('w:compatSetting', {'w:name':'compatibilityMode',
                            'w:uri':'http://schemas.microsoft.com/office/word','w:val':15}, compat)
    relns='http://schemas.openxmlformats.org/package/2006/relationships'
    rel=E.Element('Relationships', xmlns=relns)
    for rid, kind, target in [('rIdStyles','styles','styles.xml'),('rIdFooter','footer','footer1.xml'),
                              ('rIdSettings','settings','settings.xml')]:
        E.SubElement(rel,'Relationship',Id=rid,Type=NS['r']+'/'+kind,Target=target)
    for n,(name,_) in enumerate(media,1):
        E.SubElement(rel,'Relationship',Id=f'rIdImage{n}',Type=NS['r']+'/image',Target='media/'+name)
    package=E.Element('Relationships',xmlns=relns)
    E.SubElement(package,'Relationship',Id='rId1',Type=NS['r']+'/officeDocument',Target='word/document.xml')
    types=E.Element('Types',xmlns='http://schemas.openxmlformats.org/package/2006/content-types')
    for ext, ct in [('rels','application/vnd.openxmlformats-package.relationships+xml'),
                    ('xml','application/xml'),('png','image/png')]:
        E.SubElement(types,'Default',Extension=ext,ContentType=ct)
    for path, ct in [('document.xml','document.main'),('styles.xml','styles'),
                     ('footer1.xml','footer'),('settings.xml','settings')]:
        E.SubElement(types,'Override',PartName='/word/'+path,
                     ContentType='application/vnd.openxmlformats-officedocument.wordprocessingml.'+ct+'+xml')
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(OUTPUT,'w',zipfile.ZIP_DEFLATED) as z:
        for path, node in {'[Content_Types].xml':types,'_rels/.rels':package,
                           'word/document.xml':doc,'word/styles.xml':build_styles(),
                           'word/settings.xml':settings,'word/footer1.xml':footer,
                           'word/_rels/document.xml.rels':rel}.items():
            z.writestr(path,xml(node))
        for name,data in media:
            z.writestr('word/media/'+name,data)
    with zipfile.ZipFile(OUTPUT) as z:
        assert z.testzip() is None
        for name in z.namelist():
            if name.endswith(('.xml','.rels')):
                E.fromstring(z.read(name))
    manifest={'output':str(OUTPUT),'font':'Times New Roman','fontSizePt':13,'lineMultiple':1.3,
              'page':'A4','marginsCm':{'top':2.5,'bottom':2.5,'left':3,'right':2},
              'pageNumber':'PAGE field bottom-right, every page','headings':headings,
              'imageCount':len(images),'images':images,'zipXml':'PASS','wordOpen':'NOT_YET_VERIFIED'}
    (SOURCE.parent/'document-manifest.json').write_text(json.dumps(manifest,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
    print(json.dumps({'output':str(OUTPUT),'bytes':OUTPUT.stat().st_size,
                      'headings':len(headings),'images':len(images),'zipXml':'PASS'},ensure_ascii=False))


if __name__ == '__main__':
    build()

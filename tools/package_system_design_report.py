"""Audit and package only the public report and diagram artifacts."""
from pathlib import Path
import ast
import csv
import hashlib
import json
import re
import zipfile
import xml.etree.ElementTree as E

import fitz

ROOT = Path(__file__).resolve().parents[1]
BASE = ROOT/'deliverables/system-design-20261108'
EVIDENCE = ROOT/'backups/system-design-20261108'
WORD = ROOT/'deliverables/Bao_cao_dac_ta_thiet_ke_HCL_Fashion_20261108.docx'
ZIP = ROOT/'deliverables/Bo_bao_cao_thiet_ke_HCL_Fashion_20261108.zip'


def build():
    manifest = json.loads((EVIDENCE/'manifest.json').read_text(encoding='utf-8'))
    validation = json.loads((EVIDENCE/'word-validation.json').read_text(encoding='utf-8'))
    report_path = BASE/'Bao_cao_dac_ta_va_thiet_ke_he_thong.md'
    report = report_path.read_text(encoding='utf-8')
    figures = manifest['figures']
    blocks = re.findall(r'```plantuml\n(.*?)\n```',report,re.S)
    assert len(figures) == len(blocks) == 28
    assert len(list((BASE/'so-do').glob('*.puml'))) == 28
    assert len(list((BASE/'hinh-ve').glob('*.svg'))) == 28
    forbidden = [r'\bcommit\b',r'\bgit\b',r'\bbranch\b',r'\bpull request\b',
                 r'\bbackend\b',r'\bfrontend\b',r'\b\w+\.(?:java|tsx|ts)\b']
    assert not any(re.search(p, report, re.I) for p in forbidden)
    for block,figure in zip(blocks,figures):
        assert block == (BASE/figure['source']).read_text(encoding='utf-8').strip()
        E.parse(BASE/figure['image'])
    for part in ['1. Mục đích sơ đồ','2. Mã nguồn sơ đồ (PlantUML)',
                 '3. Bảng giải thích thành phần và kịch bản','4. Nhận xét và đánh giá kiến trúc']:
        assert report.count('#### '+part) == 28
    dictionary = json.loads((BASE/'data/data_dictionary.json').read_text(encoding='utf-8'))
    data_path = BASE/'Tu_dien_du_lieu.json'
    data_path.write_text(json.dumps(dictionary, ensure_ascii=False, indent=2), encoding='utf-8')
    dictionary_md = ['# Từ điển dữ liệu HCL Fashion', '',
                     'Phạm vi: 38 bảng, 309 thuộc tính và 52 quan hệ khóa ngoại theo định nghĩa dữ liệu được khảo sát. Ký hiệu PK: khóa chính; FK: khóa ngoại. Không chứa dữ liệu tài khoản hay giá trị giao dịch thực tế.', '']
    full_entities = {}
    relationships = 0
    for fig in figures:
        if 'erd-' not in fig['source']:
            continue
        text = (BASE/fig['source']).read_text(encoding='utf-8')
        relationships += len(re.findall(r'^\w+\s+[|o{}.-]+\s+\w+\s*:',text,re.M))
        for name, attrs, body in re.findall(r'entity\s+"([^"]+)"\s+as\s+\w+\s*([^\{]*)\{(.*?)^\}',text,re.S|re.M):
            if 'tham chiếu' in attrs:
                continue
            assert name not in full_entities, name
            columns = re.findall(r'^\s*\{field\}\s*\*?\s*(\w+)\s*:',body,re.M)
            full_entities[name] = columns
    for table in dictionary['tables']:
        name = table['name']
        assert set(full_entities[name]) == {c['name'] for c in table['columns']}
        dictionary_md.extend(['## '+name,'','| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |','|---|---|---|---|'])
        for col in table['columns']:
            keys = ['PK'] if col.get('pk') else []
            if col.get('references'):
                keys += ['FK → '+', '.join(col['references'])]
            dictionary_md.append('| '+' | '.join([col['name'],col['type'],'Có' if col.get('required') else 'Không','; '.join(keys) or '—'])+' |')
        dictionary_md.append('')
    columns = sum(len(t['columns']) for t in dictionary['tables'])
    assert len(full_entities) == 38 and columns == 309 and relationships == 52
    (BASE/'Tu_dien_du_lieu.md').write_text('\n'.join(dictionary_md)+'\n',encoding='utf-8')
    inventory = json.loads((BASE/'business/inventory.json').read_text(encoding='utf-8'))
    assert len(inventory) == len({r['id'] for r in inventory}) == 39
    with (BASE/'Danh_muc_ca_su_dung.csv').open('w',encoding='utf-8-sig',newline='') as stream:
        writer = csv.writer(stream)
        writer.writerow(['Mã','Tên ca sử dụng','Tác nhân chính','Mô tả'])
        writer.writerows([[r['id'],r['name'],r['actor'],r['description']] for r in inventory])
    pdf_path = BASE/'Bao_cao_dac_ta_thiet_ke_HCL_Fashion.pdf'
    pdf = fitz.open(pdf_path)
    assert len(pdf) == validation['pages']
    issues = []
    for fig,page_number in zip(figures,validation['imagePages']):
        p = pdf[page_number-1]
        if not re.search('Hình\\s+'+f"{fig['number']:02d}"+r'\.',p.get_text()):
            issues.append([page_number,'Missing figure heading'])
        for im in p.get_image_info():
            if not p.rect.contains(fitz.Rect(im['bbox'])):
                issues.append([page_number,'Image outside page'])
    assert not issues,issues
    # Structural audit after Word has saved the final package.
    with zipfile.ZipFile(WORD) as z:
        assert z.testzip() is None
        assert sum(n.endswith('.svg') for n in z.namelist()) == 28
        for name in z.namelist():
            if name.endswith(('.xml','.rels')):
                E.fromstring(z.read(name))
    for name in ['build_system_design_report.py','finalize_system_design_report.py','package_system_design_report.py']:
        ast.parse((ROOT/'tools'/name).read_text(encoding='utf-8'))
    readme = f'''# Bộ báo cáo đặc tả và thiết kế hệ thống HCL Fashion

Ngày biên soạn: 08/11/2026. Báo cáo gồm {len(pdf)} trang, 28 sơ đồ và 39 ca sử dụng.

## Tài liệu

- `Bao_cao_dac_ta_thiet_ke_HCL_Fashion_20261108.docx`: bản Word có mục lục, hình vector và mã sơ đồ đầy đủ.
- `Bao_cao_dac_ta_thiet_ke_HCL_Fashion.pdf`: bản đọc và in.
- `Bao_cao_dac_ta_va_thiet_ke_he_thong.md`: bản văn bản có thể biên tập.
- `so-do/`: 28 tệp PlantUML độc lập.
- `hinh-ve/`: 28 hình SVG có thể phóng to.
- `Tu_dien_du_lieu.md` và `.json`: danh mục 38 bảng và 309 thuộc tính.
- `Danh_muc_ca_su_dung.csv`: 39 ca sử dụng, mở được bằng ứng dụng bảng tính.

## Đối chiếu danh mục bắt buộc

| Nội dung | Vị trí |
|---|---|
| Ngữ cảnh hệ thống | Hình 01 |
| Phân rã chức năng hai khối | Hình 02–04 |
| Ca sử dụng tổng quan | Hình 05 |
| Danh mục ca sử dụng | Mục 1.4, tệp CSV |
| Ca sử dụng bốn phân hệ | Hình 06–09 |
| Hoạt động đặt hàng, thanh toán, xử lý đơn | Hình 10–12 |
| Tuần tự xác thực, đặt hàng, kết quả thanh toán | Hình 13–15 |
| Trạng thái đơn, thanh toán, trả hàng | Hình 16–18 |
| Cập nhật gợi ý theo hoạt động | Hình 19 |
| ERD có khóa và bội số | Hình 20–25 |
| Điều hướng hai khu vực | Hình 26–27 |
| Triển khai hệ thống | Hình 28 |

## Chỉnh sửa và kết xuất sơ đồ

Mở tệp `.puml` bằng công cụ hỗ trợ PlantUML. Có thể dùng tiện ích PlantUML trong Visual Studio Code hoặc chức năng PlantUML của công cụ vẽ tương thích. Cài Java và Graphviz nếu kết xuất cục bộ; bộ tài liệu được kiểm tra bằng PlantUML 1.2025.2. Tệp ngữ cảnh dùng khối `@startdot` để biểu diễn hình tròn và chữ nhật đúng quy ước, các cây chức năng dùng `@startwbs`; chúng đều được PlantUML kết xuất. Không cần tệp phụ thuộc ngoài. Mermaid Live Editor dành cho định dạng Mermaid, không dùng trực tiếp cho các tệp PlantUML này.

## Phạm vi trình bày

Nội dung học thuật sử dụng thuật ngữ nghiệp vụ, không có thông tin tài khoản hay dữ liệu vận hành thực tế. Thanh toán, đơn hàng và trả hàng được phân biệt. Các sơ đồ mô tả phạm vi chức năng và cấu trúc được khảo sát; trạng thái triển khai thực tế cần được kiểm tra riêng khi vận hành.
'''
    (BASE/'README.md').write_text(readme,encoding='utf-8')
    paths = [report_path,pdf_path,BASE/'README.md',BASE/'Danh_muc_so_do.json',
             BASE/'Danh_muc_ca_su_dung.csv',BASE/'Tu_dien_du_lieu.md',data_path]
    paths += [BASE/r['source'] for r in figures]+[BASE/r['image'] for r in figures]
    with zipfile.ZipFile(ZIP,'w',zipfile.ZIP_DEFLATED) as z:
        z.write(WORD,WORD.name)
        for path in paths:
            z.write(path,path.relative_to(BASE).as_posix())
    with zipfile.ZipFile(ZIP) as z:
        assert z.testzip() is None
        assert len(z.namelist()) == len(paths)+1
    result = {'pages':len(pdf),'diagrams':28,'useCases':39,'tables':38,
              'columns':columns,'foreignKeys':relationships,'svgXml':'PASS',
              'diagramSourceBlocks':'28/28 exact match','forbiddenReferences':'NONE',
              'wordZipXml':'PASS','pdfLayoutIssues':issues,'archiveFiles':len(paths)+1,
              'wordSha256':hashlib.sha256(WORD.read_bytes()).hexdigest(),
              'archiveSha256':hashlib.sha256(ZIP.read_bytes()).hexdigest()}
    (EVIDENCE/'release-validation.json').write_text(json.dumps(result,indent=2),encoding='utf-8')
    print(json.dumps(result))


if __name__ == '__main__':
    build()

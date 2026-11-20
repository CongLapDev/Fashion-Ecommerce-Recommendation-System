"""Assemble and verify the editable, offline Chapter 2 diagrams package."""
from pathlib import Path
from xml.etree import ElementTree as ET
from collections import Counter
import csv
import hashlib
import json
import re
import zipfile

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / 'docs/diagrams/chapter-2'
LANES = ['analysis', 'business', 'architecture-recommendation', 'data']


def read_records():
    records = []
    for lane in LANES:
        rows = json.loads((OUT / lane / 'catalog.json').read_text(encoding='utf-8'))
        for row in rows:
            row = dict(row)
            row['source'] = lane + '/' + row['source']
            row['preview'] = lane + '/' + row['preview']
            records.append(row)
    return sorted(records, key=lambda r: tuple(map(int, r['section'].split('.'))))


def merged(records, filename):
    root = ET.Element('mxfile', host='app.diagrams.net', version='24.7.17', type='device')
    for i, record in enumerate(records, 1):
        page = ET.fromstring(ET.tostring(ET.parse(OUT / record['source']).find('diagram')))
        page.set('id', 'chapter2-' + record['id'])
        page.set('name', record['name'])
        root.append(page)
    ET.indent(root, space='  ')
    (OUT / filename).write_bytes(ET.tostring(root, encoding='utf-8', xml_declaration=True))


def requirements():
    folder = OUT / 'requirements'
    folder.mkdir(exist_ok=True)
    source = (ROOT / 'docs/requirements/07-use-case-catalog.md').read_text(encoding='utf-8')
    rows = re.findall(r'^\| \[(UC\d+)\]\(#[^)]+\) \| ([^|]+) \| ([^|]+) \|', source, re.M)
    assert [r[0] for r in rows] == ['UC%02d' % i for i in range(1, 36)]
    with (folder / 'use-cases.csv').open('w', newline='', encoding='utf-8-sig') as file:
        writer = csv.writer(file)
        writer.writerow(['Mã', 'Mục tiêu theo danh mục gốc', 'Tác nhân theo danh mục gốc'])
        writer.writerows([[v.strip() for v in r] for r in rows])
    (folder / 'README.md').write_text('''# Đối chiếu yêu cầu

Mục 2.1 dùng mô tả và bảng yêu cầu; không thêm hình chỉ để lấp mỗi đề mục.

| Mục | Nội dung và tài liệu đối chiếu trong kho mã |
|---|---|
| 2.1.1 | Bài toán bán hàng thời trang và gợi ý sản phẩm: `docs/thesis/01-problem-scope-methodology.md`, `docs/requirements/01-project-overview.md` |
| 2.1.2 | Khách vãng lai, khách hàng thành viên, quản trị viên; Google, ZaloPay, dịch vụ thư và hình ảnh là hệ thống ngoài. Tác vụ nền là tự động hóa, không phải vai trò người dùng mới. |
| 2.1.3 | [Danh mục UC01–UC35](use-cases.csv); bổ sung giỏ hàng/gợi ý theo `docs/requirements/10-cart-recommendation-upgrade.md`. Mã ổn định theo `docs/requirements/07-use-case-catalog.md`. |
| 2.1.4 | `docs/requirements/09-nonfunctional-requirements.md`: toàn vẹn giao dịch, chống lặp, phân quyền, bảo vệ dữ liệu, chịu lỗi bộ nhớ đệm, hiệu năng, khả dụng và khả năng bảo trì. Chỉ ghi kết quả đo khi có bằng chứng; không tự thêm SLA. |

Tên tác vụ trên hình được rút gọn sang tiếng Việt; mã UC giữ nguyên. Các bước kiểm tra giá/tồn kho là hành vi dùng chung trong Use Case chi tiết, không được cấp thêm mã UC. UC21/UC22/UC35 thể hiện xử lý nền và thu thập dữ liệu, không hàm ý có màn hình tương ứng.

Danh mục 39 ca sử dụng trong bản báo cáo thử nghiệm cũ có cách đánh mã khác. Bộ Chương 2 này thống nhất UC01–UC35; không ghép hai hệ mã khi viết đặc tả.
''', encoding='utf-8')


def documentation(records):
    by_section = {}
    for row in records:
        by_section.setdefault(row['section'], []).append(row)
    names = {
        '2.1.1': 'Mô tả bài toán', '2.1.2': 'Tác nhân và chức năng',
        '2.1.3': 'Yêu cầu chức năng', '2.1.4': 'Yêu cầu phi chức năng',
        '2.2.1': 'Ngữ cảnh hệ thống', '2.2.2': 'Phân rã chức năng',
        '2.2.3': 'Use Case tổng quát', '2.2.4': 'Use Case chi tiết',
        '2.2.5': 'Hoạt động', '2.2.6': 'Trình tự',
        '2.3.1': 'Kiến trúc tổng thể', '2.3.2': 'Module chức năng',
        '2.3.3': 'RESTful API', '2.3.4': 'Bất đồng bộ với RabbitMQ',
        '2.3.5': 'Xác thực và phân quyền', '2.4.1': 'Thực thể và quan hệ',
        '2.4.2': 'ERD', '2.4.3': 'Thiết kế bảng dữ liệu',
        '2.4.4': 'Lưu trữ hành vi', '2.5.1': 'Dữ liệu đầu vào và hành vi',
        '2.5.2': 'Hồ sơ sở thích', '2.5.3': 'Tiêu chí và trọng số',
        '2.5.4': 'Công thức tính điểm', '2.5.5': 'Tạo danh sách gợi ý',
        '2.5.6': 'Người dùng mới và khách chưa đăng nhập',
    }
    text = '''# Bộ sơ đồ Draw.io — Chương 2

Mở [00-chuong-2-tat-ca.drawio](00-chuong-2-tat-ca.drawio) để có toàn bộ **34 trang sơ đồ chỉnh sửa được**, sắp theo mục lục báo cáo. Hoặc mở từng nhóm: [2.2 Phân tích](2.2-phan-tich.drawio), [2.3 Kiến trúc](2.3-kien-truc.drawio), [2.4 Dữ liệu](2.4-du-lieu.drawio), [2.5 Gợi ý](2.5-goi-y.drawio).

Trên app.diagrams.net, chọn **File → Open from → Device**, mở tệp `.drawio`, rồi chọn trang ở thanh dưới. Không cần dán mã XML và không cần plugin. Mỗi nút, chữ, bảng và đường nối là đối tượng Draw.io; không phải ảnh chụp đặt trên canvas.

Khi đưa vào Word: chọn **File → Export as → SVG**, chọn trang hiện tại, bật **Crop**, giữ nền trắng. Dùng PNG với độ phóng đại 3× nếu bản Word không hỗ trợ SVG. Đặt tên hình/chú thích trong Word. Các hình rộng như phân rã và ERD nên nằm trên trang ngang; giữ đúng ba sơ đồ phân rã, không tách thành nhiều trang A4 nhỏ. Tệp có khổ canvas theo nội dung; khung giấy A4 trong trình soạn thảo không phải ranh giới cắt hình.

Các sơ đồ dùng Arial, chữ tối trên ba mức xanh sáng. Không có tiêu đề toàn hình, bảng chú giải hay chân trang trong canvas; tên trang chỉ dùng điều hướng. Tên phân hệ, vùng xử lý và bảng là nội dung mô hình nên vẫn giữ.

## Đối chiếu mục lục

| Mục | Nội dung | Tệp nguồn / tài liệu |
|---|---|---|
'''
    for section, name in names.items():
        if section.startswith('2.1.'):
            links = '[Bảng yêu cầu và nguồn đối chiếu](requirements/README.md)'
        elif section == '2.4.3':
            links = '[Bảng thiết kế 38 bảng](data/table-design.csv), [từ điển dữ liệu](data/data_dictionary.json)'
        else:
            links = '<br>'.join('[%s](%s)' % (r['name'], r['source']) for r in by_section[section])
        text += '| %s | %s | %s |\n' % (section, name, links)
    text += '''
## Phạm vi và cách đọc

- Phân rã gồm đúng **1 tổng quát + 2 phân hệ**. Use Case chi tiết gồm tài khoản, mua sắm, đặt hàng/sau mua và quản trị. Hoạt động/trình tự tập trung các luồng chính; không vẽ một hình cho mọi endpoint.
- Ngữ cảnh giữ một tiến trình trung tâm, tác nhân/hệ thống ngoài và luồng dữ liệu hai chiều. PostgreSQL, Redis, RabbitMQ là thành phần nội bộ, xuất hiện ở kiến trúc.
- Use Case giữ mã **UC01–UC35**. `include` là xử lý luôn có; `extend` là nhánh tùy điều kiện. Các sơ đồ không thay thế tiền điều kiện và ngoại lệ trong đặc tả.
- ERD vật lý có sáu góc nhìn để bao quát **38 bảng, 309 cột và 52 khóa ngoại**, không phải sáu cơ sở dữ liệu riêng. Bảng rút gọn chỉ có khóa là tham chiếu tới bảng đã mô tả đủ ở trang khác. Mô hình thực thể 2.4.1 thể hiện nghiệp vụ; quan hệ nghiệp vụ nét đứt không khẳng định có FK vật lý. Xem [quy ước dữ liệu](data/notes.md).
- Kiến trúc là ứng dụng nguyên khối theo module. RabbitMQ không được trình bày như cơ chế bảo đảm mọi sự kiện đều được lưu bền; không thêm outbox khi mã nguồn chưa có.
- Phần gợi ý tách năm tiêu chí có trọng số khỏi hệ số giá và điều chỉnh ngữ cảnh. Phân biệt hồ sơ dài hạn, phiên khách, dữ liệu hành vi và thống kê hiển thị/nhấp. Làm mới nền phản ánh cấu hình hiện có, không hàm ý cập nhật đẩy tức thời trên giao diện.
- Phê duyệt trả hàng xử lý trạng thái, tồn kho và lượt mã giảm giá; không thể hiện chuyển tiền hoàn tự động. Xác nhận thanh toán dựa trên dữ liệu được phía máy chủ kiểm tra.

## Nguồn và kiểm tra

Bộ hình đối chiếu mã nguồn trong kho tại ngày 08/11/2026: danh mục Use Case, luồng đơn/thanh toán/trả hàng, cấu hình RabbitMQ/xác thực, migration V1–V24 và các lớp gợi ý hiện hành. [Ghi chú kiến trúc/gợi ý](architecture-recommendation/notes.md), [bằng chứng dữ liệu](data/evidence.md), [kết quả kiểm tra tệp](validation.json).

Đã kiểm tra XML, liên kết nút/đường nối, kích thước canvas, nội dung nguồn nhúng trong SVG, số trang, mã UC và phạm vi bảng/khóa ngoại. Bố cục được kiểm tra qua bản xem trước SVG. Có thử một sơ đồ phân rã bằng công cụ Draw.io kết nối; chưa thao tác xuất toàn bộ 34 trang bằng giao diện web. Người dùng tự mở và xuất bản cuối trên web như yêu cầu.

`preview/` trong từng nhóm là ảnh xem trước, không thay thế nguồn `.drawio`. Các bản PlantUML, Draw.io cũ và những bản thử chia A4 được giữ nguyên ngoài bộ này. Không sửa mã ứng dụng hoặc dữ liệu trong lượt dựng hình.
'''
    (OUT / 'README.md').write_text(text, encoding='utf-8')


def validate(records):
    problems = []
    total_nodes = total_edges = 0
    colors = Counter()
    hashes = {}
    for record in records:
        path = OUT / record['source']
        root = ET.parse(path).getroot()
        pages = root.findall('diagram')
        if len(pages) != 1:
            problems.append([record['source'], 'Expected a single page'])
        model = pages[0].find('mxGraphModel')
        if model is None:
            problems.append([record['source'], 'Missing editable mxGraphModel'])
            continue
        cells = model.findall('./root/mxCell')
        ids = [c.get('id') for c in cells]
        if len(ids) != len(set(ids)):
            problems.append([record['source'], 'Duplicate cell ID'])
        lookup = {c.get('id'): c for c in cells}
        for cell in cells:
            style = cell.get('style', '')
            if 'shape=image' in style or 'image=data:' in style:
                problems.append([record['source'], 'Raster image instead of native object'])
            fill = re.search(r'(?:^|;)fillColor=([^;]+)', style)
            if fill:
                colors[fill.group(1).lower()] += 1
            if cell.get('parent') and cell.get('parent') not in lookup:
                problems.append([record['source'], cell.get('id'), 'Missing parent'])
            if cell.get('edge') == '1':
                total_edges += 1
                for endpoint in ('source', 'target'):
                    if cell.get(endpoint) and cell.get(endpoint) not in lookup:
                        problems.append([record['source'], cell.get('id'), 'Missing endpoint'])
                for point in cell.findall('.//mxPoint'):
                    if point.get('as') == 'offset':
                        continue
                    x, y = float(point.get('x', 0)), float(point.get('y', 0))
                    if min(x, y) < -.1 or x > record['width'] + .1 or y > record['height'] + .1:
                        problems.append([record['source'], cell.get('id'), 'Edge point outside canvas'])
            if cell.get('vertex') == '1':
                total_nodes += 1
                g = cell.find('mxGeometry')
                if g is not None and g.get('relative') != '1':
                    x, y = float(g.get('x', 0)), float(g.get('y', 0))
                    w, h = float(g.get('width', 0)), float(g.get('height', 0))
                    if min(w, h) <= 0:
                        problems.append([record['source'], cell.get('id'), 'Nonpositive size'])
                    parent = cell.get('parent')
                    while parent in lookup and parent not in ('0', '1'):
                        pg = lookup[parent].find('mxGeometry')
                        if pg is not None:
                            x += float(pg.get('x', 0)); y += float(pg.get('y', 0))
                        parent = lookup[parent].get('parent')
                    if min(x, y) < -.01 or x + w > record['width'] + .1 or y + h > record['height'] + .1:
                        problems.append([record['source'], cell.get('id'), 'Outside canvas'])
        embedded = ET.parse(OUT / record['preview']).getroot().get('content')
        if not embedded or ET.tostring(ET.fromstring(embedded)) != ET.tostring(root):
            problems.append([record['source'], 'SVG embedded source mismatch'])
        hashes[record['source']] = hashlib.sha256(path.read_bytes()).hexdigest()
    assert len(records) == 34, len(records)
    assert len([r for r in records if r['section'] == '2.2.2']) == 3
    data = json.loads((OUT / 'data/validation.json').read_text(encoding='utf-8'))
    assert [data[k] for k in ('tables', 'columns', 'foreignKeys', 'modeledForeignKeys')] == [38, 309, 52, 52]
    uc = set()
    for record in records:
        if record['source'].startswith('business/'):
            uc.update(re.findall(r'UC\d\d', (OUT / record['source']).read_text(encoding='utf-8')))
    expected = {'UC%02d' % i for i in list(range(1, 21)) + list(range(23, 34))}
    assert uc == expected, (uc - expected, expected - uc)
    for target in re.findall(r'\]\(([^)]+)\)', (OUT / 'README.md').read_text(encoding='utf-8')):
        if target != 'validation.json' and not target.startswith(('https://', 'http://')) and not (OUT / target).exists():
            problems.append(['README.md', 'Broken link', target])
    result = dict(diagrams=len(records), editableVertices=total_nodes, editableEdges=total_edges,
                  functionalDecomposition=3, useCaseCatalog=35, visibleUseCaseGoals=len(uc),
                  supportUseCases=['UC21', 'UC22', 'UC34', 'UC35'], tables=38, columns=309, foreignKeys=52,
                  palette=dict(colors), issues=problems, sourceSHA256=hashes)
    (OUT / 'validation.json').write_text(json.dumps(result, ensure_ascii=False, indent=2), encoding='utf-8')
    assert not problems, problems
    return result


def package(records):
    target = ROOT / 'deliverables/Chuong_2_Drawio_HCL_Fashion.zip'
    files = set()
    for r in records:
        files.update([r['source'], r['preview']])
    files.update(['00-chuong-2-tat-ca.drawio', '2.2-phan-tich.drawio', '2.3-kien-truc.drawio',
                  '2.4-du-lieu.drawio', '2.5-goi-y.drawio', 'README.md', 'catalog.json',
                  'validation.json', 'requirements/README.md', 'requirements/use-cases.csv',
                  'data/data_dictionary.json', 'data/table-design.csv', 'data/notes.md',
                  'data/evidence.md', 'business/notes.md', 'business/evidence.md',
                  'architecture-recommendation/notes.md', 'architecture-recommendation/evidence.md'])
    with zipfile.ZipFile(target, 'w', compression=zipfile.ZIP_DEFLATED, compresslevel=9) as bundle:
        for name in sorted(files):
            bundle.write(OUT / name, 'Chuong_2_Drawio_HCL_Fashion/' + name)
    with zipfile.ZipFile(target) as bundle:
        assert bundle.testzip() is None
    return target


if __name__ == '__main__':
    records = read_records()
    requirements()
    merged(records, '00-chuong-2-tat-ca.drawio')
    for section, filename in [('2.2', '2.2-phan-tich.drawio'), ('2.3', '2.3-kien-truc.drawio'),
                              ('2.4', '2.4-du-lieu.drawio'), ('2.5', '2.5-goi-y.drawio')]:
        merged([r for r in records if r['section'].startswith(section + '.')], filename)
    (OUT / 'catalog.json').write_text(json.dumps(records, ensure_ascii=False, indent=2), encoding='utf-8')
    documentation(records)
    result = validate(records)
    target = package(records)
    print(json.dumps({k: v for k, v in result.items() if k not in ['sourceSHA256', 'palette']}, ensure_ascii=True))
    print(target)

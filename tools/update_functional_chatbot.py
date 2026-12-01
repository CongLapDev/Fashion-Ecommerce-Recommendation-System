"""Extend the approved functional trees and synchronize their compiled pages."""
from pathlib import Path
import copy
import re
import xml.etree.ElementTree as E

ROOT = Path(__file__).resolve().parents[1]
BACKUP = ROOT / 'backups/functional-chatbot-20261130'
PAGE = re.compile(rb'<diagram\b[^>]*>.*?</diagram>', re.S)


def clone(cells, graph, template, key, value, dx=0, dy=0):
    c = copy.deepcopy(cells[template]); c.set('id', key); c.set('value', value)
    g = c.find('mxGeometry')
    g.set('x', str(float(g.get('x')) + dx)); g.set('y', str(float(g.get('y')) + dy))
    graph.append(c); cells[key] = c
    return c


def edge(cells, graph, template, key, source, target, dx=0, dy=0):
    c = copy.deepcopy(cells[template]); c.set('id', key); c.set('source', source); c.set('target', target)
    for p in c.findall('mxGeometry/Array/mxPoint'):
        p.set('x', str(float(p.get('x')) + dx)); p.set('y', str(float(p.get('y')) + dy))
    graph.insert(2, c); cells[key] = c


def revise(path, overview):
    page = E.parse(path).find('diagram'); model = page.find('mxGraphModel'); graph = model.find('root')
    cells = {c.get('id'): c for c in graph}
    assert ('user-7' if overview else 'group-7') not in cells
    if overview:
        cells['system'].set('value', 'HỆ THỐNG THƯƠNG MẠI\nĐIỆN TỬ THỜI TRANG')
        cells['system'].set('style', cells['system'].get('style').replace('fontSize=21', 'fontSize=19'))
        cells['user'].set('value', '1. NGƯỜI DÙNG\nGuest / Customer')
        clone(cells, graph, 'user-6', 'user-7', '1.7. Tư vấn mua sắm qua chatbot', dy=86)
        edge(cells, graph, 'edge-7', 'edge-chatbot', 'user', 'user-7', dy=0)
        cells['edge-chatbot'].findall('mxGeometry/Array/mxPoint')[-1].set('y', '879')
        model.set('pageHeight', '952'); model.set('dy', '952')
    else:
        model.set('pageWidth', '2150'); model.set('dx', '2150')
        cells['root'].set('value', '1. NGƯỜI DÙNG\nGuest / Customer')
        cells['root'].find('mxGeometry').set('x', '895')
        for c in graph:
            if c.get('edge') == '1' and c.get('source') == 'root':
                c.findall('mxGeometry/Array/mxPoint')[0].set('x', '1075')
        clone(cells, graph, 'group-6', 'group-7', '1.7. Tư vấn mua sắm\nqua chatbot', dx=300)
        edge(cells, graph, 'edge-34', 'edge-chatbot-root', 'root', 'group-7')
        cells['edge-chatbot-root'].findall('mxGeometry/Array/mxPoint')[-1].set('x', '1975')
        for i, text in enumerate(['Gửi nhu cầu tư vấn', 'Bổ sung điều kiện lựa chọn', 'Xem kết quả tư vấn và\nsản phẩm đề xuất'], 1):
            clone(cells, graph, 'group-6-function-1', f'group-7-function-{i}', text, dx=300, dy=84*(i-1))
            edge(cells, graph, 'edge-35', f'edge-chatbot-function-{i}', 'group-7', f'group-7-function-{i}', dx=300)
            cells[f'edge-chatbot-function-{i}'].findall('mxGeometry/Array/mxPoint')[-1].set('y', str(324+84*(i-1)))
    ids=[c.get('id') for c in graph]; assert len(ids)==len(set(ids))
    vertices=[]
    for c in graph:
        if c.get('edge')=='1': assert c.get('source') in ids and c.get('target') in ids
        if c.get('vertex')=='1':
            g=c.find('mxGeometry'); x,y,w,h=[float(g.get(k)) for k in ['x','y','width','height']]
            assert x>=0 and y>=0 and x+w<=float(model.get('pageWidth')) and y+h<=float(model.get('pageHeight'))
            for ox,oy,ow,oh in vertices: assert not(x<ox+ow and x+w>ox and y<oy+oh and y+h>oy)
            vertices.append((x,y,w,h))
    return page


def main():
    base=ROOT/'docs/diagrams'
    pages={
        'bfd-overview':revise(base/'chapter-2/analysis/2.2.2a-functional-overview.drawio', True),
        'bfd-storefront':revise(base/'chapter-2/analysis/2.2.2b-functional-storefront.drawio', False),
    }
    targets=[base/'chapter-2/analysis/2.2.2a-functional-overview.drawio',base/'chapter-2/analysis/2.2.2b-functional-storefront.drawio',
             base/'analysis/drawio/01-functional-overview.drawio',base/'analysis/drawio/02-functional-storefront.drawio',
             base/'analysis/drawio/00-functional-decomposition.drawio',base/'chapter-2/2.2-phan-tich.drawio',base/'chapter-2/00-chuong-2-tat-ca.drawio']
    for path in targets:
        raw=path.read_bytes(); untouched=[]; changed=[]
        def replace(match):
            page=E.fromstring(match.group()); pid=page.get('id')
            key=next((k for k in pages if pid==k or (k=='bfd-overview' and pid.endswith('2.2.2a-functional-overview')) or (k=='bfd-storefront' and pid.endswith('2.2.2b-functional-storefront'))),None)
            if key is None: untouched.append(match.group()); return match.group()
            new=copy.deepcopy(pages[key]); new.set('id',pid); new.set('name',page.get('name')); changed.append(pid)
            return E.tostring(new,encoding='utf-8')
        revised=PAGE.sub(replace,raw); assert changed,path
        E.fromstring(revised)
        for page in untouched: assert page in revised
        backup=BACKUP/path.relative_to(ROOT); backup.parent.mkdir(parents=True,exist_ok=True)
        assert not backup.exists(), 'Already updated; do not overwrite original backup'
        backup.write_bytes(raw); path.write_bytes(revised)
        print(str(path.relative_to(ROOT)),changed,'other pages unchanged')


if __name__=='__main__': main()

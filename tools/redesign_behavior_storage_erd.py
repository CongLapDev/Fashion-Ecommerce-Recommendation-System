"""Redraw only the physical behavior ERD selected for thesis section 2.4.4."""
from pathlib import Path
from xml.etree import ElementTree as E
import copy
import hashlib
import json
import time
import fitz

from build_architecture_drawio import Architecture
from build_database_drawio import schema
from database_diagram_shapes import table_rows, fk_is_unique
from build_compact_database_report import hit

ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'docs/diagrams/database-20261109'
QA=ROOT/'backups/behavior-storage-erd-20261114'
KEY='243e-behavior'


def main():
    tables=schema()[0]
    selected={
        'users':('id email full_name status email_verified_at',1050,790),
        'products':('id name status base_price total_sold',70,1310),
        'categories':('id name slug is_active',1050,1360),
        'user_events':(None,70,750),
        'user_preference_snapshots':(None,1050,130),
        'recommendation_telemetry':(None,2070,610),
    }
    d=Architecture(KEY,'Hành vi và hồ sơ gợi ý · Bảng vật lý',3040,1750,'2.4.4')
    d.text('heading','2.4.4. Cấu trúc lưu trữ dữ liệu hành vi và hồ sơ gợi ý',50,20,2900,65,font=30,bold=True,align='left')
    rows={};shown={}
    for n,(fields,x,y) in selected.items():
        t=copy.deepcopy(tables[n]);t['unique']=[tuple(u) for u in t['unique']]
        if fields:t['columns']={c:t['columns'][c] for c in fields.split()}
        rows[n]=table_rows(d,n,t,x,y,reference=bool(fields));shown[n]=t
        if fields:
            title=next(v for v in d.nodes if v['id']==n+'-title')
            title['label']=n+' · trích thuộc tính'
    rects={n['id']:n['rect'] for n in d.nodes if n['id'] in selected}
    specs=[
        ('users','user_preference_snapshots',(.5,0),(.5,1),None,(1430,680,260,52)),
        ('users','user_events',(0,.44),(1,.44),None,(825,795,220,52)),
        ('users','recommendation_telemetry',(1,.52),(0,.48),None,(1820,875,245,52)),
        ('products','user_events',(.5,0),(.5,1),None,(445,1160,260,52)),
        ('categories','user_events',(0,.25),(1,.86),None,(835,1160,210,52)),
        ('recommendation_telemetry','recommendation_telemetry',(1,.15),(1,.63),[(2915,706.9),(2915,1016.98)],None),
    ]
    metadata=[]
    for i,(parent,child,ex,en,points,labelbox) in enumerate(specs):
        fs=[f for f in tables[child]['fks'] if f['parent']==parent]
        assert len(fs)==1,(parent,child)
        f=fs[0];required=all(tables[child]['columns'][c]['required'] for c in f['columns'])
        if parent==child:
            p=d.point(parent,ex);q=d.point(child,en)
            points=[(2915,p[1]),(2915,q[1])]
        d.edge('relation-'+str(i),parent,child,points=points,exit=ex,entry=en,
               start_arrow='ERmandOne' if required else 'ERzeroToOne',
               end_arrow='ERzeroToOne' if fk_is_unique(tables[child],f['columns']) else 'ERzeroToMany',arrow=False)
        d.edges[-1]['arrow']=True
        if labelbox:d.text('fk-label-'+str(i),', '.join(f['columns'])+' → '+', '.join(f['parentColumns']),*labelbox,font=18)
        metadata.append(dict(fkTable=child,fkColumns=','.join(f['columns']),referencedTable=parent,referencedColumns=','.join(f['parentColumns'])))
    d.text('self-label','FK ghép: liên kết CLICK với IMPRESSION',2080,1280,830,48,font=18,align='left')
    d.text('self-detail','(impression_id, user_id, render_id, product_id)\n→ (id, user_id, render_id, product_id)',2080,1335,850,75,font=18,align='left')
    d.text('legend','Ký hiệu chân chim: 1 — đúng một; 0..1 — không hoặc một; 0..N — không hoặc nhiều.',65,1630,2880,45,font=21,align='left')
    d.text('reference-note','Ba bảng tham chiếu chỉ trích các thuộc tính cần thiết; ba bảng hành vi, hồ sơ và đo lường giữ đủ các cột dữ liệu.',65,1685,2880,45,font=20,align='left')
    for e in d.edges:
        for a,b in zip(d.path(e),d.path(e)[1:]):
            assert not any(hit(a,b,r) for r in rects.values()),(e['id'],a,b)
    model=d.model();model.set('page','1')
    for i,meta in enumerate(metadata):model.find('root').find("mxCell[@id='relation-"+str(i)+"']").attrib.update(meta)
    for n in selected:
        c=model.find('root').find("mxCell[@id='"+n+"']")
        c.set('schemaTable',n);c.set('attributeScope','excerpt' if selected[n][0] else 'complete')
    QA.mkdir(parents=True,exist_ok=True)
    master=OUT/'00-thiet-ke-co-so-du-lieu.drawio';single=OUT/(KEY+'.drawio')
    stamp=str(time.time_ns())
    for p in [master,single]:(QA/(stamp+'-before-'+p.name)).write_bytes(p.read_bytes())
    tree=E.parse(master);diagrams=tree.getroot().findall('diagram')
    protected={p.get('id'):E.tostring(p) for p in diagrams if p.get('id')!=KEY}
    target=next(p for p in diagrams if p.get('id')==KEY)
    target.clear();target.attrib.update(id=KEY,name=d.name);target.append(model)
    tree.write(master,encoding='utf-8',xml_declaration=True)
    mx=E.Element('mxfile',host='app.diagrams.net',type='device');mx.append(copy.deepcopy(target))
    E.ElementTree(mx).write(single,encoding='utf-8',xml_declaration=True)
    after=E.parse(master).getroot().findall('diagram')
    assert all(E.tostring(p)==protected[p.get('id')] for p in after if p.get('id')!=KEY)
    assert E.tostring(next(p for p in after if p.get('id')==KEY))==E.tostring(E.parse(single).getroot()[0])
    ids=[c.get('id') for c in model.findall('.//mxCell')];assert len(ids)==len(set(ids))
    assert sum(len(t['columns']) for n,t in shown.items() if selected[n][0] is None)==38
    svg=E.tostring(d.svg(),encoding='unicode');(QA/'behavior-erd.svg').write_text(svg,encoding='utf-8')
    document=fitz.open(stream=svg.encode('utf-8'),filetype='svg')
    document[0].get_pixmap(matrix=fitz.Matrix(.75,.75)).save(QA/'behavior-erd.png')
    result=dict(page=KEY,tables=6,complete_tables=['user_events','user_preference_snapshots','recommendation_telemetry'],foreign_keys=6,straight_edges=5,self_relationships=1,table_edge_collisions=0,other_pages_unchanged=len(protected))
    (QA/'validation.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps(result,ensure_ascii=False))


if __name__=='__main__':main()

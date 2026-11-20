"""Single editable DBeaver-style schema, including views and Flyway history."""
from pathlib import Path
from xml.etree import ElementTree as E
import copy
import hashlib
import heapq
import json
import math
import shutil
import time
import fitz

from build_database_drawio import schema
from build_compact_database_report import hit

ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'docs/diagrams/database-20261109/2.4.3-luoc-do-bang-du-lieu-gon.drawio'
QA=ROOT/'backups/database-dbeaver-single-20261114'
TABLES,INDEXES,VIEWS,*_=schema()
OBJECTS=copy.deepcopy(TABLES)
RH,HH,W,GAP=25,31,365,105
FONT='C:/Windows/Fonts/arial.ttf'
BOLD='C:/Windows/Fonts/arialbd.ttf'


def projection(name,fields):
    OBJECTS[name]=dict(name=name,kind='view',pk=[],fks=[],columns={n:dict(name=n,type=t) for n,t in fields})


projection('order_reporting_facts',[(n,c['type']) for n,c in TABLES['orders']['columns'].items()]+[(n,'timestamptz') for n in ['delivered_at','cancelled_at','paid_evidence_at','recognized_at']]+[('merchandise_amount','numeric')])
projection('order_reporting_lines',[(n,t) for n,t in zip('order_id item_id product_id product_name image_url category_id category_name historical_approximation quantity net_amount'.split(),'uuid uuid uuid text text uuid text boolean integer numeric'.split())])
projection('order_reporting_events',list(zip('order_id user_id payment_method event_at kind amount'.split(),'uuid uuid varchar timestamptz text numeric'.split())))
projection('order_reporting_line_events',[(n,c['type']) for n,c in OBJECTS['order_reporting_events']['columns'].items()])
for n,t in zip('item_id product_id product_name image_url category_id category_name historical_approximation quantity line_amount'.split(),'uuid uuid text text uuid text boolean integer numeric'.split()):
    OBJECTS['order_reporting_line_events']['columns'][n]=dict(name=n,type=t)
projection('catalog_active_skus',[('variant_id','uuid')])
projection('recommendation_eligible_customers',[('id','uuid')])
OBJECTS['flyway_schema_history']=dict(name='flyway_schema_history',kind='technical',pk=['installed_rank'],fks=[],columns={n:dict(name=n,type=t) for n,t in zip('installed_rank version description type script checksum installed_by installed_on execution_time success'.split(),'integer varchar varchar varchar varchar integer varchar timestamp integer boolean'.split())})

LANES=[
 'coupons coupon_categories order_returns inventory_return_receipts coupon_return_receipts reviews order_daily_counters catalog_active_skus',
 'categories brands tags product_tags product_images inventory order_reporting_lines',
 'products product_variants order_items cart_items order_reporting_events',
 'users orders carts wishlist_items recommendation_eligible_customers flyway_schema_history',
 'roles user_roles addresses user_status_history order_status_history payment_transactions order_reporting_line_events',
 'email_verification_tokens password_reset_tokens refresh_tokens user_preference_snapshots user_events recommendation_telemetry',
 'security_audit_logs recommendation_logs notifications admin_notifications admin_notification_recipients order_reporting_facts',
]


def place():
    boxes={}
    for ci,lane in enumerate(LANES):
        y=75
        for n in lane.split():
            h=HH+len(OBJECTS[n]['columns'])*RH+5
            boxes[n]=(30+ci*(W+GAP),y,W,h)
            y+=h+58
    assert set(boxes)==set(OBJECTS)
    return boxes


def route_graph(boxes):
    rects=list(boxes.values());corners=[]
    for x,y,w,h in rects:
        corners.extend([(x-18,y-18),(x+w+18,y-18),(x-18,y+h+18),(x+w+18,y+h+18)])
    corners=[p for p in corners if not any(hit(p,p,r) for r in rects)]
    graph=[[] for _ in corners]
    for i,p in enumerate(corners):
        for j,q in enumerate(corners[:i]):
            if not any(hit(p,q,r) for r in rects):
                d=math.dist(p,q)+12
                graph[i].append((j,d));graph[j].append((i,d))
    return rects,corners,graph


def route(a,b,base):
    rects,corners,graph=base
    if not any(hit(a,b,r) for r in rects):return [a,b]
    reachable={i:math.dist(p,b)+12 for i,p in enumerate(corners) if not any(hit(p,b,r) for r in rects)}
    dist={i:math.dist(a,p)+12 for i,p in enumerate(corners) if not any(hit(a,p,r) for r in rects)}
    heap=[(d,i) for i,d in dist.items()];heapq.heapify(heap);prev={i:None for i in dist}
    best=float('inf');end=None
    while heap:
        d,i=heapq.heappop(heap)
        if d!=dist[i]:continue
        if d>=best:break
        if i in reachable and d+reachable[i]<best:best=d+reachable[i];end=i
        for j,c in graph[i]:
            value=d+c
            if value<dist.get(j,float('inf')):
                dist[j]=value;prev[j]=i;heapq.heappush(heap,(value,j))
    assert end is not None,(a,b)
    chain=[]
    while end is not None:chain.append(corners[end]);end=prev[end]
    return [a]+list(reversed(chain))+[b]


def main():
    QA.mkdir(parents=True,exist_ok=True)
    if OUT.exists():shutil.copy2(OUT,QA/('before-'+str(time.time_ns())+'.drawio'))
    protected={p:hashlib.sha256(p.read_bytes()).hexdigest() for p in OUT.parent.glob('*.drawio') if p!=OUT}
    boxes=place();width=max(x+w for x,y,w,h in boxes.values())+30;height=max(y+h for x,y,w,h in boxes.values())+100
    model=E.Element('mxGraphModel',dx=str(width),dy=str(height),grid='1',gridSize='10',page='1',pageWidth=str(width),pageHeight=str(height),background='#ffffff')
    root=E.SubElement(model,'root');E.SubElement(root,'mxCell',id='0');E.SubElement(root,'mxCell',id='1',parent='0')
    shapes=[];paths=[]
    def cell(key,value,x,y,w,h,style='',parent='1',**meta):
        c=E.SubElement(root,'mxCell',id=key,value=value,vertex='1',parent=parent,
            style='rounded=0;html=0;whiteSpace=nowrap;overflow=hidden;fontFamily=Arial;fontSize=17;spacing=3;align=left;verticalAlign=middle;fillColor=none;strokeColor=none;fontColor=#202b32;'+style,**meta)
        E.SubElement(c,'mxGeometry',x=str(x),y=str(y),width=str(w),height=str(h),attrib={'as':'geometry'})
        return c
    cell('title','Lược đồ cơ sở dữ liệu — 38 bảng ứng dụng · 6 view · 1 bảng kỹ thuật',30,12,width-60,38,'fontSize=23;fontStyle=1;')
    base=route_graph(boxes)
    incoming={n:[] for n in TABLES}
    for t,v in TABLES.items():
        for i,f in enumerate(v['fks']):incoming[f['parent']].append((t,i))
    # Every real FK has an actual line; no cross-domain references or replacement labels.
    for t,v in TABLES.items():
        for fi,f in enumerate(v['fks']):
            p=f['parent'];sx,sy,sw,sh=boxes[t];tx,ty,tw,th=boxes[p]
            sr=list(v['columns']).index(f['columns'][0]);a_y=sy+HH+RH*(sr+.5)
            if sx!=tx:ss=1 if tx>sx else 0;ts=1-ss
            else:ss=ts=0 if sx<width/2 else 1
            rank=incoming[p].index((t,fi));total=len(incoming[p])
            b_y=ty+HH+12+(th-HH-24)*(rank+.5)/total
            a=(sx+sw*ss,a_y);b=(tx+tw*ts,b_y)
            if t==p:
                # Self-reference exits and re-enters distinct positions on the same edge.
                parentrow=list(v['columns']).index(f['parentColumns'][0])
                b=(sx+sw*ss,sy+HH+RH*(parentrow+.5))
                xx=sx-42 if ss==0 else sx+sw+42
                points=[a,(xx,a[1]),(xx,b[1]),b]
            else:points=route(a,b,base)
            # Separate shared corner lanes without entering any table.
            delta=((len(paths)%9)-4)*2
            candidate=[points[0]]+[(x+delta,y+delta) for x,y in points[1:-1]]+[points[-1]]
            if not any(hit(a,b,r) for a,b in zip(candidate,candidate[1:]) for r in boxes.values()):points=candidate
            assert not any(hit(a,b,r) for a,b in zip(points,points[1:]) for r in boxes.values()), (t,p)
            eid='fk-'+t+'-'+str(fi)
            c=E.SubElement(root,'mxCell',id=eid,edge='1',parent='1',source=t,target=p,
                fkTable=t,fkColumns=','.join(f['columns']),referencedTable=p,referencedColumns=','.join(f['parentColumns']),
                style=f'edgeStyle=none;rounded=0;html=0;strokeColor=#63b5dc;strokeWidth=1;'
                     f'startArrow=oval;startSize=5;startFill=1;endArrow=diamondThin;endSize=8;endFill=0;jumpStyle=arc;jumpSize=5;'
                     f'exitX={ss};exitY={(a[1]-sy)/sh};exitPerimeter=0;entryX={ts};entryY={(b[1]-ty)/th};entryPerimeter=0;')
            g=E.SubElement(c,'mxGeometry',relative='1',attrib={'as':'geometry'})
            if len(points)>2:
                arr=E.SubElement(g,'Array',attrib={'as':'points'})
                for x,y in points[1:-1]:E.SubElement(arr,'mxPoint',x=str(x),y=str(y))
            paths.append((eid,points))
    for n,t in OBJECTS.items():
        x,y,w,h=boxes[n];kind=t.get('kind','table')
        cell(n,'',x,y,w,h,'fillColor=#ffffff;strokeColor=#00a0d7;strokeWidth=1.5;',schemaObject=n,objectKind=kind)
        cell(n+'-title',n,0,0,w,HH,'fillColor=#ffffe5;strokeColor=#00a0d7;strokeWidth=1.3;fontSize=18;align=center;',n)
        labelwidth=fitz.Font(fontfile=FONT).text_length(n,fontsize=18)
        ix=max(5,(w-labelwidth)/2-23)
        cell(n+'-grid-icon','',ix,9,16,13,'fillColor=#ffffff;strokeColor=#389bce;strokeWidth=1;',n)
        cell(n+'-grid-bar','',ix,9,16,4,'fillColor=#389bce;',n)
        cell(n+'-grid-middle','',ix,16,16,1,'fillColor=#389bce;',n)
        cell(n+'-grid-column','',ix+7,13,1,9,'fillColor=#389bce;',n)
        if kind=='view':cell(n+'-view-eye','',ix+5,19,12,5,'shape=ellipse;fillColor=#ffaf39;strokeColor=#e69215;',n)
        shapes.append((n,x,y,w,h,kind))
        fkcols={c for f in t['fks'] for c in f['columns']}
        for i,(cn,cd) in enumerate(t['columns'].items()):
            cy=HH+i*RH;pk=cn in t['pk'];fk=cn in fkcols;typ=cd['type']
            icon='PK' if pk else 'FK' if fk else '{}' if typ=='jsonb' else '123' if any(k in typ for k in ['int','numeric','decimal']) else 'bool' if typ=='boolean' else 'ts' if 'time' in typ or typ=='date' else 'A-Z'
            cell(n+'-icon-'+cn,icon,4,cy,29,RH,'fontSize=12;fontColor=#389bce;align=center;',n)
            cell(n+'-field-'+cn,cn,35,cy,w-39,RH,'fontSize=17;'+('fontStyle=1;' if pk else ''),n,schemaColumn=cn)
            if pk:cell(n+'-pkline-'+cn,'',0,cy+RH-1,w,1,'fillColor=#00a0d7;',n)
    legend='Bảng: biểu tượng lưới · View: biểu tượng tròn · PK/FK: khóa chính/ngoại · Đường xanh: khóa ngoại vật lý; view không có đường FK.'
    cell('legend',legend,30,height-61,width-60,40,'fontSize=18;')
    mx=E.Element('mxfile',host='app.diagrams.net',type='device')
    diagram=E.SubElement(mx,'diagram',id='database-dbeaver-all',name='Lược đồ đầy đủ · DBeaver');diagram.append(model)
    E.indent(mx);E.ElementTree(mx).write(OUT,encoding='utf-8',xml_declaration=True)
    parsed=E.parse(OUT);cells=parsed.findall('.//mxCell');ids=[c.get('id') for c in cells]
    assert len(ids)==len(set(ids))
    assert len([c for c in cells if c.get('schemaObject')])==45
    assert len(paths)==sum(len(t['fks']) for t in TABLES.values())==52
    assert sum(len(t['columns']) for t in TABLES.values())==309
    for c in cells:
        assert c.get('parent','0') in ids
        if c.get('edge')=='1':assert c.get('source') in ids and c.get('target') in ids
    for p,digest in protected.items():assert hashlib.sha256(p.read_bytes()).hexdigest()==digest
    preview(boxes,paths,width,height,QA/'single-page-preview.png')
    result=dict(file=str(OUT),pages=1,tables=38,views=6,technical_tables=1,objects=45,application_columns=309,foreign_keys=52,edge_table_collisions=0,width=width,height=height,protected_files=len(protected))
    (QA/'validation.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps(result,ensure_ascii=False))


def preview(boxes,paths,width,height,dest):
    doc=fitz.open();p=doc.new_page(width=width,height=height)
    p.insert_font(fontname='body',fontfile=FONT);p.insert_font(fontname='bold',fontfile=BOLD)
    blue=(0,.63,.84)
    for _,points in paths:
        p.draw_polyline(points,color=(.39,.71,.86),width=1)
        p.draw_circle(points[0],2.5,color=(.25,.48,.56),fill=(.25,.48,.56))
    for n,t in OBJECTS.items():
        x,y,w,h=boxes[n]
        p.draw_rect(fitz.Rect(x,y,x+w,y+h),color=blue,fill=(1,1,1),width=1.5)
        p.draw_rect(fitz.Rect(x,y,x+w,y+HH),color=blue,fill=(1,1,.90),width=1.3)
        lw=fitz.Font(fontfile=FONT).text_length(n,fontsize=18)
        p.insert_text((x+(w-lw)/2,y+22),n,fontname='body',fontsize=18,color=(.1,.2,.25))
        ix=x+max(5,(w-lw)/2-23)
        p.draw_rect(fitz.Rect(ix,y+9,ix+16,y+22),color=blue,fill=(1,1,1),width=1)
        p.draw_rect(fitz.Rect(ix,y+9,ix+16,y+13),color=blue,fill=blue,width=1)
        p.draw_line((ix,y+16),(ix+16,y+16),color=blue,width=1)
        p.draw_line((ix+7,y+13),(ix+7,y+22),color=blue,width=1)
        if t.get('kind')=='view':p.draw_oval(fitz.Rect(ix+5,y+19,ix+17,y+24),color=(.9,.57,.08),fill=(1,.69,.22))
        fkcols={c for f in t['fks'] for c in f['columns']}
        for i,(cn,cd) in enumerate(t['columns'].items()):
            yy=y+HH+i*RH;pk=cn in t['pk'];typ=cd['type']
            icon='PK' if pk else 'FK' if cn in fkcols else '{}' if typ=='jsonb' else '123' if any(k in typ for k in ['int','numeric','decimal']) else 'bool' if typ=='boolean' else 'ts' if 'time' in typ or typ=='date' else 'A-Z'
            p.insert_text((x+5,yy+18),icon,fontname='body',fontsize=11,color=(.2,.6,.8))
            p.insert_text((x+37,yy+18),cn,fontname='bold' if pk else 'body',fontsize=17,color=(.1,.2,.25))
            if pk:p.draw_line((x,yy+RH),(x+w,yy+RH),color=blue,width=1)
    p.insert_text((30,38),'Lược đồ cơ sở dữ liệu — 38 bảng ứng dụng · 6 view · 1 bảng kỹ thuật',fontname='bold',fontsize=23)
    scale=min(1,2600/width)
    p.get_pixmap(matrix=fitz.Matrix(scale,scale)).save(dest)
    doc.close()


if __name__=='__main__':main()

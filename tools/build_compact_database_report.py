"""Build a separate DBeaver-style, complete, editable schema atlas. Read-only SQL."""
from pathlib import Path
from xml.etree import ElementTree as E
import hashlib
import heapq
import json
import math
import fitz

from build_database_drawio import schema, GROUPS

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / 'docs/diagrams/database-20261109'
QA = ROOT / 'backups/database-compact-report-20261114'
W, RH, HEAD = 610, 31, 43
FONT = 'C:/Windows/Fonts/arial.ttf'
BOLD = 'C:/Windows/Fonts/arialbd.ttf'
TABLES = schema()[0]


def cell(root, key, value, x, y, w, h, style='', parent='1', **meta):
    c = E.SubElement(root, 'mxCell', id=key, value=value, vertex='1', parent=parent,
                     style='rounded=0;html=0;whiteSpace=wrap;fontFamily=Arial;fontSize=20;'
                           'fontColor=#183343;strokeColor=none;fillColor=none;spacing=5;' + style,
                     **meta)
    E.SubElement(c, 'mxGeometry', x=str(x), y=str(y), width=str(w), height=str(h), attrib={'as':'geometry'})
    return c


def external(t, names):
    return [f for f in TABLES[t]['fks'] if f['parent'] not in names or f['parent'] == t]


def height(t, names):
    return HEAD + len(TABLES[t]['columns']) * RH + sum(ref_height(f) for f in external(t, names)) + 8


def ref_height(f):
    return 54 if len(f['columns']) > 1 else 27


def layout(names):
    # Three short columns, balancing actual column counts rather than equal table counts.
    levels = [76, 76, 76]
    boxes = {}
    # High-degree anchors first, then place each remaining table near its owner.
    order = sorted(names, key=lambda n: -len(TABLES[n]['columns']))
    for t in order:
        col = min(range(3), key=lambda c: levels[c])
        boxes[t] = (30 + col * (W + 85), levels[col], W, height(t, names))
        levels[col] += height(t, names) + 65
    return boxes, 3 * W + 230, max(levels) - 20


def hit(a, b, rect):
    # Open rectangle interior: touching a boundary is permitted.
    x,y,w,h = rect
    lo,hi = 0.,1.
    for p,d,mn,mx in [(a[0],b[0]-a[0],x+.1,x+w-.1),(a[1],b[1]-a[1],y+.1,y+h-.1)]:
        if abs(d)<1e-9:
            if not mn < p < mx: return False
        else:
            l,r=sorted(((mn-p)/d,(mx-p)/d))
            lo,hi=max(lo,l),min(hi,r)
            if lo>=hi:return False
    return hi>0 and lo<1


def route(a,b,rects):
    if not any(hit(a,b,r) for r in rects):return [a,b]
    pts=[a,b]
    for x,y,w,h in rects:
        pts.extend([(x-12,y-12),(x+w+12,y-12),(x-12,y+h+12),(x+w+12,y+h+12)])
    pts=[p for i,p in enumerate(pts) if i<2 or not any(hit(p,p,r) for r in rects)]
    graph=[[] for _ in pts]
    for i,p in enumerate(pts):
        for j in range(i):
            q=pts[j]
            if not any(hit(p,q,r) for r in rects):
                dist=math.dist(p,q)
                graph[i].append((j,dist));graph[j].append((i,dist))
    todo=[(0,0)];dist={0:0};prev={}
    while todo:
        cost,i=heapq.heappop(todo)
        if cost!=dist[i]:continue
        if i==1:break
        for j,d in graph[i]:
            value=cost+d+18
            if value<dist.get(j,float('inf')):
                dist[j]=value;prev[j]=i;heapq.heappush(todo,(value,j))
    assert 1 in dist, (a,b)
    chain=[1]
    while chain[-1]!=0:chain.append(prev[chain[-1]])
    return [pts[i] for i in reversed(chain)]


def make_page(key,title,groups):
    layouts=[layout(ns.split()) for _,_,ns in groups]
    cols=3 if len(groups)>1 else 1
    col_w=max(v[1] for v in layouts)
    row_h=max(v[2] for v in layouts)
    width=cols*(col_w+35)+35
    rows=math.ceil(len(groups)/cols)
    total_h=150+rows*(row_h+35)+110
    model=E.Element('mxGraphModel',dx=str(width),dy=str(total_h),grid='1',gridSize='10',
                    page='1',pageWidth=str(width),pageHeight=str(total_h),background='#ffffff')
    root=E.SubElement(model,'root')
    E.SubElement(root,'mxCell',id='0');E.SubElement(root,'mxCell',id='1',parent='0')
    shapes=[];edges=[];checks=[]
    def text(value,x,y,w,h,size=20,bold=False,color='#183343'):
        shapes.append(('text',value,(x,y,w,h),size,bold,color))
    cell(root,'title',title,35,18,width-70,50,'fontSize=32;fontStyle=1;align=left;')
    text(title,35,18,width-70,50,32,True)
    shown=[n for g in groups for n in g[2].split()]
    note=f"{len(shown)} bảng / {sum(len(TABLES[n]['columns']) for n in shown)} cột • PK: khóa chính; FK: khóa ngoại; UQ: duy nhất; *: NOT NULL"
    cell(root,'subtitle',note,35,76,width-70,35,'fontSize=20;align=left;')
    text(note,35,76,width-70,35)
    for gi,((gk,gt,ns),(boxes,pw,ph)) in enumerate(zip(groups,layouts)):
        names=ns.split(); gx=35+(gi%cols)*(col_w+35);gy=140+(gi//cols)*(row_h+35)
        groupid='group-'+gk
        cell(root,groupid,gt,gx,gy,col_w,ph,'strokeColor=#99b4c5;strokeWidth=1.5;fillColor=#fbfdff;'
             'verticalAlign=top;align=left;spacingTop=13;fontSize=24;fontStyle=1;')
        shapes.append(('frame','',(gx,gy,col_w,ph),0,False,''));text(gt,gx+14,gy+10,col_w-28,38,24,True)
        incoming={n:[] for n in names}
        local=[]
        for t in names:
            for fi,fk in enumerate(TABLES[t]['fks']):
                if fk['parent'] in names and fk['parent']!=t:
                    local.append((t,fi,fk));incoming[fk['parent']].append((t,fi))
        for t,fi,f in local:
            p=f['parent'];sx,sy,sw,sh=boxes[t];tx,ty,tw,th=boxes[p]
            scol=0 if tx<sx else 1
            if sx==tx:scol=0 if sx < pw/2 else 1
            tcol=1-scol if sx!=tx else scol
            rowidx=list(TABLES[t]['columns']).index(f['columns'][0])
            a=(sx+sw*scol,sy+HEAD+RH*(rowidx+.5))
            rank=incoming[p].index((t,fi));count=len(incoming[p])
            b=(tx+tw*tcol,ty+HEAD+18+(th-HEAD-36)*(rank+.5)/count)
            points=route(a,b,list(boxes.values()))
            eid=f'{gk}-fk-{t}-{fi}'
            c=E.SubElement(root,'mxCell',id=eid,edge='1',parent=groupid,source=gk+'-'+t,target=gk+'-'+p,
                fkTable=t,fkColumns=','.join(f['columns']),referencedTable=p,referencedColumns=','.join(f['parentColumns']),
                style=f'edgeStyle=none;rounded=0;html=0;strokeColor=#68a9c8;strokeWidth=1.4;'
                      f'startArrow=oval;startFill=1;startSize=5;endArrow=open;endSize=8;jumpStyle=arc;jumpSize=5;'
                      f'exitX={scol};exitY={(a[1]-sy)/sh};exitPerimeter=0;entryX={tcol};entryY={(b[1]-ty)/th};entryPerimeter=0;')
            geom=E.SubElement(c,'mxGeometry',relative='1',attrib={'as':'geometry'})
            if len(points)>2:
                arr=E.SubElement(geom,'Array',attrib={'as':'points'})
                for x,y in points[1:-1]:E.SubElement(arr,'mxPoint',x=str(x),y=str(y))
            edges.append([(x+gx,y+gy) for x,y in points])
            checks.append((t,fi,'line'))
        for t in names:
            tab=TABLES[t];x,y,w,h=boxes[t];tid=gk+'-'+t
            cell(root,tid,'',x,y,w,h,'strokeColor=#1594c2;strokeWidth=1.6;fillColor=#ffffff;',groupid,schemaTable=t)
            shapes.append(('table','',(gx+x,gy+y,w,h),0,False,''))
            cell(root,tid+'-head','▦  '+t,0,0,w,HEAD,'fillColor=#fffde8;strokeColor=#1594c2;fontStyle=1;fontSize=22;align=left;',tid)
            shapes.append(('header','',(gx+x,gy+y,w,HEAD),0,False,''));text(t,gx+x+14,gy+y+4,w-28,HEAD-8,22,True)
            pk=set(tab['pk']);fkcols={c for f in tab['fks'] for c in f['columns']}
            uq={c for u in tab['unique'] if len(u)==1 for c in u}
            for ri,(cn,cd) in enumerate(tab['columns'].items()):
                marks='/'.join(v for yes,v in [(cn in pk,'PK'),(cn in fkcols,'FK'),(cn in uq,'UQ')] if yes)
                cy=HEAD+ri*RH
                field=cn+(' *' if cd['required'] else '')
                cell(root,tid+'-col-'+cn,'',0,cy,w,RH,'fillColor=#ffffff;strokeColor=none;',tid,schemaColumn=cn)
                for suffix,value,lx,lw,size,bold in [('key',marks,7,81,16,True),('name',field,90,357,20,cn in pk),('type',cd['type'],450,153,17,False)]:
                    cell(root,tid+'-'+cn+'-'+suffix,value,lx,cy,lw,RH,f'fontSize={size};fontStyle={int(bold)};align=left;',tid)
                    text(value,gx+x+lx,gy+y+cy,lw,RH,size,bold,'#1b799d' if suffix=='key' else '#183343')
            cy=HEAD+len(tab['columns'])*RH
            for ei,f in enumerate(external(t,names)):
                value=', '.join(f['columns'])+' → '+f['parent']+'('+', '.join(f['parentColumns'])+')'
                if len(f['columns'])>1:
                    value='SELF FK: ('+', '.join(f['columns'])+')\n→ '+f['parent']+'('+', '.join(f['parentColumns'])+')'
                size=16
                cell(root,tid+'-ref-'+str(ei),value,8,cy,w-16,ref_height(f),
                     f'fontSize={size};align=left;fontColor=#236b8e;fillColor=#edf7fc;',tid,
                     fkTable=t,fkColumns=','.join(f['columns']),referencedTable=f['parent'],referencedColumns=','.join(f['parentColumns']))
                for li,line in enumerate(value.splitlines()):
                    text(line,gx+x+8,gy+y+cy+li*27,w-16,27,size,False,'#236b8e')
                checks.append((t,tab['fks'].index(f),'reference'))
                cy+=ref_height(f)
    legend='Đường nối: khóa ngoại trong cùng cụm (bảng con → bảng cha). Dòng xanh ở cuối bảng: khóa ngoại sang cụm khác hoặc tự tham chiếu.'
    cell(root,'legend',legend,35,total_h-93,width-70,45,'fontSize=20;align=left;')
    text(legend,35,total_h-93,width-70,45)
    E.SubElement(root,'mxCell',id='page-description',value='Không bao gồm SQL view và bảng kỹ thuật flyway_schema_history.',vertex='1',parent='1',style='text;html=0;align=left;fontSize=18;strokeColor=none;fillColor=none;')
    last=root[-1];E.SubElement(last,'mxGeometry',x='35',y=str(total_h-44),width=str(width-70),height='30',attrib={'as':'geometry'})
    return dict(key=key,title=title,model=model,shapes=shapes,edges=edges,width=width,height=total_h,checks=checks)


def preview(p,path):
    doc=fitz.open();page=doc.new_page(width=p['width'],height=p['height'])
    page.insert_font(fontname='ArialLocal',fontfile=FONT);page.insert_font(fontname='ArialBoldLocal',fontfile=BOLD)
    def col(s):return tuple(int(s[i:i+2],16)/255 for i in (1,3,5))
    # Match Draw.io stacking: panel frames, edges, then opaque tables and text.
    for kind,_,r,*_rest in p['shapes']:
        if kind=='frame':page.draw_rect(fitz.Rect(r[0],r[1],r[0]+r[2],r[1]+r[3]),color=col('#99b4c5'),fill=col('#fbfdff'),width=1.5)
    for points in p['edges']:
        page.draw_polyline(points,color=col('#68a9c8'),width=1.4)
    for kind,value,r,size,bold,color in p['shapes']:
        x,y,w,h=r
        if kind in ['table','header']:
            page.draw_rect(fitz.Rect(x,y,x+w,y+h),color=col('#1594c2'),fill=col('#fffde8' if kind=='header' else '#ffffff'),width=1.6)
        elif kind=='text':
            # Baseline anchored, no reflow or omitted long identifiers.
            font='ArialBoldLocal' if bold else 'ArialLocal'
            f=fitz.Font(fontfile=BOLD if bold else FONT)
            fs=min(size,(w-7)/max(f.text_length(value,fontsize=1),1))
            page.insert_text((x+3,y+(h+fs*.65)/2),value,fontname=font,fontsize=fs,color=col(color))
    page.get_pixmap(matrix=fitz.Matrix(min(1,2300/p['width']),min(1,2300/p['width']))).save(path)
    doc.close()


def main():
    QA.mkdir(parents=True,exist_ok=True)
    existing={p.name:hashlib.sha256(p.read_bytes()).hexdigest() for p in OUT.glob('*.drawio') if p.name!='2.4.3-luoc-do-bang-du-lieu-gon.drawio'}
    pages=[make_page('243-overview','2.4.3. Tổng quan thiết kế 38 bảng dữ liệu',GROUPS)]
    for i,g in enumerate(GROUPS):pages.append(make_page('243-group-'+str(i), '2.4.3. '+g[1],[g]))
    mx=E.Element('mxfile',host='app.diagrams.net',type='device',version='24.7.17')
    for p in pages:
        d=E.SubElement(mx,'diagram',id=p['key'],name=('Tổng quan · 38 bảng' if p==pages[0] else p['title'].replace('2.4.3. ','')))
        d.append(p['model'])
    target=OUT/'2.4.3-luoc-do-bang-du-lieu-gon.drawio'
    E.indent(mx);E.ElementTree(mx).write(target,encoding='utf-8',xml_declaration=True)
    parsed=E.parse(target)
    for i,(d,p) in enumerate(zip(parsed.getroot(),pages)):
        cells=d.findall('.//mxCell');ids=[c.get('id') for c in cells]
        assert len(ids)==len(set(ids))
        for c in cells:
            assert c.get('parent','0') in ids
            if c.get('edge')=='1':assert c.get('source') in ids and c.get('target') in ids
        expected=list(TABLES) if i==0 else GROUPS[i-1][2].split()
        assert {c.get('schemaTable') for c in cells if c.get('schemaTable')}==set(expected)
        assert sum(c.get('schemaColumn') is not None for c in cells)==sum(len(TABLES[t]['columns']) for t in expected)
        assert len(p['checks'])==sum(len(TABLES[t]['fks']) for t in expected)
        assert len(set((t,fi) for t,fi,_ in p['checks']))==len(p['checks'])
        preview(p,QA/(p['key']+'.png'))
    for name,digest in existing.items():
        assert hashlib.sha256((OUT/name).read_bytes()).hexdigest()==digest, name
    result=dict(file=str(target),pages=len(pages),tables=len(TABLES),columns=sum(len(t['columns']) for t in TABLES.values()),foreign_keys=sum(len(t['fks']) for t in TABLES.values()),old_files_unchanged=len(existing),page_sizes=[(p['key'],p['width'],p['height']) for p in pages])
    (QA/'validation.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf-8')
    print(json.dumps(result,ensure_ascii=False))


if __name__=='__main__':main()

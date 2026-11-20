# -*- coding: utf-8 -*-
"""Congestion-aware native connector routing; does not render diagrams."""
import heapq
from collections import defaultdict

EPS=1e-5


def segments(points):
    return [(a,b) for a,b in zip(points,points[1:]) if abs(a[0]-b[0])+abs(a[1]-b[1])>EPS]


def common_length(a,b,c,d):
    dx,dy=b[0]-a[0],b[1]-a[1];length=(dx*dx+dy*dy)**.5
    if length<EPS:return 0
    if abs(dx*(c[1]-a[1])-dy*(c[0]-a[0]))>EPS*length:return 0
    if abs(dx*(d[1]-a[1])-dy*(d[0]-a[0]))>EPS*length:return 0
    u=((c[0]-a[0])*dx+(c[1]-a[1])*dy)/length
    v=((d[0]-a[0])*dx+(d[1]-a[1])*dy)/length
    return max(0,min(length,max(u,v))-max(0,min(u,v)))


def hits_box(a,b,rect):
    x,y,w,h=rect;low=0;high=1
    for origin,delta,minimum,maximum in [(a[0],b[0]-a[0],x,x+w),(a[1],b[1]-a[1],y,y+h)]:
        if abs(delta)<EPS:
            if not minimum+EPS<origin<maximum-EPS:return False
        else:
            t,u=(minimum-origin)/delta,(maximum-origin)/delta
            low=max(low,min(t,u));high=min(high,max(t,u))
    return high-low>EPS and high>0 and low<1


class Tracks:
    def __init__(self):self.h=defaultdict(list);self.v=defaultdict(list);self.all=[]

    def add(self,points):
        for a,b in segments(points):
            self.all.append((a,b))
            if abs(a[1]-b[1])<EPS:self.h[round(a[1],5)].append((min(a[0],b[0]),max(a[0],b[0])))
            elif abs(a[0]-b[0])<EPS:self.v[round(a[0],5)].append((min(a[1],b[1]),max(a[1],b[1])))

    def penalty(self,a,b):
        horizontal=abs(a[1]-b[1])<EPS
        constant=a[1] if horizontal else a[0]
        left,right=sorted((a[0],b[0]) if horizontal else (a[1],b[1]))
        parallel=self.h if horizontal else self.v;perpendicular=self.v if horizontal else self.h
        for lo,hi in parallel.get(round(constant,5),[]):
            if min(right,hi)-max(left,lo)>EPS:return None
        cost=0
        for lane,spans in parallel.items():
            if abs(lane-constant)<24:
                cost+=sum(max(0,min(right,hi)-max(left,lo))*4 for lo,hi in spans)
        for lane,spans in perpendicular.items():
            if left+EPS<lane<right-EPS:
                cost+=sum(34 for lo,hi in spans if lo+EPS<constant<hi-EPS)
        return cost


def route(start,end,boxes,width,height,tracks):
    xs={start[0],end[0],25,width-25};ys={start[1],end[1],25,height-25}
    for x,y,w,h in boxes:
        xs.update((x-12,x+w+12));ys.update((y-12,y+h+12))
    # Offset lanes are actual routing choices, rather than a visual shift after routing.
    for lane in tracks.v:xs.update((lane-24,lane+24))
    for lane in tracks.h:ys.update((lane-24,lane+24))
    xs=sorted(x for x in xs if 15<=x<=width-15);ys=sorted(y for y in ys if 15<=y<=height-15)
    source=(xs.index(start[0]),ys.index(start[1]),0);goal=(xs.index(end[0]),ys.index(end[1]))
    dist={source:0};previous={};queue=[(0,0,source)];clear_cache={}
    while queue:
        _,cost,state=heapq.heappop(queue)
        if dist.get(state)!=cost:continue
        i,j,direction=state
        if (i,j)==goal:
            points=[]
            while True:
                points.append((xs[state[0]],ys[state[1]]))
                if state==source:break
                state=previous[state]
            simple=[]
            for p in reversed(points):
                if len(simple)>1 and ((abs(simple[-2][0]-simple[-1][0])<EPS and abs(simple[-1][0]-p[0])<EPS) or (abs(simple[-2][1]-simple[-1][1])<EPS and abs(simple[-1][1]-p[1])<EPS)):simple.pop()
                simple.append(p)
            return simple
        for ni,nj,nd in [(i-1,j,1),(i+1,j,1),(i,j-1,2),(i,j+1,2)]:
            if not (0<=ni<len(xs) and 0<=nj<len(ys)):continue
            a=(xs[i],ys[j]);b=(xs[ni],ys[nj]);key=(min(i,ni),min(j,nj),nd)
            if key not in clear_cache:clear_cache[key]=not any(hits_box(a,b,r) for r in boxes)
            if not clear_cache[key]:continue
            penalty=tracks.penalty(a,b)
            if penalty is None:continue
            value=cost+abs(a[0]-b[0])+abs(a[1]-b[1])+(35 if direction and direction!=nd else 0)+penalty
            target=(ni,nj,nd)
            if value<dist.get(target,float('inf')):
                dist[target]=value;previous[target]=state
                heuristic=abs(b[0]-end[0])+abs(b[1]-end[1])
                heapq.heappush(queue,(value+heuristic,value,target))
    raise AssertionError(('No independent connector lane',start,end))


def finish(diagram):
    d=diagram
    print('Routing '+d.key,flush=True)
    # Room for fan-out and outer routes, without moving relative table row coordinates.
    for n in d.nodes:n['rect'][0]+=180;n['rect'][1]+=100
    d.width+=360;d.height+=200
    bodies={n['id']:n for n in d.nodes if n['id'] in d.boxes}
    boxes=[(x-5,y-5,w+10,h+10) for x,y,w,h in (n['rect'] for n in bodies.values())]
    links=[list(v) for v in d.links];groups=defaultdict(list);attributes=set()
    for i,(a,b,label,ex,en,mode) in enumerate(links):
        if '-attr-' in b:
            attributes.add(i)
            x,y,w,h=bodies[a]['rect'];xx,yy,ww,hh=bodies[b]['rect']
            top=yy<y
            links[i][3]=(min(.88,max(.12,(xx+ww/2-x)/w)),0 if top else 1)
            links[i][4]=(.5,1 if top else 0)
            continue
        for side,node,p in [('source',a,ex),('target',b,en)]:
            # Database links use the whole table edge, not a crowded PK row.
            table=node+'-0-row' in d.children
            sidekey=('x',p[0]) if p[0] in (0,1) else ('y',p[1])
            groups[(node,sidekey,table)].append((i,side))
    offsets={}
    for (node,(axis,value),table),ports in groups.items():
        ports.sort(key=lambda item:d.point(links[item[0]][1 if item[1]=='source' else 0],(.5,.5))[1 if axis=='x' else 0])
        for j,(i,side) in enumerate(ports):
            p=list(links[i][3 if side=='source' else 4]);size=bodies[node]['rect'][3 if axis=='x' else 2]
            if table:
                fraction=.5 if len(ports)==1 else .12+.80*j/(len(ports)-1)
                p[1 if axis=='x' else 0]=fraction
            elif len(ports)>1:
                p[1 if axis=='x' else 0]+=(j/(len(ports)-1)-.5)*.72
            links[i][3 if side=='source' else 4]=tuple(p)
            offsets[(i,side)]=(48+(j%4)*24) if table else (20+(j%7)*12)
    tracks=Tracks();completed={}
    for i in sorted(attributes):
        a,b,label,ex,en,mode=links[i];points=[d.point(a,ex),d.point(b,en)]
        assert not any(hits_box(*points,n['rect']) for key,n in bodies.items() if key not in (a,b)),(d.key,a,b,'attribute crosses shape')
        completed[i]=points;tracks.add(points)
    # Short relations first, then the longer cross-group links.
    order=sorted((i for i in range(len(links)) if i not in attributes),key=lambda i:sum(abs(a-b) for a,b in zip(d.point(links[i][0],links[i][3]),d.point(links[i][1],links[i][4]))))
    prepared={}
    for i in order:
        a,b,label,ex,en,mode=links[i];p=d.point(a,ex);q=d.point(b,en)
        def stub(point,port,side,node):
            direction=(-1 if port[0]==0 else 1 if port[0]==1 else 0,-1 if port[1]==0 else 1 if port[1]==1 else 0)
            for length in [offsets.get((i,side),20),18,12]:
                v=(point[0]+direction[0]*length,point[1]+direction[1]*length)
                if not any(hits_box(point,v,(n['rect'][0]-6,n['rect'][1]-6,n['rect'][2]+12,n['rect'][3]+12)) for key,n in bodies.items() if key!=node) and not any(common_length(point,v,c,dd)>.05 for c,dd in tracks.all):return v
            raise AssertionError((d.key,node,'blocked exit'))
        first=stub(p,ex,'source',a);last=stub(q,en,'target',b)
        prepared[i]=(p,q,first,last)
        # Reserve future terminals too: an early path must not occupy a later exit stem.
        tracks.add([p,first]);tracks.add([last,q])
    for i in order:
        p,q,first,last=prepared[i]
        points=[p]+route(first,last,boxes,d.width,d.height,tracks)+[q]
        completed[i]=points;tracks.add(points)
    for i,(a,b,label,ex,en,mode) in enumerate(links):
        d.edge('link-'+str(i),a,b,completed[i][1:-1],exit=ex,entry=en,dashed=mode in ('async','contract'),end_arrow='open' if mode in ('async','contract') else 'block')
        d.edges[-1]['caption']=label
    for n in bodies.values():
        x,y,w,h=n['rect'];parents=[]
        for z in d.nodes:
            if z['id'] not in d.zones:continue
            xx,yy,ww,hh=z['rect']
            if x>=xx and y>=yy+60 and x+w<=xx+ww and y+h<=yy+hh:parents.append((ww*hh,z['id']))
        if parents:d.children[n['id']]=min(parents)[1]
    d.routing_stats=validate(d,bodies)
    return d


def validate(d,bodies=None):
    bodies=bodies or {n['id']:n for n in d.nodes if n['id'] in d.boxes}
    paths=[d.path(e) for e in d.edges];overlaps=[];obstructions=[]
    for i,e in enumerate(d.edges):
        for a,b in segments(paths[i]):
            for key,n in bodies.items():
                # Endpoints may later be bound to native rows within a table.
                source=e['source'];target=e['target']
                if key in (source,target) or source.startswith(key+'-') or target.startswith(key+'-'):continue
                x,y,w,h=n['rect']
                if hits_box(a,b,(x+2,y+2,w-4,h-4)):obstructions.append((i,key))
            for j in range(i):
                for c,v in segments(paths[j]):
                    length=common_length(a,b,c,v)
                    if length>.05:overlaps.append((j,i,round(length,2),a,b,c,v))
    assert not obstructions,(d.key,'crossed shapes',obstructions[:8])
    assert not overlaps,(d.key,'shared segments',overlaps[:8])
    return dict(edges=len(paths),sharedSegments=0,shapeIntersections=0)


def verify_routed_xml(out):
    """Measure exported geometry independently of the routing objects."""
    import json
    from xml.etree import ElementTree as ET
    from database_diagram_shapes import NAMES
    records=[]
    for page in ET.parse(out/'00-thiet-ke-co-so-du-lieu.drawio').getroot().findall('diagram'):
        cells={c.get('id'):c for c in page.findall('.//mxCell')};rects={}
        def rect(key):
            if key in rects:return rects[key]
            cell=cells[key];g=cell.find('mxGeometry')
            x=float(g.get('x',0));y=float(g.get('y',0));parent=cell.get('parent')
            if parent not in (None,'0','1'):
                xx,yy,*_=rect(parent);x+=xx;y+=yy
            rects[key]=(x,y,float(g.get('width',0)),float(g.get('height',0)))
            return rects[key]
        bodies={}
        for key,c in cells.items():
            if c.get('vertex')!='1':continue
            style=c.get('style','')
            if key in NAMES or '-attr-' in key or key.startswith('relation-') or ('container=1;' in style and not key.endswith('-row')):
                bodies[key]=rect(key)
        edges=[];table_ports=defaultdict(list)
        for c in cells.values():
            if c.get('edge')!='1':continue
            style=dict(kv.split('=',1) for kv in c.get('style','').split(';') if '=' in kv)
            assert style.get('jumpStyle')=='arc'
            def point(key,prefix):
                x,y,w,h=rect(key);px=float(style.get(prefix+'X',.5));py=float(style.get(prefix+'Y',.5))
                assert -EPS<=px<=1+EPS and -EPS<=py<=1+EPS,(page.get('id'),key,px,py)
                return x+w*px,y+h*py
            geometry=c.find('mxGeometry')
            points=[point(c.get('source'),'exit')]+[(float(v.get('x')),float(v.get('y'))) for v in geometry.findall('Array/mxPoint')]+[point(c.get('target'),'entry')]
            edges.append((c,segments(points)))
            if c.get('fkTable'):
                for attr,prefix in [('source','exit'),('target','entry')]:
                    px=float(style.get(prefix+'X',.5));py=float(style.get(prefix+'Y',.5))
                    table=c.get(attr)
                    side=('left' if px==0 else 'right') if px in (0,1) else ('top' if py==0 else 'bottom')
                    table_ports[(table,side)].append(py if px in (0,1) else px)
        shared=[];blocked=[]
        for i,(cell,path) in enumerate(edges):
            for a,b in path:
                for key,box in bodies.items():
                    if any(k==key or k.startswith(key+'-') for k in (cell.get('source'),cell.get('target'))):continue
                    x,y,w,h=box
                    if hits_box(a,b,(x+2,y+2,w-4,h-4)):blocked.append((i,key))
            for j,(_,other) in enumerate(edges[:i]):
                if any(common_length(a,b,c,d)>.05 for a,b in path for c,d in other):shared.append((j,i))
        assert not shared,(page.get('id'),'exported shared segments',shared[:8])
        assert not blocked,(page.get('id'),'exported shape crossings',blocked[:8])
        spreads=[]
        for (table,side),positions in sorted(table_ports.items()):
            if len(positions)<3:continue
            positions.sort();span=positions[-1]-positions[0]
            assert span>=.75,(page.get('id'),table,side,'ports still clustered',span)
            size=rect(table)[3 if side in ('left','right') else 2]
            gap=min(b-a for a,b in zip(positions,positions[1:]))*size
            spreads.append(dict(table=table,side=side,connections=len(positions),edgeSpanFraction=round(span,3),minimumPortGapPx=round(gap,2)))
        records.append(dict(id=page.get('id'),edges=len(edges),overlappingEdgePairs=0,shapeIntersections=0,lineJumps='arc',tablePortDistribution=spreads))
    result=dict(pages=records,totalOverlappingEdgePairs=0,totalShapeIntersections=0,geometrySource='exported XML')
    before=out/'routing-before.json'
    if before.exists():result['beforeOverlappingEdgePairs']=json.loads(before.read_text(encoding='utf-8'))['totalOverlappingEdgePairs']
    (out/'routing-validation.json').write_text(json.dumps(result,indent=2),encoding='utf-8')
    return dict(routingPagesChecked=len(records),overlappingEdgePairs=0,exportedShapeIntersections=0,tablePortDistribution='full-edge')

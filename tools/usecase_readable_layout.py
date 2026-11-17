# -*- coding: utf-8 -*-
"""Use Case fan layout and short diagonal connectors, without a routing grid."""
from collections import defaultdict
import heapq,math
from database_routing import hits_box,segments,common_length

def node_map(d):return {n['id']:n for n in d.nodes}
def center(n):
    x,y,w,h=n['rect'];return x+w/2,y+h/2

def move(d,key,cx,cy,w=None,h=None):
    n=node_map(d)[key];ww,hh=w or n['rect'][2],h or n['rect'][3]
    n['rect']=[cx-ww/2,cy-hh/2,ww,hh]

def actor(d,key,cx,cy):
    move(d,key,cx,cy+5,80,90)
    move(d,key+'-label',cx,cy+112,230,72)

def apply_layout(d):
    if d.overview:
        d.width=4500;d.height=3740
        node_map(d)['system']['rect']=[430,250,3520,3310]
        positions={
          'register':(750,400),'login':(940,660),'browse':(1030,920),'cart':(970,1180),'recommend':(780,1440),
          'profile':(760,1830),'address':(950,2080),'wish':(1040,2330),'buy':(1010,2580),'track':(900,2890),'logout':(740,3310),
          'mail-request':(1950,400),'google-login':(1570,660),'detail':(1650,950),'personal':(1530,1440),
          'cancel':(1540,2850),'return':(1540,3080),'review':(1540,3310),
          'checkout-guard':(1760,2400),'online':(2170,2860),'coupon':(2200,2600),
          'images':(3490,550),'stock-guard':(2090,850),'transition':(1980,1270),'return-guard':(2050,1480),
          'csv':(2330,2110),'payment-result':(3050,3200),'compute':(3310,2760),
          'products':(3070,430),'refs':(2850,640),'stock':(2730,850),'coupons':(2650,1060),
          'orders':(2610,1270),'returns':(2660,1480),'users':(2760,1690),'reviews':(2900,1900),
          'reports':(3080,2110),'notifications':(3220,2320),'metrics':(3310,2540)}
        assert set(positions)==set(d.goals)
        for k,(cx,cy) in positions.items():move(d,k,cx,cy,410,108)
        for k,(cx,cy) in {'guest':(180,950),'customer':(180,2500),'admin':(4220,1490),'google':(1570,65),'email':(2220,65),'cloud':(3490,65),'zalopay':(4220,3130)}.items():actor(d,k,cx,cy)
    else:
        original={k:list(node_map(d)[k]['rect']) for k in d.goals}
        d.width=3500
        core=[k for k,v in original.items() if v[0]<1000]
        lo=min(original[k][1] for k in core);hi=max(original[k][1] for k in core)
        mid=(lo+hi)/2;half=max(1,(hi-lo)/2)
        for k,(x,y,w,h) in original.items():
            row=(y-165)/250
            cy=240+row*290
            if x<1000:
                norm=min(1,abs(y-mid)/half)
                cx=750+300*math.sqrt(max(0,1-norm*norm))
            elif x<1800:cx=1770
            else:cx=2600
            move(d,k,cx,cy,470,110)
        # The principal actor is opposite the centre of its own goals, so its
        # associations form a readable fan rather than a bundle of parallel lanes.
        people=[k for k in d.actors if k not in ('google','email','cloud','zalopay')]
        desired={}
        for key in people:
            goals=[r['target'] for r in d.relations if r['kind']=='association' and r['source']==key and r['target'] in core]
            if goals:desired[key]=sum(center(node_map(d)[k])[1] for k in goals)/len(goals)
        if len(people)==2 and set(people)=={'customer','admin'}:
            mean=sum(desired.values())/max(1,len(desired));desired={'customer':mean-170,'admin':mean+220}
        for key in people:
            if key not in desired:
                desired[key]=min(max(center(node_map(d)[k])[1],desired.get('guest',650)+520),max(center(node_map(d)[g])[1] for g in d.goals)+20)
            actor(d,key,155,desired[key])
        for key in d.actors:
            if key not in people:
                related=[r['target'] for r in d.relations if r['source']==key and r['kind']=='association']
                cy=sum(center(node_map(d)[k])[1] for k in related)/len(related)
                actor(d,key,3340,cy)
        max_bottom=max(n['rect'][1]+n['rect'][3] for n in d.nodes if n['id']!='system')
        d.height=max_bottom+230
        node_map(d)['system']['rect']=[360,100,2780,d.height-180]
    # Make all labels naturally follow the regrouped editable ellipse objects.
    d.children={k:'system' for k in d.goals}

def shape_hit(a,b,n,pad=0):
    x,y,w,h=n['rect']
    if n['kind']!='ellipse':return hits_box(a,b,(x-pad,y-pad,w+2*pad,h+2*pad))
    rx,ry=w/2+pad,h/2+pad;cx,cy=x+w/2,y+h/2
    ax,ay=(a[0]-cx)/rx,(a[1]-cy)/ry;dx,dy=(b[0]-a[0])/rx,(b[1]-a[1])/ry
    length=dx*dx+dy*dy
    if length<1e-12:return ax*ax+ay*ay<1-1e-6
    t=max(0,min(1,-(ax*dx+ay*dy)/length))
    return (ax+t*dx)**2+(ay+t*dy)**2<1-1e-6

def port(n,toward):
    x,y,w,h=n['rect'];cx,cy=center(n)
    if n['kind']=='actor':return (.5,35/h)
    dx,dy=toward[0]-cx,toward[1]-cy
    if n['kind']=='ellipse':
        scale=1/math.sqrt((dx/(w/2))**2+(dy/(h/2))**2)
        return max(0,min(1,.5+scale*dx/w)),max(0,min(1,.5+scale*dy/h))
    scale=min(w/2/abs(dx) if dx else float('inf'),h/2/abs(dy) if dy else float('inf'))
    return .5+scale*dx/w,.5+scale*dy/h

def cut(d,a,b,waypoints):
    nodes=node_map(d);start=center(nodes[a]);end=center(nodes[b]);raw=[start]+list(waypoints)+[end]
    ex=port(nodes[a],raw[1]);en=port(nodes[b],raw[-2])
    return ex,en,[d.point(a,ex)]+list(waypoints)+[d.point(b,en)]

def valid_path(path,obstacles,existing):
    for a,b in segments(path):
        if any(shape_hit(a,b,n,3) for n in obstacles):return False
        if any(common_length(a,b,c,v)>.05 for c,v in existing):return False
    return True

def short_route(d,a,b,existing):
    nodes=node_map(d);obstacles=[n for k,n in nodes.items() if k in d.boxes and k not in (a,b)]
    ex,en,path=cut(d,a,b,[])
    if valid_path(path,obstacles,existing):return ex,en,path
    start,end=center(nodes[a]),center(nodes[b])
    # A visibility graph permits diagonal links. Corners are only candidate
    # turning points, never fixed corridors or a Manhattan routing grid.
    candidates=[]
    for n in obstacles:
        x,y,w,h=n['rect'];pad=22
        candidates.extend([(x-pad,y-pad),(x+w+pad,y-pad),(x-pad,y+h+pad),(x+w+pad,y+h+pad)])
    candidates.extend([((start[0]+end[0])/2,start[1]-120),((start[0]+end[0])/2,start[1]+120),((start[0]+end[0])/2,end[1]-120),((start[0]+end[0])/2,end[1]+120)])
    candidates=[p for p in dict.fromkeys(candidates) if 20<p[0]<d.width-20 and 20<p[1]<d.height-20 and not any(shape_hit(p,p,n,6) for n in obstacles)]
    # First consider one bend; this is the intended exception to a straight edge.
    best=[]
    for p in candidates:
        xx,yy,line=cut(d,a,b,[p])
        if valid_path(line,obstacles,existing):
            length=sum(math.dist(c,v) for c,v in segments(line));best.append((length,xx,yy,line))
    if best:
        _,ex,en,path=min(best,key=lambda v:v[0]);return ex,en,path
    points=[start,end]+candidates;clear={}
    def segment_clear(i,j):
        k=tuple(sorted((i,j)))
        if k not in clear:
            # Initial and final centres are clipped to their ellipse at export.
            clear[k]=valid_path([points[i],points[j]],obstacles,existing)
        return clear[k]
    queue=[(0,0,0)];dist={(0,0):0};previous={};target=None
    while queue:
        cost,i,bends=heapq.heappop(queue)
        if cost>dist.get((i,bends),float('inf'))+.01:continue
        if i==1:target=(i,bends);break
        if bends>=4:continue
        for j in range(1,len(points)):
            if j==i or not segment_clear(i,j):continue
            new_bends=bends+(j!=1)
            if new_bends>3:continue
            value=cost+math.dist(points[i],points[j])+(1600 if j!=1 else 0)
            key=(j,new_bends)
            if value<dist.get(key,float('inf')):
                dist[key]=value;previous[key]=(i,bends);heapq.heappush(queue,(value,j,new_bends))
    assert target,(d.key,a,b,'cannot find a short diagonal link')
    route=[]
    while target!=(0,0):route.append(points[target[0]]);target=previous[target]
    route.reverse();ex,en,path=cut(d,a,b,route[:-1])
    assert valid_path(path,obstacles,existing),(d.key,a,b,'clipped path')
    return ex,en,path

def finish(d):
    print('Fan layout '+d.key,flush=True)
    apply_layout(d);d.edges=[];existing=[]
    order=sorted(range(len(d.relations)),key=lambda i:(d.relations[i]['kind']!='generalization',d.relations[i]['kind']!='association',math.dist(center(node_map(d)[d.relations[i]['source']]),center(node_map(d)[d.relations[i]['target']]))))
    prepared={}
    for i in order:
        r=d.relations[i];a,b=r['source'],r['target']
        if a in d.actors and b in d.actors:
            # Keep the actor inheritance at the outside edge, clear of actor names.
            aa,bb=node_map(d)[a],node_map(d)[b]
            px=max(25,min(aa['rect'][0],bb['rect'][0])-130)
            ex,en=(0,.4),(0,.4);sp,ep=d.point(a,ex),d.point(b,en)
            path=[sp,(px,sp[1]),(px,ep[1]),ep]
        else:ex,en,path=short_route(d,a,b,existing)
        prepared[i]=(ex,en,path);existing.extend(segments(path))
    for i,(r,link) in enumerate(zip(d.relations,d.links)):
        ex,en,path=prepared[i]
        d.edge('link-'+str(i),r['source'],r['target'],path[1:-1],exit=ex,entry=en,dashed=r['kind'] in ('include','extend'),end_arrow='none' if r['kind']=='association' else 'block' if r['kind']=='generalization' else 'open')
        d.edges[-1]['caption']=link[2];d.edges[-1]['relationship']=r
    validate(d)
    d.routing_stats={'edges':len(d.edges),'straightEdges':sum(not e['points'] for e in d.edges),'oneBendEdges':sum(len(e['points'])==1 for e in d.edges),'twoBendEdges':sum(len(e['points'])==2 for e in d.edges),'maximumBends':max(len(e['points']) for e in d.edges)}
    return d

def validate(d):
    paths=[]
    for edge in d.edges:
        line=segments(d.path(edge))
        for n in d.nodes:
            if n['id'] not in d.boxes or n['id'] in (edge['source'],edge['target']):continue
            assert not any(shape_hit(a,b,n,-1) for a,b in line),(d.key,edge['id'],n['id'],'crossed shape')
        for key,previous in paths:
            assert not any(common_length(a,b,c,v)>.05 for a,b in line for c,v in previous),(d.key,edge['id'],key,'shared line')
        paths.append((edge['id'],line))

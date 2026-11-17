# -*- coding: utf-8 -*-
"""Restyle all architecture pages, preserving the approved overview and semantics."""
from pathlib import Path
from xml.etree import ElementTree as E
from zipfile import ZipFile,ZIP_DEFLATED
import hashlib,json,math,textwrap
import build_architecture_drawio as old
import redesign_architecture_overview as v
from database_routing import hits_box,common_length

OUT=v.OUT;QA=v.ROOT/'backups/architecture-package-20261113'
SYMBOLS={
 'person':'<circle cx="64" cy="31" r="20"/><path d="M24 112V92a40 40 0 0180 0v20z"/>',
 'catalog':'<rect x="14" y="8" width="100" height="112" rx="7" fill="none" stroke="currentColor" stroke-width="6"/><path d="M34 32h60M34 54h60M34 76h40M34 98h52" fill="none" stroke="currentColor" stroke-width="6"/>',
 'cart':'<path d="M7 15h16l17 65h60l18-47H29M43 94h57" fill="none" stroke="currentColor" stroke-width="7"/><circle cx="48" cy="110" r="9"/><circle cx="96" cy="110" r="9"/>',
 'heart':'<path d="M64 113 15 66C-13 32 32-1 64 33 96-1 141 32 113 66z"/>',
 'inventory':'<path d="m12 35 52-25 52 25v59l-52 25-52-25zm0 0 52 25 52-25M64 60v59M38 23l52 25" fill="none" stroke="currentColor" stroke-width="6"/>',
 'tag':'<path d="M9 12h55l55 55-53 53L9 65z" fill="none" stroke="currentColor" stroke-width="6"/><circle cx="35" cy="37" r="8"/><path d="m55 79 24-24" stroke="currentColor" stroke-width="6"/>',
 'order':'<path d="M26 9h76v109l-13-8-13 8-13-8-13 8-12-8-12 8z" fill="none" stroke="currentColor" stroke-width="6"/><path d="M42 35h44M42 57h44M42 79h28" stroke="currentColor" stroke-width="6"/>',
 'payment':'<rect x="8" y="23" width="112" height="82" rx="9" fill="none" stroke="currentColor" stroke-width="6"/><path d="M10 47h108M25 83h27" stroke="currentColor" stroke-width="9"/>',
 'star':'<path d="m64 8 17 34 38 6-28 27 7 39-34-18-34 18 7-39L9 48l38-6z"/>',
 'recommend':'<path d="m65 7 14 35 36 14-36 14-14 36-14-36-36-14 36-14zM103 90l5 13 13 5-13 5-5 13-5-13-13-5 13-5z"/>',
 'bell':'<path d="M18 91h92l-13-18V44a33 33 0 00-66 0v29z" fill="none" stroke="currentColor" stroke-width="6"/><path d="M50 104a14 14 0 0028 0" fill="none" stroke="currentColor" stroke-width="7"/>',
 'chart':'<path d="M14 9v104h105M32 91V67h17v24M64 91V43h17v48M96 91V20h17v71" fill="none" stroke="currentColor" stroke-width="6"/>',
 'shield':'<path d="m64 7 44 17v35c0 29-21 49-44 63-23-14-44-34-44-63V24z" fill="none" stroke="currentColor" stroke-width="6"/><path d="m41 61 16 16 33-35" fill="none" stroke="currentColor" stroke-width="7"/>',
 'key':'<circle cx="39" cy="40" r="27" fill="none" stroke="currentColor" stroke-width="7"/><path d="m60 61 53 53m-17-17 14-14M80 81l14-14" fill="none" stroke="currentColor" stroke-width="9"/>',
 'exchange':'<circle cx="64" cy="64" r="18"/><circle cx="15" cy="18" r="10"/><circle cx="111" cy="18" r="10"/><circle cx="15" cy="110" r="10"/><circle cx="111" cy="110" r="10"/><path d="m24 27 27 27m27 0 26-27M25 101l26-27m27 0 26 27" stroke="currentColor" stroke-width="7"/>',
 'queue':'<rect x="6" y="33" width="116" height="61" rx="4" fill="none" stroke="currentColor" stroke-width="6"/><path d="M33 35v57M64 35v57M95 35v57" stroke="currentColor" stroke-width="5"/>',
 'check':'<circle cx="64" cy="64" r="53" fill="none" stroke="currentColor" stroke-width="6"/><path d="m32 64 22 22 43-46" fill="none" stroke="currentColor" stroke-width="8"/>',
 'error':'<circle cx="64" cy="64" r="53" fill="none" stroke="currentColor" stroke-width="6"/><path d="m44 44 40 40m0-40L44 84" stroke="currentColor" stroke-width="8"/>',
 'retry':'<path d="M109 47A48 48 0 0021 27L10 47m0-31v31h31M19 81a48 48 0 0088 20l11-20m0 31V81H87" fill="none" stroke="currentColor" stroke-width="7"/>',
 'token':'<rect x="9" y="22" width="110" height="84" rx="10" fill="none" stroke="currentColor" stroke-width="6"/><circle cx="39" cy="51" r="13"/><path d="M20 89a20 20 0 0138 0M76 45h26M76 64h26M76 83h18" fill="none" stroke="currentColor" stroke-width="6"/>',
 'route':'<path d="M64 9v35M64 44 18 72v39M64 44l46 28v39M4 97l14 17 14-17M96 97l14 17 14-17" fill="none" stroke="currentColor" stroke-width="7"/>',
 'api':'<path d="M40 30 9 64l31 34M88 30l31 34-31 34M77 16 51 112" fill="none" stroke="currentColor" stroke-width="8"/>',
}
for key,shape in SYMBOLS.items():v.CUSTOM[key]='<g fill="#475569" color="#475569">'+shape+'</g>'

def norm(node):
 node=E.fromstring(E.tostring(node))
 for n in node.iter():n.text=None;n.tail=None
 return E.tostring(node)

def symbol(key,title):
 if key in ('google',):return 'google'
 if key in ('smtp',):return 'brevo'
 if key in ('db','users','sessions'):return 'postgresql'
 if key in ('exchange','dlx'):return 'exchange'
 if key.startswith('q-') or key in ('queue','dlq'):return 'queue'
 if key.startswith('c-') or key in ('listener',):return 'workers'
 if key.startswith('r-'):return 'api'
 mapping={'auth':'shield','user':'person','catalog':'catalog','cart':'cart','wishlist':'heart','inventory':'inventory','stock':'inventory','promotion':'tag','order':'order','orders':'order','payment':'payment','review':'star','recommendation':'recommend','rec':'recommend','notification':'bell','admin':'chart','shared':'modules','client':'browser','security':'shield','controller':'api','service':'modules','repo':'postgresql','response':'api','tx':'postgresql','publish':'rabbitmq','effect':'modules','rollback':'error','lost':'error','retry':'retry','ack':'check','login':'person','verify':'shield','tokens':'token','accept':'browser','refresh':'retry','rotate':'retry','logout':'key','deny':'error','revoke':'key','entry':'shield','jwt':'token','state':'person','route':'route','owner':'key','public':'catalog','allow':'check'}
 return mapping.get(key,'modules')

def route(specs):
 nm={n['key']:n for n in v.nodes};nm.update({f['key']:{'box':f['box']} for f in v.frames})
 obstacles=[n for n in v.nodes];used=[];captions=[]
 def center(key):
  x,y,w,h=nm[key]['box'];return x+w/2,y+h/2
 def port(key,p,offset=0):
  x,y,w,h=nm[key]['box'];cx,cy=center(key);dx,dy=p[0]-cx,p[1]-cy;length=math.hypot(dx,dy)
  if length:cx-=dy/length*offset;cy+=dx/length*offset
  dx,dy=p[0]-cx,p[1]-cy
  k=min((x+w-cx)/dx if dx>0 else (x-cx)/dx if dx<0 else 1e9,(y+h-cy)/dy if dy>0 else (y-cy)/dy if dy<0 else 1e9)
  return max(0,min(1,(cx+k*dx-x)/w)),max(0,min(1,(cy+k*dy-y)/h))
 def point(key,anchor):
  x,y,w,h=nm[key]['box'];return x+anchor[0]*w,y+anchor[1]*h
 def clip(a,b,middle,offset=0):
  ex=port(a,middle[0] if middle else center(b),offset);en=port(b,middle[-1] if middle else center(a),-offset)
  return ex,en,[point(a,ex)]+middle+[point(b,en)]
 def clear(path,a,b):
  return not any(hits_box(p,q,n['box']) for p,q in zip(path,path[1:]) for n in obstacles if n['key'] not in (a,b)) and not any(common_length(p,q,c,d)>.1 for p,q in zip(path,path[1:]) for c,d in used)
 candidates=[]
 for n in obstacles:
  x,y,w,h=n['box']
  candidates.extend([(x-45,y-45),(x+w+45,y-45),(x-45,y+h+45),(x+w+45,y+h+45)])
 candidates=[p for p in candidates if 15<p[0]<v.W-15 and 15<p[1]<v.H-60 and not any(hits_box(p,p,n['box']) for n in obstacles)]
 pairs={(a,b) for a,b,*_ in specs}
 for index,(a,b,label,_ex,_en,mode) in enumerate(specs):
  if a==b:
   x,y,w,h=nm[a]['box'];ex,en=(1,.25),(1,.75);path=[point(a,ex),(x+w+60,y+h*.25),(x+w+60,y+h*.75),point(b,en)]
   assert clear(path,a,b),(a,'self loop')
  else:
   offset=18 if (b,a) in pairs else 0;ex,en,path=clip(a,b,[],offset)
   if not clear(path,a,b):
    solutions=[]
    for p in candidates:
     xx,yy,line=clip(a,b,[p],offset)
     if clear(line,a,b):solutions.append((sum(math.dist(p,q) for p,q in zip(line,line[1:])),xx,yy,line))
    if not solutions:
     for p in candidates:
      for q in candidates:
       if p==q:continue
       xx,yy,line=clip(a,b,[p,q],offset)
       if clear(line,a,b):solutions.append((sum(math.dist(c,d) for c,d in zip(line,line[1:])),xx,yy,line))
    assert solutions,(a,b,'route')
    _,ex,en,path=min(solutions,key=lambda q:q[0])
  used.extend(zip(path,path[1:]));lw=max(140,min(410,len(label)*10+24));lines=textwrap.wrap(label,width=max(12,int(lw/10))) or [''];lh=29*len(lines);options=[]
  boxes=[n['box'] for n in obstacles]+captions+[(f['box'][0]+12,f['box'][1]+8,f['box'][2]-24,37) for f in v.frames]
  for p,q in zip(path,path[1:]):
   dx,dy=q[0]-p[0],q[1]-p[1];mag=math.hypot(dx,dy)
   for frac in [.5,.33,.67,.2,.8]:
    for sign in [-1,1]:
     for distance in [32,60,90,125,180,240,320]:
      cx=p[0]+dx*frac-sign*dy/mag*distance;cy=p[1]+dy*frac+sign*dx/mag*distance;box=(cx-lw/2,cy-lh/2,lw,lh)
      def overlap(r):
       x,y,w,h=r;xx,yy,ww,hh=box;return not (x+w+8<xx or xx+ww+8<x or y+h+8<yy or yy+hh+8<y)
      if min(box[:2])<10 or box[0]+lw>v.W-10 or box[1]+lh>v.H-20 or any(overlap(r) for r in boxes):continue
      cross=sum(hits_box(c,d,box) for c,d in used)
      options.append((cross*3000+distance+abs(frac-.5)*100,box))
  assert options,(a,b,'caption');box=min(options,key=lambda q:q[0])[1];captions.append(box)
  v.edge('link-'+str(index),a,b,path[1:-1],'\n'.join(lines),box,ex,en,mode in ('async','contract'))
  v.edges[-1]['mode']=mode

def convert(d):
 v.nodes=[];v.edges=[];v.frames=[];v.texts=[];v.GROUPS={}
 sx,sy=1.35,1.55;v.W=round(d.width*sx+100);v.H=round(d.height*sy+120)
 lookup={n['id']:n for n in d.nodes}
 for z in d.nodes:
  if z['id'] in d.zones:
   x,y,w,h=z['rect'];v.frame(z['id'],z['label'],x*sx,y*sy,w*sx,h*sy)
 for n in d.nodes:
  if n['id'] not in d.boxes:continue
  key=n['id'];x,y,w,h=n['rect'];x,y,w,h=x*sx,y*sy,w*sx,h*sy
  title=lookup[key+'-title']['label'];detail=lookup[key+'-detail']['label']
  if key=='client' and w>600:x+=w/2-230;w=460
  title='\n'.join(textwrap.wrap(title,width=max(19,int(w/13))))
  detail='\n'.join(line for part in detail.split('\n') for line in (textwrap.wrap(part,width=max(25,int(w/9.3))) or ['']))
  logo=symbol(key,title);v.node(key,logo,title,detail,x,y,w,h,64,64)
  item=v.nodes[-1];th=33*len(title.split('\n'));dh=max(48,25*len(detail.split('\n')));item['box']=(x,y,w,64+15+th+dh+10)
  containing=[]
  for f in v.frames:
   fx,fy,fw,fh=f['box'];xx,yy,ww,hh=item['box']
   if fx<=xx and fy+45<=yy and xx+ww<=fx+fw and yy+hh<=fy+fh:containing.append((fw*fh,f['key']))
  if containing:v.GROUPS[key]=min(containing)[1]
 if d.key=='234a-rabbit-topology':
  # Keep database writes as a visible fan to the right of consumers, rather
  # than routing three long lines down the queue/consumer boundary.
  v.W,v.H=3500,1950
  positions={'auth':(70,160,450),'order':(70,565,450),'review':(70,970,450),'stock':(70,1375,450),'exchange':(730,760,380),'db':(2860,970,500),'smtp':(2860,160,500)}
  for i,key in enumerate(['email','notification','admin','rec']):
   positions['q-'+key]=(1470,160+405*i,480);positions['c-'+key]=(2180,160+405*i,470)
  v.frames=[]
  v.frame('publishers','Spring Boot · phát sự kiện',30,30,540,1745)
  v.frame('broker','RabbitMQ · exchange và hàng đợi',650,30,1360,1745)
  v.frame('listeners','Spring Boot · xử lý sự kiện',2110,30,610,1745)
  v.GROUPS={}
  for n in v.nodes:
   px,py,pw=positions[n['key']];hh=n['box'][3];n['box']=(px,py,pw,hh)
   if n['key'] in ['auth','order','review','stock']:v.GROUPS[n['key']]='publishers'
   elif n['key']=='exchange' or n['key'].startswith('q-'):v.GROUPS[n['key']]='broker'
   elif n['key'].startswith('c-'):v.GROUPS[n['key']]='listeners'
 # REST boundary is an endpoint; other pages refer only to real symbols.
 route(d.links)
 if any(e['mode']=='contract' for e in v.edges):note='Nét đứt: hợp đồng liên module; không đồng nghĩa xử lý bất đồng bộ.'
 elif any(e['mode']=='async' for e in v.edges):note='Nét liền: xử lý trực tiếp · Nét đứt: trao đổi thông điệp bất đồng bộ.'
 else:note='Các đường nối thể hiện hướng yêu cầu và kết quả; nhãn ghi rõ điều kiện xử lý.'
 v.text('legend',note,60,v.H-65,v.W-120,40,19,color='#64748b')
 return v.build_xml()

def validate(page):
 cells=page.findall('mxGraphModel/root/mxCell');byid={c.get('id'):c for c in cells};assert len(byid)==len(cells)
 for c in cells:
  for attr in ('parent','source','target'):
   if c.get(attr):assert c.get(attr) in byid
  if 'image=' in c.get('style',''):assert 'image=data:image/svg+xml,' in c.get('style')
 for f in v.frames:assert 'dashed=1' not in byid[f['key']].get('style')
 # Connector paths must not cross another component's full text/icon area.
 nm={n['key']:n for n in v.nodes};nm.update({f['key']:{'box':f['box']} for f in v.frames})
 paths=[]
 for e in v.edges:
  def point(key,a):
   x,y,w,h=nm[key]['box'];return x+a[0]*w,y+a[1]*h
  path=[point(e['source'],e['ex'])]+e['points']+[point(e['target'],e['en'])]
  assert not any(hits_box(a,b,n['box']) for a,b in zip(path,path[1:]) for n in v.nodes if n['key'] not in (e['source'],e['target']))
  assert not any(common_length(a,b,c,d)>.1 for a,b in zip(path,path[1:]) for prior in paths for c,d in zip(prior,prior[1:]))
  paths.append(path)
 return {'id':page.get('id'),'name':page.get('name'),'source':page.get('id')+'.drawio','symbols':len(v.nodes),'edges':len(v.edges),'straightEdges':sum(not e['points'] for e in v.edges),'maxBends':max([len(e['points']) for e in v.edges] or [0]),'solidBoundaries':len(v.frames),'xml':'PASS','nonIncidentShapeIntersections':0,'overlappingEdgeSegments':0}

def main():
 QA.mkdir(parents=True,exist_ok=True);archive=QA/'before-package.zip'
 if not archive.exists():
  with ZipFile(archive,'w',ZIP_DEFLATED) as z:
   for p in OUT.glob('*.drawio'):z.write(p,p.name)
 protected=[p for p in (v.ROOT/'docs/diagrams').rglob('*.drawio') if p.parent!=OUT]
 hashes={str(p):hashlib.sha256(p.read_bytes()).hexdigest() for p in protected}
 master=E.parse(OUT/'00-kien-truc-he-thong.drawio');approved=E.fromstring(E.tostring(master.find('diagram')));assert approved.get('id')=='231-overall'
 old.Architecture.finish=lambda self:self
 builders=[old.module_map,old.module_links,old.rest_api,old.rabbit_topology,old.rabbit_delivery,old.authentication,old.authorization]
 prepared=[];records=[]
 for builder in builders:
  d=builder();print('Restyle '+d.key,flush=True);model=convert(d);page=E.Element('diagram',id=d.key,name=d.name);page.append(model)
  rec=validate(page);records.append(rec);prepared.append(page)
  # Independent internal image checks; these are not published report exports.
  v.QA=QA;v.preview();(QA/'overview-preview.svg').replace(QA/(d.key+'.svg'));(QA/'overview-preview.png').replace(QA/(d.key+'.png'))
 root=E.Element('mxfile',host='app.diagrams.net',type='device');root.append(approved)
 for page in prepared:root.append(page)
 for page in prepared:
  single=E.Element('mxfile',host='app.diagrams.net',type='device');single.append(E.fromstring(E.tostring(page)));E.indent(single,space='  ');E.ElementTree(single).write(OUT/(page.get('id')+'.drawio'),encoding='utf-8',xml_declaration=True)
 E.indent(root,space='  ');E.ElementTree(root).write(OUT/'00-kien-truc-he-thong.drawio',encoding='utf-8',xml_declaration=True)
 actual=E.parse(OUT/'00-kien-truc-he-thong.drawio');assert len(actual.findall('diagram'))==8;assert norm(actual.find('diagram'))==norm(approved)
 for page in actual.findall('diagram'):assert norm(page)==norm(E.parse(OUT/(page.get('id')+'.drawio')).find('diagram'))
 assert hashes=={str(p):hashlib.sha256(p.read_bytes()).hexdigest() for p in protected}
 report={'pages':8,'approvedOverviewPreserved':True,'protectedDrawioFilesUnchanged':len(protected),'records':records,'masterStandaloneMatch':'PASS'}
 (OUT/'validation-logo-20261113.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf8')
 (QA/'validation.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf8')
 print(json.dumps(report,ensure_ascii=False))

if __name__=='__main__':main()

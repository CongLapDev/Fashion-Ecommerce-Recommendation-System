# -*- coding: utf-8 -*-
"""Redesign only architecture overview; embedded logos, editable native labels/edges."""
from pathlib import Path
from xml.etree import ElementTree as E
from urllib.parse import quote
import base64, hashlib, json, shutil, math

ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'docs/diagrams/architecture-20261109'
QA=ROOT/'backups/architecture-logo-20261113'
ASSETS=OUT/'assets'
W,H=1900,1280
SV='http://www.w3.org/2000/svg'
CUSTOM={
 'users':'<circle cx="64" cy="30" r="17"/><circle cx="24" cy="45" r="12"/><circle cx="104" cy="45" r="12"/><path d="M35 108V88a29 29 0 0158 0v20zM3 101V84a21 21 0 0128-20l-5 15v22zM102 101V79l-5-15a21 21 0 0128 20v17z"/>',
 'browser':'<rect x="8" y="17" width="112" height="90" rx="9" fill="white" stroke="#334155" stroke-width="5"/><path d="M10 40h108" stroke="#334155" stroke-width="4"/><circle cx="21" cy="29" r="3"/><circle cx="33" cy="29" r="3"/><circle cx="45" cy="29" r="3"/>',
 'modules':'<rect x="10" y="10" width="43" height="43" rx="7"/><rect x="75" y="10" width="43" height="43" rx="7"/><rect x="10" y="75" width="43" height="43" rx="7"/><rect x="75" y="75" width="43" height="43" rx="7"/><path d="M54 31h20M31 54v20M96 54v20M54 96h20" stroke="#475569" stroke-width="5"/>',
 'workers':'<rect x="12" y="16" width="104" height="27" rx="5" fill="white" stroke="#475569" stroke-width="5"/><rect x="12" y="54" width="104" height="27" rx="5" fill="white" stroke="#475569" stroke-width="5"/><circle cx="99" cy="29" r="5" fill="#16a34a"/><circle cx="99" cy="67" r="5" fill="#16a34a"/><path d="M64 86v25m-22-10 22 13 22-13" fill="none" stroke="#475569" stroke-width="5"/>',
}

def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def svg_bytes(key):
 if key in CUSTOM:return ('<svg xmlns="'+SV+'" viewBox="0 0 128 128" fill="#475569">'+CUSTOM[key]+'</svg>').encode()
 data=(ASSETS/(key+'.svg')).read_bytes()
 if key in ('cloudinary','brevo'):
  s=data.decode();s=s.replace('<path ', '<path fill="'+('#3448C5' if key=='cloudinary' else '#0B996E')+'" ',1);data=s.encode()
 return data

nodes=[];edges=[];texts=[];frames=[]
def text(key,value,x,y,w,h,size=20,bold=False,color='#334155',align='center'):
 texts.append(dict(key=key,value=value,box=(x,y,w,h),size=size,bold=bold,color=color,align=align))
def frame(key,label,x,y,w,h):
 frames.append(dict(key=key,label=label,box=(x,y,w,h)))
def node(key,logo,title,detail,x,y,w=300,h=160,iw=74,ih=74):
 nodes.append(dict(key=key,logo=logo,title=title,detail=detail,box=(x,y,w,max(h,ih+103) if title else h),iw=iw,ih=ih))
def edge(key,source,target,pts,label,labelbox,ex=(1,.5),en=(0,.5),async_=False,double=False):
 edges.append(dict(key=key,source=source,target=target,points=pts,label=label,labelbox=labelbox,ex=ex,en=en,async_=async_,double=double))

def design():
 global W,H
 W,H=2350,1900
 frame('presentation','GIAO DIỆN VÀ NGƯỜI SỬ DỤNG',100,70,1080,300)
 frame('application','ỨNG DỤNG SPRING BOOT\nMỘT TIẾN TRÌNH',550,435,1200,1010)
 frame('external','DỊCH VỤ BÊN NGOÀI',1840,70,450,1390)
 frame('data','DỮ LIỆU VÀ THÔNG ĐIỆP',150,1510,1600,330)
 node('people','users','Người sử dụng','Guest · Customer · Admin',150,135)
 node('web','browser','Ứng dụng web','React · TypeScript',700,125,300,200,126,102)
 node('react-mark','react','','',811,161,76,50,55,46)
 node('api','spring','REST API','Spring MVC · Spring Security',800,525,300,180,82,82)
 node('modules','modules','Module nghiệp vụ','Bán hàng · tài khoản · gợi ý',650,855,370,175,70,70)
 node('workers','workers','Bộ xử lý sự kiện','Email · thông báo · hành vi',1240,1170,310,175,70,70)
 node('pg','postgresql','PostgreSQL','Dữ liệu nghiệp vụ · refresh token',190,1600,340,190,86,86)
 node('redis','redis','Redis','Bộ đệm gợi ý · phiên · khóa',730,1600,340,190,93,86)
 node('rabbit','rabbitmq','RabbitMQ','Exchange · queue · sự kiện',1270,1600,340,190,80,80)
 node('google','google','Google Identity','Đăng nhập · xác minh danh tính',1910,140,300,180,64,64)
 node('cloud','cloudinary','Cloudinary / CDN','Lưu trữ · phân phối hình ảnh',1910,500,300,180,82,72)
 node('zp','zalopay','ZaloPay','Khởi tạo · tra soát thanh toán',1910,860,300,180,153,60)
 node('mail','brevo','Brevo','Gửi thư điện tử qua SMTP',1910,1220,300,180,68,68)
 specs=[('people-web','people','web','Sử dụng website',False),('web-api','web','api','HTTPS · JSON',False),('web-google','web','google','Đăng nhập Google',False),('web-cloud','web','cloud','Tải ảnh công khai',False),('api-modules','api','modules','Gọi nghiệp vụ',False),('api-google','api','google','Xác minh định danh',False),('modules-pg','modules','pg','JPA / SQL',False),('modules-redis','modules','redis','Bộ đệm / khóa',False),('modules-rabbit','modules','rabbit','Phát sau commit',True),('rabbit-workers','rabbit','workers','Nhận sự kiện · AMQP',True),('workers-pg','workers','pg','Lưu thông báo',False),('workers-redis','workers','redis','Cập nhật dữ liệu phiên',False),('modules-cloud','modules','cloud','Quản lý hình ảnh',False),('modules-zp','modules','zp','Khởi tạo / tra soát',False),('zp-api','zp','api','Callback có chữ ký',False),('workers-mail','workers','mail','SMTP',False),('workers-web','workers','web','SSE · thông báo Admin',True)]
 route_diagonal(specs)
 text('note','Nét liền: trao đổi trực tiếp     ·     Nét đứt: sự kiện / thông báo bất đồng bộ',450,1850,1450,35,20,False,'#64748b')

def route_diagonal(specs):
 from database_routing import hits_box,common_length
 nm={n['key']:n for n in nodes};obstacles=[n for n in nodes if n['key']!='react-mark'];used=[];labels=[]
 def center(n):
  x,y,w,h=n['box'];return x+w/2,y+h/2
 def port(n,p):
  x,y,w,h=n['box'];cx,cy=center(n);dx,dy=p[0]-cx,p[1]-cy
  k=min(w/2/abs(dx) if dx else 1e9,h/2/abs(dy) if dy else 1e9)
  return (.5+k*dx/w,.5+k*dy/h)
 def clip(a,b,mid):
  ca,cb=center(nm[a]),center(nm[b]);ex=port(nm[a],mid[0] if mid else cb);en=port(nm[b],mid[-1] if mid else ca)
  def endpoint(k,p):
   x,y,w,h=nm[k]['box'];return x+p[0]*w,y+p[1]*h
  return ex,en,[endpoint(a,ex)]+mid+[endpoint(b,en)]
 def clear(path,a,b):
  return not any(hits_box(p,q,n['box']) for p,q in zip(path,path[1:]) for n in obstacles if n['key'] not in (a,b)) and not any(common_length(p,q,c,d)>.1 for p,q in zip(path,path[1:]) for c,d in used)
 for key,a,b,label,async_ in specs:
  ex,en,path=clip(a,b,[])
  if not clear(path,a,b):
   candidates=[]
   for n in obstacles:
    x,y,w,h=n['box']
    for px,py in [(x-38,y-38),(x+w+38,y-38),(x-38,y+h+38),(x+w+38,y+h+38)]:
     if not 50<px<W-50 or not 50<py<H-80:continue
     xx,yy,line=clip(a,b,[(px,py)])
     if clear(line,a,b):candidates.append((sum(math.dist(p,q) for p,q in zip(line,line[1:])),xx,yy,line))
   assert candidates,(key,'no one-bend route')
   _,ex,en,path=min(candidates,key=lambda z:z[0])
  used.extend(zip(path,path[1:]))
  # Labels sit beside a segment, never on a component or another caption.
  options=[];lw=max(125,len(label)*10+20);lh=34
  for p,q in zip(path,path[1:]):
   dx,dy=q[0]-p[0],q[1]-p[1];mag=math.hypot(dx,dy)
   for f in [.5,.35,.65,.2,.8]:
    for sign in [-1,1]:
     for distance in [26,52,78]:
      cx=p[0]+dx*f-sign*dy/mag*distance;cy=p[1]+dy*f+sign*dx/mag*distance;box=(cx-lw/2,cy-lh/2,lw,lh)
      def overlap(v):
       x,y,w,h=v;xx,yy,ww,hh=box;return not (x+w+8<xx or xx+ww+8<x or y+h+8<yy or yy+hh+8<y)
      if box[0]<5 or box[1]<5 or box[0]+lw>W:continue
      if any(overlap(n['box']) for n in obstacles) or any(overlap(v) for v in labels):continue
      crossings=sum(hits_box(c,d,box) for c,d in used)
      options.append((crossings*1000+distance+abs(f-.5)*100,box))
  assert options,(key,'label')
  box=min(options,key=lambda z:z[0])[1];labels.append(box)
  edge(key,a,b,path[1:-1],label,box,ex,en,async_)

def build_xml():
 model=E.Element('mxGraphModel',dx=str(W),dy=str(H),grid='1',gridSize='10',guides='1',tooltips='1',connect='1',arrows='1',fold='1',page='0',pageScale='1',pageWidth=str(W),pageHeight=str(H),math='0',shadow='0',background='#ffffff')
 root=E.SubElement(model,'root');E.SubElement(root,'mxCell',id='0');E.SubElement(root,'mxCell',id='1',parent='0')
 def cell(key,value,style,box,parent='1'):
  c=E.SubElement(root,'mxCell',id=key,value=value,style=style,vertex='1',parent=parent)
  x,y,w,h=box;E.SubElement(c,'mxGeometry',x=str(x),y=str(y),width=str(w),height=str(h),**{'as':'geometry'});return c
 def label(key,value,box,size=20,bold=False,color='#334155',align='center',parent='1'):
  return cell(key,value,f'text;html=0;whiteSpace=wrap;strokeColor=none;fillColor=none;fontFamily=Arial;fontSize={size};fontStyle={int(bold)};fontColor={color};align={align};verticalAlign=middle;spacing=0;',box,parent)
 for f in frames:
  x,y,w,h=f['box'];cell(f['key'],'','rounded=0;container=1;collapsible=0;whiteSpace=wrap;html=0;fillColor=none;strokeColor=#64748b;strokeWidth=1.8;',f['box'])
  titlebox=(22,12,w-44,30) if f['key']!='application' else (22,12,290,58)
  label(f['key']+'-title',f['label'],titlebox,20,True,'#64748b','left',parent=f['key'])
 zones=globals().get('GROUPS',{'people':'presentation','web':'presentation','api':'application','modules':'application','workers':'application','pg':'data','redis':'data','rabbit':'data','google':'external','cloud':'external','zp':'external','mail':'external'})
 frames_by_key={f['key']:f for f in frames}
 for n in nodes:
  k=n['key'];x,y,w,h=n['box'];parent=zones.get(k,'1');box=n['box']
  if parent!='1':
   fx,fy,_,_=frames_by_key[parent]['box'];box=(x-fx,y-fy,w,h)
  if k=='react-mark':parent='web';box=(111,36,w,h)
  cell(k,'','group;',box,parent)
  iw,ih=n['iw'],n['ih'];data=quote(svg_bytes(n['logo']).decode(),safe='')
  cell(k+'-logo','',f'shape=image;imageAspect=1;aspect=fixed;image=data:image/svg+xml,{data};',(w/2-iw/2,0,iw,ih),k)
  if n['title']:
   th=33*len(n['title'].split('\n'));dh=25*len(n['detail'].split('\n'))
   label(k+'-name',n['title'],(0,ih+10,w,th),24,True,'#1e293b',parent=k)
   label(k+'-description',n['detail'],(0,ih+15+th,w,max(48,dh)),18,color='#475569',parent=k)
 for e in edges:
  ex,en=e['ex'],e['en'];style=f'edgeStyle=none;rounded=0;html=0;strokeColor=#64748b;strokeWidth=1.6;startArrow=none;endArrow=block;endFill=1;endSize=8;exitX={ex[0]};exitY={ex[1]};exitPerimeter=0;entryX={en[0]};entryY={en[1]};entryPerimeter=0;jumpStyle=arc;jumpSize=7;'
  if e['async_']:style+='dashed=1;dashPattern=7 5;endArrow=open;'
  c=E.SubElement(root,'mxCell',id=e['key'],edge='1',parent='1',source=e['source'],target=e['target'],style=style)
  g=E.SubElement(c,'mxGeometry',relative='1',**{'as':'geometry'})
  if e['points']:
   arr=E.SubElement(g,'Array',**{'as':'points'})
   for x,y in e['points']:E.SubElement(arr,'mxPoint',x=str(x),y=str(y))
  l=label(e['key']+'-label',e['label'],e['labelbox'],20,color='#475569');l.set('style',l.get('style').replace('fillColor=none','fillColor=#ffffff'))
 for t in texts:label(t['key'],t['value'],t['box'],t['size'],t['bold'],t['color'],t['align'])
 return model

def preview():
 import fitz
 s=E.Element('svg',xmlns=SV,width=str(W),height=str(H),viewBox=f'0 0 {W} {H}')
 E.SubElement(s,'rect',width=str(W),height=str(H),fill='white')
 def tx(value,box,size=20,bold=False,color='#334155',align='center',background=False):
  x,y,w,h=box
  if background:E.SubElement(s,'rect',x=str(x),y=str(y),width=str(w),height=str(h),fill='white')
  lines=value.split('\n')
  for i,line in enumerate(lines):
   item=E.SubElement(s,'text',x=str(x+w/2 if align=='center' else x),y=str(y+h/2+(i-(len(lines)-1)/2)*size*1.3+size*.34),fill=color,**{'font-family':'Arial','font-size':str(size),'font-weight':'bold' if bold else 'normal','text-anchor':'middle' if align=='center' else 'start'})
   item.text=line
 for f in frames:
  x,y,w,h=f['box'];E.SubElement(s,'rect',x=str(x),y=str(y),width=str(w),height=str(h),rx='0',fill='none',stroke='#64748b',**{'stroke-width':'1.8'})
  titlebox=(x+22,y+12,w-44,30) if f['key']!='application' else (x+22,y+12,290,58)
  tx(f['label'],titlebox,20,True,'#64748b','left')
 nm={n['key']:n for n in nodes}
 nm.update({f['key']:{'box':f['box']} for f in frames})
 for e in edges:
  def pt(key,anchor):
   x,y,w,h=nm[key]['box'];return x+w*anchor[0],y+h*anchor[1]
  pts=[pt(e['source'],e['ex'])]+e['points']+[pt(e['target'],e['en'])]
  attrs={'fill':'none','stroke':'#64748b','stroke-width':'1.6','stroke-linejoin':'round'}
  if e['async_']:attrs['stroke-dasharray']='7 5'
  E.SubElement(s,'polyline',points=' '.join(f'{x},{y}' for x,y in pts),**attrs)
  tip=pts[-1];prev=pts[-2];dx,dy=tip[0]-prev[0],tip[1]-prev[1];mag=math.hypot(dx,dy);ux,uy=dx/mag,dy/mag
  sides=[(tip[0]-ux*9+uy*4,tip[1]-uy*9-ux*4),tip,(tip[0]-ux*9-uy*4,tip[1]-uy*9+ux*4)]
  E.SubElement(s,'polyline',points=' '.join(f'{x},{y}' for x,y in sides),fill='none' if e['async_'] else '#64748b',stroke='#64748b')
 for n in nodes:
  x,y,w,h=n['box'];iw,ih=n['iw'],n['ih']
  # Rasterise only internal QA image data, never the editable Draw.io source.
  with fitz.open(stream=svg_bytes(n['logo']),filetype='svg') as doc:png=doc[0].get_pixmap(matrix=fitz.Matrix(2,2),alpha=True).tobytes('png')
  E.SubElement(s,'image',x=str(x+w/2-iw/2),y=str(y),width=str(iw),height=str(ih),href='data:image/png;base64,'+base64.b64encode(png).decode())
  if n['title']:
   th=33*len(n['title'].split('\n'));dh=25*len(n['detail'].split('\n'))
   tx(n['title'],(x,y+ih+10,w,th),24,True,'#1e293b');tx(n['detail'],(x,y+ih+15+th,w,max(48,dh)),18,color='#475569')
 for e in edges:tx(e['label'],e['labelbox'],20,color='#475569',background=True)
 for t in texts:tx(t['value'],t['box'],t['size'],t['bold'],t['color'],t['align'])
 data=E.tostring(s,encoding='utf8');(QA/'overview-preview.svg').write_bytes(data)
 with fitz.open(stream=data,filetype='svg') as doc:doc[0].get_pixmap(matrix=fitz.Matrix(1.25,1.25),alpha=False).save(str(QA/'overview-preview.png'))

def main():
 QA.mkdir(parents=True,exist_ok=True)
 paths=[p for p in OUT.glob('*.drawio') if p.name not in ['00-kien-truc-he-thong.drawio','231-overall.drawio']]
 before={p.name:sha(p) for p in paths}
 master=OUT/'00-kien-truc-he-thong.drawio';single=OUT/'231-overall.drawio'
 for p in [master,single]:
  backup=QA/(p.stem+'-before.drawio')
  if not backup.exists():shutil.copy2(p,backup)
 old=E.parse(master);other={d.get('id'):E.tostring(d) for d in old.findall('diagram') if d.get('id')!='231-overall'}
 design();model=build_xml();page=E.Element('diagram',id='231-overall',name='2.3.1 Kiến trúc tổng thể');page.append(model)
 from database_routing import hits_box
 nm={n['key']:n for n in nodes}
 for e in edges:
  def point(key,a):
   x,y,w,h=nm[key]['box'];return x+w*a[0],y+h*a[1]
  path=[point(e['source'],e['ex'])]+e['points']+[point(e['target'],e['en'])]
  for n in nodes:
   if n['key'] in (e['source'],e['target'],'react-mark'):continue
   x,y,w,h=n['box'];iw,ih=n['iw'],n['ih'];boxes=[(x+w/2-iw/2,y,iw,ih)]
   if n['title']:boxes.extend([(x,y+ih+10,w,33),(x,y+ih+48,w,48)])
   assert not any(hits_box(a,b,box) for a,b in zip(path,path[1:]) for box in boxes),(e['key'],n['key'],'crossed icon or label')
 cells=model.findall('root/mxCell');ids={c.get('id') for c in cells};assert len(ids)==len(cells)
 for c in cells:
  assert c.get('parent','0') in ids
  if c.get('edge')=='1':assert c.get('source') in ids and c.get('target') in ids
 logo_cells=[c for c in cells if c.get('id','').endswith('-logo')];assert len(logo_cells)==len(nodes)
 assert all('image=data:image/svg+xml,' in c.get('style','') for c in logo_cells)
 root=old.getroot();idx=next(i for i,d in enumerate(root) if d.get('id')=='231-overall');root.remove(root[idx]);root.insert(idx,page)
 assert all(E.tostring(d)==other[d.get('id')] for d in root.findall('diagram') if d.get('id')!='231-overall')
 E.indent(old,space='  ');old.write(master,encoding='utf-8',xml_declaration=True)
 standalone=E.Element('mxfile',host='app.diagrams.net',type='device');standalone.append(E.fromstring(E.tostring(page)));E.indent(standalone,space='  ');E.ElementTree(standalone).write(single,encoding='utf-8',xml_declaration=True)
 assert before=={p.name:sha(p) for p in paths}
 preview()
 report={'page':'231-overall','technologyLogos':9,'genericSymbols':4,'nativeEdges':len(edges),'embeddedSvgImages':len(logo_cells),'otherStandalonePagesUnchanged':len(paths),'otherMasterPagesUnchanged':len(other),'xml':'PASS','nonIncidentIconAndLabelIntersections':0,'externalImageDependencies':0}
 (QA/'validation.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf8');print(json.dumps(report))

if __name__=='__main__':main()

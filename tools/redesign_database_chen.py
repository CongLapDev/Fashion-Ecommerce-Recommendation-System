# -*- coding: utf-8 -*-
"""Readable native Chen views. Preserve complete physical ERDs and schema files."""
from pathlib import Path
from xml.etree import ElementTree as E
from zipfile import ZipFile,ZIP_DEFLATED
import math,json,hashlib,textwrap
from database_diagram_shapes import NAMES,ATTR,CHOOSE
from usecase_readable_layout import shape_hit
from database_routing import common_length

ROOT=Path(__file__).resolve().parents[1];OUT=ROOT/'docs/diagrams/database-20261109';QA=ROOT/'backups/database-chen-20261113'
SCHEMA=json.loads((OUT/'schema-evidence.json').read_text(encoding='utf8'));T=SCHEMA['tables']
SPECS=[]
OVERVIEW_ATTRIBUTES={
 'users':'id email full_name', 'carts':'id created_at',
 'cart_items':'id quantity added_at', 'products':'id name base_price status',
 'product_variants':'id sku color size', 'inventory':'id quantity reserved_quantity',
 'orders':'id order_number total_amount status',
 'order_items':'id product_name_snapshot quantity unit_price_snapshot',
 'payment_transactions':'id amount status', 'order_returns':'id reason status',
 'user_events':'id event_type created_at',
 'user_preference_snapshots':'id category_scores brand_scores last_computed_at',
}
def page(key,title,layout,relationships,overview=False,attrs=None):SPECS.append((key,title,layout,relationships,overview,attrs or {}))
def fk(a,b,verb,column=None):
 matches=[f for f in T[b]['fks'] if f['parent']==a and (column is None or column in f['columns'])]
 if not matches and column=='user_id':matches=[f for f in T[b]['fks'] if f['parent']==a]
 assert len(matches)==1,(a,b,column);f=matches[0]
 required=all(T[b]['columns'][c]['required'] for c in f['columns']);unique=any(set(u)<=set(f['columns']) for u in [T[b]['pk']]+T[b]['unique'])
 return (a,b,verb,'1' if required else '0..1','0..1' if unique else 'N',{'kind':'foreign-key','table':b,'columns':f['columns'],'parent':a})
def join(table,verb):
 fs=T[table]['fks'];assert len(fs)==2
 return (fs[0]['parent'],fs[1]['parent'],verb,'N','N',{'kind':'junction','table':table})
def specs():
 page('240a-overall-chen','Tổng quát · ER Chen',{'users':(350,850),'carts':(950,350),'cart_items':(1550,350),'products':(2200,350),'product_variants':(2200,850),'inventory':(2850,850),'orders':(950,1100),'order_items':(1550,1100),'payment_transactions':(950,1700),'order_returns':(1550,1700),'user_events':(2200,1450),'user_preference_snapshots':(2850,1700)},[fk('users','carts','Sở hữu'),fk('carts','cart_items','Chứa'),fk('products','product_variants','Có biến thể'),fk('product_variants','inventory','Có tồn kho'),fk('product_variants','cart_items','Được chọn'),fk('users','orders','Đặt'),fk('orders','order_items','Bao gồm'),fk('orders','payment_transactions','Thanh toán'),fk('orders','order_returns','Có yêu cầu trả'),fk('users','user_events','Phát sinh'),fk('products','user_events','Được tương tác'),fk('users','user_preference_snapshots','Có hồ sơ')],True)
 page('241-entities','2.4.1 Mô hình thực thể nghiệp vụ',{'users':(400,400),'orders':(1150,400),'order_items':(1900,400),'product_variants':(1900,1100),'products':(1150,1100),'inventory':(2600,1100),'payment_transactions':(400,1100)},[fk('users','orders','Đặt'),fk('orders','order_items','Bao gồm'),fk('product_variants','order_items','Được đặt'),fk('products','product_variants','Có biến thể'),fk('product_variants','inventory','Có tồn kho'),fk('orders','payment_transactions','Có giao dịch')])
 page('242a-account','Tài khoản và quyền truy cập',{'users':(1150,1050),'roles':(400,400),'addresses':(1150,400),'refresh_tokens':(1900,400),'email_verification_tokens':(400,1050),'password_reset_tokens':(1900,1050),'security_audit_logs':(400,1700),'user_status_history':(1900,1700)},[join('user_roles','Phân vai'),fk('users','addresses','Sở hữu'),fk('users','refresh_tokens','Duy trì phiên'),fk('users','email_verification_tokens','Xác minh email'),fk('users','password_reset_tokens','Khôi phục mật khẩu'),fk('users','security_audit_logs','Có nhật ký'),fk('users','user_status_history','Có lịch sử','user_id')])
 page('242b-catalog','Sản phẩm và tồn kho',{'categories':(400,400),'brands':(1150,400),'tags':(1900,400),'products':(1150,1050),'product_variants':(1900,1050),'inventory':(2650,1050),'product_images':(1150,1700)},[fk('categories','products','Phân loại'),fk('brands','products','Mang thương hiệu'),join('product_tags','Gắn nhãn'),fk('products','product_variants','Có biến thể'),fk('product_variants','inventory','Có tồn kho'),fk('products','product_images','Có hình ảnh'),fk('categories','categories','Phân cấp','parent_id')])
 page('242c-commerce','Giỏ hàng, đơn hàng và thanh toán',{'users':(400,400),'carts':(1150,400),'cart_items':(1900,400),'product_variants':(2650,400),'orders':(1150,1050),'order_items':(1900,1050),'payment_transactions':(400,1700),'order_status_history':(1900,1700)},[fk('users','carts','Sở hữu'),fk('carts','cart_items','Chứa'),fk('product_variants','cart_items','Được chọn'),fk('users','orders','Đặt'),fk('orders','order_items','Bao gồm'),fk('product_variants','order_items','Được đặt'),fk('orders','payment_transactions','Có giao dịch'),fk('orders','order_status_history','Có lịch sử')])
 page('242d-after-sales','Giảm giá, trả hàng và đánh giá',{'users':(1150,1050),'products':(400,400),'reviews':(400,1050),'wishlist_items':(400,1700),'orders':(1900,400),'order_returns':(1900,1050),'coupons':(1900,1700),'coupon_return_receipts':(2650,1700),'inventory_return_receipts':(2650,1050)},[fk('users','reviews','Viết'),fk('products','reviews','Được đánh giá'),fk('users','wishlist_items','Lưu yêu thích'),fk('products','wishlist_items','Được lưu'),fk('users','order_returns','Yêu cầu','user_id'),fk('orders','order_returns','Có yêu cầu trả'),fk('order_returns','inventory_return_receipts','Ghi nhận hoàn kho'),fk('order_returns','coupon_return_receipts','Ghi nhận hoàn mã'),fk('coupons','coupon_return_receipts','Được khôi phục')])
 page('242e-behavior','Hành vi và hồ sơ gợi ý',{'users':(1150,1050),'user_events':(400,400),'products':(1150,400),'categories':(1900,400),'user_preference_snapshots':(400,1700),'recommendation_telemetry':(1900,1700)},[fk('users','user_events','Phát sinh'),fk('products','user_events','Được tương tác'),fk('categories','user_events','Ghi nhận danh mục'),fk('users','user_preference_snapshots','Có hồ sơ'),fk('users','recommendation_telemetry','Có tương tác gợi ý'),fk('recommendation_telemetry','recommendation_telemetry','Nhấp từ hiển thị','impression_id')],attrs={'user_events':'id event_type session_id created_at metadata','user_preference_snapshots':'id category_scores brand_scores price_preference last_computed_at','recommendation_telemetry':'id render_id event_type placement occurred_at'})
 page('242f-notifications','Thông báo nghiệp vụ',{'users':(1150,400),'notifications':(400,1050),'admin_notification_recipients':(1900,1050),'admin_notifications':(1900,1700)},[fk('users','notifications','Nhận'),fk('users','admin_notification_recipients','Được phân phối','user_id'),fk('admin_notifications','admin_notification_recipients','Có người nhận')])
 page('242g-order-payment-return','Đơn hàng, thanh toán và trả hàng · Báo cáo',{'users':(400,400),'orders':(1150,400),'order_items':(1900,400),'payment_transactions':(400,1050),'order_status_history':(1900,1050),'order_returns':(1150,1050),'inventory_return_receipts':(400,1700),'coupon_return_receipts':(1900,1700),'coupons':(2650,1700)},[fk('users','orders','Đặt'),fk('orders','order_items','Bao gồm'),fk('orders','payment_transactions','Có giao dịch'),fk('orders','order_status_history','Có lịch sử'),fk('orders','order_returns','Có yêu cầu trả'),fk('order_returns','inventory_return_receipts','Ghi nhận hoàn kho'),fk('order_returns','coupon_return_receipts','Ghi nhận hoàn mã'),fk('coupons','coupon_return_receipts','Được khôi phục')])

def center(n):x,y,w,h=n['rect'];return x+w/2,y+h/2
def overlap(a,b,pad=12):
 x,y,w,h=a;xx,yy,ww,hh=b;return not(x+w+pad<=xx or xx+ww+pad<=x or y+h+pad<=yy or yy+hh+pad<=y)
def port(n,p):
 x,y,w,h=n['rect'];cx,cy=center(n);dx,dy=p[0]-cx,p[1]-cy
 if n['kind']=='ellipse':k=1/math.sqrt((dx/(w/2))**2+(dy/(h/2))**2)
 elif n['kind']=='diamond':k=1/(abs(dx)/(w/2)+abs(dy)/(h/2))
 else:k=min(w/2/abs(dx) if dx else 1e9,h/2/abs(dy) if dy else 1e9)
 return max(0,min(1,.5+k*dx/w)),max(0,min(1,.5+k*dy/h))
def point(n,a):x,y,w,h=n['rect'];return x+w*a[0],y+h*a[1]
def hits(a,b,n,pad=0):return shape_hit(a,b,n,pad)

class Chen:
 def __init__(self,key,title,layout,relations,overview=False,attrs=None):
  if overview:
   layout={k:(x*1.2,y*1.2) for k,(x,y) in layout.items()}
   attrs=attrs or OVERVIEW_ATTRIBUTES
  layout={k:(x+160,y+120) for k,(x,y) in layout.items()}
  self.key,self.title,self.relations,self.overview=key,title,relations,overview;self.nodes=[];self.edges=[];self.clusters={};self.width=max(p[0] for p in layout.values())+480;self.height=max(p[1] for p in layout.values())+480
  for table,(cx,cy) in layout.items():
   label='\n'.join(textwrap.wrap(NAMES[table],width=19));self.add(table,label,'entity',(cx-130,cy-37,260,74),table=table)
  self.entities={n['id']:n for n in self.nodes}
  self.rel_nodes=[]
  for i,(a,b,verb,ca,cb,meta) in enumerate(relations):
   ax,ay=center(self.entities[a]);bx,by=center(self.entities[b]);dx,dy=bx-ax,by-ay;length=math.hypot(dx,dy);candidates=[]
   for frac in [.5,.4,.6,.3,.7]:
    for off in [0,95,-95,180,-180,270,-270]:
     if a==b:cx,cy=ax+off,ay+260+frac*100
     else:cx,cy=ax+dx*frac-dy/length*off,ay+dy*frac+dx/length*off
     rect=(cx-82,cy-43,164,86)
     if min(rect[:2])<20 or cx+82>self.width-20 or cy+43>self.height-60:continue
     if any(overlap(rect,n['rect'],35) for n in self.nodes):continue
     crossed=sum(hits((cx,cy),p,n,5) for p in [(ax,ay),(bx,by)] for n in self.nodes if n['id'] not in (a,b))
     candidates.append((crossed*10000+abs(off)+abs(frac-.5)*200,cx,cy))
   assert candidates,(key,a,b,'diamond');_,cx,cy=min(candidates)
   k='relation-'+str(i);self.add(k,'\n'.join(textwrap.wrap(verb,width=17)),'diamond',(cx-82,cy-43,164,86),relation=meta);self.rel_nodes.append((k,a,b,ca,cb))
  for table in layout:self.attributes(table,(attrs or {}).get(table,CHOOSE[table]).split())
  used=[]
  # Attribute fans are always straight and reserved before the relationship links.
  for n in self.nodes:
   if n['kind']=='ellipse':self.connect(n['entity'],n['id'],'',used,attribute=True)
  for k,a,b,ca,cb in self.rel_nodes:self.connect(a,k,ca,used);self.connect(k,b,cb,used)
  self.validate()
 def add(self,k,label,kind,rect,**meta):self.nodes.append(dict(id=k,label=label,kind=kind,rect=rect,**meta))
 def attributes(self,table,columns):
  assert set(columns)<=set(T[table]['columns']),(table,columns)
  entity=self.entities[table];cx,cy=center(entity);best=[]
  corridors=[]
  for k,a,b,_,_ in self.rel_nodes:
   mid=center(next(n for n in self.nodes if n['id']==k))
   if a==table or b==table:corridors.append((center(entity),mid))
  for direction in [270,90,180,0,225,315,135,45]+list(range(0,360,15)):
   for rx,ry in [(255,205),(295,230),(330,275),(365,285),(430,340)]:
    candidates=[]
    for i,col in enumerate(columns):
     angle=math.radians(direction+(i-(len(columns)-1)/2)*(135/max(1,len(columns)-1)));ax,ay=cx+rx*math.cos(angle),cy+ry*math.sin(angle)
     label=ATTR.get(col,'Mã yêu cầu trả' if col=='return_id' else col)
     candidates.append(dict(id=table+'-attr-'+col,label=label,kind='ellipse',rect=(ax-106,ay-28,212,56),entity=table,column=col,key=col in T[table]['pk']))
    if any(min(n['rect'][:2])<20 or n['rect'][0]+212>self.width-20 or n['rect'][1]+56>self.height-60 for n in candidates):continue
    if any(overlap(n['rect'],v['rect'],18) for n in candidates for v in self.nodes):continue
    if any(overlap(n['rect'],v['rect'],8) for i,n in enumerate(candidates) for v in candidates[i+1:]):continue
    attrpaths=[];invalid=False
    for n in candidates:
     pa=point(entity,port(entity,center(n)));pb=point(n,port(n,center(entity)))
     if any(hits(pa,pb,other,3) for other in self.nodes+candidates if other['id'] not in (table,n['id'])):invalid=True;break
     attrpaths.append((pa,pb))
    if invalid:continue
    near=sum(max(0,520-math.dist(center(n),center(other))) for n in candidates for other in self.entities.values() if other['id']!=table)
    cost=sum(hits(a,b,n,8) for a,b in corridors for n in candidates)*2000+near+rx*.1
    best.append((cost,candidates))
  assert best,(self.key,table,'attribute fan')
  self.nodes.extend(min(best,key=lambda v:v[0])[1])
 def connect(self,a,b,card,used,attribute=False):
  lookup={n['id']:n for n in self.nodes};na,nb=lookup[a],lookup[b]
  def cut(mid):
   ex=port(na,mid[0] if mid else center(nb));en=port(nb,mid[-1] if mid else center(na));return ex,en,[point(na,ex)]+mid+[point(nb,en)]
  def clear(path):
   return not any(hits(p,q,n,2) for p,q in zip(path,path[1:]) for n in self.nodes if n['id'] not in (a,b)) and not any(common_length(p,q,c,d)>.1 for p,q in zip(path,path[1:]) for c,d in used)
  ex,en,path=cut([])
  if not clear(path):
   assert not attribute,(self.key,a,b,'fan blocked')
   options=[];turns=[]
   for n in self.nodes:
    x,y,w,h=n['rect']
    for p in [(x-24,y-24),(x+w+24,y-24),(x-24,y+h+24),(x+w+24,y+h+24)]:
     if min(p)<15 or p[0]>self.width-15 or p[1]>self.height-50:continue
     turns.append(p)
     xx,yy,line=cut([p])
     if clear(line):options.append((sum(math.dist(c,d) for c,d in zip(line,line[1:])),xx,yy,line))
   if not options:
    starts=[];ends=[]
    for p in turns:
     xx,yy,line=cut([p])
     if clear(line[:2]):starts.append(p)
     if clear(line[-2:]):ends.append(p)
    for p in starts:
     for q in ends:
      if p==q:continue
      xx,yy,line=cut([p,q])
      if clear(line):options.append((sum(math.dist(c,d) for c,d in zip(line,line[1:])),xx,yy,line))
   assert options,(self.key,a,b,'relationship route')
   _,ex,en,path=min(options,key=lambda v:v[0])
  edge=dict(id='edge-'+str(len(self.edges)),source=a,target=b,ex=ex,en=en,path=path,card=card,attribute=attribute)
  self.edges.append(edge);used.extend(zip(path,path[1:]))
 def validate(self):
  for i,n in enumerate(self.nodes):
   assert not any(overlap(n['rect'],other['rect'],0) for other in self.nodes[i+1:]),(self.key,n['id'],'overlap')
  for e in self.edges:
   assert not any(hits(a,b,n,-1) for a,b in zip(e['path'],e['path'][1:]) for n in self.nodes if n['id'] not in (e['source'],e['target']))
 def diagram(self):
  d=E.Element('diagram',id=self.key,name=self.title);m=E.SubElement(d,'mxGraphModel',dx=str(self.width),dy=str(self.height),grid='1',gridSize='10',guides='1',tooltips='1',connect='1',arrows='1',fold='1',page='0',pageScale='1',pageWidth=str(self.width),pageHeight=str(self.height),math='0',shadow='0',background='#ffffff');r=E.SubElement(m,'root');E.SubElement(r,'mxCell',id='0');E.SubElement(r,'mxCell',id='1',parent='0')
  clusters={}
  for table in self.entities:
   members=[n for n in self.nodes if n['id']==table or n.get('entity')==table];x=min(n['rect'][0] for n in members);y=min(n['rect'][1] for n in members);right=max(n['rect'][0]+n['rect'][2] for n in members);bottom=max(n['rect'][1]+n['rect'][3] for n in members);clusters[table]=(x,y,right-x,bottom-y)
   c=E.SubElement(r,'mxCell',id='cluster-'+table,vertex='1',parent='1',style='group;');E.SubElement(c,'mxGeometry',x=str(x),y=str(y),width=str(right-x),height=str(bottom-y),**{'as':'geometry'})
  for n in self.nodes:
   kind=n['kind'];table=n.get('table') or n.get('entity');parent='cluster-'+table if table else '1';x,y,w,h=n['rect']
   if table:gx,gy,*_=clusters[table];x-=gx;y-=gy
   styles={'entity':'rounded=0;fillColor=#e2efdc;strokeColor=#86a575;fontSize=21;fontStyle=1;','ellipse':'ellipse;fillColor=#ffffff;strokeColor=#87939e;fontSize=17;','diamond':'rhombus;fillColor=#fff3df;strokeColor=#c7a66c;fontSize=17;'}
   st=styles[kind]+'html=0;whiteSpace=wrap;fontFamily=Arial;fontColor=#263238;strokeWidth=1.3;align=center;verticalAlign=middle;spacing=4;'
   if n.get('key'):st+='fontStyle=4;'
   c=E.SubElement(r,'mxCell',id=n['id'],value=n['label'],vertex='1',parent=parent,style=st)
   if table:c.set('schemaTable',table)
   if n.get('column'):c.set('schemaColumn',n['column'])
   if n.get('relation'):c.set('schemaRelation',json.dumps(n['relation'],ensure_ascii=False))
   E.SubElement(c,'mxGeometry',x=str(x),y=str(y),width=str(w),height=str(h),**{'as':'geometry'})
  for e in self.edges:
   ex,en=e['ex'],e['en'];st=f'edgeStyle=none;rounded=0;html=0;strokeColor=#64716f;strokeWidth=1.2;startArrow=none;endArrow=none;exitX={ex[0]};exitY={ex[1]};exitPerimeter=0;entryX={en[0]};entryY={en[1]};entryPerimeter=0;jumpStyle=arc;jumpSize=7;fontFamily=Arial;fontSize=17;fontColor=#334155;labelBackgroundColor=#ffffff;'
   c=E.SubElement(r,'mxCell',id=e['id'],source=e['source'],target=e['target'],edge='1',parent='1',value=e['card'],style=st)
   g=E.SubElement(c,'mxGeometry',relative='1',x='-0.65' if e['source'] in self.entities else '0.65',y='-12',**{'as':'geometry'})
   if len(e['path'])>2:
    a=E.SubElement(g,'Array',**{'as':'points'})
    for x,y in e['path'][1:-1]:E.SubElement(a,'mxPoint',x=str(x),y=str(y))
  note='Thuộc tính định danh được gạch chân. 1: một · N: nhiều · 0..1: tùy chọn. Bảng vật lý đầy đủ được giữ ở các trang riêng.'
  c=E.SubElement(r,'mxCell',id='legend',value=note,vertex='1',parent='1',style='text;html=0;whiteSpace=wrap;fontFamily=Arial;fontSize=17;fontColor=#64748b;align=center;strokeColor=none;fillColor=none;');E.SubElement(c,'mxGeometry',x='60',y=str(self.height-45),width=str(self.width-120),height='35',**{'as':'geometry'})
  return d
 def preview(self):
  import fitz
  s=E.Element('svg',xmlns='http://www.w3.org/2000/svg',width=str(self.width),height=str(self.height));E.SubElement(s,'rect',width=str(self.width),height=str(self.height),fill='white')
  def text(label,x,y,size=18,under=False):
   lines=label.split('\n')
   for i,line in enumerate(lines):
    t=E.SubElement(s,'text',x=str(x),y=str(y+(i-(len(lines)-1)/2)*size*1.2+size*.35),fill='#263238',**{'text-anchor':'middle','font-family':'Arial','font-size':str(size),'text-decoration':'underline' if under else 'none'});t.text=line
  for e in self.edges:
   E.SubElement(s,'polyline',points=' '.join(f'{x},{y}' for x,y in e['path']),fill='none',stroke='#64716f',**{'stroke-width':'1.2'})
   if e['card']:
    p=e['path'][0] if e['source'] in self.entities else e['path'][-1];q=e['path'][1] if e['source'] in self.entities else e['path'][-2];dx,dy=q[0]-p[0],q[1]-p[1];length=math.hypot(dx,dy);x=p[0]+dx/length*45;y=p[1]+dy/length*45-10;E.SubElement(s,'rect',x=str(x-22),y=str(y-15),width='44',height='27',fill='white');text(e['card'],x,y,17)
  for n in self.nodes:
   x,y,w,h=n['rect'];cx,cy=center(n)
   if n['kind']=='ellipse':E.SubElement(s,'ellipse',cx=str(cx),cy=str(cy),rx=str(w/2),ry=str(h/2),fill='white',stroke='#87939e')
   elif n['kind']=='diamond':E.SubElement(s,'polygon',points=f'{cx},{y} {x+w},{cy} {cx},{y+h} {x},{cy}',fill='#fff3df',stroke='#c7a66c')
   else:E.SubElement(s,'rect',x=str(x),y=str(y),width=str(w),height=str(h),fill='#e2efdc',stroke='#86a575')
   text(n['label'],cx,cy,21 if n['kind']=='entity' else 17,n.get('key',False))
  data=E.tostring(s,encoding='utf-8');(QA/(self.key+'.svg')).write_bytes(data)
  with fitz.open(stream=data,filetype='svg') as doc:doc[0].get_pixmap(matrix=fitz.Matrix(.65,.65),alpha=False).save(str(QA/(self.key+'.png')))

def norm(n):
 n=E.fromstring(E.tostring(n))
 for c in n.iter():c.text=None;c.tail=None
 return E.tostring(n)
def main():
 QA.mkdir(parents=True,exist_ok=True);backup=QA/'before-database-package.zip'
 if not backup.exists():
  with ZipFile(backup,'w',ZIP_DEFLATED) as z:
   for p in OUT.glob('*.drawio'):z.write(p,p.name)
 protected=[p for p in (ROOT/'docs/diagrams').rglob('*.drawio') if p.parent!=OUT]+list(OUT.glob('243*.drawio'))+[OUT/'240b-overall-38-tables.drawio',OUT/'244-behavior-storage.drawio']
 hashes={str(p):hashlib.sha256(p.read_bytes()).hexdigest() for p in protected}
 for name,h in SCHEMA['migrations'].items():assert hashlib.sha256((ROOT/'backend/src/main/resources/db/migration'/name).read_bytes()).hexdigest()==h
 specs();built=[];records=[]
 for args in SPECS:
  print('Chen '+args[0],flush=True);c=Chen(*args);p=c.diagram();built.append(p);c.preview();records.append({'id':c.key,'entities':len(c.entities),'attributes':sum(n['kind']=='ellipse' for n in c.nodes),'relationships':len(c.relations),'edges':len(c.edges),'straightEdges':sum(len(e['path'])==2 for e in c.edges),'maxBends':max(len(e['path'])-2 for e in c.edges),'shapeIntersections':0})
 master=E.parse(OUT/'00-thiet-ke-co-so-du-lieu.drawio');r=master.getroot();old={p.get('id'):norm(p) for p in r.findall('diagram')};replacements={p.get('id'):p for p in built}
 for i,p in enumerate(list(r)):
  if p.get('id') in replacements:r.remove(p);r.insert(i,replacements.pop(p.get('id')))
 for p in replacements.values():r.insert(9,p)
 for p in built:
  single=E.Element('mxfile',host='app.diagrams.net',type='device');single.append(E.fromstring(E.tostring(p)));E.indent(single,space='  ');E.ElementTree(single).write(OUT/(p.get('id')+'.drawio'),encoding='utf-8',xml_declaration=True)
 E.indent(master,space='  ');master.write(OUT/'00-thiet-ke-co-so-du-lieu.drawio',encoding='utf-8',xml_declaration=True)
 check=E.parse(OUT/'00-thiet-ke-co-so-du-lieu.drawio')
 for p in check.findall('diagram'):
  if p.get('id') not in {a[0] for a in SPECS}:assert norm(p)==old[p.get('id')]
  assert norm(p)==norm(E.parse(OUT/(p.get('id')+'.drawio')).find('diagram'))
  cells={n.get('id'):n for n in p.findall('.//mxCell')}
  for n in cells.values():
   for attr in ['parent','source','target']:
    if n.get(attr):assert n.get(attr) in cells
 assert hashes=={str(p):hashlib.sha256(p.read_bytes()).hexdigest() for p in protected}
 report={'pages':len(check.findall('diagram')),'conceptualPagesRedrawn':len(built),'physical38TablePagePreserved':True,'allPhysicalPagesPreserved':True,'schemaUnchanged':True,'protectedFiles':len(protected),'records':records}
 (OUT/'validation-chen-20261113.json').write_text(json.dumps(report,ensure_ascii=False,indent=2),encoding='utf8');print(json.dumps(report,ensure_ascii=False))

if __name__=='__main__':main()

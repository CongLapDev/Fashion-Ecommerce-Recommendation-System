# -*- coding: utf-8 -*-
"""Native Chen ER models and physical, row-addressable relational tables."""
import math
from xml.etree import ElementTree as ET
from build_architecture_drawio import Architecture
from drawio_lib import wrapped

NAMES = {
 'users':'NGƯỜI DÙNG','roles':'VAI TRÒ','addresses':'ĐỊA CHỈ',
 'refresh_tokens':'TOKEN LÀM MỚI','email_verification_tokens':'TOKEN XÁC MINH EMAIL',
 'password_reset_tokens':'TOKEN ĐẶT LẠI MẬT KHẨU','security_audit_logs':'NHẬT KÝ BẢO MẬT',
 'user_status_history':'LỊCH SỬ TRẠNG THÁI TÀI KHOẢN','categories':'DANH MỤC',
 'brands':'THƯƠNG HIỆU','products':'SẢN PHẨM','product_variants':'BIẾN THỂ SẢN PHẨM',
 'product_images':'ẢNH SẢN PHẨM','tags':'NHÃN','inventory':'TỒN KHO',
 'carts':'GIỎ HÀNG','cart_items':'MỤC GIỎ HÀNG','orders':'ĐƠN HÀNG',
 'order_items':'CHI TIẾT ĐƠN HÀNG','payment_transactions':'GIAO DỊCH THANH TOÁN',
 'order_status_history':'LỊCH SỬ ĐƠN HÀNG','order_daily_counters':'BỘ ĐẾM MÃ ĐƠN',
 'coupons':'MÃ GIẢM GIÁ','order_returns':'YÊU CẦU TRẢ HÀNG',
 'inventory_return_receipts':'BIÊN NHẬN HOÀN KHO','coupon_return_receipts':'BIÊN NHẬN HOÀN LƯỢT MÃ',
 'reviews':'ĐÁNH GIÁ','wishlist_items':'MỤC YÊU THÍCH','user_events':'SỰ KIỆN HÀNH VI',
 'user_preference_snapshots':'HỒ SƠ SỞ THÍCH','recommendation_logs':'NHẬT KÝ GỢI Ý CŨ',
 'recommendation_telemetry':'TƯƠNG TÁC GỢI Ý','notifications':'THÔNG BÁO NGƯỜI DÙNG',
 'admin_notifications':'THÔNG BÁO QUẢN TRỊ','admin_notification_recipients':'NGƯỜI NHẬN THÔNG BÁO',
}
ATTR = {
 'id':'Mã định danh','email':'Email','username':'Tên đăng nhập','full_name':'Họ tên',
 'status':'Trạng thái','name':'Tên','slug':'Đường dẫn','phone':'Điện thoại',
 'province':'Tỉnh / thành','street':'Địa chỉ chi tiết','token_hash':'Token đã băm',
 'expires_at':'Hạn sử dụng','is_revoked':'Đã thu hồi','is_used':'Đã sử dụng',
 'event_type':'Loại sự kiện','created_at':'Thời điểm tạo','updated_at':'Thời điểm cập nhật',
 'previous_status':'Trạng thái trước','reason':'Lý do','security_version':'Phiên bản bảo mật',
 'base_price':'Giá cơ sở','sku':'Mã SKU','size':'Kích cỡ','color':'Màu sắc','price':'Giá bán',
 'image_url':'Đường dẫn ảnh','sort_order':'Thứ tự','is_primary':'Ảnh chính',
 'quantity':'Số lượng','reserved_quantity':'Số lượng giữ','reorder_threshold':'Ngưỡng tồn thấp',
 'ordered_at':'Thời điểm đặt','order_number':'Mã đơn hàng','total_amount':'Tổng tiền',
 'payment_status':'Trạng thái thanh toán','payment_method':'Cách thanh toán',
 'product_name_snapshot':'Tên hàng lúc đặt','unit_price_snapshot':'Đơn giá lúc đặt',
 'method':'Phương thức','amount':'Số tiền','app_trans_id':'Mã giao dịch ứng dụng',
 'note':'Ghi chú','order_date':'Ngày đánh số','last_value':'Số thứ tự cuối',
 'code':'Mã sử dụng','type':'Loại','value':'Giá trị','starts_at':'Bắt đầu',
 'requested_at':'Ngày yêu cầu','decided_at':'Ngày xét duyệt','items_fingerprint':'Dấu vân tay dòng hàng',
 'rating':'Điểm đánh giá','content':'Nội dung','added_at':'Thời điểm thêm',
 'session_id':'Mã phiên','metadata':'Dữ liệu bổ sung','category_scores':'Điểm theo danh mục',
 'brand_scores':'Điểm theo thương hiệu','price_preference':'Sở thích giá',
 'interaction_count':'Số tương tác','schema_version':'Phiên bản hồ sơ',
 'computed_at':'Thời điểm tổng hợp','last_computed_at':'Lần tổng hợp gần nhất',
 'product_ids':'Tập sản phẩm','source':'Nguồn','response_id':'Mã phản hồi gợi ý',
 'render_id':'Mã lần hiển thị','placement':'Vị trí hiển thị','position':'Thứ tự gợi ý',
 'provenance':'Nguồn LIVE / TEST','occurred_at':'Thời điểm xảy ra','title':'Tiêu đề',
 'is_read':'Đã đọc','read_at':'Thời điểm đọc','source_event_id':'Mã sự kiện nguồn',
}
CHOOSE = {
 'users':'id email full_name status','roles':'id name',
 'addresses':'id full_name phone street',
 'refresh_tokens':'id token_hash expires_at is_revoked',
 'email_verification_tokens':'id token_hash expires_at is_used',
 'password_reset_tokens':'id token_hash expires_at is_used',
 'security_audit_logs':'id event_type created_at',
 'user_status_history':'id previous_status status reason',
 'categories':'id name slug','brands':'id name slug','tags':'id name slug',
 'products':'id name base_price status','product_variants':'id sku size color price',
 'product_images':'id image_url sort_order is_primary',
 'inventory':'id quantity reserved_quantity reorder_threshold',
 'carts':'id created_at','cart_items':'id quantity added_at',
 'orders':'id order_number ordered_at total_amount payment_status',
 'order_items':'id product_name_snapshot unit_price_snapshot quantity',
 'payment_transactions':'id app_trans_id amount status',
 'order_status_history':'id status note created_at',
 'order_daily_counters':'order_date last_value',
 'coupons':'id code type value expires_at','order_returns':'id status reason requested_at',
 'inventory_return_receipts':'return_id items_fingerprint created_at',
 'coupon_return_receipts':'return_id created_at',
 'reviews':'id rating content status','wishlist_items':'id added_at',
 'user_events':'id session_id event_type created_at',
 'user_preference_snapshots':'id category_scores brand_scores price_preference last_computed_at',
 'recommendation_logs':'id type source created_at',
 'recommendation_telemetry':'id render_id event_type placement occurred_at',
 'notifications':'id title type is_read',
 'admin_notifications':'id title type source_event_id',
 'admin_notification_recipients':'id is_read read_at',
}
JUNCTIONS = {
 'user_roles':('users','roles','Phân vai'),
 'product_tags':('products','tags','Gắn nhãn'),
 'coupon_categories':('coupons','categories','Áp dụng'),
}
VERBS = {
 ('users','refresh_tokens'):'Duy trì phiên',
 ('users','email_verification_tokens'):'Xác minh email',
 ('users','password_reset_tokens'):'Khôi phục mật khẩu',
 ('users','security_audit_logs'):'Có nhật ký',
 ('users','recommendation_logs'):'Có nhật ký cũ',
 ('products','recommendation_logs'):'Được nhấp',
 ('users','user_status_history'):'Có lịch sử',
 ('users','addresses'):'Sở hữu',('users','orders'):'Đặt',
 ('users','carts'):'Sở hữu',('carts','cart_items'):'Chứa',
 ('product_variants','cart_items'):'Được chọn',('orders','order_items'):'Gồm',
 ('products','order_items'):'Được đặt',('product_variants','order_items'):'Xác định lựa chọn',
 ('orders','payment_transactions'):'Được thanh toán',('orders','order_returns'):'Có yêu cầu',
 ('users','reviews'):'Viết',('products','reviews'):'Được đánh giá',
 ('order_items','reviews'):'Chứng minh đã mua',('products','product_variants'):'Có biến thể',
 ('products','product_images'):'Có ảnh',('categories','products'):'Phân loại',
 ('brands','products'):'Mang thương hiệu',('product_variants','inventory'):'Có tồn kho',
 ('categories','categories'):'Phân cấp',('users','user_events'):'Phát sinh',
 ('products','user_events'):'Được tương tác',('categories','user_events'):'Ghi nhận danh mục',
 ('users','user_preference_snapshots'):'Có hồ sơ',
 ('recommendation_telemetry','recommendation_telemetry'):'Nhấp từ hiển thị',
 ('users','recommendation_telemetry'):'Được ghi nhận',
 ('users','notifications'):'Nhận',('users','admin_notification_recipients'):'Nhận việc',
 ('admin_notifications','admin_notification_recipients'):'Gửi tới',
 ('users','wishlist_items'):'Lưu yêu thích',('products','wishlist_items'):'Được yêu thích',
 ('order_returns','inventory_return_receipts'):'Xác nhận hoàn kho',
 ('order_returns','coupon_return_receipts'):'Xác nhận hoàn lượt',
 ('orders','coupon_return_receipts'):'Ghi nhận hoàn lượt',
 ('coupons','coupon_return_receipts'):'Được hoàn lượt',
 ('orders','order_status_history'):'Có lịch sử',
}


def port(d,a,b):
    rect={n['id']:n['rect'] for n in d.nodes};x,y,w,h=rect[a];xx,yy,ww,hh=rect[b]
    if a==b:return (1,.25),(1,.8)
    if abs((x+w/2)-(xx+ww/2))<max(w,ww)/2:
        return ((.5,1),(.5,0)) if y<yy else ((.5,0),(.5,1))
    return ((1,.5),(0,.5)) if x<xx else ((0,.5),(1,.5))


def overlaps(rect,other,pad=18):
    x,y,w,h=rect; xx,yy,ww,hh=other
    return not (x+w+pad<=xx or xx+ww+pad<=x or y+h+pad<=yy or yy+hh+pad<=y)


def fk_is_unique(table,columns):
    # A UNIQUE subset also bounds a composite FK. Telemetry has UNIQUE(impression_id).
    return any(set(key)<=set(columns) for key in [table['pk']]+list(table['unique']) if key)


class DataDiagram(Architecture):
    def finish(self):
        from database_routing import finish
        return finish(self)

    def model(self):
        model=super().model()
        edge_data={e['id']:e for e in self.edges}
        # Row cells are actual native editable table rows, not a multiline text block.
        for c in model.findall('root/mxCell'):
            if c.get('id','').endswith('-row'):
                c.set('style',c.get('style')+'shape=tableRow;horizontal=0;startSize=0;')
            if c.get('edge')=='1':
                c.set('style',c.get('style')+'jumpStyle=arc;jumpSize=8;')
                if 'foreign_key' in edge_data[c.get('id')]:
                    fk=edge_data[c.get('id')]['foreign_key']
                    for key,value in fk.items():c.set(key,value)
                    g=c.find('mxGeometry');g.set('x','0.55');g.set('y','-14')
                if c.get('value') in ('1','N','0..1'):
                    source=c.get('source','');g=c.find('mxGeometry')
                    g.set('x','0.65' if source.startswith('relation-') else '-0.65')
                    g.set('y','-12')
        return model


def chen(key,title,names,tables,overview=False,keys_only=False):
    from database_routing import hits_box
    owned=names.split(); owned=[n for n in owned if n not in JUNCTIONS]
    rels=[]
    for child in owned:
        for fk in tables[child]['fks']:
            if not overview or fk['parent'] in owned:
                rels.append((fk['parent'],child,fk))
    joins=[]
    for t,(a,b,v) in JUNCTIONS.items():
        if t in names.split():joins.append((a,b,v))
    refs=sorted(({a for a,_,_ in rels}|{a for a,b,_ in joins}|{b for a,b,_ in joins})-set(owned))
    allnames=owned+refs
    cols=4 if keys_only else 3
    rows=math.ceil(len(allnames)/cols)
    d=DataDiagram(key,title,3270 if keys_only else 3220,rows*(420 if keys_only else 690)+200,'2.4.1' if overview else '2.4.2')
    for i,t in enumerate(allnames):
        left=70+(i%cols)*(800 if keys_only else 1050);top=70+(i//cols)*(420 if keys_only else 690)
        cx=left+(385 if keys_only else 500);cy=top+(190 if keys_only else 250)
        d.node(t,NAMES[t],cx-165,cy-45,330,90,'box',font=20,bold=True,fill='#bfdbfe' if t not in refs else '#eff6ff')
        d.boxes.add(t)
        attrs=tables[t]['pk'] if keys_only else CHOOSE[t].split()[:6]
        for j,col in enumerate(attrs):
            ax=cx-135 if keys_only else left+55+(j%3)*300;ay=top+35 if keys_only else top+55 if j<3 else top+400
            label=ATTR.get(col,'Mã yêu cầu trả' if col=='return_id' else col)
            k=t+'-attr-'+col
            d.node(k,label,ax,ay,270,68,'ellipse',font=18,fill='#eff6ff',style='fontStyle=4;' if col in tables[t]['pk'] else '')
            d.boxes.add(k)
            ex,en=port(d,t,k);d.link(t,k,'',ex,en)
    # Reserve straight attribute fans before placing relationship diamonds.
    attribute_lines=[]
    for a,b,_,_,_,_ in d.links:
        rect={n['id']:n['rect'] for n in d.nodes}
        x,y,w,h=rect[a];xx,yy,ww,hh=rect[b];top=yy<y
        ex=(min(.88,max(.12,(xx+ww/2-x)/w)),0 if top else 1)
        en=(.5,1 if top else 0)
        attribute_lines.append((d.point(a,ex),d.point(b,en)))
    # Place relationship diamonds near their pair, in vacant corridors between entity clusters.
    connections=[]
    for a,b,fk in rels:
        v=tables[b];required=all(v['columns'][c]['required'] for c in fk['columns'])
        unique=fk_is_unique(v,fk['columns'])
        label=VERBS.get((a,b),'Liên kết')
        if 'decided_by' in fk['columns']:label='Xét duyệt'
        elif 'changed_by' in fk['columns']:label='Cập nhật'
        elif 'admin_id' in fk['columns'] and b=='user_status_history':label='Thực hiện'
        elif a=='users' and b=='order_returns':label='Yêu cầu'
        connections.append((a,b,label,'1' if required else '0..1','0..1' if unique else 'N'))
    connections += [(a,b,v,'N','N') for a,b,v in joins]
    for i,(a,b,label,leftcard,rightcard) in enumerate(connections):
        rects={n['id']:n['rect'] for n in d.nodes}
        x,y,w,h=rects[a];xx,yy,ww,hh=rects[b]
        mid=((x+w/2+xx+ww/2)/2,(y+h/2+yy+hh/2)/2)
        candidates=[]
        for py in range(30,int(d.height)-115,125):
            for px in range(30,int(d.width)-235,230):
                r=(px,py,220,110)
                if not any(overlaps(r,n['rect'],22) for n in d.nodes) and not any(hits_box(a,b,(px-12,py-12,244,134)) for a,b in attribute_lines):
                    score=abs(px+110-mid[0])+abs(py+55-mid[1])
                    candidates.append((score,px,py))
        assert candidates,(key,a,b)
        _,rx,ry=min(candidates)
        k='relation-'+str(i)
        d.node(k,label,rx,ry,220,110,'decision',font=18,fill='#dbeafe')
        d.boxes.add(k)
        ex,en=port(d,a,k);d.link(a,k,leftcard,ex,en)
        ex,en=port(d,k,b);d.link(k,b,rightcard,ex,en)
    d.finish()
    for e in d.edges:e['start_arrow']='none';e['end_arrow']='none';e['arrow']=False
    d.chen_entities=allnames
    d.chen_junctions=[t for t in names.split() if t in JUNCTIONS]
    return d


def overall_chen(tables):
    # Business entities across all subsystems; tokens/audit/receipts stay in detailed pages.
    names=('users roles user_roles addresses categories brands tags product_tags products '
           'product_variants inventory carts cart_items wishlist_items orders order_items '
           'payment_transactions coupons coupon_categories order_returns reviews user_events '
           'user_preference_snapshots recommendation_telemetry notifications '
           'admin_notifications admin_notification_recipients')
    return chen('240a-overall-chen','Tổng quát · ER Chen',names,tables,overview=True)


def table_size(v):
    notes=[]
    if len(v['pk'])>1:notes.append('PK ('+', '.join(v['pk'])+')')
    for i,u in enumerate((u for u in v['unique'] if len(u)>1),1):
        notes.append('U'+str(i)+' ('+', '.join(u)+')')
    footer='\n'.join(notes)
    height=0 if not footer else len(wrapped(footer,720,16).splitlines())*20+16
    return 78+32*len(v['columns'])+height,footer,height


def table_rows(d,t,v,x,y,reference=False):
    """Every table copy includes every source column; no PK-only stubs."""
    fields=list(v['columns']);h,footer,fh=table_size(v)
    width=750;positions={}
    d.node(t,'',x,y,width,h,'box',fill='#ffffff',style='container=1;collapsible=0;')
    d.boxes.add(t)
    d.node(t+'-title',t+(' · tham chiếu' if reference else ''),x,y,width,46,'box',font=20,bold=True,fill='#eff6ff' if reference else '#bfdbfe')
    d.children[t+'-title']=t
    uq=[u for u in v['unique'] if len(u)>1]
    widths=[160,330,180,80]
    for r,field in enumerate([None]+fields):
        row=t+'-'+str(r)+'-row';ry=y+46+r*32
        d.node(row,'',x,ry,width,32,'box',fill='#ffffff',style='container=1;collapsible=0;')
        d.children[row]=t
        if field is None:values=['Khóa','Thuộc tính','Kiểu','NULL']
        else:
            c=v['columns'][field]
            marks=(['PK'] if field in v['pk'] else [])+(['FK'] if any(field in f['columns'] for f in v['fks']) else [])
            if (field,) in v['unique']:marks+=['UQ']
            marks+=['U'+str(i) for i,u in enumerate(uq,1) if field in u]
            values=['/'.join(marks),field,c['type'],'Không' if c['required'] else 'Có']
            positions[field]=(row,(ry+16-y)/h)
        cx=x
        for j,(text,w) in enumerate(zip(values,widths)):
            k=row+'-'+str(j)
            fill='#dbeafe' if field is None else '#eff6ff' if field in v['pk'] else '#ffffff'
            d.node(k,text,cx,ry,w,32,'box',font=16,bold=field is None,fill=fill,align='left' if j in (1,2) else 'center',wrap=False,style='spacing=4;')
            d.children[k]=row;cx+=w
    if footer:
        k=t+'-constraints';fy=y+78+len(fields)*32
        d.node(k,footer,x+5,fy,width-10,fh,'text',font=16,align='left',fill='#eff6ff')
        d.children[k]=t
    return positions


def connect_tables(d,tables,rels,rows):
    rect={n['id']:n['rect'] for n in d.nodes}
    for child,f in rels:
        a=f['parent'];b=child
        if a==b:sx,tx=1,1
        elif abs(rect[a][0]-rect[b][0])<10:
            # Same column: use the nearest outside corridor, avoiding a wrap through both sides.
            side=0 if rect[a][0]<d.width/2 else 1;sx,tx=side,side
        else:sx,tx=(1,0) if rect[a][0]<rect[b][0] else (0,1)
        label=f['columns'][0]+' → '+f['parentColumns'][0] if len(f['columns'])==1 else 'FK ghép\n'+', '.join(f['columns'][:2])+'\n'+', '.join(f['columns'][2:])
        d.link(a,b,label,(sx,.5),(tx,.5))
    d.finish()
    rect={n['id']:n['rect'] for n in d.nodes}
    for e,(child,f) in zip(d.edges,rels):
        v=tables[child]
        e['start_arrow']='ERmandOne' if all(v['columns'][c]['required'] for c in f['columns']) else 'ERzeroToOne'
        e['end_arrow']='ERzeroToOne' if fk_is_unique(v,f['columns']) else 'ERzeroToMany'
        e['foreign_key']=dict(fkTable=child,fkColumns=','.join(f['columns']),referencedTable=f['parent'],referencedColumns=','.join(f['parentColumns']))
    from database_routing import validate
    d.routing_stats=validate(d)
    return d


def overall_relational(tables,groups):
    plans=[]
    for _,title,names in groups:
        positions=[]; heights=[85,85]
        for t in names.split():
            col=min(range(2),key=lambda c:heights[c])
            positions.append((t,col,heights[col]))
            heights[col]+=table_size(tables[t])[0]+200
        plans.append((title,positions,max(heights)+10))
    bands=[max(p[2] for p in plans[:3]),max(p[2] for p in plans[3:])]
    d=DataDiagram('240b-overall-38-tables','Tổng thể · ERD đầy đủ 38 bảng',7350,sum(bands)+240,'2.4.2')
    rows={};found=[]
    for i,(title,positions,height) in enumerate(plans):
        gx=30+(i%3)*2440;gy=30 if i<3 else 130+bands[0]
        d.zone('domain-'+str(i),title,gx,gy,2360,bands[i//3])
        for t,col,y in positions:
            positions_for_table=table_rows(d,t,tables[t],gx+80+col*1250,gy+y)
            for field,point in positions_for_table.items():rows[(t,field)]=point
            found.append(t)
    assert set(found)==set(tables) and len(found)==38
    rels=[(t,f) for t,v in tables.items() for f in v['fks']]
    connect_tables(d,tables,rels,rows)
    d.overview_tables=found
    return d


def physical(key,title,names,tables):
    owned=names.split();rels=[(t,f) for t in owned for f in tables[t]['fks']]
    refs=sorted({f['parent'] for _,f in rels}-set(owned))
    preferred={'users','products','orders','order_returns','user_events','admin_notifications'}
    hubs=[t for t in owned if t in preferred]
    others=[t for t in owned if t not in hubs]+refs
    columns=[[],hubs,[]];heights=[60,60,60]
    heights[1]+=sum(table_size(tables[t])[0]+220 for t in hubs)
    for t in others:
        col=min((0,2),key=lambda c:heights[c]);columns[col].append(t)
        heights[col]+=table_size(tables[t])[0]+220
    d=DataDiagram(key,title,3500,max(heights)+80,'2.4.3')
    d.physical_tables=owned;rows={}
    for col,ts in enumerate(columns):
        y=60;x=70+col*1300
        for t in ts:
            for field,point in table_rows(d,t,tables[t],x,y,reference=t in refs).items():rows[(t,field)]=point
            y+=table_size(tables[t])[0]+220
    return connect_tables(d,tables,rels,rows)


def write_model_readme(out,records):
    text=['# 2.4. Thiết kế cơ sở dữ liệu','',
      '[Mở file tổng hợp](00-thiet-ke-co-so-du-lieu.drawio) bằng File → Open from → Device trên Draw.io. Bộ có **16 trang**. Hai trang đầu là ER Chen các thực thể nghiệp vụ chính với thuộc tính nghiệp vụ và **ERD tổng thể đầy đủ 38 bảng, 309 cột**. Sau đó là chuỗi đặt hàng Chen, sáu nhóm Chen chi tiết, sáu nhóm bảng vật lý đầy đủ và luồng lưu trữ hành vi. Bảng tổng thể không rút xuống chỉ PK/FK; bảng tham chiếu tại trang chi tiết cũng có đầy đủ thuộc tính. Không xuất ảnh/PDF.','',
      '| Mục | Trang | Nguồn |','|---|---|---|']
    for r in records:text.append('| '+r['section']+' | '+r['name']+' | [Draw.io]('+r['file']+') |')
    text += ['', '## Cách đọc hai mức mô hình','',
      '**2.4.1–2.4.2: Chen.** Hình chữ nhật là tập thực thể, hình thoi là mối quan hệ, elip là thuộc tính. Thuộc tính định danh được gạch chân. Đường nối không có mũi tên luồng xử lý. 1/N/0..1 mô tả lực lượng quan hệ; N thể hiện phía nhiều, không tự khẳng định mọi thực thể cha đều có con. Các thuộc tính được chọn ở mức khái niệm; không đưa kiểu SQL hoặc nhân đôi mọi FK thành elip. Ba bảng nối user_roles/product_tags/coupon_categories được biểu diễn tương ứng bằng quan hệ n:n Phân vai/Gắn nhãn/Áp dụng. Thực thể đã có mã riêng vẫn dùng mã đó, không mặc định biến thành thực thể yếu. Trang tổng quát chỉ tập trung chuỗi đặt hàng; các trang nhóm mở rộng phần dữ liệu còn lại.','',
      '**Bảng vật lý tại trang tổng thể và 2.4.3.** Mỗi bảng hiện đầy đủ thuộc tính từ migration. Hàng gồm Khóa, Thuộc tính, Kiểu, NULL; NULL = Không nghĩa là bắt buộc. PK/FK/UQ là khóa chính/ngoại/duy nhất; U1/U2 chỉ các bộ UNIQUE ghép được liệt kê dưới bảng. Bộ PK ghép cũng ghi dưới bảng. Theo yêu cầu ưu tiên dễ nhìn, đường chân quạ nối ở mức bảng và trải đầu nối trên toàn cạnh, không dồn vào hàng PK/FK. Nhãn đường ghi cột FK → cột được tham chiếu; FK ghép ghi đầy đủ bộ cột. XML giữ fkTable/fkColumns/referencedTable/referencedColumns để đối chiếu toàn bộ khóa. Cột tham gia FK ghép không phải một FK độc lập. Bảng tham chiếu vẫn hiện đủ cột. Chen dùng tiếng Việt; bảng/cột vật lý giữ tên source.','',
      'UQ chỉ xuất hiện tại hàng khi là khóa duy nhất đơn cột không điều kiện. Khóa ghép, partial/expression index, DEFAULT/CHECK và ON DELETE ghi trong từ điển. Không nối product_id telemetry sang products; liên kết nhấp/hiển thị là FK ghép tự tham chiếu. Các trường snapshot, coupon_code hoặc ref_id không có FK không bị tự thêm quan hệ vật lý. Đường không xuyên hộp chưa bảo đảm nhãn/đường không giao nhau trong mọi bố cục; cần kiểm tra trực tiếp sau import.','',
      '## Tài liệu bảng và vòng đời dữ liệu','',
      '- [Thực thể và quan hệ](2.4.1-thuc-the-va-quan-he.md).',
      '- [Từ điển đầy đủ 38 bảng](2.4.3-tu-dien-du-lieu.md) · [CSV](2.4.3-thiet-ke-38-bang.csv).',
      '- [Index, sáu view và trigger](2.4.3-index-va-view.md).',
      '- [Thiết kế lưu trữ hành vi](2.4.4-luu-tru-hanh-vi.md).','',
      '- [Rà soát độc lập và nguồn tham khảo](RA-SOAT-ERD.md).','',
      'Trang 2.4.4 là luồng dữ liệu bổ trợ; các kho PostgreSQL/Redis dùng hình kho dữ liệu. Cấu trúc bảng hành vi nằm riêng ở 2.4.2 và 2.4.3. recommendation_logs còn trong schema nhưng không thấy writer Java hiện hành. Guest không có bảng tài khoản riêng.','',
      '## Nguồn tham khảo ký pháp và thiết kế','',
      '1. [Trần Việt Hà — Mô hình quan hệ thực thể, Viblo](https://viblo.asia/p/mo-hinh-quan-he-thuc-the-entity-relationship-model-oOVlYEenl8W): nguồn người dùng chỉ định; áp dụng cách biểu diễn thực thể/quan hệ/thuộc tính và phân biệt mức khái niệm với chuyển sang quan hệ. Không sao chép mô hình nghiệp vụ trong ví dụ.',
      '2. [Draw.io — Entity relationship tables](https://www.drawio.com/docs/diagram-types/entity-relationship-tables/): bảng, hàng thuộc tính và kết nối khóa ở mức lược đồ quan hệ.',
      '3. [Draw.io — Crow’s foot notation](https://www.drawio.com/docs/tutorials/crows-foot-notation/): ký hiệu lực lượng quan hệ trên lược đồ bảng vật lý.',
      '4. [PostgreSQL 16 — Constraints](https://www.postgresql.org/docs/16/ddl-constraints.html): đối chiếu PK/FK/UNIQUE/NOT NULL/CHECK. Source Flyway V1–V24 mới là căn cứ cấu trúc cụ thể của HCL Fashion.','',
      '5. [Draw.io — Insert from SQL](https://www.drawio.com/docs/manual/insert/insert-sql/): mỗi bảng cần các hàng thuộc tính được định nghĩa trong SQL; phần kết nối vẫn cần kiểm tra riêng. Không lấy mẫu trên mạng để suy diễn schema của dự án.','',
      '## Kiểm tra và giới hạn','',
      '**Cập nhật định tuyến 10/11/2026:** trải đầu nối vật lý trên 80% chiều dài cạnh bảng; tăng khoảng cách giữa bảng và làn nối lên khoảng 24 px. Đường cùng cột dùng cùng hành lang ngoài bảng thay vì vòng từ trái sang phải. Giữ đoạn thẳng ngắn cho thuộc tính Chen và bật jumpStyle=arc tại giao cắt. Kiểm tra phân bố cổng trên cạnh bảng bên cạnh việc kiểm tra trùng đoạn. [Đo hình học trước sửa](routing-before.json) · [Đo lại XML và khoảng cách đầu nối](routing-validation.json).','',
      'Đã chạy bộ tạo để kiểm tra XML, ID, parent và nhóm hàng, đầu nối, đủ cột, font tối thiểu 16, kích thước, hình không chồng và đường nối không xuyên các hình không liên quan. Không render ảnh, không thử import bằng giao diện Draw.io, không truy vấn hoặc đổi database. XML đọc được không thay cho đánh giá hình thức trên web.','',
      '[Kết quả kiểm tra](validation.json) · [Đối chiếu schema và hash nguồn](schema-evidence.json).','']
    (out/'README.md').write_text('\n'.join(text),encoding='utf-8')


def write_review(out,tables):
    text=['# Rà soát ERD — 09/11/2026','',
      'Lần rà soát này đọc lại các migration hiện tại theo số phiên bản V1–V24. Cột, kiểu, nullable, mặc định và quan hệ được tổng hợp từ CREATE/ALTER hiện hành; không lấy số cột hoặc schema từ hội thoại hay từ sơ đồ cũ. Không truy vấn database runtime. Tên mô tả tiếng Việt là nhãn trình bày, không thay định nghĩa SQL.','',
      '## Kết quả và điều chỉnh','',
      '- Trang tổng thể trước chỉ chọn PK/FK, làm mất email, giá, trạng thái, số lượng và các thuộc tính khác. Đã thay bằng đầy đủ mọi cột của 38 bảng trong một sơ đồ tổng thể, giữ nguyên các liên kết khóa ngoại.',
      '- Bảng trong các trang nhóm, kể cả bảng tham chiếu, cũng hiện đầy đủ tên cột, kiểu PostgreSQL, NULL và ký hiệu khóa. Bảng roles và các bảng nối có thể thực sự chỉ có hai cột; không thêm cột để đủ số dòng.',
      '- Tất cả bảng có cùng cấu trúc hàng. Không thu nhỏ font để nhét vào trang cố định; kích thước nhóm/canvas được tính theo chiều cao thực tế của các bảng. Dùng trang chi tiết khi đưa vào báo cáo; bản tổng thể nhiều bảng cần khổ lớn hoặc xem phóng to.',
      '- Trang Chen tổng quát đã bổ sung các thuộc tính nghiệp vụ thay vì chỉ mã định danh. Chen là mức khái niệm có chọn lọc; bản vật lý mới là nơi đối chiếu đầy đủ từng cột. Thuộc tính khóa vẫn gạch chân, quan hệ hình thoi, không dùng mũi tên luồng xử lý.',
      '- Xét lực lượng quan hệ theo cả PK và UNIQUE. Với telemetry, UNIQUE(impression_id) là tập con của FK ghép nên mỗi IMPRESSION có tối đa một CLICK. Sửa đầu nối tự tham chiếu thành 0..1; không coi FK ghép luôn là quan hệ một-nhiều.',
      '- U1/U2 nhận diện từng bộ UNIQUE ghép, PK ghép được ghi theo bộ. Partial/expression unique index không bị biến thành UNIQUE toàn cột; định nghĩa và điều kiện vẫn được ghi trong tài liệu index.',
      '- Giữ đúng các khác biệt: product_id telemetry không FK sang products; snapshot và coupon_code không được thêm FK theo suy đoán; phiên bản placement/pool_source/item_origin lấy thay đổi V24.','',
      '## Kiểm kê từ SQL hiện tại','',
      '| Bảng | Số cột | PK | FK (số bộ ràng buộc) | Migration tạo bảng |',
      '|---|---:|---|---:|---|']
    for t,v in sorted(tables.items()):
        text.append('| '+' | '.join([t,str(len(v['columns'])),', '.join(v['pk']),str(len(v['fks'])),v['source']])+' |')
    text += ['', '## Nguồn đọc lại để đối chiếu','',
      '1. [Draw.io — Insert from SQL](https://www.drawio.com/docs/manual/insert/insert-sql/): hình entity chứa các hàng thuộc tính từ SQL. Áp dụng nguyên tắc đầy đủ thuộc tính ở bản vật lý; không dùng danh sách PK/FK làm đại diện toàn bảng.',
      '2. [Draw.io — Entity relationship tables](https://www.drawio.com/docs/diagram-types/entity-relationship-tables/): cấu trúc bảng và kết nối vào hàng khóa.',
      '3. [Draw.io — Crow’s foot notation](https://www.drawio.com/docs/tutorials/crows-foot-notation/): diễn đạt min/max ở hai đầu liên kết; không dùng mũi tên xử lý để thay quan hệ dữ liệu.',
      '4. [PostgreSQL 16 — Constraints](https://www.postgresql.org/docs/16/ddl-constraints.html): PK/UNIQUE/FK/CHECK/NOT NULL, ràng buộc ghép và cách xử lý NULL.',
      '5. [Viblo — Mô hình quan hệ thực thể](https://viblo.asia/p/mo-hinh-quan-he-thuc-the-entity-relationship-model-oOVlYEenl8W): nguồn Chen người dùng chỉ định, chỉ áp dụng ký pháp và bước mô hình hóa; không lấy schema ví dụ làm schema HCL Fashion.','',
      '## Sửa định tuyến — 10/11/2026','',
      '853 cặp đường trong bản trước có đoạn thẳng trùng nhau. Bộ định tuyến mới tránh tuyến đã có, chia điểm ra/vào, tách tuyến ngay ngoài thực thể hoặc hàng khóa, và dùng cầu vượt tại giao cắt. Thuộc tính Chen nối bằng đoạn thẳng ngắn; hình thoi không được đặt chặn các đoạn này. Không gộp quan hệ hoặc thay lực lượng quan hệ để giảm số đường. Kiểm tra độc lập từ XML đã xuất ghi nhận 0 cặp trùng đoạn và 0 đường xuyên hình không liên quan trên cả 16 trang; xem routing-before.json và routing-validation.json. Các giao cắt ngang/dọc vẫn có thể tồn tại, số liệu này không khẳng định mọi nhãn đều tối ưu khi xem trên web.','',
      '## Mức kiểm chứng','',
      'Bộ tạo kiểm tra XML sau xuất: đủ 38 bảng, 309 cột và 52 FK, đối chiếu tên bảng/cột được lưu trên từng đường. Đầu nối vật lý trải trên cạnh bảng để tránh bó cổng; nhãn FK thay việc neo vào hàng khóa. Bảng tham chiếu vẫn đủ cột. Ngoài ra kiểm tra trùng đoạn, phân bố cổng, đường xuyên hình, parent/ID và hash bảo vệ phần khác. Chưa kiểm tra hiển thị trên web, không xuất ảnh và không xác nhận schema runtime.','']
    (out/'RA-SOAT-ERD.md').write_text('\n'.join(text),encoding='utf-8')


def verify_export(out,tables,groups):
    """Check the exported artifact, including completeness and row endpoints."""
    root=ET.parse(out/'00-thiet-ke-co-so-du-lieu.drawio').getroot()
    pages=root.findall('diagram');assert len(pages)==16
    assert [p.get('id') for p in pages[:2]]==['240a-overall-chen','240b-overall-38-tables']
    overview={c.get('id'):c for c in pages[1].findall('.//mxCell')}
    assert all(t in overview for t in tables)
    overview_columns=0
    for t,v in tables.items():
        for i,(field,c) in enumerate(v['columns'].items(),1):
            row=t+'-'+str(i)+'-row'
            assert overview[row+'-1'].get('value')==field
            assert overview[row+'-2'].get('value')==c['type']
            assert overview[row+'-3'].get('value')==('Không' if c['required'] else 'Có')
            overview_columns+=1
    assert overview_columns==sum(len(v['columns']) for v in tables.values())==309
    overall_edges=[c for c in overview.values() if c.get('edge')=='1']
    assert len(overall_edges)==52
    assert all(c.get('source') in tables and c.get('target') in tables for c in overall_edges)
    actual_relations=set()
    for edge in overall_edges:
        assert edge.get('source')==edge.get('referencedTable') and edge.get('target')==edge.get('fkTable')
        actual_relations.add((edge.get('referencedTable'),edge.get('referencedColumns'),edge.get('fkTable'),edge.get('fkColumns')))
    expected_relations={(f['parent'],','.join(f['parentColumns']),t,','.join(f['columns'])) for t,v in tables.items() for f in v['fks']}
    assert actual_relations==expected_relations
    owners={k.replace('242','243'):names.split() for k,_,names in groups}
    seen=set();columns=0;fks=0;attributes=0;relationships=0
    for page in pages:
        key=page.get('id');cells={c.get('id'):c for c in page.findall('.//mxCell')}
        if key.startswith(('241','242')):
            for c in cells.values():
                style=c.get('style','')
                if c.get('edge')=='1':assert 'startArrow=none;' in style and 'endArrow=none;' in style
                if 'ellipse;' in style:attributes+=1
                if 'rhombus;' in style:relationships+=1
                if '-attr-' in c.get('id',''):
                    t,field=c.get('id').split('-attr-')
                    if field in tables[t]['pk']:assert 'fontStyle=4;' in style
        if key in owners:
            # Check every displayed copy, including external table references.
            for t,v in tables.items():
                if t not in cells:continue
                for i,(field,c) in enumerate(v['columns'].items(),1):
                    row=t+'-'+str(i)+'-row'
                    assert cells[row+'-1'].get('value')==field
                    assert cells[row+'-2'].get('value')==c['type']
            for t in owners[key]:
                assert t not in seen;seen.add(t)
                for i,(field,definition) in enumerate(tables[t]['columns'].items(),1):
                    row=t+'-'+str(i)+'-row'
                    assert cells[row+'-1'].get('value')==field
                    assert cells[row+'-2'].get('value')==definition['type']
                    assert cells[row+'-3'].get('value')==('Không' if definition['required'] else 'Có')
                    columns+=1
            for c in cells.values():
                if c.get('edge')=='1':
                    fks+=1
                    assert c.get('source')==c.get('referencedTable') and c.get('target')==c.get('fkTable')
                    assert 'ER' in c.get('style','')
    assert seen==set(tables) and columns==309
    assert fks==sum(len(t['fks']) for t in tables.values())==52
    assert attributes>100 and relationships>40
    telemetry_self=[e for e in overall_edges if e.get('source')=='recommendation_telemetry' and e.get('target')=='recommendation_telemetry']
    assert len(telemetry_self)==1 and 'endArrow=ERzeroToOne;' in telemetry_self[0].get('style')
    return dict(chenAttributes=attributes,chenRelationships=relationships,physicalColumnsChecked=columns,overviewColumnsChecked=overview_columns,tableBoundForeignKeys=fks,referenceTablesFull='PASS',telemetrySelfCardinality='PASS')

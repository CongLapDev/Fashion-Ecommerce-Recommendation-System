# -*- coding: utf-8 -*-
"""Build Chapter 2.4 editable XML and a migration-derived dictionary; never run DDL."""
from pathlib import Path
from xml.etree import ElementTree as ET
import csv
import hashlib
import json
import re

from build_architecture_drawio import Architecture

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / 'docs/diagrams/database-20261109'
MIG = ROOT / 'backend/src/main/resources/db/migration'
BASE = json.loads((ROOT/'docs/diagrams/chapter-2/data/data_dictionary.json').read_text(encoding='utf-8'))
MEANINGS = {t['name']: t['meaning'] for t in BASE['tables']}
GROUPS = [
 ('242a-account','Tài khoản và quyền truy cập','users roles user_roles addresses refresh_tokens email_verification_tokens password_reset_tokens security_audit_logs user_status_history'),
 ('242b-catalog','Sản phẩm và tồn kho','categories brands products product_variants product_images tags product_tags inventory'),
 ('242c-commerce','Giỏ hàng, đơn hàng và thanh toán','carts cart_items orders order_items payment_transactions order_status_history order_daily_counters'),
 ('242d-after-sales','Giảm giá, trả hàng và đánh giá','coupons coupon_categories order_returns inventory_return_receipts coupon_return_receipts reviews wishlist_items'),
 ('242e-behavior','Hành vi và hồ sơ gợi ý','user_events user_preference_snapshots recommendation_logs recommendation_telemetry'),
 ('242f-notifications','Thông báo nghiệp vụ','notifications admin_notifications admin_notification_recipients'),
]


def split_sql(s, delimiter=','):
    """Split outside SQL strings, parentheses and dollar-quoted function bodies."""
    result=[]; start=0; depth=0; quote=False; dollar=False; i=0
    while i<len(s):
        if not quote and s[i:i+2]=='$$': dollar=not dollar; i+=2; continue
        if dollar: i+=1; continue
        if s[i]=="'":
            if quote and s[i:i+2]=="''": i+=2; continue
            quote=not quote
        elif not quote:
            if s[i]=='(': depth+=1
            elif s[i]==')': depth-=1
            elif s[i]==delimiter and depth==0: result.append(s[start:i].strip()); start=i+1
        i+=1
    if s[start:].strip(): result.append(s[start:].strip())
    return result


def compact(s): return re.sub(r'\s+',' ',s).strip()


def schema():
    tables={}; indexes=[]; views=[]; extras=[]; alter_count=0
    files=sorted(MIG.glob('V*.sql'),key=lambda p:int(re.match(r'V(\d+)',p.name)[1]))
    def column(t, definition, source):
        m=re.match(r'(\w+)\s+(.+)',compact(definition)); name,rest=m.groups()
        typ=re.match(r'(?:DOUBLE PRECISION|\w+)(?:\([^)]*\))?',rest,re.I)[0]
        required=bool(re.search(r'\bNOT NULL\b|\bPRIMARY KEY\b',rest,re.I))
        default=re.search(r'\bDEFAULT\s+(.+?)(?=\s+(?:NOT NULL|CHECK\s*\(|REFERENCES\b|UNIQUE\b|PRIMARY KEY\b)|$)',rest,re.I)
        c=dict(name=name,type=typ.lower().replace('decimal','numeric').replace('int','integer') if typ.lower()=='int' else typ.lower().replace('decimal','numeric'),required=required,default=default[1] if default else '',definition=compact(definition),source=source)
        tables[t]['columns'][name]=c
        if re.search(r'\bPRIMARY KEY\b',rest,re.I): tables[t]['pk']=[name]
        if re.search(r'\bUNIQUE\b',rest,re.I): tables[t]['unique'].append([name])
        fk=re.search(r'REFERENCES\s+(\w+)\s*\(([^)]+)\)(?:\s+ON DELETE\s+(CASCADE|SET NULL|RESTRICT|NO ACTION|SET DEFAULT))?',rest,re.I)
        if fk: tables[t]['fks'].append(dict(columns=[name],parent=fk[1],parentColumns=[v.strip() for v in fk[2].split(',')],onDelete=fk[3] or 'NO ACTION',source=source))
    def constraint(t, definition, source):
        raw=compact(definition); named=re.match(r'CONSTRAINT\s+(\w+)\s+(.+)',raw,re.I)
        name,body=(named[1],named[2]) if named else ('',raw)
        tables[t]['constraints'].append(dict(name=name,definition=body,source=source))
        pk=re.match(r'PRIMARY KEY\s*\(([^)]+)\)',body,re.I)
        uk=re.match(r'UNIQUE\s*\(([^)]+)\)',body,re.I)
        fk=re.match(r'FOREIGN KEY\s*\(([^)]+)\)\s*REFERENCES\s+(\w+)\s*\(([^)]+)\)(?:\s+ON DELETE\s+(CASCADE|SET NULL|RESTRICT|NO ACTION))?',body,re.I)
        if pk: tables[t]['pk']=[v.strip() for v in pk[1].split(',')]
        if uk: tables[t]['unique'].append([v.strip() for v in uk[1].split(',')])
        if fk: tables[t]['fks'].append(dict(columns=[v.strip() for v in fk[1].split(',')],parent=fk[2],parentColumns=[v.strip() for v in fk[3].split(',')],onDelete=fk[4] or 'NO ACTION',source=source))
    for f in files:
        raw=re.sub(r'--[^\n]*','',f.read_text(encoding='utf-8'))
        for stmt in split_sql(raw,';'):
            s=compact(stmt)
            create=re.match(r'CREATE TABLE\s+(\w+)\s*\((.*)\)$',s,re.I)
            alter=re.match(r'ALTER TABLE\s+(\w+)\s+(.+)',s,re.I)
            idx=re.match(r'CREATE\s+(UNIQUE\s+)?INDEX\s+(\w+)\s+ON\s+(\w+)\s*((?:USING\s+\w+\s*)?\(.+)',s,re.I)
            view=re.match(r'CREATE (?:OR REPLACE )?VIEW\s+(\w+)\s+AS\s+(.+)',s,re.I)
            if create:
                t=create[1]; tables[t]=dict(name=t,meaning=MEANINGS[t],columns={},pk=[],unique=[],fks=[],constraints=[],source=f.name)
                for d in split_sql(create[2]):
                    if re.match(r'CONSTRAINT\b|PRIMARY KEY\b|UNIQUE\b|CHECK\b|FOREIGN KEY\b',d,re.I): constraint(t,d,f.name)
                    else: column(t,d,f.name)
            elif alter:
                t=alter[1]
                for action in split_sql(alter[2]):
                    alter_count+=1
                    add=re.match(r'ADD COLUMN (?:IF NOT EXISTS )?(.+)',action,re.I)
                    change=re.match(r'ALTER COLUMN (\w+) (.+)',action,re.I)
                    drop=re.match(r'DROP CONSTRAINT (\w+)',action,re.I)
                    if add: column(t,add[1],f.name)
                    elif re.match(r'ADD CONSTRAINT\b',action,re.I): constraint(t,action[4:],f.name)
                    elif drop:
                        tables[t]['constraints']=[c for c in tables[t]['constraints'] if c['name']!=drop[1]]
                        # PostgreSQL's automatic inline CHECK constraint names.
                        for c in tables[t]['columns'].values():
                            if drop[1]==t+'_'+c['name']+'_check': c['definition']=re.sub(r'\s+CHECK\s*\(.*\)$','',c['definition'],flags=re.I)
                    elif change:
                        c=tables[t]['columns'][change[1]]; op=change[2]
                        if op.upper()=='SET NOT NULL': c['required']=True
                        elif op.upper().startswith('SET DEFAULT '): c['default']=op[12:]
                        elif op.upper().startswith('TYPE '): c['type']=op[5:].lower()
                        else: raise AssertionError(action)
                    else: raise AssertionError(action)
            elif idx:
                indexes.append(dict(name=idx[2],table=idx[3],unique=bool(idx[1]),definition=idx[4],source=f.name))
                # Only simple, unconditional indexes become column-level unique keys.
                if idx[1] and re.fullmatch(r'\([\w, ]+\)',idx[4]): tables[idx[3]]['unique'].append([v.strip() for v in idx[4][1:-1].split(',')])
            elif view: views.append(dict(name=view[1],definition=view[2],source=f.name))
            elif s.upper().startswith(('CREATE TRIGGER','CREATE OR REPLACE FUNCTION')): extras.append(dict(definition=s,source=f.name))
    assert len(tables)==38 and len(views)==6
    raw_source='\n'.join(f.read_text(encoding='utf-8') for f in files)
    assert len(indexes)==len(re.findall(r'^CREATE\s+(?:UNIQUE\s+)?INDEX\s+',raw_source,re.M|re.I))
    assert sum(len(t['fks']) for t in tables.values())==len(re.findall(r'\bREFERENCES\s+\w+\s*\(',raw_source,re.I))
    assert set(tables)=={t for _,_,names in GROUPS for t in names.split()}
    for t,v in tables.items():
        assert v['columns'] and v['pk'],t
        for name in v['pk']: v['columns'][name]['required']=True
        for fk in v['fks']:
            assert set(fk['columns'])<=set(v['columns'])
            assert set(fk['parentColumns'])<=set(tables[fk['parent']]['columns'])
        v['unique']=list(dict.fromkeys(tuple(k) for k in v['unique']))
    assert not any(fk['parent']=='products' for fk in tables['recommendation_telemetry']['fks'])
    assert ('metadata',) not in tables['user_events']['unique']
    return tables,indexes,views,extras,files,alter_count


def ports(d,a,b):
    rect={n['id']:n['rect'] for n in d.nodes}
    x,y,w,h=rect[a]; xx,yy,ww,hh=rect[b]
    if a==b: return (1,.25),(1,.8)
    if abs(x-xx)<20:return ((.5,1),(.5,0)) if y<yy else ((.5,0),(.5,1))
    return ((1,.5),(0,.5)) if x<xx else ((0,.5),(1,.5))


def erd(key,title,names,tables):
    from database_diagram_shapes import chen
    return chen(key,title,names,tables)


def overview(tables):
    from database_diagram_shapes import chen
    names='users products product_variants orders order_items payment_transactions order_returns reviews'
    return chen('241-entities','2.4.1 Mô hình thực thể nghiệp vụ',names,tables,overview=True)


def behavior():
    from database_diagram_shapes import DataDiagram
    d=DataDiagram('244-behavior-storage','2.4.4 Lưu trữ dữ liệu hành vi',1930,1790,'2.4.4')
    nodes=[
      ('public','Hành vi trên web','VIEW_PRODUCT\nADD_TO_CART · ADD_TO_WISHLIST'),
      ('ingest','Kiểm tra và tiếp nhận','JWT hoặc session_id · Sản phẩm\nGiới hạn tốc độ · Chống lặp lượt xem'),
      ('durable','user_events','5 loại hành vi · JSONB metadata\nGuest: user_id trống, có session_id'),
      ('system','Mua hàng và đánh giá','PURCHASE · REVIEW\nSự kiện nghiệp vụ qua RabbitMQ'),
      ('redis','Ngữ cảnh phiên Redis','sess:{sessionId}:recent\nTối đa 20 cặp · TTL 2 giờ'),
      ('merge','Guest đăng nhập','Gắn sự kiện chưa có user_id\nTheo session_id · Cố gắng tối đa'),
      ('snapshot','user_preference_snapshots','Hồ sơ của tài khoản · JSONB điểm\nGiá ưu tiên · Phiên bản · Thời điểm'),
      ('engine','Tổng hợp hồ sơ sở thích','Đọc hành vi hợp lệ\nTạo / cập nhật dữ liệu dẫn xuất'),
      ('serve','Phục vụ gợi ý','Hồ sơ tài khoản + ngữ cảnh phiên\nBộ đệm và phương án dự phòng'),
      ('exposure','Hiển thị và nhấp gợi ý','Customer · Thông tin ký xác nhận\nKiểm tra quyền, thời hạn, chống lặp'),
      ('telemetry','recommendation_telemetry','IMPRESSION ↔ CLICK cùng bộ khóa\nLIVE / TEST · Vị trí · Nguồn'),
      ('report','Đo hiệu quả gợi ý','Hiển thị · Nhấp · CTR\nKhông biến lượt nhấp thành PURCHASE'),
    ]
    for i,(k,t,b) in enumerate(nodes):d.card(k,t,b,60+(i%3)*630,70+(i//3)*430,530,220,primary=k in {'durable','snapshot','telemetry'},store=k in {'durable','snapshot','telemetry','redis'})
    for a,b,label in [('public','ingest','HTTP'),('ingest','durable','Ghi bền vững'),('system','durable','Chống lặp bằng khóa sự kiện'),('ingest','redis','Cập nhật nếu có session'),('merge','durable','Gắn tài khoản sau đăng nhập'),('durable','engine','Đọc dữ liệu hành vi'),('engine','snapshot','Lưu kết quả tổng hợp'),('snapshot','serve','Hồ sơ dài hạn'),('redis','serve','Ngữ cảnh gần đây'),('exposure','telemetry','Ghi nhận đã kiểm tra'),('telemetry','report','Tổng hợp số liệu')]:
        ex,en=ports(d,a,b); d.link(a,b,label,ex,en,'async' if a=='system' else 'sync')
    return d.finish()


FIELD_MEANINGS={
 'id':'Định danh bản ghi','user_id':'Tài khoản liên quan','admin_id':'Tài khoản quản trị thực hiện/nhận','role_id':'Vai trò được gán','product_id':'Sản phẩm liên quan','variant_id':'Biến thể sản phẩm','category_id':'Danh mục liên quan','brand_id':'Thương hiệu','tag_id':'Nhãn sản phẩm','parent_id':'Danh mục cha','cart_id':'Giỏ hàng chứa mục','order_id':'Đơn hàng liên quan','order_item_id':'Dòng hàng đã mua','return_id':'Yêu cầu trả hàng','coupon_id':'Mã giảm giá liên quan','notification_id':'Nội dung thông báo',
 'email':'Địa chỉ thư điện tử','username':'Tên đăng nhập','password_hash':'Mật khẩu đã băm','full_name':'Họ tên','phone':'Số điện thoại','status':'Trạng thái theo CHECK/service','name':'Tên hiển thị','slug':'Tên định tuyến','description':'Nội dung mô tả','created_at':'Thời điểm tạo','updated_at':'Thời điểm cập nhật','added_at':'Thời điểm thêm','ordered_at':'Thời điểm đặt hàng','expires_at':'Thời điểm hết hạn','computed_at':'Thời điểm tổng hợp tương thích','last_computed_at':'Thời điểm tổng hợp hồ sơ hiện hành','paid_at':'Thời điểm xác nhận đã thanh toán','occurred_at':'Thời điểm sự kiện xảy ra','requested_at':'Thời điểm yêu cầu trả','decided_at':'Thời điểm xét duyệt','read_at':'Thời điểm đọc',
 'quantity':'Số lượng','reserved_quantity':'Số lượng đang giữ','reorder_threshold':'Ngưỡng cảnh báo tồn thấp','version':'Phiên bản khóa lạc quan','security_version':'Phiên bản bảo mật tài khoản','status_before_ban':'Trạng thái trước khi khóa','previous_status':'Trạng thái trước thao tác','email_verified_at':'Thời điểm xác minh email','token_hash':'Giá trị token đã băm','is_used':'Token đã sử dụng','is_revoked':'Refresh token đã thu hồi','device_info':'Thông tin thiết bị','ip_address':'Địa chỉ IP','user_agent':'Thông tin tác nhân trình duyệt','metadata':'Dữ liệu bổ sung JSONB; xem quy tắc từng bảng',
 'province':'Tỉnh/thành','district':'Quận/huyện','ward':'Phường/xã','street':'Địa chỉ chi tiết','is_default':'Địa chỉ mặc định','is_active':'Đang được sử dụng','sort_order':'Thứ tự hiển thị','image_url':'Đường dẫn ảnh','avatar_url':'Đường dẫn ảnh đại diện','avatar_public_id':'Mã ảnh đại diện tại Cloudinary','logo_url':'Đường dẫn logo','cloudinary_public_id':'Mã tài nguyên ảnh Cloudinary','is_primary':'Ảnh chính','sku':'Mã biến thể','size':'Kích cỡ','color':'Tên màu','color_hex':'Mã màu','price':'Giá biến thể','original_price':'Giá gốc tham chiếu','base_price':'Giá cơ sở','avg_rating':'Điểm đánh giá trung bình','review_count':'Số đánh giá','total_sold':'Tổng lượng đã bán','gender':'Nhóm giới tính','style':'Phong cách','material':'Chất liệu',
 'code':'Mã giảm giá','type':'Loại theo ràng buộc của bảng','value':'Giá trị giảm','min_order_amount':'Giá trị đơn tối thiểu','max_discount_amount':'Mức giảm tối đa','max_uses':'Giới hạn lượt sử dụng','used_count':'Lượt đã dùng','starts_at':'Thời điểm bắt đầu','order_number':'Mã đơn hàng','shipping_method':'Phương thức giao hàng','subtotal':'Thành tiền trước giảm','shipping_fee':'Phí giao hàng','discount_amount':'Số tiền giảm','total_amount':'Tổng tiền đơn','payment_method':'Phương thức thanh toán','payment_status':'Trạng thái thanh toán','coupon_code':'Mã giảm giá chụp theo đơn; không có FK','notes':'Ghi chú đơn','note':'Ghi chú xử lý','changed_by':'Tài khoản đổi trạng thái','order_date':'Ngày đánh số đơn','last_value':'Bộ đếm mã đơn trong ngày','method':'Phương thức giao dịch trực tuyến','amount':'Số tiền giao dịch','app_trans_id':'Mã giao dịch do ứng dụng cấp','zp_trans_id':'Mã giao dịch ZaloPay','raw_response':'Phản hồi cổng thanh toán dạng JSONB','reason':'Lý do nghiệp vụ','admin_note':'Ghi chú quản trị','decided_by':'Quản trị viên xét duyệt','items_fingerprint':'Dấu vân tay tập dòng hàng đã hoàn kho','rating':'Điểm đánh giá','content':'Nội dung','title':'Tiêu đề','is_read':'Đã đọc','ref_type':'Loại đối tượng tham chiếu nghiệp vụ','ref_id':'Định danh tham chiếu nghiệp vụ; không phải FK đa hình','source_event_id':'Định danh sự kiện nguồn chống lặp',
 'session_id':'Định danh phiên; cho phép nhận diện Guest','event_type':'Loại sự kiện','category_scores':'Điểm sở thích theo danh mục JSONB','brand_scores':'Điểm sở thích theo thương hiệu JSONB','tag_scores':'Trường điểm nhãn tương thích; không mặc định engine đang dùng','style_preferences':'Trường phong cách tương thích','avg_price_min':'Trường giá tương thích','avg_price_max':'Trường giá tương thích','preferred_price_center':'Tâm giá tương thích','price_preference':'Thống kê quan sát giá JSONB','interaction_count':'Số tương tác tổng hợp','schema_version':'Phiên bản cấu trúc hồ sơ','product_ids':'Tập mã sản phẩm JSONB legacy','clicked_product_id':'Sản phẩm được nhấp trong log legacy','source':'Nguồn dữ liệu legacy','response_id':'Định danh phản hồi gợi ý','render_id':'Định danh lần hiển thị','placement':'Vị trí hiển thị gợi ý','pool_source':'Nguồn tập ứng viên','fallback_reason':'Lý do dùng phương án dự phòng','item_origin':'Nguồn của từng mục gợi ý','position':'Vị trí mục trong danh sách','is_implicit':'Lượt nhấp được ghi nhận ngầm','impression_id':'Lượt hiển thị gốc của nhấp; thuộc FK ghép','provenance':'Nguồn LIVE/TEST phục vụ báo cáo',
}


def meaning(name):
    if name in FIELD_MEANINGS:return FIELD_MEANINGS[name]
    if name.startswith('shipping_'):return 'Thông tin giao nhận chụp theo đơn: '+FIELD_MEANINGS.get(name[9:],name[9:])
    if name.endswith('_snapshot'):return 'Giá trị lưu tại thời điểm đặt: '+FIELD_MEANINGS.get(name[:-9],name[:-9])
    raise AssertionError('Missing column meaning: '+name)


def csv_write(path,headers,rows):
    with path.open('w',encoding='utf-8-sig',newline='') as f:
        w=csv.writer(f); w.writerow(headers); w.writerows(rows)


def docs(tables,indexes,views,extras):
    rows=[]; text=['# 2.4.3. Thiết kế các bảng dữ liệu','',
      'Đối chiếu tĩnh Flyway V1–V24: 38 bảng ứng dụng; không tính flyway_schema_history. Không thực thi migration hoặc xác nhận trạng thái database đang chạy. DDL bên dưới là định nghĩa để tra cứu, không phải script triển khai độc lập.','',
      'PK: khóa chính; FK: khóa ngoại; UQ: khóa duy nhất. Khóa ghép được ghi theo cả bộ cột. Index có biểu thức/WHERE không được biến thành UNIQUE toàn cột. CHECK/DEFAULT và hành vi xóa tham chiếu giữ theo migration.','']
    for t,v in tables.items():
        text+=['## '+t+' — '+v['meaning'],'','| Cột | Kiểu | Bắt buộc | Mặc định | Khóa/liên kết | Ý nghĩa |','|---|---|---|---|---|---|']
        for name,c in v['columns'].items():
            marks=[]
            if name in v['pk']:marks.append('PK('+', '.join(v['pk'])+')')
            marks+=['UQ('+', '.join(u)+')' for u in v['unique'] if name in u]
            marks+=['FK('+', '.join(f['columns'])+') → '+f['parent']+'('+', '.join(f['parentColumns'])+'); DELETE '+f['onDelete'] for f in v['fks'] if name in f['columns']]
            row=[t,name,c['type'],'Có' if c['required'] else 'Không',c['default'] or '—','; '.join(marks) or '—',meaning(name),c['source']]
            rows.append(row);text.append('| '+' | '.join(str(x).replace('|','\\|') for x in row[1:7])+' |')
        text+=['','Khóa chính: `'+', '.join(v['pk'])+'`. Nguồn khởi tạo: `'+v['source']+'`.','',
          'Ràng buộc CHECK/UNIQUE/FK và định nghĩa cột có ràng buộc:', '', '```sql']
        text += [c['definition'] for c in v['columns'].values() if re.search(r'CHECK\s*\(',c['definition'],re.I)]
        text += [('CONSTRAINT '+c['name']+' ' if c['name'] else '')+c['definition'] for c in v['constraints']]
        text+=['```','']
    (OUT/'2.4.3-tu-dien-du-lieu.md').write_text('\n'.join(text),encoding='utf-8')
    csv_write(OUT/'2.4.3-thiet-ke-38-bang.csv',['Bảng','Cột','Kiểu','Bắt buộc','Mặc định','Khóa/liên kết','Ý nghĩa','Migration'],rows)
    idx=['# Index, view và cơ chế hỗ trợ dữ liệu','','Các index sau được khai báo tường minh trong migration; PostgreSQL còn tạo index cho PK/UNIQUE. Danh sách view là phép chiếu đọc, không tính thêm bảng nghiệp vụ.','', '| Index | Bảng | Unique | Định nghĩa | Nguồn |','|---|---|---|---|---|']
    for i in indexes:idx.append('| '+' | '.join([i['name'],i['table'],'Có' if i['unique'] else 'Không','`'+i['definition'].replace('|','\\|')+'`',i['source']])+' |')
    idx+=['','## Sáu view hiện hành','']
    meanings={v['name']:v['meaning'] for v in BASE['views']}
    for v in views:idx+=['### '+v['name'],'',meanings[v['name']],'','Nguồn: `'+v['source']+'`.','','```sql',v['definition'],'```','']
    idx+=['## Trigger tồn kho','','V11 khai báo `trg_product_variant_default_inventory`: sau khi thêm biến thể, tạo inventory mặc định nếu chưa có. FK + UNIQUE riêng chỉ giới hạn tối đa một bản ghi tồn; yêu cầu luôn có tồn kho còn được thực hiện qua trigger/luồng tạo.','']
    (OUT/'2.4.3-index-va-view.md').write_text('\n'.join(idx),encoding='utf-8')
    entities=['# 2.4.1. Thực thể và các mối quan hệ','','Tài khoản Customer/Admin dùng chung users và phân vai qua user_roles; Guest không cần một bảng tài khoản riêng. Sơ đồ tổng quát dùng ngôn ngữ nghiệp vụ; các đường nối của sơ đồ này không tuyên bố tất cả đều là FK vật lý.','', '| Nhóm | Bảng | Vai trò |','|---|---|---|']
    for _,title,names in GROUPS:
        for t in names.split():entities.append('| '+title+' | '+t+' | '+MEANINGS[t]+' |')
    entities+=['','## Quan hệ vật lý','','Tỷ lệ là khả năng được constraint cho phép: cha có thể chưa có bản ghi con. FK bắt buộc → mỗi con có đúng một cha; FK nullable → con có thể không có cha. FK ghép có ý nghĩa theo cả bộ cột.','', '| Bảng con / FK | Bảng cha / khóa | Cha của một con | Con của một cha | ON DELETE |','|---|---|---|---|---|']
    for t,v in tables.items():
        for f in v['fks']:
            parentcard='1' if all(v['columns'][c]['required'] for c in f['columns']) else '0..1'
            from database_diagram_shapes import fk_is_unique
            childcard='0..1' if fk_is_unique(v,f['columns']) else '0..n'
            entities.append('| '+' | '.join([t+'('+', '.join(f['columns'])+')',f['parent']+'('+', '.join(f['parentColumns'])+')',parentcard,childcard,f['onDelete']])+' |')
    entities+=['','## Điểm cần giải thích khi phản biện','','- User–Role, Product–Tag, Coupon–Category là n:n qua bảng nối có PK ghép.','- User–Cart, User–PreferenceSnapshot, Order–PaymentTransaction và Order–Return: một bản ghi cha có tối đa một con tương ứng. COD không đòi hỏi có giao dịch ZaloPay.','- Thông tin giao nhận trên orders và các trường *_snapshot trên order_items bảo toàn lịch sử. coupon_code và category_id_snapshot không có FK.','- product_id telemetry không tham chiếu FK đến products. FK telemetry là user_id và bộ (impression_id,user_id,render_id,product_id) tự tham chiếu. CHECK tách IMPRESSION/CLICK; UNIQUE(impression_id) giới hạn tối đa một CLICK cho một IMPRESSION.','- Một số bảng chỉ có vai trò kỹ thuật như token, biên nhận chống hoàn lặp và bộ đếm mã đơn; vẫn đưa vào từ điển đủ 38 bảng.','- ref_type/ref_id của thông báo là liên hệ nghiệp vụ, không vẽ FK đa hình tưởng tượng.','']
    (OUT/'2.4.1-thuc-the-va-quan-he.md').write_text('\n'.join(entities),encoding='utf-8')
    (OUT/'2.4.4-luu-tru-hanh-vi.md').write_text('''# 2.4.4. Thiết kế lưu trữ dữ liệu hành vi người dùng

| Lớp dữ liệu | Lưu ở đâu | Nội dung / vai trò | Vòng đời |
|---|---|---|---|
| Hành vi gốc | PostgreSQL: user_events | VIEW_PRODUCT, ADD_TO_CART, ADD_TO_WISHLIST, PURCHASE, REVIEW | Bền vững; chưa thấy job retention riêng cho user_events |
| Ngữ cảnh phiên | Redis: sess:{sessionId}:recent | Sorted set các cặp sản phẩm–loại hành vi gần nhất | Tối đa 20 cặp; TTL 7200 giây được gia hạn khi upsert |
| Hồ sơ dài hạn | PostgreSQL: user_preference_snapshots | Điểm theo danh mục/thương hiệu, price_preference, số tương tác, schema_version | Một hồ sơ mỗi tài khoản; có thể tính lại từ dữ liệu đầu vào |
| Ứng viên dẫn xuất | Redis: rec:{userId}, rec:trending | Tập ứng viên phục vụ gợi ý | TTL hiện tại: tài khoản 7 giờ; trending 15 phút |
| Đo hiệu quả | PostgreSQL: recommendation_telemetry | IMPRESSION/CLICK, response/render, placement, nguồn, LIVE/TEST | Khác mục tiêu với user_events; không mặc định mọi nhấp trở thành hành vi PURCHASE |
| Log tương thích | PostgreSQL: recommendation_logs | Cấu trúc log cũ | Không thấy writer Java hiện hành; giữ trong ERD vì bảng vẫn tồn tại |

## Danh tính, nguồn ghi và chống lặp

- user_events cho phép user_id rỗng khi có session_id; CHECK bắt buộc có ít nhất một định danh. Guest có thể lưu sự kiện trong PostgreSQL, không chỉ trong Redis.
- API công khai tiếp nhận ba loại VIEW_PRODUCT/ADD_TO_CART/ADD_TO_WISHLIST; kiểm tra sản phẩm, metadata, danh tính và giới hạn tốc độ. PURCHASE/REVIEW xuất phát từ luồng nghiệp vụ phía máy chủ qua consumer.
- VIEW_PRODUCT có kiểm tra lượt xem cùng sản phẩm trong cửa sổ 5 phút. Đây là read-before-write, không có bảo đảm uniqueness như index V17.
- V17 tạo unique index có điều kiện trên (metadata ->> 'idempotencyKey'); không áp UNIQUE cho toàn cột metadata. Các sự kiện có idempotencyKey phù hợp dùng ON CONFLICT để tránh ghi lặp.
- Sau đăng nhập mật khẩu/Google, AuthEventMergeService cố gắng gắn các user_events của cùng session_id còn user_id IS NULL vào tài khoản. Lỗi gộp không làm thất bại đăng nhập. Không đổi sự kiện vốn đã thuộc tài khoản khác.
- PostgreSQL và Redis không được mô tả là một transaction phân tán. Ghi ngữ cảnh Redis có thể thất bại sau khi sự kiện bền vững đã được ghi.
- Telemetry yêu cầu Customer, loại Admin, xác minh thông tin ký và thời hạn. UNIQUE(user_id,render_id,product_id,event_type) chống ghi lặp; FK ghép liên kết nhấp về đúng hiển thị; provenance tách LIVE/TEST.

## JSONB và chỉ mục

metadata lưu thuộc tính bổ sung theo loại sự kiện; các khóa từ trình duyệt được giới hạn, dữ liệu như brand/price lấy theo sản phẩm phía máy chủ. Hồ sơ lưu các bản đồ điểm và cấu trúc thống kê giá dưới dạng JSONB. Không suy diễn tag_scores/style_preferences legacy là tiêu chí engine đang sử dụng.

Index user/type/time, user/time và session hỗ trợ truy vấn lịch sử; index reporting telemetry phục vụ thống kê. Index tồn tại không chứng minh mọi truy vấn đã tối ưu nếu chưa đo EXPLAIN trên dữ liệu thực. TTL Redis chỉ áp dụng dữ liệu Redis, không xóa user_events PostgreSQL.

Nguồn đối chiếu: V7, V9, V17, V18, V22, V24; BehaviorEventService, RedisSessionEventStore, RedisCandidateCache, UserEventPersistenceService/UserEventRepository, AuthEventMergeService, TelemetryIngestionService/TelemetryTokenService/TelemetryController. Chương 2.5 sẽ trình bày công thức/trọng số và xếp hạng; mục này tập trung cấu trúc và vòng đời lưu trữ.
''',encoding='utf-8')
    return len(rows)


def main():
    OUT.mkdir(parents=True,exist_ok=True)
    protected={str(p.relative_to(ROOT)):hashlib.sha256(p.read_bytes()).hexdigest() for p in (ROOT/'docs/diagrams').rglob('*') if p.is_file() and OUT not in p.parents}
    tables,indexes,views,extras,files,alter_count=schema()
    from database_diagram_shapes import physical,overall_chen,overall_relational
    pages=[overall_chen(tables),overall_relational(tables,GROUPS)]
    pages += [overview(tables)]+[erd(k,t,n,tables) for k,t,n in GROUPS]
    pages += [physical(k.replace('242','243'),t+' · Bảng vật lý',n,tables) for k,t,n in GROUPS]
    pages += [behavior()]
    count=docs(tables,indexes,views,extras)
    master=ET.Element('mxfile',host='app.diagrams.net',type='device')
    records=[]
    for d in pages:
        # Each native card is a movable group with editable text children.
        xml=d.xml(); model=xml.find('diagram/mxGraphModel'); cells=model.findall('root/mxCell'); ids={c.get('id') for c in cells}
        assert len(ids)==len(cells)
        for c in cells:
            for attr in ['parent','source','target']:
                if c.get(attr):assert c.get(attr) in ids
            assert 'image=' not in c.get('style','')
        cell_by_id={c.get('id'):c for c in cells}
        for c in cells:
            if c.get('vertex')=='1' and c.get('parent') not in ('0','1'):
                g=c.find('mxGeometry'); parent=cell_by_id[c.get('parent')].find('mxGeometry')
                for axis,extent in [('x','width'),('y','height')]:
                    assert float(g.get(axis,0))>=0
                    assert float(g.get(axis,0))+float(g.get(extent))<=float(parent.get(extent))+.01
        assert all(n['font']>=16 for n in d.nodes)
        for n in d.nodes:
            x,y,w,h=n['rect']; assert x>=0 and y>=0 and x+w<=d.width and y+h<=d.height
        boxes=[n for n in d.nodes if n['id'] in d.boxes]
        for i,a in enumerate(boxes):
            x,y,w,h=a['rect']
            for b in boxes[i+1:]:
                xx,yy,ww,hh=b['rect']; assert x+w<=xx or xx+ww<=x or y+h<=yy or yy+hh<=y,(a['id'],b['id'])
        master.append(xml.find('diagram'));ET.indent(xml,space='  ')
        (OUT/(d.key+'.drawio')).write_bytes(ET.tostring(xml,encoding='utf-8',xml_declaration=True))
        records.append(dict(file=d.key+'.drawio',name=d.name,section=d.section,cards=len(boxes),edges=len(d.edges)))
    ET.indent(master,space='  ')
    (OUT/'00-thiet-ke-co-so-du-lieu.drawio').write_bytes(ET.tostring(master,encoding='utf-8',xml_declaration=True))
    from database_diagram_shapes import verify_export
    artifact_checks=verify_export(OUT,tables,GROUPS)
    from database_routing import verify_routed_xml
    artifact_checks.update(verify_routed_xml(OUT))
    evidence=dict(tables=tables,indexes=indexes,views=views,extraObjects=extras,migrations={f.name:hashlib.sha256(f.read_bytes()).hexdigest() for f in files},protectedSHA256=protected)
    (OUT/'schema-evidence.json').write_text(json.dumps(evidence,ensure_ascii=False,indent=2),encoding='utf-8')
    assert all(hashlib.sha256((ROOT/p).read_bytes()).hexdigest()==h for p,h in protected.items())
    result=dict(pages=len(pages),chenPages=8,physicalPages=7,tables=len(tables),columns=count,explicitIndexes=len(indexes),views=len(views),alterActions=alter_count,foreignKeys=sum(len(t['fks']) for t in tables.values()),xml='PASS',minimumFont=16,cardOverlaps=0,connectorCardIntersections=0,protectedFiles=len(protected),protectedChanged=0,imageExports=0)
    result.update(artifact_checks)
    (OUT/'validation.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf-8')
    from database_diagram_shapes import write_model_readme,write_review
    write_model_readme(OUT,records)
    write_review(OUT,tables)
    print(json.dumps(result))


if __name__=='__main__':main()

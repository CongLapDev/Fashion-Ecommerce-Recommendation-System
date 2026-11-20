# -*- coding: utf-8 -*-
"""Chapter 2.5 and screen navigation: editable XML and report tables only."""
from pathlib import Path
from xml.etree import ElementTree as ET
import csv
import hashlib
import json
import re

from database_diagram_shapes import DataDiagram,port
from database_routing import verify_routed_xml

ROOT=Path(__file__).resolve().parents[1]
OUT=ROOT/'docs/diagrams/recommendation-ui-20261110'
JAVA=ROOT/'backend/src/main/java/com/conglapdev/fashionecommerce/recommendation/service'
ROUTES={}
COLORS={'customer':'#dbeafe','admin':'#dcfce7','payment':'#fef3c7','main':'#bfdbfe','neutral':'#eff6ff'}


def box(d,key,label,x,y,w=330,h=115,tone='customer',routes=(),action=False):
    d.node(key,label,x,y,w,h,'rounded' if action else 'box',font=19,bold=not action,fill=COLORS[tone])
    d.boxes.add(key)
    if routes:ROUTES.setdefault(d.key,{})[key]=list(routes)
    return key


def connect(d,a,b,label='',mode='sync'):
    ex,en=port(d,a,b);d.link(a,b,label,ex,en,mode)


def profile():
    d=DataDiagram('252-profile','2.5.2 · Xây dựng hồ sơ sở thích',1980,1410,'2.5.2')
    cards=[
      ('history','Lịch sử hành vi\nuser_events',60,80),
      ('cutoff','Lọc theo thời điểm\ncreated_at ≤ thời điểm tính',700,80),
      ('decay','Đóng góp từng hành vi\nw(e) × exp(−0,01 × tuổi ngày)',1340,80),
      ('price','Quan sát giá hợp lệ\nThêm giỏ · Yêu thích · Mua',60,430),
      ('snapshot','Hồ sơ sở thích\nDanh mục · Thương hiệu · Giá',700,430),
      ('aggregate','Cộng theo danh mục\nvà thương hiệu',1340,430),
      ('percentile','Thống kê giá\nSố quan sát · P25 · P75 · Trung bình',60,780),
      ('persist','Lưu snapshot PostgreSQL\nPhiên bản · Thời điểm tổng hợp',700,780),
      ('candidates','Chấm điểm ứng viên\nNăm tiêu chí + điều chỉnh giá',1340,780),
      ('cache','Lưu tập ứng viên Redis\nTối đa 150 mục · TTL 7 giờ',1340,1130),
    ]
    for k,t,x,y in cards:box(d,k,t,x,y,560,155,tone='main' if k in ('snapshot','persist') else 'neutral')
    for a,b,label in [('history','cutoff','Đọc theo tài khoản'),('cutoff','decay','Hành vi hợp lệ'),('decay','aggregate','Đóng góp có giảm theo tuổi'),('aggregate','snapshot','Bản đồ điểm'),('cutoff','price','Các loại quan sát giá'),('price','percentile','Giá dương từ metadata'),('percentile','snapshot','Phân vị và tâm giá'),('snapshot','persist','Upsert'),('persist','candidates','Đọc hồ sơ'),('candidates','cache','Xếp điểm và giữ top 150')]:connect(d,a,b,label)
    return d.finish()


def pipeline():
    d=DataDiagram('255-pipeline','2.5.5 · Quy trình gợi ý hai tầng',2080,1900,'2.5.5')
    d.zone('offline','Tính trước và làm mới nền',30,30,940,1790)
    d.zone('online','Xử lý yêu cầu gợi ý',1070,30,970,1790)
    left=[('trigger','Yêu cầu làm mới\nFreshness · Admin · Nghiệp vụ'),('read','Đọc lịch sử và danh mục\nTổng hợp hồ sơ sở thích'),('score','Chấm ứng viên\nNăm tiêu chí · Điều chỉnh giá'),('pool','Tập ứng viên Redis\nPersonalized / Trending')]
    right=[('request','Yêu cầu HOME / PDP\nTài khoản · Phiên · Ngữ cảnh'),('select','Chọn tập ứng viên\nPersonalized hoặc dự phòng'),('filter','Bổ sung ngữ cảnh và lọc\nCòn bán · Còn hàng · Chưa mua'),('session','Điều chỉnh theo phiên\nHành vi gần đây · Sản phẩm đang xem'),('rank','Chọn danh sách cuối\nĐa dạng hóa · Trộn nguồn ở PDP'),('present','Trả top K và hiển thị\nThông tin đo lường khi đủ điều kiện')]
    for i,(k,t) in enumerate(left):box(d,k,t,210,140+i*340,570,170,tone='main' if k=='pool' else 'neutral')
    for i,(k,t) in enumerate(right):box(d,k,t,1260,140+i*275,570,170,tone='neutral')
    for seq in [left,right]:
        for a,b in zip(seq,seq[1:]):connect(d,a[0],b[0])
    connect(d,'pool','select','Đọc bộ đệm')
    connect(d,'select','trigger','Thiếu pool và có dữ liệu',mode='async')
    return d.finish()


def cold_start():
    d=DataDiagram('256-cold-start','2.5.6 · Người dùng mới và khách',2030,2240,'2.5.6')
    box(d,'request','Nhận yêu cầu gợi ý',760,50,440,120,tone='main')
    d.node('identity','Có tài khoản\nđăng nhập?',800,310,350,150,'decision',font=19,fill='#dbeafe');d.boxes.add('identity')
    box(d,'user','Đọc tập ứng viên\ncá nhân hóa hợp lệ',140,600,520,150)
    box(d,'guest','Khách chưa đăng nhập\nĐọc ngữ cảnh phiên nếu có',1310,600,560,150)
    d.node('ready','Có tập ứng viên?',200,890,350,150,'decision',font=19,fill='#dbeafe');d.boxes.add('ready')
    box(d,'personal','Dùng tập cá nhân hóa',70,1180,480,140,tone='main')
    box(d,'enqueue','Yêu cầu tính nền nếu\nđã có hồ sơ hoặc hành vi',680,1180,570,150,action=True)
    box(d,'fallback','Dùng Trending\nThiếu thì lấy danh mục dự phòng',1150,1470,690,155,tone='neutral')
    box(d,'rank','Lọc sản phẩm và xếp lại\nTheo phiên / ngữ cảnh nếu có',730,1750,650,150)
    box(d,'result','Trả danh sách ngay\nKhông chờ tính nền',730,2030,650,130,tone='main')
    for a,b,l in [('request','identity',''),('identity','user','Có'),('identity','guest','Không'),('user','ready',''),('ready','personal','Có'),('ready','enqueue','Không'),('enqueue','fallback','Không chờ tính xong'),('guest','fallback',''),('personal','rank',''),('fallback','rank',''),('rank','result','')]:connect(d,a,b,l)
    return d.finish()


def screen_overview():
    from screen_navigation_models import simple_overview
    return simple_overview(ROUTES)


def guest_flow():
    from screen_navigation_models import guest
    return guest(ROUTES)


def customer_flow():
    from screen_navigation_models import customer
    return customer(ROUTES)


def admin_flow():
    from screen_navigation_models import admin
    return admin(ROUTES)


def write_tables(routes):
    events=[('VIEW_PRODUCT',1,'Xem sản phẩm','API hành vi'),('ADD_TO_CART',3,'Thêm sản phẩm vào giỏ','API hành vi / luồng giỏ'),('ADD_TO_WISHLIST',4,'Lưu sản phẩm yêu thích','API hành vi'),('REVIEW',5,'Đánh giá','Sự kiện nghiệp vụ phía máy chủ'),('PURCHASE','6 × min(q,3)','Mua hàng','Sự kiện nghiệp vụ phía máy chủ')]
    factors=[('Danh mục',.30,'Điểm theo danh mục của sản phẩm / điểm danh mục lớn nhất'),('Thương hiệu',.20,'Điểm theo thương hiệu / điểm thương hiệu lớn nhất'),('Tương tác',.20,'Đóng góp lịch sử của sản phẩm; không tính sản phẩm đã mua vào mẫu số đủ điều kiện'),('Phổ biến',.15,'log(1+độ phổ biến) / log(1+giá trị lớn nhất)'),('Đánh giá',.15,'Điểm làm trơn theo số đánh giá và trung bình danh mục, chia 5')]
    text=r'''# 2.5. Thiết kế hệ thống gợi ý sản phẩm

Đối chiếu mã nguồn hiện tại ngày 10/11/2026. Cơ chế là tổng hợp hồ sơ và chấm điểm theo quy tắc hai tầng, không có huấn luyện mô hình ML hoặc cộng tác lọc trong phạm vi triển khai này. Các hình là mô tả thiết kế theo source; ví dụ số bên dưới là minh họa, không phải kết quả đánh giá chất lượng.

## 2.5.1. Dữ liệu đầu vào và hành vi

| Nhóm | Dữ liệu | Công dụng | Nguồn |
|---|---|---|---|
| Danh mục sản phẩm | Sản phẩm, danh mục, thương hiệu, giá, đánh giá, trạng thái | Thuộc tính ứng viên và tín hiệu chấm điểm | Catalog read ports |
| Hành vi | Loại sự kiện, sản phẩm, danh mục, user/session, metadata, thời điểm | Tổng hợp sở thích và tương tác | user_events; UserBehaviorReader |
| Giao dịch | Sản phẩm đã mua, số lượng trong metadata | Đóng góp PURCHASE; loại sản phẩm đã mua | Luồng nghiệp vụ phía máy chủ |
| Tồn kho | Sản phẩm có biến thể bán được/còn hàng | Lọc cứng trước trả kết quả | Inventory read port |
| Ngữ cảnh | Phiên gần đây, sản phẩm đang xem, giỏ hàng | Điều chỉnh ý định ngắn hạn và giới hạn loại trừ | Redis session + request/cart read |
| Telemetry | IMPRESSION/CLICK có thông tin ký, vị trí và nguồn | Đo hiệu quả hiển thị; không tự là hệ số thứ sáu của engine | recommendation_telemetry |

Danh tính Guest dùng session; Customer có userId từ JWT. Trình duyệt không tự gửi PURCHASE/REVIEW như hành vi công khai. Giá/brand trong metadata cần được kiểm tra/bổ sung theo sản phẩm phía máy chủ. Phần cấu trúc lưu trữ, chống lặp và hợp nhất Guest đã trình bày ở 2.4.4.

## 2.5.2. Xây dựng hồ sơ sở thích

Hình: [Xây dựng hồ sơ](252-profile.drawio).

Với sự kiện e, thời điểm e không vượt thời điểm tính t:

$$a_e=w_e\,e^{-0.01\,ageDays(e,t)}$$

Điểm danh mục và thương hiệu là tổng a_e của các sự kiện thuộc nhóm tương ứng. Với cùng lịch sử và thời điểm đánh giá, phép tính phải xác định được. Giá chỉ quan sát từ ADD_TO_CART/ADD_TO_WISHLIST/PURCHASE có giá dương; một sự kiện đóng góp một quan sát giá theo source, không tự nhân bản quan sát theo số lượng mua.

Giá ưu tiên lưu số quan sát, P25, P75 và trung bình cộng (center). Phân vị nội suy tại vị trí p(n−1) trên tập giá tăng dần. Snapshot lưu PostgreSQL, có thời điểm và schema_version; dữ liệu ứng viên Redis là dẫn xuất có thể tạo lại. Không diễn giải tag_scores/style_preferences legacy là tiêu chí engine đang sử dụng.

## 2.5.3. Tiêu chí và trọng số

Trọng số **hành vi dài hạn**:

| Loại | Trọng số | Ý nghĩa | Nguồn phát sinh |
|---|---:|---|---|
'''
    for e,w,m,src in events:text+=f'| {e} | {w} | {m} | {src} |\n'
    text+='\nTrọng số **năm tiêu chí chấm ứng viên** là một lớp khác:\n\n| Tiêu chí | Trọng số | Tín hiệu |\n|---|---:|---|\n'
    for name,w,desc in factors:text+=f'| {name} | {w:.2f} | {desc} |\n'
    text+=r'''
Các trọng số này phản ánh cấu hình triển khai, tổng bằng 1. Chưa có căn cứ từ riêng source để gọi chúng là trọng số tối ưu. Chuẩn hóa mẫu số không dương trả 0, có chặn tín hiệu về [0,1]. Popularity có giới hạn lượt VIEW theo ngày trong HybridScoring.dailyCappedViews; không coi mọi lượt xem lặp là tín hiệu độc lập không giới hạn.

## 2.5.4. Công thức tính điểm và xếp hạng

Đặt C/B/I/P/R lần lượt là tín hiệu danh mục, thương hiệu, tương tác, phổ biến và đánh giá đã chuẩn hóa:

$$W=0.30C+0.20B+0.20I+0.15P+0.15R$$
$$BaseScore=W\times M_{price}\times B_{config}$$

B_config là recent-context-boost, mặc định 1.0 trong constructor; đây là hệ số cấu hình, không phải một tiêu chí thứ sáu hoặc công thức giống session boost. M_price = 1.0 khi chưa đủ ba quan sát hoặc dữ liệu giá không phù hợp; trong [P25,P75] là 1.2; ngoài khoảng này nhưng lệch tâm không quá 50% là 1.0, còn lại 0.8.

Điểm đánh giá làm trơn: R = [n/(n+5) × rating + 5/(n+5) × meanCatalog] / 5, chặn [0,1]; n=0 dùng meanCatalog/5. meanCatalog là trung bình có trọng số theo số review trên danh mục đầu vào. Giá trị phổ biến dùng log1p, không chuẩn hóa tuyến tính tùy ý.

Khi có phiên, tính tổng tín hiệu tương đồng theo danh mục/thương hiệu/giá, giảm một nửa mỗi 30 phút, sau đó:

$$M_{session}=1+0.5\frac{z}{z+1},\qquad OnlineScore=BaseScore\times M_{session}$$

Trọng số phiên khác dài hạn: VIEW=1, WISHLIST=2, CART=3. Tương đồng gồm 0.5 cho cùng danh mục, 0.3 cho cùng thương hiệu, cộng 0.2 × tương đồng giá theo log (OnlineRanking). Không gộp hai bảng trọng số hành vi. Lựa chọn greedy đa dạng hóa có thể thay thứ tự so với sắp OnlineScore đơn thuần; PDP có bổ sung ngữ cảnh và trộn nguồn.

Với giá dương p của ứng viên và p_e của sự kiện phiên:

$$sim_{price}(p,p_e)=\max\left(0,1-\frac{|\ln p-\ln p_e|}{\ln 3}\right)$$
$$sim(p,e)=0.5\mathbf{1}_{sameCategory}+0.3\mathbf{1}_{sameBrand}+0.2sim_{price}(p,p_e)$$
$$z=\sum_e v_e\,2^{-ageMinutes(e,t)/30}\,sim(p,e)$$

Sự kiện tương lai bị loại; giá không hợp lệ cho tương đồng giá bằng 0. Khi chọn greedy, nhân thêm 0.75 nếu ứng viên trùng danh mục với cả hai mục vừa chọn cuối; nhân thêm 0.75 nếu trùng thương hiệu với mục vừa chọn cuối. Hai điều kiện cùng xảy ra thì hai mức phạt cùng áp dụng. Chọn lại sau mỗi bước, không phải tính một lần rồi sort. Khi hòa điểm, OnlineRanking còn dùng ratingScore và productId để chọn xác định.

Ví dụ minh họa (giả sử các tín hiệu đã chuẩn hóa):

| Thành phần | Tín hiệu | Hệ số | Đóng góp |
|---|---:|---:|---:|
| C | 0.80 | 0.30 | 0.240 |
| B | 0.60 | 0.20 | 0.120 |
| I | 0.50 | 0.20 | 0.100 |
| P | 0.40 | 0.15 | 0.060 |
| R | 0.90 | 0.15 | 0.135 |
| Tổng W | | | **0.655** |

Nếu M_price=1.2 và B_config=1 thì BaseScore=0.786. Nếu z=1 thì M_session=1.25, OnlineScore=0.9825 trước lựa chọn đa dạng hóa. Đây không phải xác suất mua hàng và không phải số đo độ chính xác của mô hình. Source lưu điểm với làm tròn; không suy diễn thứ hạng cuối khi chưa xét các ứng viên khác và ràng buộc.

## 2.5.5. Quy trình tạo danh sách

Hình: [Quy trình hai tầng](255-pipeline.drawio).

Tính trước tổng hợp hồ sơ, chấm danh mục và giữ tối đa 150 ứng viên. Tầng online chọn pool, bổ sung ngữ cảnh PDP nếu hợp lệ, kiểm trạng thái sản phẩm/tồn kho/sản phẩm đã mua/loại trừ, điều chỉnh theo phiên rồi chọn danh sách. HOME/PDP GET nhận K từ 12 đến 20; contract gợi ý giỏ có limit riêng, không đồng nhất mọi endpoint.

Freshness theo hành vi và các yêu cầu Admin/nghiệp vụ có thể yêu cầu làm mới nền; lịch batch là opt-in, không mô tả mọi request đều tính lại toàn bộ hoặc luôn chờ tính nền. Cooldown và thời điểm worker không phải SLA cập nhật tức thì. Pool cá nhân TTL 7 giờ; Trending TTL 15 phút trong RedisCandidateCache, tách với lịch làm mới.

HOME, PDP, ADD_TO_CART và CART có context khác nhau. Sales/bestseller là xếp theo số bán, không gọi là cá nhân hóa. Giỏ đầy đủ dùng cho loại trừ; ngữ cảnh bị giới hạn không đồng nghĩa chỉ loại các sản phẩm trong phần ngữ cảnh. Không normalize chung pool cá nhân có điểm sẵn với toàn bộ ứng viên augment.

## 2.5.6. Người dùng mới và Guest

Hình: [Các nhánh phục vụ](256-cold-start.drawio).

| Trường hợp | Nguồn và cách xử lý |
|---|---|
| Có pool cá nhân hợp lệ | Dùng pool, sau đó vẫn lọc và xếp lại theo phiên/ngữ cảnh |
| Có tài khoản nhưng thiếu pool; có snapshot hoặc hành vi | Yêu cầu tính nền, request hiện tại dùng dự phòng |
| Tài khoản hoàn toàn mới, chưa có dữ liệu | Trending/danh mục dự phòng; không tự dựng hồ sơ giả |
| Guest có ngữ cảnh phiên | Pool dự phòng kết hợp ý định phiên; không có snapshot dài hạn riêng cho Guest |
| Không có phiên hoặc Redis phiên lỗi | Tiếp tục theo khả năng dự phòng của serving; không hứa có cá nhân hóa phiên |
| Hồ sơ ít dữ liệu | Tách với Guest; hệ số giá chỉ có hiệu lực khi đủ quan sát; không khẳng định mọi hồ sơ mỏng đều bị bỏ pool |

Việc đăng nhập có thể gắn sự kiện Guest còn chưa thuộc tài khoản; bước này là cố gắng tối đa. Telemetry có kiểm tra riêng về vai trò/chữ ký/thời hạn; không dùng khác biệt hai danh sách trên UI để chứng minh causal uplift.

## Nguồn đối chiếu

- HybridScoring.java, PreferenceComputationService.java, CandidateScoringService.java, OnlineRanking.java.
- RecommendationServingService.java, CartRecommendationService.java, RedisCandidateCache.java, RedisSessionEventStore.java.
- docs/architecture/09-two-tier-recommendation-engine.md; docs/requirements/10-cart-recommendation-upgrade.md; docs/progress/2026-11-08-recommendation-freshness.md.

Chương này trình bày thiết kế và ví dụ. Kết quả HTTP, thời gian phản hồi và đánh giá chất lượng đặt ở phần kiểm thử/đánh giá với điều kiện đo cụ thể, không chuyển số liệu lịch sử thành bảo đảm hiện tại.
'''
    (OUT/'2.5-thiet-ke-he-thong-goi-y.md').write_text(text,encoding='utf-8')
    with (OUT/'2.5-trong-so.csv').open('w',encoding='utf-8-sig',newline='') as f:
        w=csv.writer(f);w.writerow(['Lớp','Yếu tố','Trọng số','Diễn giải'])
        w.writerows([['Hành vi',e,v,m] for e,v,m,_ in events]+[['Tiêu chí',n,w,d] for n,w,d in factors])
    return events,factors


def ui_report(routes):
    text='''# 2.6. Thiết kế giao diện và điều hướng

[Một sơ đồ tổng quát ba vai trò](260-screen-overview.drawio).

Theo yêu cầu rút gọn, phần 2.6 hiện chỉ có một sơ đồ, ba màu: xanh dương cho Guest, vàng cho Customer và xanh lá cho Admin. Một luồng liên thông dùng chung trang chủ, sản phẩm và giỏ hàng; đăng nhập mở chức năng tài khoản, còn quyền Admin mở khu quản trị. Các nhánh gộp những màn hình và thao tác liên quan; không tách hộp thoại, điều kiện hay từng bước xác thực thành nhiều khối. Chú giải nằm ngay bên dưới. Các bản vai trò chi tiết trước đó không nằm trong file 2.6 hoặc file tổng hợp hiện hành. Khu công khai dùng chung cho các vai trò. [Đối chiếu vai trò và nguồn](2.6-vai-tro-va-doi-chieu.md).

## 2.6.1. Giao diện khách hàng

| Nhóm giao diện | Mục đích thiết kế | Nội dung và trạng thái cần mô tả |
|---|---|---|
| Trang chủ | Bắt đầu khám phá | Điều hướng, danh mục/sản phẩm và vùng gợi ý |
| Danh sách sản phẩm | Tra cứu và thu hẹp lựa chọn | Tìm kiếm, bộ lọc, sort, phân trang; đang tải/rỗng/lỗi |
| Chi tiết sản phẩm | Ra quyết định mua đúng biến thể | Ảnh, màu/size, giá/tồn, số lượng, giỏ/yêu thích/đánh giá |
| Giỏ hàng | Kiểm tra lựa chọn trước đặt | Guest local, Customer server, thay số lượng, xóa; không giữ tồn kho |
| Thanh toán | Hoàn tất thông tin đặt hàng | Địa chỉ, ship, coupon, ghi chú, COD/ZaloPay; kiểm tra lại phía máy chủ |
| Tài khoản và đơn hàng | Quản lý dữ liệu cá nhân/sau mua | Hồ sơ, địa chỉ, mật khẩu, đơn; quyền sở hữu và điều kiện hủy/trả/review |

## 2.6.2. Giao diện gợi ý

| Vị trí | Tác dụng | Thành phần source |
|---|---|---|
| Home | Gợi ý theo tài khoản/phiên hoặc dự phòng | RecommendationSection |
| PDP | Bổ sung sản phẩm theo ngữ cảnh đang xem | RecommendationSection + context |
| Sau thêm giỏ | Giữ người mua ở luồng hiện tại và đề xuất tiếp | CartRecommendationRail ở hộp thoại |
| Giỏ hàng | Gợi ý theo giỏ; bán chạy là nguồn khác | CartRecommendationRail/ProductRail và nguồn bestseller |

Mô tả tiêu đề, thẻ sản phẩm, thao tác chọn/xem/thêm giỏ và trạng thái tải/rỗng/lỗi theo component. Không đưa chi tiết token/queue vào trải nghiệm người mua. Một danh sách hiển thị khác không chứng minh chất lượng cá nhân hóa.

## 2.6.3. Giao diện quản trị

| Nhóm | Thiết kế cần giải thích |
|---|---|
| Bố cục chung | Thanh bên, vùng làm việc, tài khoản và thông báo |
| Catalog | Từ danh sách đến form thêm/sửa; ảnh, màu, SKU; references và tồn kho |
| Giao dịch | Danh sách/chi tiết đơn; trạng thái hợp lệ; trả hàng và lý do xét duyệt |
| Người dùng/đánh giá | Tìm/lọc, mở chi tiết, thao tác được phép và phản hồi |
| Báo cáo | KPI, bộ lọc, bảng/biểu đồ, xuất CSV và giới hạn diễn giải số liệu |

## Các hình giao diện nên đưa vào Word

Đợt này chỉ tạo nguồn Draw.io và tài liệu; chưa chụp màn hình hoặc tạo wireframe giả làm giao diện đã triển khai. Khi hoàn thiện báo cáo, chọn ảnh thật: Home, danh sách/PDP, giỏ, checkout, chi tiết đơn, các vị trí gợi ý chính, catalog Admin, xử lý đơn và báo cáo/gợi ý Admin. Có thể dùng hình con cho cùng một nhóm để tránh quá nhiều trang ảnh.

Mỗi ảnh có caption và đoạn mô tả: mục đích → bố cục chính → thao tác → trạng thái/kiểm tra. Ảnh dùng dữ liệu phù hợp để đưa vào báo cáo, tránh token/thông tin riêng. Nếu cần thiết kế trước triển khai, dùng wireframe và ghi đúng là wireframe; sơ đồ phân luồng không thay ảnh giao diện.

## Danh mục route hiện tại

Danh sách dưới đây được đọc từ frontend/src/App.tsx khi chạy bộ tạo. Path alias và màn hình có drawer/dialog không được đếm tùy tiện thành trang mới. Wildcard redirect không là màn hình nghiệp vụ riêng.

| Route | Phạm vi |
|---|---|
'''
    for r in routes:text+=f'| `{r}` | '+('Admin' if r.startswith('/admin') else 'Tài khoản đã đăng nhập' if r.startswith('/account') or r in ('/checkout','/wishlist') else 'Công khai / theo trạng thái phiên')+' |\n'
    (OUT/'2.6-thiet-ke-giao-dien.md').write_text(text,encoding='utf-8')
    with (OUT/'2.6-danh-muc-route.csv').open('w',encoding='utf-8-sig',newline='') as f:
        from screen_navigation_models import ROUTE_ROLES
        w=csv.writer(f);w.writerow(['Route','Vai trò qua wrapper','Các sơ đồ sử dụng'])
        for r in routes:w.writerow([r,', '.join(ROUTE_ROLES[r]),'; '.join(page for page,nodes in ROUTES.items() if any(r in rs for rs in nodes.values()))])


def write_bundle(name,pages):
    root=ET.Element('mxfile',host='app.diagrams.net',type='device')
    for d in pages:root.append(d.xml().find('diagram'))
    ET.indent(root,space='  ');(OUT/name).write_bytes(ET.tostring(root,encoding='utf-8',xml_declaration=True))


def main():
    OUT.mkdir(parents=True,exist_ok=True)
    protected={str(p.relative_to(ROOT)):hashlib.sha256(p.read_bytes()).hexdigest() for p in (ROOT/'docs/diagrams').rglob('*') if p.is_file() and OUT not in p.parents}
    app=(ROOT/'frontend/src/App.tsx').read_text(encoding='utf-8')
    routes=re.findall(r'<Route path="([^"]+)"',app);routes=[r for r in routes if r!='*']
    pages=[profile(),pipeline(),cold_start(),screen_overview()]
    represented={r for nodes in ROUTES.values() for rs in nodes.values() for r in rs}
    assert represented==set(routes),(represented-set(routes),set(routes)-represented)
    weights=[.30,.20,.20,.15,.15];assert abs(sum(weights)-1)<1e-10
    scoring=(JAVA/'CandidateScoringService.java').read_text(encoding='utf-8')
    assert '0.30 * category + 0.20 * brand + 0.20 * interaction + 0.15 * popular + 0.15 * rating' in scoring
    assert abs(sum(v*w for v,w in zip([.8,.6,.5,.4,.9],weights))-.655)<1e-12
    records=[]
    for d in pages:
        assert all(n['font']>=16 for n in d.nodes)
        for n in d.nodes:
            x,y,w,h=n['rect'];assert x>=0 and y>=0 and x+w<=d.width and y+h<=d.height,(d.key,n['id'])
        boxes=[n for n in d.nodes if n['id'] in d.boxes]
        for i,a in enumerate(boxes):
            x,y,w,h=a['rect']
            for b in boxes[i+1:]:
                xx,yy,ww,hh=b['rect'];assert x+w<=xx or xx+ww<=x or y+h<=yy or yy+hh<=y,(d.key,a['id'],b['id'])
        tree=d.xml();cells=tree.findall('.//mxCell');ids={c.get('id') for c in cells};assert len(ids)==len(cells)
        for c in cells:
            for attr in ('parent','source','target'):
                if c.get(attr):assert c.get(attr) in ids
            assert 'image=' not in c.get('style','')
        ET.indent(tree,space='  ');(OUT/(d.key+'.drawio')).write_bytes(ET.tostring(tree,encoding='utf-8',xml_declaration=True))
        records.append(dict(id=d.key,name=d.name,section=d.section,source=d.key+'.drawio',nodes=len(boxes),edges=len(d.edges)))
    write_bundle('00-goi-y-va-phan-luong-man-hinh.drawio',pages)
    write_bundle('2.5-he-thong-goi-y.drawio',pages[:3])
    write_bundle('2.6-phan-luong-man-hinh.drawio',pages[3:])
    from screen_navigation_models import verify_simple_navigation
    navigation_checks=verify_simple_navigation(pages,OUT)
    # The independent geometry verifier reads this conventional filename; no DB package changes.
    import tempfile
    with tempfile.TemporaryDirectory(dir=OUT) as temp:
        temp=Path(temp);(temp/'00-thiet-ke-co-so-du-lieu.drawio').write_bytes((OUT/'00-goi-y-va-phan-luong-man-hinh.drawio').read_bytes())
        geometry=verify_routed_xml(temp)
        geometry.pop('tablePortDistribution',None)
        (OUT/'routing-validation.json').write_bytes((temp/'routing-validation.json').read_bytes())
    events,factors=write_tables(routes);ui_report(routes)
    sources=[JAVA/name for name in ['HybridScoring.java','PreferenceComputationService.java','CandidateScoringService.java','OnlineRanking.java','RecommendationServingService.java','CartRecommendationService.java','RedisCandidateCache.java','RedisSessionEventStore.java']]+[ROOT/'frontend/src/App.tsx',ROOT/'frontend/src/components/RecommendationSection.tsx',ROOT/'frontend/src/components/CartRecommendationRail.tsx']
    sources += [ROOT/'frontend/src'/name for name in ['auth/ProtectedRoute.tsx','auth/AdminRoute.tsx','auth/AuthContext.tsx','components/StoreLayout.tsx','components/AccountShell.tsx','components/AdminLayout.tsx','components/CartDialogs.tsx','pages/LoginPage.tsx','pages/RegisterPage.tsx','pages/EmailActionPages.tsx','pages/CartPage.tsx','pages/CheckoutPage.tsx','pages/OrderDetailPage.tsx']]
    sources += sorted((ROOT/'frontend/src/pages').glob('Admin*Page.tsx'))
    (OUT/'source-evidence.json').write_text(json.dumps(dict(sourceSHA256={str(f.relative_to(ROOT)):hashlib.sha256(f.read_bytes()).hexdigest() for f in sources},protectedSHA256=protected,screenNodeRoutes=ROUTES),ensure_ascii=False,indent=2),encoding='utf-8')
    assert all(hashlib.sha256((ROOT/f).read_bytes()).hexdigest()==h for f,h in protected.items())
    result=dict(pages=len(pages),recommendationDiagrams=3,screenFlows=1,routes=len(routes),allRoutesRepresented=True,minimumFont=16,xml='PASS',shapeOverlaps=0,protectedFiles=len(protected),protectedChanged=0,imageExports=0,**geometry)
    result.update(navigation_checks)
    (OUT/'validation.json').write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding='utf-8')
    md=['# 2.5–2.6. Gợi ý sản phẩm và phân luồng màn hình','',
      '[Bộ tổng hợp 4 trang](00-goi-y-va-phan-luong-man-hinh.drawio) · [Riêng mục 2.5](2.5-he-thong-goi-y.drawio) · [Một sơ đồ ba vai trò cho 2.6](2.6-phan-luong-man-hinh.drawio). Mở bằng File → Open from → Device trên Draw.io. Không xuất SVG/PNG/PDF.','',
      '| Mục | Trang | Nguồn |','|---|---|---|']
    for r in records:md.append('| '+r['section']+' | '+r['name']+' | [Draw.io]('+r['source']+') |')
    md+=['','## Tài liệu đưa vào báo cáo','','- [Thiết kế gợi ý 2.5.1–2.5.6, bảng và công thức](2.5-thiet-ke-he-thong-goi-y.md) · [CSV trọng số](2.5-trong-so.csv).','- [Thiết kế giao diện và hướng chọn ảnh thật](2.6-thiet-ke-giao-dien.md) · [CSV route](2.6-danh-muc-route.csv).','','Phân luồng tổng thể tham khảo cách chia nhánh mua sắm/quản trị và tô màu theo ảnh người dùng cung cấp; nội dung màn hình đối chiếu App.tsx và component thực tế. Google là một phương thức đăng nhập; popup thêm giỏ, các trường checkout và lựa chọn COD/ZaloPay là thao tác/vùng UI, không phải route tự tạo. Nhóm điều hướng trung gian không có nghĩa có trang hoặc URL mới. Gợi ý Home/PDP/giỏ khác ngữ cảnh; bán chạy không bị đổi tên thành cá nhân hóa.','','Canvas giữ nội dung và tên vùng; tên hình/caption đặt trong Word. Các file có đối tượng native và tuyến nối tách đoạn, có cầu vượt. Không sửa bộ 2.2–2.4 hoặc mã ứng dụng. Không chụp màn hình, không tạo giao diện giả và chưa kiểm tra import bằng giao diện web. Các kiểm tra hình học không thay đánh giá trực quan trên Draw.io.','','[Kết quả](validation.json) · [Định tuyến XML](routing-validation.json) · [Nguồn và hash bảo vệ](source-evidence.json).','']
    (OUT/'README.md').write_text('\n'.join(md),encoding='utf-8')
    print(json.dumps(result))


if __name__=='__main__':main()

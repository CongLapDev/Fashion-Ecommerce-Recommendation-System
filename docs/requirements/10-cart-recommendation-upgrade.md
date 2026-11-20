# Giỏ hàng, gợi ý theo giỏ và lịch sử xem — as built 05/11/2026

Phạm vi được duyệt theo kế hoạch 04/11 và brief thực thi R1–R6. [Kế hoạch](../plans/2026-11-04-cart-recommendation-upgrade.md), [API](../api/01-current-api.md), [kiểm thử](../testing/cart-recommendation-upgrade.md), [bàn giao](../progress/2026-11-05-cart-recommendation-upgrade.md).

## Giỏ và giao diện

`CartProvider` có vòng đời ổn định dưới AuthProvider, dùng chung cho storefront. Snapshot mutation là nguồn cập nhật dòng hàng, badge, tổng đơn vị và tạm tính. Revision/generation loại GET cũ; identity epoch loại phản hồi của tài khoản trước, kể cả A→B→A. Storage event đồng bộ tab; một mutation được phép chạy tại một thời điểm trong mỗi provider. Account cart vẫn được server kiểm tra active/tồn/mức 10. Guest cart v3 đọc được v2, hydrate metadata theo lô và merge bằng contract cũ.

R1: account add/update/delete/merge khởi tạo cart bằng INSERT ON CONFLICT rồi khóa ghi hàng cart cha trước khi đọc collection. Không dùng EntityGraph tải items trước khi chờ khóa. Checkout giữ đường khóa hiện có. Hai tab được serialize ở backend; quantity update là giá trị tuyệt đối nên giá trị gửi sau vẫn có thể thay giá trị gửi trước theo thứ tự khóa. Không có giải quyết xung đột ý định chỉnh số lượng giữa thiết bị.

R2: account thành công toàn phần có quantityAdded bằng lượng request đã được chấp nhận, không lấy delta snapshot; metadata popup lấy dòng trả về. Guest 9+2 chấp nhận 1, 10+1 không tăng và không báo thành công. Storage giỏ lỗi phải báo “Không lưu được giỏ hàng”; lịch sử lỗi là best effort. Không tự replay POST sau 401/timeout. Mỗi mutation xác nhận thành công phát một ADD_TO_CART; không cam kết exactly-once khi mất phản hồi mạng.

PDP chọn màu/size và số lượng 1–10. Card resolve detail khi khách yêu cầu thêm: một variant active thì thêm trực tiếp; nhiều variant mở bộ chọn chung, không chọn size đầu tiên. Đổi màu loại size không tương thích. Mutation thành công chuyển sang một popup xác nhận duy nhất; không toast/ảnh bay/drawer. Popup có lượng thực thêm, ảnh/màu/size/đơn giá, tổng đơn vị/tạm tính, 4 gợi ý readonly tải độc lập và hai CTA. Escape/backdrop/X đóng; trap/restore focus, scroll lock, nền inert. Header đi thẳng `/cart`.

Trang giỏ: banner cảnh báo → giỏ/tạm tính → đã xem → gợi ý theo giỏ → bán chạy → Tiếp tục mua sắm. Section không có dữ liệu được ẩn, thứ tự còn lại giữ nguyên. Guest có metadata và tạm tính tham khảo, đăng nhập trước checkout. Empty/unavailable/pending không được checkout. Login hiển thị skippedItems, giữ merge max thay vì cộng. Không có section phong cách hoặc dòng tĩnh giỏ chưa giữ hàng. Banner giữ đúng chữ kế hoạch, HTML/CSS + SVG, không link/CTA/role alert. Nền canvas/font Be Vietnam Pro/nút primary/card 3:4 kế thừa storefront; riêng banner đỏ/đen/nền trắng.

## Recommendation và bán chạy

Owner adapters qua CartContextReader, EventCatalogReader, CatalogCardReader, SalesRankingReader và InventoryAvailabilityReader; Recommendation không truy cập repository module khác. Endpoint mới độc lập với HOME/PDP cũ, giữ k 12–20 và five-factor/cache/batch hiện có.

R3: account lấy toàn bộ giỏ từ JWT. Guest gửi context tối đa 100 variantId và exclusion toàn bộ giỏ tối đa 1000. Vượt giới hạn trả 400, không cắt ngầm; response báo totalVariantCount/contextVariantCount/contextLimited. Context phải thuộc exclusion; popup anchor phải thuộc giỏ và được đặt đầu. Account chọn addedAt DESC rồi variant UUID; frontend guest dùng thứ tự thêm mới nhất. Exclusion resolve toàn bộ membership theo chunk 500, loại mọi variant cùng product trước top N. Giới hạn 1000 guest là giới hạn payload bản đầu.

R4: gộp context cùng category+brand để chia đều tổng budget 40 ứng viên; nhóm đứng trước nhận phần dư. Trên 40 nhóm, 40 nhóm đầu có một lượt lấy; mọi context vẫn tham gia rerank. Anchor được ưu tiên ở nhóm đầu. Hợp nhất/dedup rồi normalize popularity một lần; giữ điểm cache gốc của item đã thuộc pool. Interleave 1 context : 2 pool, diversity trên prefix chung. Mỗi product trong giỏ chỉ có một ADD_TO_CART trong ngữ cảnh bộ nhớ, thay bản lặp trong session; không persist synthetic event. Guest giữ trending/catalog fallback + session + giỏ; không đòi đăng nhập.

Sales dùng totalSold > 0 DESC, productId ASC, public/active và có tồn; loại toàn bộ giỏ và sản phẩm recommendation trước top N. Inventory lọc trên các trang candidate để tiếp tục bổ sung đủ nếu có. Không đủ dữ liệu dương trả “Khám phá sản phẩm”, source discovery/CATALOG_FALLBACK. totalSold hiện là dữ liệu catalog/seed phục vụ demo, chưa phải bộ đếm doanh số thuần từ đơn website. Không có thuật toán mua kèm/outfit hoặc tuyên bố tăng doanh thu.

Response đã kèm card batch; lịch sử và legacy recommendation cũng hydrate bằng batch, không N detail HTTP. Đổi membership refresh gợi ý/bán chạy; đổi quantity giữ gợi ý ổn định. Popup thêm lại cùng món vẫn có revision mới. Recommendation lỗi không rollback giỏ hoặc chặn CTA/checkout. Bestseller reconcile bằng response/token mới từ server; không đánh lại position phía client và không xóa impression đã ghi.

### Ghi chú kỹ thuật: phạm vi normalize và khóa mutation

> `CartRecommendationPolicy.augment()` dedup hợp ứng viên từ mọi context rồi chuẩn hóa popularity với maxSold của **tập augment**, không phải augment cộng pool gốc. Item trùng pool giữ score pool nhờ putIfAbsent.
> Pool gốc từ readCartPool giữ điểm đã tính; base của augment là popularity fallback, không phải hybrid cá nhân hóa. Hai nguồn có thể khác thang điểm; session multiplier và diversity không bảo đảm khử chênh lệch này.
> Giữ chính sách hiện có trong phạm vi này. Calibration giữa hai nguồn là hướng đánh giá bằng dữ liệu/fixture hoặc A/B sau này, chưa có bằng chứng rằng rerank tự cân bằng hay tiết kiệm một round-trip DB cụ thể.

`findForMutation` không dùng EntityGraph có chủ đích: service transaction lấy khóa cart cha trước rồi mới tải items. Đây là ranh giới concurrency, không phụ thuộc Open Session in View. Không thêm eager graph chỉ để giống checkout; [sequence khóa giỏ](../diagrams/sequence/29-cart-mutation-locking.puml) mô tả thứ tự. Các số test ở báo cáo 05/11 là bằng chứng của lượt triển khai; lượt đồng bộ docs không tái chạy test ứng dụng.

## Lịch sử và telemetry

Local lịch sử chỉ lưu ID/thời điểm, tối đa 20/30 ngày, mới nhất trước; A→B→A đưa A lên đầu dù analytics dedup. Namespace guest/userId, chuyển guest cache một lần khi login thành công; không replay VIEW. Khi auth đang restore, PDP giữ view trong bộ nhớ tới khi identity sẵn sàng, giữ timestamp ban đầu và các view mới hơn trong cache, không ghi tạm vào Guest. AuthController vốn đã merge behavior khi password/Google login. Logout xóa hiển thị account ngay; refresh cũ không khôi phục identity.

Server chỉ lấy user từ JWT, lọc VIEW_PRODUCT trước group MAX(createdAt), sort thời điểm DESC/productId ASC, rồi phân trang và bỏ product không public để bổ sung tiếp. Không bảng mới; dùng index V9 hiện có. Source chưa có job prune VIEW: server có thể trả sản phẩm cũ hơn 30 ngày local. Dữ liệu server không bị TTL local loại; server dedup 5 phút khiến thứ tự giữa thiết bị có thể kém chi tiết hơn local. Render/history hydration không phát VIEW. Hàng lịch sử tối đa 8, readonly, giữ thứ tự và có thể trùng giỏ/gợi ý; sản phẩm hết tồn có nhãn, inactive bị ẩn.

V24 mở rộng placement HOME/PDP/ADD_TO_CART/CART/CART_BESTSELLER, pool BESTSELLER, origin SALES_RANKING, placement VARCHAR(32). Giữ dữ liệu V22 và HOME/PDP đã tồn tại. Server ký sau khi chốt danh sách/vị trí; chỉ Customer hợp lệ có token, không Guest/Admin. Metrics/admin filters nhận placement/pool mới. Recent views không tham gia CTR.

R6: IntersectionObserver yêu cầu ảnh tải thành công, >=50%/1 giây liên tục; theo visibility/reveal thực tế. Mọi modal che nền (bộ chọn, popup, gallery, auth) suspend/reset dwell nền; chỉ card trong modal trên cùng có thể tính. Card ngoài overflow không tính chỉ vì đã mount. Reconcile giữ provenance và chữ ký theo response tương ứng. ADD_TO_CART source được whitelist ở cả client/server; event chỉ gửi sau mutation thành công.

Không thay reserve/release/consume, trạng thái đơn hoặc cổng thanh toán. Thêm giỏ không giữ kho; concurrency checkout/rollback được xác minh bằng PostgreSQL riêng. V24 chưa áp dụng DB dev trong lượt này; không seed/reset/.env/push/merge/deploy.

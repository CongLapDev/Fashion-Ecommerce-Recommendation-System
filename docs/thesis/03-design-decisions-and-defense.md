# Quyết định thiết kế và câu hỏi phản biện

Đối chiếu source24/10/2026. Câu trả lời dưới đây dùng để giải thích lựa chọn và giới hạn, không phải tuyên bố hệ thống đã đạt mọi yêu cầu production. Xem thêm [ADR](../architecture/08-adr-summary.md), [decision log](../architecture/decision-log.md), [transaction](../architecture/10-transaction-consistency-and-locking.md), [security](../architecture/11-security-threat-model.md).

## A. Kiến trúc và dữ liệu

| # | Câu hỏi | Câu trả lời dựa trên hệ thống |
|---:|---|---|
| 01 | Vì sao modular monolith? | Một nhóm nhỏ, cần transaction thương mại nhất quán và vận hành đơn giản. Tách module/facade giúp thay đổi có biên; không phát sinh chi phí deploy/service discovery/distributed transaction của microservices. |
| 02 | Có thể gọi đây là microservices không? | Không. Backend là một ứng dụng triển khai chung, dùng một PostgreSQL. RabbitMQ/Redis không biến các package thành service độc lập. |
| 03 | Ranh giới module đã tuyệt đối một chiều? | Chưa. Auth↔User còn import hai chiều; Order vẫn truy cập AddressRepository. Tài liệu ghi nợ kỹ thuật thay vì vẽ kiến trúc lý tưởng như hiện trạng. |
| 04 | PostgreSQL, Redis, RabbitMQ khác nhau ở đâu? | PostgreSQL giữ dữ liệu giao dịch; Redis giữ cache/session context/coordination; RabbitMQ chuyển một số tác vụ sự kiện sau commit. Mất cache không được xem là mất đơn hàng. |
| 05 | Dữ liệu snapshot đơn hàng để làm gì? | Giữ tên/SKU/giá/địa chỉ của giao dịch tại checkout; chỉnh Catalog hoặc địa chỉ sau đó không được đổi nghĩa lịch sử mua hàng. Không đọc giá hiện tại để tính lại đơn cũ. |
| 06 | Flyway có thể sửa V1 để thêm cột? | Không sửa migration đã áp dụng để làm khớp docs. Tạo version tiếp theo, kiểm tra schema/checksum và backup trước migrate. Baseline hiện V1–V22. |
| 07 | UUID có giải quyết bảo mật? | Không. Khó đoán ID không thay ownership/role check. Endpoint customer vẫn phải xác thực chủ đơn/địa chỉ/review. |
| 08 | afterCommit đã bảo đảm không mất sự kiện? | Chưa. Nó tránh publish trước rollback nhưng process có thể chết sau commit trước publish. Transactional outbox là hướng nâng cấp, chưa được coi đã có. |

## B. Mua hàng, kho và thanh toán

| # | Câu hỏi | Câu trả lời dựa trên hệ thống |
|---:|---|---|
| 09 | Bỏ vào giỏ đã giữ hàng chưa? | Chưa. Reservation được tạo trong checkout transaction; giỏ không là cam kết tồn kho. Phải kiểm tra lại giá, active và available ở checkout. |
| 10 | Hai khách cùng mua SKU cuối? | Khóa dòng Inventory và kiểm tra quantity−reservedQuantity sau khóa; chuẩn hóa/gom variant rồi khóa theo thứ tự tăng dần. Kiểm thử concurrency/rollback mới là bằng chứng, không chỉ `if stock>0` ở frontend. |
| 11 | Vì sao vừa quantity vừa reservedQuantity? | quantity là tồn vật lý, reserved là phần đang giữ; available là chênh lệch. DELIVERED consume cả hai; hủy/expiry release reservation; hoàn hàng chỉ cộng quantity. |
| 12 | Vì sao checkout chia transaction? | Core đơn/kho/coupon commit trước khi tạo payment; lỗi provider được bù bằng transaction riêng. Không gọi toàn bộ checkout là một ACID transaction xuyên qua ZaloPay. |
| 13 | Tất cả HTTP provider đều nằm ngoài transaction? | Không. PaymentCreationService có đoạn gọi gateway trong requestProvider transaction khi khóa Order. Đây là tradeoff và điểm cần đo lock contention, không được diễn giải ngược. |
| 14 | Callback gửi lại có nhân đôi đơn/stock? | Payment/order transitions có guard và idempotency theo luồng; phải đối chiếu callback hợp lệ và trạng thái hiện tại. Chữ ký không thay state machine; browser redirect không là bằng chứng thanh toán cuối cùng. |
| 15 | Khách đóng trang ZaloPay thì sao? | Không mặc định đã hủy/đã trả tiền. Có verify/query/reconciliation và expiry theo cấu hình; pending phù hợp có thể mở lại payment URL. Không suy luận từ việc điều hướng UI. |
| 16 | Coupon được kiểm tra lúc nào? | Preview giúp UX; checkout consume khóa và kiểm tra lại quota/điều kiện/thời hạn. Preview không giữ lượt dùng. Return receipt chống giảm usage nhiều lần. |
| 17 | Đơn RETURNED nghĩa là hoàn tiền xong? | Không. Return APPROVED, Order RETURNED, payment PAID giữ nguyên. Liên hệ/đối soát/chuyển tiền ngoài hệ thống; không gắn nhãn REFUNDED. |
| 18 | Bảy ngày tính từ đâu? | Lần DELIVERED đầu trong history, không phải ngày đặt hoặc updatedAt. Điều kiện0≤elapsed≤7×24h tại lúc gửi; admin có thể xử lý yêu cầu hợp lệ sau đó. |
| 19 | Admin đồng thời approve/reject? | Khóa Order→Return, kiểm version và quyết định terminal; inventory/coupon receipt trong cùng transaction. Cùng thao tác terminal có thể idempotent, thao tác đối nghịch phiên bản cũ trả409. |
| 20 | Đã review rồi mới hoàn có xóa review? | Không. Đơn RETURNED mất quyền tạo review mới; review trước đó giữ nguyên. Đây là chính sách đã chốt, không biến hoàn hàng thành xóa lịch sử đánh giá. |
| 21 | Doanh thu sau hoàn phân kỳ ra sao? | Báo cáo tách delivered sales với giá trị hàng hoàn theo kỳ quyết định approve. Đọc định nghĩa metric/discount/shipping ở contract11D, không gọi returned amount là dòng tiền thực trả. |

## C. Bảo mật và người dùng

| # | Câu hỏi | Câu trả lời dựa trên hệ thống |
|---:|---|---|
| 22 | Ban sao vô hiệu JWT ngay? | Ban tăng securityVersion và revoke refresh; validator kiểm trạng thái/version hiện tại. Unban không giảm version nên access token cũ vẫn hỏng. |
| 23 | Hai Admin khóa chéo có mất Admin cuối? | Admin role row được dùng như mutex, kiểm target/actor sau khóa; chặn self-ban/last ACTIVE Admin. Đếm admin ngoài lock không đủ. |
| 24 | Unban tài khoản chưa kích hoạt thành ACTIVE? | Phục hồi statusBeforeBan; legacy thiếu trạng thái cũ dùng INACTIVE. Không tự xác minh email khi mở khóa. |
| 25 | Logout/đổi mật khẩu đều vô hiệu access JWT ngay? | Không. Hiện revoke refresh; reset/change password không tăng securityVersion như ban. Access JWT còn có thể hợp lệ đến expiry nếu không có điều kiện khác chặn. Đây là giới hạn cần cải thiện. |
| 26 | Refresh token lưu dạng gì? | Server lưu hash và kiểm expiry/revocation; rotate khi dùng, khóa user và reread token chống race. Frontend single-flight chỉ giảm refresh song song trong cùng browser context, không thay guard backend. |
| 27 | Vì sao CSRF tắt? | API dùng Bearer header/stateless thay cookie session tự động gửi. Vẫn cần xử lý XSS, CORS allowlist, bảo vệ token; không nói CSRF tắt đồng nghĩa toàn bộ web an toàn. |
| 28 | Dùng OAuth thì tin dữ liệu frontend? | Không. Backend xác minh ID token theo Google/client audience rồi mới liên kết/cấp phiên; không coi email/name từ request tự khai là chứng cứ định danh. |
| 29 | Ảnh upload có transaction cùng DB? | Cloudinary là dịch vụ ngoài; có cleanup/best-effort lifecycle nhưng không có ACID xuyên hai hệ thống. Có thể cần reconciliation asset orphan trong vận hành. |
| 30 | Rate limit local cache là bảo vệ toàn cụm? | Không được mặc định. Xác định implementation/key/store theo endpoint; cơ chế theo process không bảo đảm quota toàn cụm. Cần kiểm tra cấu hình và thử tải trước tuyên bố. |

## D. Gợi ý, giao diện và đánh giá

| # | Câu hỏi | Câu trả lời dựa trên hệ thống |
|---:|---|---|
| 31 | “AI” của đồ án là gì? | Recommendation hybrid theo tín hiệu có trọng số/decay và nội dung, hai tầng compute/serve. Không gán nhãn deep learning hoặc mô hình tự huấn luyện khi không có pipeline đó. |
| 32 | 60s đã thay batch6h? | Không. Sweeper60s giải phóng pending state RAM qua cooldown; batch6h làm refresh định kỳ theo cấu hình. Cả hai mặc định disabled; 60s không là thời gian tính job. |
| 33 | Mất Redis còn xem sản phẩm? | Catalog/Order vẫn ở DB. Recommendation có đường snapshot/fallback theo implementation; hiệu năng/khả năng một số chức năng giảm. Không cam kết mọi endpoint không lỗi nếu chưa fault-injection. |
| 34 | Dirty state có bền qua restart? | Không. UserFreshnessTracker dùng RAM, chưa durable queue/eviction đầy đủ. Batch/manual recompute và snapshot giúp phục hồi, không thay bảo đảm giao nhận durable. |
| 35 | Gợi ý có tăng doanh thu không? | Hiện chưa có A/B ngẫu nhiên để kết luận nhân quả. Telemetry đo exposure/click; ranking cần temporal evaluation/baseline theo tài liệu đánh giá. |
| 36 | Tại sao phải ký telemetry? | Hạn chế client tự khai product/placement không được server phát hành; kiểm user/render/expiry và dedup. Không ngăn mọi bot hoặc chứng minh người thật quan tâm. |
| 37 | 50%/1s có cộng các lần nhìn ngắn? | Không; dwell phải liên tục, reset khi rời viewport/tab không phù hợp. Fast-click ghi implicit impression để click không thiếu mẫu số. |
| 38 | SKU tự sinh là khóa duy nhất đáng tin? | Chỉ là gợi ý UX; admin có thể sửa, client chặn tổ hợp màu/size đã có nhưng backend/DB vẫn là lớp kiểm tra contract. Không suy ra tính duy nhất toàn hệ thống từ tên rút gọn. |
| 39 | Ảnh màu có mô hình Color riêng? | Chưa. Variant giữ color/colorHex/imageId; frontend nhóm màu và đồng bộ lựa chọn ảnh giữa các size. Không vẽ bảng Color không tồn tại. |
| 40 | Test hộp đen hay hộp trắng? | Có cả hai góc nhìn: unit dùng hiểu biết nhánh/trạng thái; integration/API/browser kiểm contract quan sát. Unit/integration/E2E là cấp độ, black/white box là kỹ thuật, không đồng nhất chúng. |
| 41 | Pass test có nghĩa production an toàn? | Không. Phải nêu profile, mock/provider thật, skipped/opt-in, số liệu tại commit. Browser H2/test doubles không chứng minh PostgreSQL/Cloudinary/ZaloPay production. |
| 42 | Điểm chưa hoàn thiện đáng ưu tiên? | Access-JWT invalidation khi đổi mật khẩu, outbox, boundary/import, durable freshness/lease fencing, đánh giá ranking/tải và deployment evidence; xem roadmap thay vì giấu giới hạn. |

## Cách trình bày khi được hỏi sâu

1. Nói chính sách nghiệp vụ trước, chỉ ra invariant và tình huống lỗi.
2. Mở sơ đồ phù hợp ở [bản đồ phản biện](../diagrams/defense/README.md), sau đó source/test trong RTM.
3. Nếu hỏi “đã đo chưa”, đưa bằng chứng đúng môi trường; nếu chưa đo thì nêu protocol và giới hạn.
4. Không đọc toàn bộ bảng khi thuyết trình. Chọn5–7 quyết định trọng tâm, dùng các mục còn lại để chuẩn bị hỏi đáp.

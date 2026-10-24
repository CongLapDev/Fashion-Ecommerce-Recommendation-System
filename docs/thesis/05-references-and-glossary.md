# Nguồn tham khảo, thuật ngữ và quy tắc trích dẫn

Danh mục phục vụ viết luận văn, ngày rà soát24/10/2026. Ưu tiên source dự án cho hiện trạng và tài liệu gốc cho khái niệm. Phiên bản trang online có thể mới hơn dependency khóa trong `backend/pom.xml`/`frontend/package-lock.json`; không dùng phiên bản trang làm phiên bản hệ thống.

## 1. Nguồn nội bộ

| Mã | Nguồn | Dùng cho |
|---|---|---|
| INT01 | [Hiện trạng](../current-system.md), [API](../api/01-current-api.md) | Chức năng/route/contract thực tế |
| INT02 | [Use case](../requirements/07-use-case-catalog.md), [RTM](../requirements/08-traceability-matrix.md), [NFR](../requirements/09-nonfunctional-requirements.md) | Phân tích yêu cầu/truy vết |
| INT03 | [Detailed design](../detailed_design.md), [diagrams](../diagrams/README.md) | Schema, UML, DFD |
| INT04 | [Spec recommendation09](../architecture/09-two-tier-recommendation-engine.md) | Công thức/pipeline và chỗ khác code được ghi rõ |
| INT05 | [Báo cáo kiểm thử](../testing/01-comprehensive-testing-report.md) | Phương pháp, testcase, command, kết quả theo mốc |
| INT06 | [Kết quả/giới hạn](04-results-limitations-and-roadmap.md) | Phạm vi kết luận và hướng phát triển |

Khi trích source: ghi repository, commit, path, class/method, ngày truy cập. Khi trích test execution: ghi report/commit/profile và phân biệt pass/skipped. Khi chèn hình: giữ tên hình, số thứ tự riêng của luận văn, nguồn “Tác giả xây dựng từ source…”, và nhãn đề xuất nếu có.

## 2. Tài liệu gốc để tham khảo lý thuyết

| Chủ đề | Nguồn chính thức | Cách dùng |
|---|---|---|
| Transaction propagation | [Spring Framework reference](https://docs.spring.io/spring-framework/reference/data-access/transaction/declarative/tx-propagation.html) | REQUIRED/REQUIRES_NEW và transaction scope; đối chiếu phiên bản Spring của dự án |
| Khóa PostgreSQL16 | [Explicit locking](https://www.postgresql.org/docs/16/explicit-locking.html) | Row lock, blocking/deadlock; không thay test concurrency thực tế |
| JWT | [RFC7519](https://www.rfc-editor.org/info/rfc7519/) | Token/claim; securityVersion là policy ứng dụng bổ sung |
| HMAC | [RFC2104](https://www.rfc-editor.org/rfc/rfc2104.html) | Xác thực thông điệp bằng khóa; không tự suy ra mã hóa payload |
| Quan sát viewport | [Intersection Observer specification](https://www.w3.org/TR/intersection-observer/) | Cơ chế intersection;50%/1s là policy dự án |
| Redis TTL | [EXPIRE command](https://redis.io/docs/latest/commands/expire/) | Expiration; TTL không là lịch bảo đảm refresh |
| Google ID token | [Verify Google ID token](https://developers.google.com/identity/gsi/web/guides/verify-google-id-token) | Backend verification/audience; không tin profile do client tự khai |
| React | [React documentation](https://react.dev/learn) | Component/state/effect, không xem React là framework backend |
| Kiểm thử UI | [Testing Library guiding principles](https://testing-library.com/docs/guiding-principles/) | Test hành vi gần cách người dùng thao tác |
| Vitest | [Vitest guide](https://vitest.dev/guide/) | Runner, mock, parameterized test; version lấy từ lockfile |
| PlantUML | [PlantUML guide](https://plantuml.com/guide) | Cú pháp/loại hình, không chứng minh nghiệp vụ đúng |

Đây là danh mục nguồn tham khảo, không phải trích nguyên văn. Khi đưa vào Word, dùng một chuẩn thống nhất (theo mẫu khoa, ví dụ IEEE), bổ sung ngày truy cập và thông tin tác giả/tổ chức từ trang gốc. Không tự đặt số trang/tên bài báo/DOI chưa kiểm chứng. Các công thức đánh giá và protocol được định nghĩa trực tiếp trong [tài liệu đánh giá](02-recommendation-evaluation.md).

## 3. Thuật ngữ dùng thống nhất

| Thuật ngữ | Nghĩa trong đồ án |
|---|---|
| Modular monolith | Một đơn vị triển khai backend, chia module nghiệp vụ |
| Facade / Port | Hợp đồng truy cập capability/dữ liệu qua ranh giới module |
| DTO | Dữ liệu trao đổi API, không đồng nhất entity lưu trữ |
| Aggregate / invariant | Nhóm trạng thái và quy tắc cần giữ nhất quán |
| ACID transaction | Transaction DB; không tự bao phủ HTTP/Cloudinary/SMTP |
| Pessimistic lock | Khóa DB trước kiểm tra/cập nhật cạnh tranh |
| Optimistic version | Phát hiện thay đổi từ phiên bản đã đọc, có thể trả409 |
| Idempotency receipt | Dấu vết một side effect đã thực hiện, chống replay |
| Compensation | Giao dịch bù sau khi bước trước đã commit |
| Reservation | Số lượng giữ cho đơn; khác tồn vật lý và hàng đã giao |
| Available quantity | quantity−reservedQuantity |
| SKU / Variant | Mã quản lý và biến thể bán được (màu/size/giá/ảnh) |
| DRAFT / ACTIVE | Trạng thái Catalog; khác active của variant hoặc user |
| PAID / RETURNED | Trạng thái thanh toán / trạng thái đơn; không thay nhau |
| Return APPROVED | Admin chấp nhận hoàn; không xác nhận đã chuyển tiền |
| Snapshot | Bản dữ liệu tại mốc giao dịch hoặc mốc compute |
| Cache / TTL | Bản tăng tốc có thời hạn; không là dữ liệu giao dịch gốc |
| Candidate | Sản phẩm ứng viên Tầng1, chưa chắc được phục vụ cuối |
| Rerank / complement | Xếp lại/trộn ngữ cảnh và sản phẩm bổ sung ở phục vụ |
| Cold start / thin history | User mới / ít lịch sử tương tác |
| Decay | Giảm ảnh hưởng tín hiệu theo thời gian |
| Freshness / cooldown | Độ mới / khoảng chặn compute quá dày |
| Batch / sweeper | Quét định kỳ tập dữ liệu / giải phóng pending state RAM |
| Lease / fencing | Quyền tạm thời / ngăn worker cũ ghi sau hết quyền; chưa đầy đủ fencing hiện tại |
| Impression / click | Exposure hợp lệ / tương tác được contract ghi nhận |
| CTR | Clicked impression chia impression cùng bộ lọc |
| Recall / NDCG | Bao phủ positive / chất lượng thứ tự so với tập chuẩn |
| Temporal leakage | Dùng thông tin tương lai để đánh giá quá khứ |
| Black/white box | Kỹ thuật theo hành vi bên ngoài / theo cấu trúc bên trong |
| Unit/integration/E2E | Cấp độ kiểm thử, khác cách phân loại black/white box |
| Mock / real provider | Thay thế phụ thuộc trong test / gọi dịch vụ thật |
| SLO / p95 | Mục tiêu dịch vụ / phân vị95 của mẫu đo |
| RPO / RTO | Mức mất dữ liệu / thời gian khôi phục mục tiêu; chưa có số đo bảo đảm |

## 4. Checklist khi chuyển sang báo cáo Word

- Giữ cấu trúc đề cương/mẫu trường; chọn hình vừa với mục, không nhét toàn bộ82 hình vào thân bài.
- Đưa ERD lớn, API112 mappings và inventory test vào phụ lục; chương chính dùng hình tổng quan + vài luồng quan trọng.
- Export SVG sang định dạng Word hỗ trợ bằng công cụ thích hợp; giữ file nguồn, không chụp màn hình chữ nhỏ.
- Che dữ liệu cá nhân, host/IP riêng, token, credentials; ảnh minh họa dùng tài khoản/dữ liệu demo được phép.
- Điền tên người hướng dẫn, ngày, số đo thực nghiệm bằng dữ liệu xác nhận; không tạo thông tin để lấp chỗ trống.

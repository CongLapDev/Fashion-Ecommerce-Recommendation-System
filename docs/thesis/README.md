# Bộ tài liệu viết đồ án và chuẩn bị phản biện

Đối chiếu **24/10/2026**, source `d123adf`, nhánh `feature/admin-catalog-refactor`. Bộ tài liệu bổ sung không thay thế code, không phải nghiệm thu runtime mới và chưa xác nhận production đã deploy. Mỗi phần phân biệt **hiện trạng**, **kết quả lịch sử**, **mục tiêu** và **đề xuất**. Không commit/push trong đợt này.

## Đọc theo chương luận văn

| Chương/mục | Tài liệu chính | Hình nên dùng |
|---|---|---|
| Đặt vấn đề, mục tiêu, phạm vi | [Bài toán và phương pháp](01-problem-scope-methodology.md), [phạm vi chức năng](../requirements/01-project-overview.md) | Context; phân rã chức năng |
| Cơ sở lý thuyết, công nghệ | [Nguồn tham khảo và thuật ngữ](05-references-and-glossary.md), [quyết định/phản biện](03-design-decisions-and-defense.md) | Modular monolith; pipeline hai tầng |
| Phân tích yêu cầu | [Use case chi tiết](../requirements/07-use-case-catalog.md), [NFR](../requirements/09-nonfunctional-requirements.md), [truy vết](../requirements/08-traceability-matrix.md) | Actor/use case; journey/activity; DFD |
| Thiết kế hệ thống | [Thiết kế chi tiết](../detailed_design.md), [transaction](../architecture/10-transaction-consistency-and-locking.md), [bảo mật](../architecture/11-security-threat-model.md), [lifecycle](../architecture/12-data-lifecycle-and-retention.md) | ERD; lớp; transaction; trust boundary; sequence/state |
| Cài đặt và giao diện | [Màn hình/hành vi](../design/01-screen-behavior-catalog.md), [khách hàng](../user-guide/01-customer-guide.md), [Admin](../user-guide/02-admin-guide.md) | Navigation; ảnh chụp nghiệm thu có chọn lọc |
| Kiểm thử và đánh giá | [Toàn bộ test](../testing/01-comprehensive-testing-report.md), [đánh giá gợi ý](02-recommendation-evaluation.md), [kết quả/giới hạn](04-results-limitations-and-roadmap.md) | Test environments; telemetry timing; giao thức đánh giá (đề xuất) |
| Triển khai, demo và vận hành | [Demo/xử lý lỗi](../user-guide/03-demo-and-troubleshooting.md), [runbook](../deployment/operations-runbook.md), [Azure/Vercel](../deployment/azure-vercel-demo.md) | Deployment local và demo tách riêng |
| Kết luận và hướng phát triển | [Kết quả/giới hạn](04-results-limitations-and-roadmap.md) | Không cần thêm hình nếu bảng đã đủ |

## Nguồn sự thật và cách trích

1. Code/config/Flyway quyết định hành vi hiện tại; đọc đường dẫn source trong từng tài liệu.
2. Bằng chứng chạy gắn commit, thời gian, profile và phạm vi mock; không cộng các lần test thành số test độc lập.
3. `.puml` là nguồn; SVG chỉ là bản xuất. [Danh mục sơ đồ](../diagrams/README.md) ghi chức năng từng hình; [bản đồ bổ sung](../diagrams/defense/README.md) ghi câu hỏi phản biện được giải thích.
4. Không dùng kế hoạch cũ làm kết quả đã triển khai. Không đưa card/JWT/secret hoặc snapshot người thật vào luận văn.
5. Với câu hỏi không có dữ liệu thực nghiệm, nói rõ chưa đo; dùng protocol ở mục đánh giá thay vì tự bịa số.

## Kịch bản phản biện nhanh

- “Vì sao không microservices?” → decision01, module graph và giới hạn import thực tế.
- “Hai khách tranh cùng SKU?” → inventory concurrency, row lock, available quantity và test9/10.
- “Khách trả hàng thì sao?” → return sequence/state, receipts và giữ payment PAID.
- “Khóa tài khoản sao JWT cũ hết hiệu lực?” → trust boundary, securityVersion và Admin ban sequence.
- “Đổi mật khẩu cũng chặn JWT ngay như ban không?” → **không được nói giống nhau**; source chỉ revoke refresh khi đổi/reset password, không tăng securityVersion ở hai đường này.
- “60 giây là thời gian tính gợi ý?” → freshness state/sweeper, batch6h và latency benchmark là ba khái niệm khác.
- “Gợi ý hiệu quả hơn bao nhiêu?” → phân biệt test correctness, latency và đánh giá chất lượng; chưa có causal uplift.
- “Có demo production chưa?” → deployment diagram là cấu hình dự kiến/chuẩn bị, kết quả deploy cần evidence riêng.

Danh mục được chốt khi mỗi chủ đề có vai trò, source và giới hạn; không vẽ thêm hình trùng nội dung chỉ để tăng số trang.

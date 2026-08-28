# Tài liệu Phân tích và Thiết kế Hệ thống

Thư mục này là bộ nguồn tài liệu sẵn sàng đưa vào báo cáo của hệ thống Fashion E-Commerce. Nội dung mô tả phạm vi đã duyệt, kiến trúc, luồng nghiệp vụ, thiết kế dữ liệu và baseline thiết kế giao diện trước khi bắt đầu triển khai.

## Thứ tự ưu tiên nguồn

Khi hai tài liệu có nội dung khác nhau, áp dụng thứ tự ưu tiên sau:

1. Tài liệu mới nhất và chuyên biệt nhất trong `docs/` về chủ đề đang xét.
2. Các tài liệu requirement, kiến trúc, database và sơ đồ đã duyệt trong mục lục này.
3. [`detailed_design.md`](detailed_design.md) cho chi tiết cấp trường dữ liệu và SQL.
4. [`implementation_plan.md`](implementation_plan.md) cho thứ tự triển khai và các phân tích lịch sử.
5. [`PLAN-fashion-ecommerce.md`](PLAN-fashion-ecommerce.md) và [`mo-ta-do-an.md`](mo-ta-do-an.md) chỉ dùng làm kế hoạch ban đầu và tài liệu bối cảnh.

Nếu kế hoạch cũ mâu thuẫn với tài liệu chuyên biệt mới hơn, tài liệu mới hơn là nguồn đúng. File [`DESIGN.md`](../DESIGN.md) ở thư mục gốc chỉ là nguồn chuẩn cho ngôn ngữ thị giác và UI token.

## Thứ tự đọc đề xuất

| Thứ tự | Chủ đề | Nguồn |
|------:|-------|--------|
| 1 | Phạm vi, actor, Must/Should Have | [`requirements/01-project-overview.md`](requirements/01-project-overview.md) |
| 2 | Ranh giới hệ thống và kiến trúc tổng thể | [`architecture/01-system-context.md`](architecture/01-system-context.md), [`architecture/02-high-level-architecture.md`](architecture/02-high-level-architecture.md) |
| 3 | Ranh giới module và quy tắc sync/async | [`architecture/03-modular-monolith.md`](architecture/03-modular-monolith.md) |
| 4 | Triển khai, bảo mật và luồng dữ liệu recommendation | [`architecture/05-deployment.md`](architecture/05-deployment.md), [`architecture/06-security-flow.md`](architecture/06-security-flow.md), [`architecture/07-recommendation-data-flow.md`](architecture/07-recommendation-data-flow.md) |
| 5 | Các quyết định kiến trúc | [`architecture/08-adr-summary.md`](architecture/08-adr-summary.md) |
| 6 | Use case và phần diễn giải | [`diagrams/use-case/06-text-review.md`](diagrams/use-case/06-text-review.md) |
| 7 | Bảy luồng tương tác quan trọng | [`diagrams/sequence/README.md`](diagrams/sequence/README.md) |
| 8 | Sơ đồ trạng thái và hoạt động | [`diagrams/state/README.md`](diagrams/state/README.md), [`diagrams/activity/README.md`](diagrams/activity/README.md) |
| 9 | Thiết kế dữ liệu logic và vật lý | [`database/01-domain-model.md`](database/01-domain-model.md), [`database/02-logical-data-model.md`](database/02-logical-data-model.md), [`database/03-physical-data-design.md`](database/03-physical-data-design.md) |
| 10 | Schema và tài liệu tham chiếu chi tiết | [`detailed_design.md`](detailed_design.md) |
| 11 | Kết quả audit tài liệu | [`00-documentation-audit.md`](00-documentation-audit.md) |

## Quy tắc liên tài liệu đã duyệt

- Mô hình dữ liệu gồm 8 domain và 29 bảng. Mỗi User có thể chưa có hoặc có tối đa một Cart và một PreferenceSnapshot.
- Password login bắt buộc `email_verified_at IS NOT NULL`. Link verification qua RabbitMQ + Brevo SMTP dùng token 256-bit lưu SHA-256 hash, TTL 24 giờ; resend vô hiệu token cũ và account chưa verify bị xóa sau 7 ngày.
- Payment xác minh kết quả từ webhook hoặc reconciliation, sau đó gọi đồng bộ sang Order qua `PaymentCallbackHandler`. Order cập nhật ngay và chỉ publish bất đồng bộ event `payment.completed` sau khi cập nhật thành công.
- Signed webhook của ZaloPay là kênh kết quả chính thuộc Must Have. Scheduled polling là cơ chế reconciliation dự phòng thuộc Should Have.
- `RETURNED`, tự động chuyển `DELIVERED -> COMPLETED` và payment reconciliation đều thuộc Should Have.
- Redis key và bảy RabbitMQ event là các danh sách đóng được định nghĩa trong [`architecture/02-high-level-architecture.md`](architecture/02-high-level-architecture.md).
- Recommendation dùng một công thức scoring duy nhất và hard filter inventory trước scoring. Guest/Customer cold-start chỉ nhận `rec:trending`; snapshot chỉ đọc `user_events`, được tính theo lịch 6 giờ hoặc chạy ngay cho một User qua endpoint Admin dùng chung computation service. Behavior event không xóa cache; riêng recompute thủ công xóa `rec:{userId}` sau commit để kết quả mới xuất hiện ngay. CTR logging là nhánh Should Have độc lập chỉ dành cho Customer.

## Nguồn sơ đồ

Các file nguồn PlantUML nằm trong `diagrams/`. File PNG/SVG được render chỉ là artefact trình bày và không được ghi đè ý nghĩa của nguồn `.puml`. Mỗi file PlantUML là độc lập và có thể được render bằng công cụ PlantUML tiêu chuẩn.

---

*Baseline tài liệu: 2026-08-27*

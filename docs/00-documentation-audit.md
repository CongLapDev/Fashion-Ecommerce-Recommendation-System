# Audit Tài liệu - Baseline Sẵn sàng cho Báo cáo

## Kết quả

Bộ tài liệu hiện đã bao phủ các sơ đồ và phần diễn giải thiết kế cần thiết cho báo cáo trước triển khai. Kiến trúc, mô hình dữ liệu, luồng quan trọng, state machine, góc nhìn triển khai, luồng bảo mật, recommendation pipeline, bản tóm tắt ADR và nguồn thiết kế UI đã duyệt đều có tài liệu Markdown và PlantUML chuyên biệt.

## Mức độ bao phủ

| Hạng mục | Tài liệu đối chiếu | Trạng thái |
|------|----------|--------|
| Phạm vi và mức ưu tiên | [`requirements/01-project-overview.md`](requirements/01-project-overview.md) | Hoàn tất |
| System context và kiến trúc tổng thể | [`architecture/`](architecture/) và [`diagrams/architecture/`](diagrams/architecture/) | Hoàn tất |
| Use case và diễn giải nghiệp vụ | [`diagrams/use-case/06-text-review.md`](diagrams/use-case/06-text-review.md) | Hoàn tất |
| Bảy sequence flow quan trọng và phần diễn giải | [`diagrams/sequence/README.md`](diagrams/sequence/README.md) | Hoàn tất |
| Topology triển khai | [`architecture/05-deployment.md`](architecture/05-deployment.md) | Hoàn tất |
| Luồng xác thực và token | [`architecture/06-security-flow.md`](architecture/06-security-flow.md) | Hoàn tất |
| Recommendation data pipeline | [`architecture/07-recommendation-data-flow.md`](architecture/07-recommendation-data-flow.md) | Hoàn tất |
| Trạng thái Order, Payment và Review | [`diagrams/state/README.md`](diagrams/state/README.md) | Hoàn tất |
| Các activity nghiệp vụ quan trọng | [`diagrams/activity/README.md`](diagrams/activity/README.md) | Hoàn tất |
| Thiết kế dữ liệu logic và vật lý | [`database/`](database/) | Hoàn tất |
| Quyết định kiến trúc | [`architecture/08-adr-summary.md`](architecture/08-adr-summary.md) | Hoàn tất |
| Baseline thiết kế giao diện | [`../DESIGN.md`](../DESIGN.md) | Hoàn tất |

## Các mâu thuẫn đã xử lý

- Sửa số lượng domain thành 8 và cardinality tùy chọn User-Cart/User-PreferenceSnapshot thành `1 : 0..1`.
- Xác định `PaymentCallbackHandler` đồng bộ và `payment.completed` bất đồng bộ là hai cơ chế nối tiếp, không phải hai phương án thay thế nhau.
- Xác định signed webhook là cơ chế chính và polling là reconciliation fallback.
- Đồng bộ `RETURNED`, auto-completion và reconciliation thành Should Have.
- Chuẩn hóa Redis key và RabbitMQ event theo nguồn kiến trúc chuẩn.
- Chuẩn hóa Recommendation về engine hai tầng với weighted base score năm signal `0..1`; inventory là online hard filter, còn recent/session context chỉ là multiplier, không phải signal thứ sáu.
- Thu gọn Guest/Customer cold-start về candidate pool `rec:trending` TTL 15 phút, sau đó session re-rank nếu có context; không tạo long-term Guest snapshot.
- Tách `recommendation_logs` thành nhánh CTR Should Have chỉ cho Customer; snapshot chỉ đọc `user_events`. Scheduler 6 giờ và Admin recompute dùng chung `PreferenceComputationService` và cùng snapshot chuẩn hóa.
- Chốt Brevo SMTP + RabbitMQ, verification link 24 giờ, login gate, resend token và cleanup account chưa verify sau 7 ngày.
- Bổ sung `email_verification_tokens`, nâng tổng số bảng từ 28 lên 29, và thêm sequence flow xác minh email.
- Sửa hướng UML `include`/`extend`, enum `SHIPPED`, link cục bộ và tham chiếu `image.png` bị thiếu.

## Giới hạn không gây cản trở

- Repository lưu nguồn PlantUML, không commit sẵn file PNG/SVG đã render. Render sơ đồ là bước sản xuất báo cáo và không làm thay đổi thiết kế.
- `PLAN-fashion-ecommerce.md`, `implementation_plan.md` và `mo-ta-do-an.md` vẫn giữ vai trò kế hoạch/đề cương nhưng các invariant kiến trúc đã được đồng bộ với tài liệu chuyên biệt trong [`README.md`](README.md); không giữ phương án Recommendation cũ song song.
- Baseline này chủ động không bao gồm threat model đầy đủ, API Contract Matrix, Requirement Traceability Matrix và thiết kế vận hành production vì nằm ngoài phạm vi báo cáo đã duyệt.

Baseline này không chấp nhận mâu thuẫn kiến trúc chưa được xử lý. Mọi thay đổi sau này phải cập nhật đồng thời tài liệu nguồn chuyên biệt và các sơ đồ phụ thuộc.

---

*Baseline audit: 2026-08-27*

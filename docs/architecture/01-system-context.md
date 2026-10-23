# 01 — Bối cảnh hệ thống hiện hành

Đối chiếu source ngày 22/10/2026 trên `feature/phase-11-admin-dashboard` (HEAD `614616f`, có thay đổi deployment chưa commit). [Sơ đồ context](../diagrams/architecture/01-system-context.puml), [DFD ngữ cảnh](../diagrams/data-flow/01-system-context-dfd.puml), [toàn bộ sơ đồ và SVG](../diagrams/README.md).

| Actor | Chức năng đã có |
|---|---|
| Guest | Catalog/PDP/search, giỏ local, đăng ký/xác minh/login/reset, gợi ý trending/session |
| Customer | Tài khoản/địa chỉ, wishlist, checkout COD/ZaloPay, đơn/hủy/review; yêu cầu hoàn toàn đơn trong 7 ngày sau giao và PAID; gợi ý có signed telemetry |
| Admin | Catalog/kho/coupon/đơn/review, return inbox/approve/reject; users/ban/restore/recompute; dashboard tài chính/vận hành/CSV và CTR/coverage |

Admin return badge dùng polling 30s khi tab hiển thị; không có WebSocket hoặc notification center tổng quát. Chấp nhận hoàn hàng không xác nhận đã chuyển tiền hoàn. Guest/Admin không nhận token ghi telemetry Customer-only.

| Hệ thống ngoài | Giao tiếp thực tế |
|---|---|
| Google GIS | Browser nhận ID token; backend verify signature/audience/issuer/expiry/email_verified. Không có authorization-code callback/client-secret flow |
| Cloudinary | Backend upload/delete ảnh catalog/avatar; browser tải ảnh CDN |
| ZaloPay sandbox | Create/query có MAC request; signed callback; verify/query browser return; reconciliation opt-in |
| SMTP | Email qua RabbitMQ consumer/Spring Mail; không gửi đồng bộ trong controller |

PostgreSQL, Redis và RabbitMQ là hạ tầng nội bộ. Sơ đồ phản ánh chức năng/source, không chứng minh production đã triển khai. Phase 11 vẫn đang được người dùng nghiệm thu giao diện. [Phạm vi](../requirements/01-project-overview.md), [hiện trạng và giới hạn](../current-system.md).

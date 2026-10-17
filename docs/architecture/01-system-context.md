# 01 — Bối cảnh hệ thống hiện tại

Đối chiếu source ngày 17/10/2026, baseline 62a0c5a. [Sơ đồ](../diagrams/architecture/01-system-context.puml) · [Phạm vi chức năng](../requirements/01-project-overview.md).

## Người dùng

| Actor | Chức năng đã có |
|---|---|
| Guest | Catalog/search/filter, PDP, giỏ local, đăng ký/xác minh/login, gợi ý trending có session/context |
| Customer | Profile/địa chỉ/mật khẩu, wishlist, checkout COD/ZaloPay sandbox, đơn hàng/hủy, review, gợi ý cá nhân hóa |
| Admin | Catalog, inventory, coupon, order, moderation review; recompute một user qua API |

Admin user-management, dashboard phân tích, nút recompute trên UI và notification center chưa được triển khai. Không vẽ các mục này như chức năng đang hoạt động.

## Hệ thống ngoài

| Hệ thống | Giao tiếp thực tế |
|---|---|
| Google Identity | Frontend nhận Google ID token; backend xác minh token/claims để tìm hoặc tạo tài khoản. Không có authorization-code callback/client-secret flow của ứng dụng |
| Cloudinary | Backend upload/delete ảnh catalog và avatar; trình duyệt tải ảnh qua URL CDN |
| ZaloPay sandbox | Backend create v2/query; callback đã kiểm MAC; browser return được backend verify/query. Reconciliation có code, mặc định tắt |
| SMTP (cấu hình local dùng Brevo) | EmailConsumer gửi bất đồng bộ qua Spring Mail sau RabbitMQ; không phải gọi SMTP trong controller |

PostgreSQL, Redis và RabbitMQ thuộc hạ tầng bên trong, không phải actor nghiệp vụ. Trình duyệt không kết nối trực tiếp các dịch vụ này. Xem [kiến trúc](02-high-level-architecture.md), [bảo mật](06-security-flow.md) và [giới hạn hiện tại](../current-system.md).

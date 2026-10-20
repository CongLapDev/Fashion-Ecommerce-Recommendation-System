# 01 — Yêu cầu và trạng thái chức năng hiện hành

Cập nhật 17/10/2026 theo source baseline 62a0c5a. Đây là phạm vi **đã triển khai**, không đồng nhất toàn bộ wish-list của kế hoạch ban đầu với chức năng đã có. [Bản mô tả chi tiết](../current-system.md) · [86 API mappings](../api/01-current-api.md) · [sitemap thực tế](../design/sitemap.md).

**Bổ sung source ngày 21/10/2026:** [Hoàn hàng đơn giản](02-simple-order-return.md) đã có backend core 11B-1: gửi trong 7 ngày sau giao/PAID, Admin API xem/approve/reject, hoàn kho và coupon một lần. Chưa có UI/thông báo return hoặc chuyển tiền refund. [Báo cáo](../progress/2026-10-21-phase-11b-1-order-returns.md) và [kế hoạch phần còn lại](../../phase-11-admin-dashboard.md).

**11B-2 cùng ngày:** bổ sung Customer form/status, Admin list/detail và badge polling, chưa chuyển tiền refund hoặc live full-stack smoke. [Báo cáo UI](../progress/2026-10-21-phase-11b-2-return-ui.md) là trạng thái mới hơn dòng 11B-1 phía trên.

## 1. Mục tiêu và actor

**Bổ sung 11C ngày 21/10/2026:** 11B đã nghiệm thu live; 11C bổ sung quản lý tài khoản Admin, ban/restore có audit, securityVersion JWT/thu hồi refresh, recompute UI và RAM sweeper. Xem [contract 11C](03-admin-users-and-recompute.md), [kết quả kiểm chứng](../progress/2026-10-21-phase-11c-users-security-recompute.md). Không bao gồm dashboard/CTR, cấp role hoặc chuyển tiền refund.

Website thời trang gồm React SPA và Spring Boot REST API. Guest duyệt/mua bằng giỏ local trước login; Customer quản lý tài khoản/mua hàng; Admin vận hành catalog, kho, coupon, đơn, review. Gợi ý có thể giải thích bằng thuật toán xác định, không ML/AI.

## 2. Ma trận phạm vi

| Nhóm | Đã có | Chưa có/không được tự nhận |
|---|---|---|
| Auth/User | Email register/verify/resend, password/Google ID-token login, refresh/logout, reset/change password, profile/avatar/address, audit/rate-limit | 2FA, quản trị danh sách/ban user |
| Catalog | Product/category/brand/tag/variant/image CRUD, filter/search/sort, public PDP, Cloudinary | Search ranking cá nhân hóa, search engine ngoài PostgreSQL |
| Cart/Wishlist | Guest local cart, server cart/merge, quantity/remove, wishlist add/remove, chuyển mua qua thao tác UI chọn variant | Mutation backend wishlist→cart riêng |
| Checkout/Order | Giá server, địa chỉ snapshot, coupon, stock reservation, COD/ZaloPay, lịch sử/detail/cancel, Admin state transitions, pending expiration; return backend 11B-1 + Customer/Admin UI/badge 11B-2 | Carrier tracking, return email/push, refund gateway |
| Payment | Create v2 sau commit, signed callback, browser return verify/query, reconciliation cấu hình tắt mặc định | Chứng nhận production hoặc sandbox đang chạy ở lượt docs audit này |
| Review | Eligibility đã mua, tạo PENDING, public APPROVED, Admin approve/reject, aggregate cùng transaction | Sửa/xóa review đã duyệt hoặc trang “review của tôi” riêng |
| Recommendation | Durable events, session/merge, snapshot/candidate, batch/Admin/PURCHASE/REVIEW/khởi tạo đầu, opt-in freshness, online stock/purchased/exclusion, session, diversity, PDP augmentation + interleaving | ML, CTR/impression/click writer, A/B và chứng minh nâng conversion |
| Notification | RabbitMQ email + records/API unread/read | Notification center frontend, WebSocket/SSE |
| Hạ tầng/quality | Flyway V1–V18, 3 Compose infra, JUnit/Mockito/Testcontainers, Vitest/lint/build, Actuator | App Dockerfiles/containers/reverse proxy, OpenAPI dependency/UI, CI workflow trong repository |

## 3. Quy tắc commerce

- State: PENDING → CONFIRMED → PROCESSING → SHIPPED → DELIVERED → COMPLETED. Admin thực hiện các bước, Customer chỉ hủy PENDING/CONFIRMED. COMPLETED thủ công đã có; tự hoàn tất theo lịch chưa có. RETURNED chỉ có enum, không có transition được phép.
- Cancel giải phóng reserved, hoàn coupon usage theo service; paid cancellation/late payment ghi REFUNDED phục vụ hoàn tiền thủ công, không gọi refund provider.
- STANDARD 30.000đ, miễn từ subtotal 500.000đ; EXPRESS luôn 50.000đ. Ngưỡng dựa subtotal trước discount. Tổng = subtotal + shipping − discount.
- Order checkout và provider HTTP không chung transaction; phải phân biệt core commit với compensation.

## 4. Gợi ý và hành vi

Nguồn chuẩn: [spec 09](../architecture/09-two-tier-recommendation-engine.md). Không nhân bản công thức tại đây.

Guest/cold-start dùng trending/catalog fallback và session. Customer có cache dùng personalized; có history nhưng chưa snapshot sẽ enqueue tính lần đầu, request hiện tại vẫn fallback. Scheduler 6 giờ chỉ chạy khi bật. Admin recompute có API, chưa có nút UI. Freshness theo hành vi là opt-in, không phải recompute đồng bộ mỗi click. PDP dùng context snapshot, bổ sung tối đa 40 ứng viên và trộn 1 context : 2 nguồn gốc; Home giữ greedy cũ.

Public Event API chỉ VIEW_PRODUCT/ADD_TO_CART/ADD_TO_WISHLIST, không nhận synthetic hay userId tùy ý; DB trước, Redis best effort sau commit. PURCHASE/REVIEW qua consumer có idempotency. Hành vi không block UI; không bảo đảm mỗi click đổi toàn bộ top K.

## 5. Công nghệ và giới hạn

Java 21 / Spring Boot 3.5, React/TypeScript/Vite, PostgreSQL 16, Redis 7, RabbitMQ 3.13; Cloudinary/Google/SMTP/ZaloPay sandbox. Không thêm service Python, ML library, vector DB hay công nghệ mới.

Out of scope: multi-vendor/currency, mobile native, tự động refund, carrier thật, realtime push notification, SSR/i18n, cross-device guest identity. **Không** còn coi reservation timeout là ngoài scope: pending expiration đã triển khai.

Cấu hình thực tế xem [.env.example](../../.env.example), [backend config](../../backend/src/main/resources/application.yml) và [frontend guide](../../frontend/README.md); không sao chép secrets vào docs. Kiểm thử/runtime trước đây xem progress, tách khỏi kết quả audit tài liệu hiện tại.

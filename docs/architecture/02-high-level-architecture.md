# 02 — Sơ đồ kiến trúc tổng thể

> **Sơ đồ:** [`02-high-level-architecture.puml`](../diagrams/architecture/02-high-level-architecture.puml)
> **Tham chiếu:** [mo-ta-do-an.md §9](../mo-ta-do-an.md) · [detailed_design.md §5](../detailed_design.md)

---

## Mô tả

Sơ đồ thể hiện kiến trúc tổng thể của hệ thống theo mô hình **3-tier**: Frontend SPA → REST API Backend → tầng dữ liệu. Hệ thống dùng kiến trúc **Modular Monolith**, chạy trong một ứng dụng Java Spring Boot duy nhất và phân tách rõ từng domain module theo vertical slice.

---

## Các lớp chính

### 1. Frontend — React SPA
- **React + TypeScript + Vite** — SPA render phía client, không dùng SSR.
- **Axios HTTP Client** với JWT interceptor: tự động gắn `Authorization: Bearer <token>` vào mọi request.
- Frontend và Backend được triển khai **riêng biệt** (Frontend trên Nginx, Backend trên JVM) và giao tiếp qua REST API.

### 2. Backend — Spring Boot Modular Monolith
- **Security Layer:** Spring Security + JWT Filter xác thực request trước khi chuyển đến Controller.
- **REST API Layer:** Controller nhận request, validate DTO và gọi service trong domain module tương ứng.
- **Domain Modules (11 module):**

| Module | Trách nhiệm chính |
|--------|-------------------|
| **Auth** | Đăng ký, đăng nhập bằng email/Google OAuth, JWT, Refresh Token, quên/đặt lại mật khẩu |
| **User** | CRUD Profile và Address, merge session event |
| **Catalog** | CRUD và tìm kiếm Product, Category, Brand, Tag, ProductVariant, ProductImage |
| **Cart** | CRUD Cart, Wishlist, chuyển Wishlist sang Cart |
| **Inventory** | Quản lý tồn kho, Pessimistic Locking (`SELECT FOR UPDATE`), số lượng giữ trước |
| **Order** | Luồng checkout, state machine của Order, hủy đơn, lịch sử trạng thái |
| **Payment** | ZaloPay sandbox: tạo payment, verify webhook, query reconciliation dự phòng |
| **Promotion** | Validate coupon và áp dụng discount |
| **Review** | Tạo review ở `PENDING`, Admin duyệt/từ chối, tổng hợp rating |
| **Recommendation** | Tính preference từ `user_events` qua read port, hard filter và scoring, fallback một tầng `rec:trending`, Redis cache; CTR logging Customer thuộc Should Have |
| **Notification** | Thông báo in-app lưu trong DB, theo dõi trạng thái đọc/chưa đọc |

**Cross-cutting concerns:** Shared module chứa `GlobalExceptionHandler`, `ApiResponse`, `PageResponse`, `Constants`.

### 3. Tầng dữ liệu và hạ tầng

| Thành phần | Vai trò |
|------------|---------|
| **PostgreSQL 16** | Database chính: 28 bảng, ACID transaction, Pessimistic Locking, full-text search (`tsvector`) |
| **Redis 7** | Tầng cache TTL cho personalized recommendation, trending fallback, product detail, coupon, unread notification count và auth rate limiting |
| **RabbitMQ 3.13** | Messaging bất đồng bộ cho email, in-app notification và domain event sau khi transaction chính hoàn tất |

---

## Redis Cache — Được dùng ở đâu

| Cache key pattern | TTL | Module | Lý do |
|-------------------|-----|--------|-------|
| `rec:{userId}` | 30 min | Recommendation | Kết quả personalized scoring có chi phí tính lại cao |
| `rec:trending` | 15 min | Recommendation | Sản phẩm trending thay đổi chậm |
| `product:{slug}` | 10 min | Catalog | Product detail được đọc thường xuyên nhưng ít cập nhật |
| `coupon:active` | 10 min | Promotion | Danh sách coupon đang active |
| `notif:unread:{userId}` | 5 min | Notification | Số thông báo chưa đọc — thay đổi thường xuyên |
| `ratelimit:auth:{ip}` | 1 min | Auth | Giới hạn số lần thử đăng nhập |

---

## RabbitMQ — Các event chính

| Event | Producer | Consumer | Mô tả |
|-------|----------|-------------|--------|
| `order.created` | Order Module | EmailConsumer, NotificationConsumer | Gửi email xác nhận + tạo thông báo in-app |
| `order.status.changed` | Order Module | EmailConsumer, NotificationConsumer | Gửi email thay đổi trạng thái + tạo thông báo |
| `payment.completed` | Order Module | NotificationConsumer, RecommendationConsumer | Phát sau khi `PaymentCallbackHandler` đã cập nhật Order đồng bộ; dùng cho side effect, không dùng để cập nhật lại Order |
| `auth.password.changed` | Auth Module | EmailConsumer | Gửi email thông báo thay đổi mật khẩu |
| `review.created` | Review Module | NotificationConsumer | Tạo thông báo sau khi review được ghi nhận; không thay thế transaction lưu review |

> **RabbitMQ KHÔNG** dùng cho behavior event ingestion (tức `POST /api/v1/events`) — event được INSERT trực tiếp vào PostgreSQL (hot path).

> **Ranh giới thanh toán:** Payment nhận và verify webhook, sau đó gọi `PaymentCallbackHandler` **đồng bộ trong process** để Order cập nhật ngay. Chỉ sau khi update thành công, Order mới publish `payment.completed` **bất đồng bộ** cho Notification/Recommendation logging.

---

## Lưu ý khi viết báo cáo

- Tất cả 11 domain module chạy trong **cùng một JVM process**; giữa các module chỉ có lời gọi method, không có network call.
- Ranh giới module rõ ràng cho phép tách thành microservice nếu sau này cần scale độc lập; đây là lợi thế của Modular Monolith.
- Các infrastructure service (PostgreSQL, Redis, RabbitMQ) được quản lý bằng **Docker Compose** và triển khai trên cùng một host khi demo.

---

*Phiên bản tài liệu: 1.1 — 2026-08-27*

# 02 — High-Level Architecture Diagram

> **Diagram:** [`02-high-level-architecture.puml`](../diagrams/architecture/02-high-level-architecture.puml)
> **Tham chiếu:** [mo-ta-do-an.md §9](../mo-ta-do-an.md) · [detailed_design.md §5](../detailed_design.md)

---

## Mô tả

Sơ đồ thể hiện kiến trúc tổng thể của hệ thống theo hướng **3-tier**: Frontend SPA → REST API Backend → Data Layer. Hệ thống được xây dựng theo kiến trúc **Modular Monolith** chạy trên một Java Spring Boot application duy nhất, với các domain module được tách biệt rõ ràng theo chiều dọc (vertical slice).

---

## Các lớp chính

### 1. Frontend — React SPA
- **React + TypeScript + Vite** — SPA client-side rendering, không dùng SSR.
- **Axios HTTP Client** với JWT interceptor: tự động attach `Authorization: Bearer <token>` vào mọi request.
- Frontend và Backend triển khai **riêng biệt** (Frontend trên Nginx, Backend trên JVM), giao tiếp qua REST API.

### 2. Backend — Spring Boot Modular Monolith
- **Security Layer:** Spring Security + JWT Filter — xác thực request trước khi đến Controller.
- **REST API Layer:** Controllers nhận request, validate DTO, gọi service trong domain module tương ứng.
- **Domain Modules (11 module):**

| Module | Trách nhiệm chính |
|--------|-------------------|
| **Auth** | Register, Login (email + Google OAuth), JWT, Refresh Token, Forgot/Reset Password |
| **User** | Profile CRUD, Address CRUD, merge session events |
| **Catalog** | Product, Category, Brand, Tag, ProductVariant, ProductImage CRUD + Search |
| **Cart** | Cart CRUD, Wishlist, Move Wishlist → Cart |
| **Inventory** | Stock management, Pessimistic Locking (`SELECT FOR UPDATE`), reserved quantity |
| **Order** | Checkout flow, Order state machine, Cancel, Status history |
| **Payment** | ZaloPay sandbox — create order, query status |
| **Promotion** | Coupon validate + apply discount |
| **Review** | Create review (PENDING), Admin moderate (approve/reject), rating aggregation |
| **Recommendation** | Behavior event tracking, preference scoring, fallback chain, Redis cache |
| **Notification** | In-app notifications (DB-based), read/unread tracking |

**Cross-cutting concerns:** Shared module chứa `GlobalExceptionHandler`, `ApiResponse`, `PageResponse`, `Constants`.

### 3. Data & Infrastructure Layer

| Thành phần | Vai trò |
|------------|---------|
| **PostgreSQL 16** | Database chính — 28 tables, ACID transactions, Pessimistic Locking, full-text search (tsvector) |
| **Redis 7** | Cache layer — recommendation results, popular products, unread notification count, rate limiting |
| **RabbitMQ 3.13** | Async messaging — email sending, in-app notification creation, behavior event logging |

---

## Redis Cache — Được dùng ở đâu

| Cache Key Pattern | TTL | Module | Lý do |
|-------------------|-----|--------|-------|
| `rec:{userId}` | 30 min | Recommendation | Kết quả personalized scoring — expensive to recompute |
| `rec:trending` | 15 min | Recommendation | Sản phẩm trending — thay đổi chậm |
| `product:{slug}` | 10 min | Catalog | Product detail — frequently read, rarely updated |
| `coupon:active` | 10 min | Promotion | Danh sách coupon đang active |
| `notif:unread:{userId}` | 5 min | Notification | Số thông báo chưa đọc — thay đổi thường xuyên |
| `ratelimit:auth:{ip}` | 1 min | Auth | Rate limiting login attempts |

---

## RabbitMQ — Các event chính

| Event | Producer | Consumer(s) | Mô tả |
|-------|----------|-------------|--------|
| `order.created` | Order Module | EmailConsumer, NotificationConsumer | Gửi email xác nhận + tạo thông báo in-app |
| `order.status.changed` | Order Module | EmailConsumer, NotificationConsumer | Gửi email thay đổi trạng thái + tạo thông báo |
| `payment.completed` | Payment Module | OrderService | Xác nhận thanh toán thành công → cập nhật `payment_status = PAID` |
| `auth.password.changed` | Auth Module | EmailConsumer | Gửi email thông báo thay đổi mật khẩu |

> **RabbitMQ KHÔNG** dùng cho behavior event ingestion (tức `POST /api/v1/events`) — event được INSERT trực tiếp vào PostgreSQL (hot path).

---

## Lưu ý khi viết báo cáo

- Tất cả 11 domain modules chạy trong **cùng một JVM process** — không có network call giữa các modules, chỉ có method-level invocation.
- Việc tách module rõ ràng giúp sau này có thể **tách microservice** nếu cần scale — đây là lợi thế kiến trúc của Modular Monolith.
- Infrastructure services (PostgreSQL, Redis, RabbitMQ) được quản lý bằng **Docker Compose**, triển khai trên cùng một host khi demo.

---

*Document version: 1.0 — 2026-08-26*

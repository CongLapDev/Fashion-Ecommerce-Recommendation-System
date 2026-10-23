> Sơ đồ nhúng trong kế hoạch này là lịch sử/đề xuất. Dùng [bộ sơ đồ hiện hành22/10/2026](diagrams/README.md) khi mô tả implementation và V22; không dùng kế hoạch cũ để suy ra đã triển khai.

# FINAL SYSTEM DESIGN ANALYSIS

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](../docs/current-system.md) và [bảng coverage](../docs/00-documentation-audit.md) trước khi sử dụng.

## Personalized Fashion E-Commerce Web Platform with Product Recommendation System

> **Baseline update (2026-08-27):** Các quyết định kiến trúc tập trung trong [docs/README.md](README.md), [02-high-level-architecture.md](architecture/02-high-level-architecture.md) và [03-modular-monolith.md](architecture/03-modular-monolith.md) có độ ưu tiên cao hơn các phân tích lịch sử trong tài liệu này.

> **Sinh viên:** Hoàng Công Lập — 22CN2 — 2255010122
> **Thời gian:** 15 tuần · 1 developer
> **Kiến trúc:** Modular Monolith · Java 21 · Spring Boot 3.x · PostgreSQL
> **Ngày phân tích:** 2026-08-25

---

## MỤC LỤC

1. [Executive Summary](#1-executive-summary)
2. [Final Scope](#2-final-scope)
3. [System Assumptions](#3-system-assumptions)
4. [Actors and System Boundaries](#4-actors-and-system-boundaries)
5. [Functional Requirements](#5-functional-requirements)
6. [Non-Functional Requirements](#6-non-functional-requirements)
7. [User Journey Overview](#7-user-journey-overview)
8. [Final High-Level Architecture](#8-final-high-level-architecture)
9. [Discovery vs Transactional Flow](#9-discovery-vs-transactional-flow)
10. [Modular Monolith Design](#10-modular-monolith-design)
11. [Core Domain and Aggregate Analysis](#11-core-domain-and-aggregate-analysis)
12. [Critical Business Flows](#12-critical-business-flows)
13. [Transaction, Consistency and Concurrency Strategy](#13-transaction-consistency-and-concurrency-strategy)
14. [Inventory Strategy](#14-inventory-strategy)
15. [Order State Machine](#15-order-state-machine)
16. [Recommendation System Architecture](#16-recommendation-system-architecture)
17. [Multi-Stage Recommendation Funnel](#17-multi-stage-recommendation-funnel)
18. [Batch vs Near-Real-Time Processing](#18-batch-vs-near-real-time-processing)
19. [Redis Decision](#19-redis-decision)
20. [RabbitMQ Decision](#20-rabbitmq-decision)
21. [Cold Start and Fallback Strategy](#21-cold-start-and-fallback-strategy)
22. [Recommendation Metrics and Evaluation](#22-recommendation-metrics-and-evaluation)
23. [Database Design Blueprint](#23-database-design-blueprint)
24. [Security Architecture](#24-security-architecture)
25. [Error Handling and Observability](#25-error-handling-and-observability)
26. [Technology Decisions](#26-technology-decisions)
27. [Trade-off Table](#27-trade-off-table)
28. [Risks and Scope Control](#28-risks-and-scope-control)
29. [FINAL DESIGN DECISIONS](#29-final-design-decisions)
30. [BLUEPRINT FOR NEXT DESIGN PHASE](#30-blueprint-for-next-design-phase)

---

## 1. Executive Summary

Hệ thống là một **nền tảng thương mại điện tử thời trang single-seller** (Clothing, Shoes, Jackets, Accessories) tích hợp **hệ thống gợi ý sản phẩm cá nhân hóa** dựa trên thuật toán tính điểm đa yếu tố (Weighted Multi-Factor Scoring).

**Điểm kỹ thuật trọng tâm:**
- Java Backend Engineering với Spring Boot Modular Monolith
- PostgreSQL Database Design (Transaction, Locking, Indexing, CTE, Window Functions)
- Multi-Stage Recommendation Funnel (Candidate Generation → Hard Filter → Weighted Scoring → Re-ranking → Serving)
- Inventory Concurrency Control (Pessimistic Locking)
- Asynchronous Processing (RabbitMQ cho notification)
- Caching Strategy (Redis theo key registry và TTL đã chốt)
- Security Architecture (JWT + RBAC + Rate Limiting)
- ZaloPay Sandbox Integration (signed webhook là cơ chế chính; query/polling là reconciliation fallback)

**Kiến trúc:** Một Spring Boot Application duy nhất, tổ chức theo domain modules (packages), không microservices, không network communication giữa modules.

---

## 2. Final Scope

### MUST HAVE (Không được thiếu — Tuần 1-10)
- [ ] Spring Boot REST API hoàn chỉnh
- [ ] PostgreSQL Database Design với Flyway migration
- [ ] Authentication/Authorization (JWT Access + Refresh Token, RBAC)
- [ ] Product Catalog (Category, Brand, Product, ProductVariant, ProductImage)
- [ ] Search/Filter/Sort sản phẩm với PostgreSQL
- [ ] Cart + Wishlist
- [ ] Checkout → Order → Order Status Flow
- [ ] Inventory Concurrency Control (Pessimistic Locking)
- [ ] Payment: COD + ZaloPay Sandbox (signed webhook Must Have)
- [ ] User Behavior Tracking (VIEW_PRODUCT, ADD_TO_CART, ADD_TO_WISHLIST, PURCHASE, REVIEW)
- [ ] User Preference Profile (batch computation)
- [ ] Recommendation Algorithm (Weighted Multi-Factor Scoring)
- [ ] Multi-Stage Recommendation Funnel
- [ ] Cold Start + Fallback Strategy
- [ ] Redis Cache theo key registry chuẩn trong `architecture/02-high-level-architecture.md`
- [ ] RabbitMQ cho 5 domain events chuẩn sau core transaction
- [ ] Review system (rating + moderation)
- [ ] Promotion/Coupon cơ bản
- [ ] Basic Admin Dashboard (CRUD + basic statistics)
- [ ] Rate Limiting (auth endpoints)
- [ ] Email notification (order/status/password change)
- [ ] Product detail caching (`product:{slug}`)
- [ ] OpenAPI / Swagger UI documentation
- [ ] Spring Boot Actuator (health checks)
- [ ] Input validation + Global Exception Handling
- [ ] Docker + Docker Compose deployment
- [ ] React + TypeScript Frontend (đủ flow)

### SHOULD HAVE (Cố gắng có — Tuần 10-13)
- [ ] Recommendation metrics cho Customer (impressions, clicks, CTR và Admin dashboard)
- [ ] Payment query/polling reconciliation khi webhook trễ hoặc không tới
- [ ] Luồng `DELIVERED → RETURNED`
- [ ] Auto-complete `DELIVERED → COMPLETED` sau N ngày

### NICE TO HAVE (Nếu còn thời gian — Tuần 13-15)
- [ ] Transactional Outbox Pattern
- [ ] Dead Letter Queue advanced retry
- [ ] Testcontainers cho integration tests
- [ ] "Frequently bought together" feature
- [ ] Order PDF invoice
- [ ] CI/CD với GitHub Actions

### OUT OF SCOPE
- Mobile App
- Microservices / Network communication giữa modules
- Data Warehouse / Data Lakehouse
- Machine Learning / Neural Network / Embeddings
- Kafka / Spark / Flink / Feature Store
- Vector Database / FAISS / ANN
- TensorFlow / PyTorch
- OAuth2 providers ngoài Google ID-token login và vai trò OAuth authorization server
- 2FA
- Multi-vendor / Marketplace
- Multi-currency / Multi-region
- Real-time chat / WebSocket notifications
- Payment gateway thật (production keys)
- Prometheus + Grafana (full monitoring stack)

---

## 3. System Assumptions

| # | Assumption | Impact |
|---|-----------|--------|
| 1 | **Single-seller**, không marketplace | Đơn giản hóa order/payment flow, không cần seller management |
| 2 | **Catalog quy mô demo**: ~100-500 products, ~2000 variants | PostgreSQL đủ cho search, không cần Elasticsearch |
| 3 | **Users**: ~20-200 test users, ~50,000 behavior events | Recommendation batch precompute top candidate bằng SQL + Java; online chỉ filter/re-rank trong bộ nhớ |
| 4 | **Concurrent users**: <50 đồng thời | Pessimistic locking không gây bottleneck |
| 5 | **Một currency**: VND | Không cần exchange rate, currency conversion |
| 6 | **Sản phẩm vật lý** | Cần shipping address, inventory tracking |
| 7 | **ZaloPay Sandbox** cho payment | Signed webhook là cơ chế chính; query/polling chỉ đối soát dự phòng |
| 8 | **Đồ án, không production** | Latency target realistic, không cần 99.99% uptime |

---

## 4. Actors and System Boundaries

### Actors

| Actor | Mô tả | Authentication |
|-------|-------|---------------|
| **Guest** | Người dùng chưa đăng nhập | Không có |
| **Customer** | Người dùng đã đăng nhập (ROLE_CUSTOMER) | JWT |
| **Admin** | Quản trị viên (ROLE_ADMIN) | JWT |
| **ZaloPay** | External payment gateway | Signed webhook + MAC verification; Query Order chỉ dùng đối soát dự phòng |
| **Brevo SMTP** | Gửi email xác minh và email nghiệp vụ qua `smtp-relay.brevo.com:587` STARTTLS | System-to-system |

### System Boundaries

```plantuml
@startuml
top to bottom direction
skinparam shadowing false

package "External Systems" as EXTERNAL {
    rectangle "ZaloPay Sandbox" as ZALOPAY
    rectangle "Brevo SMTP\nSTARTTLS :587" as SMTP
    rectangle "Cloudinary / MinIO\nFile Storage" as CLOUDINARY
}

package "Fashion E-Commerce Platform" as SYSTEM {
    rectangle "Spring Boot Backend\nModular Monolith" as BACKEND
    rectangle "React SPA\nTypeScript + Vite" as FRONTEND
    database "PostgreSQL" as PG
    database "Redis" as REDIS
    queue "RabbitMQ" as MQ
}

actor Guest as GUEST
actor Customer as CUSTOMER
actor Admin as ADMIN
GUEST --> FRONTEND
CUSTOMER --> FRONTEND
ADMIN --> FRONTEND
FRONTEND <--> BACKEND : REST API

BACKEND --> PG
BACKEND --> REDIS
BACKEND --> MQ
BACKEND <--> ZALOPAY : Payment API
MQ --> SMTP
BACKEND --> CLOUDINARY
@enduml
```

---

## 5. Functional Requirements

### 5.1 Customer Functional Requirements

| # | Feature Group | Requirements |
|---|--------------|-------------|
| F1 | **Auth** | Đăng ký, xác minh email bằng link, resend verification, đăng nhập sau verify, đăng xuất, đổi/quên mật khẩu; cleanup tài khoản chưa verify sau 7 ngày |
| F2 | **Profile** | Xem/sửa thông tin cá nhân, quản lý địa chỉ giao hàng (CRUD, set default) |
| F3 | **Catalog Browse** | Xem danh sách sản phẩm theo category, filter (category, brand, price range, gender, style), sort (price, newest, popularity, rating), phân trang |
| F4 | **Search** | Tìm kiếm sản phẩm theo keyword (PostgreSQL ILIKE/tsvector), filter results |
| F5 | **Product Detail** | Xem chi tiết sản phẩm, chọn variant (size/color), xem hình ảnh, xem reviews, xem "Similar Products", xem "Gợi ý cho bạn" |
| F6 | **Cart** | Thêm/sửa/xóa sản phẩm variant, xem tổng giá, kiểm tra stock khi thao tác |
| F7 | **Wishlist** | Thêm/xóa sản phẩm yêu thích, chuyển từ wishlist → cart |
| F8 | **Checkout** | Chọn địa chỉ, chọn payment method (COD/ZaloPay), áp coupon, xác nhận đơn hàng |
| F9 | **Payment** | COD: tạo order trực tiếp. ZaloPay: redirect → pay → signed webhook → confirm; query reconciliation là Should Have |
| F10 | **Order** | Xem lịch sử đơn hàng, xem chi tiết đơn, hủy đơn (PENDING/CONFIRMED) |
| F11 | **Review** | Đánh giá sản phẩm đã mua (rating 1-5 + text), 1 review/product/user |
| F12 | **Recommendation** | Customer có preference nhận personalized candidate; Product Detail có similar products; Guest/cold-start dùng trending pool và session re-ranking |
| F13 | **Notification** | Nhận thông báo trong app và email thật qua Brevo; ngoài verification mail chỉ gửi tới email đã xác minh |

### 5.2 Admin Functional Requirements

| # | Feature Group | Requirements |
|---|--------------|-------------|
| A1 | **Product Management** | CRUD products, variants, images. Quản lý status (ACTIVE/INACTIVE/DRAFT) |
| A2 | **Category/Brand** | CRUD categories (2 cấp), brands |
| A3 | **Inventory** | Xem/cập nhật stock theo variant |
| A4 | **Order Management** | Xem tất cả orders, cập nhật status (CONFIRMED → PROCESSING → SHIPPED → DELIVERED) |
| A5 | **User Management** | Xem danh sách users, ban/activate user |
| A6 | **Coupon** | CRUD coupons (percentage/fixed, min order, max uses, date range) |
| A7 | **Review Moderation** | Approve/reject reviews |
| A8 | **Dashboard** | Thống kê: tổng đơn hàng, doanh thu, số users, top products. (SHOULD HAVE: CTR recommendation) |

### 5.3 Guest Functional Requirements

| # | Feature | Details |
|---|---------|---------|
| G1 | Browse catalog | Xem sản phẩm, filter, sort, search |
| G2 | View product detail | Xem chi tiết, hình ảnh, reviews |
| G3 | View recommendation | Dùng `rec:trending` làm candidate pool và session re-rank khi có session hợp lệ |
| G4 | Register/Verify/Login | Đăng ký → xác minh email → đăng nhập để chuyển thành Customer |

**FINAL DECISION — Guest Personalization: NO.**
- Không tạo long-term preference snapshot cho Guest; session re-ranking ngắn hạn vẫn thuộc Phase 10
- Có Guest behavior tracking qua optional `X-Session-Id`; merge idempotent best effort, lỗi không chặn login
- Guest dùng `rec:trending` với TTL 15 phút làm pool, có session re-ranking và không ghi `recommendation_logs`
- Customer cold-start dùng cùng fallback trending, không onboarding preference hoặc partial personalization

---

## 6. Non-Functional Requirements

### CORRECTNESS-CRITICAL (Phải đúng 100%)

| Area | Requirement | Target |
|------|------------|--------|
| **Inventory** | Không bán vượt stock (no oversell) | 0 oversell transactions |
| **Checkout** | Price consistency (price tại checkout = price hiển thị) | Price revalidation trong transaction |
| **Order** | Order data immutable sau khi tạo (snapshot) | Product/price snapshot tại order time |
| **Payment** | ZaloPay MAC checksum verification, idempotent Query Order handling | Verify mọi response, check duplicate |
| **Auth** | Password không lưu plaintext, JWT signature valid, password login chỉ sau email verification | BCrypt + HMAC-SHA256 + `email_verified_at` gate |

### BEST-EFFORT (Chấp nhận eventual consistency)

| Area | Requirement | Target |
|------|------------|--------|
| **Recommendation** | Kết quả gợi ý phù hợp với user preference | ≥60% relevant items cho active users |
| **Cache** | Candidate cache được refresh trước khi hết hạn | Personalized 7 giờ cho batch 6 giờ; trending 15 phút; session 2 giờ |
| **Notification** | Email/in-app notification gửi được | Retry 3 lần, log nếu fail |
| **Metrics** | Tracking data ghi nhận đầy đủ | Best-effort, không block main flow |
| **Search** | Kết quả tìm kiếm đủ tốt | PostgreSQL ILIKE/tsvector đủ cho demo scale |

### Performance Targets (Realistic cho đồ án)

| Metric | Target |
|--------|--------|
| API response time (P95) — normal endpoints | < 500ms |
| API response time (P95) — recommendation cache hit | < 100ms |
| API response time (P95) — recommendation cache miss | < 2000ms |
| Checkout transaction time | < 3000ms |
| Concurrent checkout (same product) | Handled correctly via pessimistic lock |
| Page load time (frontend) | < 3s initial load |

---

## 7. User Journey Overview

```plantuml
@startuml
left to right direction
skinparam shadowing false

package "Discovery Flow (Read-heavy)" as DISCOVERY {
    rectangle "Browse / Search" as A
    rectangle "View Product" as B
    rectangle "View Similar Products" as C
    rectangle "View Recommendations" as D
    A --> B
    B --> C
    B --> D
}

package "Engagement Flow" as ENGAGEMENT {
    rectangle "Add to Cart" as E
    rectangle "Add to Wishlist" as F
    B --> E
    B --> F
    F --> E
}

package "Transaction Flow (Write-heavy, ACID)" as TRANSACTION_FLOW {
    rectangle "Checkout" as CHECKOUT
    hexagon "Payment Method?" as PAYMENT_METHOD
    rectangle "Create Order" as CREATE_ORDER
    rectangle "ZaloPay Redirect" as ZALOPAY_REDIRECT
    rectangle "Payment Success" as PAYMENT_SUCCESS
    rectangle "Order Created" as ORDER_CREATED
    E --> CHECKOUT
    CHECKOUT --> PAYMENT_METHOD
    PAYMENT_METHOD --> CREATE_ORDER : COD
    PAYMENT_METHOD --> ZALOPAY_REDIRECT : ZaloPay
    ZALOPAY_REDIRECT --> PAYMENT_SUCCESS
    PAYMENT_SUCCESS --> CREATE_ORDER
    CREATE_ORDER --> ORDER_CREATED
}

package "Post-Order" as POST_ORDER {
    rectangle "Email Notification" as M
    rectangle "Track Order" as N
    rectangle "Receive & Review" as O
    rectangle "Behavior → Preference Update" as P
    ORDER_CREATED --> M
    ORDER_CREATED --> N
    N --> O
    O --> P
    P --> D
}
@enduml
```

**Nhận định chính:** Discovery flow thiên về đọc và chấp nhận dữ liệu cũ trong thời gian ngắn nên có thể cache. Transaction flow thiên về ghi và phụ thuộc ACID nên cần strong consistency.

---

## 8. Final High-Level Architecture

```plantuml
@startuml
top to bottom direction
skinparam shadowing false

package "Client Layer" as CLIENT {
    rectangle "React SPA\nTypeScript + Vite" as BROWSER
}

package "External Services" as EXTERNAL {
    rectangle "Cloudinary\nImage Storage" as CLOUDINARY
    rectangle "Brevo SMTP\nSTARTTLS :587" as SMTP
    rectangle "ZaloPay Sandbox\nPayment Gateway" as ZALOPAY
}

package "Spring Boot 3.x — Modular Monolith" as BACKEND {
    rectangle "Security Layer\nJWT Filter · CORS · Rate Limiting" as SECURITY

    package "Domain Modules" as MODULES {
        rectangle "auth" as AUTH
        rectangle "user" as USER
        rectangle "catalog" as CATALOG
        rectangle "inventory" as INVENTORY
        rectangle "cart" as CART
        rectangle "wishlist" as WISHLIST
        rectangle "order" as ORDER
        rectangle "payment" as PAYMENT
        rectangle "review" as REVIEW
        rectangle "recommendation" as RECOMMENDATION
        rectangle "notification" as NOTIFICATION
    }

    package "Shared Infrastructure" as SHARED {
        rectangle "Spring Application Events" as EVENTS
        rectangle "Global Exception Handler" as EXCEPTION
        rectangle "@Scheduled Jobs" as SCHEDULER
    }
}

package "Data Layer" as DATA {
    database "PostgreSQL\nSystem of Record" as PG
    database "Redis\nCache + Rate Limit" as REDIS
    queue "RabbitMQ\nAsync Notification" as MQ
}

BROWSER <--> SECURITY : HTTPS REST API
SECURITY --> MODULES
MODULES --> PG
RECOMMENDATION --> REDIS
CATALOG --> REDIS
CATALOG --> CLOUDINARY
ORDER --> EVENTS
EVENTS --> MQ
MQ --> NOTIFICATION
NOTIFICATION --> SMTP
PAYMENT <--> ZALOPAY : ZaloPay API
SECURITY --> REDIS
@enduml
```

---

## 9. Discovery vs Transactional Flow

| Aspect | Discovery Flow | Transactional Flow |
|--------|---------------|-------------------|
| **Operations** | Browse, Search, View, Recommend | Checkout, Order, Payment, Inventory |
| **Consistency** | Eventual (stale data OK) | Strong (ACID required) |
| **Caching** | Heavily cached (Redis) | No cache (direct DB) |
| **Failure tolerance** | Graceful degradation, fallback | Must succeed or rollback |
| **Transaction** | No transaction needed | Single DB transaction |
| **Concurrency** | No locks | Pessimistic locks on inventory |
| **Examples** | Product list, Recommendation API, Popular products | Place order, Cancel order, Process payment |

---

## 10. Modular Monolith Design

### 10.1 Final Module Boundaries

| Module | Responsibility | Owns (Tables) | Depends On |
|--------|---------------|---------------|------------|
| `auth` | Register, email verification, Login, JWT, Refresh Token, Password Reset, cleanup unverified account | `refresh_tokens`, `email_verification_tokens`, `password_reset_tokens` | `user` (read/update verification state) |
| `user` | Profile, Address, Role management, behavior event và idempotent Guest merge port | `users`, `roles`, `user_roles`, `addresses`, `user_events` | — |
| `catalog` | Product, Category, Brand, Tag, Image management | `categories`, `brands`, `products`, `product_variants`, `product_images`, `tags`, `product_tags` | — |
| `inventory` | Stock tracking, Reserve/Release | `inventory` | — |
| `cart` | Cart management (add/update/remove items) | `carts`, `cart_items` | `catalog` (read price, variant info) |
| `wishlist` | Wishlist management | `wishlist_items` | `catalog` (read product info) |
| `order` | Checkout, Order lifecycle, Order history | `orders`, `order_items`, `order_status_history` | `catalog` (snapshot), `inventory` (lock+reserve), `cart` (read+clear) |
| `payment` | ZaloPay integration, COD handling, Payment status | `payment_transactions` | `order` (update payment status) |
| `review` | Product reviews, Rating aggregation | `reviews` | `catalog` (update avg_rating) |
| `recommendation` | Batch candidate scoring, online hard filter/session/diversity và CTR logging Should Have | `user_preference_snapshots`, `recommendation_logs` | `catalog`, `user`, `inventory`, `order` qua read ports |
| `notification` | Brevo email sending, In-app notifications; enforce verified-recipient invariant | `notifications` | — (event-driven consumer) |
| `coupon` | Coupon/Promotion management | `coupons` | — |

### 10.2 Module Dependency Diagram

```plantuml
@startuml
top to bottom direction
skinparam shadowing false

rectangle "auth" as AUTH #e1f5fe
rectangle "user" as USER #e1f5fe
rectangle "catalog" as CATALOG #fff3e0
rectangle "inventory" as INVENTORY #fff3e0
rectangle "cart" as CART #e8f5e9
rectangle "wishlist" as WISHLIST #e8f5e9
rectangle "order" as ORDER #fce4ec
rectangle "payment" as PAYMENT #fce4ec
rectangle "review" as REVIEW #f3e5f5
rectangle "recommendation" as REC #f3e5f5
rectangle "notification" as NOTIFICATION #eceff1
rectangle "coupon" as COUPON #eceff1

AUTH --> USER
CART --> CATALOG
WISHLIST --> CATALOG
ORDER --> CATALOG
ORDER --> INVENTORY
ORDER --> CART
ORDER --> COUPON
PAYMENT --> ORDER
REVIEW --> CATALOG
REC --> CATALOG
REC --> USER

ORDER ..> NOTIFICATION : ApplicationEvent
ORDER ..> REC : ApplicationEvent
AUTH ..> NOTIFICATION : ApplicationEvent
@enduml
```

**Dependency Rules:**
- Solid arrows (→) = direct Java method call (same process, no network)
- Dashed arrows (-.->||) = Spring ApplicationEvent (loose coupling)
- No circular dependencies
- `notification` hoàn toàn vận hành theo event và không phụ thuộc domain module khác.
- `recommendation` đọc product, behavior, availability và purchase history qua các read port do `catalog`, `user`, `inventory`, `order` sở hữu; không import repository module khác và không mutation state của module nguồn.

### 10.3 Inter-Module Communication Rules

1. **Direct call (→):** Module A imports Module B's **Service interface**. Allowed only in declared dependency direction.
2. **Event (-.->):** For side-effects that should not block the main flow. After transaction commit.
3. **NEVER:** Cross-module Repository access. Module A should NOT import Module B's Repository.
4. **NEVER:** Circular dependencies. If A→B exists, B→A is FORBIDDEN.
5. **Shared package:** Only for truly cross-cutting concerns: DTOs for events, common exceptions, utility classes. Keep minimal.

---

## 11. Core Domain and Aggregate Analysis

### 11.1 Aggregates

| Aggregate Root | Contains | Consistency Boundary |
|---------------|----------|---------------------|
| **Product** | ProductVariant[], ProductImage[], ProductTag[] | All variants/images managed together |
| **User** | Address[], UserRole[] | User profile + addresses |
| **Cart** | CartItem[] | Cart của một User là một đơn vị nhất quán |
| **Order** | OrderItem[], OrderStatusHistory[] | Order + items created atomically |
| **Inventory** | (single entity per variant) | One row per variant, locked individually |
| **UserPreference** | (single entity per user) | Recomputed as a whole |

### 11.2 Entity Classification

| Type | Entities | Characteristics |
|------|----------|----------------|
| **Master Data** | User, Product, ProductVariant, Category, Brand, Tag | Mutable, source of truth |
| **Reference Data** | Role, OrderStatus enum, EventType enum | Rarely changes |
| **Transactional Data** | Order, OrderItem, CartItem, PaymentTransaction | Created during business operations |
| **Snapshot/Immutable** | OrderItem (product snapshots), Order (address snapshot) | Written once, never modified |
| **Event/Analytics** | UserEvent, RecommendationLog | Chỉ ghi thêm, tăng trưởng nhanh |
| **Computed/Cache** | UserPreferenceSnapshot, products.avg_rating, products.total_sold | Suy ra từ dữ liệu khác và được cập nhật định kỳ |
| **History/Audit** | OrderStatusHistory, SecurityAuditLog | Chỉ ghi thêm để bảo toàn audit trail |

---

## 12. Critical Business Flows

### 12.1 Checkout Flow (Sequence Diagram)

```plantuml
@startuml
skinparam shadowing false

actor Customer as C
participant OrderController as API
participant CheckoutService as SVC
participant InventoryService as INV
participant PaymentService as PAY
database PostgreSQL as DB
queue RabbitMQ as MQ
database Redis as CACHE

    C->>API: POST /api/v1/orders/checkout
    API->>SVC: checkout(userId, CheckoutRequest)

    Note over SVC,DB: BEGIN @Transactional(REPEATABLE_READ)

    SVC->>DB: Load cart + cart_items + variant prices
    SVC->>SVC: Validate cart not empty
    SVC->>SVC: Revalidate prices (current vs displayed)

    loop For each CartItem
        SVC->>INV: reserveStock(variantId, qty)
        INV->>DB: SELECT * FROM inventory WHERE variant_id=? FOR UPDATE
        INV->>INV: Check available = quantity - reserved
        alt available < requested
            INV-->>SVC: throw InsufficientStockException
            Note over SVC,DB: ROLLBACK
            SVC-->>API: 409 Conflict
            API-->>C: "Sản phẩm X không đủ hàng"
        else available >= requested
            INV->>DB: UPDATE inventory SET reserved += qty
        end
    end

    SVC->>SVC: Apply coupon (if provided)
    SVC->>SVC: Calculate subtotal + shipping + discount
    SVC->>DB: INSERT orders (with address snapshot)
    SVC->>DB: INSERT order_items (with product snapshots)
    SVC->>DB: DELETE cart_items

    alt Payment = COD
        SVC->>DB: Set payment_status = PENDING
    else Payment = ZaloPay
        SVC->>PAY: createZaloPayOrder(order)
        PAY-->>SVC: zaloPayOrderUrl + app_trans_id
    end

    Note over SVC,DB: COMMIT

    SVC->>SVC: Publish OrderCreatedEvent (ApplicationEvent)

    SVC-->>MQ: Publish order.created message (async after commit)

    alt COD
        SVC-->>API: OrderResponse (status: PENDING)
        API-->>C: 201 Created {orderId, orderNumber}
    else ZaloPay
        SVC-->>API: {orderId, zaloPayUrl}
        API-->>C: 200 OK → Frontend redirects to ZaloPay
    end
@enduml
```

### 12.2 ZaloPay Payment Flow (Webhook chính + Reconciliation fallback)

```plantuml
@startuml
skinparam shadowing false

actor "Customer Browser" as C
participant "React Frontend" as FE
participant "Spring Boot" as BE
participant "ZaloPay Sandbox" as ZP
participant "@Scheduled Polling" as POLL

    C->>FE: Click "Thanh toán ZaloPay"
    FE->>BE: POST /api/v1/payments/zalopay/create-order
    BE->>BE: Generate app_trans_id, build params, HmacSHA256 MAC
    BE->>ZP: POST /v2/create (server-to-server)
    ZP-->>BE: {return_code: 1, order_url: "https://..."}
    BE-->>FE: {paymentUrl, appTransId}
    FE->>C: Redirect to ZaloPay payment page

    C->>ZP: Complete payment on ZaloPay page
    ZP->>C: Redirect to redirect_url (frontend)

    ZP->>BE: POST signed payment webhook (primary)
    BE->>BE: Verify MAC/signature
    BE->>BE: PaymentCallbackHandler updates Order synchronously
    BE->>BE: Order publishes payment.completed after update

    C->>FE: /payment/result?appTransId=...
    FE->>BE: GET /api/v1/payments/zalopay/status?appTransId=...
    BE->>BE: Read locally updated payment status
    BE-->>FE: Payment result (success/pending/failed)

    Note over POLL,ZP: Should Have: periodic reconciliation for stale PENDING transactions
    loop Pending ZaloPay orders
        POLL->>ZP: POST /v2/query {app_trans_id, mac}
        ZP-->>POLL: {return_code, is_processing}
        alt return_code = 1 (Success)
            POLL->>POLL: Update order.payment_status = PAID
        else return_code = 2 (Failed)
            POLL->>POLL: Update order.payment_status = FAILED
            POLL->>POLL: Release inventory (reserved -= qty)
        else return_code = 3 (Processing)
            POLL->>POLL: Continue polling
        end
    end
@enduml
```

> [!TIP]
> **Cơ chế chính:** ZaloPay gọi signed webhook vào backend. Payment verify kết quả, gọi `PaymentCallbackHandler` đồng bộ để Order cập nhật ngay, rồi Order mới publish `payment.completed` bất đồng bộ cho side effect.
>
> **Reconciliation Should Have:** Tác vụ định kỳ query các transaction vẫn `PENDING` quá ngưỡng để bù cho webhook trễ hoặc thất lạc. Frontend status endpoint đọc trạng thái nội bộ; nó không thay webhook bằng query trực tiếp trên mỗi lần mở trang.

### 12.3 Recommendation Request Flow

Sequence chuẩn nằm tại [05-recommendation-flow.puml](diagrams/sequence/05-recommendation-flow.puml), diễn giải bởi [đặc tả Phase 10A](architecture/09-two-tier-recommendation-engine.md). Luồng gồm hai phần:

1. Scheduler 6 giờ, Admin recompute hoặc PURCHASE cùng gọi precompute coordinator, lấy single-flight lock, tính snapshot/candidate và ghi đè top 150 vào Redis.
2. Request lấy personalized/trending pool, gọi Catalog/Inventory/User read ports theo batch, hard-filter, đọc session projection, session boost, diversity và trả top `12..20`; Order read port chỉ resolve item cho PURCHASE consumer.

Cache miss không chấm toàn catalog trong request. Impression/click là request đo lường độc lập và không làm input thuật toán.
### 12.4 Async Notification Flow (RabbitMQ)

```plantuml
@startuml
skinparam shadowing false

participant OrderService as SVC
participant "Spring ApplicationEvent" as EVT
participant "RabbitMQ Producer" as PUB
queue RabbitMQ as MQ
participant EmailConsumer as EMAIL
participant NotificationConsumer as NOTIF
database PostgreSQL as DB
participant "Brevo SMTP" as SMTP

    SVC->>EVT: publish(OrderCreatedEvent)

    par Event Listeners
        EVT->>PUB: handleOrderCreated()
        PUB->>MQ: Publish to fashionshop.events (routing: order.created)
    else
        EVT->>NOTIF: saveInAppNotification()
        NOTIF->>DB: INSERT INTO notifications
    end

    MQ->>EMAIL: Consume from fashionshop.email.queue
    EMAIL->>SMTP: Send order confirmation via STARTTLS :587
    alt Email fails
        EMAIL->>EMAIL: Retry (3 attempts, exponential backoff)
        alt Still fails
            EMAIL->>MQ: Message → Dead Letter Queue
        end
    end
@enduml
```

---

## 13. Transaction, Consistency and Concurrency Strategy

### 13.1 Transaction Boundaries

| Operation | Isolation Level | Scope | Why |
|-----------|----------------|-------|-----|
| **Checkout** | REPEATABLE_READ | Đọc Cart → khóa Inventory → tạo Order → xóa Cart | Ngăn phantom read trong checkout |
| **Cancel Order** | READ_COMMITTED (mặc định) | Cập nhật trạng thái Order → hoàn trả Inventory | Cập nhật đơn giản, isolation mặc định là đủ |
| **Admin update stock** | READ_COMMITTED | Cập nhật Inventory | Cập nhật một bản ghi |
| **Batch preference compute** | READ_COMMITTED | Read events → Write preference | Idempotent, no conflicts |
| **Product CRUD** | READ_COMMITTED | Product + variant + image | Chỉ Admin thao tác, không dự kiến conflict đồng thời |

### 13.2 Concurrency Control Points

| Scenario | Strategy | Implementation |
|----------|----------|---------------|
| 2 users checkout same low-stock item | Pessimistic Lock (SELECT FOR UPDATE) | Lock inventory row, first commit wins, second gets 409 |
| Admin cập nhật product khi user đang duyệt | Không cần lock | User có thể đọc cache cũ rồi refresh |
| Concurrent preference updates (batch) | Idempotent UPSERT | `INSERT ... ON CONFLICT (user_id) DO UPDATE` |
| Concurrent review submissions | Unique constraint (user_id, product_id) | DB constraint prevents duplicates |

### 13.3 Price Revalidation

```
TRONG CHECKOUT TRANSACTION:
1. Load cart_items với JOIN product_variants (current price)
2. So sánh current_price với cart_item.added_price (nếu lưu)
3. Nếu price đã thay đổi:
   - Option A (chọn): Dùng current price, thông báo user
   - Option B: Reject checkout, force user re-add
4. Snapshot price vào order_items.unit_price_snapshot
```

**FINAL DECISION:** Dùng **current price tại thời điểm checkout** và snapshot vào order. Cart không lưu price — luôn query latest price khi hiển thị cart.

---

## 14. Inventory Strategy

### 14.1 Chosen Strategy: Pessimistic Locking + Reservation

```
INVENTORY MODEL:
┌─────────────────────────────┐
│ inventory                    │
│ ─────────────────────────── │
│ variant_id (FK, UNIQUE)      │
│ quantity          = 10       │ ← Tổng stock
│ reserved_quantity = 3        │ ← Đã reserve cho orders chưa deliver
│ ─────────────────────────── │
│ available = quantity - reserved = 7  │ ← Computed, không lưu
│ version (optimistic lock backup)     │
└─────────────────────────────┘
```

### 14.2 Inventory Lifecycle

```
New product variant created:
    quantity = initial_stock, reserved = 0

Checkout success:
    reserved += order_quantity
    available giảm

Order CANCELLED:
    reserved -= cancelled_quantity
    (stock quay lại available)

Order DELIVERED → COMPLETED:
    reserved -= delivered_quantity
    quantity -= delivered_quantity
    (thực sự xuất kho)

Admin restock:
    quantity += restock_amount
```

### 14.3 Why Pessimistic Locking

| Criteria | Pessimistic (SELECT FOR UPDATE) | Optimistic (@Version) | Atomic SQL (UPDATE WHERE qty >= N) |
|----------|-------------------------------|----------------------|-----------------------------------|
| Correctness | ✅ Guaranteed | ✅ With retry | ✅ Guaranteed |
| Simplicity | ✅ Simple | ❌ Retry logic complex | ✅ Simple |
| Testability | ✅ Easy to test | ❌ Hard to trigger conflicts | ✅ Easy |
| Khả năng giải thích | ✅ Rõ ràng khi báo cáo | Trung bình | Khó quan sát hơn |
| Phù hợp lưu lượng thấp | ✅ Rất phù hợp | Quá mức cần thiết | Phù hợp lưu lượng cao |

**QUYẾT ĐỊNH CUỐI: Pessimistic Locking.** Giữ trường `version` làm phương án dự phòng cho demo optimistic locking về sau.

---

## 15. Order State Machine

```plantuml
@startuml
hide empty description
skinparam shadowing false

[*] --> PENDING: Customer places order

PENDING --> CONFIRMED: Admin confirms\nor auto-confirm after payment
PENDING --> CANCELLED: Customer cancels\nor payment timeout

CONFIRMED --> PROCESSING: Admin starts processing
CONFIRMED --> CANCELLED: Customer/Admin cancels

PROCESSING --> SHIPPED: Admin ships order
SHIPPED --> DELIVERED: Admin marks delivered

DELIVERED --> COMPLETED: Should Have\nauto-complete after N days
DELIVERED --> RETURNED: Should Have\nAdmin processes return

CANCELLED --> [*]
COMPLETED --> [*]
RETURNED --> [*]

note right of PENDING
    Payment = PENDING (COD)
    or PENDING → ZaloPay → PAID
end note

note right of CANCELLED
    Inventory released
    reserved -= quantity
end note

note right of COMPLETED
    Inventory deducted
    quantity -= amount
    reserved -= amount
end note
@enduml
```

### Allowed Transitions

| From | To | Triggered By | Side Effects |
|------|----|-------------|-------------|
| PENDING | CONFIRMED | Admin / auto (ZaloPay paid) | Email notification |
| PENDING | CANCELLED | Customer / payment timeout | **Inventory release** |
| CONFIRMED | PROCESSING | Admin | Email notification |
| CONFIRMED | CANCELLED | Customer / Admin | **Inventory release**, Email |
| PROCESSING | SHIPPED | Admin | Email notification |
| SHIPPED | DELIVERED | Admin | Email notification |
| DELIVERED | COMPLETED | System/Admin (Should Have) | Auto-complete after N days |
| DELIVERED | RETURNED | Admin (Should Have) | Return handling, manual refund record |

### Payment Status (Parallel State)

| Payment Status | Meaning |
|---------------|---------|
| PENDING | Chờ thanh toán (COD chờ giao, ZaloPay chờ thanh toán) |
| PAID | Signed ZaloPay webhook xác nhận thành công / COD thu tiền khi deliver |
| FAILED | ZaloPay thanh toán thất bại / timeout 15 phút |
| REFUNDED | Admin hoàn tiền (manual) |

---

## 16. Recommendation System Architecture

Nguồn chuẩn duy nhất cho kiến trúc, công thức, normalization, cache shape, event và read port là [09 — Đặc tả Engine Gợi ý Hai tầng](architecture/09-two-tier-recommendation-engine.md). Tóm tắt: batch 6 giờ/Admin/PURCHASE tạo snapshot và top 150 candidate; request online chỉ hard-filter, session boost, diversity và top K.

## 17. Multi-Stage Recommendation Funnel

Các stage chuẩn là: candidate precompute → online eligibility → session scoring → greedy diversity → top `12..20`. Novelty chỉ có thể chèn tối đa một phần nhỏ sản phẩm mới vào candidate pool; không tạo signal thứ sáu. Chi tiết và edge case theo §3–8 của đặc tả chuẩn.

## 18. Batch vs Near-Real-Time Processing

- PostgreSQL `user_events` là nguồn bền vững; session Redis là projection best effort.
- Scheduler, Admin recompute và PURCHASE dùng cùng computation path và single-flight.
- Request không chấm lại toàn catalog; cache miss trả trending pool và chỉ một owner kích hoạt async precompute.
- `X-Session-Id` và best-effort login merge là contract Accepted; lỗi merge được log/metric, không làm login thất bại.

## 19. Redis Decision

Recommendation dùng bốn nhóm key: personalized candidates 7 giờ, trending 15 phút, recent session 2 giờ và computation lock 60 giây. Lua script đã Accepted cho session atomicity và owner-safe unlock. Redis không phải source of truth.

## 20. RabbitMQ Decision

RabbitMQ mang PURCHASE/REVIEW domain side effects sau core state. ZaloPay dùng `payment.completed`; COD dùng lần đầu `DELIVERED`. Consumer resolve item qua `OrderPurchaseReader` khi payload thiếu `productId`, dùng business idempotency key và không thay đổi contract của Order/Payment đã đóng. Public behavior Event API vẫn ghi PostgreSQL trực tiếp.

## 21. Cold Start and Fallback Strategy

Guest và Customer chưa có snapshot dùng `rec:trending` làm candidate pool. Nếu có session hợp lệ, online layer vẫn re-rank theo session; không tạo long-term Guest profile. Khi personalized cache miss, request hiện tại dùng cùng fallback trong khi single-flight khởi động precompute.

## 22. Recommendation Metrics and Evaluation

Benchmark replay theo thời gian/leave-last-out, không nhìn trước tương lai; so popularity-only, content-only, hybrid v1 và v2, sau đó ablation từng thành phần. Báo accuracy/ranking, diversity và coverage; nêu rõ synthetic data chỉ chứng minh tính đúng, không chứng minh hiệu quả với người dùng thật. Impression/click trong `recommendation_logs` chỉ đo CTR và không làm input scoring.
## 23. Database Design Blueprint

### 23.1 Table Groups

| Group | Tables | Characteristics |
|-------|--------|----------------|
| **Identity & Auth** | `users`, `roles`, `user_roles`, `refresh_tokens`, `email_verification_tokens`, `password_reset_tokens` | Master data, low growth |
| **Catalog** | `categories`, `brands`, `products`, `product_variants`, `product_images`, `tags`, `product_tags` | Master data, admin-managed |
| **Inventory** | `inventory` | Hot-path stock state, pessimistic locking |
| **Commerce** | `carts`, `cart_items`, `orders`, `order_items`, `order_status_history`, `coupons` | Transactional, moderate growth |
| **Payment** | `payment_transactions` | Transactional, linked to orders |
| **Social** | `reviews`, `wishlist_items` | User-generated, moderate growth |
| **Behavior & Analytics** | `user_events`, `user_preference_snapshots`, `recommendation_logs` | **HIGH GROWTH**, append-only events |
| **Notification** | `notifications` | Moderate growth, soft-deletable |
| **Audit** | `security_audit_logs` | Append-only, high growth |
| **Address** | `addresses` | Master data, per-user |
| **Tổng** | **29 bảng** | 8 domain nghiệp vụ; các nhóm kỹ thuật tách nhỏ để dễ kiểm tra ownership |

### 23.2 Main Entities and Relationships

| Entity | Type | Ownership | Key Relationships |
|--------|------|-----------|------------------|
| **User** | Master | user module | 1:N Addresses, 1:0..1 Cart, 1:N Orders, 1:N UserEvents, 1:N EmailVerificationTokens |
| **Product** | Master | catalog module | N:1 Category, N:1 Brand, 1:N Variants, 1:N Images, M:N Tags |
| **ProductVariant** | Master | catalog module | N:1 Product, 1:1 Inventory |
| **Inventory** | Master | inventory module | 1:1 ProductVariant |
| **Cart** | Transactional | cart module | Mỗi Cart thuộc đúng 1 User; mỗi User có 0..1 Cart, Cart có 1:N CartItems |
| **CartItem** | Transactional | cart module | N:1 Cart, N:1 ProductVariant |
| **Order** | Transactional (immutable) | order module | N:1 User, 1:N OrderItems, 1:N StatusHistory |
| **OrderItem** | Snapshot (immutable) | order module | N:1 Order, ref ProductVariant |
| **UserEvent** | Event (append-only) | user module | N:1 User, ref Product; Recommendation chỉ đọc qua `UserBehaviorReader` |
| **UserPreferenceSnapshot** | Computed | recommendation module | Mỗi Snapshot thuộc đúng 1 User; mỗi User có 0..1 Snapshot |
| **Review** | User-generated | review module | N:1 User, N:1 Product, unique(user,product) |
| **PaymentTransaction** | Transactional | payment module | N:1 Order |

### 23.3 Snapshot and Immutable Data

| Table | Snapshot Fields | Why |
|-------|----------------|-----|
| `order_items` | product_name, variant_sku, variant_size, variant_color, unit_price, variant_image | Product/price may change after order. Order history must be accurate. |
| `orders` | shipping_name, shipping_phone, shipping_province, shipping_district, shipping_ward, shipping_street | User may delete/edit address. Order shipping info must be preserved. |

### 23.4 High-Growth Tables

| Table | Growth Rate | Retention Strategy | Index Strategy |
|-------|-----------|-------------------|---------------|
| `user_events` | ~100-500 rows/user/month | Delete events > 6 months old | `(user_id, event_type, created_at DESC)` composite |
| `recommendation_logs` | ~20 rows/user/day | Delete > 3 months | `(user_id, type, created_at)` |
| `security_audit_logs` | ~5-10 rows/user/month | Archive > 1 year | `(user_id, created_at)` |

### 23.5 Soft Delete Candidates

| Table | Strategy | Why |
|-------|----------|-----|
| `products` | Soft delete (`status = 'DISCONTINUED'`) | Referenced by order_items, user_events |
| `users` | Soft delete (`status = 'INACTIVE'/'BANNED'`) sau khi đã verify; hard delete riêng cho account chưa verify quá 7 ngày | Giữ lịch sử commerce nhưng dọn đăng ký rác |
| `categories`, `brands` | Soft delete (`is_active = false`) | Referenced by products |
| `reviews` | Soft delete (`status = 'REJECTED'`) | Audit trail |

### 23.6 Index Direction (Blueprint)

| Category | Key Indexes |
|----------|------------|
| **Product browsing** | `(status, category_id)`, `(status, brand_id)`, `(status, base_price)`, `(total_sold DESC) WHERE status='ACTIVE'`, `(created_at DESC) WHERE status='ACTIVE'` |
| **Inventory (hot path)** | `UNIQUE (variant_id)` |
| **Order queries** | `(user_id, status)`, `(status, ordered_at DESC)`, `UNIQUE (order_number)` |
| **Recommendation** | `(user_id, event_type, created_at DESC)`, `(product_id) WHERE product_id IS NOT NULL` |
| **Review** | `(product_id, status)`, `UNIQUE (user_id, product_id)` |
| **Auth** | `UNIQUE (email)`, `UNIQUE (username)`, `(token_hash)` |

`users.email_verified_at` là nullable timestamp và độc lập với `users.status`. `email_verification_tokens` lưu SHA-256 hash của token random 256-bit, dùng một lần, hết hạn sau 24 giờ; resend vô hiệu token cũ. Dùng partial index trên `users(created_at) WHERE email_verified_at IS NULL` cho cleanup sau 7 ngày và index token hash cho lookup.

---

## 24. Security Architecture

### 24.1 Authentication

| Component | Decision |
|-----------|---------|
| Password hashing | BCrypt (strength=12) |
| JWT Access Token | HMAC-SHA256, 15-minute expiry |
| JWT payload | `{sub: userId, email, roles[], iat, exp}` — no sensitive data |
| Refresh Token | Secure random (256-bit), stored as SHA-256 hash in DB, 7-day expiry |
| Email verification | Link xác nhận; token random 256-bit, lưu SHA-256 hash, one-time, TTL 24 giờ |
| Login gate | Password login trả `403 EMAIL_NOT_VERIFIED` khi `email_verified_at IS NULL`; không auto-login sau verify |
| Google login | Backend verify ID token và bắt buộc `email_verified=true`; local `email_verified_at=NOW()` |
| Token rotation | Every refresh → new Access + Refresh pair, old Refresh revoked |
| Logout | Revoke Refresh Token in DB. Optional: blacklist Access Token in Redis until expiry |

Luồng đăng ký không cấp JWT: backend tạo user với `email_verified_at = NULL`, lưu hash token và publish `auth.email.verification.requested`. React mở `/verify-email?token=...` nhưng chỉ gửi `POST /auth/verify-email` sau thao tác xác nhận của user để tránh mail scanner kích hoạt link. Resend vô hiệu token cũ; verify thành công cũng vô hiệu mọi token còn lại và không auto-login.

### 24.2 Authorization

| Role | Permissions |
|------|------------|
| **ROLE_CUSTOMER** | Own profile, addresses, cart, wishlist, orders, reviews |
| **ROLE_ADMIN** | All CUSTOMER + manage products, categories, brands, orders, users, coupons, reviews, dashboard |

**Resource ownership:** Service layer checks `order.userId == currentUserId` for customer endpoints.

### 24.3 API Security

| Measure | Implementation |
|---------|---------------|
| Input Validation | `@Valid` + Bean Validation on all Request DTOs |
| DTO Boundaries | Entity never exposed as request/response body |
| Global Exception Handler | `@RestControllerAdvice` — no stack traces leaked |
| CORS | Only frontend origin allowed (configured via env var) |
| Rate Limiting | 5 req/min/IP on `/auth/login`, `/auth/register`, `/auth/verification/resend`, `/auth/forgot-password` |
| Mail scanner safety | GET `/verify-email?token=...` chỉ mở React confirmation page; chỉ POST sau khi user bấm xác nhận |
| Parameterized Queries | JPA/JPQL — no string concatenation SQL |
| Sensitive Data | Never log passwords, never include in API responses |

### 24.4 Web Security

| Measure | Decision |
|---------|---------|
| HTTPS | Enforced in production (Docker with reverse proxy). Dev: HTTP OK |
| CSRF | **Disabled** — React SPA + JWT (no cookies) = CSRF not applicable |
| XSS | React auto-escapes by default. API returns JSON, not HTML |
| Security Headers | Spring Security defaults: `X-Content-Type-Options`, `X-Frame-Options`, `Cache-Control` |

### 24.5 Secrets Management

```
.env (not committed to Git):
  DB_URL, DB_USERNAME, DB_PASSWORD
  JWT_SECRET (base64 encoded 256-bit)
  REDIS_PASSWORD
  RABBITMQ_USERNAME, RABBITMQ_PASSWORD
  ZALOPAY_APP_ID, ZALOPAY_KEY1, ZALOPAY_KEY2
  CLOUDINARY_API_KEY, CLOUDINARY_API_SECRET
  MAIL_HOST=smtp-relay.brevo.com, MAIL_PORT=587
  MAIL_USERNAME, MAIL_PASSWORD, MAIL_FROM
  FRONTEND_BASE_URL

.gitignore: .env, *.env.local, application-secret.*
Docker: env_file directive in docker-compose.yml
```

---

## 25. Error Handling and Observability

### 25.1 Error Handling Strategy

```
Standard Error Response:
{
  "success": false,
  "error": {
    "code": "INSUFFICIENT_STOCK",
    "message": "Product 'Nike Air Max' has only 1 item available",
    "timestamp": "2026-08-25T15:30:00Z",
    "path": "/api/v1/orders/checkout"
  }
}

Exception Hierarchy:
  BusinessException (400)
  ├── InsufficientStockException (409 Conflict)
  ├── InvalidCouponException (400)
  └── DuplicateReviewException (409)
  ResourceNotFoundException (404)
  AccessDeniedException (403)
  AuthenticationException (401)
  RateLimitExceededException (429)
  Exception (500 — catch-all, mask internal details)
```

### 25.2 Observability

| Level | Tool | Scope |
|-------|------|-------|
| **Logging** | SLF4J + Logback | Structured logging, request IDs, no sensitive data |
| **Health Check** | Spring Boot Actuator `/actuator/health` | DB, Redis, RabbitMQ connection health |
| **API Docs** | OpenAPI 3 + Swagger UI | Auto-generated from controllers |
| **Metrics** | Actuator `/actuator/metrics` | JVM, HTTP requests, custom recommendation metrics |
| **Monitoring** | Prometheus + Grafana | **NICE TO HAVE** — only if time allows |

---

## 26. Technology Decisions

### 26.1 Optional Technology Assessment

#### Redis

| # | Question | Answer |
|---|---------|--------|
| 1 | Problem | Recommendation computation is expensive (500ms-2s). Rate limiting needs fast counter. |
| 2 | Without Redis | Every recommendation request hits DB. Rate limiting requires DB queries. |
| 3 | Redis solves | Registry TTL hữu hạn cho cache, session projection, single-flight và rate-limit; Redis không là source of truth |
| 4 | Exact use cases | Theo danh mục cache chuẩn tại `architecture/02-high-level-architecture.md` |
| 5 | Complexity cost | Low — Spring Data Redis, simple GET/SET/INCREMENT |
| 6 | Fits 15 weeks? | ✅ Yes — ~2 days to integrate |
| 7 | **FINAL: YES** | |

#### RabbitMQ

| # | Question | Answer |
|---|---------|--------|
| 1 | Problem | Email sending blocks HTTP response (2-5s). Need reliable async notification. |
| 2 | Without RabbitMQ | @Async works but loses messages on crash. Synchronous email blocks user. |
| 3 | RabbitMQ solves | Durable message delivery, retry with DLQ, decoupled notification |
| 4 | Exact use cases | Bảy event chuẩn: `auth.email.verification.requested`, `auth.password.reset.requested`, `auth.password.changed`, `order.created`, `order.status.changed`, `payment.completed`, `review.created` |
| 5 | Complexity cost | Medium — Exchange/Queue config, Consumer setup, DLQ |
| 6 | Fits 15 weeks? | ✅ Yes — ~3 days to integrate |
| 7 | **FINAL: YES** | |

#### OpenAPI / Swagger

| # | Question | Answer |
|---|---------|--------|
| 1 | Problem | Need API documentation for frontend developer and thesis |
| 5 | Complexity cost | Very low — add dependency + annotations |
| 7 | **FINAL: YES** | |

#### Cloudinary (Image Storage)

| # | Question | Answer |
|---|---------|--------|
| 1 | Problem | Product images need external storage (not in DB, not on local filesystem) |
| 5 | Complexity cost | Low — SDK integration |
| 7 | **FINAL: YES** — Free tier sufficient for demo | |

#### Testcontainers

| # | Question | Answer |
|---|---------|--------|
| 1 | Problem | Integration tests need real PostgreSQL/Redis |
| 5 | Complexity cost | Low — but adds Docker dependency in CI |
| 7 | **FINAL: NICE TO HAVE** — Use if time allows, H2/mock for initial tests | |

#### Spring Boot Actuator

| # | Question | Answer |
|---|---------|--------|
| 1 | Problem | Need health checks and basic metrics |
| 5 | Complexity cost | Very low — add dependency |
| 7 | **FINAL: YES** — SHOULD HAVE | |

#### ZaloPay Sandbox

| # | Question | Answer |
|---|---------|--------|
| 1 | Problem | Need real online payment experience beyond COD |
| 2 | Without it | Only mock payment, less realistic |
| 3 | ZaloPay solves | Real payment flow (sandbox), signed webhook, MAC verification và Query Order reconciliation |
| 4 | Exact use case | Customer pays online during checkout |
| 5 | Complexity cost | Medium — API integration, webhook signature/MAC và scheduled reconciliation |
| 6 | Fits 15 weeks? | ✅ Yes — ~3-4 days, well-documented API, Java SDK on GitHub |
| 7 | **FINAL: YES** | Signed webhook là Must Have và cơ chế chính; Query Order polling là Should Have để đối soát giao dịch `PENDING` khi webhook trễ/thất lạc |

---

## 27. Trade-off Table

| # | Decision | Options | Chosen | Why | Trade-off | Rejected Complexity |
|---|---------|---------|--------|-----|-----------|-------------------|
| 1 | Architecture | Modular Monolith vs Microservices | **Modular Monolith** | 1 developer, 15 weeks, no network overhead | Cannot scale modules independently | K8s, service mesh, distributed tracing |
| 2 | Database | PostgreSQL only vs PG + Redis | **PG + Redis** | Recommendation cache + rate limiting justify Redis | Extra infrastructure dependency | Redis Cluster, Redis Sentinel |
| 3 | Redis use cases | Broad cache vs bounded registry | **Bounded key registry with explicit TTL** | Theo registry chuẩn trong High-level Architecture | Thêm hạ tầng Redis và Lua test | Redis Cart hoặc session source of truth |
| 4 | Async processing | Sync vs @Async vs RabbitMQ | **Sync cho state transition; RabbitMQ cho side effect** | Cập nhật nghiệp vụ ngay, notification/logging tách bất đồng bộ | RabbitMQ infrastructure | Kafka, distributed choreography |
| 5 | Recommendation | Dynamic per-request vs Precomputed | **Batch candidates + online rerank** | Cân bằng chi phí và session freshness | Candidate stale tối đa chu kỳ batch | Dynamic full-catalog scoring |
| 6 | Preference storage | On-demand calculation vs Snapshot table | **Snapshot table (scheduled + Admin per-user recompute)** | Avoid heavy computation on every request; deterministic demo refresh | Bình thường stale đến batch kế tiếp (6h), trừ khi Admin chạy lại User | Real-time stream processing |
| 7 | Session context | Redis projection vs PostgreSQL request query | **Redis projection, PostgreSQL source of truth** | Online re-rank đọc tối đa 20 pair với TTL 2 giờ | Projection có thể mất khi Redis down | Redis làm durable event store |
| 8 | Guest recommendation | Personalized vs Trending only | **Trending pool + session rerank** | Không tạo snapshot Guest nhưng vẫn phản ứng trong phiên | Không có long-term Guest profile | Anonymous full scoring |
| 9 | Candidate generation | Full catalog scan vs Multi-source funnel | **Multi-source funnel (~150 candidates)** | Avoids scoring 500+ products | May miss edge-case products | Full catalog scoring, ANN |
| 10 | Scoring strategy | ML model vs Weighted formula | **Weighted Multi-Factor** | Explainable, implementable in Java, no Python | Less accurate than ML | TensorFlow, collaborative filtering |
| 11 | Inventory strategy | Optimistic vs Pessimistic vs Atomic SQL | **Pessimistic (SELECT FOR UPDATE)** | Simple, guaranteed, testable, demo-friendly | Lock contention at scale | Distributed locks, saga pattern |
| 12 | Cart storage | Redis vs PostgreSQL | **PostgreSQL** | Persistent across sessions, no data loss on Redis crash | Slightly slower than Redis | Redis cart with sync-to-DB |
| 13 | Search | PostgreSQL ILIKE/tsvector vs Elasticsearch | **PostgreSQL** | Demo scale (~500 products), no need for Elasticsearch | Less powerful full-text search | Elasticsearch cluster |
| 14 | Payment | Mock vs ZaloPay Sandbox | **COD + ZaloPay Sandbox** | Signed webhook cập nhật real-time; polling chỉ reconciliation | Cần endpoint webhook có thể được ZaloPay gọi tới khi tích hợp | Stripe, VNPay, real production payment |

---

## 28. Risks and Scope Control

### 28.1 Risk Matrix

| Risk | Probability | Impact | Mitigation |
|------|------------|--------|-----------|
| Time overrun on recommendation system | Medium | High | Implement scoring formula first (2 days), funnel stages incrementally |
| ZaloPay integration issues | Medium | Medium | Bắt đầu sandbox/webhook sớm, kiểm tra MAC và khả năng nhận callback trước khi nối checkout |
| Frontend takes longer than expected | High | Medium | Keep frontend minimal, focus on backend quality |
| Redis/RabbitMQ Docker issues | Low | Medium | Document setup thoroughly, test early in week 2 |
| Brevo credential/delivery issue blocks registration demo | Medium | High | Test STARTTLS + sender identity in week 1; expose resend and inspect RabbitMQ DLQ |
| Database migration conflicts | Low | Low | Version Flyway migrations carefully, test on clean DB |

### 28.2 Scope Reduction Plan (If behind schedule)

**Week 8 checkpoint — If behind by >1 week:**
1. Simplify Promotion/Coupon → chỉ giữ coupon percentage/fixed cơ bản
2. Simplify Review moderation → giữ approve/reject, không thêm workflow nâng cao
3. Simplify Admin dashboard → giữ các thống kê bắt buộc, bỏ biểu đồ mở rộng
4. Keep ZaloPay signed webhook; postpone polling reconciliation (Should Have)

**Week 12 checkpoint — If behind by >2 weeks:**
1. Không bỏ Event API dual rate limit; nếu chậm chỉ hoãn dashboard/metric nâng cao
2. Reduce: Email notification → giữ verification và email thiết yếu qua Brevo; giảm template/retry nâng cao
3. Drop: Recommendation metrics → No CTR tracking
4. Giữ nguyên công thức scoring chuẩn và fallback `rec:trending`; không tạo phiên bản thuật toán rút gọn khác

**NEVER drop (core thesis value):**
- Recommendation algorithm theo công thức chuẩn duy nhất
- Inventory concurrency control
- JWT authentication
- Email verification trước password login, cleanup sau 7 ngày
- RabbitMQ + Brevo SMTP tối thiểu cho Notification module
- PostgreSQL transaction management
- Docker deployment

---

## 29. FINAL DESIGN DECISIONS

| Decision Area | Final Choice |
|--------------|-------------|
| **Architecture** | Modular Monolith — single Spring Boot 3.x application |
| **Database** | PostgreSQL 16 — System of Record. Flyway migrations. |
| **Redis** | **YES** — scope theo key registry trong `02-high-level-architecture.md` |
| **Redis exact use cases** | Recommendation: candidates/trending/session/compute lock; Event API: identity limit 60/phút và IP limit 300/phút bằng hai key riêng; các module khác giữ key/TTL riêng |
| **RabbitMQ** | **YES** — post-transaction email, in-app notification và domain-event side effects |
| **RabbitMQ exact use cases** | `auth.email.verification.requested`, `auth.password.reset.requested`, `auth.password.changed`, `order.created`, `order.status.changed`, `payment.completed`, `review.created`; behavior ingestion vẫn direct DB |
| **Email verification** | Link qua Brevo SMTP; token 256-bit lưu SHA-256 hash, TTL 24 giờ, resend invalidates old token, cleanup unverified user sau 7 ngày |
| **Recommendation strategy** | Rule-Based + Weighted Multi-Factor Scoring + Content-Based Signals |
| **Candidate generation** | Batch tạo và lưu top 150; novelty chỉ chèn candidate mới vào pool, không thêm scoring factor |
| **Ranking signals** | Năm-factor base score và mọi normalization theo đặc tả 09; online chỉ session boost, eligibility và diversity |
| **Batch jobs** | Recommendation tự recompute mỗi 6 giờ từ `user_events`; Admin có endpoint đồng bộ chạy cùng computation service cho một User khi demo/vận hành |
| **Session context** | PostgreSQL `user_events` là source of truth; Redis `sess:{sessionId}:recent` là projection tối đa 20 pair, TTL 2 giờ. |
| **Guest personalization** | Không có long-term snapshot; Guest dùng trending pool + session re-ranking qua optional `X-Session-Id`; merge best effort. |
| **Cache strategy** | Cache-aside theo TTL chuẩn trong `02-high-level-architecture.md`. |
| **Cold start** | Customer chưa có behavior data/snapshot dùng cùng `rec:trending`; không onboarding hoặc partial personalization |
| **Metrics** | MUST: API latency, cache hit rate, error rate. SHOULD: Customer-only impressions, clicks, CTR và Admin dashboard; log độc lập, không làm input recommendation. NICE: conversion, coverage. |
| **Inventory strategy** | Pessimistic Locking (SELECT FOR UPDATE) + Reservation model |
| **Order/payment scope** | Core order flow đến DELIVERED; COMPLETED, RETURNED và polling reconciliation là Should Have. COD + ZaloPay Sandbox webhook. |
| **Search strategy** | PostgreSQL ILIKE + tsvector for full-text search. No Elasticsearch. |
| **Payment gateway** | **ZaloPay Sandbox** — signed webhook chính; Query Order API chỉ reconciliation Should Have |
| **File storage** | Cloudinary (free tier) |
| **API documentation** | OpenAPI 3 + Swagger UI |

---

## 30. BLUEPRINT FOR NEXT DESIGN PHASE

### A. Use Case Diagram Blueprint

**Actors:** Guest, Customer, Admin, ZaloPay (external), Brevo SMTP (external)

**Customer Use Cases:**
- Register, Verify Email, Resend Verification, Login, Logout, Change Password, Forgot Password
- View/Edit Profile, Manage Addresses
- Browse Products, Search Products, Filter/Sort Products
- View Product Detail, View Similar Products
- Add to Cart, Update Cart, Remove from Cart
- Add to Wishlist, Remove from Wishlist, Move Wishlist to Cart
- Checkout (COD), Checkout (ZaloPay)
- View Order History, View Order Detail, Cancel Order
- Write Review
- View Personalized Recommendations
- View Notifications

**Admin Use Cases:**
- CRUD Products/Variants/Images
- CRUD Categories, CRUD Brands
- Manage Inventory (update stock)
- Manage Orders (update status)
- Manage Users (ban/activate)
- CRUD Coupons
- Moderate Reviews
- View Dashboard Statistics

**Include relationships:**
- Checkout «includes» Validate Cart, Validate Stock, Process Payment và Create Order
- ZaloPay payment «includes» Create ZaloPay Order và Handle Signed Webhook (cơ chế chính)

**Extend relationships:**
- Apply Coupon «extends» Checkout khi có coupon code
- Query/Reconcile Payment Status «extends» ZaloPay payment khi webhook trễ/không tới (Should Have)
- Cancel Order «extends» View Order Detail (only for PENDING/CONFIRMED)

### B. ERD Blueprint

**Entities and Relationships:**

| Entity | Cardinality | Related Entity |
|--------|-------------|---------------|
| User | 1:N | Address |
| User | M:N | Role (via user_roles) |
| User | 1:0..1 | Cart |
| User | 1:N | Order |
| User | 1:N | Review |
| User | 1:N | UserEvent |
| User | 1:0..1 | UserPreferenceSnapshot |
| User | 1:N | Notification |
| User | 1:N | RefreshToken |
| User | 1:N | WishlistItem |
| Category | 1:N | Category (self-ref, parent) |
| Category | 1:N | Product |
| Brand | 1:N | Product |
| Product | 1:N | ProductVariant |
| Product | 1:N | ProductImage |
| Product | M:N | Tag (via product_tags) |
| Product | 1:N | Review |
| Product | 1:N | WishlistItem |
| ProductVariant | 1:1 | Inventory |
| ProductVariant | 1:N | CartItem |
| Cart | 1:N | CartItem |
| Order | 1:N | OrderItem |
| Order | 1:N | OrderStatusHistory |
| Order | 1:N | PaymentTransaction |

**Snapshot entities:** OrderItem, Order (address fields)
**History entities:** OrderStatusHistory, SecurityAuditLog
**Behavior/Analytics entities:** UserEvent, RecommendationLog, UserPreferenceSnapshot

### C. Physical Database Blueprint

**Transaction-sensitive tables (require locking/ACID):**
- `inventory` (SELECT FOR UPDATE during checkout)
- `orders` + `order_items` (atomic creation)
- `cart_items` (clear after checkout)

**High-growth tables (need retention policy):**
- `user_events` (~100-500 rows/user/month, retain 6 months)
- `recommendation_logs` (~20 rows/user/day, retain 3 months)
- `security_audit_logs` (retain 1 year)

**Index candidates:** See §23.6

### D. API Design Blueprint

| Domain | Main Endpoints | Type |
|--------|---------------|------|
| **Auth** | POST /auth/register, /auth/verify-email, /auth/verification/resend, /auth/login, /auth/refresh, /auth/logout, /auth/forgot-password, /auth/reset-password | Command |
| **User** | GET/PUT /profile, GET/POST/PUT/DELETE /addresses | Query + Command |
| **Catalog** | GET /products, /products/{slug}, /categories, /brands, /products/search | Query |
| **Cart** | GET /cart, POST /cart/items, PUT /cart/items/{id}, DELETE /cart/items/{id} | Command |
| **Wishlist** | GET /wishlist, POST /wishlist/{productId}, DELETE /wishlist/{productId} | Command |
| **Order** | POST /orders/checkout, GET /orders, GET /orders/{id}, POST /orders/{id}/cancel | Command + Query |
| **Payment** | POST /payments/zalopay/create-order, GET /payments/zalopay/status | Command |
| **Review** | GET /products/{id}/reviews, POST /reviews | Query + Command |
| **Recommendation** | GET /recommendations, GET /products/{id}/similar; Should Have cho Customer: POST /recommendations/impression, POST /recommendations/click | Query + Command |
| **Notification** | GET /notifications, PUT /notifications/{id}/read | Query + Command |
| **Admin** | CRUD /admin/products, /admin/categories, /admin/brands, /admin/orders, /admin/users, /admin/coupons, /admin/reviews, /admin/dashboard; POST /admin/recommendations/users/{userId}/recompute | All |

**API prefix:** `/api/v1/`

### E. Package Structure Blueprint

```
com.conglapdev.fashionecommerce
├── FashionEcommerceApplication.java
│
├── shared/
│   ├── config/          (SecurityConfig, RedisConfig, RabbitMQConfig, etc.)
│   ├── security/        (JwtTokenProvider, JwtAuthFilter, UserPrincipal)
│   ├── exception/       (GlobalExceptionHandler, BusinessException, etc.)
│   ├── event/           (EmailVerificationRequestedEvent, PasswordResetRequestedEvent, OrderCreatedEvent, etc.)
│   ├── messaging/       (RabbitMQ producer, message DTOs)
│   ├── cache/           (CacheKeys constants)
│   └── util/            (SlugUtils, PageResponse, Constants)
│
├── auth/
│   ├── controller/      (AuthController)
│   ├── service/         (AuthService, EmailVerificationService, UnverifiedAccountCleanupJob)
│   ├── dto/             (LoginRequest, RegisterRequest, VerifyEmailRequest, ResendVerificationRequest, etc.)
│   └── entity/          (RefreshToken, EmailVerificationToken, PasswordResetToken)
│
├── user/
│   ├── controller/      (UserProfileController, AddressController)
│   ├── service/         (UserService, AddressService)
│   ├── dto/
│   ├── entity/          (User, Role, Address)
│   ├── mapper/
│   └── repository/
│
├── catalog/
│   ├── controller/      (ProductController, CategoryController, BrandController)
│   ├── service/         (ProductService, CategoryService, BrandService)
│   ├── dto/
│   ├── entity/          (Product, ProductVariant, ProductImage, Category, Brand, Tag)
│   ├── mapper/
│   └── repository/
│
├── inventory/
│   ├── service/         (InventoryService)
│   ├── entity/          (Inventory)
│   └── repository/
│
├── cart/
│   ├── controller/      (CartController)
│   ├── service/         (CartService)
│   ├── dto/
│   ├── entity/          (Cart, CartItem)
│   └── repository/
│
├── wishlist/
│   ├── controller/      (WishlistController)
│   ├── service/         (WishlistService)
│   ├── entity/          (WishlistItem)
│   └── repository/
│
├── order/
│   ├── controller/      (OrderController)
│   ├── service/         (OrderService, CheckoutService)
│   ├── dto/
│   ├── entity/          (Order, OrderItem, OrderStatusHistory)
│   ├── enums/           (OrderStatus, PaymentStatus)
│   └── repository/
│
├── payment/
│   ├── controller/      (PaymentController)
│   ├── service/         (ZaloPayService, ZaloPayPollingService)
│   ├── dto/
│   ├── entity/          (PaymentTransaction)
│   └── repository/
│
├── coupon/
│   ├── controller/      (CouponController)
│   ├── service/         (CouponService)
│   ├── entity/          (Coupon)
│   └── repository/
│
├── review/
│   ├── controller/      (ReviewController)
│   ├── service/         (ReviewService)
│   ├── entity/          (Review)
│   └── repository/
│
├── recommendation/
│   ├── controller/      (RecommendationController, AdminRecommendationController)
│   ├── service/         (RecommendationService, UserEventService, PreferenceComputationService, PreferenceRecomputeScheduler)
│   ├── engine/          (CandidateGenerator, WeightedScoringEngine, DiversityReranker)
│   ├── dto/
│   ├── entity/          (UserEvent, UserPreferenceSnapshot, RecommendationLog)
│   └── repository/
│
├── notification/
│   ├── controller/      (NotificationController)
│   ├── service/         (NotificationService, BrevoEmailService)
│   ├── consumer/        (EmailVerificationConsumer, EmailConsumer, NotificationConsumer)
│   ├── entity/          (Notification)
│   └── repository/
│
└── admin/
    ├── controller/      (AdminProductController, AdminOrderController, AdminUserController, AdminDashboardController)
    └── service/         (AdminDashboardService)
```

**Dependency Rules:**
- Each module only imports its own entities/repositories
- Cross-module communication via Service interfaces only
- `shared/` contains infrastructure (security, config, events, exceptions)
- `notification/` has NO dependencies — purely event-driven
- `admin/` can access all other modules' services (read + write)

---

> [!CAUTION]
> **DỪNG TẠI ĐÂY.** Đây là FINAL SYSTEM DESIGN ANALYSIS. Không viết code, không tạo SQL, không tạo migration, không implement. Chờ review từ sinh viên trước khi tiến hành bước tiếp theo.

---

*Phiên bản tài liệu: 1.0 — 2026-08-25*
*Next phase: Use Case Diagram → ERD → Physical Database → API Design → Package Structure → Implementation Plan → Code*

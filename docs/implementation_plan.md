# FINAL SYSTEM DESIGN ANALYSIS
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
- Caching Strategy (Redis theo sáu key pattern và TTL đã chốt)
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
- [ ] Redis Cache theo 6 key patterns chuẩn trong `architecture/02-high-level-architecture.md`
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
| 3 | **Users**: ~20-200 test users, ~50,000 behavior events | Recommendation tính trực tiếp bằng SQL + Java, không cần precompute toàn bộ |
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
| F12 | **Recommendation** | Customer có preference nhận personalized recommendation; Product Detail có similar products; Guest và Customer cold-start chỉ nhận `rec:trending` |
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
| G3 | View trending recommendation | Chỉ `rec:trending` dùng chung, không personalized |
| G4 | Register/Verify/Login | Đăng ký → xác minh email → đăng nhập để chuyển thành Customer |

**FINAL DECISION — Guest Personalization: NO.**
- Không session-based recommendation cho guest
- Có `session_id` behavior tracking để merge vào Customer sau password login đã verify hoặc Google login thành công; registration chưa merge
- Guest chỉ nhận `rec:trending` với TTL 15 phút và không ghi `recommendation_logs`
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
| **Cache** | Stale data chấp nhận trong TTL | 15-30 phút staleness OK |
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
| `user` | Profile, Address, Role management, behavior event và merge Guest session | `users`, `roles`, `user_roles`, `addresses`, `user_events` | — |
| `catalog` | Product, Category, Brand, Tag, Image management | `categories`, `brands`, `products`, `product_variants`, `product_images`, `tags`, `product_tags` | — |
| `inventory` | Stock tracking, Reserve/Release | `inventory` | — |
| `cart` | Cart management (add/update/remove items) | `carts`, `cart_items` | `catalog` (read price, variant info) |
| `wishlist` | Wishlist management | `wishlist_items` | `catalog` (read product info) |
| `order` | Checkout, Order lifecycle, Order history | `orders`, `order_items`, `order_status_history` | `catalog` (snapshot), `inventory` (lock+reserve), `cart` (read+clear) |
| `payment` | ZaloPay integration, COD handling, Payment status | `payment_transactions` | `order` (update payment status) |
| `review` | Product reviews, Rating aggregation | `reviews` | `catalog` (update avg_rating) |
| `recommendation` | Preference computation, hard filter, scoring, fallback trending và CTR logging Should Have | `user_preference_snapshots`, `recommendation_logs` | `catalog` (read products), `user` qua `UserBehaviorReader` |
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
- `recommendation` đọc product từ `catalog` và behavior từ `user` qua `UserBehaviorReader`, nhưng không đọc trực tiếp repository của hai module này hoặc từ `order`; dữ liệu order được nhận qua event.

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

```plantuml
@startuml
skinparam shadowing false

actor "Guest / Customer" as C
participant "React SPA" as FE
participant RecommendationController as API
participant RecommendationService as SVC
database Redis as REDIS
participant ScoringEngine as ENGINE
database PostgreSQL as DB

group [Must Have] Core recommendation
    C->>FE: Mở trang có recommendation
    FE->>API: GET /api/v1/recommendations?limit=20\nJWT hoặc X-Session-Id
    API->>SVC: getRecommendations(identity, limit)

    alt Guest
        SVC->>REDIS: GET rec:trending
        alt Trending cache MISS
            SVC->>DB: Query product ACTIVE còn hàng\nORDER BY total_sold DESC
            SVC->>REDIS: SET rec:trending TTL=15min
        end
    else Customer
        SVC->>REDIS: GET rec:{userId}
        alt Personalized cache HIT
            REDIS-->>SVC: List<ProductId>
            SVC->>DB: SELECT products WHERE id IN (cached_ids)
        else Personalized cache MISS
            SVC->>DB: Load UserPreferenceSnapshot
            alt Chưa có behavior data hoặc preference (Cold Start)
                SVC->>REDIS: GET rec:trending
                alt Trending cache MISS
                    SVC->>DB: Query product ACTIVE còn hàng\nORDER BY total_sold DESC
                    SVC->>REDIS: SET rec:trending TTL=15min
                end
            else Có preference (Full Personalized)
                SVC->>ENGINE: generateCandidates(userId, pref)
                ENGINE->>DB: Stage 1: Candidate Generation SQL (~150 products)
                ENGINE->>ENGINE: Stage 2: Hard Filter (ACTIVE, stock, duplicates)
                ENGINE->>ENGINE: Stage 3: Chuẩn hóa 5 signal về 0..1\nvà áp dụng công thức chuẩn duy nhất
                ENGINE->>ENGINE: Stage 4: Re-ranking (diversity rules)
                ENGINE-->>SVC: Top N products
                SVC->>REDIS: SET rec:{userId} TTL=30min
            end
        end
    end

    SVC-->>API: List<ProductSummary>
    API-->>FE: 200 OK
    FE-->>C: Render recommendation
end

opt [Should Have — request riêng, chỉ Customer]
    FE->>API: POST /api/v1/recommendations/impression\n{productIds[], source}
    API->>DB: INSERT recommendation_logs (IMPRESSION)
    C->>FE: Click product được gợi ý
    FE->>API: POST /api/v1/recommendations/click\n{productId, source}
    API->>DB: INSERT recommendation_logs (CLICK)
    note over FE,DB
      Không block core response.
      Không làm input cho snapshot, candidate hoặc scoring.
      Guest không gọi hai endpoint này.
    end note
end
@enduml
```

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

### 16.1 Overall Data Flow

```plantuml
@startuml
left to right direction
skinparam shadowing false

package "User Signals" as INPUT {
    rectangle "VIEW_PRODUCT" as VIEW
    rectangle "ADD_TO_CART" as CART
    rectangle "ADD_TO_WISHLIST" as WISH
    rectangle "PURCHASE" as BUY
    rectangle "REVIEW" as RATE
}

package "Data Storage" as STORAGE {
    database "user_events\n(raw events)" as EVENTS
    database "user_preference_snapshots\n(computed profile)" as PREFS
}

component "PreferenceComputationService\nScheduler 6 giờ + Admin per-user" as PREF_COMP

package "Recommendation Pipeline" as PIPELINE {
    rectangle "Stage 1: Candidate Generation\n~100-200 products" as CANDIDATE
    rectangle "Stage 2: Hard Filtering\nACTIVE, Stock, Duplicates" as FILTER
    rectangle "Stage 3: Weighted Scoring\nCông thức chuẩn duy nhất" as SCORING
    rectangle "Stage 4: Re-Ranking\nCategory Diversity" as RERANK
}

package "Serving" as OUTPUT {
    database "Redis Cache\nTTL=30min" as CACHE
    rectangle "REST API Response\nTop N Products" as API
}

INPUT --> EVENTS
EVENTS --> PREF_COMP : nguồn duy nhất
PREF_COMP --> PREFS : cùng snapshot chuẩn hóa
PREFS --> CANDIDATE
EVENTS --> CANDIDATE : recent events
CANDIDATE --> FILTER
FILTER --> SCORING
SCORING --> RERANK
RERANK --> CACHE
CACHE --> API
RERANK --> API : cache miss

package "Fallback một tầng" as FALLBACK {
    rectangle "rec:trending\nTTL 15 phút" as F1
}

rectangle "Guest / Customer cold-start" as COLD
COLD --> F1
F1 --> API

package "CTR Measurement [Should Have]" as CTR {
    actor "Customer" as CTR_CUSTOMER
    rectangle "Impression / Click API\nCustomer only" as CTR_API
    database "recommendation_logs\nkhông làm input tính toán" as CTR_LOGS
}

CTR_CUSTOMER --> CTR_API : request riêng sau core response
CTR_API --> CTR_LOGS : INSERT với user_id

note bottom of PREF_COMP
  Scheduler và Admin recompute không có scoring formula riêng.
  Personalized request kế tiếp luôn dùng cùng WeightedScoringEngine.
end note
@enduml
```

### 16.2 Behavior Signals Collected

| Event | Weight | Classification | Business Value | Recommendation Value | Storage |
|-------|--------|---------------|---------------|---------------------|---------|
| `VIEW_PRODUCT` | 1.0 | **MUST COLLECT** | Browse analytics | Weak interest signal | Low per event |
| `ADD_TO_CART` | 3.0 | **MUST COLLECT** | Purchase intent | Strong intent signal | Low |
| `ADD_TO_WISHLIST` | 4.0 | **MUST COLLECT** | Deferred interest | Very strong affinity | Low |
| `PURCHASE` | 6.0 | **MUST COLLECT** | Revenue | Strongest positive signal | Low |
| `REVIEW` | 5.0 | **MUST COLLECT** | Social proof | Strong opinion signal | Low |
| `SEARCH` | — | **OPTIONAL** | Search analytics | Weak (store as metadata in VIEW_PRODUCT if click) | — |

**KHÔNG THU THẬP:** `VIEW_CATEGORY` vì tín hiệu quá rộng; `REMOVE_FROM_CART` vì tín hiệu âm làm tăng độ phức tạp nhưng không tạo giá trị tương xứng trong phạm vi demo.

### 16.3 Event Data Structure (Logical)

```
UserEvent {
    id: UUID
    user_id: UUID (FK → users)
    event_type: Enum [VIEW_PRODUCT, ADD_TO_CART, ADD_TO_WISHLIST, PURCHASE, REVIEW]
    product_id: UUID (FK → products, nullable for SEARCH)
    category_id: UUID (FK → categories, derived from product)
    metadata: JSONB {
        search_query?: string,
        session_id?: string,
        source?: "homepage" | "category" | "search" | "recommendation",
        variant_id?: UUID
    }
    created_at: timestamptz
}
```

### 16.4 Long-Term vs Session Context

#### A. LONG-TERM PREFERENCE (Stored in `user_preference_snapshots`)

| Signal | Source | Computation |
|--------|--------|------------|
| Category affinity scores | All user_events grouped by category | `SUM(event_weight × time_decay)` per category |
| Brand affinity scores | All user_events grouped by brand | `SUM(event_weight × time_decay)` per brand |
| Price range preference | Products user interacted with | Percentile 25-75 of prices |
| Style preference | Products' style attribute from events | Most frequent styles |

**Tính lại:** Batch job `@Scheduled` chạy mỗi 6 giờ và endpoint `POST /api/v1/admin/recommendations/users/{userId}/recompute` cùng gọi `PreferenceComputationService`. Cả hai chỉ đọc `user_events` và tạo cùng cấu trúc snapshot chuẩn hóa; scheduler xử lý batch, còn endpoint full recompute đồng bộ một User để demo/vận hành. Chúng không có công thức xếp hạng riêng: personalized request kế tiếp luôn dùng công thức duy nhất của `WeightedScoringEngine` tại Stage 3.

`tag_scores` và `style_preferences` là metadata phục vụ candidate generation, không phải term thứ sáu trong weighted sum. Stage 3 chỉ có đúng năm signal trong công thức FINAL bên dưới.

**Time Decay Formula:**
```
decay_factor = e^(-λ × days_ago)
λ = 0.01

Examples:
  Yesterday:    decay = 0.99  (very recent, high weight)
  7 days ago:   decay = 0.93
  30 days ago:  decay = 0.74
  90 days ago:  decay = 0.41
  180 days ago: decay = 0.17  (very old, low weight)
```

#### B. RECENT / SESSION CONTEXT

**QUYẾT ĐỊNH CUỐI — Session Context:** Chỉ dùng PostgreSQL, không dùng Redis.

| Signal | Storage | How Used |
|--------|---------|----------|
| Recently viewed products (last 20) | `user_events` table (query `WHERE event_type='VIEW_PRODUCT' ORDER BY created_at DESC LIMIT 20`) | Boost similar products in candidate generation |
| Recent categories browsed | Derived from recent VIEW_PRODUCT events | Boost category in scoring |

**Vì sao không dùng Redis cho session context:**
- Query PostgreSQL trên bảng `user_events` đã có index đủ nhanh ở quy mô demo khoảng 50.000 event.
- Dùng thêm Redis sẽ phát sinh một cache key pattern, logic invalidation và failure mode mới.
- Complexity cost > benefit at this scale
- `idx_user_events_user_type_date (user_id, event_type, created_at DESC)` index handles this efficiently

**Cách ngữ cảnh gần đây điều chỉnh sở thích dài hạn:**
```
Nếu product.category_id thuộc category của 5 lượt xem gần nhất trong 1 giờ:
    recentContextBoost = 1.3
Ngược lại:
    recentContextBoost = 1.0

final_score = score × priceMatchMultiplier × recentContextBoost
```

`recentContextBoost` là hệ số nhân lên `final_score`, không phải thành phần cộng trong weighted sum.

---

## 17. Multi-Stage Recommendation Funnel

### STAGE 1: CANDIDATE GENERATION

**Goal:** Narrow full catalog (~500 products) to ~100-200 candidates WITHOUT scoring everything.

**Candidate Sources (FINAL):**

| Source | Query Strategy | Target Count | Priority |
|--------|---------------|-------------|----------|
| **Category Affinity** | Top 3 categories from user preference → Products in those categories | ~60 | HIGH |
| **Brand Affinity** | Top 3 brands from user preference → Products of those brands | ~40 | HIGH |
| **Recent Context** | Products in same category as last 5 viewed products | ~30 | MEDIUM |
| **Similar Products** | Products similar to last 5 viewed (same category + similar price ±30%) | ~30 | MEDIUM |
| **Popular/Trending** | Global popular products not in other sources | ~20 | LOW (diversity filler) |

**Merge Strategy:**
1. Execute each source query with LIMIT
2. UNION ALL results
3. Remove duplicates (keep highest priority source)
4. If total < 100, fill from Popular/Trending
5. Target: 100-200 unique candidate products

**NOT included in candidates:**
- "Frequently bought together" nằm ngoài phạm vi vì cần ma trận đồng mua và có độ phức tạp quá cao cho 15 tuần.
- Collaborative filtering → OUT OF SCOPE (requires user-user similarity computation)

### STAGE 2: HARD FILTER

Candidate không hợp lệ bị loại trước khi scoring. Inventory/stock không tham gia công thức và không được biểu diễn bằng điểm phạt hoặc multiplier.

| Filter | Rule | Why |
|--------|------|-----|
| Out of stock | `inventory.quantity - inventory.reserved_quantity <= 0` | Cannot sell |
| Inactive products | `product.status != 'ACTIVE'` | Not published |
| Current product | Exclude the product user is currently viewing (on PDP) | Obvious |
| Duplicate variants | One entry per product (not per variant) | Avoid repetition |
| Recently purchased | Products user purchased in last 30 days | Already owns |

### STAGE 3: WEIGHTED SCORING

**FINAL Scoring Formula:**

```
score = 0.30 × categoryMatch
      + 0.20 × brandMatch
      + 0.20 × interaction
      + 0.15 × popularity
      + 0.15 × rating

final_score = score × priceMatchMultiplier × recentContextBoost
```

Năm thành phần `categoryMatch`, `brandMatch`, `interaction`, `popularity` và `rating` đều phải được chuẩn hóa về thang `0..1` trước khi nhân trọng số.

**Score Components (FINAL):**

| Component | Formula | Range | Why |
|-----------|---------|-------|-----|
| **categoryMatch** | `user_pref.category_scores[product.category_id] / max_cat_score` | 0-1 | User's historical category interest |
| **brandMatch** | `user_pref.brand_scores[product.brand_id] / max_brand_score` | 0-1 | User's brand preference |
| **interaction** | `SUM(event_weight × time_decay) for user-product events` / normalization | 0-1 | Direct user-product interactions |
| **popularity** | `LOG10(product.total_sold + 10) / LOG10(MAX_SOLD + 10)` | 0-1 | Global popularity (log scale prevents domination) |
| **rating** | `product.avg_rating / 5.0` | 0-1 | Quality signal |

**Multipliers:**

| Multiplier | Condition | Value |
|-----------|-----------|-------|
| **priceMatchMultiplier** | Price within user's preferred range (P25-P75) | 1.2 |
| | Price slightly outside range (±30%) | 1.0 |
| | Price far outside range (>50% deviation) | 0.8 |
| **recentContextBoost** | Product's category in user's last-5-viewed categories (1 hour) | 1.3 |
| | Otherwise | 1.0 |

**Cấu hình trọng số:** Lưu trong application properties (`application.yml`) để có thể điều chỉnh mà không sửa code.

```yaml
recommendation:
  weights:
    category-affinity: 0.30
    brand-affinity: 0.20
    interaction: 0.20
    popularity: 0.15
    rating: 0.15
  price-range-bonus: 1.2
  recent-context-boost: 1.3
  candidate-size: 150
  result-size: 20
```

### STAGE 4: RE-RANKING (Diversity)

**FINAL DECISION: YES, simple diversity rules.**

```
Rules:
1. Max 5 products from the same category in Top 20
2. Max 3 products from the same brand in Top 20
3. If a category/brand exceeds limit, demote excess items
   (swap with next highest-scoring product from under-represented category)

Algorithm: Simple greedy pass
  sorted_by_score = [all scored products]
  result = []
  category_count = {}
  brand_count = {}

  for product in sorted_by_score:
    if category_count[product.category] < 5 AND brand_count[product.brand] < 3:
      result.add(product)
      category_count[product.category]++
      brand_count[product.brand]++
    if result.size == 20: break
```

**Why diversity:** Without it, a streetwear user would get Top 20 all Nike t-shirts. Diversity ensures they also see shoes, jackets, other brands they might like.

### FALLBACK MỘT TẦNG (FINAL)

```
Guest hoặc Customer cold-start chưa có dữ liệu hành vi/snapshot
    → trả danh sách product ACTIVE còn hàng từ rec:trending (TTL 15 phút)
```

Không có onboarding preference, partial personalization, best-seller hoặc new arrivals trong fallback recommendation.

---

## 18. Batch vs Near-Real-Time Processing

### Near-Real-Time (Synchronous / @Async within request)

| Signal | Processing | Latency Requirement |
|--------|-----------|-------------------|
| User views product | `INSERT user_events` synchronously | Within same request |
| User adds to cart | `INSERT user_events` synchronously | Within same request |
| User purchases | `INSERT user_events` via ApplicationEvent (after commit) | Within seconds |

**DECISION:** User event tracking is a simple INSERT — no async needed. The INSERT is fast (<5ms), does not justify RabbitMQ overhead.

### Batch Processing (@Scheduled)

| Job | Frequency | Input | Output | Idempotent? |
|-----|-----------|-------|--------|-------------|
| **Recompute User Preferences** | Every 6 hours; Admin có thể chạy ngay cho một User | `user_events` (90 days) | `user_preference_snapshots` (UPSERT hoặc xóa nếu không còn event hợp lệ) | ✅ Yes (full recompute) |
| **Update Product avg_rating** | Every 1 hour or on review submit | `reviews` aggregate | `products.avg_rating`, `products.review_count` | ✅ Yes |
| **Cleanup expired refresh tokens** | Daily at 3:00 AM | `refresh_tokens.expires_at < NOW()` | DELETE expired rows | ✅ Yes |
| **Cleanup unverified accounts** | Daily at 3:15 AM | `users.email_verified_at IS NULL` và `created_at < NOW() - 7 days` | DELETE user; auth tokens cascade | ✅ Yes |
| **Cleanup old user events** | Weekly | `user_events.created_at < NOW() - 6 months` | DELETE old events | ✅ Yes |

**Xử lý khi lỗi:** Mọi batch job đều idempotent. Job lỗi sẽ chạy lại ở lịch kế tiếp và không làm hỏng dữ liệu.

Scheduler và Admin endpoint không chứa hai bản thuật toán: cả hai gọi `PreferenceComputationService.recomputeUser(userId)`. Endpoint yêu cầu `ROLE_ADMIN`, chạy đồng bộ, xóa `rec:{userId}` sau commit và trả `RECOMPUTED` hoặc `COLD_START_NO_EVENTS`. Không cung cấp recompute-all endpoint trong phạm vi MVP.

**NOT batch:**
- ❌ Không precompute recommendation cho mọi user vì chi phí cao và phần lớn user không hoạt động.
- ❌ Frequently bought together matrix (OUT OF SCOPE)
- ❌ ML model training (OUT OF SCOPE)

---

## 19. Redis Decision

### 19.1 Use Case Analysis

#### A. Recommendation Result Cache — **MUST USE** ✅

| Aspect | Detail |
|--------|--------|
| **Problem** | Recommendation pipeline (SQL + Java scoring) takes 500ms-2s per request |
| **Cache Key** | `rec:{userId}` |
| **Value** | JSON array of product IDs (20 items) |
| **TTL** | 30 minutes |
| **Write** | After recommendation computation |
| **Invalidation** | Behavior event không xóa key; Admin recompute xóa `rec:{userId}` sau commit, các trường hợp còn lại dựa trên TTL 30 phút |
| **Cache Miss** | Compute recommendation, cache, return |
| **Redis Failure** | Compute directly from DB (slower but functional) |
| **Complexity** | Low — simple GET/SET |

#### B. Trending Products Cache — **MUST USE** ✅

| Aspect | Detail |
|--------|--------|
| **Problem** | Computing popular/trending requires aggregation queries every time |
| **Cache Key** | `rec:trending` |
| **Value** | JSON array of product summaries (20 items) |
| **TTL** | 15 minutes |
| **Write** | Sau khi query PostgreSQL khi cache miss |
| **Invalidation** | Chỉ dựa trên TTL 15 phút |
| **Cache Miss** | Query DB trực tiếp rồi cache kết quả |
| **Redis Failure** | Query DB directly |
| **Complexity** | Low |

#### C. Rate Limiting — **MUST USE** ✅

| Aspect | Detail |
|--------|--------|
| **Problem** | Brute force login, register spam |
| **Cache Key** | `ratelimit:auth:{ip}` |
| **Value** | Counter (INTEGER) |
| **TTL** | 60 seconds (sliding window) |
| **Write** | INCREMENT on each request |
| **Invalidation** | Auto-expire (TTL) |
| **Redis Failure** | Allow request (fail-open for rate limiting) |
| **Complexity** | Low |

#### D. Product Detail Cache — **MUST USE** ✅

| Aspect | Detail |
|--------|--------|
| **Problem** | Product detail page query involves JOINs (variants, images, inventory) |
| **Value** | Without cache: ~20-50ms. With cache: ~5ms. |
| **Decision** | Canonical key `product:{slug}`, TTL 10 minutes |
| **Complexity** | Medium (invalidation on product/inventory update) |

#### E. Session / Recent Behavior Context — **DO NOT USE** ❌

| Aspect | Detail |
|--------|--------|
| **Problem** | Recent viewed products for recommendation context |
| **Decision** | **NO** — Query `user_events` table with index is fast enough for demo scale |
| **Why** | Adding Redis for session = another cache pattern + failure mode. PostgreSQL indexed query < 10ms |

### 19.2 FINAL REDIS DECISION

> **YES — Redis scope chuẩn gồm 6 key patterns:**
> 1. `rec:{userId}` — recommendation result, TTL 30 phút
> 2. `rec:trending` — popular/trending fallback, TTL 15 phút
> 3. `product:{slug}` — product detail, TTL 10 phút
> 4. `coupon:active` — active coupons, TTL 10 phút
> 5. `notif:unread:{userId}` — unread count, TTL 5 phút
> 6. `ratelimit:auth:{ip}` — auth rate limit, TTL 1 phút
>
> **NOT used for:** Session context hoặc Cart; hai dữ liệu này ở PostgreSQL.

---

## 20. RabbitMQ Decision

### 20.1 Use Case Comparison

| Use Case | Synchronous | @Async/ApplicationEvent | RabbitMQ |
|----------|-------------|------------------------|----------|
| **Email notification** | ❌ Blocks response 2-5s | Loss risk if app crashes mid-send | ✅ Durable, retry, DLQ |
| **In-app notification** | ✅ Fast INSERT | ✅ Works fine | ✅ Chosen for post-commit order/payment/review events |
| **User behavior tracking** | ✅ Fast INSERT | ✅ Works fine | Overkill |
| **Recommendation cache refresh** | ✅ TTL-based + explicit Admin refresh | ✅ Works fine | Không dùng event-driven invalidation; manual recompute xóa đúng key của User |
| **Security audit logging** | ✅ Direct INSERT | ✅ Works fine | Không dùng trong scope MQ chuẩn |

### 20.2 FINAL RABBITMQ DECISION

> **YES — RabbitMQ mang các domain event sau core transaction:**
> 1. `auth.email.verification.requested` → email verification qua Brevo
> 2. `auth.password.reset.requested` và `auth.password.changed` → email bảo mật
> 3. `order.created` và `order.status.changed` → email + in-app notification
> 4. `payment.completed` do Order phát sau sync callback → Notification + Recommendation logging
> 5. `review.created` → notification cho Admin

**Why RabbitMQ over pure @Async:**
- **Durability:** Email send failure doesn't lose the message. RabbitMQ persists the message.
- **Retry with DLQ:** Failed emails retry 3 times with exponential backoff, then go to Dead Letter Queue.
- **Learning value:** Demonstrates message broker pattern for thesis defense.
- **Decoupling:** NotificationConsumer can be modified independently.

**Why NOT RabbitMQ for user behavior tracking:**
- `INSERT INTO user_events` takes <5ms
- Synchronous write is simpler and guarantees data capture
- No benefit from async here

### 20.3 RabbitMQ Topology

```
Exchange: fashionshop.events (TOPIC, durable)

Queues:
  fashionshop.email.queue
    Bindings: auth.email.verification.requested, auth.password.reset.requested,
              auth.password.changed, order.created, order.status.changed
    Consumer: EmailConsumer
    DLQ: fashionshop.dlq

  fashionshop.notification.queue
    Bindings: order.created, order.status.changed, payment.completed, review.created
    Consumer: NotificationConsumer

  fashionshop.recommendation.queue
    Bindings: payment.completed
    Consumer: RecommendationConsumer

Dead Letter Exchange: fashionshop.dlx (DIRECT)
Dead Letter Queue: fashionshop.dlq (for inspection)
```

`auth.email.verification.requested` là event email duy nhất được phép gửi khi `users.email_verified_at IS NULL`. Trước mọi email nghiệp vụ khác, consumer phải xác nhận `email_verified_at IS NOT NULL`; email không đủ điều kiện bị bỏ qua có log lý do, không gọi Brevo.

### 20.4 DB Commit + MQ Publish Failure

**Problem:** Transaction commits (order created) but RabbitMQ publish fails.

**FINAL DECISION:** Accept eventual inconsistency — **NO Transactional Outbox**.

```
Strategy:
  1. Commit DB transaction
  2. Try publish to RabbitMQ (3 retries, exponential backoff)
  3. If all retries fail:
     - Log ERROR with orderId
     - Order is still valid in DB
     - User can check order in history
     - Email just won't be sent
     - Admin can manually resend
```

**Vì sao không dùng Outbox Pattern:**
- Outbox requires: outbox table, polling scheduler, idempotent consumers
- Adds 3-4 days of implementation
- Với đồ án chấp nhận được lỗi email, độ phức tạp bổ sung không tạo đủ giá trị.
- Outbox Pattern được xếp **NICE TO HAVE** để nghiên cứu thêm.

---

## 21. Cold Start and Fallback Strategy

### FINAL Fallback Decision Tree

```plantuml
@startuml
skinparam shadowing false

start
:Recommendation Request;
if (Customer có đủ dữ liệu\nvà snapshot?) then (No - Guest hoặc cold-start)
    :Đọc rec:trending\nTTL 15 phút;
else (Yes)
    :Personalized:\nMulti-Stage Funnel;
    if (Redis available?) then (Yes)
        :Check/Store in Redis;
    else (No)
        :Compute directly from DB\n(slower, but works);
    endif
endif
:Return Top N;
stop
@enduml
```

### Specific Scenarios

| Scenario | Strategy | Details |
|----------|----------|--------|
| **A. Customer cold-start** | Trending | Dùng `rec:trending` chỉ gồm product `ACTIVE` còn hàng; không onboarding hoặc partial personalization |
| **B. Guest** | Trending | Dùng cùng `rec:trending`; không ghi `recommendation_logs` |
| **C. Redis Failure** | Đọc danh sách trending từ PostgreSQL | Giữ nguyên kết quả fallback một tầng, chỉ chậm hơn |
| **D. Personalized processing error** | Trending | Trả cùng danh sách trending thay vì tạo thêm fallback khác |

---

## 22. Recommendation Metrics and Evaluation

### 22.1 Technical Metrics

| Metric | Classification | How to Track | Target |
|--------|---------------|-------------|--------|
| Recommendation API latency (P95) | **MUST HAVE** | Spring Boot Actuator / logging | Cache hit < 100ms, miss < 2s |
| Cache hit rate | **MUST HAVE** | Redis metrics / custom counter | > 70% |
| Recommendation error rate | **MUST HAVE** | Error logging | < 1% |
| Fallback trigger rate | **SHOULD HAVE** | Custom counter cho fallback trending | Informational |

### 22.2 Quality / Business Metrics

| Metric | Classification | How to Track | Admin Dashboard? |
|--------|---------------|-------------|-----------------|
| Recommendation impressions | **SHOULD HAVE** | `recommendation_logs` với `type='IMPRESSION'` | SHOULD HAVE |
| Recommendation clicks | **SHOULD HAVE** | `recommendation_logs` với `type='CLICK'` | SHOULD HAVE |
| CTR (Click-Through Rate) | **SHOULD HAVE** | clicks / impressions | SHOULD HAVE — **điểm cộng bảo vệ đồ án** |
| Add-to-cart from recommendation | **NICE TO HAVE** | `user_events` source='recommendation' AND event_type='ADD_TO_CART' | NICE TO HAVE |
| Purchase conversion from rec | **NICE TO HAVE** | Complex tracking (rec impression → purchase) | NICE TO HAVE |
| Coverage (% products ever recommended) | **NICE TO HAVE** | Distinct product_ids in recommendation_logs | NICE TO HAVE |

### 22.3 CTR Tracking Design

```
Tracking flow độc lập, không block core recommendation và không làm input cho snapshot/scoring:
1. Customer đã đăng nhập tải recommendation section
   → POST /api/v1/recommendations/impression
     { recommendationIds: [p1, p2, ...p20], source: "homepage" }
   → INSERT INTO recommendation_logs (user_id, product_ids, source, type='IMPRESSION', created_at)

2. Customer nhấn vào một sản phẩm được gợi ý
   → POST /api/v1/recommendations/click
     { productId: p5, source: "homepage" }
   → INSERT INTO recommendation_logs (user_id, product_id, source, type='CLICK', created_at)

3. Admin Dashboard query:
   CTR = COUNT(type='CLICK') / (COUNT(type='IMPRESSION') × 20) × 100%
   Grouped by date, source

Data source: recommendation_logs table
Aggregation: on-demand query cho Admin dashboard
Time range: Last 7 days, 30 days
```

Nhánh Should Have này chỉ áp dụng cho Customer có `user_id`; Guest không ghi impression/click vào `recommendation_logs`. Snapshot sở thích chỉ được tính từ `user_events` theo lịch 6 giờ hoặc lệnh Admin recompute một User và không đọc bảng log đo lường này.

> [!TIP]
> **Admin Dashboard hiển thị CTR là một điểm cộng lớn khi bảo vệ đồ án.** Nó chứng minh recommendation system có thể đo lường được, không chỉ "gợi ý cho vui." Complexity: ~1 ngày implement (1 table, 2 API endpoints, 1 chart trong admin).

---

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
| 3 | Redis solves | Sáu use case có TTL: recommendation, trending, product detail, coupon active, unread notification và auth rate limit |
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
| 3 | Redis use cases | Broad cache vs bounded cache | **6 bounded keys with explicit TTL** | Theo scope chuẩn trong High-level Architecture | Thêm hạ tầng Redis | Session storage, Cart in Redis |
| 4 | Async processing | Sync vs @Async vs RabbitMQ | **Sync cho state transition; RabbitMQ cho side effect** | Cập nhật nghiệp vụ ngay, notification/logging tách bất đồng bộ | RabbitMQ infrastructure | Kafka, distributed choreography |
| 5 | Recommendation | Dynamic per-request vs Precomputed | **Dynamic + cached 30min** | Precompute for all users is wasteful | Stale 30 min cache | Pre-compute for all users nightly |
| 6 | Preference storage | On-demand calculation vs Snapshot table | **Snapshot table (scheduled + Admin per-user recompute)** | Avoid heavy computation on every request; deterministic demo refresh | Bình thường stale đến batch kế tiếp (6h), trừ khi Admin chạy lại User | Real-time stream processing |
| 7 | Session context | Redis vs PostgreSQL | **PostgreSQL** | Indexed query fast enough for demo | Slightly slower than Redis | Redis session management |
| 8 | Guest recommendation | Personalized vs Trending only | **`rec:trending`** | Guest tracking + login merge vẫn có, nhưng chưa tạo preference snapshot cho Guest | No full personalization for guests | Anonymous personalized scoring |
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
1. Drop: Rate limiting → Simple @RateLimiter annotation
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
| **Redis** | **YES** — scope theo 6 key patterns trong `02-high-level-architecture.md` |
| **Redis exact use cases** | `rec:{userId}` 30m, `rec:trending` 15m, `product:{slug}` 10m, `coupon:active` 10m, `notif:unread:{userId}` 5m, `ratelimit:auth:{ip}` 1m |
| **RabbitMQ** | **YES** — post-transaction email, in-app notification và domain-event side effects |
| **RabbitMQ exact use cases** | `auth.email.verification.requested`, `auth.password.reset.requested`, `auth.password.changed`, `order.created`, `order.status.changed`, `payment.completed`, `review.created`; behavior ingestion vẫn direct DB |
| **Email verification** | Link qua Brevo SMTP; token 256-bit lưu SHA-256 hash, TTL 24 giờ, resend invalidates old token, cleanup unverified user sau 7 ngày |
| **Recommendation strategy** | Rule-Based + Weighted Multi-Factor Scoring + Content-Based Signals |
| **Candidate generation** | Multi-source funnel: Category Affinity (60) + Brand Affinity (40) + Recent Context (30) + Similar Products (30) + Popular Filler (20) = ~150 candidates |
| **Ranking signals** | `score = 0.30 × categoryMatch + 0.20 × brandMatch + 0.20 × interaction + 0.15 × popularity + 0.15 × rating`; `final_score = score × priceMatchMultiplier × recentContextBoost`; năm signal chuẩn hóa `0..1` |
| **Batch jobs** | Recommendation tự recompute mỗi 6 giờ từ `user_events`; Admin có endpoint đồng bộ chạy cùng computation service cho một User khi demo/vận hành |
| **Session context** | PostgreSQL query on indexed `user_events` table. No Redis for session. |
| **Guest personalization** | Không có personalized scoring; anonymous `session_id` chỉ merge sau password login đã verify hoặc Google login thành công; Guest nhận `rec:trending` TTL 15 phút. |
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

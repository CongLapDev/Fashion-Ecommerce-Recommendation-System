# FINAL SYSTEM DESIGN ANALYSIS
## Personalized Fashion E-Commerce Web Platform with Product Recommendation System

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
- Multi-Stage Recommendation Funnel (Candidate Generation → Weighted Ranking → Filtering → Re-ranking → Serving)
- Inventory Concurrency Control (Pessimistic Locking)
- Asynchronous Processing (RabbitMQ cho notification)
- Caching Strategy (Redis cho recommendation results + product catalog)
- Security Architecture (JWT + RBAC + Rate Limiting)
- ZaloPay Sandbox Integration (thanh toán trực tuyến — Query Order polling, không cần public URL)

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
- [ ] Payment: COD + ZaloPay Sandbox (Query Order API polling, không cần callback URL)
- [ ] User Behavior Tracking (VIEW_PRODUCT, ADD_TO_CART, ADD_TO_WISHLIST, PURCHASE, REVIEW)
- [ ] User Preference Profile (batch computation)
- [ ] Recommendation Algorithm (Weighted Multi-Factor Scoring)
- [ ] Multi-Stage Recommendation Funnel
- [ ] Cold Start + Fallback Strategy
- [ ] Redis Cache (Recommendation results, Popular/Trending products)
- [ ] RabbitMQ (Order events → Email notification)
- [ ] Input validation + Global Exception Handling
- [ ] Docker + Docker Compose deployment
- [ ] React + TypeScript Frontend (đủ flow)

### SHOULD HAVE (Cố gắng có — Tuần 10-13)
- [ ] Review system (rating + content)
- [ ] Promotion/Coupon cơ bản
- [ ] Onboarding preference selection (new user chọn style)
- [ ] Admin Dashboard (CRUD + basic statistics)
- [ ] Rate Limiting (login/register endpoints)
- [ ] Email notification (order confirmation, password change)
- [ ] Product detail caching (Redis)
- [ ] Recommendation metrics tracking (impressions, clicks, CTR)
- [ ] OpenAPI / Swagger UI documentation
- [ ] Spring Boot Actuator (health checks)

### NICE TO HAVE (Nếu còn thời gian — Tuần 13-15)
- [ ] Admin Dashboard hiển thị CTR recommendation
- [ ] Transactional Outbox Pattern
- [ ] Dead Letter Queue advanced retry
- [ ] Testcontainers cho integration tests
- [ ] Session-based recommendation cho Guest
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
- OAuth2 / Social Login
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
| 7 | **ZaloPay Sandbox** cho payment | Dùng Query Order API polling thay callback — không cần public URL |
| 8 | **Đồ án, không production** | Latency target realistic, không cần 99.99% uptime |

---

## 4. Actors and System Boundaries

### Actors

| Actor | Mô tả | Authentication |
|-------|-------|---------------|
| **Guest** | Người dùng chưa đăng nhập | Không có |
| **Customer** | Người dùng đã đăng nhập (ROLE_CUSTOMER) | JWT |
| **Admin** | Quản trị viên (ROLE_ADMIN) | JWT |
| **ZaloPay** | External payment gateway | Query Order API + MAC checksum verification |
| **SMTP Server** | Gửi email thông báo | System-to-system |

### System Boundaries

```mermaid
graph TB
    subgraph EXTERNAL["External Systems"]
        ZALOPAY["ZaloPay Sandbox"]
        SMTP["SMTP Email Service"]
        CLOUDINARY["Cloudinary / MinIO<br/>File Storage"]
    end

    subgraph SYSTEM["Fashion E-Commerce Platform"]
        BACKEND["Spring Boot Backend<br/>Modular Monolith"]
        FRONTEND["React SPA<br/>TypeScript + Vite"]
        PG[("PostgreSQL")]
        REDIS[("Redis")]
        MQ["RabbitMQ"]
    end

    GUEST["👤 Guest"] --> FRONTEND
    CUSTOMER["👤 Customer"] --> FRONTEND
    ADMIN["👤 Admin"] --> FRONTEND
    FRONTEND <-->|REST API| BACKEND

    BACKEND --> PG
    BACKEND --> REDIS
    BACKEND --> MQ
    BACKEND <-->|"Payment API"| ZALOPAY
    MQ --> SMTP
    BACKEND --> CLOUDINARY
```

---

## 5. Functional Requirements

### 5.1 Customer Functional Requirements

| # | Feature Group | Requirements |
|---|--------------|-------------|
| F1 | **Auth** | Đăng ký, đăng nhập, đăng xuất, đổi mật khẩu, quên mật khẩu (email reset) |
| F2 | **Profile** | Xem/sửa thông tin cá nhân, quản lý địa chỉ giao hàng (CRUD, set default) |
| F3 | **Catalog Browse** | Xem danh sách sản phẩm theo category, filter (category, brand, price range, gender, style), sort (price, newest, popularity, rating), phân trang |
| F4 | **Search** | Tìm kiếm sản phẩm theo keyword (PostgreSQL ILIKE/tsvector), filter results |
| F5 | **Product Detail** | Xem chi tiết sản phẩm, chọn variant (size/color), xem hình ảnh, xem reviews, xem "Similar Products", xem "Gợi ý cho bạn" |
| F6 | **Cart** | Thêm/sửa/xóa sản phẩm variant, xem tổng giá, kiểm tra stock khi thao tác |
| F7 | **Wishlist** | Thêm/xóa sản phẩm yêu thích, chuyển từ wishlist → cart |
| F8 | **Checkout** | Chọn địa chỉ, chọn payment method (COD/ZaloPay), áp coupon, xác nhận đơn hàng |
| F9 | **Payment** | COD: tạo order trực tiếp. ZaloPay: redirect → pay → Query Order API polling → confirm |
| F10 | **Order** | Xem lịch sử đơn hàng, xem chi tiết đơn, hủy đơn (PENDING/CONFIRMED) |
| F11 | **Review** | Đánh giá sản phẩm đã mua (rating 1-5 + text), 1 review/product/user |
| F12 | **Recommendation** | Trang chủ: personalized recommendations. Product detail: similar products. Các section: popular, trending, new arrivals |
| F13 | **Notification** | Nhận thông báo trong app (DB-based) về order status changes |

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
| G3 | View popular/trending | Không personalized, chỉ global popularity |
| G4 | Register/Login | Chuyển thành Customer |

**FINAL DECISION — Guest Personalization: NO.**
- Không session-based recommendation cho guest
- Không anonymous behavior tracking
- Guest chỉ thấy Popular / Trending / New Arrivals
- Lý do: Complexity quá cao cho scope 15 tuần (cần anonymous_id tracking, identity merge khi login)

---

## 6. Non-Functional Requirements

### CORRECTNESS-CRITICAL (Phải đúng 100%)

| Area | Requirement | Target |
|------|------------|--------|
| **Inventory** | Không bán vượt stock (no oversell) | 0 oversell transactions |
| **Checkout** | Price consistency (price tại checkout = price hiển thị) | Price revalidation trong transaction |
| **Order** | Order data immutable sau khi tạo (snapshot) | Product/price snapshot tại order time |
| **Payment** | ZaloPay MAC checksum verification, idempotent Query Order handling | Verify mọi response, check duplicate |
| **Auth** | Password không lưu plaintext, JWT signature valid | BCrypt + HMAC-SHA256 |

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

```mermaid
graph LR
    subgraph DISCOVERY["Discovery Flow (Read-heavy)"]
        A["Browse / Search"] --> B["View Product"]
        B --> C["View Similar Products"]
        B --> D["View Recommendations"]
    end

    subgraph ENGAGEMENT["Engagement Flow"]
        B --> E["Add to Cart"]
        B --> F["Add to Wishlist"]
        F --> E
    end

    subgraph TRANSACTION["Transaction Flow (Write-heavy, ACID)"]
        E --> G["Checkout"]
        G --> H{"Payment Method?"}
        H -->|COD| I["Create Order"]
        H -->|ZaloPay| J["ZaloPay Redirect"]
        J --> K["Payment Success"]
        K --> I
        I --> L["Order Created"]
    end

    subgraph POST_ORDER["Post-Order"]
        L --> M["Email Notification"]
        L --> N["Track Order"]
        N --> O["Receive & Review"]
        O --> P["Behavior → Preference Update"]
        P --> D
    end
```

**Key Insight:** Discovery flow là read-heavy, tolerant với stale data → **cacheable**. Transaction flow là write-heavy, ACID-critical → **strong consistency**.

---

## 8. Final High-Level Architecture

```mermaid
graph TB
    subgraph CLIENT["Client Layer"]
        BROWSER["React SPA<br/>TypeScript + Vite"]
    end

    subgraph EXTERNAL["External Services"]
        CLOUDINARY["Cloudinary<br/>Image Storage"]
        SMTP["SMTP<br/>Email Service"]
        ZALOPAY["ZaloPay Sandbox<br/>Payment Gateway"]
    end

    subgraph BACKEND["Spring Boot 3.x — Modular Monolith"]
        direction TB
        SECURITY["Security Layer<br/>JWT Filter · CORS · Rate Limiting"]

        subgraph MODULES["Domain Modules"]
            AUTH["auth"]
            USER["user"]
            CATALOG["catalog"]
            INVENTORY["inventory"]
            CART["cart"]
            WISHLIST["wishlist"]
            ORDER["order"]
            PAYMENT["payment"]
            REVIEW["review"]
            RECOMMENDATION["recommendation"]
            NOTIFICATION["notification"]
        end

        subgraph SHARED["Shared Infrastructure"]
            EVENTS["Spring Application Events"]
            EXCEPTION["Global Exception Handler"]
            SCHEDULER["@Scheduled Jobs"]
        end
    end

    subgraph DATA["Data Layer"]
        PG[("PostgreSQL<br/>System of Record")]
        REDIS[("Redis<br/>Cache + Rate Limit")]
        MQ["RabbitMQ<br/>Async Notification"]
    end

    BROWSER <-->|"HTTPS REST API"| SECURITY
    SECURITY --> MODULES
    MODULES --> PG
    RECOMMENDATION --> REDIS
    CATALOG --> REDIS
    CATALOG --> CLOUDINARY
    ORDER --> EVENTS
    EVENTS --> MQ
    MQ --> NOTIFICATION
    NOTIFICATION --> SMTP
    PAYMENT <-->|"ZaloPay API"| ZALOPAY
    SECURITY --> REDIS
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
| `auth` | Login, Register, JWT, Refresh Token, Password Reset | `refresh_tokens`, `password_reset_tokens` | `user` (read User) |
| `user` | Profile, Address, Role management | `users`, `roles`, `user_roles`, `addresses` | — |
| `catalog` | Product, Category, Brand, Tag, Image management | `categories`, `brands`, `products`, `product_variants`, `product_images`, `tags`, `product_tags` | — |
| `inventory` | Stock tracking, Reserve/Release | `inventory` | — |
| `cart` | Cart management (add/update/remove items) | `carts`, `cart_items` | `catalog` (read price, variant info) |
| `wishlist` | Wishlist management | `wishlist_items` | `catalog` (read product info) |
| `order` | Checkout, Order lifecycle, Order history | `orders`, `order_items`, `order_status_history` | `catalog` (snapshot), `inventory` (lock+reserve), `cart` (read+clear) |
| `payment` | ZaloPay integration, COD handling, Payment status | `payment_transactions` | `order` (update payment status) |
| `review` | Product reviews, Rating aggregation | `reviews` | `catalog` (update avg_rating) |
| `recommendation` | Behavior tracking, Preference computation, Scoring engine | `user_events`, `user_preference_snapshots`, `recommendation_logs` | `catalog` (read products), `user` (read preferences) |
| `notification` | Email sending, In-app notifications | `notifications` | — (event-driven consumer) |
| `coupon` | Coupon/Promotion management | `coupons` | — |

### 10.2 Module Dependency Diagram

```mermaid
graph TD
    AUTH["auth"] --> USER["user"]
    CART["cart"] --> CATALOG["catalog"]
    WISHLIST["wishlist"] --> CATALOG
    ORDER["order"] --> CATALOG
    ORDER --> INVENTORY["inventory"]
    ORDER --> CART
    ORDER --> COUPON["coupon"]
    PAYMENT["payment"] --> ORDER
    REVIEW["review"] --> CATALOG
    REC["recommendation"] --> CATALOG
    REC --> USER

    ORDER -.->|"ApplicationEvent"| NOTIFICATION["notification"]
    ORDER -.->|"ApplicationEvent"| REC
    AUTH -.->|"ApplicationEvent"| NOTIFICATION

    style AUTH fill:#e1f5fe
    style USER fill:#e1f5fe
    style CATALOG fill:#fff3e0
    style INVENTORY fill:#fff3e0
    style CART fill:#e8f5e9
    style WISHLIST fill:#e8f5e9
    style ORDER fill:#fce4ec
    style PAYMENT fill:#fce4ec
    style REVIEW fill:#f3e5f5
    style REC fill:#f3e5f5
    style NOTIFICATION fill:#eceff1
    style COUPON fill:#eceff1
```

**Dependency Rules:**
- Solid arrows (→) = direct Java method call (same process, no network)
- Dashed arrows (-.->||) = Spring ApplicationEvent (loose coupling)
- No circular dependencies
- `notification` is purely event-driven, depends on nothing
- `recommendation` reads from `catalog` and `user`, but NEVER from `order` directly — receives order data via events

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
| **Cart** | CartItem[] | User's cart is one unit |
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
| **Event/Analytics** | UserEvent, RecommendationLog | Append-only, high growth |
| **Computed/Cache** | UserPreferenceSnapshot, products.avg_rating, products.total_sold | Derived from other data, periodically refreshed |
| **History/Audit** | OrderStatusHistory, SecurityAuditLog | Append-only for audit trail |

---

## 12. Critical Business Flows

### 12.1 Checkout Flow (Sequence Diagram)

```mermaid
sequenceDiagram
    participant C as Customer
    participant API as OrderController
    participant SVC as CheckoutService
    participant INV as InventoryService
    participant PAY as PaymentService
    participant DB as PostgreSQL
    participant MQ as RabbitMQ
    participant CACHE as Redis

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

    par Async after commit
        SVC-->>MQ: Publish order.created message
        SVC-->>CACHE: Invalidate rec:user:{userId}
    end

    alt COD
        SVC-->>API: OrderResponse (status: PENDING)
        API-->>C: 201 Created {orderId, orderNumber}
    else ZaloPay
        SVC-->>API: {orderId, zaloPayUrl}
        API-->>C: 200 OK → Frontend redirects to ZaloPay
    end
```

### 12.2 ZaloPay Payment Flow (Query Order API — Không cần Public URL)

```mermaid
sequenceDiagram
    participant C as Customer Browser
    participant FE as React Frontend
    participant BE as Spring Boot
    participant ZP as ZaloPay Sandbox
    participant POLL as @Scheduled Polling

    C->>FE: Click "Thanh toán ZaloPay"
    FE->>BE: POST /api/v1/payments/zalopay/create-order
    BE->>BE: Generate app_trans_id, build params, HmacSHA256 MAC
    BE->>ZP: POST /v2/create (server-to-server)
    ZP-->>BE: {return_code: 1, order_url: "https://..."}
    BE-->>FE: {paymentUrl, appTransId}
    FE->>C: Redirect to ZaloPay payment page

    C->>ZP: Complete payment on ZaloPay page
    ZP->>C: Redirect to redirect_url (frontend)

    C->>FE: /payment/result?appTransId=...
    FE->>BE: GET /api/v1/payments/zalopay/status?appTransId=...
    BE->>ZP: POST /v2/query (Query Order API)
    ZP-->>BE: {return_code: 1, is_processing: false}
    BE->>BE: Verify MAC, update order.payment_status = PAID
    BE-->>FE: Payment result (success/pending/failed)

    Note over POLL,ZP: Backup: @Scheduled polling (mỗi 30s, max 15 phút)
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
```

> [!TIP]
> **ZaloPay Query Order API:** Không cần public URL / ngrok / cloudflared. Backend chủ động gọi ZaloPay API `/v2/query` để kiểm tra trạng thái thanh toán. Có 2 cơ chế:
> 1. **On-demand:** Frontend gọi `/api/v1/payments/zalopay/status` khi user quay lại từ ZaloPay redirect.
> 2. **Polling backup:** `@Scheduled(fixedRate = 30000)` tự động query các đơn hàng PENDING trong 15 phút đầu. Đơn hàng > 15 phút chưa thanh toán → tự động FAILED + release inventory.

### 12.3 Recommendation Request Flow

```mermaid
sequenceDiagram
    participant C as Customer
    participant API as RecommendationController
    participant SVC as RecommendationService
    participant REDIS as Redis
    participant ENGINE as ScoringEngine
    participant DB as PostgreSQL

    C->>API: GET /api/v1/recommendations?limit=20
    API->>SVC: getRecommendations(userId, limit)

    SVC->>REDIS: GET rec:user:{userId}
    alt Cache HIT
        REDIS-->>SVC: List<ProductId>
        SVC->>DB: SELECT products WHERE id IN (cached_ids)
        SVC-->>API: List<ProductSummary>
        API-->>C: 200 OK (< 100ms)
    else Cache MISS
        SVC->>DB: Load UserPreferenceSnapshot
        SVC->>DB: Count user_events

        alt eventCount < 10 (Cold Start)
            SVC->>ENGINE: getFallbackRecommendations()
            ENGINE->>DB: Popular + Trending query
        else eventCount >= 10 (Full Personalized)
            SVC->>ENGINE: generateCandidates(userId, pref)
            ENGINE->>DB: Stage 1: Candidate Generation SQL (~150 products)
            ENGINE->>ENGINE: Stage 2: Weighted Scoring (in Java)
            ENGINE->>ENGINE: Stage 3: Filtering (out of stock, duplicates)
            ENGINE->>ENGINE: Stage 4: Re-ranking (diversity rules)
            ENGINE-->>SVC: Top N products
        end

        SVC->>REDIS: SET rec:user:{userId} TTL=30min
        SVC-->>API: List<ProductSummary>
        API-->>C: 200 OK (< 2s)
    end
```

### 12.4 Async Notification Flow (RabbitMQ)

```mermaid
sequenceDiagram
    participant SVC as OrderService
    participant EVT as Spring ApplicationEvent
    participant PUB as RabbitMQ Producer
    participant MQ as RabbitMQ
    participant EMAIL as EmailConsumer
    participant NOTIF as NotificationConsumer
    participant DB as PostgreSQL
    participant SMTP as SMTP Server

    SVC->>EVT: publish(OrderCreatedEvent)

    par Event Listeners
        EVT->>PUB: handleOrderCreated()
        PUB->>MQ: Publish to fashionshop.events (routing: order.created)
    and
        EVT->>NOTIF: saveInAppNotification()
        NOTIF->>DB: INSERT INTO notifications
    end

    MQ->>EMAIL: Consume from fashionshop.email.queue
    EMAIL->>SMTP: Send order confirmation email
    alt Email fails
        EMAIL->>EMAIL: Retry (3 attempts, exponential backoff)
        alt Still fails
            EMAIL->>MQ: Message → Dead Letter Queue
        end
    end
```

---

## 13. Transaction, Consistency and Concurrency Strategy

### 13.1 Transaction Boundaries

| Operation | Isolation Level | Scope | Why |
|-----------|----------------|-------|-----|
| **Checkout** | REPEATABLE_READ | Cart read → Inventory lock → Order create → Cart clear | Prevent phantom reads during checkout |
| **Cancel Order** | READ_COMMITTED (default) | Order status update → Inventory release | Simple update, default sufficient |
| **Admin update stock** | READ_COMMITTED | Inventory update | Single row update |
| **Batch preference compute** | READ_COMMITTED | Read events → Write preference | Idempotent, no conflicts |
| **Product CRUD** | READ_COMMITTED | Product + variants + images | Admin-only, no concurrent conflict expected |

### 13.2 Concurrency Control Points

| Scenario | Strategy | Implementation |
|----------|----------|---------------|
| 2 users checkout same low-stock item | Pessimistic Lock (SELECT FOR UPDATE) | Lock inventory row, first commit wins, second gets 409 |
| Admin updates product while user browsing | No lock needed | User reads stale cache → refreshes |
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
| Explainability | ✅ Clear for thesis | ⚠️ Moderate | ⚠️ Less visible |
| Low traffic fit | ✅ Perfect | Overkill | Good for high traffic |

**FINAL DECISION: Pessimistic Locking.** Backup: `version` field kept for future optimistic locking learning demo.

---

## 15. Order State Machine

```mermaid
stateDiagram-v2
    [*] --> PENDING: Customer places order

    PENDING --> CONFIRMED: Admin confirms<br/>or auto-confirm after payment
    PENDING --> CANCELLED: Customer cancels<br/>or payment timeout

    CONFIRMED --> PROCESSING: Admin starts processing
    CONFIRMED --> CANCELLED: Customer/Admin cancels

    PROCESSING --> SHIPPED: Admin ships order
    SHIPPED --> DELIVERED: Admin marks delivered

    DELIVERED --> COMPLETED: Auto-complete after 7 days<br/>or customer confirms

    CANCELLED --> [*]
    COMPLETED --> [*]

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
| DELIVERED | COMPLETED | Auto (7d) / Customer confirm | **Inventory deduct** (real stock out), UserEvent(PURCHASE) |

### Payment Status (Parallel State)

| Payment Status | Meaning |
|---------------|---------|
| PENDING | Chờ thanh toán (COD chờ giao, ZaloPay chờ thanh toán) |
| PAID | ZaloPay Query Order xác nhận thành công / COD thu tiền khi deliver |
| FAILED | ZaloPay thanh toán thất bại / timeout 15 phút |
| REFUNDED | Admin hoàn tiền (manual) |

---

## 16. Recommendation System Architecture

### 16.1 Overall Data Flow

```mermaid
graph LR
    subgraph INPUT["User Signals"]
        VIEW["VIEW_PRODUCT"]
        CART["ADD_TO_CART"]
        WISH["ADD_TO_WISHLIST"]
        BUY["PURCHASE"]
        RATE["REVIEW"]
    end

    subgraph STORAGE["Data Storage"]
        EVENTS[("user_events<br/>(raw events)")]
        PREFS[("user_preference_snapshots<br/>(computed profile)")]
    end

    subgraph PIPELINE["Recommendation Pipeline"]
        CANDIDATE["Stage 1: Candidate Generation<br/>~100-200 products"]
        SCORING["Stage 2: Weighted Scoring<br/>Multi-Factor Formula"]
        FILTER["Stage 3: Filtering<br/>Stock, Duplicates, Already Purchased"]
        RERANK["Stage 4: Re-Ranking<br/>Category Diversity"]
    end

    subgraph OUTPUT["Serving"]
        CACHE[("Redis Cache<br/>TTL=30min")]
        API["REST API Response<br/>Top N Products"]
    end

    INPUT --> EVENTS
    EVENTS -->|"@Scheduled batch"| PREFS
    PREFS --> CANDIDATE
    EVENTS -->|"recent events"| CANDIDATE
    CANDIDATE --> SCORING
    SCORING --> FILTER
    FILTER --> RERANK
    RERANK --> CACHE
    CACHE --> API
    RERANK -->|"cache miss"| API

    subgraph FALLBACK["Fallback Chain"]
        F1["Popular Products"]
        F2["Trending (7d)"]
        F3["New Arrivals"]
    end

    CANDIDATE -.->|"insufficient data"| FALLBACK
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

**DO NOT COLLECT:** VIEW_CATEGORY (too broad), REMOVE_FROM_CART (negative signal adds complexity without proportional value for demo scope).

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

**Recomputation:** `@Scheduled` batch job, every 6 hours or triggered when new events > 5 since last computation.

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

**FINAL DECISION — Session Context: PostgreSQL only, NO Redis.**

| Signal | Storage | How Used |
|--------|---------|----------|
| Recently viewed products (last 20) | `user_events` table (query `WHERE event_type='VIEW_PRODUCT' ORDER BY created_at DESC LIMIT 20`) | Boost similar products in candidate generation |
| Recent categories browsed | Derived from recent VIEW_PRODUCT events | Boost category in scoring |

**Why NOT Redis for session context:**
- PostgreSQL query on indexed `user_events` table is fast enough for demo scale (~50K events)
- Adding Redis for session context = another cache key pattern, invalidation logic, failure mode
- Complexity cost > benefit at this scale
- `idx_user_events_user_type_date (user_id, event_type, created_at DESC)` index handles this efficiently

**How recent intent overrides long-term preference:**
```
Scoring Formula includes RECENT_BOOST:

If product.category_id is in user's last-5-viewed-categories (within 1 hour):
    recent_category_boost = 1.3  (30% boost)
Else:
    recent_category_boost = 1.0  (no boost)

FinalScore = BaseScore × recent_category_boost

Example:
  User normally buys streetwear (long-term: streetwear score = 9.0)
  User currently browsing winter jackets (recent: 5 views in last hour)
  → Winter jacket products get 1.3× boost
  → Can temporarily outrank streetwear items in Top N
```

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
- "Frequently bought together" → OUT OF SCOPE (requires co-purchase matrix, complexity too high for 15 weeks)
- Collaborative filtering → OUT OF SCOPE (requires user-user similarity computation)

### STAGE 2: WEIGHTED RANKING

**FINAL Scoring Formula:**

```
FinalScore(user, product) =
    w1 × CategoryAffinityScore    (0.30)
  + w2 × BrandAffinityScore       (0.20)
  + w3 × InteractionScore         (0.20)
  + w4 × PopularityScore          (0.15)
  + w5 × RatingScore              (0.15)
  × PriceRangeMultiplier          (0.8 ~ 1.2)
  × RecentContextBoost            (1.0 ~ 1.3)
```

**Score Components (FINAL):**

| Component | Formula | Range | Why |
|-----------|---------|-------|-----|
| **CategoryAffinityScore** | `user_pref.category_scores[product.category_id] / max_cat_score` | 0-1 | User's historical category interest |
| **BrandAffinityScore** | `user_pref.brand_scores[product.brand_id] / max_brand_score` | 0-1 | User's brand preference |
| **InteractionScore** | `SUM(event_weight × time_decay) for user-product events` / normalization | 0-1 | Direct user-product interactions |
| **PopularityScore** | `LOG10(product.total_sold + 10) / LOG10(MAX_SOLD + 10)` | 0-1 | Global popularity (log scale prevents domination) |
| **RatingScore** | `product.avg_rating / 5.0` | 0-1 | Quality signal |

**Multipliers:**

| Multiplier | Condition | Value |
|-----------|-----------|-------|
| **PriceRangeMultiplier** | Price within user's preferred range (P25-P75) | 1.2 |
| | Price slightly outside range (±30%) | 1.0 |
| | Price far outside range (>50% deviation) | 0.8 |
| **RecentContextBoost** | Product's category in user's last-5-viewed categories (1 hour) | 1.3 |
| | Otherwise | 1.0 |

**Weight Configuration:** Stored as application properties (`application.yml`), adjustable without code change.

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

### STAGE 3: FILTERING

**Hard Filters (exclude from results):**

| Filter | Rule | Why |
|--------|------|-----|
| Out of stock | `inventory.quantity - inventory.reserved_quantity <= 0` | Cannot sell |
| Inactive products | `product.status != 'ACTIVE'` | Not published |
| Current product | Exclude the product user is currently viewing (on PDP) | Obvious |
| Duplicate variants | One entry per product (not per variant) | Avoid repetition |
| Recently purchased | Products user purchased in last 30 days | Already owns |

**NOT filtered:**
- Products user has viewed many times → Still show (user might want to buy)
- Products user removed from cart → Still show (might reconsider)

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

### STAGE 5: FALLBACK HIERARCHY (FINAL)

```
1. Full Personalized (eventCount >= 10, preference exists)
   ↓ insufficient data
2. Partial Personalized (eventCount 1-9)
   → 50% category-based from preference + 50% Popular
   ↓ no preference at all
3. Onboarding Preference (user selected styles at registration)
   → Filter by selected categories/styles + Popular
   ↓ no onboarding data
4. Trending Products (top sold in last 7 days)
   ↓ no trending data
5. Popular Products (top total_sold overall)
   ↓ fallback of fallbacks
6. Newest Active Products (created_at DESC)
```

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
| **Recompute User Preferences** | Every 6 hours | `user_events` (90 days) | `user_preference_snapshots` (UPSERT) | ✅ Yes (full recompute) |
| **Update Popular Products** | Every 1 hour | `products.total_sold` | Redis `popular:products` | ✅ Yes |
| **Update Trending Products** | Every 2 hours | `order_items` (7 days) + `products` | Redis `trending:products` | ✅ Yes |
| **Update Product avg_rating** | Every 1 hour or on review submit | `reviews` aggregate | `products.avg_rating`, `products.review_count` | ✅ Yes |
| **Cleanup expired refresh tokens** | Daily at 3:00 AM | `refresh_tokens.expires_at < NOW()` | DELETE expired rows | ✅ Yes |
| **Cleanup old user events** | Weekly | `user_events.created_at < NOW() - 6 months` | DELETE old events | ✅ Yes |

**Failure behavior:** All batch jobs are idempotent. If a job fails, it simply re-runs at next scheduled time. No data corruption.

**NOT batch:**
- ❌ Precompute recommendations for all users (too expensive, most users inactive)
- ❌ Frequently bought together matrix (OUT OF SCOPE)
- ❌ ML model training (OUT OF SCOPE)

---

## 19. Redis Decision

### 19.1 Use Case Analysis

#### A. Recommendation Result Cache — **MUST USE** ✅

| Aspect | Detail |
|--------|--------|
| **Problem** | Recommendation pipeline (SQL + Java scoring) takes 500ms-2s per request |
| **Cache Key** | `rec:user:{userId}` |
| **Value** | JSON array of product IDs (20 items) |
| **TTL** | 30 minutes |
| **Write** | After recommendation computation |
| **Invalidation** | On new user event (VIEW_PRODUCT, ADD_TO_CART, PURCHASE) — delete key |
| **Cache Miss** | Compute recommendation, cache, return |
| **Redis Failure** | Compute directly from DB (slower but functional) |
| **Complexity** | Low — simple GET/SET |

#### B. Popular / Trending Products Cache — **MUST USE** ✅

| Aspect | Detail |
|--------|--------|
| **Problem** | Computing popular/trending requires aggregation queries every time |
| **Cache Key** | `popular:products`, `trending:products` |
| **Value** | JSON array of product summaries (20 items) |
| **TTL** | 1-2 hours |
| **Write** | By @Scheduled batch job |
| **Invalidation** | Overwritten by next batch run |
| **Cache Miss** | Query DB directly |
| **Redis Failure** | Query DB directly |
| **Complexity** | Low |

#### C. Rate Limiting — **MUST USE** ✅

| Aspect | Detail |
|--------|--------|
| **Problem** | Brute force login, register spam |
| **Cache Key** | `ratelimit:{ip}:{endpoint}` |
| **Value** | Counter (INTEGER) |
| **TTL** | 60 seconds (sliding window) |
| **Write** | INCREMENT on each request |
| **Invalidation** | Auto-expire (TTL) |
| **Redis Failure** | Allow request (fail-open for rate limiting) |
| **Complexity** | Low |

#### D. Product Detail Cache — **OPTIONAL** ⚠️

| Aspect | Detail |
|--------|--------|
| **Problem** | Product detail page query involves JOINs (variants, images, inventory) |
| **Value** | Without cache: ~20-50ms. With cache: ~5ms. |
| **Decision** | **SHOULD HAVE** — Add in week 10+ if time allows |
| **Complexity** | Medium (invalidation on product/inventory update) |

#### E. Session / Recent Behavior Context — **DO NOT USE** ❌

| Aspect | Detail |
|--------|--------|
| **Problem** | Recent viewed products for recommendation context |
| **Decision** | **NO** — Query `user_events` table with index is fast enough for demo scale |
| **Why** | Adding Redis for session = another cache pattern + failure mode. PostgreSQL indexed query < 10ms |

### 19.2 FINAL REDIS DECISION

> **YES — Include Redis with 3 use cases:**
> 1. Recommendation Result Cache (primary value)
> 2. Popular/Trending Products Cache
> 3. Rate Limiting

> **NOT used for:** Session context, Product detail (SHOULD HAVE), Cart (stored in PostgreSQL).

---

## 20. RabbitMQ Decision

### 20.1 Use Case Comparison

| Use Case | Synchronous | @Async/ApplicationEvent | RabbitMQ |
|----------|-------------|------------------------|----------|
| **Email notification** | ❌ Blocks response 2-5s | ⚠️ Lost if app crashes mid-send | ✅ Durable, retry, DLQ |
| **In-app notification** | ✅ Fast INSERT | ✅ Works fine | Overkill |
| **User behavior tracking** | ✅ Fast INSERT | ✅ Works fine | Overkill |
| **Recommendation cache invalidation** | ✅ Fast Redis DELETE | ✅ Works fine | Overkill |
| **Security audit logging** | ✅ Fast INSERT | ✅ Works fine | ⚠️ Optional for durability |

### 20.2 FINAL RABBITMQ DECISION

> **YES — Include RabbitMQ for 2 use cases:**
> 1. **Email notifications** (ORDER_CREATED, ORDER_STATUS_CHANGED, PASSWORD_CHANGED)
> 2. **Security audit events** (LOGIN_FAILED repeated, PASSWORD_CHANGED)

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
    Bindings: order.created, order.status.changed, user.password.changed
    Consumer: EmailConsumer
    DLQ: fashionshop.dlq

  fashionshop.audit.queue
    Bindings: security.#
    Consumer: AuditConsumer

Dead Letter Exchange: fashionshop.dlx (DIRECT)
Dead Letter Queue: fashionshop.dlq (for inspection)
```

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

**Why not Outbox Pattern:**
- Outbox requires: outbox table, polling scheduler, idempotent consumers
- Adds 3-4 days of implementation
- For a thesis project where email failure is acceptable → not worth the complexity
- Marked as **NICE TO HAVE** for learning value

---

## 21. Cold Start and Fallback Strategy

### FINAL Fallback Decision Tree

```mermaid
graph TD
    START["Recommendation Request"] --> CHECK_AUTH{"User authenticated?"}

    CHECK_AUTH -->|No - Guest| GUEST["Guest Fallback:<br/>1. Trending (7d)<br/>2. Popular (all-time)<br/>3. Newest Active"]

    CHECK_AUTH -->|Yes| CHECK_EVENTS{"Event count?"}

    CHECK_EVENTS -->|"0 events"| CHECK_ONBOARD{"Has onboarding<br/>preferences?"}
    CHECK_ONBOARD -->|Yes| ONBOARD["Onboarding-Based:<br/>Filter by selected styles/categories<br/>+ Popular in those categories"]
    CHECK_ONBOARD -->|No| NEW_USER["New User Fallback:<br/>1. Popular (all-time)<br/>2. Trending (7d)<br/>3. Newest Active"]

    CHECK_EVENTS -->|"1-9 events"| PARTIAL["Partial Personalized:<br/>50% Category-based<br/>(from few events)<br/>+ 50% Popular"]

    CHECK_EVENTS -->|"≥10 events"| CHECK_PREF{"Preference<br/>snapshot exists?"}
    CHECK_PREF -->|No| COMPUTE["Compute preference on-demand<br/>→ Full Personalized"]
    CHECK_PREF -->|Yes| FULL["Full Personalized:<br/>Multi-Stage Funnel"]

    FULL --> CHECK_REDIS{"Redis available?"}
    CHECK_REDIS -->|Yes| CACHE["Check/Store in Redis"]
    CHECK_REDIS -->|No| DIRECT["Compute directly from DB<br/>(slower, but works)"]

    CACHE --> RESULT["Return Top N"]
    DIRECT --> RESULT
    GUEST --> RESULT
    ONBOARD --> RESULT
    NEW_USER --> RESULT
    PARTIAL --> RESULT
    COMPUTE --> RESULT
```

### Specific Scenarios

| Scenario | Strategy | Details |
|----------|----------|--------|
| **A. New User** | Onboarding → Popular | Registration screen: select 2-3 preferred styles. If skipped: Popular/Trending |
| **B. Guest User** | Popular + Trending + Newest | No personalization. No behavior tracking. No session persistence |
| **C. New Product** | Included via Popular/Trending if sells well | New products appear in "New Arrivals" section (query by `created_at DESC`) |
| **D. Insufficient Data (1-9 events)** | Hybrid 50/50 | 50% from category affinity of few events + 50% Popular |
| **E. Redis Failure** | Compute from PostgreSQL directly | Slower (~1-2s) but functional. Log warning. |
| **F. Recommendation Processing Error** | Return Popular Products | Catch exception → fallback to `SELECT * FROM products WHERE status='ACTIVE' ORDER BY total_sold DESC LIMIT 20` |

---

## 22. Recommendation Metrics and Evaluation

### 22.1 Technical Metrics

| Metric | Classification | How to Track | Target |
|--------|---------------|-------------|--------|
| Recommendation API latency (P95) | **MUST HAVE** | Spring Boot Actuator / logging | Cache hit < 100ms, miss < 2s |
| Cache hit rate | **MUST HAVE** | Redis metrics / custom counter | > 70% |
| Recommendation error rate | **MUST HAVE** | Error logging | < 1% |
| Fallback trigger rate | **SHOULD HAVE** | Custom counter per fallback level | Informational |

### 22.2 Quality / Business Metrics

| Metric | Classification | How to Track | Admin Dashboard? |
|--------|---------------|-------------|-----------------|
| Recommendation impressions | **MUST HAVE** | `user_events` with source='recommendation' | SHOULD HAVE |
| Recommendation clicks | **MUST HAVE** | `user_events` WHERE source='recommendation' AND event_type='VIEW_PRODUCT' | SHOULD HAVE |
| CTR (Click-Through Rate) | **SHOULD HAVE** | clicks / impressions | SHOULD HAVE — **điểm cộng bảo vệ đồ án** |
| Add-to-cart from recommendation | **NICE TO HAVE** | `user_events` source='recommendation' AND event_type='ADD_TO_CART' | NICE TO HAVE |
| Purchase conversion from rec | **NICE TO HAVE** | Complex tracking (rec impression → purchase) | NICE TO HAVE |
| Coverage (% products ever recommended) | **NICE TO HAVE** | Distinct product_ids in recommendation_logs | NICE TO HAVE |

### 22.3 CTR Tracking Design

```
Tracking flow:
1. Frontend loads recommendation section
   → POST /api/v1/recommendations/impression
     { recommendationIds: [p1, p2, ...p20], source: "homepage" }
   → INSERT INTO recommendation_logs (user_id, product_ids, source, type='IMPRESSION', created_at)

2. User clicks a recommended product
   → POST /api/v1/recommendations/click
     { productId: p5, source: "homepage" }
   → INSERT INTO recommendation_logs (user_id, product_id, source, type='CLICK', created_at)

3. Admin Dashboard query:
   CTR = COUNT(type='CLICK') / (COUNT(type='IMPRESSION') × 20) × 100%
   Grouped by date, source

Data source: recommendation_logs table
Aggregation: @Scheduled daily aggregation or on-demand query
Time range: Last 7 days, 30 days
```

> [!TIP]
> **Admin Dashboard hiển thị CTR là một điểm cộng lớn khi bảo vệ đồ án.** Nó chứng minh recommendation system có thể đo lường được, không chỉ "gợi ý cho vui." Complexity: ~1 ngày implement (1 table, 2 API endpoints, 1 chart trong admin).

---

## 23. Database Design Blueprint

### 23.1 Table Groups

| Group | Tables | Characteristics |
|-------|--------|----------------|
| **Identity & Auth** | `users`, `roles`, `user_roles`, `refresh_tokens`, `password_reset_tokens` | Master data, low growth |
| **Catalog** | `categories`, `brands`, `products`, `product_variants`, `product_images`, `tags`, `product_tags` | Master data, admin-managed |
| **Commerce** | `carts`, `cart_items`, `orders`, `order_items`, `order_status_history`, `coupons` | Transactional, moderate growth |
| **Payment** | `payment_transactions` | Transactional, linked to orders |
| **Social** | `reviews`, `wishlist_items` | User-generated, moderate growth |
| **Behavior & Analytics** | `user_events`, `user_preference_snapshots`, `recommendation_logs` | **HIGH GROWTH**, append-only events |
| **Notification** | `notifications` | Moderate growth, soft-deletable |
| **Audit** | `security_audit_logs` | Append-only, high growth |
| **Address** | `addresses` | Master data, per-user |

### 23.2 Main Entities and Relationships

| Entity | Type | Ownership | Key Relationships |
|--------|------|-----------|------------------|
| **User** | Master | user module | 1:N Addresses, 1:1 Cart, 1:N Orders, 1:N UserEvents |
| **Product** | Master | catalog module | N:1 Category, N:1 Brand, 1:N Variants, 1:N Images, M:N Tags |
| **ProductVariant** | Master | catalog module | N:1 Product, 1:1 Inventory |
| **Inventory** | Master | inventory module | 1:1 ProductVariant |
| **Cart** | Transactional | cart module | 1:1 User, 1:N CartItems |
| **CartItem** | Transactional | cart module | N:1 Cart, N:1 ProductVariant |
| **Order** | Transactional (immutable) | order module | N:1 User, 1:N OrderItems, 1:N StatusHistory |
| **OrderItem** | Snapshot (immutable) | order module | N:1 Order, ref ProductVariant |
| **UserEvent** | Event (append-only) | recommendation module | N:1 User, ref Product |
| **UserPreferenceSnapshot** | Computed | recommendation module | 1:1 User |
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
| `users` | Soft delete (`status = 'INACTIVE'/'BANNED'`) | Referenced by orders, reviews |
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

---

## 24. Security Architecture

### 24.1 Authentication

| Component | Decision |
|-----------|---------|
| Password hashing | BCrypt (strength=12) |
| JWT Access Token | HMAC-SHA256, 15-minute expiry |
| JWT payload | `{sub: userId, email, roles[], iat, exp}` — no sensitive data |
| Refresh Token | Secure random (256-bit), stored as SHA-256 hash in DB, 7-day expiry |
| Token rotation | Every refresh → new Access + Refresh pair, old Refresh revoked |
| Logout | Revoke Refresh Token in DB. Optional: blacklist Access Token in Redis until expiry |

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
| Rate Limiting | 5 req/min/IP on `/auth/login`, `/auth/register`, `/auth/forgot-password` |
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
  MAIL_HOST, MAIL_PORT, MAIL_USERNAME, MAIL_PASSWORD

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
| 3 | Redis solves | Cache recommendation results, counter-based rate limiting, popular products cache |
| 4 | Exact use cases | 3 use cases (see §19) |
| 5 | Complexity cost | Low — Spring Data Redis, simple GET/SET/INCREMENT |
| 6 | Fits 15 weeks? | ✅ Yes — ~2 days to integrate |
| 7 | **FINAL: YES** | |

#### RabbitMQ

| # | Question | Answer |
|---|---------|--------|
| 1 | Problem | Email sending blocks HTTP response (2-5s). Need reliable async notification. |
| 2 | Without RabbitMQ | @Async works but loses messages on crash. Synchronous email blocks user. |
| 3 | RabbitMQ solves | Durable message delivery, retry with DLQ, decoupled notification |
| 4 | Exact use cases | 2 use cases: Email notification, Security audit |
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
| 3 | ZaloPay solves | Real payment flow (sandbox), MAC checksum verification, Query Order API |
| 4 | Exact use case | Customer pays online during checkout |
| 5 | Complexity cost | Medium — API integration, MAC checksum, Query Order polling |
| 6 | Fits 15 weeks? | ✅ Yes — ~3-4 days, well-documented API, Java SDK on GitHub |
| 7 | **FINAL: YES** | ZaloPay chosen vì: **không cần public URL** (dùng Query Order API polling thay vì callback/IPN), có Java SDK chính thức trên GitHub, sandbox docs đầy đủ |

---

## 27. Trade-off Table

| # | Decision | Options | Chosen | Why | Trade-off | Rejected Complexity |
|---|---------|---------|--------|-----|-----------|-------------------|
| 1 | Architecture | Modular Monolith vs Microservices | **Modular Monolith** | 1 developer, 15 weeks, no network overhead | Cannot scale modules independently | K8s, service mesh, distributed tracing |
| 2 | Database | PostgreSQL only vs PG + Redis | **PG + Redis** | Recommendation cache + rate limiting justify Redis | Extra infrastructure dependency | Redis Cluster, Redis Sentinel |
| 3 | Redis use cases | Many (5+) vs Focused (3) | **3 use cases** | Rec cache, Popular cache, Rate limiting | Product detail not cached initially | Session storage, Cart in Redis |
| 4 | Async processing | Sync vs @Async vs RabbitMQ | **RabbitMQ for email; Sync for events** | Email needs durability; event INSERT is fast | RabbitMQ infrastructure | Kafka, Transactional Outbox |
| 5 | Recommendation | Dynamic per-request vs Precomputed | **Dynamic + cached 30min** | Precompute for all users is wasteful | Stale 30 min cache | Pre-compute for all users nightly |
| 6 | Preference storage | On-demand calculation vs Snapshot table | **Snapshot table (batch)** | Avoid heavy computation on every request | Stale until next batch (6h) | Real-time stream processing |
| 7 | Session context | Redis vs PostgreSQL | **PostgreSQL** | Indexed query fast enough for demo | Slightly slower than Redis | Redis session management |
| 8 | Guest recommendation | Personalized vs Popular only | **Popular only** | Anonymous tracking + identity merge too complex | No personalization for guests | Anonymous ID tracking, merge logic |
| 9 | Candidate generation | Full catalog scan vs Multi-source funnel | **Multi-source funnel (~150 candidates)** | Avoids scoring 500+ products | May miss edge-case products | Full catalog scoring, ANN |
| 10 | Scoring strategy | ML model vs Weighted formula | **Weighted Multi-Factor** | Explainable, implementable in Java, no Python | Less accurate than ML | TensorFlow, collaborative filtering |
| 11 | Inventory strategy | Optimistic vs Pessimistic vs Atomic SQL | **Pessimistic (SELECT FOR UPDATE)** | Simple, guaranteed, testable, demo-friendly | Lock contention at scale | Distributed locks, saga pattern |
| 12 | Cart storage | Redis vs PostgreSQL | **PostgreSQL** | Persistent across sessions, no data loss on Redis crash | Slightly slower than Redis | Redis cart with sync-to-DB |
| 13 | Search | PostgreSQL ILIKE/tsvector vs Elasticsearch | **PostgreSQL** | Demo scale (~500 products), no need for Elasticsearch | Less powerful full-text search | Elasticsearch cluster |
| 14 | Payment | Mock vs ZaloPay Sandbox | **COD + ZaloPay Sandbox** | Real payment flow, no public URL needed (Query Order polling), learning value | ZaloPay integration complexity | Stripe, VNPay (needs IPN public URL), real production payment |

---

## 28. Risks and Scope Control

### 28.1 Risk Matrix

| Risk | Probability | Impact | Mitigation |
|------|------------|--------|-----------|
| Time overrun on recommendation system | Medium | High | Implement scoring formula first (2 days), funnel stages incrementally |
| ZaloPay integration issues | Medium | Medium | Start with COD only, add ZaloPay in week 8-9, fallback to mock if blocked |
| Frontend takes longer than expected | High | Medium | Keep frontend minimal, focus on backend quality |
| Redis/RabbitMQ Docker issues | Low | Medium | Document setup thoroughly, test early in week 2 |
| Database migration conflicts | Low | Low | Version Flyway migrations carefully, test on clean DB |

### 28.2 Scope Reduction Plan (If behind schedule)

**Week 8 checkpoint — If behind by >1 week:**
1. Drop: Promotion/Coupon → OUT OF SCOPE
2. Drop: Review moderation → Auto-approve all
3. Simplify: Admin dashboard → Only CRUD, no statistics
4. Simplify: ZaloPay → COD only with mock online payment

**Week 12 checkpoint — If behind by >2 weeks:**
1. Drop: Rate limiting → Simple @RateLimiter annotation
2. Drop: Email notification → Log only, no actual email
3. Drop: Recommendation metrics → No CTR tracking
4. Simplify: Recommendation → Popular/Trending only, no personalized scoring

**NEVER drop (core thesis value):**
- Recommendation algorithm (even simplified)
- Inventory concurrency control
- JWT authentication
- PostgreSQL transaction management
- Docker deployment

---

## 29. FINAL DESIGN DECISIONS

| Decision Area | Final Choice |
|--------------|-------------|
| **Architecture** | Modular Monolith — single Spring Boot 3.x application |
| **Database** | PostgreSQL 16 — System of Record. Flyway migrations. |
| **Redis** | **YES** — 3 use cases: recommendation cache, popular/trending cache, rate limiting |
| **Redis exact use cases** | `rec:user:{userId}` TTL=30min, `popular:products` TTL=1h, `trending:products` TTL=2h, `ratelimit:{ip}:{endpoint}` TTL=60s |
| **RabbitMQ** | **YES** — 2 use cases: email notification, security audit logging |
| **RabbitMQ exact use cases** | Exchange: `fashionshop.events` (TOPIC). Queues: `email.queue` (order.created, order.status.changed, password.changed), `audit.queue` (security.#). DLQ: `fashionshop.dlq` |
| **Recommendation strategy** | Rule-Based + Weighted Multi-Factor Scoring + Content-Based Signals |
| **Candidate generation** | Multi-source funnel: Category Affinity (60) + Brand Affinity (40) + Recent Context (30) + Similar Products (30) + Popular Filler (20) = ~150 candidates |
| **Ranking signals** | CategoryAffinity(0.30) + BrandAffinity(0.20) + Interaction(0.20) + Popularity(0.15) + Rating(0.15) × PriceMultiplier × RecentBoost |
| **Batch jobs** | Preference recompute (6h), Popular products (1h), Trending (2h), avg_rating update (1h), token cleanup (daily), old events cleanup (weekly) |
| **Session context** | PostgreSQL query on indexed `user_events` table. No Redis for session. |
| **Guest personalization** | **NO** — Popular/Trending/Newest only. No anonymous tracking. |
| **Cache strategy** | Cache-aside. Recommendation results 30min. Popular/Trending 1-2h. Invalidate on relevant events. |
| **Cold start** | Onboarding preference selection → Category filter + Popular → Trending → Popular → Newest |
| **Metrics** | MUST: API latency, cache hit rate, error rate. SHOULD: impressions, clicks, CTR. NICE: conversion, coverage. |
| **Inventory strategy** | Pessimistic Locking (SELECT FOR UPDATE) + Reservation model |
| **Order/payment scope** | Full order lifecycle (PENDING→CONFIRMED→PROCESSING→SHIPPED→DELIVERED→COMPLETED). COD + ZaloPay Sandbox. |
| **Search strategy** | PostgreSQL ILIKE + tsvector for full-text search. No Elasticsearch. |
| **Payment gateway** | **ZaloPay Sandbox** — Query Order API (không cần public URL), Java SDK chính thức, sandbox docs đầy đủ |
| **File storage** | Cloudinary (free tier) |
| **API documentation** | OpenAPI 3 + Swagger UI |

---

## 30. BLUEPRINT FOR NEXT DESIGN PHASE

### A. Use Case Diagram Blueprint

**Actors:** Guest, Customer, Admin, ZaloPay (external)

**Customer Use Cases:**
- Register, Login, Logout, Change Password, Forgot Password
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
- Checkout «includes» Validate Cart, Validate Stock, Apply Coupon, Create Order
- ZaloPay Checkout «includes» Create ZaloPay Order, Query Order Status (polling)

**Extend relationships:**
- Write Review «extends» View Order Detail (only for DELIVERED/COMPLETED orders)
- Cancel Order «extends» View Order Detail (only for PENDING/CONFIRMED)

### B. ERD Blueprint

**Entities and Relationships:**

| Entity | Cardinality | Related Entity |
|--------|-------------|---------------|
| User | 1:N | Address |
| User | M:N | Role (via user_roles) |
| User | 1:1 | Cart |
| User | 1:N | Order |
| User | 1:N | Review |
| User | 1:N | UserEvent |
| User | 1:1 | UserPreferenceSnapshot |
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
| **Auth** | POST /auth/register, /auth/login, /auth/refresh, /auth/logout, /auth/forgot-password, /auth/reset-password | Command |
| **User** | GET/PUT /profile, GET/POST/PUT/DELETE /addresses | Query + Command |
| **Catalog** | GET /products, /products/{slug}, /categories, /brands, /products/search | Query |
| **Cart** | GET /cart, POST /cart/items, PUT /cart/items/{id}, DELETE /cart/items/{id} | Command |
| **Wishlist** | GET /wishlist, POST /wishlist/{productId}, DELETE /wishlist/{productId} | Command |
| **Order** | POST /orders/checkout, GET /orders, GET /orders/{id}, POST /orders/{id}/cancel | Command + Query |
| **Payment** | POST /payments/zalopay/create-order, GET /payments/zalopay/status | Command |
| **Review** | GET /products/{id}/reviews, POST /reviews | Query + Command |
| **Recommendation** | GET /recommendations, GET /products/{id}/similar, POST /recommendations/impression, POST /recommendations/click | Query + Command |
| **Notification** | GET /notifications, PUT /notifications/{id}/read | Query + Command |
| **Admin** | CRUD /admin/products, /admin/categories, /admin/brands, /admin/orders, /admin/users, /admin/coupons, /admin/reviews, /admin/dashboard | All |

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
│   ├── event/           (OrderCreatedEvent, PasswordChangedEvent, etc.)
│   ├── messaging/       (RabbitMQ producer, message DTOs)
│   ├── cache/           (CacheKeys constants)
│   └── util/            (SlugUtils, PageResponse, Constants)
│
├── auth/
│   ├── controller/      (AuthController)
│   ├── service/         (AuthService)
│   ├── dto/             (LoginRequest, RegisterRequest, AuthResponse, etc.)
│   └── entity/          (RefreshToken, PasswordResetToken)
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
│   ├── controller/      (RecommendationController)
│   ├── service/         (RecommendationService, UserEventService, UserPreferenceService)
│   ├── engine/          (CandidateGenerator, WeightedScoringEngine, DiversityReranker)
│   ├── dto/
│   ├── entity/          (UserEvent, UserPreferenceSnapshot, RecommendationLog)
│   └── repository/
│
├── notification/
│   ├── controller/      (NotificationController)
│   ├── service/         (NotificationService)
│   ├── consumer/        (EmailConsumer, AuditConsumer)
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

*Document version: 1.0 — 2026-08-25*
*Next phase: Use Case Diagram → ERD → Physical Database → API Design → Package Structure → Implementation Plan → Code*

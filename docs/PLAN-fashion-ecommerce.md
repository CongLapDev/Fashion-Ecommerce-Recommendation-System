# MASTER IMPLEMENTATION PLAN
## Đề Tài: Personalized Fashion E-Commerce Web Platform with Product Recommendation System

> **Baseline update (2026-08-27):** Tài liệu này lưu phân tích và roadmap ban đầu. Khi có khác biệt, các quyết định tập trung trong [docs/README.md](README.md), [01-project-overview.md](requirements/01-project-overview.md), [02-high-level-architecture.md](architecture/02-high-level-architecture.md) và [03-modular-monolith.md](architecture/03-modular-monolith.md) là nguồn chuẩn.

> **Sinh viên:** Hoàng Công Lập — 22CN2 — 2255010122  
> **Thời gian:** 15 tuần  
> **Định hướng:** Java Backend / Spring Boot · Modular Monolith · PostgreSQL  
> **Ngày lập kế hoạch:** 2026-08-23  

---

## MỤC LỤC

1. [Executive Summary](#1-executive-summary)
2. [Scope Analysis](#2-scope-analysis)
3. [Architecture](#3-architecture)
4. [Detailed Backend Architecture](#4-detailed-backend-architecture)
5. [Database Architecture](#5-database-architecture)
6. [Recommendation System Design](#6-recommendation-system-design)
7. [Order and Inventory Design](#7-order-and-inventory-design)
8. [Redis Design](#8-redis-design)
9. [RabbitMQ Design](#9-rabbitmq-design)
10. [Security Design](#10-security-design)
11. [Frontend Architecture](#11-frontend-architecture)
12. [Dataset and Data Generation Plan](#12-dataset-and-data-generation-plan)
13. [Testing Strategy](#13-testing-strategy)
14. [Docker and Deployment Plan](#14-docker-and-deployment-plan)
15. [Detailed 15-Week Roadmap](#15-detailed-15-week-roadmap)
16. [Development Order](#16-development-order)
17. [MVP Checkpoint](#17-mvp-checkpoint)
18. [Scope Reduction Plan](#18-scope-reduction-plan)
19. [Final Project Structure Proposal](#19-final-project-structure-proposal)
20. [Final Recommendation](#20-final-recommendation)
21. [Decisions Requiring User Confirmation](#21-decisions-requiring-user-confirmation)

---

## 1. Executive Summary

### 1.1 Đề Tài
**"Xây dựng nền tảng thương mại điện tử thời trang trên Web tích hợp cá nhân hóa người dùng và hệ thống gợi ý sản phẩm"**

### 1.2 Mục Tiêu
| # | Mục tiêu | Đạt được qua |
|---|-----------|--------------|
| 1 | Hệ thống hoàn chỉnh, đủ lớn | Full E-commerce flow: Browse → Cart → Order |
| 2 | Java Backend / Spring Boot | Layered architecture, DI, AOP, Events |
| 3 | Database sâu | PostgreSQL advanced features, indexing, transactions |
| 4 | Cá nhân hóa | User behavior tracking → preference profile |
| 5 | Thuật toán gợi ý | Weighted Scoring + Content-Based Hybrid |
| 6 | Bảo mật | JWT, RBAC, Rate Limiting, Input Validation |
| 7 | Kỹ thuật Backend thực tế | Transaction, Locking, Cache, MQ, Migration |
| 8 | Thực tế 15 tuần | Roadmap phân chia hợp lý theo dependency |

### 1.3 Scope
- **Platform:** Web Application (Desktop-first, responsive)
- **Backend:** Spring Boot 3.x Modular Monolith, REST API-first
- **Frontend:** React + TypeScript (Vite), tiêu thụ API
- **Database:** PostgreSQL (primary) + Redis (cache) + RabbitMQ (events)
- **Domain:** Fashion E-Commerce (Áo, Quần, Giày, Áo khoác, Phụ kiện)
- **File Storage:** Cloudinary *(xem Decisions §21)*
- **DB Migration:** Flyway

### 1.4 Quyết Định Kiến Trúc Chính

| Quyết định | Lựa chọn | Lý do |
|-----------|----------|-------|
| Kiến trúc | Modular Monolith | Phù hợp 15 tuần, không over-engineer |
| API style | REST + OpenAPI/Swagger | Standard, dễ demo, Mobile-reusable |
| PK strategy | UUID (java.util.UUID) | Security (không expose sequential ID), phù hợp distributed future |
| Locking cho Order | Pessimistic Locking (SELECT FOR UPDATE) | Đơn giản, chắc chắn, phù hợp low-volume đồ án |
| Cache strategy | Cache-aside | Flexible, dễ hiểu, dễ debug |
| Recommendation | Weighted Scoring + Content-Based | Không cần ML, giải thích được logic, có kết quả rõ ràng |
| File storage | Cloudinary | Không cần tự host, free tier đủ demo |
| DB Migration | Flyway | Đơn giản hơn Liquibase, YAML/SQL thuần |
| RabbitMQ scope | Order/Payment/Auth/Review events sau core transaction | Email, notification và behavior logging side effects |
| MQ reliability | Application-level retry + Dead Letter Queue | Outbox Pattern là NICE TO HAVE |

---

## 2. Scope Analysis

### 2.1 In Scope ✅

**Product Domain:**
- Catalog: Category, Brand, Product, ProductVariant, ProductImage, Tag
- Inventory tracking (không real-time IoT, chỉ DB-based)
- Product metadata cho Recommendation (style, gender, material, tags)

**User Domain:**
- Đăng ký bằng email/password, xác minh email qua link trước khi được đăng nhập
- Đăng nhập / Đổi mật khẩu; resend verification và tự xóa tài khoản chưa xác minh sau 7 ngày
- Đăng nhập Google với backend verify ID token và bắt buộc claim `email_verified=true`
- Profile, Address management
- Role: CUSTOMER + ADMIN (2 roles chính)

**Commerce Domain:**
- Cart (session persistence với userId)
- Wishlist
- Checkout → Order → OrderItem
- Order status flow
- Inventory lock/release

**Personalization Domain:**
- User behavior tracking (VIEW_PRODUCT, ADD_TO_CART, ADD_TO_WISHLIST, PURCHASE, REVIEW)
- Guest `session_id` tracking và chỉ merge event sau password login đã xác minh hoặc Google login thành công; Guest chỉ nhận fallback
- User preference profile calculation
- Weighted Scoring recommendation algorithm
- Cold start fallback dùng chung `rec:trending` (TTL 15 phút)

**Security Domain:**
- JWT Access + Refresh Token
- RBAC (ROLE_CUSTOMER, ROLE_ADMIN)
- Rate limiting (sensitive endpoints)
- Input validation + Global Exception Handling

**Infrastructure:**
- Redis cache theo 6 key patterns chuẩn của `02-high-level-architecture.md`
- RabbitMQ cho bảy event: `auth.email.verification.requested`, `auth.password.reset.requested`, `auth.password.changed`, `order.created`, `order.status.changed`, `payment.completed`, `review.created`
- Brevo SMTP (`smtp-relay.brevo.com:587`, STARTTLS) cho email xác minh và email nghiệp vụ
- Flyway database migration
- Docker + Docker Compose
- OpenAPI / Swagger UI

### 2.2 Out of Scope ❌
- Mobile App
- Microservices
- Data Warehouse / Lakehouse
- Machine Learning / AI Recommendation
- 2FA
- Real-time chat / support
- Multi-vendor / Marketplace
- Production payment gateway/keys (ZaloPay chỉ dùng sandbox)

### 2.3 Priority Matrix

**MUST HAVE** (Không được thiếu):
- [ ] Spring Boot API đầy đủ CRUD
- [ ] PostgreSQL với advanced features
- [ ] Authentication/Authorization (JWT + RBAC), bắt buộc verify email trước password login
- [ ] Product Catalog với metadata
- [ ] Cart + Wishlist
- [ ] Order + Checkout flow với Transaction
- [ ] Inventory Concurrency handling
- [ ] User Behavior Tracking
- [ ] Recommendation Algorithm (có thể đơn giản nhưng phải có logic)
- [ ] Basic Security (hashing, CORS, validation)
- [ ] Google Login (backend verify ID token)
- [ ] ZaloPay Sandbox (signed webhook là cơ chế chính)
- [ ] Guest session event tracking + merge
- [ ] Redis và RabbitMQ theo scope kiến trúc chuẩn
- [ ] Flyway migration
- [ ] Notification module + email thật qua Brevo SMTP; ngoài email xác minh, chỉ gửi tới địa chỉ đã xác minh
- [ ] Tự động xóa tài khoản chưa xác minh sau 7 ngày
- [ ] Review system
- [ ] Basic Admin Dashboard
- [ ] Rate limiting (auth endpoints + Redis)
- [ ] Promotion/Coupon cơ bản
- [ ] Docker Compose chạy được
- [ ] React Frontend thể hiện đủ flow

**SHOULD HAVE** (Cố gắng có):
- [ ] Recommendation impressions/clicks và CTR dashboard cho Customer
- [ ] `DELIVERED → RETURNED`
- [ ] Auto-complete `DELIVERED → COMPLETED`
- [ ] Payment query/polling reconciliation khi webhook trễ hoặc không tới

**NICE TO HAVE** (Nếu còn thời gian):
- [ ] Transactional Outbox Pattern
- [ ] DLQ advanced retry
- [ ] GitHub Actions CI/CD
- [ ] Prometheus + Grafana
- [ ] Anonymous personalized recommendation cho Guest
- [ ] Testcontainers
- [ ] PDF invoice generation

---

## 3. Architecture

### 3.1 High-Level Architecture

```plantuml
@startuml
top to bottom direction
skinparam shadowing false

package "Client Layer" as CLIENT {
    rectangle "Browser\nReact + TypeScript + Vite" as BROWSER
}

package "External Services" as CDN {
    rectangle "Cloudinary\nFile Storage" as CLOUDINARY
    rectangle "Brevo SMTP\nsmtp-relay.brevo.com:587\nSTARTTLS" as SMTP
}

package "Backend — Modular Monolith (Spring Boot 3.x)" as BACKEND {
    rectangle "API Gateway Layer\nSpring Security + CORS + Rate Limiting" as GATEWAY

    package "Domain Modules" as MODULES {
        rectangle "auth\nJWT · Refresh · Email Verification" as AUTH
        rectangle "user\nProfile · Address · Preferences" as USER
        rectangle "catalog\nCategory · Brand · Product · Variant" as CATALOG
        rectangle "inventory\nStock · Reserve · Release" as INVENTORY
        rectangle "cart\nCart Items · Session" as CART
        rectangle "wishlist" as WISHLIST
        rectangle "order\nCheckout · OrderItem · Status Flow" as ORDER
        rectangle "review\nRatings · Moderation" as REVIEW
        rectangle "recommendation\nAlgorithm · Scoring · Cache" as RECOMMENDATION
        rectangle "notification\nBrevo Email · DB Notification" as NOTIFICATION
        rectangle "admin\nDashboard · Management" as ADMIN
    }

    package "Shared Infrastructure" as INFRA {
        rectangle "Application Events\nSpring ApplicationEvent" as EVENTS
        rectangle "Global Exception Handler" as EXCEPTION
        rectangle "Audit / Security Log" as AUDIT
    }
}

package "Data Stores" as DATASTORES {
    database "PostgreSQL\nPrimary DB" as PG
    database "Redis\nCache · Rate Limit" as REDIS
    queue "RabbitMQ\nMessage Broker" as MQ
}

BROWSER --> GATEWAY : HTTPS REST API
GATEWAY --> AUTH
GATEWAY --> USER
GATEWAY --> CATALOG
GATEWAY --> INVENTORY
GATEWAY --> CART
GATEWAY --> WISHLIST
GATEWAY --> ORDER
GATEWAY --> REVIEW
GATEWAY --> RECOMMENDATION
GATEWAY --> ADMIN

AUTH --> PG
USER --> PG
CATALOG --> PG
CATALOG --> CLOUDINARY
INVENTORY --> PG
CART --> PG
ORDER --> PG
REVIEW --> PG
RECOMMENDATION --> PG
RECOMMENDATION --> REDIS

ORDER --> MQ : Publish Event
AUTH --> MQ : Verification / Security Event
MQ --> NOTIFICATION : Consume
NOTIFICATION --> SMTP : STARTTLS
NOTIFICATION --> PG

CATALOG --> REDIS
RECOMMENDATION --> REDIS
@enduml
```

### 3.2 Modular Monolith — Module Structure

```plantuml
@startuml
left to right direction
skinparam shadowing false

package "shared (infrastructure)" as SHARED {
    rectangle "common\n(DTOs, Utils, Enums)" as COMMON
    rectangle "security\n(JWT, Filters)" as SECURITY
    rectangle "events\n(Domain Events)" as EVENTS_SHARED
    rectangle "messaging\n(RabbitMQ Producer)" as MESSAGING
    rectangle "cache\n(Redis)" as CACHE_SHARED
}

package "Domain Modules" as DOMAIN {
    rectangle "auth" as AUTH_M
    rectangle "user" as USER_M
    rectangle "catalog" as CATALOG_M
    rectangle "inventory" as INVENTORY_M
    rectangle "cart" as CART_M
    rectangle "wishlist" as WISHLIST_M
    rectangle "order" as ORDER_M
    rectangle "review" as REVIEW_M
    rectangle "recommendation" as RECOMMENDATION_M
    rectangle "notification" as NOTIFICATION_M
    rectangle "admin" as ADMIN_M
}

CATALOG_M --> INVENTORY_M
CART_M --> CATALOG_M
ORDER_M --> CATALOG_M
ORDER_M --> INVENTORY_M
ORDER_M --> CART_M
RECOMMENDATION_M --> CATALOG_M
RECOMMENDATION_M --> USER_M
REVIEW_M --> CATALOG_M
ADMIN_M --> CATALOG_M
ADMIN_M --> USER_M
ADMIN_M --> ORDER_M

DOMAIN --> SHARED
@enduml
```

### 3.3 Module Dependency Rules

| Module | Được phép gọi | KHÔNG được phép gọi |
|--------|--------------|---------------------|
| `auth` | `user` | `order`, `catalog` |
| `user` | *(none chính)* | `order`, `catalog` |
| `catalog` | `inventory` (read-only) | `order`, `cart` |
| `inventory` | *(none chính)* | `order`, `catalog` |
| `cart` | `catalog` (read price/stock) | `order` |
| `order` | `catalog`, `inventory`, `cart` | `recommendation` |
| `review` | `catalog` (product exists check) | `order` trực tiếp |
| `recommendation` | `catalog`, `user` | `order`, `cart` |
| `notification` | *(none — event-driven)* | mọi domain |
| `admin` | all | *(không có restriction)* |

**Circular Dependency Prevention:**
- `order` → `inventory` (giảm stock): **Trực tiếp OK** (cùng transaction)
- `recommendation` ← `order`: **KHÔNG** — Thay bằng ApplicationEvent: `ORDER_COMPLETED_EVENT` → `recommendation` lắng nghe

### 3.4 Event-Driven Communication

```
Trong cùng JVM (Application Events — Spring):
    Core module hoàn tất transaction hoặc state update
        → publish domain event sau commit lên RabbitMQ
            → EmailConsumer [gửi email]
            → NotificationConsumer [tạo thông báo]
            → RecommendationConsumer [ghi behavior side effect cho payment.completed]

    Riêng kết quả thanh toán:
        Payment → PaymentCallbackHandler [SYNC, in-process]
        Order cập nhật trạng thái ngay
        Order → payment.completed [ASYNC, post-update]
```

---

## 4. Detailed Backend Architecture

### 4.1 Package Structure

```
com.fashionshop
├── FashionShopApplication.java
│
├── shared/
│   ├── config/
│   │   ├── SecurityConfig.java
│   │   ├── RedisConfig.java
│   │   ├── RabbitMQConfig.java
│   │   ├── CloudinaryConfig.java
│   │   └── OpenApiConfig.java
│   ├── security/
│   │   ├── JwtTokenProvider.java
│   │   ├── JwtAuthenticationFilter.java
│   │   ├── UserPrincipal.java
│   │   └── CustomUserDetailsService.java
│   ├── exception/
│   │   ├── GlobalExceptionHandler.java
│   │   ├── BusinessException.java
│   │   ├── ResourceNotFoundException.java
│   │   ├── ConflictException.java
│   │   └── ErrorResponse.java
│   ├── event/
│   │   ├── EmailVerificationRequestedEvent.java
│   │   ├── PasswordResetRequestedEvent.java
│   │   ├── OrderCreatedEvent.java
│   │   ├── OrderStatusChangedEvent.java
│   │   ├── PasswordChangedEvent.java
│   │   ├── PaymentCompletedEvent.java
│   │   ├── ReviewCreatedEvent.java
│   │   └── SecurityAlertEvent.java
│   ├── messaging/
│   │   ├── RabbitMQProducer.java
│   │   └── dto/
│   │       ├── EmailVerificationRequestedMessage.java
│   │       ├── PasswordResetRequestedMessage.java
│   │       ├── OrderCreatedMessage.java
│   │       └── SecurityEventMessage.java
│   ├── cache/
│   │   └── CacheKeys.java          (constants)
│   └── util/
│       ├── SlugUtils.java
│       ├── PageResponseWrapper.java
│       └── AppConstants.java
│
├── auth/
│   ├── controller/AuthController.java
│   ├── service/
│   │   ├── AuthService.java
│   │   ├── EmailVerificationService.java
│   │   └── UnverifiedAccountCleanupJob.java
│   ├── dto/
│   │   ├── LoginRequest.java
│   │   ├── RegisterRequest.java
│   │   ├── VerifyEmailRequest.java
│   │   ├── ResendVerificationRequest.java
│   │   ├── AuthResponse.java
│   │   └── RefreshTokenRequest.java
│   ├── entity/
│   │   ├── RefreshToken.java
│   │   ├── EmailVerificationToken.java
│   │   └── PasswordResetToken.java
│   └── repository/
│       ├── RefreshTokenRepository.java
│       ├── EmailVerificationTokenRepository.java
│       └── PasswordResetTokenRepository.java
│
├── user/
│   ├── controller/
│   │   ├── UserProfileController.java
│   │   └── AddressController.java
│   ├── service/
│   │   ├── UserService.java
│   │   └── AddressService.java
│   ├── dto/
│   ├── entity/
│   │   ├── User.java
│   │   ├── Role.java
│   │   └── Address.java
│   ├── mapper/UserMapper.java
│   └── repository/
│       ├── UserRepository.java
│       └── AddressRepository.java
│
├── catalog/
│   ├── controller/
│   │   ├── CategoryController.java
│   │   ├── BrandController.java
│   │   ├── ProductController.java
│   │   └── ProductVariantController.java
│   ├── service/
│   │   ├── CategoryService.java
│   │   ├── BrandService.java
│   │   ├── ProductService.java
│   │   └── ProductVariantService.java
│   ├── dto/
│   ├── entity/
│   │   ├── Category.java
│   │   ├── Brand.java
│   │   ├── Product.java
│   │   ├── ProductVariant.java
│   │   ├── ProductImage.java
│   │   └── Tag.java
│   ├── mapper/
│   └── repository/
│
├── inventory/
│   ├── service/InventoryService.java
│   ├── entity/Inventory.java
│   └── repository/InventoryRepository.java
│
├── cart/
│   ├── controller/CartController.java
│   ├── service/CartService.java
│   ├── entity/
│   │   ├── Cart.java
│   │   └── CartItem.java
│   ├── dto/
│   └── repository/
│
├── wishlist/
│   ├── controller/WishlistController.java
│   ├── service/WishlistService.java
│   ├── entity/WishlistItem.java
│   └── repository/WishlistRepository.java
│
├── order/
│   ├── controller/OrderController.java
│   ├── service/
│   │   ├── OrderService.java
│   │   └── CheckoutService.java
│   ├── entity/
│   │   ├── Order.java
│   │   ├── OrderItem.java
│   │   └── OrderStatusHistory.java
│   ├── dto/
│   │   ├── CheckoutRequest.java
│   │   ├── OrderResponse.java
│   │   └── OrderItemResponse.java
│   ├── enums/OrderStatus.java
│   └── repository/
│
├── review/
│   ├── controller/ReviewController.java
│   ├── service/ReviewService.java
│   ├── entity/Review.java
│   ├── dto/
│   └── repository/ReviewRepository.java
│
├── recommendation/
│   ├── controller/
│   │   ├── RecommendationController.java
│   │   └── AdminRecommendationController.java
│   ├── service/
│   │   ├── RecommendationService.java
│   │   ├── UserEventService.java
│   │   ├── PreferenceComputationService.java
│   │   └── PreferenceRecomputeScheduler.java
│   ├── algorithm/
│   │   ├── WeightedScoringEngine.java
│   │   └── PopularityEngine.java
│   ├── entity/
│   │   ├── UserEvent.java
│   │   └── UserPreferenceCache.java  (DB table)
│   ├── dto/
│   └── repository/
│
├── notification/
│   ├── service/NotificationService.java
│   ├── consumer/
│   │   ├── OrderEventConsumer.java
│   │   ├── SecurityEventConsumer.java
│   │   └── EmailVerificationConsumer.java
│   ├── mail/BrevoEmailService.java
│   ├── entity/Notification.java
│   └── repository/NotificationRepository.java
│
└── admin/
    ├── controller/
    │   ├── AdminUserController.java
    │   ├── AdminProductController.java
    │   ├── AdminOrderController.java
    │   ├── AdminInventoryController.java
    │   └── AdminDashboardController.java
    └── service/AdminService.java
```

### 4.2 Layer Responsibilities

| Layer | Responsibility | Rules |
|-------|---------------|-------|
| **Controller** | HTTP → DTO mapping, Auth check, Call service, Return ResponseEntity | NO business logic |
| **Service** | Business logic, Transaction management, Event publishing | NO direct HTTP concerns |
| **Repository** | DB queries via JPA/JPQL, Custom native queries | NO business logic |
| **Entity** | JPA mapping, Constraints, Basic validation | NO business logic |
| **DTO** | Data transfer, Bean Validation annotations | NO JPA annotations |
| **Mapper** | Entity ↔ DTO conversion via MapStruct | NO business logic |

### 4.3 DTO / Entity / Mapper Strategy

```
Request Flow:
    HTTP Request JSON
        → @RequestBody + @Valid → RequestDTO
        → Controller validates (@Valid)
        → Service receives RequestDTO
        → Mapper converts to Entity (if create/update)
        → Repository saves Entity
        → Service maps Entity → ResponseDTO
        → Controller returns ResponseEntity<ResponseDTO>

Naming Convention:
    ProductCreateRequest.java   (inbound)
    ProductUpdateRequest.java   (inbound, partial allowed)
    ProductResponse.java        (outbound — full detail)
    ProductSummaryResponse.java (outbound — list item)
```

### 4.4 Exception Handling Strategy

```java
// Global Exception Handler — xử lý tập trung
@RestControllerAdvice
public class GlobalExceptionHandler {
    // ResourceNotFoundException → 404
    // BusinessException → 400 (với error code)
    // ConflictException → 409
    // MethodArgumentNotValidException → 400 (validation errors)
    // AccessDeniedException → 403
    // AuthenticationException → 401
    // Exception (catch-all) → 500 (không leak internal)
}

// Response format chuẩn:
{
  "success": false,
  "error": {
    "code": "PRODUCT_NOT_FOUND",
    "message": "Product with id '...' not found",
    "timestamp": "2025-...",
    "path": "/api/v1/products/..."
  }
}
```

### 4.5 API Versioning & Standard Response

```
URL Prefix: /api/v1/...

Success Response:
{
  "success": true,
  "data": { ... },
  "meta": {              // chỉ có khi pagination
    "page": 0,
    "size": 20,
    "totalElements": 150,
    "totalPages": 8
  }
}
```

---

## 5. Database Architecture

### 5.1 Logical ERD (PlantUML)

```plantuml
@startuml
hide circle
hide empty methods
skinparam classAttributeIconSize 0
skinparam linetype ortho
skinparam shadowing false

    class users {
        uuid id PK
        string email UK
        string username UK
        string password_hash
        string full_name
        string phone
        string avatar_url
        string status
        timestamptz email_verified_at nullable
        timestamptz created_at
        timestamptz updated_at
    }

    class roles {
        uuid id PK
        string name UK
        string description
    }

    class user_roles {
        uuid user_id FK
        uuid role_id FK
    }

    class refresh_tokens {
        uuid id PK
        uuid user_id FK
        string token_hash UK
        string device_info
        timestamptz expires_at
        boolean is_revoked
        timestamptz created_at
    }

    class email_verification_tokens {
        uuid id PK
        uuid user_id FK
        string token_hash UK
        timestamptz expires_at
        boolean is_used
        timestamptz created_at
    }

    class addresses {
        uuid id PK
        uuid user_id FK
        string recipient_name
        string phone
        string province
        string district
        string ward
        string street_address
        boolean is_default
        timestamptz created_at
    }

    class security_audit_logs {
        uuid id PK
        uuid user_id FK_nullable
        string event_type
        string ip_address
        string user_agent
        jsonb metadata
        timestamptz created_at
    }

    class categories {
        uuid id PK
        uuid parent_id FK_self_nullable
        string name UK
        string slug UK
        string description
        string image_url
        int sort_order
        boolean is_active
        timestamptz created_at
        timestamptz updated_at
    }

    class brands {
        uuid id PK
        string name UK
        string slug UK
        string description
        string logo_url
        boolean is_active
        timestamptz created_at
        timestamptz updated_at
    }

    class products {
        uuid id PK
        uuid category_id FK
        uuid brand_id FK
        string name
        string slug UK
        text description
        string status
        string gender
        string style
        string material
        decimal base_price
        decimal avg_rating
        int review_count
        int total_sold
        timestamptz created_at
        timestamptz updated_at
    }

    class product_variants {
        uuid id PK
        uuid product_id FK
        string sku UK
        string size
        string color
        string color_hex
        decimal price
        decimal original_price
        string image_url
        boolean is_active
        timestamptz created_at
        timestamptz updated_at
    }

    class product_images {
        uuid id PK
        uuid product_id FK
        string url
        string alt_text
        int sort_order
        boolean is_primary
        timestamptz created_at
    }

    class tags {
        uuid id PK
        string name UK
        string slug UK
    }

    class product_tags {
        uuid product_id FK
        uuid tag_id FK
    }

    class inventory {
        uuid id PK
        uuid variant_id FK_UK
        int quantity
        int reserved_quantity
        int reorder_threshold
        timestamptz updated_at
        bigint version
    }

    class carts {
        uuid id PK
        uuid user_id FK_UK
        timestamptz created_at
        timestamptz updated_at
    }

    class cart_items {
        uuid id PK
        uuid cart_id FK
        uuid variant_id FK
        int quantity
        timestamptz added_at
        timestamptz updated_at
    }

    class wishlists {
        uuid id PK
        uuid user_id FK_UK
        timestamptz created_at
    }

    class wishlist_items {
        uuid id PK
        uuid wishlist_id FK
        uuid product_id FK
        timestamptz added_at
    }

    class orders {
        uuid id PK
        string order_number UK
        uuid user_id FK
        uuid address_id FK_snapshot
        string status
        decimal subtotal
        decimal shipping_fee
        decimal discount_amount
        decimal total_amount
        string payment_method
        string payment_status
        string notes
        timestamptz ordered_at
        timestamptz updated_at
    }

    class order_items {
        uuid id PK
        uuid order_id FK
        uuid variant_id FK_nullable
        string product_name_snapshot
        string variant_sku_snapshot
        string variant_size_snapshot
        string variant_color_snapshot
        decimal unit_price_snapshot
        int quantity
        decimal subtotal
    }

    class order_status_history {
        uuid id PK
        uuid order_id FK
        string status
        string note
        uuid changed_by FK_nullable
        timestamptz created_at
    }

    class coupons {
        uuid id PK
        string code UK
        string type
        decimal value
        decimal min_order_amount
        int max_uses
        int used_count
        timestamptz starts_at
        timestamptz expires_at
        boolean is_active
        timestamptz created_at
    }

    class reviews {
        uuid id PK
        uuid user_id FK
        uuid product_id FK
        uuid order_item_id FK_nullable
        int rating
        text content
        string status
        timestamptz created_at
        timestamptz updated_at
    }

    class user_events {
        uuid id PK
        uuid user_id FK
        string event_type
        uuid product_id FK_nullable
        uuid category_id FK_nullable
        uuid variant_id FK_nullable
        jsonb metadata
        timestamptz created_at
    }

    class user_preference_snapshots {
        uuid id PK
        uuid user_id FK_UK
        jsonb category_scores
        jsonb brand_scores
        jsonb tag_scores
        decimal avg_price_min
        decimal avg_price_max
        decimal preferred_price_center
        timestamptz computed_at
    }

    class notifications {
        uuid id PK
        uuid user_id FK
        string type
        string title
        text content
        boolean is_read
        string ref_type
        uuid ref_id
        timestamptz created_at
        timestamptz read_at
    }

    users "1" -- "0..*" user_roles : has
    roles "1" -- "0..*" user_roles : assigned
    users "1" -- "0..*" refresh_tokens : owns
    users "1" -- "0..*" email_verification_tokens : verifies
    users "1" -- "0..*" addresses : has
    users "1" -- "0..*" security_audit_logs : generates
    categories "1" -- "0..*" categories : parent
    categories "1" -- "0..*" products : contains
    brands "1" -- "0..*" products : makes
    products "1" -- "0..*" product_variants : has
    products "1" -- "0..*" product_images : has
    products "1" -- "0..*" product_tags : tagged
    tags "1" -- "0..*" product_tags : tags
    product_variants "1" -- "1" inventory : tracked_in
    users "1" -- "1" carts : owns
    carts "1" -- "0..*" cart_items : contains
    product_variants "1" -- "0..*" cart_items : in
    users "1" -- "1" wishlists : owns
    wishlists "1" -- "0..*" wishlist_items : has
    products "1" -- "0..*" wishlist_items : wishlisted
    users "1" -- "0..*" orders : places
    orders "1" -- "0..*" order_items : contains
    orders "1" -- "0..*" order_status_history : has
    users "1" -- "0..*" reviews : writes
    products "1" -- "0..*" reviews : receives
    users "1" -- "0..*" user_events : generates
    users "1" -- "0..1" user_preference_snapshots : has
    users "1" -- "0..*" notifications : receives
@enduml
```

### 5.2 Danh Sách Bảng Chi Tiết

#### 5.2.1 USER / AUTH Domain

| Bảng | Loại | Mục đích |
|------|------|---------|
| `users` | Master | Thông tin tài khoản người dùng |
| `roles` | Reference | Danh sách vai trò (CUSTOMER, ADMIN) |
| `user_roles` | Junction | Many-to-many users ↔ roles |
| `refresh_tokens` | Transactional | Quản lý refresh token (lưu hash) |
| `email_verification_tokens` | Transactional | Token xác minh email một lần, lưu SHA-256 hash, hết hạn sau 24 giờ |
| `addresses` | Master | Địa chỉ giao hàng của user |
| `security_audit_logs` | Event/Log | Ghi nhận các sự kiện bảo mật |

**Chi tiết `users`:**
```sql
CREATE TABLE users (
    id              UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    email           VARCHAR(255)    NOT NULL UNIQUE,
    username        VARCHAR(50)     NOT NULL UNIQUE,
    password_hash   VARCHAR(255)    NOT NULL,
    full_name       VARCHAR(150)    NOT NULL,
    phone           VARCHAR(20),
    avatar_url      TEXT,
    status          VARCHAR(20)     NOT NULL DEFAULT 'ACTIVE'
                        CHECK (status IN ('ACTIVE', 'INACTIVE', 'BANNED')),
    email_verified_at TIMESTAMPTZ,
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);
-- Indexes:
-- idx_users_email (email) — login lookup
-- idx_users_username (username) — profile lookup
-- idx_users_status (status) — admin filter
-- idx_users_unverified_cleanup (created_at) WHERE email_verified_at IS NULL — cleanup sau 7 ngày
```

`status` biểu diễn trạng thái vận hành của tài khoản và độc lập với xác minh email. Password login chỉ được cấp token khi `status = 'ACTIVE'` và `email_verified_at IS NOT NULL`.

**Chi tiết `refresh_tokens`:**
```sql
CREATE TABLE refresh_tokens (
    id              UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID            NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash      VARCHAR(255)    NOT NULL UNIQUE,  -- SHA-256 hash, không lưu raw token
    device_info     VARCHAR(255),
    expires_at      TIMESTAMPTZ     NOT NULL,
    is_revoked      BOOLEAN         NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);
-- Indexes:
-- idx_refresh_tokens_user_id
-- idx_refresh_tokens_token_hash (unique lookup)
-- idx_refresh_tokens_expires_at (cleanup job)
```

**Chi tiết `email_verification_tokens`:**
```sql
CREATE TABLE email_verification_tokens (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash      VARCHAR(64) NOT NULL UNIQUE, -- SHA-256 hex; không lưu raw token
    is_used         BOOLEAN     NOT NULL DEFAULT FALSE,
    expires_at      TIMESTAMPTZ NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_email_verification_user_id
    ON email_verification_tokens(user_id);
CREATE INDEX idx_email_verification_expires_at
    ON email_verification_tokens(expires_at);
```

Token raw là random 256-bit, chỉ xuất hiện trong link `${FRONTEND_BASE_URL}/verify-email?token=...`; resend vô hiệu toàn bộ token cũ của user trước khi tạo token mới. Scheduler xóa user có `email_verified_at IS NULL` và `created_at < NOW() - INTERVAL '7 days'`; các token bị xóa theo `ON DELETE CASCADE`.

#### 5.2.2 CATALOG Domain

| Bảng | Loại | Mục đích |
|------|------|---------|
| `categories` | Reference | Danh mục (có thể lồng cấp 2) |
| `brands` | Reference | Thương hiệu |
| `products` | Master | Sản phẩm + metadata recommendation |
| `product_variants` | Master | Biến thể (size, color, price) |
| `product_images` | Master | Hình ảnh sản phẩm |
| `tags` | Reference | Tags cho recommendation |
| `product_tags` | Junction | Many-to-many product ↔ tags |

**Chi tiết `products`:**
```sql
CREATE TABLE products (
    id              UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    category_id     UUID            NOT NULL REFERENCES categories(id),
    brand_id        UUID            NOT NULL REFERENCES brands(id),
    name            VARCHAR(300)    NOT NULL,
    slug            VARCHAR(350)    NOT NULL UNIQUE,
    description     TEXT,
    status          VARCHAR(20)     NOT NULL DEFAULT 'ACTIVE'
                        CHECK (status IN ('ACTIVE', 'INACTIVE', 'DRAFT', 'DISCONTINUED')),
    gender          VARCHAR(20)     CHECK (gender IN ('MALE', 'FEMALE', 'UNISEX')),
    style           VARCHAR(50),    -- 'STREETWEAR', 'FORMAL', 'CASUAL', 'SPORT'
    material        VARCHAR(100),   -- 'Cotton', 'Polyester', etc.
    base_price      DECIMAL(12,2)   NOT NULL CHECK (base_price >= 0),
    avg_rating      DECIMAL(3,2)    NOT NULL DEFAULT 0 CHECK (avg_rating BETWEEN 0 AND 5),
    review_count    INT             NOT NULL DEFAULT 0,
    total_sold      INT             NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);
-- Indexes:
-- idx_products_category_id
-- idx_products_brand_id
-- idx_products_status
-- idx_products_gender
-- idx_products_style
-- idx_products_base_price (range queries)
-- idx_products_avg_rating (sorting)
-- idx_products_total_sold (trending)
-- idx_products_created_at (new arrivals)
-- COMPOSITE: idx_products_status_category (status, category_id) — filter + category browse
-- COMPOSITE: idx_products_status_brand (status, brand_id)
-- COMPOSITE: idx_products_recommendation (status, gender, style, base_price) — recommendation queries
```

**Chi tiết `product_variants`:**
```sql
CREATE TABLE product_variants (
    id              UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    product_id      UUID            NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    sku             VARCHAR(100)    NOT NULL UNIQUE,
    size            VARCHAR(20),    -- 'XS', 'S', 'M', 'L', 'XL', '2XL', '38', '39'...
    color           VARCHAR(50),    -- 'Red', 'Navy Blue'
    color_hex       VARCHAR(7),     -- '#FF0000'
    price           DECIMAL(12,2)   NOT NULL CHECK (price >= 0),
    original_price  DECIMAL(12,2)   CHECK (original_price >= 0),
    image_url       TEXT,
    is_active       BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);
-- Indexes:
-- idx_variants_product_id
-- idx_variants_sku (unique)
-- idx_variants_is_active
```

#### 5.2.3 INVENTORY Domain

**Chi tiết `inventory`:**
```sql
CREATE TABLE inventory (
    id                  UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    variant_id          UUID        NOT NULL UNIQUE REFERENCES product_variants(id),
    quantity            INT         NOT NULL DEFAULT 0 CHECK (quantity >= 0),
    reserved_quantity   INT         NOT NULL DEFAULT 0 CHECK (reserved_quantity >= 0),
    reorder_threshold   INT         NOT NULL DEFAULT 5,
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version             BIGINT      NOT NULL DEFAULT 0  -- Optimistic locking field (backup)
);
-- available_quantity = quantity - reserved_quantity (computed khi query)
-- Constraint: reserved_quantity <= quantity
ALTER TABLE inventory ADD CONSTRAINT chk_reserved_lte_quantity
    CHECK (reserved_quantity <= quantity);
```

#### 5.2.4 COMMERCE Domain

**`orders` — Denormalization có chủ ý:**
```sql
CREATE TABLE orders (
    id              UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    order_number    VARCHAR(20)     NOT NULL UNIQUE,  -- 'FS-20250823-00001'
    user_id         UUID            NOT NULL REFERENCES users(id),
    -- Address snapshot (không FK để tránh mất data khi user xóa address)
    shipping_name       VARCHAR(150)    NOT NULL,
    shipping_phone      VARCHAR(20)     NOT NULL,
    shipping_province   VARCHAR(100)    NOT NULL,
    shipping_district   VARCHAR(100)    NOT NULL,
    shipping_ward       VARCHAR(100),
    shipping_street     VARCHAR(255)    NOT NULL,
    -- Financials
    subtotal            DECIMAL(12,2)   NOT NULL,
    shipping_fee        DECIMAL(12,2)   NOT NULL DEFAULT 0,
    discount_amount     DECIMAL(12,2)   NOT NULL DEFAULT 0,
    total_amount        DECIMAL(12,2)   NOT NULL,
    -- Payment
    payment_method      VARCHAR(30)     NOT NULL DEFAULT 'COD'
                            CHECK (payment_method IN ('COD', 'BANK_TRANSFER', 'MOCK_ONLINE')),
    payment_status      VARCHAR(20)     NOT NULL DEFAULT 'PENDING'
                            CHECK (payment_status IN ('PENDING', 'PAID', 'FAILED', 'REFUNDED')),
    status              VARCHAR(30)     NOT NULL DEFAULT 'PENDING',
    coupon_code         VARCHAR(50),
    notes               TEXT,
    ordered_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

-- Order Status Flow:
-- PENDING → CONFIRMED → PROCESSING → SHIPPED → DELIVERED → COMPLETED
--        ↘ CANCELLED (chỉ từ PENDING/CONFIRMED)

-- Indexes:
-- idx_orders_user_id
-- idx_orders_status
-- idx_orders_ordered_at
-- COMPOSITE: idx_orders_user_status (user_id, status)
-- idx_orders_order_number (unique)
```

**`order_items` — Denormalization bắt buộc:**
```sql
CREATE TABLE order_items (
    id                      UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id                UUID            NOT NULL REFERENCES orders(id),
    variant_id              UUID            REFERENCES product_variants(id) ON DELETE SET NULL,
    -- Product snapshot tại thời điểm đặt hàng
    product_name_snapshot   VARCHAR(300)    NOT NULL,
    variant_sku_snapshot    VARCHAR(100)    NOT NULL,
    variant_size_snapshot   VARCHAR(20),
    variant_color_snapshot  VARCHAR(50),
    variant_image_snapshot  TEXT,
    unit_price_snapshot     DECIMAL(12,2)   NOT NULL,
    quantity                INT             NOT NULL CHECK (quantity > 0),
    subtotal                DECIMAL(12,2)   NOT NULL
);
-- TẠI SAO SNAPSHOT?
-- Nếu product bị xóa/sửa giá → order history vẫn chính xác
-- Tránh JOIN phức tạp khi xem order cũ
```

#### 5.2.5 REVIEW Domain

```sql
CREATE TABLE reviews (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID        NOT NULL REFERENCES users(id),
    product_id      UUID        NOT NULL REFERENCES products(id),
    order_item_id   UUID        REFERENCES order_items(id) ON DELETE SET NULL,
    rating          SMALLINT    NOT NULL CHECK (rating BETWEEN 1 AND 5),
    content         TEXT,
    status          VARCHAR(20) NOT NULL DEFAULT 'APPROVED'
                        CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE(user_id, product_id)  -- 1 review per product per user
);
```

#### 5.2.6 PERSONALIZATION Domain

**`user_events` — Event/Behavior Data:**
```sql
CREATE TABLE user_events (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    event_type      VARCHAR(30) NOT NULL
                        CHECK (event_type IN (
                            'VIEW_PRODUCT', 'SEARCH', 'VIEW_CATEGORY',
                            'ADD_TO_CART', 'ADD_TO_WISHLIST',
                            'PURCHASE', 'REVIEW', 'REMOVE_FROM_CART'
                        )),
    product_id      UUID        REFERENCES products(id) ON DELETE SET NULL,
    category_id     UUID        REFERENCES categories(id) ON DELETE SET NULL,
    -- metadata: search_query, search_results_count, session_id
    metadata        JSONB,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
-- Indexes:
-- idx_user_events_user_id
-- idx_user_events_user_event_type (user_id, event_type)
-- idx_user_events_user_product (user_id, product_id)
-- idx_user_events_created_at (data cleanup, recent events)
-- COMPOSITE: idx_user_events_scoring (user_id, event_type, created_at DESC)
--   → dùng cho recommendation score calculation

-- Tại sao product_id/category_id là column thay vì JSONB?
-- Vì đây là foreign key thực sự, cần JOIN với products/categories
-- JSONB dùng cho: search_query, filters, extra context → ít cấu trúc

-- Data Retention:
-- Giữ events trong 6 tháng cho recommendation
-- Sau 6 tháng archive hoặc delete (đề xuất: schedule cleanup trong đồ án)
```

**`user_preference_snapshots` — Materialized Preference:**
```sql
CREATE TABLE user_preference_snapshots (
    id                      UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                 UUID        NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    -- category_scores: {"uuid-cat1": 8.5, "uuid-cat2": 3.2}
    category_scores         JSONB       NOT NULL DEFAULT '{}',
    -- brand_scores: {"uuid-brand1": 5.0}
    brand_scores            JSONB       NOT NULL DEFAULT '{}',
    -- tag_scores: {"uuid-tag-streetwear": 9.0, "uuid-tag-sneaker": 7.5}
    tag_scores              JSONB       NOT NULL DEFAULT '{}',
    avg_price_min           DECIMAL(12,2),
    avg_price_max           DECIMAL(12,2),
    preferred_price_center  DECIMAL(12,2),
    computed_at             TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
-- TẠI SAO JSONB ở đây?
-- Số lượng categories/brands/tags không cố định
-- Schema-less là lợi thế ở đây
-- Không cần query từng field riêng lẻ → đọc cả blob
-- Index: idx_user_preference_user_id (unique)
```

### 5.3 Normalization vs Denormalization Decisions

| Quyết định | Bảng | Lý do |
|-----------|------|-------|
| **Normalize** | `users`, `roles`, `user_roles` | Dữ liệu master, thay đổi độc lập |
| **Normalize** | `products`, `product_variants` | Variant có price/stock riêng |
| **Normalize** | `categories` (self-join) | Hỗ trợ cây danh mục |
| **Denormalize** | `order_items` (product snapshot) | Immutable history, tránh broken reference |
| **Denormalize** | `orders` (address snapshot) | Address có thể bị xóa, order history phải bất biến |
| **Denormalize** | `products.avg_rating`, `total_sold` | Cache aggregate, tránh COUNT query mỗi lần load |
| **Denormalize JSONB** | `user_preference_snapshots` | Schema dynamic, read-heavy, không JOIN |

### 5.4 Index Strategy

**Nguyên tắc indexing:**
1. Index primary search filters (WHERE clause)
2. Index JOIN columns (FK thường xuyên JOIN)
3. Index ORDER BY columns trên bảng lớn
4. Composite index: most-selective column first
5. KHÔNG index cột có cardinality thấp (status với 3 giá trị → thường table scan nhanh hơn)

**Các index quan trọng nhất:**

```sql
-- Product browsing (query phổ biến nhất)
CREATE INDEX idx_products_status_category ON products(status, category_id);
CREATE INDEX idx_products_status_brand ON products(status, brand_id);
CREATE INDEX idx_products_status_price ON products(status, base_price);
CREATE INDEX idx_products_trending ON products(total_sold DESC) WHERE status = 'ACTIVE';
CREATE INDEX idx_products_new ON products(created_at DESC) WHERE status = 'ACTIVE';

-- Inventory (hot path khi checkout)
CREATE UNIQUE INDEX idx_inventory_variant ON inventory(variant_id);

-- Order queries
CREATE INDEX idx_orders_user_status ON orders(user_id, status);
CREATE INDEX idx_orders_status_date ON orders(status, ordered_at DESC);

-- User events (recommendation engine query)
CREATE INDEX idx_events_user_type_date ON user_events(user_id, event_type, created_at DESC);
CREATE INDEX idx_events_product ON user_events(product_id) WHERE product_id IS NOT NULL;

-- Review
CREATE INDEX idx_reviews_product_status ON reviews(product_id, status);
CREATE UNIQUE INDEX idx_reviews_user_product ON reviews(user_id, product_id);
```

### 5.5 Query Tối Ưu Quan Trọng

**Q1: Load Product List (Browse)**
```sql
-- Vấn đề N+1: Khi load list products, cần category + brand + inventory
-- Giải pháp: JOIN + LEFT JOIN (không lazy load N+1)
SELECT p.*, c.name cat_name, b.name brand_name,
       COUNT(DISTINCT pv.id) variant_count,
       MIN(pv.price) min_price, MAX(pv.price) max_price,
       SUM(CASE WHEN i.quantity - i.reserved_quantity > 0 THEN 1 ELSE 0 END) in_stock_count
FROM products p
JOIN categories c ON p.category_id = c.id
JOIN brands b ON p.brand_id = b.id
LEFT JOIN product_variants pv ON pv.product_id = p.id AND pv.is_active = true
LEFT JOIN inventory i ON i.variant_id = pv.id
WHERE p.status = 'ACTIVE' AND p.category_id = ?
GROUP BY p.id, c.name, b.name
ORDER BY p.created_at DESC
LIMIT 20 OFFSET ?;
```

**Q2: Recommendation Score Query (Core)**

Query triển khai phải hard filter product không `ACTIVE` hoặc hết tồn kho trước khi scoring, chuẩn hóa năm signal về `0..1`, rồi áp dụng duy nhất công thức tại §6.3. Inventory không được biểu diễn bằng multiplier; kết quả sắp xếp theo `final_score` giảm dần và lấy Top N.

---

## 6. Recommendation System Design

### 6.1 Event Tracking — Events được chọn

| Event | Weight | Lý do |
|-------|--------|-------|
| `VIEW_PRODUCT` | 1 | Thấp — passive, dễ xảy ra ngẫu nhiên |
| `SEARCH` | 0.5 | Rất thấp — search intent chưa chắc là interest |
| `ADD_TO_CART` | 3 | Cao — intent rõ ràng |
| `ADD_TO_WISHLIST` | 4 | Cao hơn cart — muốn nhưng chưa mua |
| `PURCHASE` | 6 | Cao nhất — strong signal |
| `REVIEW` | 5 | Cao — đã dùng, có opinion |
| `REMOVE_FROM_CART` | -1 | Negative signal (optional) |

**Events KHÔNG tracking:** VIEW_CATEGORY (quá rộng, ít value), SEARCH (lưu vào metadata của VIEW_PRODUCT khi click từ search)

### 6.2 User Preference Profile

**Cách tính User Preference:**

```
Bước 1: Lấy user_events của user (90 ngày gần nhất)

Bước 2: Tính Category Score cho mỗi category
    category_score[cat_id] = Σ (event_weight * time_decay_factor)
    time_decay_factor = e^(-λ * days_ago) với λ = 0.01
    → Event hôm qua: decay ≈ 0.99
    → Event 30 ngày trước: decay ≈ 0.74
    → Event 90 ngày trước: decay ≈ 0.41

Bước 3: Chuẩn hóa các score cần dùng về thang 0..1
    normalized_score = raw_score / max_raw_score

Bước 4: Lưu vào user_preference_snapshots

Bước 5: `PreferenceComputationService` tính lại snapshot
    → `@Scheduled` gọi mỗi 6 giờ cho batch user
    → Admin endpoint gọi đồng bộ cho một user khi cần demo/vận hành
    → Chỉ đọc user_events và UPSERT user_preference_snapshots
```

**Tính Price Preference:**
```
Lấy tất cả variants của products user đã PURCHASE/ADD_TO_CART
avg_price_center = mean(prices)
avg_price_min = percentile_25(prices)
avg_price_max = percentile_75(prices)

→ Dùng để xác định priceMatchMultiplier khi tính final_score
```

### 6.3 Recommendation Algorithm

**Công thức scoring chuẩn duy nhất:**

```
score = 0.30 × categoryMatch
      + 0.20 × brandMatch
      + 0.20 × interaction
      + 0.15 × popularity
      + 0.15 × rating

final_score = score × priceMatchMultiplier × recentContextBoost
```

Năm thành phần `categoryMatch`, `brandMatch`, `interaction`, `popularity` và `rating` đều được chuẩn hóa về `0..1` trước khi nhân trọng số. `recentContextBoost = 1.3` khi category của product thuộc 5 lượt xem gần nhất trong 1 giờ, ngược lại bằng `1.0`; đây là multiplier của `final_score`. Product không `ACTIVE` hoặc hết tồn kho khả dụng bị loại bằng hard filter trước khi scoring; inventory không nằm trong công thức.

### 6.4 Cold Start Strategy

```
CASE 1: Guest (chưa login)
    → Chỉ trả product ACTIVE còn hàng từ rec:trending, TTL 15 phút

CASE 2: Customer chưa có behavior data hoặc preference snapshot
    → Dùng cùng rec:trending, TTL 15 phút

CASE 3: Customer đã có preference snapshot
    → Candidate Generation → Hard Filter → Scoring → Re-ranking → Cache → Return
```

Không có onboarding preference, partial personalization, best-seller hoặc new arrivals trong fallback recommendation.

### 6.5 Luồng xử lý Recommendation

Customer đã có preference snapshot được kiểm tra cache `rec:{userId}` trước; khi cache miss, hệ thống tạo candidate, hard filter sản phẩm không hợp lệ hoặc hết hàng, áp dụng công thức scoring chuẩn, re-ranking và cache kết quả trong 30 phút. Guest và Customer cold-start đi thẳng tới `rec:trending` với TTL 15 phút. Behavior event mới không xóa cache; ngoại lệ là Admin recompute một User, khi đó `rec:{userId}` bị xóa sau commit để request kế tiếp phản ánh snapshot mới.

Snapshot chỉ được tính từ `user_events`: theo lịch 6 giờ hoặc chạy ngay cho một User qua `POST /api/v1/admin/recommendations/users/{userId}/recompute`. Hai trigger dùng chung `PreferenceComputationService`, tạo cùng cấu trúc snapshot chuẩn hóa; endpoint yêu cầu `ROLE_ADMIN`, chạy đồng bộ và idempotent. Request personalized kế tiếp luôn dùng cùng `WeightedScoringEngine` và công thức chuẩn tại §6.3, bất kể snapshot vừa được scheduler hay Admin cập nhật. `recommendation_logs` là nhánh Should Have độc lập dành cho impression/click của Customer, không block core response và không làm input cho snapshot, candidate hoặc scoring; Guest không được ghi vào bảng này.

### 6.6 Similar Products (Product Detail Page)

```
Similar Products cho product P:
    WHERE category_id = P.category_id
      AND status = 'ACTIVE'
      AND id != P.id
      AND base_price BETWEEN P.base_price * 0.7 AND P.base_price * 1.3
    ORDER BY
        (CASE WHEN brand_id = P.brand_id THEN 1 ELSE 0 END) DESC,
        (CASE WHEN gender = P.gender THEN 1 ELSE 0 END) DESC,
        avg_rating DESC
    LIMIT 8
```

---

## 7. Order and Inventory Design

### 7.1 Checkout Sequence Diagram

```plantuml
@startuml
skinparam shadowing false

actor Customer as C
participant OrderController as API
participant CheckoutService as SVC
database PostgreSQL as DB
queue RabbitMQ as MQ
database Redis as CACHE

C -> API: POST /api/v1/orders/checkout
API -> SVC: checkout(userId, CheckoutRequest)

note over SVC,DB: @Transactional(isolation = REPEATABLE_READ)

SVC -> DB: SELECT cart + cart_items (WITH JOIN variants)
DB --> SVC: CartData

SVC -> SVC: Validate cart not empty

loop For each CartItem
    SVC -> DB: SELECT * FROM inventory\nWHERE variant_id = ?\nFOR UPDATE  [PESSIMISTIC LOCK]
    DB --> SVC: Inventory row (locked)
    SVC -> SVC: available = quantity - reserved
    alt available < requested
        SVC -> DB: ROLLBACK
        SVC --> API: throw InsufficientStockException
        API --> C: 409 Conflict "Sản phẩm [X] không đủ hàng"
    else available >= requested
        SVC -> DB: UPDATE inventory SET reserved_quantity = reserved_quantity + ?
    end
end

SVC -> SVC: Calculate subtotal, shipping, discount
SVC -> SVC: Generate order_number (FS-YYYYMMDD-NNNNN)
SVC -> DB: INSERT INTO orders (...)
SVC -> DB: INSERT INTO order_items (...) [with product snapshots]
SVC -> DB: DELETE FROM cart_items WHERE cart_id = ?
SVC -> DB: COMMIT

note over SVC: Transaction committed ✓

SVC -> SVC: publishEvent(OrderCreatedEvent)

SVC --> MQ: Publish order.created message (async after commit)

SVC --> API: OrderResponse
API --> C: 201 Created { orderId, orderNumber, status: PENDING }
@enduml
```

### 7.2 Inventory Concurrency Strategy

**Vấn đề:** Stock = 1, User A và User B cùng checkout.

**So sánh giải pháp:**

| Giải pháp | Cơ chế | Pros | Cons | Phù hợp đồ án? |
|-----------|--------|------|------|----------------|
| **Optimistic Locking** | Version field, retry on conflict | Throughput cao | Retry logic phức tạp, UX xấu nếu nhiều retry | Phù hợp khi conflict rate thấp |
| **Pessimistic Locking** | `SELECT FOR UPDATE` | Đơn giản, chắc chắn, dễ test | Lock contention cao volume | ✅ **Chọn cho đồ án** |
| **Atomic SQL Update** | `UPDATE SET qty = qty - 1 WHERE qty >= 1` | Rất nhanh | Không đọc được current value trước | Phù hợp high-concurrency |

**Quyết định: Pessimistic Locking (`SELECT FOR UPDATE`)**

Lý do:
- Đồ án không có traffic cao → lock contention không phải vấn đề
- Dễ hiểu, dễ demo, dễ test
- Tránh lost update một cách chắc chắn
- Dễ giải thích trong báo cáo

**Implementation:**

```java
// InventoryRepository.java
@Query(value = "SELECT * FROM inventory WHERE variant_id = :variantId FOR UPDATE",
       nativeQuery = true)
Optional<Inventory> findByVariantIdForUpdate(@Param("variantId") UUID variantId);

// CheckoutService.java
@Transactional(isolation = Isolation.REPEATABLE_READ)
public OrderResponse checkout(UUID userId, CheckoutRequest request) {
    for (CartItemData item : cartItems) {
        // Pessimistic lock — row bị lock đến khi transaction commit/rollback
        Inventory inv = inventoryRepo.findByVariantIdForUpdate(item.getVariantId())
            .orElseThrow(() -> new ResourceNotFoundException("Inventory not found"));

        int available = inv.getQuantity() - inv.getReservedQuantity();
        if (available < item.getQuantity()) {
            throw new InsufficientStockException(item.getVariantId(), available);
        }
        inv.setReservedQuantity(inv.getReservedQuantity() + item.getQuantity());
        inventoryRepo.save(inv);
    }
    // ... create order, order items ...
    // ... clear cart ...
    // COMMIT → locks released
}
```

### 7.3 Transaction Boundary

```
Transaction scope: Bắt đầu khi vào checkout(), kết thúc khi commit

INSIDE transaction:
    ✅ SELECT FOR UPDATE inventory
    ✅ Update reserved_quantity
    ✅ Create orders record
    ✅ Create order_items records
    ✅ Delete cart_items

OUTSIDE transaction (sau khi commit):
    ✅ Publish ApplicationEvent → RabbitMQ
    ✅ Log user event (ADD_TO_CART → PURCHASE transition)
```

### 7.4 Inventory Release khi Order huỷ / thất bại

```
Khi Order CANCELLED:
    @Transactional
    → SELECT FOR UPDATE inventory (từng variant)
    → reserved_quantity -= cancelled_quantity
    → quantity không thay đổi (hàng quay lại available)
    → order.status = CANCELLED
    → OrderStatusHistory insert

Khi Order DELIVERED/COMPLETED (xác nhận đã giao):
    → reserved_quantity -= delivered_quantity
    → quantity -= delivered_quantity
    (thực sự xuất kho)

Isolation Level: REPEATABLE_READ
    → Tránh non-repeatable reads trong checkout
    → PostgreSQL default là READ COMMITTED
    → Với REPEATABLE_READ, đảm bảo snapshot nhất quán
```

### 7.5 Order Number Generation

```java
// Không dùng UUID cho order_number (không thân thiện)
// Format: FS-20250823-00001

@Service
public class OrderNumberGenerator {
    @Autowired private RedisTemplate redisTemplate;

    public String generate() {
        String dateStr = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String key = "order:seq:" + dateStr;
        Long seq = redisTemplate.opsForValue().increment(key);
        if (seq == 1) {
            redisTemplate.expire(key, Duration.ofDays(2));
        }
        return String.format("FS-%s-%05d", dateStr, seq);
    }
}
```

### 7.6 Idempotency

Trong scope đồ án, **không implement Idempotency Key** đầy đủ. Thay vào đó:
- Frontend disable checkout button sau khi submit
- Backend check: nếu cart đã empty → return existing order nếu có trong 5 phút gần nhất

---

## 8. Redis Design

### 8.1 Use Cases

| Use Case | Key Pattern | TTL | Invalidation |
|----------|-------------|-----|--------------|
| Product Detail | `product:{slug}` | 10 phút | Khi Admin update product |
| Recommendation | `rec:{userId}` | 30 phút | TTL-based; Admin recompute xóa đúng key sau commit |
| Trending fallback | `rec:trending` | 15 phút | TTL-based |
| Active Coupons | `coupon:active` | 10 phút | Khi Admin CRUD coupon |
| Notification Unread | `notif:unread:{userId}` | 5 phút | Khi read/create notification |
| Auth Rate Limit | `ratelimit:auth:{ip}` | 1 phút | Tự expire |

> Đây là toàn bộ scope Redis chuẩn. Cart, session context, order sequence, token blacklist, category/brand list và product-list pages không có key riêng trong baseline hiện tại.

### 8.2 Cache Strategy: Cache-Aside

```
READ:
    1. Check Redis cache
    2. Cache miss → Query DB
    3. Store in Redis với TTL
    4. Return data

WRITE (Admin update product):
    1. Update DB (transaction)
    2. Invalidate/Delete Redis key
    3. Next read sẽ warm cache lại

TẠI SAO cache-aside thay vì write-through?
    → Đơn giản hơn, không cần distributed transaction
    → Eventual consistency chấp nhận được (product detail không cần real-time)
    → Dễ debug và reason about
```

### 8.3 Cache Key Design

| Key pattern | TTL | Ownership |
|-------------|-----|-----------|
| `rec:{userId}` | 30 phút | Recommendation |
| `rec:trending` | 15 phút | Recommendation |
| `product:{slug}` | 10 phút | Catalog |
| `coupon:active` | 10 phút | Promotion |
| `notif:unread:{userId}` | 5 phút | Notification |
| `ratelimit:auth:{ip}` | 1 phút | Auth |

Đây là danh mục Redis đóng theo `architecture/02-high-level-architecture.md`; không cache cart/session hoặc danh sách catalog tùy biến trong phạm vi hiện tại.

### 8.4 Cache Invalidation Strategy

- `product:{slug}` bị xóa khi Admin cập nhật hoặc vô hiệu hóa đúng Product đó.
- `coupon:active` bị xóa khi cấu hình coupon thay đổi.
- `notif:unread:{userId}` bị xóa khi tạo thông báo hoặc đánh dấu đã đọc.
- `rec:{userId}` không bị xóa khi có behavior event mới và bình thường hết hạn theo TTL 30 phút; Admin recompute xóa đúng key này sau khi cập nhật snapshot thành công.
- `rec:trending` chỉ hết hạn theo TTL 15 phút; khi cache miss thì query PostgreSQL và ghi cache lại.

### 8.5 Rate Limiting

```java
// Áp dụng cho: /auth/login, /auth/register, /auth/verification/resend, /auth/forgot-password
// Giới hạn: 5 attempts / minute / IP

@Component
public class RateLimitInterceptor implements HandlerInterceptor {

    @Autowired private RedisTemplate<String, Integer> redisTemplate;

    private static final int MAX_ATTEMPTS = 5;
    private static final long WINDOW_SECONDS = 60;

    @Override
    public boolean preHandle(HttpServletRequest req, ...) {
        String ip = getClientIp(req);
        String endpoint = req.getRequestURI();
        String key = CacheKeys.rateLimit(ip, endpoint);

        Long count = redisTemplate.opsForValue().increment(key);
        if (count == 1) {
            redisTemplate.expire(key, Duration.ofSeconds(WINDOW_SECONDS));
        }
        if (count > MAX_ATTEMPTS) {
            throw new RateLimitExceededException("Too many requests");
        }
        return true;
    }
}
```

---

## 9. RabbitMQ Design

### 9.1 Scope (Đã đánh giá)

**Scope đã chốt:**

| Event | Có hay không | Consumer |
|-------|-------------|---------|
| `auth.email.verification.requested` | Có | EmailConsumer |
| `auth.password.reset.requested` | Có | EmailConsumer |
| `order.created` | Có | EmailConsumer + NotificationConsumer |
| `order.status.changed` | Có | EmailConsumer + NotificationConsumer |
| `payment.completed` | Có | NotificationConsumer + RecommendationConsumer |
| `auth.password.changed` | Có | EmailConsumer |
| `review.created` | Có | NotificationConsumer |

### 9.2 Exchange, Queue, Routing Key Design

```
Exchange: fashionshop.events (type: TOPIC)

Queues:
├── fashionshop.email.queue
│   Routing keys: auth.email.verification.requested, auth.password.reset.requested,
│                 auth.password.changed, order.created, order.status.changed
│   Consumer: EmailConsumer
│
├── fashionshop.notification.queue
│   Routing keys: order.created, order.status.changed, payment.completed, review.created
│   Consumer: NotificationConsumer (DB notification)
│
└── fashionshop.recommendation.queue
    Routing keys: payment.completed
    Consumer: RecommendationConsumer (behavior logging side effect)

Dead Letter Exchange: fashionshop.dlx (type: DIRECT)
Dead Letter Queue: fashionshop.dead.queue
```

### 9.3 RabbitMQ Config (Java)

```java
@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE = "fashionshop.events";
    public static final String DLX = "fashionshop.dlx";

    // Queues
    public static final String EMAIL_QUEUE = "fashionshop.email.queue";
    public static final String NOTIFICATION_QUEUE = "fashionshop.notification.queue";
    public static final String RECOMMENDATION_QUEUE = "fashionshop.recommendation.queue";
    public static final String DEAD_QUEUE = "fashionshop.dead.queue";

    // Routing Keys
    public static final String RK_ORDER_CREATED = "order.created";
    public static final String RK_ORDER_STATUS = "order.status.changed";
    public static final String RK_PAYMENT_COMPLETED = "payment.completed";
    public static final String RK_PASSWORD_CHANGED = "auth.password.changed";
    public static final String RK_EMAIL_VERIFICATION = "auth.email.verification.requested";
    public static final String RK_PASSWORD_RESET = "auth.password.reset.requested";
    public static final String RK_REVIEW_CREATED = "review.created";

    @Bean TopicExchange eventExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean DirectExchange dlx() {
        return new DirectExchange(DLX, true, false);
    }

    @Bean Queue emailQueue() {
        return QueueBuilder.durable(EMAIL_QUEUE)
            .withArgument("x-dead-letter-exchange", DLX)
            .withArgument("x-dead-letter-routing-key", "dead")
            .withArgument("x-message-ttl", 300000) // 5 min TTL
            .build();
    }

    @Bean Queue notificationQueue() {
        return QueueBuilder.durable(NOTIFICATION_QUEUE)
            .withArgument("x-dead-letter-exchange", DLX)
            .build();
    }

    @Bean Queue auditQueue() {
        return QueueBuilder.durable(AUDIT_QUEUE).build();
    }

    @Bean Queue deadQueue() {
        return QueueBuilder.durable(DEAD_QUEUE).build();
    }

    // Bindings
    @Bean Binding emailOrderCreated(Queue emailQueue, TopicExchange exchange) {
        return BindingBuilder.bind(emailQueue).to(exchange).with(RK_ORDER_CREATED);
    }
    @Bean Binding emailVerification(Queue emailQueue, TopicExchange exchange) {
        return BindingBuilder.bind(emailQueue).to(exchange).with(RK_EMAIL_VERIFICATION);
    }
    @Bean Binding emailPasswordReset(Queue emailQueue, TopicExchange exchange) {
        return BindingBuilder.bind(emailQueue).to(exchange).with(RK_PASSWORD_RESET);
    }
    // ... bindings cho các routing key còn lại ...
}
```

### 9.4 Failure Handling Strategy

**Vấn đề: DB commit thành công nhưng RabbitMQ publish thất bại**

**Quyết định: Application-level Retry + Eventual Consistency**

```
Phương án chọn:
    CheckoutService.checkout()
        → COMMIT transaction
        → try { publishToRabbitMQ() }
          catch (Exception) {
              // Log warning
              // Retry 3 lần với exponential backoff
              // Nếu vẫn thất bại → log ERROR (Ops alert)
              // Email sẽ không được gửi, nhưng ORDER đã được tạo
              // User có thể kiểm tra trong Order History
          }

Tại sao không dùng Transactional Outbox?
    → Outbox Pattern yêu cầu polling table + scheduler
    → Tăng độ phức tạp đáng kể
    → Cho đồ án 15 tuần → eventual consistency đơn giản là đủ
    → Mark là NICE TO HAVE trong scope reduction

Consumer Retry:
    @RabbitListener(queues = EMAIL_QUEUE)
    @Retryable(maxAttempts = 3, backoff = @Backoff(delay = 2000, multiplier = 2))
    public void handleOrderCreated(OrderCreatedMessage msg) {
        emailService.sendOrderConfirmation(msg);
    }
    // Sau 3 lần retry thất bại → message vào Dead Letter Queue

Email delivery invariant:
    - `auth.email.verification.requested` là email duy nhất được phép gửi khi
      `users.email_verified_at IS NULL`.
    - Mọi email nghiệp vụ khác phải kiểm tra `email_verified_at IS NOT NULL`
      tại consumer trước khi gọi Brevo SMTP.
    - SMTP endpoint: smtp-relay.brevo.com:587, STARTTLS; credential lấy từ env.
```

### 9.5 Message DTO Schema

```java
// OrderCreatedMessage.java
public record OrderCreatedMessage(
    UUID orderId,
    String orderNumber,
    UUID userId,
    String userEmail,
    String userName,
    List<OrderItemInfo> items,
    BigDecimal totalAmount,
    String shippingAddress,
    Instant createdAt
) {}

// SecurityEventMessage.java
public record SecurityEventMessage(
    String eventType,       // LOGIN_FAILED, SUSPICIOUS_ACTIVITY
    UUID userId,            // nullable
    String ipAddress,
    String userAgent,
    Map<String, Object> metadata,
    Instant occurredAt
) {}
```

---

## 10. Security Design

### 10.1 Threat Model Cơ Bản

| Threat | Attack Vector | Mitigations |
|--------|--------------|-------------|
| **Credential theft** | Brute force login | Rate limiting + BCrypt hash |
| **Session hijack** | Token interception | Short-lived JWT + HTTPS |
| **Privilege escalation** | Modifying JWT | JWT signature verification |
| **SQL Injection** | Malicious input | JPA + parameterized queries |
| **XSS** | Injecting scripts | React escapes by default; API returns JSON not HTML |
| **CSRF** | Cross-site form submit | JWT (không dùng cookies) → CSRF ít relevant |
| **Data exposure** | Verbose error messages | Global handler masks internal errors |
| **Mass assignment** | Extra fields in request | DTO với @Valid, không dùng Entity làm request |
| **Broken Access Control** | Access other user's data | Check userId trong service layer |

### 10.2 Authentication Flow

```
REGISTER:
    Input: email, username, password, fullName
    → Validate format + uniqueness
    → BCrypt hash password (strength=12)
    → Save user với status=ACTIVE, email_verified_at=NULL
    → Assign ROLE_CUSTOMER
    → Generate random token 256-bit; chỉ lưu SHA-256 hash, expire sau 24 giờ
    → Publish auth.email.verification.requested lên RabbitMQ
    → EmailConsumer gửi link qua Brevo SMTP
    → Return 201 { verificationRequired: true } (không auto-login)

VERIFY EMAIL:
    User mở /verify-email?token=... trên React
    → React chỉ hiển thị trang xác nhận; không gọi backend tự động khi vừa mở link
    → User bấm Xác nhận
    → POST /auth/verify-email { token }
    → Hash token rồi kiểm tra tồn tại, chưa dùng, chưa hết hạn
    → Set users.email_verified_at=NOW(), vô hiệu tất cả token verification của user
    → Return 200; user vẫn phải login riêng

RESEND VERIFICATION:
    POST /auth/verification/resend { email }
    → Rate limit; trả response chung để không lộ tài khoản
    → Nếu user tồn tại và chưa verify: vô hiệu token cũ, tạo token mới hạn 24 giờ
    → Publish auth.email.verification.requested

LOGIN:
    Input: email + password
    → Load UserDetails by email
    → BCrypt.matches(inputPw, storedHash)
    → Nếu email_verified_at=NULL: trả 403 EMAIL_NOT_VERIFIED, không cấp token
    → Generate JWT Access Token (15 phút expire)
    → Generate Refresh Token (7 ngày expire, lưu hash vào DB)
    → Merge Guest session events nếu request có sessionId
    → Return { accessToken, refreshToken, expiresIn }

GOOGLE LOGIN:
    → Backend verify Google ID token và bắt buộc email_verified=true
    → Tạo/cập nhật local user với email_verified_at=NOW()
    → Merge Guest session events nếu request có sessionId
    → Cấp token; không dùng luồng verification email nội bộ

CLEANUP:
    Scheduled job xóa user email_verified_at=NULL đã tạo quá 7 ngày
    → FK ON DELETE CASCADE xóa verification token và dữ liệu auth liên quan

JWT PAYLOAD (không nhạy cảm):
    { "sub": "userId", "email": "user@...", "roles": ["ROLE_CUSTOMER"], "iat": ..., "exp": ... }

REFRESH TOKEN FLOW:
    POST /auth/refresh { refreshToken }
    → Lookup token hash in DB
    → Check: not revoked, not expired, user active
    → Rotate: mark old token revoked, issue new pair
    → Return new { accessToken, refreshToken }

LOGOUT:
    POST /auth/logout
    → Revoke refresh token (is_revoked = true)
    → Client xóa tokens khỏi localStorage
    → (Optional) Blacklist access token trong Redis đến lúc expire
```

### 10.3 Authorization — RBAC

```
Roles:
    ROLE_CUSTOMER — khách hàng đã đăng nhập
    ROLE_ADMIN — quản trị viên

Spring Security Config:
    /api/v1/auth/**         → permitAll
    /api/v1/products/**     → permitAll (GET), ADMIN (POST/PUT/DELETE)
    /api/v1/orders/**       → CUSTOMER + ADMIN
    /api/v1/admin/**        → ADMIN only
    /api/v1/cart/**         → CUSTOMER
    /api/v1/wishlist/**     → CUSTOMER
    /api/v1/profile/**      → CUSTOMER

Resource Ownership Check (service layer):
    // User chỉ được xem order của chính mình
    if (!order.getUserId().equals(currentUserId) && !isAdmin) {
        throw new AccessDeniedException("Access denied");
    }
```

### 10.4 API Security Checklist

```
✅ Input validation: @Valid + Bean Validation trên tất cả request DTOs
✅ DTO pattern: Entity không bao giờ làm request body
✅ Global Exception Handler: không leak stack trace
✅ CORS: chỉ allow origin của frontend (cấu hình qua env var)
✅ Security headers: X-Content-Type-Options, X-Frame-Options, Cache-Control (Spring Security defaults)
✅ Rate limiting: /auth/login, /auth/register, /auth/verification/resend, /auth/forgot-password
✅ HTTPS: enforce trong production Docker
✅ Parameterized queries: JPA + Spring Data (KHÔNG string concat SQL)
✅ Không log sensitive data: không log password, không log full JWT
✅ Password policy: min 8 chars, validation ở DTO
✅ Refresh token rotation: mỗi lần refresh → issue new pair, revoke old
✅ Link verify không tự gọi POST khi page load, tránh mail scanner xác minh hộ user
✅ Token verify 256-bit, lưu SHA-256 hash, dùng một lần, TTL 24 giờ; resend vô hiệu token cũ
✅ Password login từ chối user chưa verify; cleanup user chưa verify sau 7 ngày
```

### 10.5 Forgot Password Flow

```
1. POST /auth/forgot-password { email }
   → Rate limit: 3 requests/hour/email
   → Lookup user by email (không reveal nếu email tồn tại hay không → same response)
   → Chỉ xử lý nếu user đã có email_verified_at; user chưa verify vẫn nhận response chung
   → Generate secure random token (256-bit)
   → Hash và lưu vào DB (reset_password_tokens table) với expire = 15 phút
   → Publish auth.password.reset.requested → RabbitMQ → EmailConsumer gửi link qua Brevo SMTP
   → Response: 200 OK "Nếu email tồn tại, bạn sẽ nhận được link..."

2. POST /auth/reset-password { token, newPassword }
   → Validate token: tồn tại, chưa dùng, chưa expire
   → BCrypt hash newPassword
   → Update user.password_hash
   → Mark token used
   → Revoke tất cả refresh_tokens của user
   → Publish PasswordChangedEvent → Email notification
```

### 10.6 Secrets Management

```
.env file (không commit vào Git):
    DB_URL=jdbc:postgresql://postgres:5432/fashionshop
    DB_USERNAME=fashionshop_user
    DB_PASSWORD=strong_password_here
    JWT_SECRET=base64_encoded_256bit_secret
    REDIS_PASSWORD=redis_pass
    RABBITMQ_PASSWORD=mq_pass
    CLOUDINARY_API_KEY=...
    CLOUDINARY_API_SECRET=...
    MAIL_HOST=smtp-relay.brevo.com
    MAIL_PORT=587
    MAIL_USERNAME=brevo_smtp_login
    MAIL_PASSWORD=brevo_smtp_key
    MAIL_FROM=no-reply@example.com
    FRONTEND_BASE_URL=http://localhost:3000

.gitignore:
    .env
    *.env.local
    application-secret.properties

Docker: sử dụng env_file trong docker-compose.yml
```

---

## 11. Frontend Architecture

### 11.1 Feature Structure

```
src/
├── features/
│   ├── auth/
│   │   ├── pages/LoginPage.tsx
│   │   ├── pages/RegisterPage.tsx
│   │   ├── pages/VerifyEmailPage.tsx
│   │   ├── pages/ForgotPasswordPage.tsx
│   │   ├── components/LoginForm.tsx
│   │   └── hooks/useAuth.ts
│   │
│   ├── home/
│   │   ├── pages/HomePage.tsx
│   │   └── components/
│   │       ├── HeroBanner.tsx
│   │       ├── PopularProducts.tsx
│   │       ├── TrendingProducts.tsx
│   │       ├── NewArrivals.tsx
│   │       └── PersonalizedSection.tsx   (authenticated only)
│   │
│   ├── catalog/
│   │   ├── pages/ProductListPage.tsx
│   │   ├── pages/ProductDetailPage.tsx
│   │   ├── components/
│   │   │   ├── ProductCard.tsx
│   │   │   ├── ProductGrid.tsx
│   │   │   ├── FilterPanel.tsx
│   │   │   ├── SortBar.tsx
│   │   │   ├── ProductImages.tsx
│   │   │   ├── VariantSelector.tsx
│   │   │   └── SimilarProducts.tsx
│   │   └── hooks/useProducts.ts
│   │
│   ├── search/
│   │   ├── pages/SearchResultPage.tsx
│   │   └── components/SearchBar.tsx
│   │
│   ├── cart/
│   │   ├── pages/CartPage.tsx
│   │   ├── components/
│   │   │   ├── CartItem.tsx
│   │   │   └── CartSummary.tsx
│   │   └── hooks/useCart.ts
│   │
│   ├── wishlist/
│   │   ├── pages/WishlistPage.tsx
│   │   └── components/WishlistItem.tsx
│   │
│   ├── checkout/
│   │   ├── pages/CheckoutPage.tsx
│   │   └── components/
│   │       ├── CheckoutForm.tsx
│   │       ├── AddressSelector.tsx
│   │       ├── OrderSummary.tsx
│   │       └── PaymentMethod.tsx
│   │
│   ├── orders/
│   │   ├── pages/OrderHistoryPage.tsx
│   │   ├── pages/OrderDetailPage.tsx
│   │   └── components/OrderStatusBadge.tsx
│   │
│   ├── profile/
│   │   ├── pages/ProfilePage.tsx
│   │   ├── pages/AddressPage.tsx
│   │   └── pages/ChangePasswordPage.tsx
│   │
│   ├── review/
│   │   └── components/ReviewSection.tsx
│   │
│   └── admin/
│       ├── pages/
│       │   ├── DashboardPage.tsx
│       │   ├── ProductManagePage.tsx
│       │   ├── ProductFormPage.tsx
│       │   ├── CategoryManagePage.tsx
│       │   ├── BrandManagePage.tsx
│       │   ├── InventoryManagePage.tsx
│       │   ├── OrderManagePage.tsx
│       │   └── UserManagePage.tsx
│       └── components/
│           ├── AdminLayout.tsx
│           ├── StatCard.tsx
│           └── RecomputePreferenceButton.tsx
│
├── shared/
│   ├── components/
│   │   ├── Navbar.tsx
│   │   ├── Footer.tsx
│   │   ├── Pagination.tsx
│   │   ├── LoadingSpinner.tsx
│   │   ├── EmptyState.tsx
│   │   └── ProtectedRoute.tsx
│   ├── hooks/
│   │   ├── useAuth.ts
│   │   └── useNotification.ts
│   └── types/
│       ├── product.types.ts
│       ├── order.types.ts
│       └── user.types.ts
│
├── api/
│   ├── client.ts           (axios instance + interceptors)
│   ├── auth.api.ts
│   ├── products.api.ts
│   ├── cart.api.ts
│   ├── orders.api.ts
│   └── recommendation.api.ts
│
├── store/
│   ├── authSlice.ts         (Redux Toolkit hoặc Zustand)
│   └── cartSlice.ts
│
└── router/
    └── AppRouter.tsx
```

### 11.2 Routes

```typescript
// AppRouter.tsx
const routes = [
    // Public
    { path: "/",               element: <HomePage /> },
    { path: "/products",       element: <ProductListPage /> },
    { path: "/products/:slug", element: <ProductDetailPage /> },
    { path: "/search",         element: <SearchResultPage /> },
    { path: "/login",          element: <LoginPage /> },
    { path: "/register",       element: <RegisterPage /> },
    { path: "/verify-email",   element: <VerifyEmailPage /> },
    { path: "/forgot-password",element: <ForgotPasswordPage /> },

    // Protected — CUSTOMER
    { path: "/cart",           element: <ProtectedRoute><CartPage /></ProtectedRoute> },
    { path: "/wishlist",       element: <ProtectedRoute><WishlistPage /></ProtectedRoute> },
    { path: "/checkout",       element: <ProtectedRoute><CheckoutPage /></ProtectedRoute> },
    { path: "/orders",         element: <ProtectedRoute><OrderHistoryPage /></ProtectedRoute> },
    { path: "/orders/:id",     element: <ProtectedRoute><OrderDetailPage /></ProtectedRoute> },
    { path: "/profile",        element: <ProtectedRoute><ProfilePage /></ProtectedRoute> },
    { path: "/profile/addresses", element: <ProtectedRoute><AddressPage /></ProtectedRoute> },

    // Protected — ADMIN
    { path: "/admin",          element: <AdminRoute><DashboardPage /></AdminRoute> },
    { path: "/admin/products", element: <AdminRoute><ProductManagePage /></AdminRoute> },
    { path: "/admin/users",    element: <AdminRoute><UserManagePage /></AdminRoute> },
    // ... admin routes ...
];
```

### 11.3 Auth State & Token Management

```typescript
// Lưu tokens trong localStorage (SPA + JWT pattern)
// CSRF ít concern vì không dùng cookies

// api/client.ts
const apiClient = axios.create({ baseURL: '/api/v1' });

// Request interceptor: attach Access Token
apiClient.interceptors.request.use(config => {
    const token = localStorage.getItem('accessToken');
    if (token) config.headers.Authorization = `Bearer ${token}`;
    return config;
});

// Response interceptor: handle 401 → auto refresh
apiClient.interceptors.response.use(
    response => response,
    async error => {
        if (error.response?.status === 401) {
            try {
                const refreshToken = localStorage.getItem('refreshToken');
                const res = await axios.post('/api/v1/auth/refresh', { refreshToken });
                localStorage.setItem('accessToken', res.data.data.accessToken);
                localStorage.setItem('refreshToken', res.data.data.refreshToken);
                // Retry original request
                return apiClient(error.config);
            } catch {
                // Refresh failed → logout
                localStorage.clear();
                window.location.href = '/login';
            }
        }
        return Promise.reject(error);
    }
);
```

### 11.4 UI Library Recommendation

**Đề xuất: shadcn/ui + Tailwind CSS**
- Components đẹp, customizable, không lock-in
- Vite + React compatible
- Có đủ components: Table, Dialog, Form, Card, Badge...

**Alternative:** Ant Design (nếu quen với AntD) — Admin-friendly hơn

---

## 12. Dataset and Data Generation Plan

### 12.1 Cấu Trúc Dữ Liệu

**Quy mô đề xuất:**

| Entity | Small (Functional) | Medium (Performance) |
|--------|-------------------|---------------------|
| Categories | 8 | 8 |
| Brands | 15 | 15 |
| Tags | 30 | 30 |
| Products | 100 | 500 |
| Product Variants | 400 | 2,000 |
| Users | 20 | 200 |
| User Events | 2,000 | 50,000 |
| Orders | 50 | 1,000 |

### 12.2 Master Data

```
Categories (8):
├── Áo (id: cat-ao)
│   ├── Áo thun
│   └── Áo sơ mi
├── Quần (id: cat-quan)
│   ├── Quần jeans
│   └── Quần kaki
├── Giày (id: cat-giay)
│   ├── Sneaker
│   └── Giày da
├── Áo khoác (id: cat-khoac)
└── Phụ kiện (id: cat-phukien)

Brands (15):
Nike, Adidas, Puma, Zara, H&M, Uniqlo,
New Balance, Vans, Converse, Levi's,
Local brand: Routine, Coolmate, 5S,
Owen, Aristino

Tags (30):
streetwear, casual, formal, sport, outdoor,
vintage, minimalist, oversized, slim-fit,
cotton, polyester, denim, leather,
summer, winter, sale, new-arrival,
men, women, unisex,
sneaker, loafer, boots, sandal,
hoodie, bomber, trench, puffer
```

### 12.3 Behavioral Patterns (Quan trọng cho Recommendation)

```
GROUP A — Streetwear / Sneaker (6 users):
    Preferred categories: Áo thun, Giày > Sneaker
    Preferred brands: Nike, Adidas, Vans, Converse, Puma
    Preferred tags: streetwear, oversized, sneaker, casual
    Price range: 300,000 — 1,200,000
    Events pattern:
        → VIEW_PRODUCT: Nike Áo thun, Adidas Sneaker (nhiều lần)
        → ADD_TO_WISHLIST: 2-3 sản phẩm Nike/Adidas
        → PURCHASE: 1-2 sản phẩm Sneaker
        → REVIEW: Sản phẩm đã mua

GROUP B — Formal / Office (5 users):
    Preferred categories: Áo sơ mi, Quần kaki, Giày da
    Preferred brands: Owen, Aristino, Levi's, Uniqlo
    Preferred tags: formal, slim-fit, cotton, minimalist
    Price range: 500,000 — 2,000,000
    Events pattern: VIEW formal shirts, ADD_TO_CART office outfits

GROUP C — Casual Everyday (5 users):
    Preferred categories: Áo thun, Quần jeans
    Preferred brands: Coolmate, Routine, Uniqlo, H&M
    Preferred tags: casual, cotton, slim-fit, basic
    Price range: 200,000 — 700,000
    Events pattern: nhiều VIEW, ít PURCHASE

GROUP D — Sport / Active (4 users):
    Preferred categories: Áo thun (sport), Giày > Sneaker, Phụ kiện
    Preferred brands: Nike, Adidas, Puma, New Balance
    Preferred tags: sport, outdoor, polyester
    Price range: 400,000 — 1,500,000

EVALUATION METRIC:
    → User trong Group A phải nhận recommendations có >= 60% products thuộc tags streetwear/sneaker
    → User trong Group B phải nhận recommendations có >= 50% formal products
    → Chứng minh recommendation hoạt động đúng
```

### 12.4 Data Generation Strategy

**Công cụ: Python script (hoặc Java seeder)**

**Quyết định: Python data generator + Flyway SQL seed**

```
Lý do:
    → Python có Faker library → tạo data linh hoạt
    → Output: SQL INSERT statements
    → Flyway import: V100__seed_data.sql (chỉ chạy ở dev profile)
    → Tách seed data ra khỏi migration logic thực sự

Cấu trúc seeder:
    scripts/
    ├── generate_master_data.py    (categories, brands, tags)
    ├── generate_products.py       (products, variants, images)
    ├── generate_users.py          (users với behavioral groups)
    ├── generate_events.py         (user_events theo patterns)
    └── run_all.py                 (chạy tất cả + output SQL)

seed/
├── V100__seed_master_data.sql
├── V101__seed_products.sql
├── V102__seed_users.sql
└── V103__seed_events.sql       (MEDIUM dataset)
```

**Python generator concept:**
```python
# generate_events.py
import random
from datetime import datetime, timedelta

STREETWEAR_USER_IDS = ['uuid-user-1', ..., 'uuid-user-6']
STREETWEAR_PRODUCTS = ['uuid-product-nike-1', ..., 'uuid-product-adidas-5']

def generate_events_for_group(user_ids, product_ids, pattern):
    events = []
    for user_id in user_ids:
        # 80% view products trong group, 20% view products ngoài
        for _ in range(random.randint(20, 50)):
            event_product = random.choice(product_ids if random.random() < 0.8
                                          else ALL_PRODUCTS)
            event_type = random.choices(
                ['VIEW_PRODUCT', 'ADD_TO_CART', 'ADD_TO_WISHLIST', 'PURCHASE'],
                weights=[0.60, 0.20, 0.12, 0.08]
            )[0]
            days_ago = random.randint(0, 90)
            events.append({
                'user_id': user_id,
                'event_type': event_type,
                'product_id': event_product,
                'created_at': datetime.now() - timedelta(days=days_ago)
            })
    return events
```

---

## 13. Testing Strategy

### 13.1 Test Pyramid

```
E2E (1-2 tests): Happy path checkout
Integration Tests (30-40 tests): Controller + Service + DB
Unit Tests (50-70 tests): Service logic, Algorithm
```

### 13.2 Critical Test Cases

**Unit Tests:**

```java
// RecommendationServiceTest.java
@Test
void givenStreetWearUser_whenGetRecommendations_thenReturnStreetWearProducts() {
    // ARRANGE
    UUID userId = UUID.randomUUID();
    UserPreferenceSnapshot pref = UserPreferenceSnapshot.builder()
        .userId(userId)
        .categoryScores(Map.of(CAT_AO_THUN_ID, 8.5, CAT_GIAY_ID, 7.0))
        .brandScores(Map.of(BRAND_NIKE_ID, 9.0, BRAND_ADIDAS_ID, 8.0))
        .build();

    // Mock 10+ events để thoát cold start
    when(userEventRepo.countByUserId(userId)).thenReturn(15L);
    when(userPreferenceRepo.findByUserId(userId)).thenReturn(Optional.of(pref));
    when(weightedScoringEngine.score(any(), any(), anyInt()))
        .thenReturn(streetwearProducts);

    // ACT
    List<ProductSummaryResponse> result =
        recommendationService.getPersonalizedRecommendations(userId, 10);

    // ASSERT
    long streetwearCount = result.stream()
        .filter(p -> p.getTags().contains("streetwear")).count();
    assertThat(streetwearCount).isGreaterThanOrEqualTo(6); // >= 60%
}

// WeightedScoringEngineTest.java
@Test
void givenInteractionScore_thenApplyTimeDecay() {
    // Recent purchase (1 day ago) should have higher score than old purchase (60 days ago)
    double recentScore = engine.calculateInteractionScore(PURCHASE_WEIGHT, 1);
    double oldScore = engine.calculateInteractionScore(PURCHASE_WEIGHT, 60);
    assertThat(recentScore).isGreaterThan(oldScore);
}
```

**Integration Tests:**

```java
// OrderServiceIntegrationTest.java
@SpringBootTest
@Transactional
class CheckoutServiceIntegrationTest {

    @Test
    void givenStockIsOne_whenTwoConcurrentCheckouts_thenOnlyOneSucceeds()
        throws InterruptedException {

        // ARRANGE: Create product with stock = 1
        UUID variantId = testDataHelper.createVariantWithStock(1);

        CountDownLatch latch = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failCount = new AtomicInteger(0);
        List<Thread> threads = new ArrayList<>();

        // ACT: 2 concurrent threads
        for (int i = 0; i < 2; i++) {
            UUID userId = testDataHelper.createUser();
            testDataHelper.addToCart(userId, variantId, 1);

            threads.add(new Thread(() -> {
                try {
                    latch.await();
                    checkoutService.checkout(userId, buildCheckoutRequest(userId));
                    successCount.incrementAndGet();
                } catch (InsufficientStockException e) {
                    failCount.incrementAndGet();
                }
            }));
        }

        threads.forEach(Thread::start);
        latch.countDown(); // Release both threads simultaneously
        threads.forEach(t -> { try { t.join(); } catch (InterruptedException e) {} });

        // ASSERT
        assertThat(successCount.get()).isEqualTo(1);
        assertThat(failCount.get()).isEqualTo(1);

        // Verify inventory
        Inventory inv = inventoryRepo.findByVariantId(variantId).orElseThrow();
        assertThat(inv.getQuantity() - inv.getReservedQuantity()).isEqualTo(0);
    }
}
```

**API Integration Tests:**

```java
// ProductControllerTest.java
@WebMvcTest(ProductController.class)
class ProductControllerTest {

    @Test
    void getProductDetail_whenProductExists_thenReturn200() {
        // Given
        given(productService.findBySlug("nike-air-force-1")).willReturn(productResponse);

        // When + Then
        mockMvc.perform(get("/api/v1/products/nike-air-force-1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.data.slug").value("nike-air-force-1"));
    }
}
```

### 13.3 Concurrency Test (10 concurrent requests)

```java
@Test
void givenStockIs1_when10ConcurrentRequests_thenOnlyOneOrderSucceeds() {
    // Setup stock = 1
    // Create 10 users, 10 carts
    // ExecutorService với 10 threads
    // CountDownLatch để release cùng lúc
    // Assert: successCount == 1, failCount == 9
    // Assert: inventory.reserved_quantity == 1
    // Assert: available == 0
}
```

---

## 14. Docker and Deployment Plan

### 14.1 docker-compose.yml Design

```yaml
version: '3.9'

networks:
  fashionshop-network:
    driver: bridge

volumes:
  postgres_data:
  redis_data:
  rabbitmq_data:

services:
  # ━━━━━━━━━━━━━━━━━━━━━ DATABASE ━━━━━━━━━━━━━━━━━━━━━
  postgres:
    image: postgres:16-alpine
    container_name: fashionshop-postgres
    environment:
      POSTGRES_DB: ${DB_NAME}
      POSTGRES_USER: ${DB_USERNAME}
      POSTGRES_PASSWORD: ${DB_PASSWORD}
    volumes:
      - postgres_data:/var/lib/postgresql/data
    ports:
      - "5432:5432"
    networks:
      - fashionshop-network
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U ${DB_USERNAME} -d ${DB_NAME}"]
      interval: 10s
      timeout: 5s
      retries: 5

  # ━━━━━━━━━━━━━━━━━━━━━ REDIS ━━━━━━━━━━━━━━━━━━━━━━━━
  redis:
    image: redis:7-alpine
    container_name: fashionshop-redis
    command: redis-server --requirepass ${REDIS_PASSWORD}
    volumes:
      - redis_data:/data
    ports:
      - "6379:6379"
    networks:
      - fashionshop-network
    healthcheck:
      test: ["CMD", "redis-cli", "-a", "${REDIS_PASSWORD}", "ping"]
      interval: 10s
      timeout: 3s
      retries: 3

  # ━━━━━━━━━━━━━━━━━━━━━ RABBITMQ ━━━━━━━━━━━━━━━━━━━━━
  rabbitmq:
    image: rabbitmq:3.13-management-alpine
    container_name: fashionshop-rabbitmq
    environment:
      RABBITMQ_DEFAULT_USER: ${RABBITMQ_USERNAME}
      RABBITMQ_DEFAULT_PASS: ${RABBITMQ_PASSWORD}
    volumes:
      - rabbitmq_data:/var/lib/rabbitmq
    ports:
      - "5672:5672"
      - "15672:15672"   # Management UI
    networks:
      - fashionshop-network
    healthcheck:
      test: rabbitmq-diagnostics -q ping
      interval: 15s
      timeout: 10s
      retries: 5

  # ━━━━━━━━━━━━━━━━━━━━━ BACKEND ━━━━━━━━━━━━━━━━━━━━━━
  backend:
    build:
      context: ./backend
      dockerfile: Dockerfile
    container_name: fashionshop-backend
    env_file:
      - .env
    ports:
      - "8080:8080"
    networks:
      - fashionshop-network
    depends_on:
      postgres:
        condition: service_healthy
      redis:
        condition: service_healthy
      rabbitmq:
        condition: service_healthy
    healthcheck:
      test: ["CMD", "curl", "-f", "http://localhost:8080/actuator/health"]
      interval: 30s
      timeout: 10s
      retries: 3

  # ━━━━━━━━━━━━━━━━━━━━━ FRONTEND ━━━━━━━━━━━━━━━━━━━━━
  frontend:
    build:
      context: ./frontend
      dockerfile: Dockerfile
    container_name: fashionshop-frontend
    ports:
      - "3000:80"     # Nginx serving built React app
    networks:
      - fashionshop-network
    depends_on:
      - backend
```

### 14.2 Backend Dockerfile

```dockerfile
# Multi-stage build
FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline -q
COPY src ./src
RUN mvn package -DskipTests -q

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=builder /app/target/fashionshop-*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
```

### 14.3 Flyway Migration Sequence

```
resources/db/migration/
├── V1__create_users_auth.sql
├── V2__create_catalog.sql
├── V3__create_inventory.sql
├── V4__create_commerce.sql
├── V5__create_reviews.sql
├── V6__create_recommendation.sql
├── V7__create_notifications.sql
├── V8__create_indexes.sql
└── V100__seed_data.sql        (chỉ chạy ở dev profile)

# application.yml
spring.flyway.enabled: true
spring.flyway.locations: classpath:db/migration
spring.flyway.baseline-on-migrate: true

# Chỉ seed ở dev:
# application-dev.yml
spring.flyway.locations: classpath:db/migration,classpath:db/seed
```

---

## 15. Detailed 15-Week Roadmap

### Phase 0: Foundation (Tuần 1-2)

#### Tuần 1 — Architecture, Database, Project Setup

**Main Goal:** Nền tảng vững chắc trước khi code bất kỳ feature nào

**Features:**
- [ ] Thiết kế ERD chi tiết (PostgreSQL)
- [ ] Setup Spring Boot project (Maven, Java 21)
- [ ] Setup Docker Compose (Postgres, Redis, RabbitMQ)
- [ ] Flyway setup + V1 migrations (users, auth tables)
- [ ] Cấu hình Spring Security skeleton
- [ ] Cấu hình RabbitMQ exchange/email queue tối thiểu và kết nối Brevo SMTP qua STARTTLS
- [ ] Khai báo mail env + `FRONTEND_BASE_URL`, không commit credential
- [ ] Setup React + Vite + TypeScript + Router

**Technical Learning:**
- Flyway migration workflow
- Docker Compose dependencies + healthcheck
- Spring Boot project structure (Modular Monolith)
- UUID vs Auto-increment trade-offs

**Deliverables:**
- ERD diagram (PlantUML hoặc dbdiagram.io)
- Docker Compose chạy được (Postgres, Redis, RabbitMQ accessible) và backend kết nối được Brevo SMTP bằng cấu hình env
- Spring Boot app khởi động không lỗi
- V1 migration chạy thành công
- README cơ bản

**Definition of Done:**
- `docker-compose up` → tất cả services healthy
- `mvn spring-boot:run` → app start, Flyway chạy
- `curl localhost:8080/actuator/health` → UP

**Risks:** ERD design mất nhiều thời gian → giới hạn 2 ngày cho ERD

---

#### Tuần 2 — Authentication & User Module

**Main Goal:** JWT Auth hoạt động đầy đủ

**Features:**
- [ ] User Entity + Repository
- [ ] Register API (validation, BCrypt hash)
- [ ] Email verification token 256-bit, SHA-256 hash, TTL 24 giờ
- [ ] Verify Email + Resend Verification API; resend vô hiệu token cũ
- [ ] Publish verification event qua RabbitMQ và gửi link thật qua Brevo SMTP
- [ ] Chặn password login khi `email_verified_at IS NULL`
- [ ] Scheduled cleanup tài khoản chưa xác minh sau 7 ngày
- [ ] Login API (JWT Access + Refresh Token)
- [ ] Refresh Token API
- [ ] Logout API
- [ ] JWT Filter + Spring Security config
- [ ] Global Exception Handler
- [ ] API Response wrapper
- [ ] React: Login + Register + Verify Email pages + AuthContext

**Technical Learning:**
- Spring Security filter chain
- JWT với jjwt library
- BCrypt password hashing
- Refresh Token rotation pattern

**Deliverables:**
- POST /auth/register, /auth/verify-email, /auth/verification/resend, /auth/login, /auth/refresh, /auth/logout hoạt động
- JWT validated trên protected routes
- Swagger UI accessible tại /swagger-ui.html
- React Login/Register/Verify Email functional

**Definition of Done:**
- Register → nhận email Brevo → mở link → bấm xác nhận → Login → Access protected endpoint → Refresh → Logout hoàn chỉnh
- Login trước khi verify trả `403 EMAIL_NOT_VERIFIED`; cleanup xóa đúng tài khoản chưa verify quá 7 ngày
- Invalid token → 401 response

---

### Phase 1: Core Catalog (Tuần 3-4)

#### Tuần 3 — Category, Brand, Product

**Main Goal:** Product Catalog API + Admin CRUD

**Features:**
- [ ] Category CRUD (có cây danh mục)
- [ ] Brand CRUD
- [ ] Product CRUD (full với metadata: gender, style, material)
- [ ] Product Variant CRUD
- [ ] Product Image upload (Cloudinary)
- [ ] Slug generation
- [ ] Product listing với pagination + filter + sort
- [ ] React: Product list, Product detail pages

**Technical Learning:**
- Cloudinary Java SDK
- Spring Data JPA Specification (dynamic filtering)
- Slug generation algorithm
- MapStruct mapper setup

**Deliverables:**
- GET /products với filter (category, brand, gender, style, priceRange) + sort + pagination
- GET /products/:slug
- POST/PUT/DELETE /admin/products (ADMIN only)
- Product detail page functional

**Definition of Done:**
- Browse products theo category → filter → sort hoạt động
- Admin có thể thêm/sửa/xóa sản phẩm
- EXPLAIN ANALYZE trên product listing query → sử dụng index

---

#### Tuần 4 — Inventory, Cart, Wishlist

**Main Goal:** Inventory tracking + Cart + Wishlist

**Features:**
- [ ] Inventory entity + tracking (quantity, reserved)
- [ ] Admin Inventory management
- [ ] Cart API (add, update, remove, view)
- [ ] Cart persistence (userId-based)
- [ ] Wishlist API (add, remove, view)
- [ ] Chuẩn bị Redis theo danh mục sáu key pattern đã chốt

**Technical Learning:**
- Spring Cache + Redis
- Cache-aside pattern
- Redis TTL management

**Deliverables:**
- Cart CRUD hoạt động
- Wishlist hoạt động
- Redis chạy được để phục vụ các key pattern đã chốt ở các phase tương ứng

**Definition of Done:**
- Cart persist qua sessions
- Categories/Brands được serve từ Redis cache (verify bằng Redis CLI)

---

### Phase 2: Order & Transaction (Tuần 5-6)

#### Tuần 5 — Order & Checkout với Concurrency

**Main Goal:** Checkout flow hoàn chỉnh với transaction + locking

**Features:**
- [ ] Checkout API (POST /orders/checkout)
- [ ] Order creation với Pessimistic Locking
- [ ] Inventory reserve + release logic
- [ ] Order Status flow
- [ ] Order cancellation (PENDING/CONFIRMED only)
- [ ] Order History API
- [ ] Order Detail API
- [ ] Order number generation (Redis sequence)
- [ ] React: Cart → Checkout → Order Confirmation pages

**Technical Learning:**
- `@Transactional` với isolation level
- `SELECT FOR UPDATE` trong JPA (native query)
- Transaction boundary design
- Inventory reserve vs deduct pattern

**Deliverables:**
- Checkout flow end-to-end
- Concurrency test: 2 users → stock 1 → 1 success, 1 fail
- Order history + detail pages

**Definition of Done:**
- Checkout transaction ACID verified
- Concurrent checkout test passes
- EXPLAIN ANALYZE trên order queries

---

#### Tuần 6 — Order Management & Payment Integration

**Main Goal:** Admin order management + COD/ZaloPay sandbox

**Features:**
- [ ] Admin Order management (list, filter, update status)
- [ ] COD + ZaloPay create-order và signed webhook
- [ ] Order status history tracking
- [ ] Address management API
- [ ] Profile update API
- [ ] React: Admin order management, Profile pages

**Technical Learning:**
- Order State Machine design
- Spring ApplicationEvent (internal events)

**Deliverables:**
- Admin có thể confirm/ship/complete orders
- User profile management functional

---

### Phase 3: Behavior Tracking & Review (Tuần 7)

#### Tuần 7 — User Events + Review System

**Main Goal:** Behavior tracking để phục vụ Recommendation

**Features:**
- [ ] User Event tracking API (POST /events)
- [ ] Track: VIEW_PRODUCT, ADD_TO_CART, ADD_TO_WISHLIST, PURCHASE (auto từ order)
- [ ] Review API (submit, list, rating)
- [ ] Product avg_rating update sau khi review
- [ ] React: Review section trên product detail

**Technical Learning:**
- Asynchronous event logging (không blocking main flow)
- @Async trong Spring
- Aggregate update strategy

**Deliverables:**
- User events được ghi khi browse/interact
- Review system hoạt động
- Data đủ để test recommendation

---

### Phase 4: Recommendation (Tuần 8-9)

#### Tuần 8 — User Preference Calculation

**Main Goal:** Tính User Preference Profile

**Features:**
- [ ] UserPreferenceSnapshot entity + computation
- [ ] `PreferenceComputationService` dùng chung cho scheduler và manual trigger
- [ ] Scheduled preference recalculation (`@Scheduled` mỗi 6 giờ)
- [ ] Admin endpoint recompute một User + nút “Chạy job ngay lập tức” trong User Management
- [ ] Category/Brand/Tag scoring logic
- [ ] Price preference calculation
- [ ] Time decay implementation
- [ ] Seeder: tạo data với behavioral patterns

**Technical Learning:**
- SQL CTE + Window Functions
- @Scheduled Spring
- JSONB operations trong PostgreSQL

**Deliverables:**
- user_preference_snapshots được tính đúng cho seeded data
- Admin chạy lại một User và thấy recommendation mới mà không chờ 6 giờ/TTL; cold-start trả trạng thái rõ ràng
- SQL query verified với EXPLAIN ANALYZE

---

#### Tuần 9 — Recommendation Engine + Caching

**Main Goal:** Recommendation API + Redis cache

**Features:**
- [ ] WeightedScoringEngine implementation
- [ ] Recommendation API (GET /recommendations)
- [ ] Similar Products API (GET /products/:id/similar)
- [ ] Cold start handling chỉ dùng `rec:trending`
- [ ] Redis cache cho recommendation results
- [ ] React: Personalized section trên Home, Similar products

**Technical Learning:**
- Complex SQL scoring query optimization
- Cache-aside và TTL strategy
- Algorithm evaluation methodology

**Deliverables:**
- Recommendation API trả kết quả hợp lý cho seeded users
- Group A users → Streetwear products ưu tiên ✓
- Group B users → Formal products ưu tiên ✓
- Cache hit verified

**Milestone: MVP chạy được tại cuối tuần 9**

---

### Phase 5: Async & Security (Tuần 10-11)

#### Tuần 10 — RabbitMQ & Notification Expansion

**Main Goal:** Mở rộng nền RabbitMQ/Brevo tối thiểu đã có từ Auth thành Notification module đầy đủ

**Features:**
- [ ] Hoàn thiện RabbitMQ config (các Queue, retry, DLQ)
- [ ] Duy trì consumer cho `auth.email.verification.requested` và `auth.password.reset.requested`
- [ ] OrderCreatedEvent → RabbitMQ → EmailConsumer
- [ ] Email template (HTML) + Brevo SMTP qua Spring Mail
- [ ] PasswordChangedEvent → Email notification
- [ ] PaymentCompletedEvent và ReviewCreatedEvent → các consumer tương ứng
- [ ] Notification entity + API
- [ ] Dead Letter Queue setup
- [ ] Enforce: ngoài verification mail, chỉ gửi email khi `email_verified_at IS NOT NULL`

**Technical Learning:**
- Spring AMQP / RabbitMQ
- Email template với Thymeleaf
- Consumer retry strategy
- DLQ pattern

**Deliverables:**
- Đặt hàng → Email xác nhận gửi thành công
- RabbitMQ Management UI: queues visible, messages processed
- DLQ nhận message khi consumer fail

---

#### Tuần 11 — Security Hardening

**Main Goal:** Bổ sung security layers

**Features:**
- [ ] Rate limiting bằng Redis cho login, register, resend verification và forgot-password
- [ ] Forgot password flow
- [ ] Login attempt tracking (soft lock: 5 fails → 15 min cooldown)
- [ ] Security audit logging
- [ ] CORS configuration chính xác
- [ ] Review security headers
- [ ] Input sanitization review
- [ ] Secrets → environment variables audit

**Technical Learning:**
- Redis sorted set cho rate limiting
- Security headers trong Spring
- OWASP top 10 review

**Deliverables:**
- Rate limit tested (6th request → 429)
- Forgot password flow end-to-end
- Security checklist completed

---

### Phase 6: Testing & Polish (Tuần 12-13)

#### Tuần 12 — Testing

**Main Goal:** Test coverage cho critical paths

**Features:**
- [ ] Unit tests: RecommendationService, WeightedScoringEngine
- [ ] Unit tests: CheckoutService business logic
- [ ] Integration tests: Checkout concurrency
- [ ] API tests: Auth endpoints, Product endpoints
- [ ] Test data cleanup (@AfterEach)
- [ ] Fix bugs phát hiện qua testing

**Technical Learning:**
- JUnit 5 + Mockito patterns
- @SpringBootTest vs @WebMvcTest
- Test isolation strategies

**Deliverables:**
- Tất cả critical tests pass
- Concurrency test: 10 threads, stock 1 → 1 success
- Test report

---

#### Tuần 13 — Performance & Query Optimization

**Main Goal:** Database optimization + performance tuning

**Features:**
- [ ] EXPLAIN ANALYZE trên tất cả critical queries
- [ ] Thêm index nếu thiếu
- [ ] N+1 query elimination
- [ ] Seeder: Medium dataset (500 products, 200 users, 50k events)
- [ ] Performance benchmark: load product list với/không có index
- [ ] Cache hit rate validation

**Technical Learning:**
- PostgreSQL EXPLAIN ANALYZE
- Query plan reading
- Index effectiveness measurement

**Deliverables:**
- Product listing query < 50ms với index
- Recommendation query < 200ms
- EXPLAIN ANALYZE screenshots cho báo cáo

---

### Phase 7: Deployment & Documentation (Tuần 14-15)

#### Tuần 14 — Docker Deployment + UI Polish

**Main Goal:** Production-ready Docker deployment

**Features:**
- [ ] Docker Compose hoàn chỉnh
- [ ] Backend Dockerfile (multi-stage)
- [ ] Frontend Dockerfile (Nginx)
- [ ] Environment variables (.env.example)
- [ ] Health checks
- [ ] Flyway chạy tự động khi startup
- [ ] UI polish: responsive, loading states, error handling
- [ ] Admin dashboard basic charts

**Deliverables:**
- `docker-compose up --build` → toàn bộ stack chạy
- App accessible tại localhost:3000
- Swagger UI tại localhost:8080/swagger-ui.html

---

#### Tuần 15 — Documentation & Demo Preparation

**Main Goal:** Hoàn thiện tài liệu + chuẩn bị demo

**Features:**
- [ ] README hoàn chỉnh (setup guide, architecture overview)
- [ ] API documentation (Swagger hoàn chỉnh)
- [ ] ERD diagram finalize
- [ ] Architecture diagram
- [ ] Demo script: 5 scenarios
- [ ] Buffer: bug fixes, scope cleanup
- [ ] Final `docker-compose up` end-to-end test

**Deliverables:**
- docs/ folder hoàn chỉnh
- Demo chạy mượt trên máy local
- README đủ để reviewer tự setup

---

## 16. Development Order

```
Thứ tự bắt buộc (có dependency):

1. Docker environment (postgres, redis, rabbitmq chạy được)
2. Database migrations (V1 → V8)
3. Spring Boot skeleton + packages
4. Auth module (users, JWT) — foundation của toàn bộ security
5. User module (profile, address)
6. Catalog module (category, brand, product, variant)
7. Inventory module
8. Cart module (cần catalog)
9. Wishlist module (cần catalog)
10. Order module (cần cart, inventory, catalog) — CORE
11. Review module (cần catalog, order)
12. User Event tracking (cần catalog)
13. User Preference calculation (cần events)
14. Recommendation Engine (cần preference, catalog)
15. Redis caching layers (bổ sung vào các module trên)
16. RabbitMQ producers + consumers (bổ sung vào order, auth)
17. Email notification
18. Security hardening (bổ sung vào auth, api)
19. Testing
20. Performance optimization
21. Docker finalize
22. Documentation

KHÔNG làm ngược thứ tự 10 lên trước 4, 5, 6, 7
KHÔNG làm 13 trước 12
KHÔNG làm 14 trước 13
```

---

## 17. MVP Checkpoint

### MVP Ready: Cuối Tuần 9

**MVP bao gồm:**

| Feature | Status |
|---------|--------|
| Đăng ký / Xác minh email / Đăng nhập (JWT) | ✅ |
| Browse products (category, filter, sort) | ✅ |
| Product detail | ✅ |
| Cart (add, update, remove) | ✅ |
| Checkout → Order tạo thành công | ✅ |
| Inventory lock (không oversell) | ✅ |
| Order history + detail | ✅ |
| User event tracking | ✅ |
| Recommendation algorithm (có kết quả) | ✅ |
| Personalized home page section | ✅ |
| Docker Compose chạy được | ✅ |
| Admin: basic product + order management | ✅ |

**MVP KHÔNG cần:**
- Retry/DLQ nâng cao và template email nghiệp vụ nâng cao; RabbitMQ + Brevo cho verification vẫn bắt buộc
- Forgot password
- Rate limiting
- Review system cơ bản; chưa cần workflow moderation nâng cao
- Performance optimization sâu

**Đánh giá sau MVP (tuần 9):**
- Nếu đúng tiến độ → tiếp tục Phase 5 (RabbitMQ, Security)
- Nếu chậm 1 tuần → xem Scope Reduction Plan

---

## 18. Scope Reduction Plan

### Nếu chậm tiến độ

**Cắt đầu tiên (NICE TO HAVE):**
1. Transactional Outbox Pattern → chỉ dùng simple retry
2. GitHub Actions CI/CD → skip
3. Prometheus/Grafana → skip
4. Guest personalization → skip
5. Testcontainers → chỉ dùng @SpringBootTest với H2 hoặc embedded

**Cắt tiếp theo (SHOULD HAVE có thể giảm scope):**
1. RabbitMQ → giữ nguyên bảy event chuẩn; giảm retry/DLQ nâng cao trước nếu thiếu thời gian
2. Email notification → giữ email verification và email thiết yếu qua Brevo; chỉ giảm template/nội dung nâng cao
3. Rate limiting → chỉ implement login endpoint
4. Coupon/Promotion → giữ luồng cơ bản; giảm phần quản trị nâng cao trước
5. Review moderation → auto-approve tất cả

**Giữ đến cuối cùng (MUST HAVE — KHÔNG được cắt):**
- Authentication/Authorization
- Email verification trước login + cleanup tài khoản chưa verify sau 7 ngày
- RabbitMQ + Brevo SMTP tối thiểu cho Notification module
- Product Catalog với filter/sort
- Cart + Checkout + Order (với concurrency handling)
- User Behavior Tracking
- Recommendation Algorithm (dù đơn giản)
- PostgreSQL với indexes + transaction demo
- Docker Compose

**Nếu chậm > 3 tuần:**
- Recommendation: giữ công thức scoring chuẩn duy nhất và fallback `rec:trending`
- RabbitMQ: luôn giữ `auth.email.verification.requested`; có thể trì hoãn consumer không thiết yếu nhưng danh mục bảy event không đổi
- Redis: giữ `rec:{userId}`, `rec:trending` và các key Must Have trong danh mục đóng

**Tuyệt đối KHÔNG ảnh hưởng:**
- Core checkout flow (Transaction + Locking)
- Authentication (JWT + RBAC)
- Product Catalog với đủ filter
- Docker deployment
- Database design quality (indexes, constraints)

---

## 19. Final Project Structure Proposal

```
fashionshop/                           (Root repository)
│
├── backend/                           (Spring Boot)
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/fashionshop/
│   │   │   └── resources/
│   │   │       ├── application.yml
│   │   │       ├── application-dev.yml
│   │   │       ├── application-prod.yml
│   │   │       └── db/
│   │   │           ├── migration/     (Flyway V1__...sql)
│   │   │           └── seed/          (Flyway V100__...sql, dev only)
│   │   └── test/
│   ├── pom.xml
│   └── Dockerfile
│
├── frontend/                          (React + Vite)
│   ├── src/
│   │   ├── features/
│   │   ├── shared/
│   │   ├── api/
│   │   ├── store/
│   │   └── router/
│   ├── package.json
│   ├── vite.config.ts
│   ├── nginx.conf
│   └── Dockerfile
│
├── infrastructure/                    (Docker + Config)
│   ├── docker-compose.yml
│   ├── docker-compose.dev.yml
│   ├── .env.example
│   └── nginx/
│       └── nginx.conf                 (nếu có reverse proxy)
│
├── scripts/                           (Data generation)
│   ├── generate_master_data.py
│   ├── generate_products.py
│   ├── generate_users.py
│   ├── generate_events.py
│   └── run_seeder.py
│
├── docs/                              (Documentation)
│   ├── architecture/
│   │   ├── ERD.png
│   │   └── architecture-diagram.png
│   ├── api/                           (Swagger export)
│   ├── PLAN-fashion-ecommerce.md      (file này)
│   └── REPORT.md                      (tóm tắt kỹ thuật)
│
├── .gitignore
├── README.md
└── Makefile                           (make up, make down, make seed)
```

---

## 20. Final Recommendation

### Điểm Mạnh của Đề Án

1. **Scope cân bằng tốt:** Đủ lớn để học sâu, không quá lớn để không hoàn thành
2. **Chiều sâu kỹ thuật thực sự:** Transaction, Locking, Cache, MQ — không phải "học qua"
3. **Recommendation có logic rõ ràng:** Weighted Scoring giải thích được, evaluate được — không black box
4. **Database design chất lượng:** Normalization, Denormalization có lý do, Index strategy rõ ràng
5. **API-first architecture:** Frontend và backend tách biệt rõ ràng

### Rủi Ro Lớn Nhất

| Rủi ro | Xác suất | Ảnh hưởng | Mitigation |
|--------|----------|-----------|------------|
| **Recommendation mất nhiều thời gian debug** | Cao | Cao | Bắt đầu từ simple rule-based, mở rộng dần |
| **RabbitMQ/Brevo setup phức tạp hơn dự kiến** | Trung bình | Cao | Hoàn thành verification queue + Brevo ở tuần 1–2; giữ bảy event chuẩn, giảm retry/DLQ nâng cao trước |
| **Frontend mất quá nhiều thời gian** | Cao | Trung bình | Dùng component library (shadcn/ui), không custom quá nhiều |
| **Database migration conflicts** | Thấp | Cao | Không xóa migration cũ, chỉ thêm V mới |
| **Concurrency test khó reproduce** | Trung bình | Trung bình | Dùng CountDownLatch để synchronize threads |

### Những Phần Dễ Over-Engineering

1. **Recommendation:** Đừng thêm ML/AI — Weighted Scoring là đủ sâu và giải thích được
2. **Event sourcing:** Đừng biến OrderStatusHistory thành Event Sourcing pattern
3. **Microservices:** Giữ Modular Monolith, đừng bị cám dỗ tách services
4. **Repository abstraction:** Spring Data JPA là đủ, không cần thêm layer generic repository
5. **Message choreography phức tạp:** Giữ đúng bảy event đã chốt, không mở rộng thành event bus tổng quát
6. **Authentication:** JWT đủ, không cần OAuth2 hay session + JWT hybrid

### Điều Cần Làm Sâu

1. **Transaction + Locking:** Đây là phần differentiate nhất — document rõ, có test chứng minh
2. **Database Index Strategy:** Có benchmark BEFORE/AFTER index — visual proof
3. **Recommendation Algorithm:** Có evaluation metric, thể hiện kết quả rõ ràng (Group A → Streetwear)
4. **Security:** Không chỉ nói lý thuyết — implement Rate Limiting có thể test, JWT có thể verify

### Điều Không Nên Làm

1. ❌ Dùng `@Entity` làm `@RequestBody` (mass assignment)
2. ❌ Business logic trong `@Controller`
3. ❌ `SELECT *` trong queries
4. ❌ `@Transactional` trên method public gọi private method cùng class (AOP proxy bypass)
5. ❌ Commit `.env` vào Git
6. ❌ Hardcode `SECRET_KEY` trong source code
7. ❌ Lazy loading N+1 trong production queries
8. ❌ Test chỉ happy path, bỏ qua error/edge cases
9. ❌ Seed data hoàn toàn random — recommendation sẽ không chứng minh được hiệu quả

---

## 21. Decisions đã chốt

> Mục này ghi lại baseline đã được duyệt. Khi khác với phân tích lịch sử ở phần trước, tài liệu mới hơn và chuyên biệt trong `docs/` có độ ưu tiên cao hơn.

### 🔴 Quan trọng — Ảnh hưởng đến Architecture

| # | Quyết định | Lựa chọn đề xuất | Alternatives |
|---|-----------|-----------------|--------------|
| D1 | **File Storage** | ✅ Cloudinary | MinIO (self-hosted, cần thêm service trong Docker) |
| D2 | **Frontend State Management** | ✅ Zustand (nhẹ hơn Redux) | Redux Toolkit, React Context |
| D3 | **UI Component Library** | ✅ shadcn/ui + Tailwind CSS | Ant Design, Material UI |

### 🟡 Quan trọng — Ảnh hưởng đến Scope

| # | Quyết định | Đề xuất | Ghi chú |
|---|-----------|---------|---------|
| D4 | **Promotion/Coupon trong MVP?** | ✅ Có luồng coupon cơ bản | Không mở rộng promotion engine |
| D5 | **Payment thật hay Mock?** | ✅ COD + ZaloPay sandbox | Webhook Must Have; polling reconciliation Should Have |
| D6 | **Permission riêng ngoài Role?** | ❌ Không — 2 Roles là đủ | Permission table thêm complexity không cần thiết cho đồ án |
| D7 | **Guest behavior tracking (`session_id`)?** | ✅ Có | Chỉ merge sau password login đã verify hoặc Google login thành công; registration chưa merge |
| D8 | **Customer cold-start xử lý thế nào?** | Dùng `rec:trending` | Cùng cơ chế một tầng với Guest, TTL 15 phút |

### 🟢 Kỹ thuật — Đã chốt

| # | Quyết định | Đề xuất | Ghi chú |
|---|-----------|---------|---------|
| D9 | **Primary Key: UUID?** | ✅ UUID (java.util.UUID, gen_random_uuid()) | Auto-increment đơn giản hơn nhưng less secure |
| D10 | **Inventory strategy: Reserve hay Deduct ngay?** | ✅ Reserve khi Order, Deduct khi DELIVERED | Phù hợp COD flow |
| D11 | **Login attempt lock?** | ✅ Soft lock 5 fails → 15 min (Redis-based) | Chỉ làm nếu Rate Limiting đã xong |
| D12 | **Recommendation cache: User-level hay Global?** | ✅ `rec:{userId}` + `rec:trending` fallback | TTL lần lượt 30 phút và 15 phút |
| D13 | **Seeder: Python hay Java?** | ✅ Python (Faker + flexible output) | Java DataFaker nếu muốn tất cả trong 1 project |
| D14 | **Email verification và provider?** | ✅ Link xác nhận qua RabbitMQ + Brevo SMTP | Password login bắt buộc verify; token hash TTL 24 giờ; cleanup sau 7 ngày |

### 📋 Trạng thái

Các quyết định trên là baseline tài liệu trước khi implementation. Bước tiếp theo sau giai đoạn phân tích là:
1. Tạo Git repository
2. Setup Docker Compose
3. Khởi tạo Spring Boot project
4. Bắt đầu Flyway migrations

---

*Plan created by: Antigravity AI · Role: Software Architect + Senior Java Backend Engineer + Database Architect*  
*Document path: `docs/PLAN-fashion-ecommerce.md`*  
*Status: **APPROVED DOCUMENTATION BASELINE** — implementation chưa bắt đầu.*

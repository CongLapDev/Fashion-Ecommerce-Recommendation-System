# DETAILED DESIGN DOCUMENT
## Use Case · ERD · Database · API · Implementation Plan

> **Tham chiếu:** [FINAL SYSTEM DESIGN ANALYSIS](implementation_plan.md)
> **Ngày:** 2026-08-25 · **Cập nhật:** 2026-08-27 (v1.2 — đồng bộ report-ready baseline)

---

## 1. USE CASE DIAGRAMS

### 1.1 Customer Use Cases

```plantuml
@startuml
left to right direction
skinparam shadowing false

actor Customer as CUST

package "Authentication" {
    usecase "Register" as UC_REG
    usecase "Verify Email" as UC_VERIFY_EMAIL
    usecase "Resend Verification" as UC_RESEND_VERIFY
    usecase "Login" as UC_LOGIN
    usecase "Login with Google" as UC_LOGIN_GOOGLE
    usecase "Logout" as UC_LOGOUT
    usecase "Change Password" as UC_CHPW
    usecase "Forgot Password" as UC_FORGOT
}

package "Profile Management" {
    usecase "View/Edit Profile" as UC_VIEW_PROF
    usecase "Manage Addresses" as UC_MANAGE_ADDR
}

package "Product Discovery" {
    usecase "Browse Products" as UC_BROWSE
    usecase "Search Products" as UC_SEARCH
    usecase "Filter/Sort" as UC_FILTER
    usecase "View Product Detail" as UC_DETAIL
    usecase "View Similar Products" as UC_SIMILAR
    usecase "View Recommendations" as UC_REC
}

package "Shopping" {
    usecase "Add to Cart" as UC_ADD_CART
    usecase "Update Cart" as UC_UPD_CART
    usecase "Remove from Cart" as UC_DEL_CART
    usecase "Add to Wishlist" as UC_ADD_WISH
    usecase "Remove from Wishlist" as UC_DEL_WISH
    usecase "Move Wishlist→Cart" as UC_WISH2CART
}

package "Checkout & Order" {
    usecase "Checkout" as UC_CHECKOUT
    usecase "Validate Cart" as UC_VALIDATE_CART
    usecase "Validate Stock" as UC_VALIDATE_STOCK
    usecase "Apply Coupon" as UC_APPLY_COUPON
    usecase "Create Order" as UC_CREATE_ORDER
    usecase "Process Payment" as UC_PROCESS_PAY
    usecase "Pay COD" as UC_PAY_COD
    usecase "Pay ZaloPay" as UC_PAY_ZALO
    usecase "Handle Signed Webhook" as UC_WEBHOOK_PAY
    usecase "Reconcile Payment Status" as UC_QUERY_PAY
    usecase "View Order History" as UC_VIEW_ORDERS
    usecase "View Order Detail" as UC_VIEW_ORDER_D
    usecase "Cancel Order" as UC_CANCEL
}

package "Social" {
    usecase "Write Review" as UC_REVIEW
    usecase "View Notifications" as UC_NOTIF
}

CUST -- UC_REG
CUST -- UC_VERIFY_EMAIL
CUST -- UC_RESEND_VERIFY
CUST -- UC_LOGIN
CUST -- UC_LOGIN_GOOGLE
CUST -- UC_LOGOUT
CUST -- UC_CHPW
CUST -- UC_FORGOT
CUST -- UC_VIEW_PROF
CUST -- UC_MANAGE_ADDR
CUST -- UC_BROWSE
CUST -- UC_SEARCH
CUST -- UC_DETAIL
CUST -- UC_ADD_CART
CUST -- UC_ADD_WISH
CUST -- UC_CHECKOUT
CUST -- UC_VIEW_ORDERS
CUST -- UC_REVIEW
CUST -- UC_NOTIF
CUST -- UC_REC

UC_FILTER ..> UC_BROWSE : <<extends>>
UC_VERIFY_EMAIL ..> UC_REG : <<extends>>\n[valid link]
UC_RESEND_VERIFY ..> UC_VERIFY_EMAIL : <<extends>>\n[not received or expired]
UC_DETAIL ..> UC_SIMILAR : <<includes>>
UC_CHECKOUT ..> UC_VALIDATE_CART : <<includes>>
UC_CHECKOUT ..> UC_VALIDATE_STOCK : <<includes>>
UC_APPLY_COUPON ..> UC_CHECKOUT : <<extends>>
UC_CHECKOUT ..> UC_PROCESS_PAY : <<includes>>
UC_CHECKOUT ..> UC_CREATE_ORDER : <<includes>>
UC_PAY_COD ..> UC_PROCESS_PAY : <<extends>>
UC_PAY_ZALO ..> UC_PROCESS_PAY : <<extends>>
UC_PAY_ZALO ..> UC_WEBHOOK_PAY : <<includes>>
UC_QUERY_PAY ..> UC_PAY_ZALO : <<extends — Should Have>>
UC_VIEW_ORDER_D ..> UC_VIEW_ORDERS : <<extends>>
UC_CANCEL ..> UC_VIEW_ORDER_D : <<extends>>
@enduml
```

### 1.2 Admin Use Cases

```plantuml
@startuml
left to right direction
skinparam shadowing false

actor Admin as ADMIN

package "Product Management" {
    usecase "CRUD Products" as UC_CRUD_PROD
    usecase "CRUD Variants" as UC_CRUD_VAR
    usecase "CRUD Images" as UC_CRUD_IMG
    usecase "CRUD Categories" as UC_CRUD_CAT
    usecase "CRUD Brands" as UC_CRUD_BRAND
}

package "Operations" {
    usecase "Manage Inventory" as UC_MANAGE_INV
    usecase "Manage Orders" as UC_MANAGE_ORD
    usecase "Update Order Status" as UC_UPDATE_STATUS
    usecase "Manage Users" as UC_MANAGE_USR
    usecase "CRUD Coupons" as UC_MANAGE_COUPON
}

package "Moderation" {
    usecase "Moderate Reviews" as UC_MOD_REVIEW
}

package "Analytics" {
    usecase "View Dashboard" as UC_DASHBOARD
}

ADMIN -- UC_CRUD_PROD
ADMIN -- UC_CRUD_CAT
ADMIN -- UC_CRUD_BRAND
ADMIN -- UC_MANAGE_INV
ADMIN -- UC_MANAGE_ORD
ADMIN -- UC_MANAGE_USR
ADMIN -- UC_MANAGE_COUPON
ADMIN -- UC_MOD_REVIEW
ADMIN -- UC_DASHBOARD

UC_UPDATE_STATUS ..> UC_MANAGE_ORD : <<extends>>
@enduml
```

### 1.3 Guest Use Cases

```plantuml
@startuml
left to right direction
skinparam shadowing false

actor Guest as GUEST

usecase "Browse Products" as UC_BROWSE_G
usecase "Search Products" as UC_SEARCH_G
usecase "View Product Detail" as UC_DETAIL_G
usecase "View Trending" as UC_POPULAR
usecase "View Fallback Recommendations" as UC_REC_FALLBACK
usecase "Register → Customer" as UC_REGISTER

GUEST -- UC_BROWSE_G
GUEST -- UC_SEARCH_G
GUEST -- UC_DETAIL_G
GUEST -- UC_POPULAR
GUEST -- UC_REC_FALLBACK
GUEST -- UC_REGISTER

UC_REC_FALLBACK ..> UC_POPULAR : simplified, no personalization
@enduml
```

### 1.4 External Actor: ZaloPay

```plantuml
@startuml
left to right direction
skinparam shadowing false

actor ZaloPay as ZALOPAY

usecase "Create Order API" as UC_CREATE_ZP
usecase "Query Order Status API" as UC_QUERY_ZP
usecase "Signed Payment Webhook" as UC_WEBHOOK_ZP
usecase "Redirect User to Payment" as UC_REDIRECT

ZALOPAY -- UC_CREATE_ZP
ZALOPAY -- UC_QUERY_ZP
ZALOPAY -- UC_WEBHOOK_ZP
ZALOPAY -- UC_REDIRECT
@enduml
```

---

## 2. ENTITY-RELATIONSHIP DIAGRAM

### 2.1 Full ERD

```plantuml
@startuml
hide circle
hide empty methods
skinparam classAttributeIconSize 0
skinparam linetype ortho
skinparam shadowing false

    ' ==================== IDENTITY & AUTH ====================
    class users {
        uuid id PK
        varchar email UK "NOT NULL, UNIQUE"
        varchar username UK "NOT NULL, UNIQUE"
        varchar password_hash "NOT NULL"
        varchar full_name "NOT NULL"
        varchar phone
        text avatar_url
        varchar status "ACTIVE|INACTIVE|BANNED"
        timestamptz email_verified_at "nullable"
        timestamptz created_at
        timestamptz updated_at
    }

    class roles {
        uuid id PK
        varchar name UK "ROLE_CUSTOMER|ROLE_ADMIN"
    }

    class user_roles {
        uuid user_id FK
        uuid role_id FK
    }

    class refresh_tokens {
        uuid id PK
        uuid user_id FK
        varchar token_hash UK "SHA-256"
        varchar device_info
        timestamptz expires_at
        boolean is_revoked
        timestamptz created_at
    }

    class email_verification_tokens {
        uuid id PK
        uuid user_id FK
        varchar token_hash UK "SHA-256"
        boolean is_used
        timestamptz expires_at "24 hours"
        timestamptz created_at
    }

    class password_reset_tokens {
        uuid id PK
        uuid user_id FK
        varchar token_hash UK
        boolean is_used
        timestamptz expires_at
        timestamptz created_at
    }

    class addresses {
        uuid id PK
        uuid user_id FK
        varchar full_name "NOT NULL"
        varchar phone "NOT NULL"
        varchar province "NOT NULL"
        varchar district "NOT NULL"
        varchar ward
        varchar street "NOT NULL"
        boolean is_default
        timestamptz created_at
        timestamptz updated_at
    }

    class security_audit_logs {
        uuid id PK
        uuid user_id FK "nullable"
        varchar event_type "NOT NULL"
        varchar ip_address
        varchar user_agent
        jsonb metadata
        timestamptz created_at
    }

    ' ==================== CATALOG ====================
    class categories {
        uuid id PK
        uuid parent_id FK "nullable, self-ref"
        varchar name "NOT NULL"
        varchar slug UK
        text description
        varchar image_url
        int sort_order
        boolean is_active
        timestamptz created_at
        timestamptz updated_at
    }

    class brands {
        uuid id PK
        varchar name UK
        varchar slug UK
        text description
        varchar logo_url
        boolean is_active
        timestamptz created_at
        timestamptz updated_at
        bigint version
    }

    class coupon_categories {
        uuid coupon_id FK
        uuid category_id FK
    }

    class products {
        uuid id PK
        uuid category_id FK
        uuid brand_id FK
        varchar name "NOT NULL"
        varchar slug UK
        text description
        varchar status "ACTIVE|INACTIVE|DRAFT|DISCONTINUED"
        varchar gender "MALE|FEMALE|UNISEX"
        varchar style "STREETWEAR|FORMAL|CASUAL|SPORT"
        varchar material
        decimal base_price "NOT NULL, >= 0"
        decimal avg_rating "DEFAULT 0, 0-5"
        int review_count "DEFAULT 0"
        int total_sold "DEFAULT 0"
        timestamptz created_at
        timestamptz updated_at
    }

    class product_variants {
        uuid id PK
        uuid product_id FK
        varchar sku UK
        varchar size
        varchar color
        varchar color_hex
        decimal price "NOT NULL, >= 0"
        decimal original_price
        text image_url
        boolean is_active
        timestamptz created_at
        timestamptz updated_at
    }

    class product_images {
        uuid id PK
        uuid product_id FK
        text image_url "NOT NULL"
        int sort_order
        boolean is_primary
        timestamptz created_at
    }

    class tags {
        uuid id PK
        varchar name UK
        varchar slug UK
    }

    class product_tags {
        uuid product_id FK
        uuid tag_id FK
    }

    ' ==================== INVENTORY ====================
    class inventory {
        uuid id PK
        uuid variant_id FK_UK "1:1"
        int quantity "DEFAULT 0, >= 0"
        int reserved_quantity "DEFAULT 0, >= 0"
        int reorder_threshold "DEFAULT 5"
        timestamptz updated_at
        bigint version "Optimistic lock backup"
    }

    ' ==================== COMMERCE ====================
    class carts {
        uuid id PK
        uuid user_id FK_UK "User has 0..1 Cart"
        timestamptz created_at
        timestamptz updated_at
    }

    class cart_items {
        uuid id PK
        uuid cart_id FK
        uuid variant_id FK
        int quantity "NOT NULL, > 0"
        timestamptz added_at
        timestamptz updated_at
    }

    class wishlist_items {
        uuid id PK
        uuid user_id FK
        uuid product_id FK
        timestamptz added_at
    }

    class orders {
        uuid id PK
        varchar order_number UK "FS-YYYYMMDD-NNNNN"
        uuid user_id FK
        -- Address snapshot (immutable copy)
        varchar shipping_name "snapshot"
        varchar shipping_phone "snapshot"
        varchar shipping_province "snapshot"
        varchar shipping_district "snapshot"
        varchar shipping_ward "snapshot"
        varchar shipping_street "snapshot"
        -- Shipping
        varchar shipping_method "STANDARD|EXPRESS"
        -- Financials
        decimal subtotal
        decimal shipping_fee
        decimal discount_amount
        decimal total_amount
        -- Payment
        varchar payment_method "COD|ZALOPAY"
        varchar payment_status "PENDING|PAID|FAILED|REFUNDED"
        -- Order status
        varchar status "PENDING|CONFIRMED|PROCESSING|SHIPPED|DELIVERED|COMPLETED|CANCELLED|RETURNED"
        varchar coupon_code
        text notes
        timestamptz ordered_at
        timestamptz updated_at
    }

    class order_items {
        uuid id PK
        uuid order_id FK
        uuid variant_id FK "nullable, ON DELETE SET NULL"
        varchar product_name_snapshot
        varchar variant_sku_snapshot
        varchar variant_size_snapshot
        varchar variant_color_snapshot
        text variant_image_snapshot
        decimal unit_price_snapshot
        int quantity "NOT NULL, > 0"
        decimal subtotal
    }

    class order_status_history {
        uuid id PK
        uuid order_id FK
        varchar status
        text note
        uuid changed_by FK "nullable"
        timestamptz created_at
    }

    class coupons {
        uuid id PK
        varchar code UK
        varchar type "PERCENTAGE|FIXED_AMOUNT"
        decimal value
        decimal min_order_amount
        decimal max_discount_amount
        int max_uses
        int used_count
        timestamptz starts_at
        timestamptz expires_at
        boolean is_active
        timestamptz created_at
    }

    class payment_transactions {
        uuid id PK
        uuid order_id FK
        varchar app_trans_id UK "ZaloPay transaction ID"
        varchar method "ZALOPAY"
        decimal amount
        varchar status "PENDING|SUCCESS|FAILED"
        varchar zp_trans_id "ZaloPay server transaction ID"
        jsonb raw_response "Full ZaloPay response"
        timestamptz created_at
        timestamptz updated_at
    }

    ' ==================== SOCIAL ====================
    class reviews {
        uuid id PK
        uuid user_id FK
        uuid product_id FK
        uuid order_item_id FK "nullable"
        smallint rating "1-5"
        text content
        varchar status "PENDING|APPROVED|REJECTED"
        timestamptz created_at
        timestamptz updated_at
    }

    ' ==================== PERSONALIZATION ====================
    class user_events {
        uuid id PK
        uuid user_id FK "nullable — NULL for Guest"
        varchar session_id "Guest session identifier, nullable"
        varchar event_type "VIEW_PRODUCT|ADD_TO_CART|ADD_TO_WISHLIST|PURCHASE|REVIEW"
        uuid product_id FK "nullable"
        uuid category_id FK "nullable"
        jsonb metadata
        timestamptz created_at
    }

    class user_preference_snapshots {
        uuid id PK
        uuid user_id FK_UK "User has 0..1 Snapshot"
        jsonb category_scores
        jsonb brand_scores
        jsonb tag_scores
        decimal avg_price_min
        decimal avg_price_max
        decimal preferred_price_center
        jsonb style_preferences
        timestamptz computed_at
    }

    class recommendation_logs {
        uuid id PK
        uuid user_id FK
        varchar type "IMPRESSION|CLICK"
        varchar source "homepage|pdp|category"
        jsonb product_ids
        uuid clicked_product_id FK "nullable"
        timestamptz created_at
    }

    ' ==================== NOTIFICATION ====================
    class notifications {
        uuid id PK
        uuid user_id FK
        varchar type "ORDER_STATUS|PROMOTION|SYSTEM"
        varchar title
        text content
        boolean is_read
        varchar ref_type "ORDER|PRODUCT"
        uuid ref_id
        timestamptz created_at
        timestamptz read_at
    }

    ' ==================== RELATIONSHIPS ====================
    users "1" -- "0..*" user_roles : has
    roles "1" -- "0..*" user_roles : assigned
    users "1" -- "0..*" refresh_tokens : owns
    users "1" -- "0..*" email_verification_tokens : verifies
    users "1" -- "0..*" password_reset_tokens : requests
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
    product_variants "1" -- "0..*" cart_items : in

    users "1" -- "1" carts : owns
    carts "1" -- "0..*" cart_items : contains

    users "1" -- "0..*" wishlist_items : wishlists
    products "1" -- "0..*" wishlist_items : wishlisted

    users "1" -- "0..*" orders : places
    orders "1" -- "0..*" order_items : contains
    orders "1" -- "0..*" order_status_history : has
    orders "1" -- "0..1" payment_transactions : paid_via

    users "1" -- "0..*" reviews : writes
    products "1" -- "0..*" reviews : receives

    users "1" -- "0..*" user_events : generates
    users "1" -- "0..1" user_preference_snapshots : has
    users "1" -- "0..*" recommendation_logs : tracked

    users "1" -- "0..*" notifications : receives
@enduml
```

---

## 3. POSTGRESQL DATABASE DESIGN

### 3.1 Flyway Migration Plan

```
db/migration/
├── V1__create_users_and_auth.sql
├── V2__create_catalog.sql
├── V3__create_inventory.sql
├── V4__create_commerce.sql
├── V5__create_payment.sql
├── V6__create_reviews.sql
├── V7__create_personalization.sql
├── V8__create_notifications.sql
├── V9__create_indexes.sql
├── V10__add_cloudinary_public_id.sql
└── V100__seed_master_data.sql          (dev profile only)
```

### 3.2 V1 — Users & Auth

```sql
-- V1__create_users_and_auth.sql

-- ============================================================
-- USERS
-- ============================================================
CREATE TABLE users (
    id              UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    email           VARCHAR(255)    NOT NULL,
    username        VARCHAR(50)     NOT NULL,
    password_hash   VARCHAR(255)    NOT NULL,
    full_name       VARCHAR(150)    NOT NULL,
    phone           VARCHAR(20),
    avatar_url      TEXT,
    status          VARCHAR(20)     NOT NULL DEFAULT 'ACTIVE'
                        CHECK (status IN ('ACTIVE', 'INACTIVE', 'BANNED')),
    email_verified_at TIMESTAMPTZ,
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_users_email    UNIQUE (email),
    CONSTRAINT uk_users_username UNIQUE (username)
);

CREATE INDEX idx_users_status ON users(status);
CREATE INDEX idx_users_unverified_created_at
    ON users(created_at) WHERE email_verified_at IS NULL;

-- ============================================================
-- ROLES
-- ============================================================
CREATE TABLE roles (
    id      UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    name    VARCHAR(50) NOT NULL,

    CONSTRAINT uk_roles_name UNIQUE (name)
);

INSERT INTO roles (name) VALUES ('ROLE_CUSTOMER'), ('ROLE_ADMIN');

-- ============================================================
-- USER_ROLES (Junction)
-- ============================================================
CREATE TABLE user_roles (
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role_id UUID NOT NULL REFERENCES roles(id) ON DELETE CASCADE,

    PRIMARY KEY (user_id, role_id)
);

-- ============================================================
-- REFRESH_TOKENS
-- ============================================================
CREATE TABLE refresh_tokens (
    id          UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID            NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash  VARCHAR(255)    NOT NULL,
    device_info VARCHAR(255),
    expires_at  TIMESTAMPTZ     NOT NULL,
    is_revoked  BOOLEAN         NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ     NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_refresh_tokens_hash UNIQUE (token_hash)
);

CREATE INDEX idx_refresh_tokens_user_id ON refresh_tokens(user_id);
CREATE INDEX idx_refresh_tokens_expires_at ON refresh_tokens(expires_at);

-- ============================================================
-- EMAIL_VERIFICATION_TOKENS
-- ============================================================
CREATE TABLE email_verification_tokens (
    id          UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID            NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash  VARCHAR(64)     NOT NULL,
    is_used     BOOLEAN         NOT NULL DEFAULT FALSE,
    expires_at  TIMESTAMPTZ     NOT NULL,
    created_at  TIMESTAMPTZ     NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_email_verification_hash UNIQUE (token_hash)
);

CREATE INDEX idx_email_verification_user_id ON email_verification_tokens(user_id);
CREATE INDEX idx_email_verification_expires_at ON email_verification_tokens(expires_at);

-- ============================================================
-- PASSWORD_RESET_TOKENS
-- ============================================================
CREATE TABLE password_reset_tokens (
    id          UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID            NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash  VARCHAR(255)    NOT NULL,
    is_used     BOOLEAN         NOT NULL DEFAULT FALSE,
    expires_at  TIMESTAMPTZ     NOT NULL,
    created_at  TIMESTAMPTZ     NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_password_reset_hash UNIQUE (token_hash)
);

CREATE INDEX idx_pw_reset_user_id ON password_reset_tokens(user_id);

-- ============================================================
-- ADDRESSES
-- ============================================================
CREATE TABLE addresses (
    id          UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID            NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    full_name   VARCHAR(150)    NOT NULL,
    phone       VARCHAR(20)     NOT NULL,
    province    VARCHAR(100)    NOT NULL,
    district    VARCHAR(100)    NOT NULL,
    ward        VARCHAR(100),
    street      VARCHAR(255)    NOT NULL,
    is_default  BOOLEAN         NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_addresses_user_id ON addresses(user_id);

-- ============================================================
-- SECURITY_AUDIT_LOGS
-- ============================================================
CREATE TABLE security_audit_logs (
    id          UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID            REFERENCES users(id) ON DELETE SET NULL,
    event_type  VARCHAR(50)     NOT NULL,
    ip_address  VARCHAR(45),
    user_agent  TEXT,
    metadata    JSONB,
    created_at  TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_audit_user_id ON security_audit_logs(user_id);
CREATE INDEX idx_audit_event_type ON security_audit_logs(event_type);
CREATE INDEX idx_audit_created_at ON security_audit_logs(created_at);
```

### 3.3 V2 — Catalog

```sql
-- V2__create_catalog.sql

-- ============================================================
-- CATEGORIES (self-referencing, max 2 levels)
-- ============================================================
CREATE TABLE categories (
    id          UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    parent_id   UUID            REFERENCES categories(id) ON DELETE SET NULL,
    name        VARCHAR(100)    NOT NULL,
    slug        VARCHAR(120)    NOT NULL,
    description TEXT,
    image_url   TEXT,
    sort_order  INT             NOT NULL DEFAULT 0,
    is_active   BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ     NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_categories_slug UNIQUE (slug)
);

CREATE INDEX idx_categories_parent_id ON categories(parent_id);

-- ============================================================
-- BRANDS
-- ============================================================
CREATE TABLE brands (
    id          UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    name        VARCHAR(100)    NOT NULL,
    slug        VARCHAR(120)    NOT NULL,
    description TEXT,
    logo_url    TEXT,
    is_active   BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ     NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_brands_name UNIQUE (name),
    CONSTRAINT uk_brands_slug UNIQUE (slug)
);

-- ============================================================
-- PRODUCTS
-- ============================================================
CREATE TABLE products (
    id              UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    category_id     UUID            NOT NULL REFERENCES categories(id),
    brand_id        UUID            NOT NULL REFERENCES brands(id),
    name            VARCHAR(300)    NOT NULL,
    slug            VARCHAR(350)    NOT NULL,
    description     TEXT,
    status          VARCHAR(20)     NOT NULL DEFAULT 'ACTIVE'
                        CHECK (status IN ('ACTIVE', 'INACTIVE', 'DRAFT', 'DISCONTINUED')),
    gender          VARCHAR(20)     CHECK (gender IN ('MALE', 'FEMALE', 'UNISEX')),
    style           VARCHAR(50),
    material        VARCHAR(100),
    base_price      DECIMAL(12,2)   NOT NULL CHECK (base_price >= 0),
    avg_rating      DECIMAL(3,2)    NOT NULL DEFAULT 0
                        CHECK (avg_rating BETWEEN 0 AND 5),
    review_count    INT             NOT NULL DEFAULT 0,
    total_sold      INT             NOT NULL DEFAULT 0,
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_products_slug UNIQUE (slug)
);

-- ============================================================
-- PRODUCT_VARIANTS
-- ============================================================
CREATE TABLE product_variants (
    id              UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    product_id      UUID            NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    sku             VARCHAR(100)    NOT NULL,
    size            VARCHAR(20),
    color           VARCHAR(50),
    color_hex       VARCHAR(7),
    price           DECIMAL(12,2)   NOT NULL CHECK (price >= 0),
    original_price  DECIMAL(12,2)   CHECK (original_price >= 0),
    image_url       TEXT,
    is_active       BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_variants_sku UNIQUE (sku)
);

CREATE INDEX idx_variants_product_id ON product_variants(product_id);

-- ============================================================
-- PRODUCT_IMAGES
-- ============================================================
CREATE TABLE product_images (
    id          UUID    PRIMARY KEY DEFAULT gen_random_uuid(),
    product_id  UUID    NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    image_url   TEXT    NOT NULL,
    sort_order  INT     NOT NULL DEFAULT 0,
    is_primary  BOOLEAN NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_images_product_id ON product_images(product_id);

-- ============================================================
-- TAGS
-- ============================================================
CREATE TABLE tags (
    id      UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    name    VARCHAR(50) NOT NULL,
    slug    VARCHAR(60) NOT NULL,

    CONSTRAINT uk_tags_name UNIQUE (name),
    CONSTRAINT uk_tags_slug UNIQUE (slug)
);

-- ============================================================
-- PRODUCT_TAGS (Junction)
-- ============================================================
CREATE TABLE product_tags (
    product_id  UUID    NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    tag_id      UUID    NOT NULL REFERENCES tags(id) ON DELETE CASCADE,

    PRIMARY KEY (product_id, tag_id)
);
```

### 3.4 V3 — Inventory

```sql
-- V3__create_inventory.sql

CREATE TABLE inventory (
    id                  UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    variant_id          UUID        NOT NULL REFERENCES product_variants(id) ON DELETE CASCADE,
    quantity            INT         NOT NULL DEFAULT 0 CHECK (quantity >= 0),
    reserved_quantity   INT         NOT NULL DEFAULT 0 CHECK (reserved_quantity >= 0),
    reorder_threshold   INT         NOT NULL DEFAULT 5,
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    version             BIGINT      NOT NULL DEFAULT 0,

    CONSTRAINT uk_inventory_variant UNIQUE (variant_id),
    CONSTRAINT chk_reserved_lte_quantity CHECK (reserved_quantity <= quantity)
);
```

### 3.5 V4 — Commerce

```sql
-- V4__create_commerce.sql

-- ============================================================
-- CARTS (each User has 0..1 Cart; each Cart belongs to 1 User)
-- ============================================================
CREATE TABLE carts (
    id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_carts_user UNIQUE (user_id)
);

-- ============================================================
-- CART_ITEMS
-- ============================================================
CREATE TABLE cart_items (
    id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    cart_id     UUID        NOT NULL REFERENCES carts(id) ON DELETE CASCADE,
    variant_id  UUID        NOT NULL REFERENCES product_variants(id),
    quantity    INT         NOT NULL CHECK (quantity > 0),
    added_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_cart_items_cart_variant UNIQUE (cart_id, variant_id)
);

-- ============================================================
-- WISHLIST_ITEMS (no separate wishlist table — directly on user)
-- ============================================================
CREATE TABLE wishlist_items (
    id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    product_id  UUID        NOT NULL REFERENCES products(id) ON DELETE CASCADE,
    added_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_wishlist_user_product UNIQUE (user_id, product_id)
);

-- ============================================================
-- COUPONS
-- ============================================================
CREATE TABLE coupons (
    id                  UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    code                VARCHAR(50)     NOT NULL,
    type                VARCHAR(20)     NOT NULL
                            CHECK (type IN ('PERCENTAGE', 'FIXED_AMOUNT')),
    value               DECIMAL(12,2)   NOT NULL CHECK (value > 0),
    min_order_amount    DECIMAL(12,2)   DEFAULT 0,
    max_discount_amount DECIMAL(12,2),
    max_uses            INT,
    used_count          INT             NOT NULL DEFAULT 0,
    starts_at           TIMESTAMPTZ     NOT NULL,
    expires_at          TIMESTAMPTZ     NOT NULL,
    is_active           BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_coupons_code UNIQUE (code)
);

-- ============================================================
-- ORDERS
-- ============================================================
CREATE TABLE orders (
    id                  UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    order_number        VARCHAR(20)     NOT NULL,
    user_id             UUID            NOT NULL REFERENCES users(id),
    -- Address snapshot (immutable copy)
    shipping_name       VARCHAR(150)    NOT NULL,
    shipping_phone      VARCHAR(20)     NOT NULL,
    shipping_province   VARCHAR(100)    NOT NULL,
    shipping_district   VARCHAR(100)    NOT NULL,
    shipping_ward       VARCHAR(100),
    shipping_street     VARCHAR(255)    NOT NULL,
    -- Shipping
    shipping_method     VARCHAR(10)     NOT NULL DEFAULT 'STANDARD'
                            CHECK (shipping_method IN ('STANDARD', 'EXPRESS')),
    -- Financials
    subtotal            DECIMAL(12,2)   NOT NULL,
    shipping_fee        DECIMAL(12,2)   NOT NULL DEFAULT 0,
    discount_amount     DECIMAL(12,2)   NOT NULL DEFAULT 0,
    total_amount        DECIMAL(12,2)   NOT NULL,
    -- Payment
    payment_method      VARCHAR(30)     NOT NULL DEFAULT 'COD'
                            CHECK (payment_method IN ('COD', 'ZALOPAY')),
    payment_status      VARCHAR(20)     NOT NULL DEFAULT 'PENDING'
                            CHECK (payment_status IN ('PENDING', 'PAID', 'FAILED', 'REFUNDED')),
    -- Order status (state machine — see §5.4 in 01-project-overview.md)
    status              VARCHAR(30)     NOT NULL DEFAULT 'PENDING'
                            CHECK (status IN (
                                'PENDING', 'CONFIRMED', 'PROCESSING',
                                'SHIPPED', 'DELIVERED', 'COMPLETED',
                                'CANCELLED', 'RETURNED'
                            )),
    coupon_code         VARCHAR(50),
    notes               TEXT,
    ordered_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_orders_number UNIQUE (order_number)
);

CREATE INDEX idx_orders_user_id ON orders(user_id);
CREATE INDEX idx_orders_status ON orders(status);

-- ============================================================
-- ORDER_ITEMS (with product snapshots)
-- ============================================================
CREATE TABLE order_items (
    id                      UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id                UUID            NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    variant_id              UUID            REFERENCES product_variants(id) ON DELETE SET NULL,
    -- Snapshot at order time
    product_name_snapshot   VARCHAR(300)    NOT NULL,
    variant_sku_snapshot    VARCHAR(100)    NOT NULL,
    variant_size_snapshot   VARCHAR(20),
    variant_color_snapshot  VARCHAR(50),
    variant_image_snapshot  TEXT,
    unit_price_snapshot     DECIMAL(12,2)   NOT NULL,
    quantity                INT             NOT NULL CHECK (quantity > 0),
    subtotal                DECIMAL(12,2)   NOT NULL
);

CREATE INDEX idx_order_items_order_id ON order_items(order_id);

-- ============================================================
-- ORDER_STATUS_HISTORY
-- ============================================================
CREATE TABLE order_status_history (
    id          UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id    UUID            NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
    status      VARCHAR(30)     NOT NULL
                    CHECK (status IN (
                        'PENDING', 'CONFIRMED', 'PROCESSING',
                        'SHIPPED', 'DELIVERED', 'COMPLETED',
                        'CANCELLED', 'RETURNED'
                    )),
    note        TEXT,
    changed_by  UUID            REFERENCES users(id) ON DELETE SET NULL,
    created_at  TIMESTAMPTZ     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_status_history_order ON order_status_history(order_id);
```

### 3.6 V5 — Payment

```sql
-- V5__create_payment.sql

CREATE TABLE payment_transactions (
    id              UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id        UUID            NOT NULL REFERENCES orders(id),
    app_trans_id    VARCHAR(100)    NOT NULL,
    method          VARCHAR(30)     NOT NULL DEFAULT 'ZALOPAY',
    amount          DECIMAL(12,2)   NOT NULL,
    status          VARCHAR(20)     NOT NULL DEFAULT 'PENDING'
                        CHECK (status IN ('PENDING', 'SUCCESS', 'FAILED')),
    zp_trans_id     VARCHAR(100),
    raw_response    JSONB,
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ     NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_payment_app_trans_id UNIQUE (app_trans_id),
    CONSTRAINT uk_payment_order UNIQUE (order_id)
);

CREATE INDEX idx_payment_order_id ON payment_transactions(order_id);
CREATE INDEX idx_payment_status ON payment_transactions(status);
```

### 3.7 V6 — Reviews

```sql
-- V6__create_reviews.sql

CREATE TABLE reviews (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID        NOT NULL REFERENCES users(id),
    product_id      UUID        NOT NULL REFERENCES products(id),
    order_item_id   UUID        REFERENCES order_items(id) ON DELETE SET NULL,
    rating          SMALLINT    NOT NULL CHECK (rating BETWEEN 1 AND 5),
    content         TEXT,
    status          VARCHAR(20) NOT NULL DEFAULT 'PENDING'
                        CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_reviews_user_product UNIQUE (user_id, product_id),
    CONSTRAINT uk_reviews_order_item UNIQUE (order_item_id)
);

CREATE INDEX idx_reviews_product_id ON reviews(product_id);
```

### 3.8 V7 — Personalization

```sql
-- V7__create_personalization.sql

-- ============================================================
-- USER_EVENTS (Behavior Tracking)
-- ============================================================
CREATE TABLE user_events (
    id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID        REFERENCES users(id) ON DELETE SET NULL,
    session_id  VARCHAR(64),
    event_type  VARCHAR(30) NOT NULL
                    CHECK (event_type IN (
                        'VIEW_PRODUCT', 'ADD_TO_CART', 'ADD_TO_WISHLIST',
                        'PURCHASE', 'REVIEW'
                    )),
    product_id  UUID        REFERENCES products(id) ON DELETE SET NULL,
    category_id UUID        REFERENCES categories(id) ON DELETE SET NULL,
    metadata    JSONB,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    -- Each event must belong to a user OR a session (Guest)
    CONSTRAINT chk_event_identity CHECK (user_id IS NOT NULL OR session_id IS NOT NULL)
);

-- ============================================================
-- USER_PREFERENCE_SNAPSHOTS (Materialized Preference Profile)
-- ============================================================
CREATE TABLE user_preference_snapshots (
    id                      UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                 UUID            NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    category_scores         JSONB           NOT NULL DEFAULT '{}',
    brand_scores            JSONB           NOT NULL DEFAULT '{}',
    tag_scores              JSONB           NOT NULL DEFAULT '{}',
    avg_price_min           DECIMAL(12,2),
    avg_price_max           DECIMAL(12,2),
    preferred_price_center  DECIMAL(12,2),
    style_preferences       JSONB           DEFAULT '{}',
    computed_at             TIMESTAMPTZ     NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_user_pref_user UNIQUE (user_id)
);

-- ============================================================
-- RECOMMENDATION_LOGS (Impression & Click Tracking)
-- ============================================================
CREATE TABLE recommendation_logs (
    id                  UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    type                VARCHAR(20) NOT NULL CHECK (type IN ('IMPRESSION', 'CLICK')),
    source              VARCHAR(30),
    product_ids         JSONB,
    clicked_product_id  UUID        REFERENCES products(id) ON DELETE SET NULL,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
```

### 3.9 V8 — Notifications

```sql
-- V8__create_notifications.sql

CREATE TABLE notifications (
    id          UUID            PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID            NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    type        VARCHAR(30)     NOT NULL
                    CHECK (type IN ('ORDER_STATUS', 'PROMOTION', 'SYSTEM')),
    title       VARCHAR(255)    NOT NULL,
    content     TEXT,
    is_read     BOOLEAN         NOT NULL DEFAULT FALSE,
    ref_type    VARCHAR(30),
    ref_id      UUID,
    created_at  TIMESTAMPTZ     NOT NULL DEFAULT NOW(),
    read_at     TIMESTAMPTZ
);

CREATE INDEX idx_notifications_user_id ON notifications(user_id);
CREATE INDEX idx_notifications_user_unread ON notifications(user_id, is_read) WHERE is_read = FALSE;
```

### 3.10 V9 — Performance Indexes

```sql
-- V9__create_indexes.sql

-- ============================================================
-- PRODUCT BROWSING (most frequent queries)
-- ============================================================
CREATE INDEX idx_products_category ON products(category_id);
CREATE INDEX idx_products_brand ON products(brand_id);
CREATE INDEX idx_products_status_category ON products(status, category_id);
CREATE INDEX idx_products_status_brand ON products(status, brand_id);
CREATE INDEX idx_products_status_price ON products(status, base_price);
CREATE INDEX idx_products_status_gender ON products(status, gender);

-- Partial indexes for common sorted lists
CREATE INDEX idx_products_trending ON products(total_sold DESC)
    WHERE status = 'ACTIVE';
CREATE INDEX idx_products_newest ON products(created_at DESC)
    WHERE status = 'ACTIVE';
CREATE INDEX idx_products_top_rated ON products(avg_rating DESC)
    WHERE status = 'ACTIVE' AND review_count > 0;

-- Recommendation composite
CREATE INDEX idx_products_recommendation ON products(status, gender, style, base_price)
    WHERE status = 'ACTIVE';

-- Full-text search (PostgreSQL tsvector)
CREATE INDEX idx_products_search ON products
    USING GIN (to_tsvector('simple', name || ' ' || COALESCE(description, '')));

-- ============================================================
-- ORDER QUERIES
-- ============================================================
CREATE INDEX idx_orders_user_status ON orders(user_id, status);
CREATE INDEX idx_orders_status_date ON orders(status, ordered_at DESC);

-- ============================================================
-- USER EVENTS (Recommendation Engine — HOT PATH)
-- ============================================================
CREATE INDEX idx_events_user_type_date ON user_events(user_id, event_type, created_at DESC);
CREATE INDEX idx_events_product ON user_events(product_id) WHERE product_id IS NOT NULL;
CREATE INDEX idx_events_user_created ON user_events(user_id, created_at DESC);

-- Guest session merge (UPDATE user_events SET user_id=? WHERE session_id=? AND user_id IS NULL)
CREATE INDEX idx_events_session_id ON user_events(session_id)
    WHERE session_id IS NOT NULL AND user_id IS NULL;

-- ============================================================
-- RECOMMENDATION LOGS
-- ============================================================
CREATE INDEX idx_rec_logs_user_type ON recommendation_logs(user_id, type, created_at);

-- ============================================================
-- REVIEWS
-- ============================================================
CREATE INDEX idx_reviews_product_status ON reviews(product_id, status);
```

### 3.11 V10 — Cloudinary Asset Identity

```sql
-- V10__add_cloudinary_public_id.sql
ALTER TABLE product_images
    ADD COLUMN cloudinary_public_id VARCHAR(255);

CREATE UNIQUE INDEX uk_product_images_cloudinary_public_id
    ON product_images(cloudinary_public_id)
    WHERE cloudinary_public_id IS NOT NULL;
```

`image_url` phục vụ hiển thị qua CDN, còn `cloudinary_public_id` là định danh quản lý dùng để destroy asset và rollback upload khi transaction database thất bại. Cột nullable để migration tương thích dữ liệu cũ; seed dev backfill từ URL Cloudinary hiện có.

### 3.12 Table Count Summary

| Migration | Tables Created | Count |
|-----------|---------------|-------|
| V1 | users, roles, user_roles, refresh_tokens, email_verification_tokens, password_reset_tokens, addresses, security_audit_logs | 8 |
| V2 | categories, brands, products, product_variants, product_images, tags, product_tags | 7 |
| V3 | inventory | 1 |
| V4 | carts, cart_items, wishlist_items, coupons, orders, order_items, order_status_history | 7 |
| V5 | payment_transactions | 1 |
| V6 | reviews | 1 |
| V7 | user_events, user_preference_snapshots, recommendation_logs | 3 |
| V8 | notifications | 1 |
| **Total** | | **29 tables** |

---

## 4. API DESIGN

### 4.1 Standard Response Format

```json
// Success
{
  "success": true,
  "data": { ... },
  "message": "Operation successful"
}

// Success with pagination
{
  "success": true,
  "data": {
    "content": [ ... ],
    "page": 0,
    "size": 20,
    "totalElements": 150,
    "totalPages": 8,
    "last": false
  }
}

// Error
{
  "success": false,
  "error": {
    "code": "INSUFFICIENT_STOCK",
    "message": "Product X has only 1 item available",
    "timestamp": "2026-08-25T15:30:00Z",
    "path": "/api/v1/orders/checkout"
  }
}
```

### 4.2 Auth Endpoints

| Method | Path | Auth | Description | Request Body | Response |
|--------|------|------|-------------|-------------|---------|
| POST | `/api/v1/auth/register` | — | Đăng ký, tạo account chưa xác minh và publish verification event | `{email, username, password, fullName}` | `201` `{userId, email, verificationRequired: true}` |
| POST | `/api/v1/auth/verify-email` | — | Xác minh token sau thao tác xác nhận trên frontend | `{token}` | `200`; không tự login |
| POST | `/api/v1/auth/verification/resend` | — | Vô hiệu token cũ và gửi link mới; response chung chống enumeration | `{email}` | `200` |
| POST | `/api/v1/auth/login` | — | Đăng nhập; yêu cầu `status=ACTIVE` và email đã xác minh | `{email, password, sessionId?}` | `200` token hoặc `403 EMAIL_NOT_VERIFIED` |
| POST | `/api/v1/auth/refresh` | — | Refresh token | `{refreshToken}` | `200` `{accessToken, refreshToken, expiresIn}` |
| POST | `/api/v1/auth/logout` | Customer | Đăng xuất | `{refreshToken}` | `200` |
| POST | `/api/v1/auth/forgot-password` | — | Quên mật khẩu | `{email}` | `200` (always, prevent email enumeration) |
| POST | `/api/v1/auth/reset-password` | — | Đặt lại MK | `{token, newPassword}` | `200` |

> Verification token là giá trị ngẫu nhiên 256-bit, backend chỉ lưu SHA-256 hash, dùng một lần và hết hạn sau 24 giờ. Link email trỏ tới `${FRONTEND_BASE_URL}/verify-email?token=...`; trang frontend yêu cầu người dùng bấm xác nhận rồi mới `POST` token để tránh link scanner tự kích hoạt. Forgot-password chỉ phát email cho account đã xác minh nhưng luôn trả response chung.

### 4.3 User & Profile Endpoints

| Method | Path | Auth | Description | Request/Response |
|--------|------|------|-------------|-----------------|
| GET | `/api/v1/profile` | Customer | Xem profile | → UserProfileResponse |
| PUT | `/api/v1/profile` | Customer | Cập nhật profile | ← `{fullName, phone, avatarUrl}` |
| PUT | `/api/v1/profile/password` | Customer | Đổi mật khẩu | ← `{currentPassword, newPassword}` |
| GET | `/api/v1/addresses` | Customer | Danh sách địa chỉ | → List\<AddressResponse\> |
| POST | `/api/v1/addresses` | Customer | Thêm địa chỉ | ← AddressRequest → `201` AddressResponse |
| PUT | `/api/v1/addresses/{id}` | Customer | Sửa địa chỉ | ← AddressRequest |
| DELETE | `/api/v1/addresses/{id}` | Customer | Xóa địa chỉ | → `204` |
| PUT | `/api/v1/addresses/{id}/default` | Customer | Set default | → `200` |

### 4.4 Catalog Endpoints (Public)

| Method | Path | Auth | Description | Query Params |
|--------|------|------|-------------|-------------|
| GET | `/api/v1/categories` | — | Danh sách categories | — |
| GET | `/api/v1/categories/{slug}` | — | Category detail + subcategories | — |
| GET | `/api/v1/brands` | — | Danh sách brands | — |
| GET | `/api/v1/tags` | — | Danh sách tag | — |
| GET | `/api/v1/products` | — | Product list (filter/sort/page) | `?categoryId=&brandId=&gender=&style=&minPrice=&maxPrice=&sort=newest|price_asc|price_desc|popular|rating&page=0&size=20` |
| GET | `/api/v1/products/{slug}` | — | Product detail (variants, images, reviews) | — |
| GET | `/api/v1/products/search` | — | Tìm kiếm | `?q=keyword&page=0&size=20` |

### 4.5 Cart Endpoints

Guest Cart chỉ tồn tại ở frontend trong `localStorage`, với schema version 2. Metadata hiển thị được chụp từ Product Detail tại thời điểm thêm và không phải nguồn dữ liệu tin cậy cho giá/tồn kho khi merge:

```json
{
  "version": 2,
  "items": [
    {
      "variantId": "UUID",
      "quantity": 2,
      "addedAt": "2026-09-29T10:00:00Z",
      "productName": "Áo sơ mi Oxford",
      "thumbnailUrl": "https://...",
      "price": 499000
    }
  ]
}
```

Payload `localStorage` version 1 cũ được frontend bỏ qua an toàn như cart rỗng. Trước khi gọi merge, frontend chỉ ánh xạ `variantId`, `quantity`, `addedAt` sang request contract version 1; `productName`, `thumbnailUrl`, `price` không được gửi. Backend luôn tự tra cứu catalog, giá, trạng thái và tồn kho thật.

Backend áp dụng `MAX_QUANTITY_PER_VARIANT = 10`. Cart chỉ đọc tồn kho qua `InventoryFacade.getAvailability()`; thêm/sửa/merge cart không reserve tồn kho. Response item dùng cấu trúc `CartItemResponse {id, variantId, productId, productName, sku, size, color, imageUrl, unitPrice, quantity, availableQuantity, lineTotal}`; `CartResponse {items, subtotal}`.

| Method | Path | Auth | Request | Success response |
|--------|------|------|---------|------------------|
| GET | `/api/v1/cart` | Customer | — | `200 CartResponse` (cart chưa có trả danh sách rỗng) |
| POST | `/api/v1/cart/items` | Customer | `{variantId, quantity}` | `201 CartResponse` |
| PUT | `/api/v1/cart/items/{itemId}` | Customer | `{quantity}` | `200 CartResponse` |
| DELETE | `/api/v1/cart/items/{itemId}` | Customer | — | `204` |
| POST | `/api/v1/cart/merge` | Customer | `{version: 1, items: [{variantId, quantity, addedAt}]}` | `200 {cart: CartResponse, skippedItems: [{variantId, reason}]}` |

**Merge contract:** sau password login hoặc Google login thành công, frontend tự động gọi `/api/v1/cart/merge` trước khi điều hướng; không có màn hình xác nhận. Với variant trùng, `requestedQuantity = max(serverQuantity, guestQuantity)` và quantity lưu cuối cùng là `min(MAX_QUANTITY_PER_VARIANT, availableQuantity, requestedQuantity)`. Variant đã xóa, ngừng bán hoặc hết hàng được bỏ qua mà không làm lỗi toàn bộ request; `reason` lần lượt là `VARIANT_NOT_FOUND`, `VARIANT_INACTIVE` hoặc `OUT_OF_STOCK`. Guest Cart chỉ bị xóa sau response merge `2xx`; nếu request lỗi thì giữ nguyên để thử lại. Merge không đảm bảo idempotent tuyệt đối nếu server cart bị sửa đồng thời ở nơi khác trong lúc merge.

**Validation và lỗi:** `version` chỉ nhận `1`; `items[].variantId`, `items[].quantity` và `items[].addedAt` là bắt buộc; quantity đề nghị phải dương. CRUD Customer giới hạn quantity trong `1..10` và không chấp nhận vượt `availableQuantity`. Các mã lỗi gồm `VALIDATION_ERROR` (`400`), `CART_ITEM_NOT_FOUND` (`404`), `CATALOG_VARIANT_NOT_FOUND` (`404`), `CART_VARIANT_UNAVAILABLE` (`409`) và `INSUFFICIENT_STOCK` (`409`). Frontend hiển thị mọi lỗi qua `getErrorMessage()`.

### 4.6 Wishlist Endpoints

Wishlist chỉ hỗ trợ Customer đã đăng nhập; đây là xác nhận ràng buộc `wishlist_items.user_id NOT NULL` hiện có, không phải thu hẹp phạm vi. Response dùng `WishlistItemResponse {id, productId, productName, slug, imageUrl, minPrice, addedAt}`.

| Method | Path | Auth | Request | Success response |
|--------|------|------|---------|------------------|
| GET | `/api/v1/wishlist` | Customer | — | `200 {items: WishlistItemResponse[]}` |
| POST | `/api/v1/wishlist/items` | Customer | `{productId}` | `201 WishlistItemResponse` |
| DELETE | `/api/v1/wishlist/items/{productId}` | Customer | — | `204` |

Các mã lỗi gồm `VALIDATION_ERROR` (`400`), `CATALOG_PRODUCT_NOT_FOUND` (`404`), `WISHLIST_ITEM_NOT_FOUND` (`404`), `WISHLIST_ITEM_EXISTS` (`409`) và lỗi xác thực/phân quyền chuẩn `UNAUTHORIZED`/`FORBIDDEN`. Frontend hiển thị mọi lỗi qua `getErrorMessage()`.

### 4.7 Order Endpoints

| Method | Path | Auth | Description | Request Body |
|--------|------|------|-------------|-------------|
| POST | `/api/v1/orders/checkout` | Customer | Đặt hàng | ← `{addressId, paymentMethod, shippingMethod, couponCode?, notes?}` → OrderResponse or `{orderId, zaloPayUrl}` |
| GET | `/api/v1/orders` | Customer | Lịch sử đơn hàng | `?status=&page=0&size=10` → Page\<OrderSummaryResponse\> |
| GET | `/api/v1/orders/{id}` | Customer | Chi tiết đơn hàng | → OrderDetailResponse |
| POST | `/api/v1/orders/{id}/cancel` | Customer | Hủy đơn | ← `{reason?}` → `200` |

### 4.8 Payment Endpoints

| Method | Path | Auth | Description | Response |
|--------|------|------|-------------|---------|
| Internal | `PaymentFacade.create(...)` | Order module | Tạo ZaloPay order sau khi Phase 8 đã tạo Order `PENDING`; không mở API Customer riêng để tránh bỏ qua kiểm tra ownership | → `PaymentSession` |
| POST | `/api/v1/payments/zalopay/callback` | ZaloPay signature | Nhận kết quả chính, verify MAC rồi cập nhật Order qua `PaymentCallbackHandler` | → `{return_code, return_message}` |
| Scheduled | `PaymentReconciler` | System | Query reconciliation fallback cho transaction `PENDING`, dùng cùng idempotent completion handler | — |

Mỗi Order có tối đa một payment attempt. `create()` khóa Order và commit transaction `PENDING` trước khi gọi ZaloPay; mọi lần gọi đồng thời hoặc retry đều dùng lại cùng `app_trans_id`. `SUCCESS`/`FAILED` là trạng thái cuối đối với `create()`; một lần thanh toán mới cần một Order mới cho tới khi có thiết kế settlement nhiều attempt rõ ràng.

### 4.9 Review Endpoints

| Method | Path | Auth | Description | Request / Query | Success Response |
|--------|------|------|-------------|-----------------|------------------|
| GET | `/api/v1/products/{productId}/reviews` | Public | Danh sách đánh giá đã duyệt của sản phẩm | `?page=0&size=10&sort=newest\|rating_desc\|rating_asc` | `200 PageResponse<ReviewResponse>` |
| GET | `/api/v1/products/{productId}/reviews/summary` | Public | Thống kê đánh giá trung bình & phân bổ số sao | — | `200 ApiResponse<ProductReviewSummaryResponse>` |
| GET | `/api/v1/products/{productId}/reviews/eligibility` | Customer | Kiểm tra điều kiện đánh giá sản phẩm | `?orderItemId=` (optional) | `200 ApiResponse<ReviewEligibilityResponse>` |
| POST | `/api/v1/reviews` | Customer | Gửi đánh giá cho sản phẩm đã mua | `{productId, orderItemId?, rating, content}` | `201 ApiResponse<ReviewResponse>` (status `PENDING`) |
| GET | `/api/v1/admin/reviews` | ROLE_ADMIN | Quản lý danh sách đánh giá của hệ thống | `?status=PENDING\|APPROVED\|REJECTED&page=0&size=20` | `200 ApiResponse<PageResponse<AdminReviewResponse>>` |
| PUT | `/api/v1/admin/reviews/{id}/status` | ROLE_ADMIN | Phê duyệt hoặc từ chối đánh giá | `{status: "APPROVED" \| "REJECTED"}` | `200 ApiResponse<AdminReviewResponse>` |

**Review State Machine & Rules:**
- State machine nghiêm ngặt: chỉ cho phép `PENDING → APPROVED` hoặc `PENDING → REJECTED`.
- Trạng thái `APPROVED` và `REJECTED` là terminal states: chuyển đổi chéo giữa `APPROVED` và `REJECTED` bị từ chối với lỗi `400 INVALID_STATUS_TRANSITION`.
- Gửi lại cùng trạng thái terminal là idempotent (no-op, không tính toán lại hay làm sai lệch aggregate).
- Moderation lấy pessimistic write lock theo thứ tự ổn định Product (`CatalogRatingUpdater.lockProductForModeration`) → Review (`ReviewRepository.findByIdForUpdate`) trong cùng transaction cập nhật trạng thái review và `products.avg_rating / review_count`.
- Khi không còn review approved nào, `avg_rating = 0.00` và `review_count = 0`.

**Purchase Eligibility Rules:**
- Khách hàng chỉ được đánh giá sản phẩm đã mua trong đơn hàng thuộc chính họ có trạng thái `DELIVERED` hoặc `COMPLETED`.
- Nếu truyền `orderItemId`: hệ thống xác minh item thuộc user, thuộc product và order hợp lệ.
- Nếu không truyền: hệ thống tự động resolve order item hợp lệ mới nhất qua `PurchaseEligibilityReader`.
- Unique constraints: 1 review / (user, product) (`uk_reviews_user_product`), 1 review / order item (`uk_reviews_order_item`).

**Error Contract:**
- `REVIEW_NOT_FOUND`: 404
- `PRODUCT_NOT_FOUND`: 404
- `PURCHASE_REQUIRED`: 403
- `ORDER_ITEM_NOT_ELIGIBLE`: 403
- `ALREADY_REVIEWED`: 409
- `ORDER_ITEM_ALREADY_REVIEWED`: 409
- `INVALID_STATUS_TRANSITION`: 400
- `VALIDATION_ERROR`: 400

**Event & Notification Contract:**
- `ReviewService` gọi `RabbitMQProducer.publish(...)` đúng một lần. Producer đăng ký một callback `afterCommit`; commit publish một event `ReviewCreatedMessage` qua `review.created`, rollback publish 0 event.
- Notification Consumer tạo 2 thông báo:
  1. Gửi cho tất cả Admin (`findAdminUserIds`): tiêu đề "New Review Pending Moderation", thông báo review mới đang chờ duyệt.
  2. Gửi cho Customer: tiêu đề "Review Submitted", xác nhận đánh giá đã gửi và đang chờ ban quản trị xét duyệt (không nói review đã được công khai).

**Public Review Privacy & Read Performance:**
- `ReviewResponse` chỉ trả `authorName` và `authorAvatar`, không công khai `userId`.
- Author của một trang review được tải bằng một lần gọi batch `UserReadPort.findByIds(...)`, không query từng user.

### 4.10 Recommendation Endpoints

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| GET | `/api/v1/recommendations` | Optional (JWT hoặc `X-Session-Id` header) | Gợi ý cá nhân hóa cho Customer có preference; Guest và Customer cold-start chỉ nhận `rec:trending` `?limit=20` |
| GET | `/api/v1/products/{id}/similar` | — | Sản phẩm tương tự `?limit=8` |
| GET | `/api/v1/recommendations/trending` | — | Sản phẩm trending (7 ngày) |
| POST | `/api/v1/recommendations/impression` | Customer | Should Have — ghi impression độc lập ← `{productIds[], source}` |
| POST | `/api/v1/recommendations/click` | Customer | Should Have — ghi click độc lập ← `{productId, source}` |

**Core recommendation contract (Must Have):**

1. Candidate Generation tạo khoảng 100-200 candidate từ preference, recent context và popularity.
2. Hard filter loại product không `ACTIVE` hoặc có `quantity - reserved_quantity <= 0` **trước khi scoring**. Inventory không nằm trong công thức.
3. Chuẩn hóa `categoryMatch`, `brandMatch`, `interaction`, `popularity`, `rating` về `0..1`, sau đó áp dụng đúng một công thức:

   ```text
   score = 0.30 × categoryMatch
         + 0.20 × brandMatch
         + 0.20 × interaction
         + 0.15 × popularity
         + 0.15 × rating

   final_score = score × priceMatchMultiplier × recentContextBoost
   ```

4. `recentContextBoost = 1.3` khi category thuộc 5 lượt xem gần nhất trong 1 giờ, ngược lại bằng `1.0`; đây là multiplier của `final_score`, không phải thành phần cộng.
5. Kết quả personalized dùng `rec:{userId}` với TTL 30 phút. Guest và Customer cold-start chỉ dùng `rec:trending` với TTL 15 phút.

`tag_scores` và `style_preferences` trong snapshot chỉ có thể hỗ trợ candidate generation; chúng không tạo thêm term trong weighted sum. Inventory cũng không phải signal xếp hạng mà là hard filter trước Stage 3.

**Snapshot, scoring và CTR logging:** `user_preference_snapshots` chỉ được tính từ `user_events`. Job `@Scheduled` mỗi 6 giờ và endpoint Admin theo từng User cùng gọi `PreferenceComputationService` để tạo cùng cấu trúc snapshot đã chuẩn hóa; endpoint thủ công xóa `rec:{userId}` sau commit. Scheduler và manual recompute không có công thức xếp hạng riêng: request personalized kế tiếp luôn dùng `WeightedScoringEngine` và duy nhất công thức ở trên. Hai endpoint impression/click thuộc Should Have, chỉ dành cho Customer và ghi `recommendation_logs` bằng request riêng sau core response. Log này chỉ phục vụ đo lường CTR, không làm input cho snapshot, candidate hoặc scoring.

### 4.11 Notification Endpoints

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| GET | `/api/v1/notifications` | Customer | Danh sách thông báo `?page=0&size=20` |
| GET | `/api/v1/notifications/unread-count` | Customer | Số thông báo chưa đọc |
| PUT | `/api/v1/notifications/{id}/read` | Customer | Đánh dấu đã đọc |
| PUT | `/api/v1/notifications/read-all` | Customer | Đánh dấu tất cả đã đọc |

### 4.12 Admin Endpoints

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| **Products** | | | |
| GET | `/api/v1/admin/products` | Admin | Danh sách (all status) `?status=&page=0&size=20` |
| POST | `/api/v1/admin/products` | Admin | Tạo product ← ProductCreateRequest |
| PUT | `/api/v1/admin/products/{id}` | Admin | Cập nhật ← ProductUpdateRequest |
| DELETE | `/api/v1/admin/products/{id}` | Admin | Soft delete (DISCONTINUED) |
| POST | `/api/v1/admin/products/{id}/variants` | Admin | Thêm variant |
| PUT | `/api/v1/admin/products/{id}/variants/{vid}` | Admin | Sửa variant |
| DELETE | `/api/v1/admin/products/{id}/variants/{vid}` | Admin | Ngừng sử dụng variant |
| POST | `/api/v1/admin/products/{id}/images` | Admin | Upload ảnh (multipart) |
| DELETE | `/api/v1/admin/products/{id}/images/{imgId}` | Admin | Xóa ảnh |
| **Categories** | | | |
| POST | `/api/v1/admin/categories` | Admin | Tạo category |
| PUT | `/api/v1/admin/categories/{id}` | Admin | Cập nhật |
| DELETE | `/api/v1/admin/categories/{id}` | Admin | Soft delete |
| **Brands** | | | |
| POST | `/api/v1/admin/brands` | Admin | Tạo brand |
| PUT | `/api/v1/admin/brands/{id}` | Admin | Cập nhật |
| DELETE | `/api/v1/admin/brands/{id}` | Admin | Soft delete |
| **Tags** | | | |
| GET | `/api/v1/admin/tags` | Admin | Danh sách tag |
| POST | `/api/v1/admin/tags` | Admin | Tạo tag |
| PUT | `/api/v1/admin/tags/{id}` | Admin | Cập nhật tag |
| DELETE | `/api/v1/admin/tags/{id}` | Admin | Xóa tag chưa được sử dụng |
| **Inventory** | | | |
| GET | `/api/v1/admin/inventory` | Admin | Danh sách phân trang `?page=0&size=20&productId=&variantId=&lowStock=&q=`; response có `size`/`color` nullable và available được tính real-time |
| PUT | `/api/v1/admin/inventory/{variantId}` | Admin | Set tuyệt đối ← `{quantity, reorderThreshold, expectedVersion}`; không cho sửa reserved quantity |
| **Orders** | | | |
| GET | `/api/v1/admin/orders` | Admin | Tất cả orders `?status=&page=0&size=20` |
| GET | `/api/v1/admin/orders/{id}` | Admin | Chi tiết order |
| PUT | `/api/v1/admin/orders/{id}/status` | Admin | Cập nhật status ← `{status, note?}` (validate theo state machine — trả `400 INVALID_STATUS_TRANSITION` nếu transition không hợp lệ) |
| **Users** | | | |
| GET | `/api/v1/admin/users` | Admin | Danh sách users `?status=&page=0&size=20` |
| PUT | `/api/v1/admin/users/{id}/status` | Admin | Ban/activate ← `{status}` |
| **Recommendations** | | | |
| POST | `/api/v1/admin/recommendations/users/{userId}/recompute` | Admin | Chạy đồng bộ preference job cho một User, sau đó xóa personalized cache |
| **Coupons** | | | |
| GET | `/api/v1/admin/coupons` | Admin | Danh sách |
| GET | `/api/v1/admin/coupons/{id}` | Admin | Chi tiết coupon |
| POST | `/api/v1/admin/coupons` | Admin | Tạo coupon |
| PUT | `/api/v1/admin/coupons/{id}` | Admin | Cập nhật với `expectedVersion` |
| DELETE | `/api/v1/admin/coupons/{id}` | Admin | Xóa |
| POST | `/api/v1/coupons/validate` | Customer | Validate bằng `{code, items:[{variantId, quantity}]}`; server đọc giá/category từ Catalog |
| **Reviews** | | | |
| GET | `/api/v1/admin/reviews` | Admin | Danh sách (pending) `?status=PENDING` |
| PUT | `/api/v1/admin/reviews/{id}/status` | Admin | Approve/Reject ← `{status}` |
| **Dashboard** | | | |
| GET | `/api/v1/admin/dashboard/stats` | Admin | Tổng quan: orders, revenue, users, products |
| GET | `/api/v1/admin/dashboard/revenue` | Admin | Revenue chart `?period=7d|30d|90d` |
| GET | `/api/v1/admin/dashboard/top-products` | Admin | Top selling products `?limit=10` |

**Admin recompute contract (Must Have cho demo/vận hành):**

- Chỉ `ROLE_ADMIN`, request body rỗng; UI đặt nút **“Chạy job ngay lập tức”** tại action của User được chọn.
- Controller gọi cùng `PreferenceComputationService.recomputeUser(userId)` mà scheduler sử dụng; không nhân đôi thuật toán và không có endpoint recompute toàn bộ User.
- Service đọc behavior hợp lệ qua `UserBehaviorReader`, full recompute và UPSERT snapshot trong transaction. Thao tác idempotent: cùng một tập event cho cùng kết quả.
- Nếu không có event hợp lệ, xóa snapshot cũ nếu có để giữ đúng cold-start, commit rồi xóa `rec:{userId}` và trả `COLD_START_NO_EVENTS`.
- Sau commit thành công, xóa `rec:{userId}`. Behavior event bình thường không xóa cache. Ghi `security_audit_logs` cho thao tác Admin.
- UI khóa nút và hiện loading trong lúc chạy; sau response hiển thị success, cold-start/no-events hoặc lỗi, rồi refresh vùng recommendation khi đang demo.

```json
{
  "userId": "uuid",
  "status": "RECOMPUTED",
  "eventCount": 42,
  "computedAt": "2026-08-28T10:30:00Z",
  "cacheInvalidated": true
}
```

`status` nhận `RECOMPUTED | COLD_START_NO_EVENTS`; User không tồn tại trả `404 USER_NOT_FOUND`. Redis lỗi không rollback snapshot đã commit; trả `cacheInvalidated=false` để UI cảnh báo và cache cũ tự hết hạn theo TTL.

### 4.13 Behavior Tracking Endpoint

| Method | Path | Auth | Description |
|--------|------|------|-------------|
| POST | `/api/v1/events` | — (optional) | Track user event ← `{eventType, productId?, sessionId?, metadata?}` · Guest gửi `sessionId`; Customer gửi JWT (tự có `user_id`). Ít nhất một trong hai phải có. |

### 4.14 Order Status State Machine

> Đồng bộ với **§5.4** trong [01-project-overview.md](requirements/01-project-overview.md)

**Enum chuẩn:** `PENDING | CONFIRMED | PROCESSING | SHIPPED | DELIVERED | COMPLETED | CANCELLED | RETURNED`

**Luồng chính:**

```
PENDING → CONFIRMED → PROCESSING → SHIPPED → DELIVERED
```

**Luồng phụ core:** `CANCELLED` (từ `PENDING` hoặc `CONFIRMED`). `DELIVERED → COMPLETED` và `DELIVERED → RETURNED` là Should Have.

| From | → Allowed To | Actor |
|------|-------------|-------|
| `PENDING` | `CONFIRMED`, `CANCELLED` | Admin / Customer (cancel) |
| `CONFIRMED` | `PROCESSING`, `CANCELLED` | Admin / Customer (cancel) |
| `PROCESSING` | `SHIPPED` | Admin |
| `SHIPPED` | `DELIVERED` | Admin |
| `DELIVERED` | `COMPLETED`*, `RETURNED`* | Admin / System |
| `COMPLETED` | _(terminal)_ | — |
| `CANCELLED` | _(terminal)_ | — |
| `RETURNED` | _(terminal)_ | — |

\* Should Have, không thuộc core delivery flow.

**Business rules:**

- Customer chỉ được `CANCELLED` khi `status ∈ {PENDING, CONFIRMED}` (≤ CONFIRMED).
- Khi `CANCELLED`: hoàn lại `reserved_quantity` trong inventory, gửi thông báo + email async.
- Nếu đơn đã `PAID` (ZaloPay): đánh dấu `payment_status = REFUNDED` (hoàn tiền thủ công, ngoài phạm vi hệ thống).
- Transition không hợp lệ → trả `400 INVALID_STATUS_TRANSITION`.

### 4.15 Shipping Fee Logic

> Đồng bộ với **§5.5** trong [01-project-overview.md](requirements/01-project-overview.md)

**Phương thức vận chuyển:**

| `shipping_method` | Phí cố định | Thời gian |
|--------------------|-------------|-----------|
| `STANDARD` | 30.000 đ | 3–5 ngày |
| `EXPRESS` | 50.000 đ | 1–2 ngày |

**Miễn phí ship:** `STANDARD` miễn phí khi `subtotal >= 500.000 đ`. `EXPRESS` luôn thu phí.

**Công thức:**

```
subtotal        = Σ (unit_price_snapshot × quantity)
shipping_fee    = resolveShippingFee(shipping_method, subtotal)
discount_amount = coupon applied on subtotal
total_amount    = subtotal + shipping_fee − discount_amount
```

> Ngưỡng miễn phí tính trên `subtotal` (trước giảm giá).
> Các giá trị cấu hình qua `application.yml`: `app.shipping.standard-fee`, `app.shipping.express-fee`, `app.shipping.freeship-threshold`.

### 4.16 Guest Session Tracking & Event Merge (Phase 10)

> Đồng bộ với **§5.6** trong [01-project-overview.md](requirements/01-project-overview.md)

**Schema trên `user_events`:**

- `user_id` (nullable): có giá trị khi Customer đăng nhập.
- `session_id` (nullable): UUID do frontend sinh, lưu `localStorage`. Guest gửi kèm mọi event.
- CHECK constraint: `user_id IS NOT NULL OR session_id IS NOT NULL`.

Phase 5 không ghi `user_events` cho `VIEW_PRODUCT`, `ADD_TO_CART` hoặc `ADD_TO_WISHLIST`. Event logging và merge `session_id → user_id` thuộc Phase 10, được triển khai nhất quán cho Catalog, Cart và Wishlist thay vì thêm riêng lẻ trong từng module.

**Merge logic dự kiến của Phase 10 (synchronous — trong request login thành công):**

Đăng ký email/password chưa tạo phiên Customer và không merge event. Sau khi email đã xác minh, lần login đầu tiên thực hiện merge event **đồng bộ trong service layer**. Google login vẫn merge event ngay vì backend chỉ chấp nhận claim `email_verified=true`:

```sql
-- 1. Xác thực credentials + email_verified_at, tạo JWT
-- 2. Merge (cùng request, đồng bộ):
UPDATE user_events
SET    user_id = :userId
WHERE  session_id = :sessionId AND user_id IS NULL;
-- 3. Trả response {accessToken, refreshToken, ...}
```

> **Timing:** Merge chạy TRƯỚC khi trả response login. Nhờ đó hành vi Guest (view, add-to-cart, etc.) được gắn vào user profile ngay lập tức — không mất event do race condition giữa login response và merge request tiếp theo.

**Recommendation fallback:**

- Guest: chỉ trả `rec:trending` với TTL 15 phút; danh sách chỉ gồm product `ACTIVE` còn hàng, không personalized scoring và không ghi `recommendation_logs`.
- Customer cold-start: dùng cùng `rec:trending`; không onboarding preference hoặc partial personalization.
- Customer có preference: chạy full weighted scoring pipeline theo công thức chuẩn tại §4.10.

### 4.17 Payment Callback Pattern (DIP)

> Đồng bộ với **03-modular-monolith.md** — giải quyết circular dependency Payment ↔ Order

**Vấn đề:** Order gọi Payment (sync) + Payment cần cập nhật order status (callback) → circular dependency nếu Payment inject OrderService trực tiếp.

**Giải pháp: Dependency Inversion Pattern.** `PaymentCallbackHandler` là contract dùng chung, Order cung cấp implementation; Payment không import `OrderService` hay repository của Order.

```java
// 1. Shared contracts khai báo interface
public interface PaymentCallbackHandler {
    void paymentCompleted(PaymentResult result);
}

// 2. Order module implement interface
@Component
public class OrderPaymentCallback implements PaymentCallbackHandler {
    @Override
    public void paymentCompleted(PaymentResult result) {
        // Update order.payment_status = PAID trong DB
    }
}

// 3. Payment module inject interface (KHÔNG inject OrderService)
@Service
public class ZaloPayService {
    private final List<PaymentCallbackHandler> callbackHandlers; // shared contract, Order implements
}
```

**Luồng xử lý:**
1. CheckoutService (Order) tạo Order `PENDING`, rồi gọi `PaymentFacade.create()` → **[SYNC]**, nhận redirect URL.
2. ZaloPay gửi signed callback (Must Have). Payment verify kết quả rồi gọi `paymentCallbackHandler.paymentCompleted()` → Order cập nhật `payment_status` **[SYNC, in-process]**.
3. Chỉ sau khi Order update thành công, Order publish `payment.completed` → RabbitMQ cho Notification và Recommendation logging **[ASYNC]**.
4. Query/polling chỉ là reconciliation fallback Should Have khi webhook bị trễ hoặc không tới.

→ **Không có circular dependency** ở package/module level.

### 4.18 Cross-Module Event Map (RabbitMQ)

> Bảng tổng hợp tất cả async events giữa modules

| Event | Producer Module | Consumer Module | Mô tả |
|-------|----------------|-----------------|--------|
| `auth.email.verification.requested` | Auth | Notification | Gửi link xác minh 24 giờ qua Brevo; được phép gửi khi email chưa xác minh |
| `auth.password.reset.requested` | Auth | Notification | Gửi link reset cho account đã xác minh; response API luôn chung |
| `order.created` | Order | Notification | Gửi email xác nhận + tạo notification in-app |
| `order.status.changed` | Order | Notification | Gửi email thay đổi trạng thái + notification |
| `payment.completed` | Order | Notification, Recommendation | Side effect sau khi `PaymentCallbackHandler` đã cập nhật Order đồng bộ |
| `auth.password.changed` | Auth | Notification | Gửi email thông báo thay đổi mật khẩu |
| `review.created` | Review | Notification | Tạo notification cho Admin khi có review PENDING |

> **Pattern:** Tất cả 7 events đều theo hướng **Producer → RabbitMQ → Consumer**, không có synchronous cross-module calls trong nhánh async. Ngoài `auth.email.verification.requested`, EmailConsumer từ chối gửi mail nếu recipient chưa được xác minh.

---

## 5. IMPLEMENTATION PLAN (15 Weeks)

### Week 1-2: Foundation & Infrastructure

| Deliverable | Details |
|-------------|---------|
| ✅ Docker Compose | PostgreSQL 16, Redis 7, RabbitMQ 3.13 _(không có MinIO — dùng Cloudinary)_ |
| ✅ Brevo SMTP | Spring Mail + sender đã verify; cấu hình STARTTLS và secret qua environment |
| ✅ Spring Boot skeleton | Maven, Java 21, dependencies (Web, JPA, Security, Flyway, Lombok, Validation) |
| ✅ Flyway V1-V10 | Schema nền và `cloudinary_public_id` cho ProductImage |
| ✅ `shared/` package | GlobalExceptionHandler, ApiResponse, PageResponse, Constants |
| ✅ application.yml | Dev/test profiles, database config, shipping fee config (`app.shipping.*`) |
| ✅ `.env` template | ZaloPay sandbox creds, Cloudinary creds, Google OAuth creds (tham khảo §8 trong 01-project-overview.md) |
| ✅ React + Vite skeleton | TypeScript, router, API client |

**Milestone 1:** `docker-compose up` → DB initialized, Spring Boot starts, empty API responds.

---

### Week 3-4: Auth & User Module

| Deliverable | Details |
|-------------|---------|
| ✅ auth module | Register, verify/resend email, login gate, Refresh, Logout, Forgot/Reset Password, cleanup account chưa verify sau 7 ngày |
| ✅ JWT | JwtTokenProvider, JwtAuthFilter, SecurityConfig |
| ✅ user module | UserService, Profile CRUD, Address CRUD |
| ✅ Unit tests | AuthService tests, JWT tests |
| ✅ Frontend | Login, Register, VerifyEmail, resend verification, Profile pages |

**Milestone 2:** User register → nhận email Brevo → xác nhận trên frontend → login → get JWT → call protected endpoints; login trước verify bị từ chối.

---

### Week 5-6: Catalog Module

| Deliverable | Details |
|-------------|---------|
| ✅ catalog module | CategoryService, BrandService, ProductService (full CRUD) |
| ✅ Product list API | Filter, sort, pagination |
| ✅ Product detail API | Variants, images, computed fields |
| ✅ Search API | PostgreSQL ILIKE / tsvector |
| ✅ Cloudinary | Image upload integration |
| ✅ Frontend | Product list, product detail, search, filter |

**Milestone 3:** User can browse → search → filter → view product detail.

---

### Week 7-8: Commerce Module (Cart, Wishlist, Checkout, Inventory)

| Deliverable | Details |
|-------------|---------|
| ✅ inventory module | InventoryService, SELECT FOR UPDATE |
| ✅ cart module | CartService (CRUD cart items) |
| ✅ wishlist module | WishlistService |
| ✅ order module | CheckoutService (pessimistic locking, order creation, snapshots) |
| ✅ shipping module | ShippingService (calculate fee by method, free-shipping threshold) |
| ✅ coupon module | CouponService (validate, apply) |
| ✅ Order status transitions | State machine validation (cancel only ≤ CONFIRMED) |
| ✅ Frontend | Cart, Wishlist, Checkout (COD) |

**Milestone 4:** User can add to cart → checkout → order created → inventory reserved. COD payment works.

> [!WARNING]
> **RISK GATE — Week 8:** Kiểm tra inventory concurrency. Chạy concurrent checkout test. Nếu có bug → fix trước khi tiếp tục.

---

### Week 9: Payment Module (ZaloPay Sandbox — Must Have)

| Deliverable | Details |
|-------------|---------|
| ✅ payment module | ZaloPayService (create order, query status) — **sandbox mode** |
| ✅ ZaloPayPollingService | @Scheduled polling pending payments |
| ✅ payment_transactions table | Track ZaloPay transactions |
| ✅ Frontend | ZaloPay payment redirect + result page |

**Milestone 5:** User có thể checkout bằng ZaloPay, được redirect để thanh toán và nhận trạng thái xác nhận qua Query API.

---

### Week 10-11: Recommendation System

| Deliverable | Details |
|-------------|---------|
| ✅ User event tracking | UserEventService (INSERT on view/cart/wishlist/purchase/review) — supports both `user_id` (Customer) and `session_id` (Guest) |
| ✅ Guest event merge | On successful verified login/Google login: `UPDATE user_events SET user_id=? WHERE session_id=? AND user_id IS NULL` |
| ✅ Guest fallback | Chỉ `rec:trending` khi `user_id IS NULL`; không personalization |
| ✅ Preference computation | `PreferenceComputationService` chỉ đọc `user_events`; scheduler 6 giờ và Admin recompute một User dùng chung service |
| ✅ Candidate generation | CandidateGenerator (multi-source funnel) |
| ✅ Weighted scoring | WeightedScoringEngine (formula from design doc) |
| ✅ Diversity re-ranking | DiversityReranker (category/brand limits) |
| ✅ Fallback | Guest và Customer cold-start → chỉ `rec:trending` (TTL 15 phút) |
| ✅ Redis cache | Personalized result `rec:{userId}` TTL 30 phút; `rec:trending` TTL 15 phút |
| ✅ Similar products | Same category + similar price query |
| ✅ Frontend | Personalized section (homepage), similar products (PDP), Guest sees trending fallback; User Admin action có nút “Chạy job ngay lập tức” với loading/result states |

**Milestone 6:** User đã đăng nhập thấy recommendation cá nhân hóa; Guest nhận trending fallback. Guest event được merge vào profile khi đăng nhập và cache hit dưới 100 ms. Trong demo, Admin chọn User, chạy job ngay và request kế tiếp phản ánh snapshot mới mà không chờ lịch 6 giờ hoặc TTL 30 phút.

> [!WARNING]
> **RISK GATE — Week 11:** Test với seed data. User Group A (streetwear) phải nhận ≥60% streetwear products. Nếu không → adjust weights.

---

### Week 12: Async Processing & Notifications

| Deliverable | Details |
|-------------|---------|
| ✅ RabbitMQ setup | Exchange, queues, DLQ configuration |
| ✅ Event publishing | Bảy event chuẩn Auth/Order/Payment/Review → RabbitMQ |
| ✅ EmailConsumer | Brevo SMTP; verification/reset/password change/order confirmation/status change; chặn mail nghiệp vụ tới email chưa verify |
| ✅ notification module | In-app notifications (DB-based) |
| ✅ Rate limiting | Redis-based rate limiter on auth endpoints |
| ✅ Frontend | Notification dropdown/page |

**Milestone 7:** Verification và mail nghiệp vụ gửi thật qua Brevo; Order created → email sent (async) + in-app notification created.

---

### Week 13: Admin Module & Review

| Deliverable | Details |
|-------------|---------|
| ✅ review module | ReviewService (create, moderate) |
| ✅ Admin CRUD | Products, Categories, Brands, Inventory, Coupons |
| ✅ Admin Orders | List, update status |
| ✅ Admin Users | List, ban/activate |
| ✅ Admin Dashboard | Basic stats (total orders, revenue, users) |
| ✅ Frontend Admin | All admin pages |

**Milestone 8:** Admin có thể quản lý toàn bộ hệ thống và luồng review hoạt động đúng.

---

### Week 14: Polish, Testing, Metrics

| Deliverable | Details |
|-------------|---------|
| ◻ Should Have — Recommendation metrics | Impression/Click của Customer và CTR; độc lập với snapshot/scoring |
| ✅ OpenAPI/Swagger | API documentation |
| ✅ Spring Actuator | Health checks |
| ✅ Integration tests | Key flows: register → login bị chặn → verify email → login → browse → checkout → recommendation; cleanup account chưa verify quá 7 ngày |
| ✅ Seed data | Python script generating master + behavioral data |
| ✅ Frontend polish | Loading states, error handling, responsive design |

**Milestone 9:** Toàn bộ luồng E2E hoạt động; seed data thể hiện được chất lượng recommendation.

---

### Week 15: Deployment & Documentation

| Deliverable | Details |
|-------------|---------|
| ✅ Docker production | Optimized Dockerfile, docker-compose.prod.yml |
| ✅ .env management | Environment-based configuration |
| ✅ README | Setup instructions, architecture overview |
| ✅ Thesis documentation | Screenshots, diagrams, test results |
| ✅ Demo preparation | Seed data loaded, key scenarios prepared |
| ✅ Final testing | Smoke test all critical paths |

**Milestone 10 (CUỐI):** Hệ thống được triển khai bằng Docker, hoạt động đầy đủ, có tài liệu và sẵn sàng để báo cáo đồ án.

---

### Risk-Based Scope Reduction Triggers

| Checkpoint | Condition | Action |
|-----------|-----------|--------|
| Week 8 | Behind by >1 week | Drop: Coupon, Review moderation. Simplify: Admin → CRUD only |
| Week 11 | Behind by >1 week | Drop CTR metrics thuộc Should Have; giữ nguyên công thức scoring và fallback `rec:trending` thuộc core scope |
| Week 12 | Behind by >2 weeks | Giữ verification email + RabbitMQ + Brevo vì là Must Have; chỉ giảm retry/DLQ nâng cao và template email phụ. Drop rate limiting nâng cao nếu cần |
| Week 13 | Behind by >2 weeks | Simplify: Admin → Product CRUD + Order management only |

---

> [!CAUTION]
> **Review yêu cầu:** Vui lòng review toàn bộ document này trước khi bắt đầu code. Đặc biệt chú ý:
> 1. ERD: Có đủ entities và relationships không?
> 2. Database: Schema có gì thiếu / thừa?
> 3. API: Endpoints có đủ cho frontend không?
> 4. Timeline: 15-week plan có realistic không?

---

*Phiên bản tài liệu: 1.2 — 2026-08-27 (đã đồng bộ với 01-project-overview.md v2.1)*
*Ref: FINAL SYSTEM DESIGN ANALYSIS v1.0*

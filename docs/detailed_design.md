# Thiết kế chi tiết hiện hành — 17/10/2026

Baseline **62a0c5a**. Tài liệu cũ từng chứa DDL/endpoint dự kiến trước implementation; phần dưới được thay bằng dictionary đối chiếu **V1–V18 và metadata PostgreSQL READ ONLY** (31 bảng nghiệp vụ,245 cột,18 migration thành công). Không chạy lại DDL trong tài liệu này; migration gốc mới là nguồn schema thực thi.

## 1. Chức năng, API và module

- [Hiện trạng toàn hệ thống](current-system.md): implemented/pending, transaction/payment/review/recommendation và giới hạn.
- [86 controller mappings](api/01-current-api.md): method/URL/security/source.
- [Module graph](architecture/03-modular-monolith.md): 12 package nghiệp vụ, shared/support; có nợ import Auth↔User và Order→AddressRepository, không che bằng một DAG giả.
- [Spec09](architecture/09-two-tier-recommendation-engine.md): công thức năm tín hiệu, session/diversity, cache và PDP blending1:2; không copy một công thức khác sang đây.
- [Data domains](database/01-domain-model.md), [ERD](diagrams/architecture/04-erd.puml), [physical](database/03-physical-data-design.md).

## 2. Quy ước dữ liệu và transaction

Tiền dùng numeric(12,2), timestamp nghiệp vụ dùng timestamptz. UUID id là phổ biến, không áp dụng cho composite join keys hoặc order_daily_counters(order_date). Snapshot order item/địa chỉ/giá giữ dữ kiện lịch sử; product_id/variant_id có nullable FK trong order_items.

Payment unique index uk_payment_order bảo đảm0..1 transaction/order. Retry/resume không có nghĩa thêm transaction mới cùng order. Category/brand activation, variant activation và available = quantity - reserved_quantity quyết định eligibility khi đọc.

Checkout DB commit trước provider call; compensation khi tạo gateway lỗi. Payment gọi shared callback đồng bộ; RabbitMQ publish sau commit, không outbox. Review lock Product→Review, aggregate rating cùng transaction approve. Behavior public ghi DB trực tiếp rồi Redis best effort; system PURCHASE/REVIEW idempotent qua V17.

### Snapshot recommendation V7 và V18

Nguồn engine hiện đọc price_preference/interaction_count/last_computed_at của V18. PreferenceSnapshotStore upsert đồng thời avg_price_min/avg_price_max/preferred_price_center/computed_at cũ để tương thích; các giá trị legacy là mirror, không tính độc lập. category_scores/brand_scores là contribution map chưa max-normalize, lúc scoring mới chia max. tag_scores/style_preferences còn trong schema nhưng không tham gia năm tín hiệu engine hiện tại. recommendation_logs chưa có writer/CTR pipeline.

## 3. Dictionary 31 bảng

Nullable/default bên dưới phản ánh metadata baseline, không chứng minh ứng dụng luôn tạo đủ mọi quan hệ. FK unique/index quyết định cardinality, không chỉ tên cột.

### addresses

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `user_id` | `uuid` | Có | — |
| `full_name` | `character varying(150)` | Có | — |
| `phone` | `character varying(20)` | Có | — |
| `province` | `character varying(100)` | Có | — |
| `district` | `character varying(100)` | Có | — |
| `ward` | `character varying(100)` | Không | — |
| `street` | `character varying(255)` | Có | — |
| `is_default` | `boolean` | Có | `false` |
| `created_at` | `timestamp with time zone` | Có | `now()` |
| `updated_at` | `timestamp with time zone` | Có | `now()` |

Constraint:
- `addresses_user_id_fkey`: `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE`
- `addresses_pkey`: `PRIMARY KEY (id)`

Indexes:
- `CREATE UNIQUE INDEX addresses_pkey ON public.addresses USING btree (id)`
- `CREATE INDEX idx_addresses_user_id ON public.addresses USING btree (user_id)`

### brands

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `name` | `character varying(100)` | Có | — |
| `slug` | `character varying(120)` | Có | — |
| `description` | `text` | Không | — |
| `logo_url` | `text` | Không | — |
| `is_active` | `boolean` | Có | `true` |
| `created_at` | `timestamp with time zone` | Có | `now()` |

Constraint:
- `brands_pkey`: `PRIMARY KEY (id)`
- `uk_brands_name`: `UNIQUE (name)`
- `uk_brands_slug`: `UNIQUE (slug)`

Indexes:
- `CREATE UNIQUE INDEX brands_pkey ON public.brands USING btree (id)`
- `CREATE UNIQUE INDEX uk_brands_name ON public.brands USING btree (name)`
- `CREATE UNIQUE INDEX uk_brands_slug ON public.brands USING btree (slug)`

### cart_items

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `cart_id` | `uuid` | Có | — |
| `variant_id` | `uuid` | Có | — |
| `quantity` | `integer` | Có | — |
| `added_at` | `timestamp with time zone` | Có | `now()` |
| `updated_at` | `timestamp with time zone` | Có | `now()` |

Constraint:
- `cart_items_quantity_check`: `CHECK ((quantity > 0))`
- `cart_items_cart_id_fkey`: `FOREIGN KEY (cart_id) REFERENCES carts(id) ON DELETE CASCADE`
- `cart_items_variant_id_fkey`: `FOREIGN KEY (variant_id) REFERENCES product_variants(id)`
- `cart_items_pkey`: `PRIMARY KEY (id)`
- `uk_cart_items_cart_variant`: `UNIQUE (cart_id, variant_id)`

Indexes:
- `CREATE UNIQUE INDEX cart_items_pkey ON public.cart_items USING btree (id)`
- `CREATE UNIQUE INDEX uk_cart_items_cart_variant ON public.cart_items USING btree (cart_id, variant_id)`

### carts

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `user_id` | `uuid` | Có | — |
| `created_at` | `timestamp with time zone` | Có | `now()` |
| `updated_at` | `timestamp with time zone` | Có | `now()` |

Constraint:
- `carts_user_id_fkey`: `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE`
- `carts_pkey`: `PRIMARY KEY (id)`
- `uk_carts_user`: `UNIQUE (user_id)`

Indexes:
- `CREATE UNIQUE INDEX carts_pkey ON public.carts USING btree (id)`
- `CREATE UNIQUE INDEX uk_carts_user ON public.carts USING btree (user_id)`

### categories

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `parent_id` | `uuid` | Không | — |
| `name` | `character varying(100)` | Có | — |
| `slug` | `character varying(120)` | Có | — |
| `description` | `text` | Không | — |
| `image_url` | `text` | Không | — |
| `sort_order` | `integer` | Có | `0` |
| `is_active` | `boolean` | Có | `true` |
| `created_at` | `timestamp with time zone` | Có | `now()` |
| `updated_at` | `timestamp with time zone` | Có | `now()` |

Constraint:
- `categories_parent_id_fkey`: `FOREIGN KEY (parent_id) REFERENCES categories(id) ON DELETE SET NULL`
- `categories_pkey`: `PRIMARY KEY (id)`
- `uk_categories_slug`: `UNIQUE (slug)`

Indexes:
- `CREATE UNIQUE INDEX categories_pkey ON public.categories USING btree (id)`
- `CREATE INDEX idx_categories_parent_id ON public.categories USING btree (parent_id)`
- `CREATE UNIQUE INDEX uk_categories_slug ON public.categories USING btree (slug)`

### coupon_categories

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `coupon_id` | `uuid` | Có | — |
| `category_id` | `uuid` | Có | — |

Constraint:
- `coupon_categories_category_id_fkey`: `FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE RESTRICT`
- `coupon_categories_coupon_id_fkey`: `FOREIGN KEY (coupon_id) REFERENCES coupons(id) ON DELETE CASCADE`
- `coupon_categories_pkey`: `PRIMARY KEY (coupon_id, category_id)`

Indexes:
- `CREATE UNIQUE INDEX coupon_categories_pkey ON public.coupon_categories USING btree (coupon_id, category_id)`
- `CREATE INDEX idx_coupon_categories_category ON public.coupon_categories USING btree (category_id)`

### coupons

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `code` | `character varying(50)` | Có | — |
| `type` | `character varying(20)` | Có | — |
| `value` | `numeric(12,2)` | Có | — |
| `min_order_amount` | `numeric(12,2)` | Có | `0` |
| `max_discount_amount` | `numeric(12,2)` | Không | — |
| `max_uses` | `integer` | Không | — |
| `used_count` | `integer` | Có | `0` |
| `starts_at` | `timestamp with time zone` | Có | — |
| `expires_at` | `timestamp with time zone` | Có | — |
| `is_active` | `boolean` | Có | `true` |
| `created_at` | `timestamp with time zone` | Có | `now()` |
| `updated_at` | `timestamp with time zone` | Có | `now()` |
| `version` | `bigint` | Có | `0` |

Constraint:
- `ck_coupons_max_discount_positive`: `CHECK (((max_discount_amount IS NULL) OR (max_discount_amount > (0)::numeric)))`
- `ck_coupons_max_uses_positive`: `CHECK (((max_uses IS NULL) OR (max_uses > 0)))`
- `ck_coupons_min_order_non_negative`: `CHECK ((min_order_amount >= (0)::numeric))`
- `ck_coupons_percentage_value`: `CHECK ((((type)::text <> 'PERCENTAGE'::text) OR (value <= (100)::numeric)))`
- `ck_coupons_used_count_valid`: `CHECK (((used_count >= 0) AND ((max_uses IS NULL) OR (used_count <= max_uses))))`
- `ck_coupons_valid_period`: `CHECK ((starts_at < expires_at))`
- `coupons_type_check`: `CHECK (((type)::text = ANY ((ARRAY['PERCENTAGE'::character varying, 'FIXED_AMOUNT'::character varying])::text[])))`
- `coupons_value_check`: `CHECK ((value > (0)::numeric))`
- `coupons_pkey`: `PRIMARY KEY (id)`
- `uk_coupons_code`: `UNIQUE (code)`

Indexes:
- `CREATE UNIQUE INDEX coupons_pkey ON public.coupons USING btree (id)`
- `CREATE UNIQUE INDEX uk_coupons_code ON public.coupons USING btree (code)`
- `CREATE UNIQUE INDEX uk_coupons_code_ci ON public.coupons USING btree (upper((code)::text))`

### email_verification_tokens

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `user_id` | `uuid` | Có | — |
| `token_hash` | `character varying(64)` | Có | — |
| `is_used` | `boolean` | Có | `false` |
| `expires_at` | `timestamp with time zone` | Có | — |
| `created_at` | `timestamp with time zone` | Có | `now()` |

Constraint:
- `email_verification_tokens_user_id_fkey`: `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE`
- `email_verification_tokens_pkey`: `PRIMARY KEY (id)`
- `uk_email_verification_hash`: `UNIQUE (token_hash)`

Indexes:
- `CREATE UNIQUE INDEX email_verification_tokens_pkey ON public.email_verification_tokens USING btree (id)`
- `CREATE INDEX idx_email_verification_expires_at ON public.email_verification_tokens USING btree (expires_at)`
- `CREATE INDEX idx_email_verification_user_id ON public.email_verification_tokens USING btree (user_id)`
- `CREATE UNIQUE INDEX uk_email_verification_hash ON public.email_verification_tokens USING btree (token_hash)`

### inventory

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `variant_id` | `uuid` | Có | — |
| `quantity` | `integer` | Có | `0` |
| `reserved_quantity` | `integer` | Có | `0` |
| `reorder_threshold` | `integer` | Có | `5` |
| `updated_at` | `timestamp with time zone` | Có | `now()` |
| `version` | `bigint` | Có | `0` |

Constraint:
- `chk_reserved_lte_quantity`: `CHECK ((reserved_quantity <= quantity))`
- `inventory_quantity_check`: `CHECK ((quantity >= 0))`
- `inventory_reserved_quantity_check`: `CHECK ((reserved_quantity >= 0))`
- `inventory_variant_id_fkey`: `FOREIGN KEY (variant_id) REFERENCES product_variants(id) ON DELETE CASCADE`
- `inventory_pkey`: `PRIMARY KEY (id)`
- `uk_inventory_variant`: `UNIQUE (variant_id)`

Indexes:
- `CREATE UNIQUE INDEX inventory_pkey ON public.inventory USING btree (id)`
- `CREATE UNIQUE INDEX uk_inventory_variant ON public.inventory USING btree (variant_id)`

### notifications

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `user_id` | `uuid` | Có | — |
| `type` | `character varying(30)` | Có | — |
| `title` | `character varying(255)` | Có | — |
| `content` | `text` | Không | — |
| `is_read` | `boolean` | Có | `false` |
| `ref_type` | `character varying(30)` | Không | — |
| `ref_id` | `uuid` | Không | — |
| `created_at` | `timestamp with time zone` | Có | `now()` |
| `read_at` | `timestamp with time zone` | Không | — |

Constraint:
- `notifications_type_check`: `CHECK (((type)::text = ANY ((ARRAY['ORDER_STATUS'::character varying, 'PROMOTION'::character varying, 'SYSTEM'::character varying])::text[])))`
- `notifications_user_id_fkey`: `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE`
- `notifications_pkey`: `PRIMARY KEY (id)`

Indexes:
- `CREATE INDEX idx_notifications_user_id ON public.notifications USING btree (user_id)`
- `CREATE INDEX idx_notifications_user_unread ON public.notifications USING btree (user_id, is_read) WHERE (is_read = false)`
- `CREATE UNIQUE INDEX notifications_pkey ON public.notifications USING btree (id)`

### order_daily_counters

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `order_date` | `date` | Có | — |
| `last_value` | `integer` | Có | — |

Constraint:
- `order_daily_counters_last_value_check`: `CHECK (((last_value >= 1) AND (last_value <= 99999)))`
- `order_daily_counters_pkey`: `PRIMARY KEY (order_date)`

Indexes:
- `CREATE UNIQUE INDEX order_daily_counters_pkey ON public.order_daily_counters USING btree (order_date)`

### order_items

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `order_id` | `uuid` | Có | — |
| `variant_id` | `uuid` | Không | — |
| `product_name_snapshot` | `character varying(300)` | Có | — |
| `variant_sku_snapshot` | `character varying(100)` | Có | — |
| `variant_size_snapshot` | `character varying(20)` | Không | — |
| `variant_color_snapshot` | `character varying(50)` | Không | — |
| `variant_image_snapshot` | `text` | Không | — |
| `unit_price_snapshot` | `numeric(12,2)` | Có | — |
| `quantity` | `integer` | Có | — |
| `subtotal` | `numeric(12,2)` | Có | — |
| `product_id` | `uuid` | Không | — |

Constraint:
- `order_items_quantity_check`: `CHECK ((quantity > 0))`
- `order_items_order_id_fkey`: `FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE`
- `order_items_product_id_fkey`: `FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE SET NULL`
- `order_items_variant_id_fkey`: `FOREIGN KEY (variant_id) REFERENCES product_variants(id) ON DELETE SET NULL`
- `order_items_pkey`: `PRIMARY KEY (id)`

Indexes:
- `CREATE INDEX idx_order_items_order_id ON public.order_items USING btree (order_id)`
- `CREATE INDEX idx_order_items_product_id ON public.order_items USING btree (product_id)`
- `CREATE UNIQUE INDEX order_items_pkey ON public.order_items USING btree (id)`

### order_status_history

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `order_id` | `uuid` | Có | — |
| `status` | `character varying(30)` | Có | — |
| `note` | `text` | Không | — |
| `changed_by` | `uuid` | Không | — |
| `created_at` | `timestamp with time zone` | Có | `now()` |

Constraint:
- `order_status_history_status_check`: `CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'CONFIRMED'::character varying, 'PROCESSING'::character varying, 'SHIPPED'::character varying, 'DELIVERED'::character varying, 'COMPLETED'::character varying, 'CANCELLED'::character varying, 'RETURNED'::character varying])::text[])))`
- `order_status_history_changed_by_fkey`: `FOREIGN KEY (changed_by) REFERENCES users(id) ON DELETE SET NULL`
- `order_status_history_order_id_fkey`: `FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE`
- `order_status_history_pkey`: `PRIMARY KEY (id)`

Indexes:
- `CREATE INDEX idx_status_history_order ON public.order_status_history USING btree (order_id)`
- `CREATE UNIQUE INDEX order_status_history_pkey ON public.order_status_history USING btree (id)`

### orders

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `order_number` | `character varying(20)` | Có | — |
| `user_id` | `uuid` | Có | — |
| `shipping_name` | `character varying(150)` | Có | — |
| `shipping_phone` | `character varying(20)` | Có | — |
| `shipping_province` | `character varying(100)` | Có | — |
| `shipping_district` | `character varying(100)` | Có | — |
| `shipping_ward` | `character varying(100)` | Không | — |
| `shipping_street` | `character varying(255)` | Có | — |
| `shipping_method` | `character varying(10)` | Có | `'STANDARD'::character varying` |
| `subtotal` | `numeric(12,2)` | Có | — |
| `shipping_fee` | `numeric(12,2)` | Có | `0` |
| `discount_amount` | `numeric(12,2)` | Có | `0` |
| `total_amount` | `numeric(12,2)` | Có | — |
| `payment_method` | `character varying(30)` | Có | `'COD'::character varying` |
| `payment_status` | `character varying(20)` | Có | `'PENDING'::character varying` |
| `status` | `character varying(30)` | Có | `'PENDING'::character varying` |
| `coupon_code` | `character varying(50)` | Không | — |
| `notes` | `text` | Không | — |
| `ordered_at` | `timestamp with time zone` | Có | `now()` |
| `updated_at` | `timestamp with time zone` | Có | `now()` |

Constraint:
- `orders_payment_method_check`: `CHECK (((payment_method)::text = ANY ((ARRAY['COD'::character varying, 'ZALOPAY'::character varying])::text[])))`
- `orders_payment_status_check`: `CHECK (((payment_status)::text = ANY ((ARRAY['PENDING'::character varying, 'PAID'::character varying, 'FAILED'::character varying, 'REFUNDED'::character varying])::text[])))`
- `orders_shipping_method_check`: `CHECK (((shipping_method)::text = ANY ((ARRAY['STANDARD'::character varying, 'EXPRESS'::character varying])::text[])))`
- `orders_status_check`: `CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'CONFIRMED'::character varying, 'PROCESSING'::character varying, 'SHIPPED'::character varying, 'DELIVERED'::character varying, 'COMPLETED'::character varying, 'CANCELLED'::character varying, 'RETURNED'::character varying])::text[])))`
- `orders_user_id_fkey`: `FOREIGN KEY (user_id) REFERENCES users(id)`
- `orders_pkey`: `PRIMARY KEY (id)`
- `uk_orders_number`: `UNIQUE (order_number)`

Indexes:
- `CREATE INDEX idx_orders_status ON public.orders USING btree (status)`
- `CREATE INDEX idx_orders_status_date ON public.orders USING btree (status, ordered_at DESC)`
- `CREATE INDEX idx_orders_user_id ON public.orders USING btree (user_id)`
- `CREATE INDEX idx_orders_user_ordered_at ON public.orders USING btree (user_id, ordered_at DESC)`
- `CREATE INDEX idx_orders_user_status ON public.orders USING btree (user_id, status)`
- `CREATE UNIQUE INDEX orders_pkey ON public.orders USING btree (id)`
- `CREATE UNIQUE INDEX uk_orders_number ON public.orders USING btree (order_number)`

### password_reset_tokens

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `user_id` | `uuid` | Có | — |
| `token_hash` | `character varying(255)` | Có | — |
| `is_used` | `boolean` | Có | `false` |
| `expires_at` | `timestamp with time zone` | Có | — |
| `created_at` | `timestamp with time zone` | Có | `now()` |

Constraint:
- `password_reset_tokens_user_id_fkey`: `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE`
- `password_reset_tokens_pkey`: `PRIMARY KEY (id)`
- `uk_password_reset_hash`: `UNIQUE (token_hash)`

Indexes:
- `CREATE INDEX idx_pw_reset_expires_at ON public.password_reset_tokens USING btree (expires_at)`
- `CREATE INDEX idx_pw_reset_user_id ON public.password_reset_tokens USING btree (user_id)`
- `CREATE UNIQUE INDEX password_reset_tokens_pkey ON public.password_reset_tokens USING btree (id)`
- `CREATE UNIQUE INDEX uk_password_reset_hash ON public.password_reset_tokens USING btree (token_hash)`

### payment_transactions

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `order_id` | `uuid` | Có | — |
| `app_trans_id` | `character varying(100)` | Có | — |
| `method` | `character varying(30)` | Có | `'ZALOPAY'::character varying` |
| `amount` | `numeric(12,2)` | Có | — |
| `status` | `character varying(20)` | Có | `'PENDING'::character varying` |
| `zp_trans_id` | `character varying(100)` | Không | — |
| `raw_response` | `jsonb` | Không | — |
| `created_at` | `timestamp with time zone` | Có | `now()` |
| `updated_at` | `timestamp with time zone` | Có | `now()` |

Constraint:
- `ck_payment_amount_positive`: `CHECK ((amount > (0)::numeric))`
- `ck_payment_method_zalopay`: `CHECK (((method)::text = 'ZALOPAY'::text))`
- `payment_transactions_status_check`: `CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'SUCCESS'::character varying, 'FAILED'::character varying])::text[])))`
- `payment_transactions_order_id_fkey`: `FOREIGN KEY (order_id) REFERENCES orders(id)`
- `payment_transactions_pkey`: `PRIMARY KEY (id)`
- `uk_payment_app_trans_id`: `UNIQUE (app_trans_id)`

Indexes:
- `CREATE INDEX idx_payment_order_id ON public.payment_transactions USING btree (order_id)`
- `CREATE INDEX idx_payment_pending_created ON public.payment_transactions USING btree (created_at) WHERE ((status)::text = 'PENDING'::text)`
- `CREATE INDEX idx_payment_status ON public.payment_transactions USING btree (status)`
- `CREATE UNIQUE INDEX payment_transactions_pkey ON public.payment_transactions USING btree (id)`
- `CREATE UNIQUE INDEX uk_payment_app_trans_id ON public.payment_transactions USING btree (app_trans_id)`
- `CREATE UNIQUE INDEX uk_payment_order ON public.payment_transactions USING btree (order_id)`
- `CREATE UNIQUE INDEX uk_payment_zp_trans_id ON public.payment_transactions USING btree (zp_trans_id) WHERE (zp_trans_id IS NOT NULL)`

### product_images

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `product_id` | `uuid` | Có | — |
| `image_url` | `text` | Có | — |
| `sort_order` | `integer` | Có | `0` |
| `is_primary` | `boolean` | Có | `false` |
| `created_at` | `timestamp with time zone` | Có | `now()` |
| `cloudinary_public_id` | `character varying(255)` | Không | — |

Constraint:
- `product_images_product_id_fkey`: `FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE`
- `product_images_pkey`: `PRIMARY KEY (id)`

Indexes:
- `CREATE INDEX idx_images_product_id ON public.product_images USING btree (product_id)`
- `CREATE UNIQUE INDEX product_images_pkey ON public.product_images USING btree (id)`
- `CREATE UNIQUE INDEX uk_product_images_cloudinary_public_id ON public.product_images USING btree (cloudinary_public_id) WHERE (cloudinary_public_id IS NOT NULL)`

### product_tags

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `product_id` | `uuid` | Có | — |
| `tag_id` | `uuid` | Có | — |

Constraint:
- `product_tags_product_id_fkey`: `FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE`
- `product_tags_tag_id_fkey`: `FOREIGN KEY (tag_id) REFERENCES tags(id) ON DELETE CASCADE`
- `product_tags_pkey`: `PRIMARY KEY (product_id, tag_id)`

Indexes:
- `CREATE UNIQUE INDEX product_tags_pkey ON public.product_tags USING btree (product_id, tag_id)`

### product_variants

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `product_id` | `uuid` | Có | — |
| `sku` | `character varying(100)` | Có | — |
| `size` | `character varying(20)` | Không | — |
| `color` | `character varying(50)` | Không | — |
| `color_hex` | `character varying(7)` | Không | — |
| `price` | `numeric(12,2)` | Có | — |
| `original_price` | `numeric(12,2)` | Không | — |
| `image_url` | `text` | Không | — |
| `is_active` | `boolean` | Có | `true` |
| `created_at` | `timestamp with time zone` | Có | `now()` |
| `updated_at` | `timestamp with time zone` | Có | `now()` |

Constraint:
- `product_variants_original_price_check`: `CHECK ((original_price >= (0)::numeric))`
- `product_variants_price_check`: `CHECK ((price >= (0)::numeric))`
- `product_variants_product_id_fkey`: `FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE`
- `product_variants_pkey`: `PRIMARY KEY (id)`
- `uk_variants_sku`: `UNIQUE (sku)`

Indexes:
- `CREATE INDEX idx_variants_product_id ON public.product_variants USING btree (product_id)`
- `CREATE UNIQUE INDEX product_variants_pkey ON public.product_variants USING btree (id)`
- `CREATE UNIQUE INDEX uk_variants_sku ON public.product_variants USING btree (sku)`

### products

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `category_id` | `uuid` | Có | — |
| `brand_id` | `uuid` | Có | — |
| `name` | `character varying(300)` | Có | — |
| `slug` | `character varying(350)` | Có | — |
| `description` | `text` | Không | — |
| `status` | `character varying(20)` | Có | `'ACTIVE'::character varying` |
| `gender` | `character varying(20)` | Không | — |
| `style` | `character varying(50)` | Không | — |
| `material` | `character varying(100)` | Không | — |
| `base_price` | `numeric(12,2)` | Có | — |
| `avg_rating` | `numeric(3,2)` | Có | `0` |
| `review_count` | `integer` | Có | `0` |
| `total_sold` | `integer` | Có | `0` |
| `created_at` | `timestamp with time zone` | Có | `now()` |
| `updated_at` | `timestamp with time zone` | Có | `now()` |

Constraint:
- `products_avg_rating_check`: `CHECK (((avg_rating >= (0)::numeric) AND (avg_rating <= (5)::numeric)))`
- `products_base_price_check`: `CHECK ((base_price >= (0)::numeric))`
- `products_gender_check`: `CHECK (((gender)::text = ANY ((ARRAY['MALE'::character varying, 'FEMALE'::character varying, 'UNISEX'::character varying])::text[])))`
- `products_status_check`: `CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'INACTIVE'::character varying, 'DRAFT'::character varying, 'DISCONTINUED'::character varying])::text[])))`
- `products_brand_id_fkey`: `FOREIGN KEY (brand_id) REFERENCES brands(id)`
- `products_category_id_fkey`: `FOREIGN KEY (category_id) REFERENCES categories(id)`
- `products_pkey`: `PRIMARY KEY (id)`
- `uk_products_slug`: `UNIQUE (slug)`

Indexes:
- `CREATE INDEX idx_products_brand ON public.products USING btree (brand_id)`
- `CREATE INDEX idx_products_category ON public.products USING btree (category_id)`
- `CREATE INDEX idx_products_newest ON public.products USING btree (created_at DESC) WHERE ((status)::text = 'ACTIVE'::text)`
- `CREATE INDEX idx_products_recommendation ON public.products USING btree (status, gender, style, base_price) WHERE ((status)::text = 'ACTIVE'::text)`
- `CREATE INDEX idx_products_search ON public.products USING gin (to_tsvector('simple'::regconfig, (((name)::text \|\| ' '::text) \|\| COALESCE(description, ''::text))))`
- `CREATE INDEX idx_products_status_brand ON public.products USING btree (status, brand_id)`
- `CREATE INDEX idx_products_status_category ON public.products USING btree (status, category_id)`
- `CREATE INDEX idx_products_status_gender ON public.products USING btree (status, gender)`
- `CREATE INDEX idx_products_status_price ON public.products USING btree (status, base_price)`
- `CREATE INDEX idx_products_top_rated ON public.products USING btree (avg_rating DESC) WHERE (((status)::text = 'ACTIVE'::text) AND (review_count > 0))`
- `CREATE INDEX idx_products_trending ON public.products USING btree (total_sold DESC) WHERE ((status)::text = 'ACTIVE'::text)`
- `CREATE UNIQUE INDEX products_pkey ON public.products USING btree (id)`
- `CREATE UNIQUE INDEX uk_products_slug ON public.products USING btree (slug)`

### recommendation_logs

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `user_id` | `uuid` | Có | — |
| `type` | `character varying(20)` | Có | — |
| `source` | `character varying(30)` | Không | — |
| `product_ids` | `jsonb` | Không | — |
| `clicked_product_id` | `uuid` | Không | — |
| `created_at` | `timestamp with time zone` | Có | `now()` |

Constraint:
- `recommendation_logs_type_check`: `CHECK (((type)::text = ANY ((ARRAY['IMPRESSION'::character varying, 'CLICK'::character varying])::text[])))`
- `recommendation_logs_clicked_product_id_fkey`: `FOREIGN KEY (clicked_product_id) REFERENCES products(id) ON DELETE SET NULL`
- `recommendation_logs_user_id_fkey`: `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE`
- `recommendation_logs_pkey`: `PRIMARY KEY (id)`

Indexes:
- `CREATE INDEX idx_rec_logs_user_type ON public.recommendation_logs USING btree (user_id, type, created_at)`
- `CREATE UNIQUE INDEX recommendation_logs_pkey ON public.recommendation_logs USING btree (id)`

### refresh_tokens

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `user_id` | `uuid` | Có | — |
| `token_hash` | `character varying(255)` | Có | — |
| `device_info` | `character varying(255)` | Không | — |
| `expires_at` | `timestamp with time zone` | Có | — |
| `is_revoked` | `boolean` | Có | `false` |
| `created_at` | `timestamp with time zone` | Có | `now()` |

Constraint:
- `refresh_tokens_user_id_fkey`: `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE`
- `refresh_tokens_pkey`: `PRIMARY KEY (id)`
- `uk_refresh_tokens_hash`: `UNIQUE (token_hash)`

Indexes:
- `CREATE INDEX idx_refresh_tokens_expires_at ON public.refresh_tokens USING btree (expires_at)`
- `CREATE INDEX idx_refresh_tokens_user_id ON public.refresh_tokens USING btree (user_id)`
- `CREATE UNIQUE INDEX refresh_tokens_pkey ON public.refresh_tokens USING btree (id)`
- `CREATE UNIQUE INDEX uk_refresh_tokens_hash ON public.refresh_tokens USING btree (token_hash)`

### reviews

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `user_id` | `uuid` | Có | — |
| `product_id` | `uuid` | Có | — |
| `order_item_id` | `uuid` | Không | — |
| `rating` | `smallint` | Có | — |
| `content` | `text` | Không | — |
| `status` | `character varying(20)` | Có | `'PENDING'::character varying` |
| `created_at` | `timestamp with time zone` | Có | `now()` |
| `updated_at` | `timestamp with time zone` | Có | `now()` |

Constraint:
- `reviews_rating_check`: `CHECK (((rating >= 1) AND (rating <= 5)))`
- `reviews_status_check`: `CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'APPROVED'::character varying, 'REJECTED'::character varying])::text[])))`
- `reviews_order_item_id_fkey`: `FOREIGN KEY (order_item_id) REFERENCES order_items(id) ON DELETE SET NULL`
- `reviews_product_id_fkey`: `FOREIGN KEY (product_id) REFERENCES products(id)`
- `reviews_user_id_fkey`: `FOREIGN KEY (user_id) REFERENCES users(id)`
- `reviews_pkey`: `PRIMARY KEY (id)`
- `uk_reviews_order_item`: `UNIQUE (order_item_id)`
- `uk_reviews_user_product`: `UNIQUE (user_id, product_id)`

Indexes:
- `CREATE INDEX idx_reviews_product_id ON public.reviews USING btree (product_id)`
- `CREATE INDEX idx_reviews_product_status ON public.reviews USING btree (product_id, status)`
- `CREATE UNIQUE INDEX reviews_pkey ON public.reviews USING btree (id)`
- `CREATE UNIQUE INDEX uk_reviews_order_item ON public.reviews USING btree (order_item_id)`
- `CREATE UNIQUE INDEX uk_reviews_user_product ON public.reviews USING btree (user_id, product_id)`

### roles

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `name` | `character varying(50)` | Có | — |

Constraint:
- `roles_pkey`: `PRIMARY KEY (id)`
- `uk_roles_name`: `UNIQUE (name)`

Indexes:
- `CREATE UNIQUE INDEX roles_pkey ON public.roles USING btree (id)`
- `CREATE UNIQUE INDEX uk_roles_name ON public.roles USING btree (name)`

### security_audit_logs

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `user_id` | `uuid` | Không | — |
| `event_type` | `character varying(50)` | Có | — |
| `ip_address` | `character varying(45)` | Không | — |
| `user_agent` | `text` | Không | — |
| `metadata` | `jsonb` | Không | — |
| `created_at` | `timestamp with time zone` | Có | `now()` |

Constraint:
- `security_audit_logs_user_id_fkey`: `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL`
- `security_audit_logs_pkey`: `PRIMARY KEY (id)`

Indexes:
- `CREATE INDEX idx_audit_created_at ON public.security_audit_logs USING btree (created_at)`
- `CREATE INDEX idx_audit_event_type ON public.security_audit_logs USING btree (event_type)`
- `CREATE INDEX idx_audit_user_id ON public.security_audit_logs USING btree (user_id)`
- `CREATE UNIQUE INDEX security_audit_logs_pkey ON public.security_audit_logs USING btree (id)`

### tags

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `name` | `character varying(50)` | Có | — |
| `slug` | `character varying(60)` | Có | — |

Constraint:
- `tags_pkey`: `PRIMARY KEY (id)`
- `uk_tags_name`: `UNIQUE (name)`
- `uk_tags_slug`: `UNIQUE (slug)`

Indexes:
- `CREATE UNIQUE INDEX tags_pkey ON public.tags USING btree (id)`
- `CREATE UNIQUE INDEX uk_tags_name ON public.tags USING btree (name)`
- `CREATE UNIQUE INDEX uk_tags_slug ON public.tags USING btree (slug)`

### user_events

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `user_id` | `uuid` | Không | — |
| `session_id` | `character varying(64)` | Không | — |
| `event_type` | `character varying(30)` | Có | — |
| `product_id` | `uuid` | Không | — |
| `category_id` | `uuid` | Không | — |
| `metadata` | `jsonb` | Không | — |
| `created_at` | `timestamp with time zone` | Có | `now()` |

Constraint:
- `chk_event_identity`: `CHECK (((user_id IS NOT NULL) OR (session_id IS NOT NULL)))`
- `user_events_event_type_check`: `CHECK (((event_type)::text = ANY ((ARRAY['VIEW_PRODUCT'::character varying, 'ADD_TO_CART'::character varying, 'ADD_TO_WISHLIST'::character varying, 'PURCHASE'::character varying, 'REVIEW'::character varying])::text[])))`
- `user_events_category_id_fkey`: `FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE SET NULL`
- `user_events_product_id_fkey`: `FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE SET NULL`
- `user_events_user_id_fkey`: `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL`
- `user_events_pkey`: `PRIMARY KEY (id)`

Indexes:
- `CREATE INDEX idx_events_product ON public.user_events USING btree (product_id) WHERE (product_id IS NOT NULL)`
- `CREATE INDEX idx_events_session_id ON public.user_events USING btree (session_id) WHERE ((session_id IS NOT NULL) AND (user_id IS NULL))`
- `CREATE INDEX idx_events_user_created ON public.user_events USING btree (user_id, created_at DESC)`
- `CREATE INDEX idx_events_user_type_date ON public.user_events USING btree (user_id, event_type, created_at DESC)`
- `CREATE UNIQUE INDEX uk_user_events_idempotency_key ON public.user_events USING btree (((metadata ->> 'idempotencyKey'::text))) WHERE ((metadata ? 'idempotencyKey'::text) AND (NULLIF((metadata ->> 'idempotencyKey'::text), ''::text) IS NOT NULL))`
- `CREATE UNIQUE INDEX user_events_pkey ON public.user_events USING btree (id)`

### user_preference_snapshots

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `user_id` | `uuid` | Có | — |
| `category_scores` | `jsonb` | Có | `'{}'::jsonb` |
| `brand_scores` | `jsonb` | Có | `'{}'::jsonb` |
| `tag_scores` | `jsonb` | Có | `'{}'::jsonb` |
| `avg_price_min` | `numeric(12,2)` | Không | — |
| `avg_price_max` | `numeric(12,2)` | Không | — |
| `preferred_price_center` | `numeric(12,2)` | Không | — |
| `style_preferences` | `jsonb` | Không | `'{}'::jsonb` |
| `computed_at` | `timestamp with time zone` | Có | `now()` |
| `price_preference` | `jsonb` | Có | `'{"p25": 0, "p75": 0, "center": 0, "observationCount": 0}'::jsonb` |
| `interaction_count` | `bigint` | Có | `0` |
| `last_computed_at` | `timestamp with time zone` | Có | `now()` |

Constraint:
- `user_preference_snapshots_user_id_fkey`: `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE`
- `user_preference_snapshots_pkey`: `PRIMARY KEY (id)`
- `uk_user_pref_user`: `UNIQUE (user_id)`

Indexes:
- `CREATE UNIQUE INDEX uk_user_pref_user ON public.user_preference_snapshots USING btree (user_id)`
- `CREATE UNIQUE INDEX user_preference_snapshots_pkey ON public.user_preference_snapshots USING btree (id)`

### user_roles

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `user_id` | `uuid` | Có | — |
| `role_id` | `uuid` | Có | — |

Constraint:
- `user_roles_role_id_fkey`: `FOREIGN KEY (role_id) REFERENCES roles(id) ON DELETE CASCADE`
- `user_roles_user_id_fkey`: `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE`
- `user_roles_pkey`: `PRIMARY KEY (user_id, role_id)`

Indexes:
- `CREATE UNIQUE INDEX user_roles_pkey ON public.user_roles USING btree (user_id, role_id)`

### users

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `email` | `character varying(255)` | Có | — |
| `username` | `character varying(50)` | Có | — |
| `password_hash` | `character varying(255)` | Có | — |
| `full_name` | `character varying(150)` | Có | — |
| `phone` | `character varying(20)` | Không | — |
| `avatar_url` | `text` | Không | — |
| `status` | `character varying(20)` | Có | `'ACTIVE'::character varying` |
| `email_verified_at` | `timestamp with time zone` | Không | — |
| `created_at` | `timestamp with time zone` | Có | `now()` |
| `updated_at` | `timestamp with time zone` | Có | `now()` |
| `avatar_public_id` | `character varying(255)` | Không | — |

Constraint:
- `users_status_check`: `CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'INACTIVE'::character varying, 'BANNED'::character varying])::text[])))`
- `users_pkey`: `PRIMARY KEY (id)`
- `uk_users_email`: `UNIQUE (email)`
- `uk_users_username`: `UNIQUE (username)`

Indexes:
- `CREATE INDEX idx_users_status ON public.users USING btree (status)`
- `CREATE INDEX idx_users_unverified_created_at ON public.users USING btree (created_at) WHERE (email_verified_at IS NULL)`
- `CREATE UNIQUE INDEX uk_users_email ON public.users USING btree (email)`
- `CREATE UNIQUE INDEX uk_users_username ON public.users USING btree (username)`
- `CREATE UNIQUE INDEX users_pkey ON public.users USING btree (id)`

### wishlist_items

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `user_id` | `uuid` | Có | — |
| `product_id` | `uuid` | Có | — |
| `added_at` | `timestamp with time zone` | Có | `now()` |

Constraint:
- `wishlist_items_product_id_fkey`: `FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE`
- `wishlist_items_user_id_fkey`: `FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE`
- `wishlist_items_pkey`: `PRIMARY KEY (id)`
- `uk_wishlist_user_product`: `UNIQUE (user_id, product_id)`

Indexes:
- `CREATE UNIQUE INDEX uk_wishlist_user_product ON public.wishlist_items USING btree (user_id, product_id)`
- `CREATE UNIQUE INDEX wishlist_items_pkey ON public.wishlist_items USING btree (id)`


## 4. Migration và ownership

- V1: create users and auth — success=true.
- V2: create catalog — success=true.
- V3: create inventory — success=true.
- V4: create commerce — success=true.
- V5: create payment — success=true.
- V6: create reviews — success=true.
- V7: create personalization — success=true.
- V8: create notifications — success=true.
- V9: create indexes — success=true.
- V10: add cloudinary public id — success=true.
- V11: inventory defaults — success=true.
- V12: promotion coupon rules — success=true.
- V13: payment integrity — success=true.
- V14: order checkout support — success=true.
- V15: add product id to order items — success=true.
- V16: search enhancement and user avatar — success=true.
- V17: user event idempotency — success=true.
- V18: recommendation preference snapshot — success=true.

Không sửa/repair/delete applied migration để làm docs khớp. Tổng table khi tính flyway_schema_history là32; bảng metadata không thuộc31 bảng nghiệp vụ.

Metadata lần này chỉ đọc schema, không đọc nội dung customer/credential, không seed/backfill/reset. Dữ liệu runtime/catalog thay đổi theo môi trường; không đóng đinh số review/order/event vào schema design.

## 5. Giới hạn

Các bảng đã có không đồng nghĩa đã có chức năng tương ứng: recommendation_logs chưa có ingestion, tags/style không được dùng trong scorer, RETURNED chỉ là enum/schema nếu không có transition. Không có schema thêm cho demo/ML. Kiểm chứng business flow dựa code/tests/progress, không chỉ dictionary.

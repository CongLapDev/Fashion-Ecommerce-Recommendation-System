# Từ điển dữ liệu HCL Fashion

Phạm vi: 38 bảng, 309 thuộc tính và 52 quan hệ khóa ngoại theo định nghĩa dữ liệu được khảo sát. Ký hiệu PK: khóa chính; FK: khóa ngoại. Không chứa dữ liệu tài khoản hay giá trị giao dịch thực tế.

## addresses

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| user_id | uuid | Có | FK → users |
| full_name | varchar(150) | Có | — |
| phone | varchar(20) | Có | — |
| province | varchar(100) | Có | — |
| district | varchar(100) | Có | — |
| ward | varchar(100) | Không | — |
| street | varchar(255) | Có | — |
| is_default | boolean | Có | — |
| created_at | timestamptz | Có | — |
| updated_at | timestamptz | Có | — |

## brands

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| name | varchar(100) | Có | — |
| slug | varchar(120) | Có | — |
| description | text | Không | — |
| logo_url | text | Không | — |
| is_active | boolean | Có | — |
| created_at | timestamptz | Có | — |

## cart_items

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| cart_id | uuid | Có | FK → carts |
| variant_id | uuid | Có | FK → product_variants |
| quantity | integer | Có | — |
| added_at | timestamptz | Có | — |
| updated_at | timestamptz | Có | — |

## carts

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| user_id | uuid | Có | FK → users |
| created_at | timestamptz | Có | — |
| updated_at | timestamptz | Có | — |

## categories

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| parent_id | uuid | Không | FK → categories |
| name | varchar(100) | Có | — |
| slug | varchar(120) | Có | — |
| description | text | Không | — |
| image_url | text | Không | — |
| sort_order | integer | Có | — |
| is_active | boolean | Có | — |
| created_at | timestamptz | Có | — |
| updated_at | timestamptz | Có | — |

## coupon_categories

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| coupon_id | uuid | Có | PK; FK → coupons |
| category_id | uuid | Có | PK; FK → categories |

## coupon_return_receipts

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| return_id | uuid | Có | PK; FK → order_returns |
| order_id | uuid | Có | FK → orders |
| coupon_id | uuid | Có | FK → coupons |
| created_at | timestamptz | Có | — |

## coupons

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| code | varchar(50) | Có | — |
| type | varchar(20) | Có | — |
| value | numeric(12,2) | Có | — |
| min_order_amount | numeric(12,2) | Có | — |
| max_discount_amount | numeric(12,2) | Không | — |
| max_uses | integer | Không | — |
| used_count | integer | Có | — |
| starts_at | timestamptz | Có | — |
| expires_at | timestamptz | Có | — |
| is_active | boolean | Có | — |
| created_at | timestamptz | Có | — |
| updated_at | timestamptz | Có | — |
| version | bigint | Có | — |

## email_verification_tokens

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| user_id | uuid | Có | FK → users |
| token_hash | varchar(64) | Có | — |
| is_used | boolean | Có | — |
| expires_at | timestamptz | Có | — |
| created_at | timestamptz | Có | — |

## inventory

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| variant_id | uuid | Có | FK → product_variants |
| quantity | integer | Có | — |
| reserved_quantity | integer | Có | — |
| reorder_threshold | integer | Có | — |
| updated_at | timestamptz | Có | — |
| version | bigint | Có | — |

## inventory_return_receipts

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| return_id | uuid | Có | PK; FK → order_returns |
| items_fingerprint | varchar(64) | Có | — |
| created_at | timestamptz | Có | — |

## notifications

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| user_id | uuid | Có | FK → users |
| type | varchar(30) | Có | — |
| title | varchar(255) | Có | — |
| content | text | Không | — |
| is_read | boolean | Có | — |
| ref_type | varchar(30) | Không | — |
| ref_id | uuid | Không | — |
| created_at | timestamptz | Có | — |
| read_at | timestamptz | Không | — |

## order_daily_counters

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| order_date | date | Có | PK |
| last_value | integer | Có | — |

## order_items

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| order_id | uuid | Có | FK → orders |
| variant_id | uuid | Không | FK → product_variants |
| product_name_snapshot | varchar(300) | Có | — |
| variant_sku_snapshot | varchar(100) | Có | — |
| variant_size_snapshot | varchar(20) | Không | — |
| variant_color_snapshot | varchar(50) | Không | — |
| variant_image_snapshot | text | Không | — |
| unit_price_snapshot | numeric(12,2) | Có | — |
| quantity | integer | Có | — |
| subtotal | numeric(12,2) | Có | — |
| product_id | uuid | Không | FK → products |
| category_id_snapshot | uuid | Không | — |
| category_name_snapshot | varchar(150) | Không | — |
| net_amount_snapshot | numeric(12,2) | Không | — |

## order_returns

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| order_id | uuid | Có | FK → orders |
| user_id | uuid | Có | FK → users |
| status | varchar(20) | Có | — |
| reason | varchar(1000) | Có | — |
| admin_note | varchar(1000) | Không | — |
| requested_at | timestamptz | Có | — |
| decided_at | timestamptz | Không | — |
| decided_by | uuid | Không | FK → users |
| version | bigint | Có | — |
| created_at | timestamptz | Có | — |
| updated_at | timestamptz | Có | — |

## order_status_history

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| order_id | uuid | Có | FK → orders |
| status | varchar(30) | Có | — |
| note | text | Không | — |
| changed_by | uuid | Không | FK → users |
| created_at | timestamptz | Có | — |

## orders

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| order_number | varchar(20) | Có | — |
| user_id | uuid | Có | FK → users |
| shipping_name | varchar(150) | Có | — |
| shipping_phone | varchar(20) | Có | — |
| shipping_province | varchar(100) | Có | — |
| shipping_district | varchar(100) | Có | — |
| shipping_ward | varchar(100) | Không | — |
| shipping_street | varchar(255) | Có | — |
| shipping_method | varchar(10) | Có | — |
| subtotal | numeric(12,2) | Có | — |
| shipping_fee | numeric(12,2) | Có | — |
| discount_amount | numeric(12,2) | Có | — |
| total_amount | numeric(12,2) | Có | — |
| payment_method | varchar(30) | Có | — |
| payment_status | varchar(20) | Có | — |
| status | varchar(30) | Có | — |
| coupon_code | varchar(50) | Không | — |
| notes | text | Không | — |
| ordered_at | timestamptz | Có | — |
| updated_at | timestamptz | Có | — |
| paid_at | timestamptz | Không | — |

## password_reset_tokens

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| user_id | uuid | Có | FK → users |
| token_hash | varchar(255) | Có | — |
| is_used | boolean | Có | — |
| expires_at | timestamptz | Có | — |
| created_at | timestamptz | Có | — |

## payment_transactions

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| order_id | uuid | Có | FK → orders |
| app_trans_id | varchar(100) | Có | — |
| method | varchar(30) | Có | — |
| amount | numeric(12,2) | Có | — |
| status | varchar(20) | Có | — |
| zp_trans_id | varchar(100) | Không | — |
| raw_response | jsonb | Không | — |
| created_at | timestamptz | Có | — |
| updated_at | timestamptz | Có | — |

## product_images

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| product_id | uuid | Có | FK → products |
| image_url | text | Có | — |
| sort_order | integer | Có | — |
| is_primary | boolean | Có | — |
| created_at | timestamptz | Có | — |
| cloudinary_public_id | varchar(255) | Không | — |

## product_tags

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| product_id | uuid | Có | PK; FK → products |
| tag_id | uuid | Có | PK; FK → tags |

## product_variants

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| product_id | uuid | Có | FK → products |
| sku | varchar(100) | Có | — |
| size | varchar(20) | Không | — |
| color | varchar(50) | Không | — |
| color_hex | varchar(7) | Không | — |
| price | numeric(12,2) | Có | — |
| original_price | numeric(12,2) | Không | — |
| image_url | text | Không | — |
| is_active | boolean | Có | — |
| created_at | timestamptz | Có | — |
| updated_at | timestamptz | Có | — |

## products

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| category_id | uuid | Có | FK → categories |
| brand_id | uuid | Có | FK → brands |
| name | varchar(300) | Có | — |
| slug | varchar(350) | Có | — |
| description | text | Không | — |
| status | varchar(20) | Có | — |
| gender | varchar(20) | Không | — |
| style | varchar(50) | Không | — |
| material | varchar(100) | Không | — |
| base_price | numeric(12,2) | Có | — |
| avg_rating | numeric(3,2) | Có | — |
| review_count | integer | Có | — |
| total_sold | integer | Có | — |
| created_at | timestamptz | Có | — |
| updated_at | timestamptz | Có | — |

## recommendation_logs

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| user_id | uuid | Có | FK → users |
| type | varchar(20) | Có | — |
| source | varchar(30) | Không | — |
| product_ids | jsonb | Không | — |
| clicked_product_id | uuid | Không | FK → products |
| created_at | timestamptz | Có | — |

## recommendation_telemetry

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| response_id | uuid | Có | — |
| render_id | uuid | Có | FK → recommendation_telemetry |
| user_id | uuid | Có | FK → recommendation_telemetry, users |
| product_id | uuid | Có | FK → recommendation_telemetry |
| placement | varchar(32) | Có | — |
| pool_source | varchar(24) | Có | — |
| fallback_reason | varchar(64) | Không | — |
| item_origin | varchar(24) | Có | — |
| position | integer | Có | — |
| event_type | varchar(10) | Có | — |
| is_implicit | boolean | Có | — |
| impression_id | uuid | Không | FK → recommendation_telemetry |
| provenance | varchar(16) | Có | — |
| occurred_at | timestamptz | Có | — |
| created_at | timestamptz | Có | — |

## refresh_tokens

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| user_id | uuid | Có | FK → users |
| token_hash | varchar(255) | Có | — |
| device_info | varchar(255) | Không | — |
| expires_at | timestamptz | Có | — |
| is_revoked | boolean | Có | — |
| created_at | timestamptz | Có | — |

## reviews

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| user_id | uuid | Có | FK → users |
| product_id | uuid | Có | FK → products |
| order_item_id | uuid | Không | FK → order_items |
| rating | smallint | Có | — |
| content | text | Không | — |
| status | varchar(20) | Có | — |
| created_at | timestamptz | Có | — |
| updated_at | timestamptz | Có | — |

## roles

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| name | varchar(50) | Có | — |

## security_audit_logs

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| user_id | uuid | Không | FK → users |
| event_type | varchar(50) | Có | — |
| ip_address | varchar(45) | Không | — |
| user_agent | text | Không | — |
| metadata | jsonb | Không | — |
| created_at | timestamptz | Có | — |

## tags

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| name | varchar(50) | Có | — |
| slug | varchar(60) | Có | — |

## user_events

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| user_id | uuid | Không | FK → users |
| session_id | varchar(64) | Không | — |
| event_type | varchar(30) | Có | — |
| product_id | uuid | Không | FK → products |
| category_id | uuid | Không | FK → categories |
| metadata | jsonb | Không | — |
| created_at | timestamptz | Có | — |

## user_preference_snapshots

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| user_id | uuid | Có | FK → users |
| category_scores | jsonb | Có | — |
| brand_scores | jsonb | Có | — |
| tag_scores | jsonb | Có | — |
| avg_price_min | numeric(12,2) | Không | — |
| avg_price_max | numeric(12,2) | Không | — |
| preferred_price_center | numeric(12,2) | Không | — |
| style_preferences | jsonb | Không | — |
| computed_at | timestamptz | Có | — |
| price_preference | jsonb | Có | — |
| interaction_count | bigint | Có | — |
| last_computed_at | timestamptz | Có | — |
| schema_version | integer | Có | — |

## user_roles

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| user_id | uuid | Có | PK; FK → users |
| role_id | uuid | Có | PK; FK → roles |

## user_status_history

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| user_id | uuid | Có | FK → users |
| admin_id | uuid | Không | FK → users |
| previous_status | varchar(20) | Có | — |
| status | varchar(20) | Có | — |
| reason | varchar(1000) | Có | — |
| security_version | bigint | Có | — |
| created_at | timestamptz | Có | — |

## users

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| email | varchar(255) | Có | — |
| username | varchar(50) | Có | — |
| password_hash | varchar(255) | Có | — |
| full_name | varchar(150) | Có | — |
| phone | varchar(20) | Không | — |
| avatar_url | text | Không | — |
| status | varchar(20) | Có | — |
| email_verified_at | timestamptz | Không | — |
| created_at | timestamptz | Có | — |
| updated_at | timestamptz | Có | — |
| avatar_public_id | varchar(255) | Không | — |
| security_version | bigint | Có | — |
| status_before_ban | varchar(20) | Không | — |

## wishlist_items

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| user_id | uuid | Có | FK → users |
| product_id | uuid | Có | FK → products |
| added_at | timestamptz | Có | — |

## admin_notifications

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| type | varchar(50) | Có | — |
| title | varchar(255) | Có | — |
| content | text | Không | — |
| ref_type | varchar(30) | Không | — |
| ref_id | uuid | Không | — |
| source_event_id | varchar(100) | Có | — |
| created_at | timestamptz | Có | — |

## admin_notification_recipients

| Thuộc tính | Kiểu dữ liệu | Bắt buộc | Khóa / tham chiếu |
|---|---|---|---|
| id | uuid | Có | PK |
| notification_id | uuid | Có | FK → admin_notifications |
| admin_id | uuid | Có | FK → users |
| is_read | boolean | Có | — |
| read_at | timestamptz | Không | — |
| created_at | timestamptz | Có | — |

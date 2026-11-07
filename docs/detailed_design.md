# Thiết kế chi tiết

## Cập nhật Cart upgrade — source 5548359, 05/11/2026

[As built giỏ/khóa/normalize/history/telemetry](requirements/10-cart-recommendation-upgrade.md), [API](api/01-current-api.md), [sơ đồ mới và đã đồng bộ](diagrams/README.md), [biên bản docs](progress/2026-11-05-cart-upgrade-docs-sync.md). Không thêm EntityGraph vào findForMutation: parent lock trước, items tải sau trong transaction. Shared CartProvider/Guest v3, popup, batch card/sales/history và V24 là thay đổi source hiện có, không phải tính năng mới của lượt docs. V24 chỉ nới placement/check telemetry, không tạo bảng history; V23 đã thêm notification ở baseline. ERD/dictionary V22 bên dưới được giữ có nhãn snapshot, chưa phải metadata V24 và không được dùng để khẳng định DB hiện tại đã migrate. Không query/alter DB ở lượt này.

## Snapshot thiết kế 22/10/2026

Đối chiếu source và metadata PostgreSQL trong transaction **READ ONLY**: **36 bảng nghiệp vụ, 295 cột, 6 view, Flyway V1–V22 thành công**; không tính flyway_schema_history. Đây là dictionary, không phải DDL để chạy lại hoặc hướng dẫn reset dữ liệu. Metadata không chứa dòng dữ liệu khách hàng hay secrets.

- [Danh mục sơ đồ hiện hành](diagrams/README.md): kiến trúc, DFD, use case, lớp, ERD, sequence, state và activity.
- [API](api/01-current-api.md), [hiện trạng](current-system.md), [module boundaries](architecture/03-modular-monolith.md).
- [Đặc tả gợi ý](architecture/09-two-tier-recommendation-engine.md) giữ quyền sở hữu công thức; telemetry không ghi vào user_events hoặc thay thuật toán.
- [Bằng chứng metadata](progress/evidence/system-diagrams-20261022/schema.json), [báo cáo đối chiếu](progress/2026-10-22-system-diagram-audit.md).

## Admin Catalog — refactor 23/10/2026

Đối chiếu nhánh `feature/admin-catalog-refactor`: refactor gốc `9f9725f`, bổ sung UX một trang/ảnh màu trong worktree sau `aea8ea4`, đóng gói trên nhánh feature theo yêu cầu. Không đổi entity/DTO/Flyway; dictionary DB phía dưới vẫn là snapshot22/10, không phải kết quả chụp lại. [Nghiệm thu UX mới](progress/2026-10-23-catalog-unified-create-color-images.md).

| Màn hình | Trách nhiệm |
|---|---|
| `/admin/catalog` | Bảng phân trang, thumbnail ưu tiên ảnh chính, trạng thái tiếng Việt, cảnh báo thiếu ảnh/biến thể; mở edit bằng dòng hoặc Sửa |
| `/admin/catalog/products/new` | Một trang gồm thông tin/ảnh/SKU/xuất bản; chọn Lưu bản nháp hoặc Lưu và mở bán; chỉ điều hướng `/:id/edit` sau khi hoàn tất |
| `/admin/catalog/products/:id/edit` | GET `/api/v1/admin/products/{id}` với ROLE_ADMIN, `ProductResponse.forAdmin` gồm cả variant inactive/ảnh/tag; mở trực tiếp hoặc refresh độc lập danh sách |
| `/admin/catalog/references?tab=categories\|brands\|tags` | ReferenceManager + drawer; danh sách không giới hạn chiều cao, xác nhận trước DELETE, lỗi tại field/section |

ProductFields dùng chung create/edit, ProductImagesEditor và ProductVariantsEditor cập nhật assets qua GET mà giữ form cơ bản đang sửa. URL preview được revoke khi đổi file/đóng/upload; file tối đa8MB; ảnh đầu tiên mặc định primary. Header dính lấy chiều cao topbar từ AdminLayout; form dirty được bảo vệ khi điều hướng/Back/beforeunload.

Create mới: DraftImagesEditor giữ File/object URL trên trình duyệt, ProductVariantsEditor chuẩn bị danh sách SKU cục bộ, không gọi API trước khi lưu. useProductCreation lần lượt POST DRAFT → upload ảnh → thay blob URL bằng URL server → lưu SKU → GET đối soát → PUT ACTIVE nếu chọn mở bán. SKU tự sinh được tính lại bằng6 ký tự ID thật; SKU tự chỉnh sửa giữ nguyên. Checkpoint ID sản phẩm/ảnh/SKU đã nhận phản hồi được giữ trong RAM để thử lại trên cùng trang; không POST lại phần đã xác nhận. SKU mất phản hồi được đối soát theo SKU và toàn bộ payload trên đúng product. Không có một transaction xuyên nhiều API/provider; reload/rời trang có thể mất File/checkpoint chưa lưu, nên có cảnh báo và link tới bản nháp đã tạo.

Ảnh màu: dùng trường `variant.imageUrl` hiện có, mỗi màu dùng chung một URL cho các size, không thêm entity Color hay gallery theo màu. ColorImageManager cho chọn ảnh trực tiếp trong lưới thumbnail, đặt tên màu và chuẩn bị thẻ màu trước khi thêm SKU. Form SKU chọn thẻ ảnh+tên rồi chọn size; không còn dropdown ảnh hoặc palette làm lựa chọn chính. Gợi ý tên12 màu, picker/HEX tùy chọn nằm trong phần dự phòng. Màu chưa có SKU lưu ở state frontend, hiển thị chưa lưu và có thể sửa tên/ảnh hoặc bỏ; chặn trùng tên đã chuẩn hóa. Tên/HEX của màu đã gắn SKU được giữ nguyên; đổi ảnh áp dụng tuần tự PUT full VariantRequest cho mọi SKU cùng màu, kể cả inactive, giữ nguyên SKU/giá/thuộc tính. Lỗi một phần báo tiến độ và reload, retry dùng PUT nên không tạo SKU mới. Dữ liệu cũ không tự map; nhóm có nhiều URL hiện cảnh báo chọn ảnh thống nhất. Xóa ảnh đang được SKU hoặc màu chuẩn bị tham chiếu bị chặn ở UI; đây chưa phải FK/guard server. Màu chuẩn bị tham gia cảnh báo rời trang; chỉ màu có SKU được lưu lên server. PDP hiển thị thumbnail+tên màu, đổi ảnh đầu gallery ngay trước khi chọn size, hỗ trợ URL ngoài gallery; thiếu/hỏng ảnh quay về gallery và tên/chấm màu dự phòng. Không tự backfill/reupload ảnh cũ.

**Publishing guard thuộc frontend:** chuyển từ trạng thái khác sang ACTIVE yêu cầu ít nhất1 ảnh được chọn primary và1 variant active. Backend `ProductRequest` chỉ validate status/fields, chưa enforce checklist hoặc transition matrix. Product vốn ACTIVE thiếu assets được cảnh báo màu earth nhưng vẫn lưu được; xóa ảnh/ẩn SKU không tự đổi product status. Public list/detail còn yêu cầu category và brand active. DISCONTINUED không phải trạng thái terminal ở form hiện tại.

Chất lượng ảnh PDP: `ProductGallery`/`ProductPhoto` và `productImageSource` tách khỏi page. Chỉ URL resize nhỏ hơn1200px trên host `salt.tikicdn.com`, path `/cache/.../ts/product/`, được thử cùng asset tại `/cache/w1200/`; URL provider khác và ảnh lớn hơn được giữ nguyên. Ô màu vẫn dùng URL thumbnail gốc. Trình tự lỗi: ảnh lớn → URL gốc cùng màu → gallery chung nếu URL gốc hỏng. `naturalWidth < 600` giới hạn hiển thị trong popup theo kích thước gốc và báo ảnh chất lượng thấp. Gallery object-cover/aspect2:3 theo design ban đầu; popup object-contain; popup mở chủ động, portal có dialog/focus trap, khóa scroll, Escape/trái/phải, chuyển ảnh và phóng to1:1 trong vùng cuộn. Không thêm field/API/migration hoặc sửa dữ liệu nguồn.

Category PUT gửi đủ name/slug/description/imageUrl/sortOrder/parentId/active; Brand gửi name/slug/description/active và giữ logoUrl hiện có; Tag chỉ name/slug. Category/Brand DELETE là deactivate, không từ chối chỉ vì đang có sản phẩm; Tag DELETE có thể bị FK từ product_tags từ chối. Các lỗi được dịch tiếng Việt, không hiển thị backend message thô.

Catalog không có field nhập tồn, không gọi Inventory API. V11 trigger PostgreSQL tạo dòng inventory mặc định0 cho SKU mới; nhập kho tại `/admin/inventory`. Publish product không thay quantity/reserved. Không thêm dependency giữa hai module.

Source sơ đồ: [use case Admin](diagrams/use-case/04-admin-use-cases.puml), [sequence sản phẩm](diagrams/sequence/14-admin-catalog-authoring-flow.puml), [sequence tham chiếu](diagrams/sequence/15-admin-catalog-reference-flow.puml), [activity xuất bản](diagrams/activity/05-admin-product-publishing.puml), [trạng thái](diagrams/state/07-product-publication-state.puml), [lớp/contract](diagrams/class/04-catalog-admin-contracts.puml). [Bằng chứng kiểm thử và giới hạn provider](progress/2026-10-23-admin-catalog-refactor.md).

## Quy tắc transaction và lịch sử

Checkout commit core trước gateway; không có ACID xuyên provider/MQ và chưa có outbox. Consume reservation ở DELIVERED. Approve return khóa Order → Return → Inventory theo variant UUID tăng → Coupon; quantity tăng, reserved giữ nguyên, coupon used_count giảm một lần. RETURNED không đồng nghĩa đã chuyển tiền hoàn, paymentStatus vẫn PAID.

Ban tăng security_version, xóa refresh cùng transaction; JWT kiểm tra ACTIVE/version bằng DB mỗi request. Restore giữ version và phục hồi trạng thái trước ban; legacy NULL trở về INACTIVE. Admin guard serialize bằng row ROLE_ADMIN.

Order item category/net snapshots giữ lịch sử báo cáo; SALE tại max(firstDelivery,paymentEvidence), RETURN tại approved.decided_at. Không trừ hàng trả ngược vào kỳ bán. asOf là cutoff sự kiện, không phải time-travel mọi dữ liệu mutable.

Snapshot V18 là nguồn preference mới, các cột V7 được mirror. V22 thêm schema_version (legacy1, upsert2) và telemetry riêng có signed provenance, không backfill recommendation_logs. Freshness mặc định bật từ 08/11/2026, sweeper60s chỉ quét RAM; batch6h là scheduler khác, vẫn mặc định disabled. Context global dùng chung RAM tối đa5 phút cho job đơn lẻ, batch xây riêng; không đổi công thức Hybrid Scoring.

## Dictionary 36 bảng

Nullable/default/constraint phản ánh metadata DB tại thời điểm chụp; không suy ra ứng dụng luôn tạo đủ các quan hệ tùy chọn. UNIQUE index ngoài constraint cần đọc migration gốc; đặc biệt payment_transactions.order_id có uk_payment_order bảo vệ tối đa một transaction/order.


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

Constraint thực tế:

```sql
addresses_pkey: PRIMARY KEY (id)
addresses_user_id_fkey: FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE UNIQUE INDEX addresses_pkey ON public.addresses USING btree (id);
CREATE INDEX idx_addresses_user_id ON public.addresses USING btree (user_id);
```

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

Constraint thực tế:

```sql
brands_pkey: PRIMARY KEY (id)
uk_brands_name: UNIQUE (name)
uk_brands_slug: UNIQUE (slug)
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE UNIQUE INDEX brands_pkey ON public.brands USING btree (id);
CREATE UNIQUE INDEX uk_brands_name ON public.brands USING btree (name);
CREATE UNIQUE INDEX uk_brands_slug ON public.brands USING btree (slug);
```

### cart_items

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `cart_id` | `uuid` | Có | — |
| `variant_id` | `uuid` | Có | — |
| `quantity` | `integer` | Có | — |
| `added_at` | `timestamp with time zone` | Có | `now()` |
| `updated_at` | `timestamp with time zone` | Có | `now()` |

Constraint thực tế:

```sql
cart_items_cart_id_fkey: FOREIGN KEY (cart_id) REFERENCES carts(id) ON DELETE CASCADE
cart_items_pkey: PRIMARY KEY (id)
cart_items_quantity_check: CHECK ((quantity > 0))
cart_items_variant_id_fkey: FOREIGN KEY (variant_id) REFERENCES product_variants(id)
uk_cart_items_cart_variant: UNIQUE (cart_id, variant_id)
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE UNIQUE INDEX cart_items_pkey ON public.cart_items USING btree (id);
CREATE UNIQUE INDEX uk_cart_items_cart_variant ON public.cart_items USING btree (cart_id, variant_id);
```

### carts

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `user_id` | `uuid` | Có | — |
| `created_at` | `timestamp with time zone` | Có | `now()` |
| `updated_at` | `timestamp with time zone` | Có | `now()` |

Constraint thực tế:

```sql
carts_pkey: PRIMARY KEY (id)
carts_user_id_fkey: FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
uk_carts_user: UNIQUE (user_id)
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE UNIQUE INDEX carts_pkey ON public.carts USING btree (id);
CREATE UNIQUE INDEX uk_carts_user ON public.carts USING btree (user_id);
```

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

Constraint thực tế:

```sql
categories_parent_id_fkey: FOREIGN KEY (parent_id) REFERENCES categories(id) ON DELETE SET NULL
categories_pkey: PRIMARY KEY (id)
uk_categories_slug: UNIQUE (slug)
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE UNIQUE INDEX categories_pkey ON public.categories USING btree (id);
CREATE INDEX idx_categories_parent_id ON public.categories USING btree (parent_id);
CREATE UNIQUE INDEX uk_categories_slug ON public.categories USING btree (slug);
```

### coupon_categories

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `coupon_id` | `uuid` | Có | — |
| `category_id` | `uuid` | Có | — |

Constraint thực tế:

```sql
coupon_categories_category_id_fkey: FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE RESTRICT
coupon_categories_coupon_id_fkey: FOREIGN KEY (coupon_id) REFERENCES coupons(id) ON DELETE CASCADE
coupon_categories_pkey: PRIMARY KEY (coupon_id, category_id)
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE UNIQUE INDEX coupon_categories_pkey ON public.coupon_categories USING btree (coupon_id, category_id);
CREATE INDEX idx_coupon_categories_category ON public.coupon_categories USING btree (category_id);
```

### coupon_return_receipts

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `return_id` | `uuid` | Có | — |
| `order_id` | `uuid` | Có | — |
| `coupon_id` | `uuid` | Có | — |
| `created_at` | `timestamp with time zone` | Có | `now()` |

Constraint thực tế:

```sql
coupon_return_receipts_coupon_id_fkey: FOREIGN KEY (coupon_id) REFERENCES coupons(id)
coupon_return_receipts_order_id_fkey: FOREIGN KEY (order_id) REFERENCES orders(id)
coupon_return_receipts_order_id_key: UNIQUE (order_id)
coupon_return_receipts_pkey: PRIMARY KEY (return_id)
coupon_return_receipts_return_id_fkey: FOREIGN KEY (return_id) REFERENCES order_returns(id)
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE UNIQUE INDEX coupon_return_receipts_order_id_key ON public.coupon_return_receipts USING btree (order_id);
CREATE UNIQUE INDEX coupon_return_receipts_pkey ON public.coupon_return_receipts USING btree (return_id);
```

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

Constraint thực tế:

```sql
ck_coupons_max_discount_positive: CHECK (((max_discount_amount IS NULL) OR (max_discount_amount > (0)::numeric)))
ck_coupons_max_uses_positive: CHECK (((max_uses IS NULL) OR (max_uses > 0)))
ck_coupons_min_order_non_negative: CHECK ((min_order_amount >= (0)::numeric))
ck_coupons_percentage_value: CHECK ((((type)::text <> 'PERCENTAGE'::text) OR (value <= (100)::numeric)))
ck_coupons_used_count_valid: CHECK (((used_count >= 0) AND ((max_uses IS NULL) OR (used_count <= max_uses))))
ck_coupons_valid_period: CHECK ((starts_at < expires_at))
coupons_pkey: PRIMARY KEY (id)
coupons_type_check: CHECK (((type)::text = ANY ((ARRAY['PERCENTAGE'::character varying, 'FIXED_AMOUNT'::character varying])::text[])))
coupons_value_check: CHECK ((value > (0)::numeric))
uk_coupons_code: UNIQUE (code)
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE UNIQUE INDEX coupons_pkey ON public.coupons USING btree (id);
CREATE UNIQUE INDEX uk_coupons_code ON public.coupons USING btree (code);
CREATE UNIQUE INDEX uk_coupons_code_ci ON public.coupons USING btree (upper((code)::text));
```

### email_verification_tokens

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `user_id` | `uuid` | Có | — |
| `token_hash` | `character varying(64)` | Có | — |
| `is_used` | `boolean` | Có | `false` |
| `expires_at` | `timestamp with time zone` | Có | — |
| `created_at` | `timestamp with time zone` | Có | `now()` |

Constraint thực tế:

```sql
email_verification_tokens_pkey: PRIMARY KEY (id)
email_verification_tokens_user_id_fkey: FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
uk_email_verification_hash: UNIQUE (token_hash)
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE UNIQUE INDEX email_verification_tokens_pkey ON public.email_verification_tokens USING btree (id);
CREATE INDEX idx_email_verification_expires_at ON public.email_verification_tokens USING btree (expires_at);
CREATE INDEX idx_email_verification_user_id ON public.email_verification_tokens USING btree (user_id);
CREATE UNIQUE INDEX uk_email_verification_hash ON public.email_verification_tokens USING btree (token_hash);
```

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

Constraint thực tế:

```sql
chk_reserved_lte_quantity: CHECK ((reserved_quantity <= quantity))
inventory_pkey: PRIMARY KEY (id)
inventory_quantity_check: CHECK ((quantity >= 0))
inventory_reserved_quantity_check: CHECK ((reserved_quantity >= 0))
inventory_variant_id_fkey: FOREIGN KEY (variant_id) REFERENCES product_variants(id) ON DELETE CASCADE
uk_inventory_variant: UNIQUE (variant_id)
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE UNIQUE INDEX inventory_pkey ON public.inventory USING btree (id);
CREATE UNIQUE INDEX uk_inventory_variant ON public.inventory USING btree (variant_id);
```

### inventory_return_receipts

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `return_id` | `uuid` | Có | — |
| `items_fingerprint` | `character varying(64)` | Có | — |
| `created_at` | `timestamp with time zone` | Có | `now()` |

Constraint thực tế:

```sql
inventory_return_receipts_pkey: PRIMARY KEY (return_id)
inventory_return_receipts_return_id_fkey: FOREIGN KEY (return_id) REFERENCES order_returns(id)
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE UNIQUE INDEX inventory_return_receipts_pkey ON public.inventory_return_receipts USING btree (return_id);
```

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

Constraint thực tế:

```sql
notifications_pkey: PRIMARY KEY (id)
notifications_type_check: CHECK (((type)::text = ANY ((ARRAY['ORDER_STATUS'::character varying, 'PROMOTION'::character varying, 'SYSTEM'::character varying])::text[])))
notifications_user_id_fkey: FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE INDEX idx_notifications_user_id ON public.notifications USING btree (user_id);
CREATE INDEX idx_notifications_user_unread ON public.notifications USING btree (user_id, is_read) WHERE (is_read = false);
CREATE UNIQUE INDEX notifications_pkey ON public.notifications USING btree (id);
```

### order_daily_counters

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `order_date` | `date` | Có | — |
| `last_value` | `integer` | Có | — |

Constraint thực tế:

```sql
order_daily_counters_last_value_check: CHECK (((last_value >= 1) AND (last_value <= 99999)))
order_daily_counters_pkey: PRIMARY KEY (order_date)
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE UNIQUE INDEX order_daily_counters_pkey ON public.order_daily_counters USING btree (order_date);
```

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
| `category_id_snapshot` | `uuid` | Không | — |
| `category_name_snapshot` | `character varying(150)` | Không | — |
| `net_amount_snapshot` | `numeric(12,2)` | Không | — |

Constraint thực tế:

```sql
order_items_net_amount_snapshot_check: CHECK ((net_amount_snapshot >= (0)::numeric))
order_items_order_id_fkey: FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE
order_items_pkey: PRIMARY KEY (id)
order_items_product_id_fkey: FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE SET NULL
order_items_quantity_check: CHECK ((quantity > 0))
order_items_variant_id_fkey: FOREIGN KEY (variant_id) REFERENCES product_variants(id) ON DELETE SET NULL
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE INDEX idx_order_items_order_id ON public.order_items USING btree (order_id);
CREATE INDEX idx_order_items_product_id ON public.order_items USING btree (product_id);
CREATE UNIQUE INDEX order_items_pkey ON public.order_items USING btree (id);
```

### order_returns

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `order_id` | `uuid` | Có | — |
| `user_id` | `uuid` | Có | — |
| `status` | `character varying(20)` | Có | — |
| `reason` | `character varying(1000)` | Có | — |
| `admin_note` | `character varying(1000)` | Không | — |
| `requested_at` | `timestamp with time zone` | Có | — |
| `decided_at` | `timestamp with time zone` | Không | — |
| `decided_by` | `uuid` | Không | — |
| `version` | `bigint` | Có | `0` |
| `created_at` | `timestamp with time zone` | Có | `now()` |
| `updated_at` | `timestamp with time zone` | Có | `now()` |

Constraint thực tế:

```sql
ck_return_decision: CHECK (((((status)::text = 'REQUESTED'::text) AND (decided_at IS NULL) AND (decided_by IS NULL)) OR (((status)::text = ANY ((ARRAY['APPROVED'::character varying, 'REJECTED'::character varying])::text[])) AND (decided_at IS NOT NULL) AND (decided_by IS NOT NULL))))
ck_return_reason: CHECK ((length(TRIM(BOTH FROM reason)) > 0))
ck_return_rejection: CHECK ((((status)::text <> 'REJECTED'::text) OR ((admin_note IS NOT NULL) AND (length(TRIM(BOTH FROM admin_note)) > 0))))
order_returns_decided_by_fkey: FOREIGN KEY (decided_by) REFERENCES users(id)
order_returns_order_id_fkey: FOREIGN KEY (order_id) REFERENCES orders(id)
order_returns_order_id_key: UNIQUE (order_id)
order_returns_pkey: PRIMARY KEY (id)
order_returns_status_check: CHECK (((status)::text = ANY ((ARRAY['REQUESTED'::character varying, 'APPROVED'::character varying, 'REJECTED'::character varying])::text[])))
order_returns_user_id_fkey: FOREIGN KEY (user_id) REFERENCES users(id)
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE INDEX idx_order_returns_status_requested ON public.order_returns USING btree (status, requested_at DESC, id);
CREATE INDEX idx_returns_reporting ON public.order_returns USING btree (decided_at, order_id) WHERE ((status)::text = 'APPROVED'::text);
CREATE UNIQUE INDEX order_returns_order_id_key ON public.order_returns USING btree (order_id);
CREATE UNIQUE INDEX order_returns_pkey ON public.order_returns USING btree (id);
```

### order_status_history

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `order_id` | `uuid` | Có | — |
| `status` | `character varying(30)` | Có | — |
| `note` | `text` | Không | — |
| `changed_by` | `uuid` | Không | — |
| `created_at` | `timestamp with time zone` | Có | `now()` |

Constraint thực tế:

```sql
order_status_history_changed_by_fkey: FOREIGN KEY (changed_by) REFERENCES users(id) ON DELETE SET NULL
order_status_history_order_id_fkey: FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE
order_status_history_pkey: PRIMARY KEY (id)
order_status_history_status_check: CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'CONFIRMED'::character varying, 'PROCESSING'::character varying, 'SHIPPED'::character varying, 'DELIVERED'::character varying, 'COMPLETED'::character varying, 'CANCELLED'::character varying, 'RETURNED'::character varying])::text[])))
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE INDEX idx_order_history_reporting ON public.order_status_history USING btree (order_id, status, created_at);
CREATE INDEX idx_status_history_order ON public.order_status_history USING btree (order_id);
CREATE UNIQUE INDEX order_status_history_pkey ON public.order_status_history USING btree (id);
```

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
| `paid_at` | `timestamp with time zone` | Không | — |

Constraint thực tế:

```sql
orders_payment_method_check: CHECK (((payment_method)::text = ANY ((ARRAY['COD'::character varying, 'ZALOPAY'::character varying])::text[])))
orders_payment_status_check: CHECK (((payment_status)::text = ANY ((ARRAY['PENDING'::character varying, 'PAID'::character varying, 'FAILED'::character varying, 'REFUNDED'::character varying])::text[])))
orders_pkey: PRIMARY KEY (id)
orders_shipping_method_check: CHECK (((shipping_method)::text = ANY ((ARRAY['STANDARD'::character varying, 'EXPRESS'::character varying])::text[])))
orders_status_check: CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'CONFIRMED'::character varying, 'PROCESSING'::character varying, 'SHIPPED'::character varying, 'DELIVERED'::character varying, 'COMPLETED'::character varying, 'CANCELLED'::character varying, 'RETURNED'::character varying])::text[])))
orders_user_id_fkey: FOREIGN KEY (user_id) REFERENCES users(id)
uk_orders_number: UNIQUE (order_number)
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE INDEX idx_orders_cod_pending ON public.orders USING btree (ordered_at, id) WHERE (((payment_method)::text = 'COD'::text) AND ((status)::text = 'PENDING'::text));
CREATE INDEX idx_orders_status ON public.orders USING btree (status);
CREATE INDEX idx_orders_status_date ON public.orders USING btree (status, ordered_at DESC);
CREATE INDEX idx_orders_user_id ON public.orders USING btree (user_id);
CREATE INDEX idx_orders_user_ordered_at ON public.orders USING btree (user_id, ordered_at DESC);
CREATE INDEX idx_orders_user_status ON public.orders USING btree (user_id, status);
CREATE UNIQUE INDEX orders_pkey ON public.orders USING btree (id);
CREATE UNIQUE INDEX uk_orders_number ON public.orders USING btree (order_number);
```

### password_reset_tokens

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `user_id` | `uuid` | Có | — |
| `token_hash` | `character varying(255)` | Có | — |
| `is_used` | `boolean` | Có | `false` |
| `expires_at` | `timestamp with time zone` | Có | — |
| `created_at` | `timestamp with time zone` | Có | `now()` |

Constraint thực tế:

```sql
password_reset_tokens_pkey: PRIMARY KEY (id)
password_reset_tokens_user_id_fkey: FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
uk_password_reset_hash: UNIQUE (token_hash)
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE INDEX idx_pw_reset_expires_at ON public.password_reset_tokens USING btree (expires_at);
CREATE INDEX idx_pw_reset_user_id ON public.password_reset_tokens USING btree (user_id);
CREATE UNIQUE INDEX password_reset_tokens_pkey ON public.password_reset_tokens USING btree (id);
CREATE UNIQUE INDEX uk_password_reset_hash ON public.password_reset_tokens USING btree (token_hash);
```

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

Constraint thực tế:

```sql
ck_payment_amount_positive: CHECK ((amount > (0)::numeric))
ck_payment_method_zalopay: CHECK (((method)::text = 'ZALOPAY'::text))
payment_transactions_order_id_fkey: FOREIGN KEY (order_id) REFERENCES orders(id)
payment_transactions_pkey: PRIMARY KEY (id)
payment_transactions_status_check: CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'SUCCESS'::character varying, 'FAILED'::character varying])::text[])))
uk_payment_app_trans_id: UNIQUE (app_trans_id)
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE INDEX idx_payment_order_id ON public.payment_transactions USING btree (order_id);
CREATE INDEX idx_payment_pending_created ON public.payment_transactions USING btree (created_at) WHERE ((status)::text = 'PENDING'::text);
CREATE INDEX idx_payment_status ON public.payment_transactions USING btree (status);
CREATE UNIQUE INDEX payment_transactions_pkey ON public.payment_transactions USING btree (id);
CREATE UNIQUE INDEX uk_payment_app_trans_id ON public.payment_transactions USING btree (app_trans_id);
CREATE UNIQUE INDEX uk_payment_order ON public.payment_transactions USING btree (order_id);
CREATE UNIQUE INDEX uk_payment_zp_trans_id ON public.payment_transactions USING btree (zp_trans_id) WHERE (zp_trans_id IS NOT NULL);
```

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

Constraint thực tế:

```sql
product_images_pkey: PRIMARY KEY (id)
product_images_product_id_fkey: FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE INDEX idx_images_product_id ON public.product_images USING btree (product_id);
CREATE UNIQUE INDEX product_images_pkey ON public.product_images USING btree (id);
CREATE UNIQUE INDEX uk_product_images_cloudinary_public_id ON public.product_images USING btree (cloudinary_public_id) WHERE (cloudinary_public_id IS NOT NULL);
```

### product_tags

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `product_id` | `uuid` | Có | — |
| `tag_id` | `uuid` | Có | — |

Constraint thực tế:

```sql
product_tags_pkey: PRIMARY KEY (product_id, tag_id)
product_tags_product_id_fkey: FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE
product_tags_tag_id_fkey: FOREIGN KEY (tag_id) REFERENCES tags(id) ON DELETE CASCADE
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE UNIQUE INDEX product_tags_pkey ON public.product_tags USING btree (product_id, tag_id);
```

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

Constraint thực tế:

```sql
product_variants_original_price_check: CHECK ((original_price >= (0)::numeric))
product_variants_pkey: PRIMARY KEY (id)
product_variants_price_check: CHECK ((price >= (0)::numeric))
product_variants_product_id_fkey: FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE
uk_variants_sku: UNIQUE (sku)
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE INDEX idx_variants_product_id ON public.product_variants USING btree (product_id);
CREATE UNIQUE INDEX product_variants_pkey ON public.product_variants USING btree (id);
CREATE UNIQUE INDEX uk_variants_sku ON public.product_variants USING btree (sku);
```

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

Constraint thực tế:

```sql
products_avg_rating_check: CHECK (((avg_rating >= (0)::numeric) AND (avg_rating <= (5)::numeric)))
products_base_price_check: CHECK ((base_price >= (0)::numeric))
products_brand_id_fkey: FOREIGN KEY (brand_id) REFERENCES brands(id)
products_category_id_fkey: FOREIGN KEY (category_id) REFERENCES categories(id)
products_gender_check: CHECK (((gender)::text = ANY ((ARRAY['MALE'::character varying, 'FEMALE'::character varying, 'UNISEX'::character varying])::text[])))
products_pkey: PRIMARY KEY (id)
products_status_check: CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'INACTIVE'::character varying, 'DRAFT'::character varying, 'DISCONTINUED'::character varying])::text[])))
uk_products_slug: UNIQUE (slug)
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE INDEX idx_products_brand ON public.products USING btree (brand_id);
CREATE INDEX idx_products_category ON public.products USING btree (category_id);
CREATE INDEX idx_products_newest ON public.products USING btree (created_at DESC) WHERE ((status)::text = 'ACTIVE'::text);
CREATE INDEX idx_products_recommendation ON public.products USING btree (status, gender, style, base_price) WHERE ((status)::text = 'ACTIVE'::text);
CREATE INDEX idx_products_search ON public.products USING gin (to_tsvector('simple'::regconfig, (((name)::text || ' '::text) || COALESCE(description, ''::text))));
CREATE INDEX idx_products_status_brand ON public.products USING btree (status, brand_id);
CREATE INDEX idx_products_status_category ON public.products USING btree (status, category_id);
CREATE INDEX idx_products_status_gender ON public.products USING btree (status, gender);
CREATE INDEX idx_products_status_price ON public.products USING btree (status, base_price);
CREATE INDEX idx_products_top_rated ON public.products USING btree (avg_rating DESC) WHERE (((status)::text = 'ACTIVE'::text) AND (review_count > 0));
CREATE INDEX idx_products_trending ON public.products USING btree (total_sold DESC) WHERE ((status)::text = 'ACTIVE'::text);
CREATE UNIQUE INDEX products_pkey ON public.products USING btree (id);
CREATE UNIQUE INDEX uk_products_slug ON public.products USING btree (slug);
```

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

Constraint thực tế:

```sql
recommendation_logs_clicked_product_id_fkey: FOREIGN KEY (clicked_product_id) REFERENCES products(id) ON DELETE SET NULL
recommendation_logs_pkey: PRIMARY KEY (id)
recommendation_logs_type_check: CHECK (((type)::text = ANY ((ARRAY['IMPRESSION'::character varying, 'CLICK'::character varying])::text[])))
recommendation_logs_user_id_fkey: FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE INDEX idx_rec_logs_user_type ON public.recommendation_logs USING btree (user_id, type, created_at);
CREATE UNIQUE INDEX recommendation_logs_pkey ON public.recommendation_logs USING btree (id);
```

### recommendation_telemetry

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `response_id` | `uuid` | Có | — |
| `render_id` | `uuid` | Có | — |
| `user_id` | `uuid` | Có | — |
| `product_id` | `uuid` | Có | — |
| `placement` | `character varying(8)` | Có | — |
| `pool_source` | `character varying(24)` | Có | — |
| `fallback_reason` | `character varying(64)` | Không | — |
| `item_origin` | `character varying(24)` | Có | — |
| `position` | `integer` | Có | — |
| `event_type` | `character varying(10)` | Có | — |
| `is_implicit` | `boolean` | Có | `false` |
| `impression_id` | `uuid` | Không | — |
| `provenance` | `character varying(16)` | Có | — |
| `occurred_at` | `timestamp with time zone` | Có | — |
| `created_at` | `timestamp with time zone` | Có | `now()` |

Constraint thực tế:

```sql
recommendation_telemetry_check: CHECK (((((event_type)::text = 'IMPRESSION'::text) AND (impression_id IS NULL)) OR (((event_type)::text = 'CLICK'::text) AND (impression_id IS NOT NULL))))
recommendation_telemetry_event_type_check: CHECK (((event_type)::text = ANY ((ARRAY['IMPRESSION'::character varying, 'CLICK'::character varying])::text[])))
recommendation_telemetry_id_user_id_render_id_product_id_key: UNIQUE (id, user_id, render_id, product_id)
recommendation_telemetry_impression_id_key: UNIQUE (impression_id)
recommendation_telemetry_impression_id_user_id_render_id_p_fkey: FOREIGN KEY (impression_id, user_id, render_id, product_id) REFERENCES recommendation_telemetry(id, user_id, render_id, product_id)
recommendation_telemetry_item_origin_check: CHECK (((item_origin)::text = ANY ((ARRAY['POOL'::character varying, 'CONTEXT_AUGMENTATION'::character varying])::text[])))
recommendation_telemetry_pkey: PRIMARY KEY (id)
recommendation_telemetry_placement_check: CHECK (((placement)::text = ANY ((ARRAY['HOME'::character varying, 'PDP'::character varying])::text[])))
recommendation_telemetry_pool_source_check: CHECK (((pool_source)::text = ANY ((ARRAY['PERSONALIZED'::character varying, 'TRENDING'::character varying, 'CATALOG_FALLBACK'::character varying])::text[])))
recommendation_telemetry_position_check: CHECK ((("position" >= 1) AND ("position" <= 20)))
recommendation_telemetry_provenance_check: CHECK (((provenance)::text = ANY ((ARRAY['LIVE'::character varying, 'TEST'::character varying])::text[])))
recommendation_telemetry_user_id_fkey: FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
recommendation_telemetry_user_id_render_id_product_id_event_key: UNIQUE (user_id, render_id, product_id, event_type)
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE INDEX idx_telemetry_product_reporting ON public.recommendation_telemetry USING btree (product_id, occurred_at) WHERE ((event_type)::text = 'IMPRESSION'::text);
CREATE INDEX idx_telemetry_reporting ON public.recommendation_telemetry USING btree (provenance, event_type, occurred_at, placement, pool_source);
CREATE UNIQUE INDEX recommendation_telemetry_id_user_id_render_id_product_id_key ON public.recommendation_telemetry USING btree (id, user_id, render_id, product_id);
CREATE UNIQUE INDEX recommendation_telemetry_impression_id_key ON public.recommendation_telemetry USING btree (impression_id);
CREATE UNIQUE INDEX recommendation_telemetry_pkey ON public.recommendation_telemetry USING btree (id);
CREATE UNIQUE INDEX recommendation_telemetry_user_id_render_id_product_id_event_key ON public.recommendation_telemetry USING btree (user_id, render_id, product_id, event_type);
```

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

Constraint thực tế:

```sql
refresh_tokens_pkey: PRIMARY KEY (id)
refresh_tokens_user_id_fkey: FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
uk_refresh_tokens_hash: UNIQUE (token_hash)
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE INDEX idx_refresh_tokens_expires_at ON public.refresh_tokens USING btree (expires_at);
CREATE INDEX idx_refresh_tokens_user_id ON public.refresh_tokens USING btree (user_id);
CREATE UNIQUE INDEX refresh_tokens_pkey ON public.refresh_tokens USING btree (id);
CREATE UNIQUE INDEX uk_refresh_tokens_hash ON public.refresh_tokens USING btree (token_hash);
```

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

Constraint thực tế:

```sql
reviews_order_item_id_fkey: FOREIGN KEY (order_item_id) REFERENCES order_items(id) ON DELETE SET NULL
reviews_pkey: PRIMARY KEY (id)
reviews_product_id_fkey: FOREIGN KEY (product_id) REFERENCES products(id)
reviews_rating_check: CHECK (((rating >= 1) AND (rating <= 5)))
reviews_status_check: CHECK (((status)::text = ANY ((ARRAY['PENDING'::character varying, 'APPROVED'::character varying, 'REJECTED'::character varying])::text[])))
reviews_user_id_fkey: FOREIGN KEY (user_id) REFERENCES users(id)
uk_reviews_order_item: UNIQUE (order_item_id)
uk_reviews_user_product: UNIQUE (user_id, product_id)
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE INDEX idx_reviews_product_id ON public.reviews USING btree (product_id);
CREATE INDEX idx_reviews_product_status ON public.reviews USING btree (product_id, status);
CREATE UNIQUE INDEX reviews_pkey ON public.reviews USING btree (id);
CREATE UNIQUE INDEX uk_reviews_order_item ON public.reviews USING btree (order_item_id);
CREATE UNIQUE INDEX uk_reviews_user_product ON public.reviews USING btree (user_id, product_id);
```

### roles

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `name` | `character varying(50)` | Có | — |

Constraint thực tế:

```sql
roles_pkey: PRIMARY KEY (id)
uk_roles_name: UNIQUE (name)
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE UNIQUE INDEX roles_pkey ON public.roles USING btree (id);
CREATE UNIQUE INDEX uk_roles_name ON public.roles USING btree (name);
```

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

Constraint thực tế:

```sql
security_audit_logs_pkey: PRIMARY KEY (id)
security_audit_logs_user_id_fkey: FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE INDEX idx_audit_created_at ON public.security_audit_logs USING btree (created_at);
CREATE INDEX idx_audit_event_type ON public.security_audit_logs USING btree (event_type);
CREATE INDEX idx_audit_user_id ON public.security_audit_logs USING btree (user_id);
CREATE UNIQUE INDEX security_audit_logs_pkey ON public.security_audit_logs USING btree (id);
```

### tags

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `name` | `character varying(50)` | Có | — |
| `slug` | `character varying(60)` | Có | — |

Constraint thực tế:

```sql
tags_pkey: PRIMARY KEY (id)
uk_tags_name: UNIQUE (name)
uk_tags_slug: UNIQUE (slug)
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE UNIQUE INDEX tags_pkey ON public.tags USING btree (id);
CREATE UNIQUE INDEX uk_tags_name ON public.tags USING btree (name);
CREATE UNIQUE INDEX uk_tags_slug ON public.tags USING btree (slug);
```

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

Constraint thực tế:

```sql
chk_event_identity: CHECK (((user_id IS NOT NULL) OR (session_id IS NOT NULL)))
user_events_category_id_fkey: FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE SET NULL
user_events_event_type_check: CHECK (((event_type)::text = ANY ((ARRAY['VIEW_PRODUCT'::character varying, 'ADD_TO_CART'::character varying, 'ADD_TO_WISHLIST'::character varying, 'PURCHASE'::character varying, 'REVIEW'::character varying])::text[])))
user_events_pkey: PRIMARY KEY (id)
user_events_product_id_fkey: FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE SET NULL
user_events_user_id_fkey: FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE INDEX idx_events_product ON public.user_events USING btree (product_id) WHERE (product_id IS NOT NULL);
CREATE INDEX idx_events_session_id ON public.user_events USING btree (session_id) WHERE ((session_id IS NOT NULL) AND (user_id IS NULL));
CREATE INDEX idx_events_user_created ON public.user_events USING btree (user_id, created_at DESC);
CREATE INDEX idx_events_user_type_date ON public.user_events USING btree (user_id, event_type, created_at DESC);
CREATE UNIQUE INDEX uk_user_events_idempotency_key ON public.user_events USING btree (((metadata ->> 'idempotencyKey'::text))) WHERE ((metadata ? 'idempotencyKey'::text) AND (NULLIF((metadata ->> 'idempotencyKey'::text), ''::text) IS NOT NULL));
CREATE UNIQUE INDEX user_events_pkey ON public.user_events USING btree (id);
```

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
| `schema_version` | `integer` | Có | `1` |

Constraint thực tế:

```sql
uk_user_pref_user: UNIQUE (user_id)
user_preference_snapshots_pkey: PRIMARY KEY (id)
user_preference_snapshots_schema_version_check: CHECK ((schema_version = ANY (ARRAY[1, 2])))
user_preference_snapshots_user_id_fkey: FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE UNIQUE INDEX uk_user_pref_user ON public.user_preference_snapshots USING btree (user_id);
CREATE UNIQUE INDEX user_preference_snapshots_pkey ON public.user_preference_snapshots USING btree (id);
```

### user_roles

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `user_id` | `uuid` | Có | — |
| `role_id` | `uuid` | Có | — |

Constraint thực tế:

```sql
user_roles_pkey: PRIMARY KEY (user_id, role_id)
user_roles_role_id_fkey: FOREIGN KEY (role_id) REFERENCES roles(id) ON DELETE CASCADE
user_roles_user_id_fkey: FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE UNIQUE INDEX user_roles_pkey ON public.user_roles USING btree (user_id, role_id);
```

### user_status_history

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `user_id` | `uuid` | Có | — |
| `admin_id` | `uuid` | Không | — |
| `previous_status` | `character varying(20)` | Có | — |
| `status` | `character varying(20)` | Có | — |
| `reason` | `character varying(1000)` | Có | — |
| `security_version` | `bigint` | Có | — |
| `created_at` | `timestamp with time zone` | Có | `now()` |

Constraint thực tế:

```sql
user_status_history_admin_id_fkey: FOREIGN KEY (admin_id) REFERENCES users(id) ON DELETE SET NULL
user_status_history_pkey: PRIMARY KEY (id)
user_status_history_reason_check: CHECK ((length(TRIM(BOTH FROM reason)) > 0))
user_status_history_user_id_fkey: FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE INDEX idx_user_status_history_user_time ON public.user_status_history USING btree (user_id, created_at DESC);
CREATE UNIQUE INDEX user_status_history_pkey ON public.user_status_history USING btree (id);
```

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
| `security_version` | `bigint` | Có | `0` |
| `status_before_ban` | `character varying(20)` | Không | — |

Constraint thực tế:

```sql
uk_users_email: UNIQUE (email)
uk_users_username: UNIQUE (username)
users_pkey: PRIMARY KEY (id)
users_security_version_check: CHECK ((security_version >= 0))
users_status_before_ban_check: CHECK (((status_before_ban)::text = ANY ((ARRAY['ACTIVE'::character varying, 'INACTIVE'::character varying])::text[])))
users_status_check: CHECK (((status)::text = ANY ((ARRAY['ACTIVE'::character varying, 'INACTIVE'::character varying, 'BANNED'::character varying])::text[])))
```

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE INDEX idx_users_status ON public.users USING btree (status);
CREATE INDEX idx_users_unverified_created_at ON public.users USING btree (created_at) WHERE (email_verified_at IS NULL);
CREATE UNIQUE INDEX uk_users_email ON public.users USING btree (email);
CREATE UNIQUE INDEX uk_users_username ON public.users USING btree (username);
CREATE UNIQUE INDEX users_pkey ON public.users USING btree (id);
```

### wishlist_items

| Cột | Kiểu PostgreSQL | NOT NULL | Default |
|---|---|---|---|
| `id` | `uuid` | Có | `gen_random_uuid()` |
| `user_id` | `uuid` | Có | — |
| `product_id` | `uuid` | Có | — |
| `added_at` | `timestamp with time zone` | Có | `now()` |

Constraint thực tế:

```sql
uk_wishlist_user_product: UNIQUE (user_id, product_id)
wishlist_items_pkey: PRIMARY KEY (id)
wishlist_items_product_id_fkey: FOREIGN KEY (product_id) REFERENCES products(id) ON DELETE CASCADE
wishlist_items_user_id_fkey: FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
```

## Sáu read projection (view)

Không phải bảng ghi nghiệp vụ; definition lấy nguyên từ pg_views metadata.

Index thực tế (bao gồm UNIQUE index ngoài constraint):

```sql
CREATE UNIQUE INDEX uk_wishlist_user_product ON public.wishlist_items USING btree (user_id, product_id);
CREATE UNIQUE INDEX wishlist_items_pkey ON public.wishlist_items USING btree (id);
```

### catalog_active_skus

```sql
SELECT v.id AS variant_id
   FROM (product_variants v
     JOIN products p ON ((p.id = v.product_id)))
  WHERE (((p.status)::text = 'ACTIVE'::text) AND (v.is_active = true));
```

### order_reporting_events

```sql
SELECT order_reporting_facts.id AS order_id,
    order_reporting_facts.user_id,
    order_reporting_facts.payment_method,
    order_reporting_facts.recognized_at AS event_at,
    'SALE'::text AS kind,
    order_reporting_facts.merchandise_amount AS amount
   FROM order_reporting_facts
  WHERE (order_reporting_facts.recognized_at IS NOT NULL)
UNION ALL
 SELECT f.id AS order_id,
    f.user_id,
    f.payment_method,
    r.decided_at AS event_at,
    'RETURN'::text AS kind,
    f.merchandise_amount AS amount
   FROM (order_reporting_facts f
     JOIN order_returns r ON ((r.order_id = f.id)))
  WHERE ((r.status)::text = 'APPROVED'::text);
```

### order_reporting_facts

```sql
WITH history AS (
         SELECT order_status_history.order_id,
            min(order_status_history.created_at) FILTER (WHERE ((order_status_history.status)::text = 'DELIVERED'::text)) AS delivered_at,
            min(order_status_history.created_at) FILTER (WHERE (order_status_history.note = 'ZaloPay payment confirmed'::text)) AS confirmed_paid_at,
            min(order_status_history.created_at) FILTER (WHERE ((order_status_history.status)::text = 'CANCELLED'::text)) AS cancelled_at
           FROM order_status_history
          GROUP BY order_status_history.order_id
        ), facts AS (
         SELECT o.id,
            o.order_number,
            o.user_id,
            o.shipping_name,
            o.shipping_phone,
            o.shipping_province,
            o.shipping_district,
            o.shipping_ward,
            o.shipping_street,
            o.shipping_method,
            o.subtotal,
            o.shipping_fee,
            o.discount_amount,
            o.total_amount,
            o.payment_method,
            o.payment_status,
            o.status,
            o.coupon_code,
            o.notes,
            o.ordered_at,
            o.updated_at,
            o.paid_at,
            h.delivered_at,
            h.cancelled_at,
            COALESCE(o.paid_at, h.confirmed_paid_at,
                CASE
                    WHEN (((o.payment_method)::text = 'COD'::text) AND ((o.payment_status)::text = ANY ((ARRAY['PAID'::character varying, 'REFUNDED'::character varying])::text[]))) THEN h.delivered_at
                    ELSE NULL::timestamp with time zone
                END) AS paid_evidence_at
           FROM (orders o
             LEFT JOIN history h ON ((h.order_id = o.id)))
        )
 SELECT id,
    order_number,
    user_id,
    shipping_name,
    shipping_phone,
    shipping_province,
    shipping_district,
    shipping_ward,
    shipping_street,
    shipping_method,
    subtotal,
    shipping_fee,
    discount_amount,
    total_amount,
    payment_method,
    payment_status,
    status,
    coupon_code,
    notes,
    ordered_at,
    updated_at,
    paid_at,
    delivered_at,
    cancelled_at,
    paid_evidence_at,
        CASE
            WHEN ((delivered_at IS NOT NULL) AND (paid_evidence_at IS NOT NULL) AND ((payment_status)::text = ANY ((ARRAY['PAID'::character varying, 'REFUNDED'::character varying])::text[]))) THEN GREATEST(delivered_at, paid_evidence_at)
            ELSE NULL::timestamp with time zone
        END AS recognized_at,
    (subtotal - discount_amount) AS merchandise_amount
   FROM facts;
```

### order_reporting_line_events

```sql
SELECT e.order_id,
    e.user_id,
    e.payment_method,
    e.event_at,
    e.kind,
    e.amount,
    l.item_id,
    l.product_id,
    COALESCE(l.product_name, 'Không xác định'::character varying) AS product_name,
    l.image_url,
    l.category_id,
    COALESCE(l.category_name, 'Không xác định'::character varying) AS category_name,
    COALESCE(l.historical_approximation, true) AS historical_approximation,
    COALESCE(l.quantity, 0) AS quantity,
    COALESCE(l.net_amount, e.amount) AS line_amount
   FROM (order_reporting_events e
     LEFT JOIN order_reporting_lines l ON ((l.order_id = e.order_id)));
```

### order_reporting_lines

```sql
WITH weights AS (
         SELECT i.id,
            i.order_id,
            i.variant_id,
            i.product_name_snapshot,
            i.variant_sku_snapshot,
            i.variant_size_snapshot,
            i.variant_color_snapshot,
            i.variant_image_snapshot,
            i.unit_price_snapshot,
            i.quantity,
            i.subtotal,
            i.product_id,
            i.category_id_snapshot,
            i.category_name_snapshot,
            i.net_amount_snapshot,
            sum(i.subtotal) OVER (PARTITION BY i.order_id) AS line_total,
            sum(i.net_amount_snapshot) OVER (PARTITION BY i.order_id) AS saved_net_total,
            bool_and((i.net_amount_snapshot IS NOT NULL)) OVER (PARTITION BY i.order_id) AS all_saved,
            row_number() OVER (PARTITION BY i.order_id ORDER BY i.id) AS "position"
           FROM order_items i
        ), shares AS (
         SELECT w.id,
            w.order_id,
            w.variant_id,
            w.product_name_snapshot,
            w.variant_sku_snapshot,
            w.variant_size_snapshot,
            w.variant_color_snapshot,
            w.variant_image_snapshot,
            w.unit_price_snapshot,
            w.quantity,
            w.subtotal,
            w.product_id,
            w.category_id_snapshot,
            w.category_name_snapshot,
            w.net_amount_snapshot,
            w.line_total,
            w.saved_net_total,
            w.all_saved,
            w."position",
            f.merchandise_amount,
                CASE
                    WHEN (w.line_total > (0)::numeric) THEN trunc(((f.merchandise_amount * w.subtotal) / w.line_total), 2)
                    ELSE (0)::numeric
                END AS share
           FROM (weights w
             JOIN order_reporting_facts f ON ((f.id = w.order_id)))
        ), ranked AS (
         SELECT shares.id,
            shares.order_id,
            shares.variant_id,
            shares.product_name_snapshot,
            shares.variant_sku_snapshot,
            shares.variant_size_snapshot,
            shares.variant_color_snapshot,
            shares.variant_image_snapshot,
            shares.unit_price_snapshot,
            shares.quantity,
            shares.subtotal,
            shares.product_id,
            shares.category_id_snapshot,
            shares.category_name_snapshot,
            shares.net_amount_snapshot,
            shares.line_total,
            shares.saved_net_total,
            shares.all_saved,
            shares."position",
            shares.merchandise_amount,
            shares.share,
            sum(shares.share) OVER (PARTITION BY shares.order_id) AS shares_total,
            row_number() OVER (PARTITION BY shares.order_id ORDER BY
                CASE
                    WHEN ((shares.merchandise_amount * shares.subtotal) > (shares.share * shares.line_total)) THEN 0
                    ELSE 1
                END, shares.id) AS residual_position
           FROM shares
        ), allocated AS (
         SELECT ranked.id,
            ranked.order_id,
            ranked.variant_id,
            ranked.product_name_snapshot,
            ranked.variant_sku_snapshot,
            ranked.variant_size_snapshot,
            ranked.variant_color_snapshot,
            ranked.variant_image_snapshot,
            ranked.unit_price_snapshot,
            ranked.quantity,
            ranked.subtotal,
            ranked.product_id,
            ranked.category_id_snapshot,
            ranked.category_name_snapshot,
            ranked.net_amount_snapshot,
            ranked.line_total,
            ranked.saved_net_total,
            ranked.all_saved,
            ranked."position",
            ranked.merchandise_amount,
            ranked.share,
            ranked.shares_total,
            ranked.residual_position,
                CASE
                    WHEN (ranked.all_saved AND (ranked.saved_net_total = ranked.merchandise_amount)) THEN ranked.net_amount_snapshot
                    WHEN (ranked.line_total = (0)::numeric) THEN
                    CASE
                        WHEN (ranked."position" = 1) THEN ranked.merchandise_amount
                        ELSE (0)::numeric
                    END
                    ELSE (ranked.share +
                    CASE
                        WHEN (((ranked.merchandise_amount * ranked.subtotal) > (ranked.share * ranked.line_total)) AND ((ranked.residual_position)::numeric <= round(((ranked.merchandise_amount - ranked.shares_total) * (100)::numeric)))) THEN 0.01
                        ELSE (0)::numeric
                    END)
                END AS net_amount
           FROM ranked
        )
 SELECT order_id,
    id AS item_id,
    product_id,
    product_name_snapshot AS product_name,
    variant_image_snapshot AS image_url,
    category_id_snapshot AS category_id,
    COALESCE(category_name_snapshot, 'Không xác định'::character varying) AS category_name,
    ((category_id_snapshot IS NULL) OR (NOT all_saved) OR (saved_net_total <> merchandise_amount) OR (line_total <> (merchandise_amount + ( SELECT orders.discount_amount
           FROM orders
          WHERE (orders.id = allocated.order_id))))) AS historical_approximation,
    quantity,
    net_amount
   FROM allocated;
```

### recommendation_eligible_customers

```sql
SELECT id
   FROM users u
  WHERE (((status)::text = 'ACTIVE'::text) AND (email_verified_at IS NOT NULL) AND (EXISTS ( SELECT 1
           FROM (user_roles ur
             JOIN roles r ON ((r.id = ur.role_id)))
          WHERE ((ur.user_id = u.id) AND ((r.name)::text = 'ROLE_CUSTOMER'::text)))) AND (NOT (EXISTS ( SELECT 1
           FROM (user_roles ur
             JOIN roles r ON ((r.id = ur.role_id)))
          WHERE ((ur.user_id = u.id) AND ((r.name)::text = 'ROLE_ADMIN'::text))))));
```

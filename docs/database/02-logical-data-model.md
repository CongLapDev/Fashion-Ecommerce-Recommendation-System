# 02 — Logical Data Model (ERD)

> **Tham chiếu:** [`detailed_design.md §2-3`](../detailed_design.md) · [`01-domain-model.md`](01-domain-model.md)  
> **Diagram file:** [`docs/diagrams/architecture/04-erd.puml`](../diagrams/architecture/04-erd.puml)  
> **Ngay:** 2026-08-26 · **Version:** 1.3

---

## Mo ta tong quan

ERD bieu dien **28 bang** trong he thong fashion e-commerce, nhom theo 7 domain nghiep vu. Toan bo entity va thuoc tinh duoc doi chieu truc tiep voi SQL schema trong `detailed_design.md §3` — khong them entity moi. Cac bang lien quan den **Recommendation & Behavior** duoc tach nhom rieng va danh dau `(*)` vi day la diem nhan ky thuat cua do an.

He thong su dung UUID lam PK tren tat ca bang, `TIMESTAMPTZ` cho moi truong thoi gian. Quan he n:n deu co bang junction rieng (`user_roles`, `product_tags`). Address snapshot trong `orders` dam bao tinh bat bien lich su don hang.

---

## ERD Diagram

> **Render file nay:** Mo `04-erd.puml` bang PlantUML plugin (VS Code / IntelliJ) hoac paste noi dung vao https://www.plantuml.com/plantuml/uml/
>
> File su dung **class diagram mode** voi cardinality labels — tuong thich voi moi version PlantUML.

**Xem file diagram:** [`04-erd.puml`](../diagrams/architecture/04-erd.puml)

---

## Bang tong hop entity theo domain

| Domain | Bang | FK den domain khac |
|--------|------|--------------------|
| **User & Auth** | users, roles, user_roles, refresh_tokens, password_reset_tokens, addresses, security_audit_logs | — |
| **Catalog** | categories, brands, products, product_variants, product_images, tags, product_tags | — |
| **Inventory** | inventory | Catalog (variant_id) |
| **Cart & Wishlist** | carts, cart_items, wishlist_items | User, Catalog |
| **Order & Payment** | orders, order_items, order_status_history, coupons, payment_transactions | User, Catalog |
| **Review** | reviews | User, Catalog, Order |
| **(*) Rec & Behavior** | user_events, user_preference_snapshots, recommendation_logs | User, Catalog |
| **Notification** | notifications | User |
| **Tong** | **28 bang** | |

---

## Cardinality Summary

| Cap quan he | Cardinality | Ghi chu |
|-------------|-------------|---------|
| User -- Role | n:n | Bang junction `user_roles` |
| Product -- Tag | n:n | Bang junction `product_tags` |
| User -- Cart | 1:1 | UNIQUE constraint `carts.user_id` |
| ProductVariant -- Inventory | 1:1 | UNIQUE constraint `inventory.variant_id` |
| User -- UserPreferenceSnapshot | 1:1 | UNIQUE constraint `user_preference_snapshots.user_id` |
| User -> RefreshToken | 1:n | Nhieu thiet bi |
| User -> Address | 1:n | — |
| User -> Order | 1:n | — |
| Order -> OrderItem | 1:n | — |
| Order -> PaymentTransaction | 1:n | Retry co the tao nhieu transaction |
| Order -> OrderStatusHistory | 1:n | State machine history |
| Product -> ProductVariant | 1:n | — |
| Cart -> CartItem | 1:n | — |
| User -> Review | 1:n | UNIQUE (user_id, product_id) — 1 review/product |
| User -> UserEvent | 1:n | nullable user_id — Guest dung session_id |
| User -> RecommendationLog | 1:n | — |

---

## Ghi chu thiet ke quan trong

| # | Van de | Danh gia |
|---|--------|---------|
| 1 | `order_items.variant_id` la nullable FK | `ON DELETE SET NULL` — giu lich su don khi variant bi xoa |
| 2 | `security_audit_logs.user_id` la nullable | Guest cung sinh login-failed audit log |
| 3 | `user_events` — constraint `user_id IS NOT NULL OR session_id IS NOT NULL` | Dam bao moi event thuoc user hoac guest session |
| 4 | `orders.coupon_code` khong co FK den `coupons` | Snapshot text — coupon co the bi deactivate sau khi dung |
| 5 | `recommendation_logs.clicked_product_id` la nullable | Chi co gia tri khi type = CLICK |
| 6 | Guest Cart chua duoc thiet ke | `carts.user_id NOT NULL` — Guest khong co cart trong DB; can Redis/localStorage neu muon ho tro |

---

*Document version: 1.3 — 2026-08-26*

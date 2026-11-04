# Flyway migrations

**Source 05/11/2026:** liên tục V1–V24. V23 tạo admin notifications đã có ở baseline; V24__cart_recommendation_telemetry.sql mở placement lên VARCHAR(32), thêm ADD_TO_CART/CART/CART_BESTSELLER, BESTSELLER và SALES_RANKING vào CHECK. Không sửa V1–V23. Kiểm thử PostgreSQL nâng V23 có HOME/PDP rows lên V24 giữ dữ liệu; integration test Flyway/JPA validate schema mới. DB dev chỉ SELECT xác nhận V1–V23, không apply V24 trong lượt này. [Bàn giao và lệnh kiểm thử](../../../../../../docs/progress/2026-11-05-cart-recommendation-upgrade.md).

## Snapshot 21/10/2026

Source liên tục V1–V22. Gate 11F so sánh V1–V18 với HEAD và chạy Flyway/JPA validate trên PostgreSQL16 cô lập; không sửa checksum/repair/reset. V21 bổ sung paid/category/net snapshots và reporting views; V22 bổ sung telemetry, schema_version profile và eligible-customer view. Xem [bàn giao migrate](../../../../../../docs/progress/2026-10-21-phase-11f-acceptance.md). Các số database 17/10 bên dưới là snapshot lịch sử, không chứng nhận dev/production đã migrate.

Có18 migration, V1–V18; PostgreSQL hiện có31 bảng nghiệp vụ và flyway_schema_history. Flyway là nguồn schema thực thi; không copy/chạy lại SQL trong tài liệu.

**Bổ sung source 21/10/2026:** V19__create_order_returns.sql tạo order_returns và hai bảng receipt inventory/coupon (UUID). Source có V1–V19; các con số DB phía trên là snapshot cũ. V19 được kiểm thử bằng Flyway trên PostgreSQL Testcontainers, không đồng nghĩa đã migrate DB dev/production. Không sửa V1–V18.

- V1–V9: schema/domain, seed tham chiếu và indexes.
- V20 (11C): security_version/default 0, status_before_ban và user_status_history; đã chạy Flyway trên PostgreSQL test/live cô lập. Source hiện V1–V20; không xác nhận đã áp dụng lên dev/production.
- V10: Cloudinary image public ID.
- V11: inventory defaults/backfill/trigger.
- V12: coupon category/rules.
- V13: payment integrity, unique order transaction và provider index.
- V14: checkout support, order daily counters.
- V15: review integrity và order item product reference.
- V16: search enhancement và user avatar.
- V17: event metadata idempotency partial unique index.
- V18: price_preference, interaction_count, last_computed_at snapshot.

Không sửa/xóa migration đã áp dụng hoặc tự flyway repair/reset DB. Dùng migration mới khi task code/schema được phê duyệt. [Dictionary schema](../../../../../../docs/detailed_design.md), [data model](../../../../../../docs/database/01-domain-model.md).

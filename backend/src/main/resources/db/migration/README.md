# Flyway migrations — hiện trạng 17/10/2026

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

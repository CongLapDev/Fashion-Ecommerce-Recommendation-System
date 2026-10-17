# Flyway migrations — hiện trạng 17/10/2026

Có18 migration, V1–V18; PostgreSQL hiện có31 bảng nghiệp vụ và flyway_schema_history. Flyway là nguồn schema thực thi; không copy/chạy lại SQL trong tài liệu.

- V1–V9: schema/domain, seed tham chiếu và indexes.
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

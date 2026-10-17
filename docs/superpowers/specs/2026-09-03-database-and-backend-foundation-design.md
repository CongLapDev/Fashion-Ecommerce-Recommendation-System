# Database And Backend Foundation Design

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](../../../docs/current-system.md) và [bảng coverage](../../../docs/00-documentation-audit.md) trước khi sử dụng.


## Scope

Create Flyway migrations V1-V9 for the 29-table PostgreSQL schema documented in
`docs/detailed_design.md` and `docs/database/02-logical-data-model.md`. Complete
the Phase 0 Spring Boot foundation with Actuator, Redis, AMQP, shared API types,
global exception handling, and a security baseline.

## Database

- V1-V8 create all 29 business tables in foreign-key dependency order.
- V9 contains all non-constraint indexes documented in the physical design.
- Preserve documented column types, defaults, foreign keys, delete actions,
  unique constraints, and check constraints.
- Add `UNIQUE (order_item_id)` to `reviews` so one order item can verify at most
  one review.
- Apply the same eight-value order status check to `orders.status` and
  `order_status_history.status`.
- Keep `carts.user_id` and `user_preference_snapshots.user_id` unique.
- Keep the partial guest-session merge index on `user_events(session_id)` where
  `session_id IS NOT NULL AND user_id IS NULL`.

## Backend Foundation

- Add Spring Boot Actuator, Spring Data Redis, and Spring AMQP starters.
- Expose health details for PostgreSQL, Redis, and RabbitMQ.
- Add `shared` API response, pagination response, constants, global exception
  handler, error response, and security configuration.
- Permit `/actuator/health`, `/actuator/health/**`, and `/v1/auth/**`; require
  authentication for every other endpoint. Use stateless sessions and disable
  CSRF for the REST API skeleton.
- Do not add JWT parsing in Phase 0; Phase 2 owns JWT implementation.

## Verification Gates

1. Start the backend with the dev profile against PostgreSQL on host port
   `45432`; Flyway must record versions 1 through 9 as successful.
2. Query PostgreSQL and require exactly 29 business tables, excluding
   `flyway_schema_history`.
3. Run the Spring context test and Maven package build.
4. Start the backend and query `/api/actuator/health`; overall status and the
   `db`, `redis`, and `rabbit` components must all be `UP`.

Stop at the first failed gate and report the failure before later work.

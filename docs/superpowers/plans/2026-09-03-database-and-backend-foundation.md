# Database And Backend Foundation Implementation Plan

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](../../../docs/current-system.md) và [bảng coverage](../../../docs/00-documentation-audit.md) trước khi sử dụng.


> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Create and verify the audited 29-table schema, then complete and verify the Phase 0 backend foundation.

**Architecture:** Flyway owns PostgreSQL DDL, with tables in V1-V8 and indexes in V9. Spring Boot uses native starters for dependency health and a small shared package for cross-cutting API and security behavior.

**Tech Stack:** Java 21, Spring Boot 3.5.16, Flyway, PostgreSQL 16, Redis 7, RabbitMQ 3.13, Maven

**Spec:** `docs/superpowers/specs/2026-09-03-database-and-backend-foundation-design.md`

## Global Constraints

- Preserve all existing user changes in the dirty worktree.
- Create exactly 29 business tables across V1-V8.
- Put every documented non-constraint index in V9.
- Add only the two approved DDL corrections.
- Stop at the first failed verification gate.

---

### Task 1: Flyway Schema

**Files:**
- Create: `backend/src/main/resources/db/migration/V1__create_users_and_auth.sql`
- Create: `backend/src/main/resources/db/migration/V2__create_catalog.sql`
- Create: `backend/src/main/resources/db/migration/V3__create_inventory.sql`
- Create: `backend/src/main/resources/db/migration/V4__create_commerce.sql`
- Create: `backend/src/main/resources/db/migration/V5__create_payment.sql`
- Create: `backend/src/main/resources/db/migration/V6__create_reviews.sql`
- Create: `backend/src/main/resources/db/migration/V7__create_personalization.sql`
- Create: `backend/src/main/resources/db/migration/V8__create_notifications.sql`
- Create: `backend/src/main/resources/db/migration/V9__create_indexes.sql`

**Interfaces:**
- Consumes: audited DDL in `docs/detailed_design.md` sections 3.2-3.10
- Produces: Flyway schema versions 1-9 and 29 PostgreSQL business tables

- [x] Write V1-V9 with exact documented DDL and approved corrections.
- [x] Run the backend with `spring.profiles.active=dev` and wait for Flyway.
- [x] Query `flyway_schema_history` for nine successful rows.
- [x] Query and print the 29 business table names.

### Task 2: Shared And Security Foundation

**Files:**
- Modify: `backend/pom.xml`
- Modify: `backend/src/main/resources/application.yml`
- Modify: `backend/src/test/resources/application-test.yml`
- Create: `backend/src/test/java/com/conglapdev/fashionecommerce/shared/config/SecurityConfigTest.java`
- Create: `backend/src/test/java/com/conglapdev/fashionecommerce/shared/api/ApiResponseTest.java`
- Create: `backend/src/main/java/com/conglapdev/fashionecommerce/shared/api/ApiResponse.java`
- Create: `backend/src/main/java/com/conglapdev/fashionecommerce/shared/api/PageResponse.java`
- Create: `backend/src/main/java/com/conglapdev/fashionecommerce/shared/exception/ErrorResponse.java`
- Create: `backend/src/main/java/com/conglapdev/fashionecommerce/shared/exception/GlobalExceptionHandler.java`
- Create: `backend/src/main/java/com/conglapdev/fashionecommerce/shared/config/SecurityConfig.java`
- Create: `backend/src/main/java/com/conglapdev/fashionecommerce/shared/Constants.java`

**Interfaces:**
- Produces: standard API wrappers and `SecurityFilterChain securityFilterChain(HttpSecurity)`

- [x] Add failing tests for response factories and security authorization rules.
- [x] Run focused tests and confirm expected failure from missing production types.
- [x] Add three Spring starters and minimal shared production types.
- [x] Run focused tests and confirm success.

### Task 3: Build And Runtime Health

**Files:**
- Modify: `backend/src/main/resources/application.yml`

**Interfaces:**
- Consumes: Spring Boot health contributors for DataSource, Redis, and RabbitMQ
- Produces: `/api/actuator/health` JSON containing `db`, `redis`, and `rabbit`

- [x] Run the full Spring context test.
- [x] Run Maven package build.
- [x] Start the backend with the dev profile on port `48080`.
- [x] Query `http://localhost:48080/api/actuator/health` and verify all three dependency components are `UP`.
- [x] Review `git diff` and report files, migrations, table list, and command evidence.

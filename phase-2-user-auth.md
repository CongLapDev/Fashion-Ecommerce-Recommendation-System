# Phase 2 User & Auth

> **Lưu trữ lịch sử — rà soát 17/10/2026:** Nội dung bên dưới là kế hoạch/bằng chứng tại thời điểm của tài liệu, không phải mô tả as-built hiện tại. Giữ nguyên test count, hash, quyết định và trạng thái cũ để audit; không được hiểu việc từng đạt gate là đã kiểm lại hôm nay. Các bước/đề xuất demo hoặc contract tương lai chưa chắc còn trong final tree. Đọc [hiện trạng hệ thống](docs/current-system.md) và [bảng coverage](docs/00-documentation-audit.md) trước khi sử dụng.


## Goal
Deliver the roadmap's complete User/Auth lifecycle across Spring Boot and React, including real email verification and Google login.

## Tasks
- [x] Lock configuration and security dependencies; generate local JWT secret and correct environment templates. Verify: application context loads with test-safe defaults.
- [x] Add RED tests for user persistence, registration, verification, login, refresh rotation, logout, password recovery, cleanup, and audit behavior. Verify: focused tests fail for missing behavior.
- [x] Implement User/Auth domain, repositories, token hashing, JWT issuance/validation, Google ID-token verification, and RabbitMQ events. Verify: focused service tests pass.
- [x] Implement Redis auth rate limits, login cooldown, stateless Spring Security, CORS, and role mapping. Verify: security/controller tests cover public, authenticated, throttled, and forbidden requests.
- [x] Implement profile and address ownership APIs, including default-address invariants. Verify: API tests cover CRUD and cross-user denial.
- [x] Implement auth/profile/address REST contracts and enumeration-safe errors. Verify: MockMvc integration suite passes.
- [x] Build the React auth shell, API/session layers, route guards, and accessible forms/pages using `DESIGN.md`. Verify: TypeScript and ESLint pass.
- [ ] Exercise register-to-verify-to-login, recovery, refresh/logout, Google login, profile, address, and seven-day cleanup against Docker services. Verify: backend tests/package, frontend build/lint, health, and representative runtime calls pass.

## Done When
- [ ] Every Phase 2 Definition of Done item in `docs/implementation-roadmap.md` has executable evidence or an explicitly documented manual Google/Brevo browser check.

## Notes
- Cloudinary upload remains Phase 3; Phase 2 stores `avatar_url` only.
- Google popup login uses an ID token; the client secret stays backend-only and is not sent to the browser.
- Automated implementation and Docker health smoke are complete. The final real-browser acceptance remains: click a Brevo verification link and sign in once with the configured Google test user.

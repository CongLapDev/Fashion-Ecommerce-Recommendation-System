# Admin search — Phase 4

## Contract and implementation

- `GET /api/v1/admin/products?search=...&size=5` remains admin-only. Search matches product name, slug or any variant SKU, including inactive variants and products under inactive categories/brands. All product states are included unless `status` is supplied.
- JPA `AdminProductSpecifications` uses case-insensitive, accent-insensitive `unaccent(lower(...)) LIKE`, with literal `%`, `_` and `!` escaped. A correlated `EXISTS` for SKU avoids duplicate products and incorrect page counts. Search is limited to 100 characters. Default size is 5 for a nonblank search, 20 otherwise; explicit sizes remain clamped to 1–100. Default ordering is createdAt descending, then id ascending.
- Existing order search now also matches recipient name (case/accent insensitive) and phone. Previously it only matched order number. Existing stored order codes are preserved.
- No new migration, public catalog behavior change, cross-module service dependency, or database reset is required.
- Topbar search uses each module's existing paginated API: products, orders and users, always page 0 / size 5. Empty queries do not fetch. Requests start after 300ms debounce, run concurrently and settle independently via `Promise.allSettled`. Each has an 8-second deadline. AbortController cancels superseded/closed/unmounted requests; generation ownership prevents stale results even if a server ignores cancellation. Retry targets the failed group and retains successful results.
- Native modal dialog provides background isolation, focus containment, Escape close and opener focus restoration. Ctrl+K / Cmd+K focuses the input. Arrow keys wrap through results; Enter selects the highlighted entity. Selection uses entity keys so late-arriving groups cannot change the selected entity. Route changes close search before paint.
- Desktop palette is 720px wide; below 640px the trigger is an icon and the dialog fills the viewport. Loading spinner, empty state, thumbnail fallbacks and per-group error/retry states are provided.
- Destinations: `/admin/catalog/products/:id/edit`, `/admin/orders?orderId=:id`, `/admin/users?search=:email` (encoded).

## Files in this phase

Backend:

- `catalog/controller/AdminCatalogController.java`
- `catalog/service/CatalogAdminService.java`
- `catalog/repository/AdminProductSpecifications.java` (new)
- `order/service/OrderService.java`
- `catalog/service/AdminSearchPostgresIntegrationTest.java` (new test)

Frontend:

- `src/components/admin/AdminSearch.tsx`, `src/hooks/useAdminSearch.ts`, `src/types/adminSearch.ts`, `src/utils/adminSearch.ts` (new)
- `src/components/AdminLayout.tsx`, `src/App.css`
- `src/api/catalog.ts`, `src/api/order.ts`, `src/api/adminUser.ts`
- `src/test/admin-search.test.tsx` (new), `src/test/admin-layout.test.tsx`, `src/test/return-polling.test.tsx`

Other: `DESIGN.md`, `scripts/admin-search-browser-smoke.cjs` (new), `scripts/admin-layout-browser-smoke.cjs`, this document. Earlier layout/notification/auth changes already present in the worktree are preserved.

## Verification

Commands run from their respective module directories:

```powershell
# frontend
npm test
npm run lint
npx tsc --noEmit
npm run build
# backend (Windows wrapper)
.\mvnw.cmd -q clean verify '-DadminSearch.browserSmoke=true' '-Dnotifications.browserSmoke=true'
# repository root
node scripts/admin-layout-browser-smoke.cjs
```

Product API tests use real JWT authorization, PostgreSQL Testcontainers, Flyway migrations and Hibernate schema validation. Cases cover names, slugs, SKUs, ACTIVE/DRAFT/INACTIVE/DISCONTINUED, inactive SKU, duplicate SKU matches, literal wildcard characters, status filter, pagination/default sizes, unauthorized/customer requests and overlong input. Order API tests cover number, recipient name, phone and preserved state.

Frontend tests cover keyboard shortcuts/focus, debounce/size limits, destinations, stale requests ignoring abort, timeout isolation, retry, stable keyboard selection, empty state and cleanup.

The opt-in Chrome search test launches Vite against that isolated real Spring server and PostgreSQL database. It verifies all three groups, draft SKU → actual editor, phone → actual order drawer, email → filtered user list, desktop/mobile dialog and an injected order 503 preserving other groups. It never stores authentication tokens in reports. Artifacts: `backups/admin-search-phase-4/report.json`, `01-desktop-three-groups.png`, `02-partial-error.png`, `03-mobile-search.png`.

Verified results (2026-10-27):

- Frontend: **31 files / 214 tests passed**, including 8 palette tests. `npm run lint`, `npx tsc --noEmit` and production build passed. Vite still reports a main bundle above its 500kB warning threshold.
- Real Chrome search: all 5 recorded checks passed, no uncaught page errors, at desktop 1440px and mobile 390px. Search API/JWT/JPA/PostgreSQL are real; only the deliberate order 503 case is intercepted.
- AdminLayout Chrome regression: passed at 1440px and 390/768/1023px, including sidebar/drawer behavior, single profile fetch, active routes and logout.
- Backend `clean verify`: **100 test classes / 495 tests, 491 passed, 4 opt-in tests skipped, 0 failures, 0 errors**, exit 0. All 6 admin search integration tests passed, including real Chrome. Notification SSE/browser regression also passed. Skips: existing catalog browser workflow (1), real ZaloPay sandbox (2), recommendation benchmark (1); their opt-in flags were not enabled.
- `git diff --check`: passed. No commit or push was performed.

# Admin completion — Phase 5 acceptance

Date: 2026-10-27. Branch: `feature/admin-catalog-refactor`.

## Changes in this phase

- `frontend/src/App.tsx`: 14 admin page modules now use `React.lazy`, preserving all existing routes and aliases.
- `frontend/src/components/AdminLayout.tsx`: Suspense wraps only the content outlet. Its pathname key shows an accessible Vietnamese loading state for a newly loaded route; query changes preserve the page. Sidebar, profile, return counter, search and notification connection stay mounted.
- `infrastructure/production/Caddyfile`: a dedicated `/api/v1/admin/notifications/stream` handler bypasses response compression and uses `flush_interval -1`; the normal handler keeps zstd/gzip. Both replace untrusted client X-Forwarded-For. The `/api` prefix is Spring's actual context path; no path stripping or authentication bypass is introduced. Backend supplies `Cache-Control: no-cache, no-transform` and `X-Accel-Buffering: no`.
- `scripts/admin-layout-browser-smoke.cjs`: optional production-preview mode (`ADMIN_LAYOUT_SMOKE_PREVIEW=true`) asserts route chunks are requested on demand, deliberately holds the Orders chunk to check the Suspense state, checks the shell stays connected and profile is fetched once, then runs desktop/mobile regression.
- `scripts/admin-caddy-sse-smoke.cjs` (new): validates the production Caddyfile as-is, then tests it in an ephemeral Caddy container against a local HTTP fixture. Only the adapted upstream dial address changes for the runtime test. It verifies stream timing, cache headers, lack of SSE compression, Authorization/path preservation, XFF replacement and ordinary REST gzip. It cleans up its container and temporary JSON config.
- This document records acceptance and commit preparation. Prior phase changes are preserved.

## Bundle output

`npm run build` succeeded without the >500 kB chunk warning. No warning threshold was raised and no manual vendor split was needed. Main JS decreased from approximately 550.72 kB to **379.47 kB** (about 31%). All generated JS and CSS assets are below 500 kB. Filenames below omit generated hashes; sizes use Vite's decimal kB reporting.

| Chunk | kB | gzip kB |
|---|---:|---:|
| index.js | 379.47 | 116.02 |
| DashboardChartPrimitives.js | 357.36 | 105.87 |
| index.css | 122.44 | 19.34 |
| DashboardCharts.js | 63.30 | 18.16 |
| AdminOrdersPage.js | 23.79 | 7.23 |
| useUnsavedCatalogChanges.js | 22.55 | 7.23 |
| AdminDashboardPage.js | 18.67 | 5.71 |
| DashboardUserGrowth.js | 18.41 | 6.80 |
| AdminRecommendationsPage.js | 12.56 | 4.36 |
| AdminProductCreatePage.js | 12.02 | 4.64 |
| AdminCouponsPage.js | 11.99 | 3.90 |
| AdminProductEditPage.js | 11.51 | 4.21 |
| AdminInventoryPage.js | 11.20 | 3.85 |
| AdminReturnDetailPage.js | 9.63 | 3.22 |
| AdminUserDetailPage.js | 8.78 | 3.13 |
| AdminReviewsPage.js | 8.43 | 2.66 |
| AdminCatalogReferencesPage.js | 8.33 | 3.04 |
| AdminUsersPage.js | 5.72 | 2.00 |
| AdminReturnsPage.js | 5.27 | 2.12 |
| AdminCatalogPage.js | 4.19 | 1.76 |
| useDashboardResource.js | 0.83 | 0.49 |
| CatalogTabs.js | 0.77 | 0.50 |
| useCatalogReferences.js | 0.45 | 0.31 |
| UserStatusBadge.js | 0.39 | 0.32 |
| ProductStatusBadge.js | 0.37 | 0.32 |

## Core-page audit

| Page | Table containment | Display formatting |
|---|---|---|
| Orders | `overflow-x-auto`, table min-width 1000px, admin-main min-width 0 | `Intl.NumberFormat('vi-VN', {style:'currency',currency:'VND'})`; date/time uses `toLocaleString('vi-VN')`, refresh clock `toLocaleTimeString('vi-VN')` |
| Products | `overflow-x-auto`, table min-width 780px | Same vi-VN/VND currency options; list has no date/time column |
| Inventory | `overflow-x-auto`, table min-width 980px | Quantities/stock only; no price or date/time columns requiring formatting |

These pages already satisfy this audit; no redundant formatting refactor was made. Mobile production-preview checks confirm the shell/catalog/orders do not overflow the viewport. Inventory's table container was also inspected in source.

## Verification and limits

- Production preview in real Chrome: lazy chunk/fallback check and all 5 layout regression groups passed; 0 uncaught page errors; one profile request. Primary admin menus exercised: catalog, orders, inventory, users, reviews, coupons, recommendations, dashboard and returns. Viewports include 1440, 390, 768 and 1023px. The preview uses intercepted HTTP fixtures; real Spring/PostgreSQL Chrome gates run separately in Maven.
- Caddy validate and local runtime proxy test: passed. Ready event arrived in **20ms**, heartbeat in **373ms**, before the fixture ended at 2000ms. SSE was uncompressed even when gzip/zstd were requested; cache headers survived. REST still returned gzip. This checks a local container, not the deployed Azure proxy/TLS endpoint.
- Full frontend suite: **31 files / 214 tests passed**, exit 0. ESLint, `npx tsc --noEmit` and final production build passed.
- Full backend `mvnw.cmd -q test -DadminSearch.browserSmoke=true -Dnotifications.browserSmoke=true`: **100 classes / 495 tests: 491 passed, 4 opt-in skipped, 0 failures, 0 errors**, exit 0. Both real Spring/PostgreSQL Chrome search and notification/SSE gates passed again. Existing skipped opt-ins: catalog browser workflow (1), ZaloPay live sandbox (2), recommendation benchmark (1).
- Git audit: 82 pending source/test/documentation/config/script files across the authorized phases; no staged changes. `git diff --check` passed. Generated reports, screenshots, build output and logs are ignored; no added debugger/console tracing was found in the new Admin UI/search or notification production code. Smoke scripts intentionally print their acceptance report and failure diagnostics.
- Artifacts (gitignored): `backups/admin-final-phase-5/report.json`, `00-lazy-loading.png`, `caddy-sse-report.json`; full build/test logs in `.local/admin-final-*.log`.
- Reference: [Caddy reverse_proxy streaming](https://caddyserver.com/docs/caddyfile/directives/reverse_proxy#streaming). Negative flush interval explicitly disables buffering; Caddy also recognizes text/event-stream automatically. With low-latency mode, early client disconnect may not cancel the upstream request; the existing backend stream lifetime is capped at 180 seconds.

## Commit preparation

One combined commit is appropriate because App, AdminLayout, styles, auth helpers and acceptance scripts contain integrated changes from multiple phases. Proposed subject:

```text
feat(admin): complete admin layout, realtime notifications and search
```

Suggested body:

```text
Fix expired-session login recovery and simplify product color-image setup.
Add persistent responsive admin shell, profile and accessible drawer.
Persist admin notifications through RabbitMQ and stream updates over SSE.
Add cancellable multi-entity admin search and product/SKU specifications.
Lazy-load admin routes and configure low-latency SSE proxying in Caddy.
Include migration V23, integration/UI tests and phase acceptance docs.
```

Logical review groups (if separate commits are preferred later):

1. Auth recovery and product-create color UI fixes (pre-phase fixes).
2. Layout/profile/drawer and route nesting (Phase 1).
3. Notification persistence, RabbitMQ and V23 (Phase 2).
4. SSE lifecycle, bell UI and recovery (Phase 3).
5. Product/order/user search, palette and cancellation (Phase 4).
6. Lazy routes, Caddy configuration and final acceptance (Phase 5).

Before any later commit, stage explicit source/test/doc paths and inspect the complete staged names and whitespace. Keep `.local/`, `backups/`, frontend `dist/` and backend `target/` out of Git. Current phase only prepares this plan; no staging, commit, push, deployment or production data operation is performed.

Prior acceptance: [layout](admin-layout-phase-1.md), [notification backend](admin-notifications-phase-2.md), [SSE/bell](admin-notifications-phase-3.md), [search](admin-search-phase-4.md).

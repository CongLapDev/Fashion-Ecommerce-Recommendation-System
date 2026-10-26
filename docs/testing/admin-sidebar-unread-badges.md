# Sidebar unread notifications — acceptance

Date: 2026-10-27. This supersedes the pending-return sidebar badge described in Phase 1. Sidebar indicators now represent unread notifications, not outstanding business tasks. Opening a menu alone does not mark its notifications read.

## Backend contract

`GET /api/v1/admin/notifications/unread-count` (Spring context path `/api`) returns the existing API envelope with:

```json
{
  "count": 5,
  "byType": {
    "ORDER_NEEDS_ACTION": 2,
    "RETURN_REQUESTED": 1,
    "REVIEW_PENDING": 1,
    "LOW_STOCK_ALERT": 1
  }
}
```

`count` is summed from one repository projection query:

```sql
select n.type, count(r)
from AdminNotificationRecipient r join r.notification n
where r.adminId = :adminId and r.read = false
group by n.type
```

All four keys are returned even when zero. No notification entities are loaded for counting; no migration or new index is required. Existing unread-recipient indexing remains in V23. Existing `unreadCount` service callers delegate to the grouped summary; there is no second total-count query. Authorization and per-admin isolation are unchanged.

## Shared UI and reconciliation

`AdminLayout` owns one `useAdminNotifications` hook and passes its result to `AdminNotificationBell`. Sidebar and bell share the same total/type counts, mutations, stream and errors; rendering four badges does not open four more SSE connections or start return-count polling.

| Menu | Notification type | Pill color |
|---|---|---|
| Orders | ORDER_NEEDS_ACTION | amber-400/20, amber-200, border amber-400/30 |
| Returns | RETURN_REQUESTED | orange-500/20, orange-200, border orange-500/30 |
| Reviews | REVIEW_PENDING | sky-400/20, sky-200, border sky-400/30 |
| Inventory | LOW_STOCK_ALERT | rose-500/20, rose-200, border rose-500/30 |

Pills are 18px high, fully rounded, 11px semibold, horizontal padding 8px, fixed-size text and no shrink. Labels retain their flexible column. Counts above 99 display `99+` with the actual count in the accessible label. Zero counts are absent. Initial loading/error never renders `…` or ` !` in the Sidebar. Updates have a subtle 200ms entrance/transition and respect reduced-motion preferences.

Valid notification SSE payloads increment the matching group immediately; known notification IDs prevent double increments. The subsequent REST sync remains authoritative. A revision guard discards refreshes started before newer SSE or read operations. Read mutations are serialized; successful single-read updates only its group, while read-all clears previous groups. New arrivals during read-all are preserved pending authoritative resync. Mutation failure keeps badges unchanged and exposes recovery in the bell. Cross-tab read signals/reconnection resynchronize via REST. Existing pending-return count hook tests remain as standalone business-counter tests; that hook is no longer used by the layout.

## Changed files for this request

Backend (under `backend/src/main/java/com/conglapdev/fashionecommerce/notification/`):

- `dto/AdminNotificationUnreadCount.java` (new)
- `repository/AdminNotificationRecipientRepository.java`
- `service/AdminNotificationService.java`
- `controller/AdminNotificationController.java`
- `backend/src/test/java/com/conglapdev/fashionecommerce/notification/AdminNotificationPostgresIntegrationTest.java`

Frontend (under `frontend/src/`):

- `types/adminNotification.ts`, `api/adminNotification.ts`, `utils/adminNotifications.ts`
- `hooks/useAdminNotifications.ts`, `hooks/useAdminNotificationStream.ts`
- `components/AdminLayout.tsx`, `components/admin/AdminNotificationBell.tsx`, `App.css`
- `test/admin-notifications.test.tsx`, `test/admin-layout.test.tsx`, `test/return-polling.test.tsx`

Other: `DESIGN.md`, `scripts/admin-notifications-browser-smoke.cjs`, `scripts/admin-layout-browser-smoke.cjs`, this document. Prior authorized worktree changes are retained.

## Verification

- Frontend targeted tests: 27 passed across notification, layout and business-return-counter suites.
- Six added UI tests cover shared stream/badges, immediate per-type increments with REST pending, SSE deduplication, immediate type-specific decrement, stale pre-read snapshots, arrivals during mark-all and loading/failure presentation.
- Backend added tests check `{count, byType}`, all-zero keys, private reads, and Hibernate statistics proving a single grouped query for an empty inbox.
- Full frontend suite: 31 files / **220 tests passed**, exit 0. ESLint and `npx tsc --noEmit` passed. Production build passed; main bundle 380.04 kB, all chunks below 500 kB.
- Full backend `mvnw.cmd -q test -Dnotifications.browserSmoke=true -DadminSearch.browserSmoke=true`: **100 classes / 497 tests: 493 passed, 4 opt-in skipped, 0 failures, 0 errors**, exit 0. All 14 admin-notification PostgreSQL integration tests passed, including the one-query assertion and real Chrome. The four existing skipped opt-ins are catalog browser workflow (1), real ZaloPay sandbox (2), recommendation benchmark (1).
- Extended real Chrome/Spring/PostgreSQL smoke creates committed notifications of all four types; checks orders=2 and each other menu=1, 18px pill geometry/containment in a 390px drawer, then checks mark-all removes all sidebar indicators. It also repeats existing SSE/offline/reconnect/logout and actual order navigation checks.
- Real Chrome results: all five recorded notification/SSE check groups passed, 0 uncaught page errors. Separate production-preview layout regression passed at desktop and 390/768/1023px, including lazy loading, one profile request, keyboard focus and logout. Search Chrome regression also passed in the full Maven run.
- `git diff --check`: passed. Source inspection confirms the old sidebar badge CSS/rendering and its return-counter polling call were removed.
- Browser artifacts (gitignored): `backups/admin-notifications-phase-3/report.json`, `04-desktop-sidebar-unread.png`, `05-mobile-sidebar-unread.png`. Logs: `.local/admin-badges-*.log`.
- No commit, push, deployment or production data change is part of this task.

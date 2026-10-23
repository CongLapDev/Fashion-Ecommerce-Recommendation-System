# Azure/Vercel deployment preparation — 18/10/2026

## Scope

User reported Azure VM `vm-hcl-fashion-demo` in East Asia, B2s v2 8 GiB,
Ubuntu 24.04, SSD 64 GiB, IP `13.70.25.34`, SSH successful, 80/443 open,
auto-shutdown 23:30 GMT+7, DNS `api.hcll.me` resolved. VM remains deallocated.
These remote facts are user-reported; this turn did not SSH into or modify Azure.

Added standalone production Compose (Caddy/backend/PostgreSQL/Redis/RabbitMQ),
backend multi-stage Dockerfile, redacted prod health and smaller JDBC pool,
Vercel SPA fallback, synthetic local validation, installer, data manifest and
[deployment runbook](../deployment/azure-vercel-demo.md). Source .env/credentials,
existing local volumes and Cloudinary assets were not changed.

## Executed verification

- Backend `./mvnw.cmd -B -ntp clean verify`: exit 0, BUILD SUCCESS,
  **384 tests run, 381 passed, 3 skipped, 0 failures/errors**. Surefire reported
  a fork shutdown timeout after tests; Maven still completed packaging successfully.
  Synthetic Spring test DEBUG output is verbose; not a production logging setting.
- FE build with `VITE_API_URL=https://api.hcll.me/api`, lint and Vitest: exit 0,
  **63 tests passed**. Happy DOM emitted Google GIS script-loading warnings;
  real Google sign-in is not covered by these tests.
- Docker Linux amd64 backend image built successfully, non-root user `app`.
  Image ID: `sha256:3677cfdb54295e75141710beba8e8463f9987fad55044e4442a3da7fe2751a8f`.
- Compose parsed and started using isolated project `hcl-fashion-deploy-validation`,
  new volumes, synthetic credentials, all jobs/providers disabled and loopback HTTP
  `127.0.0.1:48090`. No real TLS certificate was requested.
- Production Caddy config validated separately with real domain syntax and no network.
  Caddy warns that explicit XFF override is redundant; kept intentionally to make the
  trusted edge contract clear. Unformatted-input warning is cosmetic.
- `node infrastructure/production/verify-local.mjs` passed: exact health `{"status":"UP"}`,
  public catalog 200, Admin without JWT 401, allowed CORS preflight 200, other origin
  rejected 403. Two different forged XFF values created one actual-client Redis IP
  bucket, not forged-IP or Caddy-peer buckets. Tests use nonexistent products, no
  customer/event writes.
- Fresh validation PostgreSQL applied all **18 Flyway migrations** successfully.
- RabbitMQ 4.2 created email/notification/recommendation queues with one consumer each,
  no ready/unacknowledged messages. This is a fresh broker, not a 3.13 volume upgrade.
  Real email delivery/event processing remains a provider smoke gate.
- Installer passed `bash -n`; it has NOT been executed on Ubuntu/Azure yet.
- Read-only SQL manifest was executed on current source database: 32 public tables,
  Flyway V1-V18 all successful, 300 products, 1,247 product images, 2,340 variants,
  2,340 inventory rows, 2 users, 25 orders, 17 payment transactions, no variants missing
  inventory. These are a preflight snapshot, not a backup or proof of Azure restore.
- `git diff --check` passed. No commit, push or Vercel publish performed.

## Runtime issues found and resolved

1. SMTP health indicator tried authenticating to Brevo on every health probe. Disabled
   only this indicator in production Compose; actual email is a separate smoke gate.
2. Docker dynamic allocation could occupy fixed Caddy `.2` before Caddy started.
   Dynamic range now `172.30.80.128/25` inside `172.30.80.0/24`; Caddy remains `.2`.
   Recreated only the validation network/containers, keeping its volumes.
3. Initial SQL manifest XPath returned blank counts. Corrected XPath and reran against
   the source: counts now appear for all 32 public tables.

## Remaining gates

- VM Docker installation and route/subnet checks; upload image/config/secrets.
- Final consistent PostgreSQL dump, independent backup/hash, restore to empty target,
  compare manifest before app startup. No source reset/seed/upload.
- Public Caddy HTTPS, Vercel/domain routing, frontend production build on Vercel Node22.
- Real Google GIS, Brevo delivery, ZaloPay sandbox callbacks/returns and recommendation
  warm-up; scheduler/reconciliation/expiration flags enabled only after import review.
- Authenticated admin/customer browser flows, workload/CPU credit measurement on VM,
  restart/deallocate/start rehearsal and backup/rollback rehearsal.

The local validation project is stopped after inspection, with volumes retained.

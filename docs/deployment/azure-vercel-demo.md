# Azure VM + Vercel demo deployment

Prepared 2026-10-18. User-provisioned VM: `vm-hcl-fashion-demo`, East Asia,
`Standard_B2s_v2` (2 vCPU / 8 GiB), Ubuntu 24.04 amd64, Standard SSD 64 GiB,
static public IP `13.70.25.34`. DNS `api.hcll.me` points to that IP.
Remote installation, HTTPS, restore and provider/browser smoke are separate gates;
creating these files does not establish that the VM is deployed.

## Topology and release files

- Vercel: `hcll.me`, redirect `www.hcll.me` to apex, React/Vite static build.
- Azure: Caddy -> backend -> PostgreSQL 16, Redis 7, RabbitMQ 4.2.
- Only Caddy publishes TCP 80/443. SSH 22 is restricted by Azure NSG to the operator.
- Production is a standalone Compose project, NOT an overlay of the root dev file.
- RabbitMQ uses a NEW volume/broker; do not attach the old 3.13 data directory.
  Test AMQP consumers on 4.2 before release. Existing PostgreSQL notifications are
  restored; pending messages from local RabbitMQ are NOT part of a PostgreSQL dump.
  Drain local queues before the final snapshot, or explicitly account for pending work.
- Redis has persistent AOF storage on Azure. Existing local Redis session projections,
  caches and limits are NOT copied; rebuild/warm recommendations after import.
- Caddy has a fixed private address; `TRUSTED_PROXIES` trusts only that address.
  Caddy overwrites XFF, and Tomcat forwarding is disabled to retain the direct peer.
  Verify `172.30.80.0/24` does not overlap VM/VNet/VPN/Docker routes before starting;
  change `DEPLOY_SUBNET`, `DEPLOY_IP_RANGE` and `CADDY_IP` together if necessary.
  The dynamic range `.128/25` excludes Caddy's fixed `.2` address.

## 1. Prepare the VM

Start the VM in Azure, then run the following from Windows PowerShell at repo root.
Replace the key path with the actual LOCAL path; never upload the private key.

```powershell
$deployKey = 'C:\Users\ADMIN\Downloads\hcl-fashion-demo-key.pem'
scp -i $deployKey infrastructure/production/install-docker-ubuntu.sh azureuser@13.70.25.34:/home/azureuser/
ssh -i $deployKey azureuser@13.70.25.34
```

Inside the Ubuntu SSH session:

```bash
sudo bash /home/azureuser/install-docker-ubuntu.sh
sudo docker version
sudo docker compose version
ip route
sudo docker network ls
exit
```

Installer uses Docker's official apt repository, leaves access through `sudo docker`,
and creates `/opt/hcl-fashion/production` and `/opt/hcl-fashion/backups` with mode 0700.
It does not install Java, Node, Nginx, or database packages on the host.
Source: https://docs.docker.com/engine/install/ubuntu/

## 2. Build and transfer a tested backend image

Run automated gates first: backend `./mvnw.cmd clean verify`; frontend build, lint,
tests. Set `VITE_API_URL=https://api.hcll.me/api` for frontend production builds.
Set Vercel's Node version to 22.x for the frontend toolchain.

From Windows repo root (Docker Desktop running in Linux container mode):

```powershell
docker build --platform linux/amd64 -t hcl-fashion-backend:demo-20261018 backend
docker save -o infrastructure/production/backend-demo.tar hcl-fashion-backend:demo-20261018
Get-FileHash infrastructure/production/backend-demo.tar -Algorithm SHA256
scp -i $deployKey infrastructure/production/backend-demo.tar azureuser@13.70.25.34:/opt/hcl-fashion/production/
scp -i $deployKey infrastructure/production/compose.yml infrastructure/production/Caddyfile infrastructure/production/.env.example infrastructure/production/data-manifest.sql azureuser@13.70.25.34:/opt/hcl-fashion/production/
```

Check every native command's exit code before continuing. On Ubuntu:

```bash
cd /opt/hcl-fashion/production
sha256sum backend-demo.tar
sudo docker load -i backend-demo.tar
```

Compare SHA256 with Windows. Keep previous release image tags for rollback.
Use a new tag for subsequent builds and change `BACKEND_IMAGE` deliberately.
No GitHub PAT, deploy key, or repo clone is needed on the VM.

## 3. Fill production environment (private)

On Ubuntu, copy `.env.example` to `.env` ONLY if `.env` does not already exist,
then `chmod 600 .env` and edit with `nano .env`. Do not overwrite root local `.env`.
Fill DB/Redis/RabbitMQ passwords with new random values, ACME email, NEW JWT secret,
existing Cloudinary credentials, the matching Google web client ID, Brevo SMTP login
and SMTP password, sandbox ZaloPay app ID/key1/key2. `MAIL_FROM` must be a verified
sender; the Brevo SMTP login is the value shown in Brevo SMTP settings, not an API key.

Generate random values locally without pasting them into chat. Keep values containing
`$` or `#` in single quotes in Compose env files. A JWT secret must decode from Base64
to at least 32 random bytes (for example, `openssl rand -base64 32` on Ubuntu).

Never put backend secrets into any `VITE_*` variable. Leave expiration,
reconciliation, backfill and recommendation jobs OFF until import verification.

Validate without printing secrets:

```bash
cd /opt/hcl-fashion/production
sudo docker compose --env-file .env -f compose.yml config --quiet
sudo docker compose --env-file .env -f compose.yml up -d --wait postgres redis rabbitmq
```

## 4. Preserve the current PostgreSQL database

The migration needs a consistent snapshot of ALL public tables plus Flyway history.
Do not seed, reset local volumes, or upload/overwrite Cloudinary images. First inspect
source table counts, versions and admin roles. Stop local app writers/schedulers and
finish/drain pending provider/mail work before the final export. Keep writers stopped
until source and restored row counts have been compared.

Verified local DB identity: container `fashion_ecommerce_postgres`, user `fashion_user`,
database `fashion_ecommerce_db`; recheck if local Compose configuration changes.

Windows PowerShell, repo root:

```powershell
docker cp infrastructure/production/data-manifest.sql fashion_ecommerce_postgres:/tmp/hcl-data-manifest.sql
docker exec fashion_ecommerce_postgres psql -U fashion_user -d fashion_ecommerce_db -v ON_ERROR_STOP=1 -f /tmp/hcl-data-manifest.sql
docker exec fashion_ecommerce_postgres pg_dump -U fashion_user -d fashion_ecommerce_db --format=custom --no-owner --no-privileges --file=/tmp/hcl-demo-20261018.dump
docker cp fashion_ecommerce_postgres:/tmp/hcl-demo-20261018.dump backups/hcl-demo-20261018.dump
Get-FileHash backups/hcl-demo-20261018.dump -Algorithm SHA256
scp -i $deployKey backups/hcl-demo-20261018.dump azureuser@13.70.25.34:/opt/hcl-fashion/backups/
```

Use a new dated filename for every export; do not overwrite the only backup.
Create ignored `backups/` first if missing. `docker cp` preserves binary data; do NOT
pipe a binary dump through Windows PowerShell text redirection. Store backups privately:
they contain password hashes, addresses and auth records. Retain an off-VM copy.

On Ubuntu, compare hash and confirm target has NO application tables before restore:

```bash
cd /opt/hcl-fashion/production
sha256sum /opt/hcl-fashion/backups/hcl-demo-20261018.dump
sudo docker compose --env-file .env -f compose.yml exec -T postgres psql -U fashion_user -d fashion_ecommerce_db -Atc "SELECT tablename FROM pg_tables WHERE schemaname='public';"
```

If this prints any application tables, STOP: inspect/backup the target before deciding
how to proceed. Do not use `--clean`, drop the database, or reset volumes blindly.
Once the target is verified empty, copy the dump and restore in a single transaction:

```bash
sudo docker compose --env-file .env -f compose.yml cp /opt/hcl-fashion/backups/hcl-demo-20261018.dump postgres:/tmp/hcl-demo.dump
sudo docker compose --env-file .env -f compose.yml exec -T postgres pg_restore -U fashion_user -d fashion_ecommerce_db --no-owner --no-privileges --exit-on-error --single-transaction /tmp/hcl-demo.dump
sudo docker compose --env-file .env -f compose.yml cp data-manifest.sql postgres:/tmp/hcl-data-manifest.sql
sudo docker compose --env-file .env -f compose.yml exec -T postgres psql -U fashion_user -d fashion_ecommerce_db -v ON_ERROR_STOP=1 -f /tmp/hcl-data-manifest.sql
```

Compare ALL table row counts, Flyway checksums and missing-inventory count BEFORE
starting backend (jobs can change data after startup). Roles/admin assignments and
Cloudinary URL/public_id references come from the dump. Do not run dev-only admin seed.
Run `ANALYZE` after restore for query planner statistics.

## 5. Start backend and HTTPS

```bash
sudo docker compose --env-file .env -f compose.yml exec -T postgres psql -U fashion_user -d fashion_ecommerce_db -c ANALYZE
sudo docker compose --env-file .env -f compose.yml up -d --wait --wait-timeout 240 backend caddy
sudo docker compose --env-file .env -f compose.yml ps
curl --fail https://api.hcll.me/api/actuator/health
```

Expect only `{"status":"UP"}`, not database details. Verify public catalog and an
authenticated Admin request; health alone is insufficient. NSG must allow 80/443;
no host service should occupy those ports. Caddy must retain its data/config volumes.
SMTP health probing is disabled in Compose to avoid logging into Brevo every 15 seconds;
successful health therefore does NOT verify mail credentials or provider availability.

## 6. Deploy FE to Vercel

Import the PERSONAL PRIVATE GitHub repo. Root Directory `frontend`, framework Vite,
install `npm ci`, build `npm run build`, output `dist`, Node 22.x. Add env values for
Production (and selected previews if needed):

```text
VITE_API_URL=https://api.hcll.me/api
VITE_GOOGLE_CLIENT_ID=<same web client ID as backend>
```

Changes to Vite env require a new build/deployment. `frontend/vercel.json` supplies
SPA fallback for direct visits such as `/payment/return`, `/verify-email`, `/account`.
The private GitHub deployment must include this prepared change; local files are not
automatically available to Vercel. Publish a reviewed commit, or use Vercel CLI from
the local frontend directory if proceeding before Git delivery.
Set Vercel's Production Branch to the branch containing that release (current working
branch is `dev`); do not accidentally deploy an older default branch.

Add `hcll.me` and `www.hcll.me` under Vercel Domains; select www -> apex redirect.
Replace the four existing `@` A records with EXACT records shown by Vercel's domain
screen, and add its prescribed `www` record. Preserve `api`, Brevo DKIM/TXT, SPF/MX/
DMARC and BasicDNS. Do not guess Vercel's current IP/CNAME values.
Source: https://vercel.com/docs/domains/working-with-domains/add-a-domain

## 7. Provider and demo verification gates

- Google: add `https://hcll.me` as an authorized JavaScript origin on the SAME web
  client. Test users/consent settings must allow demo accounts. Current flow is GIS
  ID-token popup, not an invented backend OAuth callback. Source: https://developers.google.com/identity/gsi/web/guides/get-google-api-clientid
- Brevo: keep existing domain verification DNS; check sender/domain authenticated,
  SMTP credentials, and delivery of verification/reset links to `https://hcll.me`.
- ZaloPay: use SANDBOX keys/endpoints only. Callback is
  `https://api.hcll.me/api/v1/payments/zalopay/callback`; redirect is
  `https://hcll.me/payment/return`. Check provider-side configuration if required.
  Review imported pending orders, then enable reconciliation/expiration deliberately.
  Do not assume the VM being off pauses the provider's payment state.
- Recommendation: warm public trending and recompute selected demo users through
  authenticated `POST /api/v1/admin/recommendations/users/{userId}/recompute`.
  Freshness now defaults to `RECOMMENDATION_FRESHNESS_ENABLED=true` in source;
  inspect deployed overrides (an existing false still disables it), verify local/VM
  timings, and use false as the rollback switch. Scheduler remains opt-in;
  leave purchase backfill OFF unless separately needed. This change is not deployed yet.
- Authenticated browser: login, refresh, logout, Google, cart/order, COD, ZaloPay
  success/pending/cancel, email, recommendation before/after events and Admin action.
- Proxy: verify CORS allows `https://hcll.me`, rejects unrelated origins, and a forged
  XFF cannot control resolved event IP/rate-limit buckets. Use synthetic data only.
- Watch `sudo docker stats --no-stream`, CPU credits in Azure, RAM and API timings
  during 5-10 concurrent demo users. No performance guarantee without this live check.
- Allow time to inspect queues and pending payments before shutting down the VM.
  Browser/provider smoke is distinct from local automated tests or a green healthcheck.

## Daily operation and rollback

Start in Azure 15-30 minutes before demo; check TLS (may need renewal after long off
period), health, queues, pending payments and warm caches. Deallocated VMs don't bank
CPU credits as if they were running idle. During demo, keep VM running for callbacks.
Stop in Portal and verify `Stopped (deallocated)` afterward. Disk/IP still cost money.

Use `sudo docker compose --env-file .env -f compose.yml stop` for a graceful app stop
before VM shutdown. Restart with `up -d --wait --wait-timeout 240`. Auto-shutdown
23:30 GMT+7 is a fallback; avoid a payment test right before that time.

Before updates, take a new DB backup, record release tag and migration version.
For application-only rollback, restore previous `BACKEND_IMAGE` and recreate backend;
for Vercel, promote previous tested deployment. If migrations changed, old binaries
may be incompatible: plan DB restoration separately using the verified backup and
explicit target approval. Never run `docker compose down -v`, volume prune, or seed
as a routine recovery step.

## Isolated local validation

Copy `infrastructure/production/validation.env.example` to the ignored
`infrastructure/production/.env.validation.local`;
it must contain NO live credentials, disable all jobs/providers, use `API_DOMAIN=http://:80`
and `APP_ENV_FILE=.env.validation.local`. The override exposes only loopback port 48090,
and uses a separate project so original local volumes are untouched:

```powershell
docker compose --env-file infrastructure/production/.env.validation.local -f infrastructure/production/compose.yml -f infrastructure/production/compose.validation.yml -p hcl-fashion-deploy-validation config --quiet
docker compose --env-file infrastructure/production/.env.validation.local -f infrastructure/production/compose.yml -f infrastructure/production/compose.validation.yml -p hcl-fashion-deploy-validation up -d --wait --wait-timeout 240
node infrastructure/production/verify-local.mjs
```

Test `http://127.0.0.1:48090/api/actuator/health`, CORS/preflight, protected endpoints,
Flyway V1-V18 and broker consumers. Stop this project when finished (keep volumes).
It does not prove Azure TLS/DNS, real provider integrations or migrated customer data.

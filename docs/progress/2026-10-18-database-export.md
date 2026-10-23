# Database export and restore rehearsal — 18/10/2026

## Remote progress reported by user

- Docker Engine 29.9.1, Compose 5.6.0 installed on Ubuntu VM.
- Backend image loaded; archive SHA256 matches the prepared local release.
- `compose config --quiet` succeeded; production PostgreSQL/Redis/RabbitMQ healthy.
- Target public schema contains no application tables; backend has not started.
- Routes shown by user: VNet `172.16.0.0/24`, docker0 `172.17.0.0/16`, no overlap
  with the prepared Compose subnet `172.30.80.0/24`.

No direct SSH or Azure mutation was performed by the assistant in this turn.

## Local export

Read-only preflight found source PostgreSQL 16.15, database `fashion_ecommerce_db`,
user `fashion_user`, no other client database connections. All primary/retry RabbitMQ
queues had zero ready/unacknowledged messages. The local dead-letter queue contained
16 messages; preserved on the original broker, NOT replayed or included in PostgreSQL
export. Existing Cloudinary assets and local volumes were untouched.

Native `pg_dump --format=custom --no-owner --no-privileges` produced a consistent
snapshot at `/tmp/hcl-demo-20261018-export01.dump` inside the source container.
`docker cp` created the independent off-container file:

```text
backups/hcl-demo-20261018-export01.dump
Size: 515425 bytes
SHA256: 5a494c2ec8ee03cb7e60eb76dfc5d6728e3f5ea8d478e749cf2b484cb69d2128
```

The backup directory is Git-ignored. This file contains private application data;
transfer through SSH to the VM's private backup directory, not through chat/Git.

## Restore rehearsal

Started ONLY the isolated validation PostgreSQL container; created NEW database
`hcl_restore_export01` after confirming the name was unused. Restored the custom
dump using `--exit-on-error --single-transaction --no-owner --no-privileges`.
No backend/consumer/provider processes were started against this restored database.

Source and restored `data-manifest.sql` outputs were compared automatically:
all **32 public table row counts**, **18 Flyway versions/checksums/success values**,
and **0 variants missing inventory** matched. Validation PostgreSQL was then stopped;
its rehearsal data remains in its separate local validation volume.

Key counts:

| Table | Rows |
|---|---:|
| products | 300 |
| product_images | 1247 |
| product_variants | 2340 |
| inventory | 2340 |
| users | 2 |
| orders | 25 |
| order_items | 26 |
| payment_transactions | 17 |
| notifications | 70 |
| reviews | 1 |
| user_events | 37 |
| user_preference_snapshots | 1 |

This verifies local dump restorability and manifest parity, not an Azure restore
or real provider/browser functionality. Do not make additional source business writes
if this export is to be the final deployment snapshot; otherwise make a new export.

Next: SCP backup to Azure, compare SHA256, recheck empty target schema, restore once,
compare manifest before starting backend and any scheduled jobs.
